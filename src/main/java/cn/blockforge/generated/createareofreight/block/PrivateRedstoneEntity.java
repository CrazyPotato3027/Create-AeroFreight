// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstoneNetwork;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightRadioRuntime;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstoneNetwork.Channel;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstoneNetwork.Transmission;
import com.simibubi.create.foundation.utility.CreateLang;
import dev.simulated_team.simulated.index.SimSoundEvents;
import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterEntries.KeyboardEntry;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstonePackets;
import cn.blockforge.generated.createareofreight.item.PrivateControllerItem;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone.Device;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.infrastructure.config.AllConfigs;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static cn.blockforge.generated.createareofreight.block.PrivateRedstoneBlock.*;

public final class PrivateRedstoneEntity extends BlockEntity implements BlockEntitySubLevelActor, IHaveGoggleInformation {
    public static final int MAX_RANGE = 256;
    public static final int MAX_KEY = 348;
    private static final int OWNER_NAME_REFRESH_TICKS = 1200;
    private final ItemStack[] frequencies = {ItemStack.EMPTY, ItemStack.EMPTY};
    private final Map<Integer, Binding> bindings = new HashMap<>();
    private final Map<Integer, Transmission> pressed = new HashMap<>();
    private final Set<Integer> heldKeys = new HashSet<>();
    private UUID owner;
    private String ownerName = "";
    private boolean ownerBound;
    private ServerPlayer operator;
    private Channel listening;
    private Transmission transmitting;
    private double receiverDistance = -1;
    private int minRange = 8;
    private int maxRange = 64;
    private int output;
    private long lastTick = Long.MIN_VALUE;
    private Vec3 location;
    private Vec3 forward;
    private Direction sampledFacing;
    private boolean sampledReceiver;
    private int rangeLimit;
    private String typedText = "";

    public record Binding(ItemStack first, ItemStack second) {
        public ItemStack slot(int index) { return index == 0 ? first : second; }
    }

    public PrivateRedstoneEntity(BlockPos pos, BlockState state) {
        super(PrivateRedstone.ENTITY.get(), pos, state);
    }

    public Device device() { return ((PrivateRedstoneBlock) getBlockState().getBlock()).device(); }
    public boolean receives() { return device() != Device.TYPEWRITER && (device() != Device.TERMINAL || getBlockState().getValue(RECEIVER)); }
    public boolean owns(Player player) { return player.getUUID().equals(owner); }
    public int output() { return output; }
    public boolean inUse() { return operator != null; }
    public boolean keyHeld(int key) { return heldKeys.contains(key); }
    public ItemStack frequency(int slot) { return frequencies[slot]; }
    public int minRange() { return minRange; }
    public int maxRange() { return maxRange; }
    public String typedText() { return typedText; }
    public Binding binding(int key) { return bindings.getOrDefault(key, new Binding(ItemStack.EMPTY, ItemStack.EMPTY)); }
    public Map<Integer, Binding> bindings() { return Map.copyOf(bindings); }
    public double receiverDistance() { return receiverDistance; }
    public void setReceiverDistance(double distance) { receiverDistance = distance; }

    public boolean accessible(ServerPlayer player) {
        return owns(player) && !isRemoved() && player.level() == level && player.isAlive()
                && worldCenter().distanceToSqr(player.position()) <= 64
                && FreightRadioRuntime.loadedEntity(player.serverLevel(), worldPosition) == this;
    }

    void setOwner(Player player) {
        UUID id = player.getUUID();
        if (!id.equals(owner)) {
            deactivate();
            owner = id;
            ownerBound = true;
            ownerName = player.getGameProfile().getName();
            setChanged();
            sync();
            refresh();
        } else {
            updateOwnerName(player.getGameProfile().getName());
        }
    }

    private void refreshOwnerName(ServerLevel server) {
        var minecraft = server.getServer();
        ServerPlayer online = minecraft.getPlayerList().getPlayer(owner);
        if (online != null) {
            updateOwnerName(online.getGameProfile().getName());
        } else if (minecraft.getProfileCache() != null) {
            minecraft.getProfileCache().get(owner).map(GameProfile::getName).ifPresent(this::updateOwnerName);
        }
    }

    private void updateOwnerName(String name) {
        if (name.isBlank() || ownerName.equals(name)) return;
        ownerName = name;
        setChanged();
        sync();
    }

