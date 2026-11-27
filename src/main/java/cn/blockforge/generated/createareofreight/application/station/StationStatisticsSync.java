// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.StationLikeCooldownData;
import cn.blockforge.generated.createareofreight.StationLikePayload;
import cn.blockforge.generated.createareofreight.StationStatistics;
import cn.blockforge.generated.createareofreight.StationStatisticsPayload;
import cn.blockforge.generated.createareofreight.block.DispatchStationMenu;
import cn.blockforge.generated.createareofreight.block.NearbyDispatchStationAccess;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationMenu;
import cn.blockforge.generated.createareofreight.block.RouteDispatchStationBlock;
import cn.blockforge.generated.createareofreight.block.RouteDispatchStationMenu;
import cn.blockforge.generated.createareofreight.item.FreightManifestMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.LinkedHashSet;
import java.util.Set;

/** Each open menu owns its sync state; no global viewer cache or chunk tickets are needed. */
public final class StationStatisticsSync {
    private long lastTick = Long.MIN_VALUE;
    private CompoundTag lastSnapshot;

    public void sync(ServerPlayer player, boolean force) {
        ServerLevel level = player.serverLevel();
        long tick = level.getGameTime();
        if (!force && lastTick != Long.MIN_VALUE && tick >= lastTick && tick - lastTick < 20L) return;
        lastTick = tick;
        CompoundTag snapshot = snapshot(player);
        if (force || !snapshot.equals(lastSnapshot)) {
            lastSnapshot = snapshot.copy();
            // The deadline is stable: client countdowns do not require resending every announcement each second.
            snapshot.putLong("ServerTimeMillis", System.currentTimeMillis());
            PacketDistributor.sendToPlayer(player, new StationStatisticsPayload(player.containerMenu.containerId, snapshot));
        }
    }

    private static CompoundTag snapshot(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        PlayerStationData data = PlayerStationData.get(level);
        Set<BlockPos> positions = new LinkedHashSet<>();
        CompoundTag snapshot = new CompoundTag();
        if (player.containerMenu instanceof PlayerDispatchStationMenu menu) {
            positions.add(menu.stationPos());
            for (var order : menu.orders()) positions.add(order.order().destination());
        } else if (player.containerMenu instanceof DispatchStationMenu menu) {
            for (var order : menu.orders()) positions.add(order.destination());
        } else if (player.containerMenu instanceof RouteDispatchStationMenu menu && !menu.editorMode()) {
            if (menu.playerOwned()) positions.add(menu.core());
            for (int direction : new int[] {1, -1}) {
                for (var order : menu.selectedOffers(player, direction)) positions.add(order.destination());
            }
        } else if (player.containerMenu instanceof FreightManifestMenu) {
            BlockPos nearby = NearbyDispatchStationAccess.nearestPlayerStation(player);
            if (nearby != null) {
                positions.add(nearby);
                snapshot.putLong("Nearby", nearby.asLong());
            }
        }
        ListTag stations = new ListTag();
        for (BlockPos pos : positions) {
            StationStatistics statistics = data.statisticsAt(level, pos);
            if (statistics != null) stations.add(statistics.save());
        }
        snapshot.put("Stations", stations);
        long now = System.currentTimeMillis();
        long remaining = StationLikeCooldownData.get(level).remainingMillis(player.getUUID(), now);
        snapshot.putLong("CooldownDeadline", remaining == 0 ? 0L : now + remaining);
        return snapshot;
    }

    public static void like(ServerPlayer player, StationLikePayload request) {
        var menu = player.containerMenu;
        if (menu.containerId != request.containerId()
                || !(menu instanceof PlayerDispatchStationMenu || menu instanceof FreightManifestMenu
                    || menu instanceof RouteDispatchStationMenu route && !route.editorMode() && route.playerOwned())
                || !menu.stillValid(player)) return;
        long tick = player.serverLevel().getGameTime();
        CompoundTag persistent = player.getPersistentData();
        String throttle = GeneratedMod.MOD_ID + ":last_like_request_tick";
        long last = persistent.getLong(throttle);
        if (persistent.contains(throttle) && tick >= last && tick - last < 10L) return;
        persistent.putLong(throttle, tick);

        ServerLevel level = player.serverLevel();
        BlockPos pos = request.stationPos();
        boolean correctTarget = switch (menu) {
            case PlayerDispatchStationMenu stationMenu -> stationMenu.mode() == PlayerDispatchStationMenu.MODE_ORDERS
                    && stationMenu.stationPos().equals(pos);
            case RouteDispatchStationMenu route -> route.core().equals(pos);
            default -> pos.equals(NearbyDispatchStationAccess.nearestPlayerStation(player));
        };
        var data = PlayerStationData.get(level);
        StationStatistics statistics = data.statisticsAt(level, pos);
        if (!correctTarget || statistics == null || !statistics.stationId().equals(request.stationId())
                || !level.hasChunkAt(pos) || !RouteDispatchStationBlock.isPlayerOwnedStation(level.getBlockState(pos))) {
            feedback(player, "station_like_target_changed", true);
        } else if (statistics.owner().equals(player.getUUID())) {
            feedback(player, "station_like_self", true);
        } else {
            var cooldown = StationLikeCooldownData.get(level);
            long now = System.currentTimeMillis();
            long remaining = cooldown.remainingMillis(player.getUUID(), now);
            if (remaining > 0) {
                feedback(player, "station_like_cooldown", true, (remaining + 59_999L) / 60_000L);
            } else if (data.addLike(pos, request.stationId(), player.getUUID())) {
                cooldown.recordLike(player.getUUID(), now);
                feedback(player, "station_like_success", false, statistics.ownerName(), data.likeCount(pos));
            } else {
                feedback(player, "station_like_target_changed", true);
            }
        }
        new StationStatisticsSync().sync(player, true);
    }

    private static void feedback(ServerPlayer player, String key, boolean error, Object... args) {
        player.displayClientMessage(Component.translatable("message.create_aerofreight." + key, args)
                .withStyle(error ? ChatFormatting.RED : ChatFormatting.YELLOW), false);
    }
}
