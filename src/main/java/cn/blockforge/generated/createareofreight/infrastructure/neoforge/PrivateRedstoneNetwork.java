// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.block.PrivateRedstoneEntity;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone.Device;
import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import com.simibubi.create.infrastructure.config.AllConfigs;
import dev.ryanhcode.sable.Sable;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.List;

/** Server-thread index. Only live transmitters and loaded receivers occupy channels. */
public final class PrivateRedstoneNetwork {
    private static final Map<ServerLevel, Network> LEVELS = new IdentityHashMap<>();

    private PrivateRedstoneNetwork() {}

    public record Channel(UUID owner, Frequency first, Frequency second) {
        public static Channel of(UUID owner, ItemStack first, ItemStack second) {
            return new Channel(owner, Frequency.of(first), Frequency.of(second));
        }
    }

    private static final class Network {
        final Map<Channel, Band> bands = new HashMap<>();
        final Set<Channel> dirty = new HashSet<>();
    }

    private static final class Band {
        final Set<Transmission> senders = new HashSet<>();
        final Set<PrivateRedstoneEntity> listeners = new HashSet<>();
    }

    public static final class Transmission implements IRedstoneLinkable {
        private final Channel channel;
        private final Couple<Frequency> publicFrequency;
        private Vec3 point;
        private BlockPos publicPosition;
        private int power;
        private boolean live;

        public Transmission(Channel channel, Vec3 point, int power) {
            this.channel = channel;
            this.publicFrequency = Couple.create(channel.first(), channel.second());
            this.point = point;
            this.publicPosition = BlockPos.containing(point);
            this.power = power;
        }

        public Channel channel() { return channel; }

        @Override public int getTransmittedStrength() { return power; }
        @Override public void setReceivedStrength(int strength) {}
        @Override public boolean isListening() { return false; }
        @Override public boolean isAlive() { return live; }
        @Override public Couple<Frequency> getNetworkKey() { return publicFrequency; }
        @Override public BlockPos getLocation() { return publicPosition; }
    }

    public static void add(ServerLevel level, Transmission tx) {
        Network network = LEVELS.computeIfAbsent(level, ignored -> new Network());
        network.bands.computeIfAbsent(tx.channel, ignored -> new Band()).senders.add(tx);
        network.dirty.add(tx.channel);
        tx.live = true;
        // Keep the actor visible to newly loaded Create receivers. Deliver private-origin
        // updates from each receiver's position, with its current block mode checked below.
        Create.REDSTONE_LINK_NETWORK_HANDLER.getNetworkOf(level, tx).add(tx);
        updateOrdinaryReceivers(level, tx, tx.publicPosition);
    }

    public static void update(ServerLevel level, Transmission tx, Vec3 point, int power) {
        if (tx.point.distanceToSqr(point) < 0.0001 && tx.power == power) return;
        BlockPos next = BlockPos.containing(point);
        boolean moved = !next.equals(tx.publicPosition);
        boolean changedPower = tx.power != power;
        BlockPos previous = tx.publicPosition;
        tx.point = point;
        tx.power = power;
        tx.publicPosition = next;
        if (moved || changedPower) updateOrdinaryReceivers(level, tx, previous);
        Network network = LEVELS.get(level);
        if (network != null) network.dirty.add(tx.channel);
    }

    public static void remove(ServerLevel level, Transmission tx) {
        if (!tx.live) return;
        clearPublicSignal(level, tx);
        tx.live = false;
        Network network = LEVELS.get(level);
        if (network == null) return;
        Band band = network.bands.get(tx.channel);
        if (band != null) {
            band.senders.remove(tx);
            changed(network, tx.channel, band);
        }
    }

    private static void clearPublicSignal(ServerLevel level, Transmission tx) {
        // Send the falling edge at the old position before removing the actor.
        tx.power = 0;
        updateOrdinaryReceivers(level, tx, tx.publicPosition);
        var networks = Create.REDSTONE_LINK_NETWORK_HANDLER.networksIn(level);
        var actors = networks.get(tx.publicFrequency);
        if (actors != null && actors.remove(tx) && actors.isEmpty()) networks.remove(tx.publicFrequency);
    }

