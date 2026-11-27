// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.network;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.RouteStationData;
import cn.blockforge.generated.createareofreight.block.DispatchStationMenu;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationMenu;
import cn.blockforge.generated.createareofreight.block.RouteDispatchStationMenu;
import cn.blockforge.generated.createareofreight.item.FreightManifestMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.Map;
import java.util.WeakHashMap;

public final class RoutePackets {
    public static final int SELECT = 0, SAVE = 1, DELETE = 2, ACCEPT = 3, MANIFEST = 4, MAP = 5, EDITOR_DATA = 6;
    public static final int CLEAR_CARGO = 7, SUBMIT = 10, DISCARD_OFFER = 11, HISTORY = 12;
    private static final Map<ServerPlayer, Long> LAST_MAP_REQUEST = new WeakHashMap<>();

    private RoutePackets() {}

    public record Request(int menu, int action, CompoundTag data) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "route_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (buffer, value) -> { buffer.writeVarInt(value.menu); buffer.writeByte(value.action); buffer.writeNbt(value.data); },
                buffer -> new Request(buffer.readVarInt(), buffer.readUnsignedByte(), buffer.readNbt()));
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Update(int menu, boolean map, CompoundTag data) implements CustomPacketPayload {
        public static final Type<Update> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "route_update"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Update> CODEC = StreamCodec.of(
                (buffer, value) -> { buffer.writeVarInt(value.menu); buffer.writeBoolean(value.map); buffer.writeNbt(value.data); },
                buffer -> new Update(buffer.readVarInt(), buffer.readBoolean(), buffer.readNbt()));
        @Override public Type<Update> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Request.TYPE, Request.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) handle(player, payload);
        })).playToClient(Update.TYPE, Update.CODEC, (payload, context) -> context.enqueueWork(() ->
                cn.blockforge.generated.createareofreight.client.RouteMapClient.handle(payload)));
    }

    private static void handle(ServerPlayer player, Request request) {
        var menu = player.containerMenu;
        var tag = request.data();
        if (tag == null || menu.containerId != request.menu() || !menu.stillValid(player)) return;
        if (request.action() != MAP) {
            if (menu instanceof RouteDispatchStationMenu route) route.handle(player, request.action(), tag);
            return;
        }
        if (!(menu instanceof RouteDispatchStationMenu || menu instanceof DispatchStationMenu
                || menu instanceof PlayerDispatchStationMenu || menu instanceof FreightManifestMenu)) return;
        long now = player.serverLevel().getServer().getTickCount();
        if (now - LAST_MAP_REQUEST.getOrDefault(player, -30L) < 10L) return;
        LAST_MAP_REQUEST.put(player, now);
        int minX = tag.getInt("MinX"), minZ = tag.getInt("MinZ");
        int maxX = tag.getInt("MaxX"), maxZ = tag.getInt("MaxZ");
        if (minX > maxX || minZ > maxZ || minX < -30000000 || minZ < -30000000 || maxX > 30000000 || maxZ > 30000000) return;
        var level = player.serverLevel();
        var rows = new ListTag();
        for (var route : RouteStationData.get(level).mapRoutes(level, player.getUUID(), tag.getBoolean("Others"), minX, minZ, maxX, maxZ))
            rows.add(mapEntry(level, route));
        var response = new CompoundTag();
        response.put("Routes", rows);
        response.putLongArray("PublicStations", PlayerStationData.get(level)
                .publicPlayerRouteStationsIn(minX, minZ, maxX, maxZ, 256).stream().mapToLong(BlockPos::asLong).toArray());
        response.putBoolean("Others", tag.getBoolean("Others"));
        PacketDistributor.sendToPlayer(player, new Update(menu.containerId, true, response));
    }

    public static CompoundTag mapEntry(ServerLevel level, RouteStationData.Definition route) {
        var row = new CompoundTag();
        row.putUUID("Id", route.id()); row.putUUID("Owner", route.owner()); row.putString("Name", route.name());
        var server = level.getServer();
        var online = server.getPlayerList().getPlayer(route.owner());
        String ownerName = online != null ? online.getGameProfile().getName() : route.ownerName();
        var cache = server.getProfileCache();
        if (online == null && cache != null)
            ownerName = cache.get(route.owner()).map(com.mojang.authlib.GameProfile::getName).orElse(ownerName);
        row.putString("OwnerName", ownerName);
        row.putLongArray("Stops", route.stops().stream().map(RouteStationData.Stop::position).mapToLong(BlockPos::asLong).toArray());
        return row;
    }
}
