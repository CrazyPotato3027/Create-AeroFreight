// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.infrastructure.minecraft.WildStationTemplateService;

import java.util.function.IntBinaryOperator;

final class FreightStationTerrain {
    static final int MAX_SLOPE = 3;
    /** 超过此高差时，抬高平台也会变成不合适的悬空站点。 */
    static final int MAX_FLOATING_TERRAIN_DELTA = 16;
    /** 平滑石地基最多向下填补的高度，避免空岛下方生成过长的实体柱。 */
    static final int SUPPORT_DEPTH = 6;
    /** 崎岖地形兜底时把平台抬到最高承重点上方，再由地基补齐空隙。 */
    static final int FLOATING_CLEARANCE = 2;
    /** 从货运平台基准高度向上保持无阻挡的空间。 */
    static final int CLEARANCE_HEIGHT = 20;
    /** 空岛边缘允许少量平台悬挑，但主体必须拥有足够的实际地面支撑。 */
    private static final int MIN_SUPPORTED_PERCENT = 65;
    private static final int CORE_MIN_X = -1;
    private static final int CORE_MAX_X = 1;
    private static final int CORE_MIN_Z = -2;
    private static final int CORE_MAX_Z = 2;
    private static final int[][] PROBE_OFFSETS = {
            {0, 0}, {-1, -2}, {1, -2}, {-1, 2}, {1, 2},
            {-3, -8}, {3, -8}, {-3, 4}, {3, 4}
    };

    private FreightStationTerrain() {}

    /**
     * 邻近落点搜索的廉价预检。中心和核心采样点必须接触岛面，外围允许落入虚空；
     * 通过后才执行完整的 7x17 占地检查，避免为纯虚空候选计算数百次高度噪声。
     */
    static boolean isPromising(IntBinaryOperator surfaceHeight, IntBinaryOperator solidHeight,
                               int centerX, int centerZ, int minBuildHeight, int maxBuildHeight) {
        int supported = 0;
        for (int i = 0; i < PROBE_OFFSETS.length; i++) {
            int x = centerX + PROBE_OFFSETS[i][0];
            int z = centerZ + PROBE_OFFSETS[i][1];
            int surface = surfaceHeight.applyAsInt(x, z);
            int solid = solidHeight.applyAsInt(x, z);
            boolean hasSupport = isSupported(surface, solid, minBuildHeight, maxBuildHeight);
            if (i == 0 && !hasSupport) return false;
            if (hasSupport) supported++;
        }
        return supported >= 5;
    }

    static boolean isPromising(IntBinaryOperator surfaceHeight, IntBinaryOperator solidHeight,
                               int centerX, int centerZ, int minBuildHeight, int maxBuildHeight,
                               WildStationTemplateService.Layout layout) {
        int[][] probes = {
                {0, 0},
                {layout.minXOffset(), layout.minZOffset()}, {layout.maxXOffset(), layout.minZOffset()},
                {layout.minXOffset(), layout.maxZOffset()}, {layout.maxXOffset(), layout.maxZOffset()}
        };
        int supported = 0;
        for (int i = 0; i < probes.length; i++) {
            int surface = surfaceHeight.applyAsInt(centerX + probes[i][0], centerZ + probes[i][1]);
            int solid = solidHeight.applyAsInt(centerX + probes[i][0], centerZ + probes[i][1]);
            boolean present = isSupported(surface, solid, minBuildHeight, maxBuildHeight);
            if (i == 0 && !present) return false;
            if (present) supported++;
        }
        return supported >= 3;
    }