    private static void updateOrdinaryReceivers(ServerLevel level, Transmission changed, BlockPos previousPosition) {
        // Create's group update measures range from the changed sender. Re-evaluate each
        // affected listener from its own position, including any other ordinary transmitters.
        double limit = AllConfigs.server().logistics.linkRange.get();
        double limitSquared = limit * limit;
        Vec3 previous = Vec3.atCenterOf(previousPosition);
        Vec3 current = Vec3.atCenterOf(changed.publicPosition);
        var actors = List.copyOf(Create.REDSTONE_LINK_NETWORK_HANDLER.getNetworkOf(level, changed));
        var positions = new IdentityHashMap<IRedstoneLinkable, Vec3>();
        for (IRedstoneLinkable receiver : actors) {
            if (!receiver.isAlive() || !receiver.isListening()) continue;
            if (receiver instanceof LinkBehaviour link
                    && link.blockEntity.getBlockState().getBlock() instanceof RedstoneLinkBlock
                    && !link.blockEntity.getBlockState().getValue(RedstoneLinkBlock.RECEIVER)) continue;
            Vec3 receiverPoint = positions.computeIfAbsent(receiver, endpoint -> publicPoint(level, endpoint));
            if (receiverPoint.distanceToSqr(previous) >= limitSquared
                    && receiverPoint.distanceToSqr(current) >= limitSquared) continue;
            int strength = 0;
            for (IRedstoneLinkable source : actors) {
                int power = source.getTransmittedStrength();
                if (power > strength && source.isAlive()
                        && receiverPoint.distanceToSqr(positions.computeIfAbsent(source, endpoint -> publicPoint(level, endpoint)))
                        < limitSquared) strength = power;
                if (strength == 15) break;
            }
            receiver.setReceivedStrength(strength);
        }
    }

    private static Vec3 publicPoint(ServerLevel level, IRedstoneLinkable endpoint) {
        Vec3 point = Vec3.atCenterOf(endpoint.getLocation());
        if (endpoint instanceof Transmission) return point;
        var body = Sable.HELPER.getContaining(level, new org.joml.Vector3d(point.x, point.y, point.z));
        return body == null ? point : body.logicalPose().transformPosition(point);
    }

    public static void listen(ServerLevel level, Channel channel, PrivateRedstoneEntity receiver) {
        Network network = LEVELS.computeIfAbsent(level, ignored -> new Network());
        network.bands.computeIfAbsent(channel, ignored -> new Band()).listeners.add(receiver);
        network.dirty.add(channel);
    }

    public static void unlisten(ServerLevel level, Channel channel, PrivateRedstoneEntity receiver) {
        Network network = LEVELS.get(level);
        if (network == null) return;
        Band band = network.bands.get(channel);
        if (band != null) {
            band.listeners.remove(receiver);
            changed(network, channel, band);
        }
    }

    private static void changed(Network network, Channel channel, Band band) {
        if (band.listeners.isEmpty() && band.senders.isEmpty()) {
            network.bands.remove(channel);
            network.dirty.remove(channel);
        } else if (!band.listeners.isEmpty()) network.dirty.add(channel);
    }

    public static void refreshReceiver(ServerLevel level, Channel channel, PrivateRedstoneEntity receiver) {
        Network network = LEVELS.get(level);
        if (network == null) return;
        Band band = network.bands.get(channel);
        if (band != null) apply(receiver, band);
    }

    public static void flush(Level level) {
        if (!(level instanceof ServerLevel server)) return;
        Network network = LEVELS.get(server);
        if (network == null || network.dirty.isEmpty()) return;
        var pending = Set.copyOf(network.dirty);
        network.dirty.clear();
        for (Channel channel : pending) {
            Band band = network.bands.get(channel);
            if (band == null) continue;
            // Neighbor updates can change membership while an output is applied.
            for (PrivateRedstoneEntity receiver : Set.copyOf(band.listeners)) {
                if (band.listeners.contains(receiver)) apply(receiver, band);
            }
        }
    }

    private static void apply(PrivateRedstoneEntity receiver, Band band) {
        int signal = 0;
        double distance = -1;
        Vec3 receiverPoint = receiver.device() == Device.MODULATING ? receiver.worldCenter() : null;
        for (Transmission sender : band.senders) {
            int strength = receiver.signalFrom(sender.point, sender.power);
            if (receiverPoint != null && strength > 0 && strength >= signal) {
                double candidate = receiverPoint.distanceTo(sender.point);
                if (strength > signal || distance < 0 || candidate < distance) distance = candidate;
            }
            signal = Math.max(signal, strength);
            if (receiverPoint == null && signal == 15) break;
        }
        receiver.setReceiverDistance(distance);
        receiver.acceptSignal(signal);
    }

    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
    }
}
