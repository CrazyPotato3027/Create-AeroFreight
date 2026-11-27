// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.order;

import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.StationWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Shared calculations used by every pending-order creation path. */
public final class FreightOrderRules {
    private FreightOrderRules() {
    }

    public static int horizontalDistanceBlocks(int dx, int dz) {
        return Math.max(1, (int) Math.ceil(Math.sqrt((double) dx * dx + (double) dz * dz)));
    }

    public static long timeLimitTicks(int distanceBlocks) {
        return StationWorldData.EXPRESS_TIME_BASE_TICKS
                + (long) distanceBlocks * StationWorldData.EXPRESS_TIME_PER_CHUNK_TICKS;
    }

    public static int rewardScalePercent(int dx, int dz) {
        return rewardScalePercent(Math.sqrt((double) dx * dx + (double) dz * dz));
    }

    public static int rewardScalePercent(double distance) {
        return 100 + Math.max(1, (int) Math.ceil(distance / 50.0D)) * 2;
    }

    public static int scaledPayout(long base, int scalePercent) {
        return positiveInt(Math.round((double) base * scalePercent / 100.0D));
    }

    public static int scaledExperience(int payout, double multiplier, boolean late) {
        int experience = positiveInt(Math.round(payout * multiplier / 6.0D));
        return late ? Math.max(1, experience / 2) : experience;
    }

    public static double integrityRewardMultiplier(double integrity) {
        return Math.max(0.0D, 2.0D * integrity - 1.0D);
    }

    private static int positiveInt(long value) {
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, value));
    }

    public static String destinationName(ServerLevel level, BlockPos destination) {
        PlayerStationData data = PlayerStationData.get(level);
        if (data.routeStationId(destination) != null) return "专线配送站";
        return data.stationAt(destination) != null ? data.stationOwnerName(level, destination) : "野外配送站";
    }
}