    static int surfaceY(IntBinaryOperator surfaceHeight, IntBinaryOperator solidHeight,
                        int centerX, int centerZ, int minBuildHeight, int maxBuildHeight) {
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        int supported = 0;
        int columns = (FreightStationLayout.MAX_X_OFFSET - FreightStationLayout.MIN_X_OFFSET + 1)
                * (FreightStationLayout.MAX_Z_OFFSET - FreightStationLayout.MIN_Z_OFFSET + 1);
        int minimumSupported = (columns * MIN_SUPPORTED_PERCENT + 99) / 100;
        int inspected = 0;

        // 只有结构真正占用的 7x17 平台属于硬性检查范围。空岛边缘的虚空列不再参与
        // 高差计算，但核心区域必须完整接地，且整个占地至少有 65% 的有效支撑。
        for (int x = centerX + FreightStationLayout.MIN_X_OFFSET;
             x <= centerX + FreightStationLayout.MAX_X_OFFSET; x++) {
            for (int z = centerZ + FreightStationLayout.MIN_Z_OFFSET;
                 z <= centerZ + FreightStationLayout.MAX_Z_OFFSET; z++) {
                int surface = surfaceHeight.applyAsInt(x, z);
                int solid = solidHeight.applyAsInt(x, z);
                boolean hasSupport = isSupported(surface, solid, minBuildHeight, maxBuildHeight);
                int offsetX = x - centerX;
                int offsetZ = z - centerZ;
                if (offsetX >= CORE_MIN_X && offsetX <= CORE_MAX_X
                        && offsetZ >= CORE_MIN_Z && offsetZ <= CORE_MAX_Z && !hasSupport) {
                    return Integer.MIN_VALUE;
                }
                if (hasSupport) {
                    supported++;
                    lowest = Math.min(lowest, surface);
                    highest = Math.max(highest, surface);
                    // Adding columns cannot shrink an already excessive height range.
                    if ((long) highest - lowest > MAX_FLOATING_TERRAIN_DELTA) return Integer.MIN_VALUE;
                }
                inspected++;
                if (supported + columns - inspected < minimumSupported) return Integer.MIN_VALUE;
            }
        }
        if (supported < minimumSupported || highest == Integer.MIN_VALUE) {
            return Integer.MIN_VALUE;
        }
        long terrainDelta = (long) highest - lowest;
        if (terrainDelta > MAX_FLOATING_TERRAIN_DELTA) return Integer.MIN_VALUE;
        if (terrainDelta <= MAX_SLOPE) {
            return highest;
        }
        // 地形太崎岖时，把平台抬到最高承重点上方，并由平滑石地基填补
        // 平台与地面之间的空隙。过大的断崖仍拒绝。
        int floatingAnchor = highest + FLOATING_CLEARANCE;
        return (long) floatingAnchor + CLEARANCE_HEIGHT >= maxBuildHeight
                ? Integer.MIN_VALUE : floatingAnchor;
    }

    static int surfaceY(IntBinaryOperator surfaceHeight, IntBinaryOperator solidHeight,
                        int centerX, int centerZ, int minBuildHeight, int maxBuildHeight,
                        WildStationTemplateService.Layout layout) {
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        int supported = 0;
        int columns = (layout.maxXOffset() - layout.minXOffset() + 1)
                * (layout.maxZOffset() - layout.minZOffset() + 1);
        int minimumSupported = (columns * MIN_SUPPORTED_PERCENT + 99) / 100;
        int inspected = 0;
        for (int x = centerX + layout.minXOffset(); x <= centerX + layout.maxXOffset(); x++) {
            for (int z = centerZ + layout.minZOffset(); z <= centerZ + layout.maxZOffset(); z++) {
                int surface = surfaceHeight.applyAsInt(x, z);
                int solid = solidHeight.applyAsInt(x, z);
                boolean hasSupport = isSupported(surface, solid, minBuildHeight, maxBuildHeight);
                int offsetX = x - centerX;
                int offsetZ = z - centerZ;
                if (offsetX >= CORE_MIN_X && offsetX <= CORE_MAX_X
                        && offsetZ >= CORE_MIN_Z && offsetZ <= CORE_MAX_Z && !hasSupport) return Integer.MIN_VALUE;
                if (hasSupport) {
                    supported++;
                    lowest = Math.min(lowest, surface);
                    highest = Math.max(highest, surface);
                    if ((long) highest - lowest > MAX_FLOATING_TERRAIN_DELTA) return Integer.MIN_VALUE;
                }
                inspected++;
                if (supported + columns - inspected < minimumSupported) return Integer.MIN_VALUE;
            }
        }
        if (supported < minimumSupported || highest == Integer.MIN_VALUE) return Integer.MIN_VALUE;
        long terrainDelta = (long) highest - lowest;
        if (terrainDelta > MAX_FLOATING_TERRAIN_DELTA) return Integer.MIN_VALUE;
        if (terrainDelta <= MAX_SLOPE) return highest;
        int floatingAnchor = highest + FLOATING_CLEARANCE;
        return (long) floatingAnchor + CLEARANCE_HEIGHT >= maxBuildHeight
                ? Integer.MIN_VALUE : floatingAnchor;
    }

    private static boolean isSupported(int surface, int solid, int minBuildHeight, int maxBuildHeight) {
        return (long) solid >= (long) minBuildHeight + MAX_SLOPE + 2
                && (long) surface >= minBuildHeight
                && (long) surface < maxBuildHeight
                && (long) surface + CLEARANCE_HEIGHT < maxBuildHeight;
    }
}
