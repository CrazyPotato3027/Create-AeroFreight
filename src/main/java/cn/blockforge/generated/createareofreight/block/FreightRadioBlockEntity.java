// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementConfig;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightAdvancements;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightRadioNetwork;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightRadioRuntime;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public final class FreightRadioBlockEntity extends BlockEntity implements BlockEntitySubLevelActor {
    public static final int MAX_RANGE = 64;
    private static final int DEFAULT_RANGE = 8;
    private static final int POLL_INTERVAL = 100;
    private static final int MAX_CONSECUTIVE_TIMEOUTS = 3;
    @Nullable private UUID owner;
    private String message = "";
    private int range = DEFAULT_RANGE;
    private String received = "";
    private boolean powered;
    private long lastTick = Long.MIN_VALUE;
    private long lastPoll = Long.MIN_VALUE;
    private int missedProbes;
    @Nullable private FreightRadioRuntime.Probe pending;
    @Nullable private FreightRadioRuntime.FixedCandidates fixedCandidates;

    public FreightRadioBlockEntity(BlockPos pos, BlockState state) {
        super(GeneratedMod.FREIGHT_RADIO_BE.get(), pos, state);
    }

    public boolean isTransmitter() { return getBlockState().is(GeneratedMod.FREIGHT_TRANSMITTER.get()); }
    public String received() { return received; }
    public int range() { return range; }
    public @Nullable UUID owner() { return owner; }
    public @Nullable FreightRadioRuntime.Probe pending() { return pending; }
    public void setPending(@Nullable FreightRadioRuntime.Probe probe) { pending = probe; }

    public void completeReception(String text) {
        missedProbes = 0;
        acceptMessage(text);
    }

    public List<BlockPos> fixedCandidatePositions(ServerLevel server) {
        fixedCandidates = FreightRadioRuntime.fixedCandidates(server, worldPosition, range * 16, fixedCandidates);
        return fixedCandidates.positions();
    }

    public void clearFixedCandidates() {
        fixedCandidates = null;
    }

    public void bind(Player player) {
        if (owner == null) bindOnPlacement(player);
    }

    void bindOnPlacement(Player player) {
        UUID placer = player.getUUID();
        if (!placer.equals(owner)) {
            owner = placer;
            pending = null;
            setChanged();
        }
    }

    public boolean canConfigure(Player player) {
        return !isTransmitter() || player.getUUID().equals(owner);
    }

    public Vec3 worldCenter() {
        Vec3 local = Vec3.atCenterOf(worldPosition);
        var structure = Sable.HELPER.getContaining(this);
        return structure == null ? local : structure.logicalPose().transformPosition(local);
    }

    void writeMenuData(RegistryFriendlyByteBuf buffer) {
        buffer.writeBoolean(isTransmitter());
        buffer.writeUtf(message, FreightRadioNetwork.MAX_TEXT_UNITS);
        buffer.writeVarInt(range);
    }

    public void updateMessage(String text) {
        if (!message.equals(text)) {
            message = text;
            setChanged();
            if (level instanceof ServerLevel server) refreshBroadcast(server);
        }
    }

    public void updateRange(int newRange) {
        if (range != newRange) {
            range = newRange;
            pending = null;
            clearFixedCandidates();
            setChanged();
            if (level instanceof ServerLevel server) poll(server);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        clearReceptionState();
        lastTick = Long.MIN_VALUE;
        lastPoll = Long.MIN_VALUE;
        if (level instanceof ServerLevel server && isTransmitter()
                && getBlockState().getValue(FreightRadioBlock.LAMP) == 1 && Sable.HELPER.getContaining(this) == null) {
            FreightRadioRuntime.setBroadcasting(server, this, true);
        }
    }

    @Override
    public void setRemoved() {
        leaveLoadedWorld();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        leaveLoadedWorld();
        super.onChunkUnloaded();
    }

    private void leaveLoadedWorld() {
        if (level instanceof ServerLevel server && isTransmitter()) {
            FreightRadioRuntime.setBroadcasting(server, this, false);
        }
        clearReceptionState();
    }

    private void clearReceptionState() {
        pending = null;
        missedProbes = 0;
        clearFixedCandidates();
    }

    public void checkRedstone() {
        if (!(level instanceof ServerLevel server) || isRemoved()) return;
        boolean signal = FreightRadioRuntime.hasRedstone(server, worldPosition);
        if (signal == powered) return;
        powered = signal;
        if (isTransmitter()) refreshBroadcast(server);
        else if (signal) poll(server);
    }

    public void tickRadio() {
        if (!(level instanceof ServerLevel server) || isRemoved()) return;
        long now = server.getGameTime();
        if (lastTick == now) return;
        boolean initialTick = lastTick == Long.MIN_VALUE;
        lastTick = now;
        boolean periodic = Math.floorMod(now, POLL_INTERVAL) == Math.floorMod(worldPosition.hashCode(), POLL_INTERVAL);
        if (initialTick || periodic) checkRedstone();
        if (isTransmitter()) {
            if (initialTick || periodic) refreshBroadcast(server);
        } else {
            expireProbe(now);
            if (initialTick || periodic) poll(server);
        }
    }

    @Override
    public void sable$tick(ServerSubLevel body) {
        if (fixedCandidates != null) clearReceptionState();
        tickRadio();
    }

    private void poll(ServerLevel server) {
        long now = server.getGameTime();
        if (lastPoll == now) return;
        expireProbe(now);
        if (pending != null) return;
        lastPoll = now;
        FreightRadioRuntime.poll(server, this);
    }

    private void expireProbe(long now) {
        if (pending == null || now < pending.expiresAt()) return;
        pending = null;
        if (missedProbes < MAX_CONSECUTIVE_TIMEOUTS && ++missedProbes == MAX_CONSECUTIVE_TIMEOUTS) {
            acceptMessage("");
        }
    }

    /** Read the current message against the current server policy before forwarding it. */
    public String broadcastMessage() {
        if (!(level instanceof ServerLevel server) || isRemoved() || !isTransmitter()) return "";
        powered = FreightRadioRuntime.hasRedstone(server, worldPosition);
        return refreshBroadcast(server);
    }

    private String refreshBroadcast(ServerLevel server) {
        String text = "";
        if (powered && Sable.HELPER.getContaining(this) == null) {
            var validation = PlayerStationAnnouncementConfig.validateRadio(message);
            if (validation.success()) text = validation.normalizedText();
        }
        int lamp = powered ? (text.isEmpty() ? 2 : 1) : 0;
        FreightRadioRuntime.setBroadcasting(server, this, lamp == 1);
        BlockState state = getBlockState();
        if (state.getValue(FreightRadioBlock.LAMP) != lamp) {
            server.setBlock(worldPosition, state.setValue(FreightRadioBlock.LAMP, lamp), Block.UPDATE_CLIENTS);
            if (lamp == 1) awardOwner(server, FreightAdvancements.Action.START_BROADCAST);
        }
        return text;
    }

    public void acceptMessage(String next) {
        if (received.equals(next) || !(level instanceof ServerLevel server)) return;
        received = next;
        BlockState state = getBlockState();
        server.setBlock(worldPosition, state.cycle(FreightRadioBlock.MESSAGE_REVISION), Block.UPDATE_ALL);
        FreightRadioRuntime.updateDisplayLinks(server, worldPosition);
        if (!next.isEmpty()) awardOwner(server, FreightAdvancements.Action.RECEIVE_BROADCAST);
    }

    private void awardOwner(ServerLevel server, FreightAdvancements.Action action) {
        if (owner == null) return;
        var player = server.getServer().getPlayerList().getPlayer(owner);
        if (player != null) FreightAdvancements.trigger(player, action);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putString("Message", message);
        tag.putInt("Range", range);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        clearReceptionState();
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        String saved = tag.getString("Message");
        message = saved.length() <= FreightRadioNetwork.MAX_TEXT_UNITS ? saved : "";
        range = tag.contains("Range") ? Math.clamp(tag.getInt("Range"), 1, MAX_RANGE) : DEFAULT_RANGE;
    }
}
