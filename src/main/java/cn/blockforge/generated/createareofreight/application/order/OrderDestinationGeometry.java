// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.order;

import net.minecraft.core.BlockPos;

import java.util.List;

/** Pure horizontal-distance filtering shared by wild and player destination adapters. */
public final class OrderDestinationGeometry {
    private OrderDestinationGeometry() {
    }

    public static long horizontalDistanceSquared(BlockPos first, BlockPos second) {
        long dx = (long) first.getX() - second.getX();
        long dz = (long) first.getZ() - second.getZ();
        return dx * dx + dz * dz;
    }

    public static boolean within(BlockPos source, BlockPos candidate,
                                 int minimumDistance, int maximumDistance,
                                 boolean includeMaximum) {
        return within(source, candidate, minimumDistance, maximumDistance, true, includeMaximum);
    }

    public static boolean within(BlockPos source, BlockPos candidate,
                                 int minimumDistance, int maximumDistance,
                                 boolean includeMinimum, boolean includeMaximum) {
        if (maximumDistance <= minimumDistance) return false;
        long distance = horizontalDistanceSquared(source, candidate);
        long minimum = (long) minimumDistance * minimumDistance;
        long maximum = (long) maximumDistance * maximumDistance;
        return (includeMinimum ? distance >= minimum : distance > minimum)
                && (includeMaximum ? distance <= maximum : distance < maximum);
    }

    public static List<BlockPos> filter(BlockPos source, List<BlockPos> candidates,
                                        int minimumDistance, int maximumDistance,
                                        boolean includeMaximum) {
        return candidates.stream()
                .filter(candidate -> within(source, candidate, minimumDistance, maximumDistance, includeMaximum))
                .toList();
    }
}
