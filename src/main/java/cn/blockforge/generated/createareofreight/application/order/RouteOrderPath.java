// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.order;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Frozen path and destination core identity for an order that survives route edits. */
public record RouteOrderPath(UUID routeId, UUID destinationStationId, List<BlockPos> stops, boolean outbound,
                             StopRole destinationRole) {
    public static final int MAX_STOPS = 32;
    public enum StopRole { INTERMEDIATE, START, END }

    public RouteOrderPath {
        stops = List.copyOf(stops);
        if (stops.size() < 2 || stops.size() > MAX_STOPS) throw new IllegalArgumentException("Invalid route path length");
    }

    public void save(CompoundTag order) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Id", routeId);
        tag.putUUID("DestinationStation", destinationStationId);
        tag.putLongArray("Stops", stops.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putBoolean("Outbound", outbound);
        tag.putByte("DestinationRole", (byte) destinationRole.ordinal());
        order.put("RoutePath", tag);
    }

    public static RouteOrderPath load(CompoundTag order) {
        CompoundTag tag = order.getCompound("RoutePath");
        long[] points = tag.getLongArray("Stops");
        if (!tag.hasUUID("Id") || !tag.hasUUID("DestinationStation") || points.length < 2 || points.length > MAX_STOPS) return null;
        return new RouteOrderPath(tag.getUUID("Id"), tag.getUUID("DestinationStation"),
                Arrays.stream(points).mapToObj(BlockPos::of).toList(), tag.getBoolean("Outbound"),
                role(tag.getByte("DestinationRole")));
    }

    public static void write(FriendlyByteBuf buffer, RouteOrderPath path) {
        buffer.writeBoolean(path != null);
        if (path == null) return;
        buffer.writeUUID(path.routeId());
        buffer.writeUUID(path.destinationStationId());
        buffer.writeBoolean(path.outbound());
        buffer.writeByte(path.destinationRole().ordinal());
        buffer.writeCollection(path.stops(), (output, pos) -> output.writeBlockPos(pos));
    }

    public static RouteOrderPath read(FriendlyByteBuf buffer) {
        if (!buffer.readBoolean()) return null;
        UUID route = buffer.readUUID();
        UUID destination = buffer.readUUID();
        boolean outbound = buffer.readBoolean();
        StopRole destinationRole = role(buffer.readUnsignedByte());
        return new RouteOrderPath(route, destination, buffer.readCollection(
                FriendlyByteBuf.limitValue(java.util.ArrayList::new, MAX_STOPS), input -> input.readBlockPos()), outbound, destinationRole);
    }

    private static StopRole role(int index) {
        return index == 1 ? StopRole.START : index == 2 ? StopRole.END : StopRole.INTERMEDIATE;
    }
}
