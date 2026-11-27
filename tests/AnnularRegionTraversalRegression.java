// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.application.station.AnnularRegionTraversal;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 验证环形结构区域裁剪既不漏候选，也不会退化为外接正方形遍历。 */
public final class AnnularRegionTraversalRegression {
    private static final int LOCAL_X_MIN = 3;
    private static final int LOCAL_X_MAX = 13;
    private static final int LOCAL_Z_MIN = 2;
    private static final int LOCAL_Z_MAX = 13;

    private AnnularRegionTraversalRegression() {
    }

    public static void main(String[] args) {
        verifyCoverage(0, 0, 1, 35, 180);
        verifyCoverage(137, -291, 4, 120, 720);
        verifyCoverage(-800, 411, 32, 7_000, 8_000);
        verifyCoverage(137, -291, 36, 100, 30_000);
        verifyCoverage(-1, -1, 24, 0, 20);
        verifyCoverage(137, -291, 24, 50, 50);
        verifyDispersedPrefix();

        List<AnnularRegionTraversal.RegionSpan> narrowRing = AnnularRegionTraversal.spans(
                -800, 411, 32, LOCAL_X_MIN, LOCAL_X_MAX, LOCAL_Z_MIN, LOCAL_Z_MAX, 7_000, 8_000);
        long visited = narrowRing.stream()
                .mapToLong(span -> (long) span.maximumRegionZ() - span.minimumRegionZ() + 1L).sum();
        long squareSide = 2L * ((8_000 + 511L) / 512L + 2L) + 1L;
        require(visited * 2L < squareSide * squareSide,
                "narrow annulus should visit less than half of its old bounding square");
        System.out.println("Annular traversal passed: exact coverage, disjoint tiles, narrow rings and dispersed prefixes.");
    }

    private static void verifyDispersedPrefix() {
        // The test world's data pack uses 24-chunk regions and a 100–2000 block distance window.
        for (long seed = 0; seed < 32; seed++) {
            var cursor = fixtureCursor(seed);
            var sameSeed = fixtureCursor(seed);
            Set<Integer> columns = new HashSet<>();
            Set<Integer> directions = new HashSet<>();
            int regions = 0;
            for (int step = 0; step < 64 && regions < 16 && cursor.hasNext(); step++) {
                var region = cursor.advance();
                require(java.util.Objects.equals(region, sameSeed.advance()), "seeded tile order must be reproducible");
                if (region == null) continue;
                int x = region.x() * 384 + 192;
                int z = region.z() * 384 + 192;
                directions.add((x >= 57 ? 1 : 0) | (z >= 20 ? 2 : 0));
                columns.add(region.x());
                regions++;
            }
            require(regions == 16, "dense ring must provide 16 cells within the enumeration budget");
            require(directions.size() == 4 && columns.size() >= 4,
                    "first 16 cells should cover the ring instead of filling from one column");
        }
    }

    private static AnnularRegionTraversal.Cursor fixtureCursor(long seed) {
        return new AnnularRegionTraversal.Cursor(57, 20, 24, -512, 527, -512, 527, 100, 2000, seed);
    }

    private static void verifyCoverage(int originX, int originZ, int spacingChunks,
                                       int innerRadius, int outerRadius) {
        List<AnnularRegionTraversal.RegionSpan> spans = AnnularRegionTraversal.spans(
                originX, originZ, spacingChunks,
                LOCAL_X_MIN, LOCAL_X_MAX, LOCAL_Z_MIN, LOCAL_Z_MAX,
                innerRadius, outerRadius);
        Set<Long> actual = new HashSet<>();
        for (AnnularRegionTraversal.RegionSpan span : spans) {
            for (int regionZ = span.minimumRegionZ(); regionZ <= span.maximumRegionZ(); regionZ++) {
                long key = (((long) span.regionX()) << 32) ^ (regionZ & 0xffffffffL);
                require(actual.add(key), "annular spans must not overlap");
            }
        }

        var cursor = new AnnularRegionTraversal.Cursor(originX, originZ, spacingChunks,
                LOCAL_X_MIN, LOCAL_X_MAX, LOCAL_Z_MIN, LOCAL_Z_MAX, innerRadius, outerRadius, 123L);
        Set<Long> incremental = new HashSet<>();
        while (cursor.hasNext()) {
            for (int step = 0; step < 64 && cursor.hasNext(); step++) {
                var region = cursor.advance();
                if (region != null) {
                    long key = (((long) region.x()) << 32) ^ (region.z() & 0xffffffffL);
                    require(incremental.add(key), "incremental traversal must not revisit a region");
                }
            }
        }
        require(incremental.equals(actual), "incremental traversal must cover the same annulus");

        long cellSize = spacingChunks * 16L;
        long maximumOffsetX = (spacingChunks - 1L) * 16L + LOCAL_X_MAX;
        long maximumOffsetZ = (spacingChunks - 1L) * 16L + LOCAL_Z_MAX;
        int regionReach = (int) (outerRadius / cellSize) + 4;
        int centerRegionX = (int) Math.floorDiv(originX, cellSize);
        int centerRegionZ = (int) Math.floorDiv(originZ, cellSize);
        for (int regionX = centerRegionX - regionReach; regionX <= centerRegionX + regionReach; regionX++) {
            for (int regionZ = centerRegionZ - regionReach; regionZ <= centerRegionZ + regionReach; regionZ++) {
                long minX = regionX * cellSize + LOCAL_X_MIN;
                long maxX = regionX * cellSize + maximumOffsetX;
                long minZ = regionZ * cellSize + LOCAL_Z_MIN;
                long maxZ = regionZ * cellSize + maximumOffsetZ;
                boolean expected = innerRadius < outerRadius
                        && minimumDistanceSquared(originX, originZ, minX, maxX, minZ, maxZ)
                        < (long) outerRadius * outerRadius
                        && (innerRadius == 0 || maximumDistanceSquared(originX, originZ, minX, maxX, minZ, maxZ)
                        > (long) innerRadius * innerRadius);
                long key = (((long) regionX) << 32) ^ (regionZ & 0xffffffffL);
                require(actual.contains(key) == expected,
                        "annular coverage mismatch at region " + regionX + "," + regionZ);
            }
        }
    }

    private static long minimumDistanceSquared(long originX, long originZ,
                                               long minX, long maxX, long minZ, long maxZ) {
        long dx = distanceToInterval(originX, minX, maxX);
        long dz = distanceToInterval(originZ, minZ, maxZ);
        return dx * dx + dz * dz;
    }

    private static long maximumDistanceSquared(long originX, long originZ,
                                               long minX, long maxX, long minZ, long maxZ) {
        long dx = Math.max(Math.abs(minX - originX), Math.abs(maxX - originX));
        long dz = Math.max(Math.abs(minZ - originZ), Math.abs(maxZ - originZ));
        return dx * dx + dz * dz;
    }

    private static long distanceToInterval(long value, long minimum, long maximum) {
        if (value < minimum) return minimum - value;
        if (value > maximum) return value - maximum;
        return 0L;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
