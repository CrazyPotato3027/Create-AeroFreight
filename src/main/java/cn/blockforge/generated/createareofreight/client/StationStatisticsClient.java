// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.OrderIntroduction;
import cn.blockforge.generated.createareofreight.StationLikePayload;
import cn.blockforge.generated.createareofreight.StationStatistics;
import cn.blockforge.generated.createareofreight.StationStatisticsPayload;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;

/** Stores only the current menu's server snapshot; never consults client configuration. */
public final class StationStatisticsClient {
    private static java.lang.ref.WeakReference<AbstractContainerMenu> snapshotMenu = new java.lang.ref.WeakReference<>(null);
    private static Map<BlockPos, StationStatistics> stations = Map.of();
    private static BlockPos nearby;
    private static long cooldownUntil;
    private static long pendingUntil;

    private StationStatisticsClient() {}

    public static void accept(StationStatisticsPayload payload) {
        var player = Minecraft.getInstance().player;
        if (player == null || player.containerMenu.containerId != payload.containerId()) return;
        snapshotMenu = new java.lang.ref.WeakReference<>(player.containerMenu);
        Map<BlockPos, StationStatistics> updated = new HashMap<>();
        var entries = payload.snapshot().getList("Stations", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size() && i < 16; i++) {
            StationStatistics statistics = StationStatistics.load(entries.getCompound(i));
            updated.put(statistics.position(), statistics);
        }
        stations = Map.copyOf(updated);
        nearby = payload.snapshot().contains("Nearby", Tag.TAG_LONG)
                ? BlockPos.of(payload.snapshot().getLong("Nearby")) : null;
        cooldownUntil = Util.getMillis() + Math.max(0L, Math.min(3_600_000L,
                payload.snapshot().getLong("CooldownDeadline") - payload.snapshot().getLong("ServerTimeMillis")));
        pendingUntil = 0;
    }

    public static StationStatistics at(AbstractContainerMenu menu, BlockPos pos) {
        return snapshotMenu.get() == menu && pos != null ? stations.get(pos) : null;
    }

    public static StationStatistics nearby(AbstractContainerMenu menu) { return at(menu, nearby); }

    public static long remainingSeconds(AbstractContainerMenu menu) {
        return snapshotMenu.get() == menu ? Math.max(0L, (cooldownUntil - Util.getMillis() + 999L) / 1000L) : 0;
    }

    public static boolean canLike(AbstractContainerMenu menu, StationStatistics statistics) {
        var player = Minecraft.getInstance().player;
        return snapshotMenu.get() == menu && statistics != null && player != null
                && !statistics.owner().equals(player.getUUID()) && statistics.likes() < Long.MAX_VALUE
                && remainingSeconds(menu) == 0 && Util.getMillis() >= pendingUntil;
    }

    public static void like(AbstractContainerMenu menu, StationStatistics statistics) {
        if (!canLike(menu, statistics)) return;
        pendingUntil = Util.getMillis() + 2_000L;
        PacketDistributor.sendToServer(new StationLikePayload(menu.containerId, statistics.position(), statistics.stationId()));
    }

    public static Component likeLabel(AbstractContainerMenu menu, boolean nearbyButton) {
        long seconds = remainingSeconds(menu);
        return seconds > 0 ? Component.translatable("screen.create_aerofreight.station_like_wait",
                String.format(java.util.Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60))
                : Component.translatable(nearbyButton ? "screen.create_aerofreight.like_nearby_station"
                : "screen.create_aerofreight.station_like");
    }

    public static Component likeTooltip(AbstractContainerMenu menu, StationStatistics statistics) {
        if (statistics == null) return Component.translatable("screen.create_aerofreight.station_like_no_target");
        var player = Minecraft.getInstance().player;
        if (player != null && statistics.owner().equals(player.getUUID()))
            return Component.translatable("message.create_aerofreight.station_like_self");
        return Component.translatable("screen.create_aerofreight.station_like_target", statistics.ownerName(),
                statistics.position().getX(), statistics.position().getY(), statistics.position().getZ());
    }

    /** A destination removed from a complete live snapshot must not retain an obsolete announcement. */
    public static StationStatistics announcement(AbstractContainerMenu menu, BlockPos destination, OrderIntroduction fallback) {
        StationStatistics current = at(menu, destination);
        if (current != null || snapshotMenu.get() == menu) return current;
        if (fallback.destinationStationAnnouncement().isBlank()) return null;
        return new StationStatistics(destination, new java.util.UUID(0, 0), new java.util.UUID(0, 0),
                fallback.destinationStationName(), 0, 0, false, false, fallback.destinationStationAnnouncement());
    }
}
