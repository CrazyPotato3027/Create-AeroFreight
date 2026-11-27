// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.network;

import cn.blockforge.generated.createareofreight.ReturnOrderOriginsPayload;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.ResourceIdReader;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Set;

/** Menu-scoped, read-only snapshot of the viewing player's accepted-order origins. */
public record ReturnOrderOrigins(Set<Long> positions) {
    public static final ReturnOrderOrigins EMPTY = new ReturnOrderOrigins(Set.of());

    public ReturnOrderOrigins {
        positions = Set.copyOf(positions);
        if (positions.size() > StationWorldData.MAX_SYNC_ORDERS) {
            throw new IllegalArgumentException("Too many return-order origins");
        }
    }

    public boolean matches(BlockPos destination) {
        return positions.contains(destination.asLong());
    }

    /** Read existing persistence without invoking order maintenance, rewards, or cargo queries. */
    public static ReturnOrderOrigins fromPersistentData(CompoundTag persistent) {
        return fromPersistentData(persistent, null);
    }

    public static ReturnOrderOrigins fromPersistentData(CompoundTag persistent, ResourceLocation dimension) {
        ListTag orders = persistent.getList(DispatchStationBlock.ACTIVE_ORDERS, Tag.TAG_COMPOUND);
        Set<Long> positions = new HashSet<>();
        for (int i = 0; i < orders.size() && i < StationWorldData.MAX_SYNC_ORDERS; i++) {
            CompoundTag order = orders.getCompound(i);
            ResourceLocation orderDimension = ResourceIdReader.parse(order.getString("OrderDimension"));
            if (dimension == null || orderDimension == null || dimension.equals(orderDimension)) addOrigin(positions, order);
        }
        if (orders.isEmpty() && persistent.getBoolean(DispatchStationBlock.ACTIVE_ORDER)) {
            addOrigin(positions, persistent);
        }
        return new ReturnOrderOrigins(positions);
    }

    private static void addOrigin(Set<Long> positions, CompoundTag order) {
        if (order.contains("SourceX", Tag.TAG_ANY_NUMERIC)
                && order.contains("SourceY", Tag.TAG_ANY_NUMERIC)
                && order.contains("SourceZ", Tag.TAG_ANY_NUMERIC)) {
            positions.add(BlockPos.asLong(order.getInt("SourceX"), order.getInt("SourceY"), order.getInt("SourceZ")));
        }
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(positions.size());
        for (long position : positions) buffer.writeLong(position);
    }

    public static ReturnOrderOrigins read(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > StationWorldData.MAX_SYNC_ORDERS) {
            throw new IllegalArgumentException("Invalid return-order origin count: " + count);
        }
        Set<Long> positions = new HashSet<>();
        for (int i = 0; i < count; i++) positions.add(buffer.readLong());
        return new ReturnOrderOrigins(positions);
    }

    public ReturnOrderOrigins sync(ServerPlayer viewer, int containerId, BlockPos stationPos) {
        ReturnOrderOrigins next = fromPersistentData(viewer.getPersistentData(), viewer.level().dimension().location());
        if (!equals(next)) {
            PacketDistributor.sendToPlayer(viewer, new ReturnOrderOriginsPayload(containerId, stationPos, next));
        }
        return next;
    }
}
