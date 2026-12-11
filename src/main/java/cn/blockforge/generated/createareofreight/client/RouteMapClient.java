// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.block.RouteDispatchStationMenu;
import cn.blockforge.generated.createareofreight.infrastructure.network.RoutePackets;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public final class RouteMapClient {
    record Line(UUID id, UUID owner, String ownerName, String name, List<BlockPos> stops) {}
    record MapView(List<Line> lines, List<BlockPos> publicStations) {
        private static final MapView EMPTY = new MapView(List.of(), List.of());
    }

    private static MapView snapshot = MapView.EMPTY;
    private static ClientLevel level;
    private static AbstractContainerMenu menu;
    private static long requestAfter;

    private RouteMapClient() {}

    static MapView visible(Minecraft minecraft, StationOrderMap.Viewport view) {
        if (minecraft.player == null || minecraft.level == null) return MapView.EMPTY;
        if (level != minecraft.level || menu != minecraft.player.containerMenu) {
            level = minecraft.level;
            menu = minecraft.player.containerMenu;
            snapshot = MapView.EMPTY;
            requestAfter = 0;
        }
        boolean others = ClientRouteStore.showOtherRoutes();
        long now = Util.getMillis();
        if (now >= requestAfter) {
            requestAfter = now + 1000L;
            var data = new CompoundTag();
            var bounds = view.worldBounds(minecraft.level.getMinBuildHeight(), minecraft.level.getMaxBuildHeight());
            data.putInt("MinX", Math.clamp((int) Math.floor(bounds.minX()), -30000000, 30000000));
            data.putInt("MinZ", Math.clamp((int) Math.floor(bounds.minZ()), -30000000, 30000000));
            data.putInt("MaxX", Math.clamp((int) Math.ceil(bounds.maxX()), -30000000, 30000000));
            data.putInt("MaxZ", Math.clamp((int) Math.ceil(bounds.maxZ()), -30000000, 30000000));
            data.putBoolean("Others", others);
            PacketDistributor.sendToServer(new RoutePackets.Request(menu.containerId, RoutePackets.MAP, data));
        }
        return others ? snapshot : new MapView(snapshot.lines().stream()
                .filter(line -> line.owner().equals(minecraft.player.getUUID())).toList(), snapshot.publicStations());
    }

    static void toggle() {
        ClientRouteStore.toggleOtherRoutes();
        requestAfter = 0;
    }

    static void clear() {
        menu = null;
        level = null;
        snapshot = MapView.EMPTY;
        requestAfter = 0;
    }

    public static void handle(RoutePackets.Update packet) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.player.containerMenu.containerId != packet.menu()) return;
        var data = packet.data();
        if (packet.map()) {
            if (minecraft.level != level || minecraft.player.containerMenu != menu
                    || data.getBoolean("Others") != ClientRouteStore.showOtherRoutes()) return;
            var result = new ArrayList<Line>();
            for (Tag raw : data.getList("Routes", Tag.TAG_COMPOUND)) {
                var row = (CompoundTag) raw;
                result.add(new Line(row.getUUID("Id"), row.getUUID("Owner"), row.getString("OwnerName"), row.getString("Name"),
                        Arrays.stream(row.getLongArray("Stops")).mapToObj(BlockPos::of).toList()));
            }
            snapshot = new MapView(List.copyOf(result),
                    Arrays.stream(data.getLongArray("PublicStations")).limit(256).mapToObj(BlockPos::of).toList());
        } else if (minecraft.player.containerMenu instanceof RouteDispatchStationMenu station) {
            if (data.getBoolean("EditorData")) {
                if (minecraft.screen instanceof RouteDispatchStationScreen screen) screen.editorData(data);
            } else if (data.contains("Error")) {
                String error = data.getString("Error");
                if (station.editorMode() && minecraft.screen instanceof RouteDispatchStationScreen screen) {
                    if (error.equals("editor_offline")) {
                        String name = data.getString("Player");
                        screen.editorError(error, name.isBlank()
                                ? Component.translatable("screen.create_aerofreight.route_station.unknown_player") : name);
                    } else screen.editorError(error);
                }
                else minecraft.player.displayClientMessage(Component.translatable("message.create_aerofreight.route." + error), false);
            }
            else if (data.getBoolean("Saved")) {
                if (minecraft.screen instanceof RouteDispatchStationScreen screen) screen.saved();
            } else station.applySnapshot(data);
        }
    }
}
