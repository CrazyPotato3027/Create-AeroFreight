// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.network;

import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.application.order.RouteOrderPath;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Read-only, same-dimension map data for the viewing player's accepted orders. */
public record AcceptedOrderMapPoints(String id, BlockPos destination, RouteOrderPath routePath) {
    public AcceptedOrderMapPoints(String id, BlockPos destination) { this(id, destination, null); }
    private static final int MAX_ID_LENGTH = 64;

    private static List<AcceptedOrderMapPoints> collect(CompoundTag playerData, ResourceLocation dimension) {
        var saved = playerData.getList(DispatchStationBlock.ACTIVE_ORDERS, Tag.TAG_COMPOUND);
        String dimensionId = dimension.toString();
        var points = new ArrayList<AcceptedOrderMapPoints>();
        for (int i = 0; i < Math.min(saved.size(), StationWorldData.MAX_SYNC_ORDERS); i++) {
            CompoundTag order = saved.getCompound(i);
            if (!dimensionId.equals(order.getString("OrderDimension"))) continue;
            String id = order.getString("Id");
            if (id.isBlank() || id.length() > MAX_ID_LENGTH
                    || !order.contains("DestinationX", Tag.TAG_ANY_NUMERIC)
                    || !order.contains("DestinationY", Tag.TAG_ANY_NUMERIC)
                    || !order.contains("DestinationZ", Tag.TAG_ANY_NUMERIC)) continue;
            points.add(new AcceptedOrderMapPoints(id, new BlockPos(order.getInt("DestinationX"),
                    order.getInt("DestinationY"), order.getInt("DestinationZ")), RouteOrderPath.load(order)));
        }
        return points;
    }

    public static net.minecraft.nbt.ListTag writeTag(CompoundTag playerData, ResourceLocation dimension) {
        var rows = new net.minecraft.nbt.ListTag();
        for (var point : collect(playerData, dimension)) {
            var entry = new CompoundTag();
            entry.putString("Id", point.id());
            entry.putLong("Destination", point.destination().asLong());
            if (point.routePath() != null) point.routePath().save(entry);
            rows.add(entry);
        }
        return rows;
    }

    public static List<AcceptedOrderMapPoints> readTag(net.minecraft.nbt.ListTag rows) {
        var points = new ArrayList<AcceptedOrderMapPoints>();
        for (int i = 0; i < Math.min(rows.size(), StationWorldData.MAX_SYNC_ORDERS); i++) {
            var entry = rows.getCompound(i);
            points.add(new AcceptedOrderMapPoints(entry.getString("Id"), BlockPos.of(entry.getLong("Destination")), RouteOrderPath.load(entry)));
        }
        return List.copyOf(points);
    }

    public static void write(FriendlyByteBuf buffer, CompoundTag playerData, ResourceLocation dimension) {
        var points = collect(playerData, dimension);
        buffer.writeVarInt(points.size());
        for (var point : points) {
            buffer.writeUtf(point.id(), MAX_ID_LENGTH);
            buffer.writeBlockPos(point.destination());
            RouteOrderPath.write(buffer, point.routePath());
        }
    }

    public static List<AcceptedOrderMapPoints> read(FriendlyByteBuf buffer) {
        if (!buffer.isReadable()) return List.of();
        int count = buffer.readVarInt();
        if (count < 0 || count > StationWorldData.MAX_SYNC_ORDERS) {
            throw new IllegalArgumentException("Invalid accepted order map point count: " + count);
        }
        var points = new ArrayList<AcceptedOrderMapPoints>(count);
        for (int i = 0; i < count; i++) {
            points.add(new AcceptedOrderMapPoints(buffer.readUtf(MAX_ID_LENGTH), buffer.readBlockPos(), RouteOrderPath.read(buffer)));
        }
        return List.copyOf(points);
    }
}