    @Override public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        String key = "tooltip.create_aerofreight.private_redstone.";
        Component name = ownerName.isEmpty()
                ? Component.translatable(key + (ownerBound ? "unknown_owner" : "unbound"))
                : Component.literal(ownerName);
        CreateLang.builder().add(Component.translatable(key + "owner", name)).forGoggles(tooltip);
        return true;
    }

    public void setFrequency(int index, ItemStack value) {
        ItemStack item = value.copyWithCount(1);
        if (ItemStack.matches(frequencies[index], item)) return;
        frequencies[index] = item;
        setChanged();
        sync();
        refresh();
    }

    public void setRange(int min, int max) {
        if (min < 0 || min > max || max > MAX_RANGE || min == minRange && max == maxRange) return;
        minRange = min;
        maxRange = max;
        setChanged();
        sync();
        refresh();
    }

    public void setBinding(int key, ItemStack first, ItemStack second) {
        if (key < 32 || key > MAX_KEY) return;
        release(key);
        bindings.put(key, new Binding(first.copyWithCount(1), second.copyWithCount(1)));
        setChanged();
    }

    public void replaceBindings(List<KeyboardEntry> entries) {
        for (int key : List.copyOf(heldKeys)) release(key);
        bindings.clear();
        for (KeyboardEntry entry : entries) {
            setBinding(entry.getGLFWKeyCode(), entry.getFirstAsItemStack(), entry.getSecondAsItemStack());
        }
        setChanged();
    }

    public void copyController(ItemStack stack, java.util.List<Integer> keys) {
        var slots = PrivateControllerItem.frequencies(stack);
        for (int i = 0; i < keys.size(); i++) {
            int key = keys.get(i);
            ItemStack first = slots.getStackInSlot(i * 2);
            ItemStack second = slots.getStackInSlot(i * 2 + 1);
            if (first.isEmpty() && second.isEmpty()) {
                release(key);
                if (bindings.remove(key) != null) setChanged();
            } else setBinding(key, first, second);
        }
    }

    public Vec3 worldCenter() {
        Vec3 center = Vec3.atCenterOf(worldPosition);
        var body = Sable.HELPER.getContaining(this);
        return body == null ? center : body.logicalPose().transformPosition(center);
    }

    public void tick() {
        if (!(level instanceof ServerLevel server) || lastTick == server.getGameTime()) return;
        long previous = lastTick;
        lastTick = server.getGameTime();
        if (previous == Long.MIN_VALUE || sampledFacing != getBlockState().getValue(FACING)
                || sampledReceiver != getBlockState().getValue(RECEIVER)) refresh();
        if (owner != null && (previous == Long.MIN_VALUE
                || Math.floorMod(lastTick + worldPosition.hashCode(), OWNER_NAME_REFRESH_TICKS) == 0)) {
            refreshOwnerName(server);
        }
        if (operator != null && (!accessible(operator) || operator.hasDisconnected()
                || operator.containerMenu != operator.inventoryMenu)) stopUse();
        if (lastTick % 4 == 0 && (Sable.HELPER.getContaining(this) != null
                || listening != null && rangeLimit != AllConfigs.server().logistics.linkRange.get())) refresh();
    }

    @Override public void sable$tick(ServerSubLevel body) { tick(); }

    public void refresh() {
        if (!(level instanceof ServerLevel server) || isRemoved()) return;
        location = worldCenter();
        Direction facing = getBlockState().getValue(FACING);
        sampledFacing = facing;
        sampledReceiver = getBlockState().getValue(RECEIVER);
        Vec3 normal = Vec3.atLowerCornerOf(facing.getNormal());
        var body = Sable.HELPER.getContaining(this);
        forward = body == null ? normal : body.logicalPose().transformPosition(Vec3.atCenterOf(worldPosition).add(normal)).subtract(location).normalize();
        rangeLimit = AllConfigs.server().logistics.linkRange.get();
        if (device() == Device.TYPEWRITER) {
            for (Transmission tx : pressed.values()) PrivateRedstoneNetwork.update(server, tx, location, 15);
            setPowered(inUse());
            return;
        }
        Channel channel = owner == null ? null : Channel.of(owner, frequencies[0], frequencies[1]);
        boolean receives = receives();
        if (receives && transmitting != null) {
            PrivateRedstoneNetwork.remove(server, transmitting);
            transmitting = null;
        }
        if (listening != null && (!receives || !listening.equals(channel))) {
            PrivateRedstoneNetwork.unlisten(server, listening, this);
            listening = null;
            acceptSignal(0);
        }
        if (receives && channel != null) {
            if (listening == null) {
                listening = channel;
                PrivateRedstoneNetwork.listen(server, channel, this);
            }
            PrivateRedstoneNetwork.refreshReceiver(server, channel, this);
        } else if (receives) {
            acceptSignal(0);
        } else {
            int power = channel != null ? FreightRadioRuntime.redstonePower(server, worldPosition) : 0;
            if (transmitting != null && (power == 0 || !transmitting.channel().equals(channel))) {
                PrivateRedstoneNetwork.remove(server, transmitting);
                transmitting = null;
            }
            if (power > 0) {
                if (transmitting == null) {
                    transmitting = new Transmission(channel, location, power);
                    PrivateRedstoneNetwork.add(server, transmitting);
                } else PrivateRedstoneNetwork.update(server, transmitting, location, power);
            }
            setPowered(power > 0);
        }
    }

    public int signalFrom(Vec3 source, int power) {
        if (location == null) return 0;
        Vec3 offset = source.subtract(location);
        double distance = offset.length();
        return switch (device()) {
            case DIRECTIONAL -> distance > rangeLimit ? 0 : directionalStrength(forward, offset, distance, power);
            case MODULATING -> distance > maxRange ? 0 : distance <= minRange ? power
                    : (int) Math.ceil(power * (maxRange - distance) / (maxRange - minRange));
            default -> distance < rangeLimit ? power : 0;
        };
    }

    private static int directionalStrength(Vec3 forward, Vec3 offset, double distance, int power) {
        if (distance < 1.0e-7) return power;
        double cos = Math.clamp(forward.dot(offset) / distance, -1, 1);
        return cos <= 1.0e-9 ? 0 : (int) Math.ceil(power * Math.asin(cos) * 2 / Math.PI);
    }

    public void acceptSignal(int value) {
        if (level == null || isRemoved()) return;
        if (output == value) {
            setPowered(value > 0);
            return;
        }
        output = value;
        setPowered(value > 0);
        if (level.getBlockEntity(worldPosition) != this) return;
        Block block = getBlockState().getBlock();
        level.updateNeighborsAt(worldPosition, block);
        level.updateNeighborsAt(worldPosition.relative(getBlockState().getValue(FACING).getOpposite()), block);
    }

    public void toggleUse(ServerPlayer player) {
        if (!accessible(player)) return;
        if (operator == player) {
            stopUse();
        } else {
            PrivateRedstonePackets.stopTypewriter(player);
            operator = player;
            PrivateRedstonePackets.startTypewriter(player, this);
            setPowered(true);
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    public boolean operatedBy(ServerPlayer player) { return operator == player && accessible(player); }

    public void key(ServerPlayer player, int key, boolean down) {
        if (!operatedBy(player) || key < 32 || key > MAX_KEY) return;
        if (!down) {
            release(key);
            return;
        }
        Binding binding = bindings.get(key);
        if (binding == null || !heldKeys.add(key)) return;
        if (key == 259 && !typedText.isEmpty()) typedText = typedText.substring(0, typedText.length() - 1);
        else if (key < 127) {
            typedText += (char) key;
            if (typedText.length() > 24) typedText = typedText.substring(1);
        }
        var tx = new Transmission(Channel.of(owner, binding.first(), binding.second()), worldCenter(), 15);
        pressed.put(key, tx);
        PrivateRedstoneNetwork.add(player.serverLevel(), tx);
        SimSoundEvents.LINKED_TYPEWRITER_TAP.play(level, null, worldCenter(), 1, 1);
        sync();
    }

    private void release(int key) {
        if (!heldKeys.remove(key)) return;
        Transmission tx = pressed.remove(key);
        if (tx != null && level instanceof ServerLevel server) PrivateRedstoneNetwork.remove(server, tx);
        if (level instanceof ServerLevel && !isRemoved()) SimSoundEvents.LINKED_TYPEWRITER_UNTAP.play(level, null, worldCenter(), 1, 1);
        sync();
    }

    public void stopUse() {
        if (operator == null) return;
        ServerPlayer old = operator;
        operator = null;
        PrivateRedstonePackets.endTypewriter(old, this);
        if (level instanceof ServerLevel server) {
            for (Transmission tx : pressed.values()) PrivateRedstoneNetwork.remove(server, tx);
            pressed.clear();
            heldKeys.clear();
            setPowered(false);
            if (!isRemoved()) {
                SimSoundEvents.LINKED_TYPEWRITER_DING.play(level, null, worldCenter(), 1, 1);
                sync();
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
    }

    private void setPowered(boolean powered) {
        if (level != null && !isRemoved() && getBlockState().getValue(POWERED) != powered
                && level.getBlockEntity(worldPosition) == this) {
            level.setBlock(worldPosition, getBlockState().setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        }
    }

    private void deactivate() {
        if (!(level instanceof ServerLevel server)) return;
        stopUse();
        if (listening != null) PrivateRedstoneNetwork.unlisten(server, listening, this);
        if (transmitting != null) PrivateRedstoneNetwork.remove(server, transmitting);
        listening = null;
        transmitting = null;
        output = 0;
        lastTick = Long.MIN_VALUE;
    }

    @Override public void setRemoved() {
        super.setRemoved();
        deactivate();
    }

    @Override public void onChunkUnloaded() {
        deactivate();
        super.onChunkUnloaded();
    }

    private void sync() {
        if (level instanceof ServerLevel && !isRemoved()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) {
            tag.putUUID("Owner", owner);
            if (!ownerName.isEmpty()) tag.putString("OwnerName", ownerName);
        }
        for (int i = 0; i < 2; i++) tag.put("Frequency" + i, frequencies[i].saveOptional(registries));
        tag.putInt("MinRange", minRange);
        tag.putInt("MaxRange", maxRange);
        ListTag keys = new ListTag();
        bindings.forEach((key, binding) -> {
            CompoundTag entry = new CompoundTag();
            entry.putInt("Key", key);
            entry.put("First", binding.first().saveOptional(registries));
            entry.put("Second", binding.second().saveOptional(registries));
            keys.add(entry);
        });
        if (!keys.isEmpty()) tag.put("Bindings", keys);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerBound = owner != null;
        ownerName = ownerBound ? tag.getString("OwnerName") : "";
        readFrequencies(tag, registries);
        maxRange = tag.contains("MaxRange", Tag.TAG_INT) ? Math.clamp(tag.getInt("MaxRange"), 0, MAX_RANGE) : 64;
        minRange = tag.contains("MinRange", Tag.TAG_INT) ? Math.clamp(tag.getInt("MinRange"), 0, maxRange) : 8;
        bindings.clear();
        for (Tag saved : tag.getList("Bindings", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) saved;
            int key = entry.getInt("Key");
            if (key >= 32 && key <= MAX_KEY) bindings.put(key, new Binding(
                    ItemStack.parseOptional(registries, entry.getCompound("First")),
                    ItemStack.parseOptional(registries, entry.getCompound("Second"))));
        }
    }

    private void readFrequencies(CompoundTag tag, HolderLookup.Provider registries) {
        for (int i = 0; i < 2; i++) frequencies[i] = ItemStack.parseOptional(registries, tag.getCompound("Frequency" + i));
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("OwnerBound", ownerBound);
        if (!ownerName.isEmpty()) tag.putString("OwnerName", ownerName);
        for (int i = 0; i < 2; i++) tag.put("Frequency" + i, frequencies[i].saveOptional(registries));
        tag.putIntArray("Held", heldKeys.stream().mapToInt(Integer::intValue).toArray());
        if (device() == Device.MODULATING) {
            tag.putInt("MinRange", minRange);
            tag.putInt("MaxRange", maxRange);
        }
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this, (entity, registries) -> getUpdateTag(registries));
    }

    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        ownerBound = tag.getBoolean("OwnerBound");
        ownerName = ownerBound ? tag.getString("OwnerName") : "";
        readFrequencies(tag, registries);
        if (device() == Device.MODULATING && tag.contains("MaxRange", Tag.TAG_INT)) {
            maxRange = Math.clamp(tag.getInt("MaxRange"), 0, MAX_RANGE);
            minRange = Math.clamp(tag.getInt("MinRange"), 0, maxRange);
        }
        heldKeys.clear();
        for (int key : tag.getIntArray("Held")) heldKeys.add(key);
    }

    @Override public void onDataPacket(net.minecraft.network.Connection connection, ClientboundBlockEntityDataPacket packet,
                                       HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
    }
}
