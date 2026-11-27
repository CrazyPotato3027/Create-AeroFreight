// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * 把规则结构区域裁剪为与水平距离环相交的连续行段。
 *
 * <p>每个结构区域中的实际候选区块带有随机偏移，因此这里按该区域可能覆盖的完整锚点矩形
 * 进行保守裁剪。外圆之外和完全落在内圆中的区域不会被访问，边界区域仍交给调用方做精确距离校验。
 */
public final class AnnularRegionTraversal {
    private static final int CHUNK_SIZE = 16;
    private static final int TILES_PER_AXIS = 4;

    private AnnularRegionTraversal() {
    }

    public static List<RegionSpan> spans(int originX, int originZ, int spacingChunks,
                                         int minimumLocalX, int maximumLocalX,
                                         int minimumLocalZ, int maximumLocalZ,
                                         int excludedRadius, int outerRadius) {
        Ring ring = new Ring(originX, originZ, spacingChunks, minimumLocalX, maximumLocalX,
                minimumLocalZ, maximumLocalZ, excludedRadius, outerRadius);
        List<RegionSpan> result = new ArrayList<>();
        for (int x = ring.minimumRegionX; x <= ring.maximumRegionX; x++) {
            ring.addRow(x, ring.minimumRegionZ, ring.maximumRegionZ, result);
        }
        return List.copyOf(result);
    }

    public record Region(int x, int z) {}

    /** One call evaluates either one row's bounds or one region, including empty rows. */
    public static final class Cursor {
        private final ArrayDeque<TileCursor> tiles = new ArrayDeque<>(TILES_PER_AXIS * TILES_PER_AXIS);

        public Cursor(int originX, int originZ, int spacingChunks, int minimumLocalX, int maximumLocalX,
                      int minimumLocalZ, int maximumLocalZ, int excludedRadius, int outerRadius, long seed) {
            Ring ring = new Ring(originX, originZ, spacingChunks, minimumLocalX, maximumLocalX,
                    minimumLocalZ, maximumLocalZ, excludedRadius, outerRadius);
            if (ring.minimumRegionX > ring.maximumRegionX || ring.minimumRegionZ > ring.maximumRegionZ) return;

            var random = new SplittableRandom(seed);
            int offsetX = random.nextInt(TILES_PER_AXIS);
            int offsetZ = random.nextInt(TILES_PER_AXIS);
            for (int index = 0; index < TILES_PER_AXIS * TILES_PER_AXIS; index++) {
                // Put the fastest-changing bits at the coarse scale so consecutive tiles cross the ring.
                int tileX = (((index & 1) << 1) | ((index >> 2) & 1)) ^ offsetX;
                int tileZ = ((index & 2) | ((index >> 3) & 1)) ^ offsetZ;
                int minX = checkedInt(tileBoundary(ring.minimumRegionX, ring.maximumRegionX, tileX));
                int maxX = checkedInt(tileBoundary(ring.minimumRegionX, ring.maximumRegionX, tileX + 1) - 1L);
                int minZ = checkedInt(tileBoundary(ring.minimumRegionZ, ring.maximumRegionZ, tileZ));
                int maxZ = checkedInt(tileBoundary(ring.minimumRegionZ, ring.maximumRegionZ, tileZ + 1) - 1L);
                if (minX <= maxX && minZ <= maxZ && ring.intersects(minX, maxX, minZ, maxZ)) {
                    tiles.addLast(new TileCursor(ring, minX, maxX, minZ, maxZ, random.split()));
                }
            }
        }

        private static long tileBoundary(int minimum, int maximum, int boundary) {
            return minimum + ((long) maximum - minimum + 1L) * boundary / TILES_PER_AXIS;
        }

        public boolean hasNext() { return !tiles.isEmpty(); }

        public Region advance() {
            TileCursor tile = tiles.pollFirst();
            if (tile == null) return null;
            Region region = tile.advance();
            if (tile.hasNext()) tiles.addLast(tile);
            return region;
        }
    }

    private static final class TileCursor {
        private final Ring ring;
        private final int minimumX, minimumZ, maximumZ;
        private final SplittableRandom random;
        private final List<RegionSpan> row = new ArrayList<>(2);
        private final int rows;
        private final int stride;
        private int remainingRows;
        private int rowIndex;
        private int rowWidth;
        private int nextZIndex;
        private int remainingRegions;
        private boolean reverseZ;

        private TileCursor(Ring ring, int minimumX, int maximumX, int minimumZ, int maximumZ,
                           SplittableRandom random) {
            this.ring = ring;
            this.minimumX = minimumX;
            this.minimumZ = minimumZ;
            this.maximumZ = maximumZ;
            this.random = random;
            rows = maximumX - minimumX + 1;
            remainingRows = rows;
            rowIndex = random.nextInt(rows);
            stride = rowStride(rows, random);
        }

        private static int rowStride(int rows, SplittableRandom random) {
            if (rows <= 1) return 1;
            int stride = random.nextInt(1, rows);
            for (int attempt = 0; attempt < 8; attempt++) {
                int a = rows, b = stride;
                while (b != 0) {
                    int remainder = a % b;
                    a = b;
                    b = remainder;
                }
                if (a == 1) return stride;
                stride = random.nextInt(1, rows);
            }
            return random.nextBoolean() ? 1 : rows - 1;
        }

        private boolean hasNext() { return remainingRows > 0 || remainingRegions > 0; }

        private Region advance() {
            if (remainingRegions > 0) {
                RegionSpan span = row.getFirst();
                int index = nextZIndex;
                int firstWidth = span.width();
                if (index >= firstWidth) {
                    span = row.getLast();
                    index -= firstWidth;
                }
                nextZIndex = Math.floorMod(nextZIndex + (reverseZ ? -1 : 1), rowWidth);
                remainingRegions--;
                return new Region(span.regionX(), span.minimumRegionZ() + index);
            }
            if (remainingRows > 0) {
                row.clear();
                ring.addRow(minimumX + rowIndex, minimumZ, maximumZ, row);
                rowIndex = (int) (((long) rowIndex + stride) % rows);
                remainingRows--;
                rowWidth = 0;
                for (RegionSpan span : row) rowWidth += span.width();
                remainingRegions = rowWidth;
                if (rowWidth > 0) {
                    nextZIndex = random.nextInt(rowWidth);
                    reverseZ = random.nextBoolean();
                }
            }
            return null;
        }
    }

    private static final class Ring {
        private final int originX, originZ, minimumLocalX, minimumLocalZ;
        private final int minimumRegionX, maximumRegionX, minimumRegionZ, maximumRegionZ;
        private final long cellSize, maximumOffsetX, maximumOffsetZ, outerSquared, inner, innerSquared;

        private Ring(int originX, int originZ, int spacingChunks, int minimumLocalX, int maximumLocalX,
                     int minimumLocalZ, int maximumLocalZ, int excludedRadius, int outerRadius) {
            if (spacingChunks <= 0) throw new IllegalArgumentException("结构区域间距必须大于零");
            if (minimumLocalX > maximumLocalX || minimumLocalZ > maximumLocalZ) {
                throw new IllegalArgumentException("候选锚点局部范围无效");
            }
            this.originX = originX;
            this.originZ = originZ;
            this.minimumLocalX = minimumLocalX;
            this.minimumLocalZ = minimumLocalZ;
            cellSize = (long) spacingChunks * CHUNK_SIZE;
            maximumOffsetX = (long) (spacingChunks - 1) * CHUNK_SIZE + maximumLocalX;
            maximumOffsetZ = (long) (spacingChunks - 1) * CHUNK_SIZE + maximumLocalZ;
            outerSquared = (long) outerRadius * outerRadius;
            inner = Math.max(0, excludedRadius);
            innerSquared = inner * inner;
            if (outerRadius <= 0 || excludedRadius >= outerRadius) {
                minimumRegionX = 0;
                maximumRegionX = -1;
                minimumRegionZ = 0;
                maximumRegionZ = -1;
                return;
            }
            long outerCoordinateReach = outerRadius - 1L;
            minimumRegionX = checkedInt(ceilDiv(
                    (long) originX - outerCoordinateReach - maximumOffsetX, cellSize));
            maximumRegionX = checkedInt(Math.floorDiv(
                    (long) originX + outerCoordinateReach - minimumLocalX, cellSize));
            minimumRegionZ = checkedInt(ceilDiv(
                    (long) originZ - outerCoordinateReach - maximumOffsetZ, cellSize));
            maximumRegionZ = checkedInt(Math.floorDiv(
                    (long) originZ + outerCoordinateReach - minimumLocalZ, cellSize));
        }

        private boolean intersects(int minimumX, int maximumX, int minimumZ, int maximumZ) {
            long xMin = minimumX * cellSize + minimumLocalX;
            long xMax = maximumX * cellSize + maximumOffsetX;
            long zMin = minimumZ * cellSize + minimumLocalZ;
            long zMax = maximumZ * cellSize + maximumOffsetZ;
            long nearX = distanceToInterval(originX, xMin, xMax);
            long nearZ = distanceToInterval(originZ, zMin, zMax);
            if (nearX * nearX + nearZ * nearZ >= outerSquared) return false;
            if (inner == 0L) return true;
            long farX = maximumDistanceToInterval(originX, xMin, xMax);
            long farZ = maximumDistanceToInterval(originZ, zMin, zMax);
            return farX * farX + farZ * farZ > innerSquared;
        }

        private void addRow(int regionX, int tileMinimumZ, int tileMaximumZ, List<RegionSpan> result) {
            long regionMinimumX = (long) regionX * cellSize + minimumLocalX;
            long regionMaximumX = (long) regionX * cellSize + maximumOffsetX;
            long minimumDx = distanceToInterval(originX, regionMinimumX, regionMaximumX);
            long remainingOuterSquared = outerSquared - minimumDx * minimumDx - 1L;
            if (remainingOuterSquared < 0L) return;

            long outerZReach = floorSquareRoot(remainingOuterSquared);
            int minimumRegionZ = Math.max(tileMinimumZ, checkedInt(ceilDiv(
                    (long) originZ - outerZReach - maximumOffsetZ, cellSize)));
            int maximumRegionZ = Math.min(tileMaximumZ, checkedInt(Math.floorDiv(
                    (long) originZ + outerZReach - minimumLocalZ, cellSize)));
            if (minimumRegionZ > maximumRegionZ) return;

            long maximumDx = maximumDistanceToInterval(originX, regionMinimumX, regionMaximumX);
            long remainingInnerSquared = innerSquared - maximumDx * maximumDx;
            if (inner == 0L || remainingInnerSquared < 0L) {
                result.add(new RegionSpan(regionX, minimumRegionZ, maximumRegionZ));
                return;
            }

            long innerZReach = floorSquareRoot(remainingInnerSquared);
            int excludedMinimumZ = checkedInt(ceilDiv(
                    (long) originZ - innerZReach - minimumLocalZ, cellSize));
            int excludedMaximumZ = checkedInt(Math.floorDiv(
                    (long) originZ + innerZReach - maximumOffsetZ, cellSize));
            excludedMinimumZ = Math.max(excludedMinimumZ, minimumRegionZ);
            excludedMaximumZ = Math.min(excludedMaximumZ, maximumRegionZ);
            if (excludedMinimumZ > excludedMaximumZ) {
                result.add(new RegionSpan(regionX, minimumRegionZ, maximumRegionZ));
                return;
            }
            if (minimumRegionZ < excludedMinimumZ) {
                result.add(new RegionSpan(regionX, minimumRegionZ, excludedMinimumZ - 1));
            }
            if (excludedMaximumZ < maximumRegionZ) {
                result.add(new RegionSpan(regionX, excludedMaximumZ + 1, maximumRegionZ));
            }
        }
    }

    private static long distanceToInterval(long value, long minimum, long maximum) {
        if (value < minimum) return minimum - value;
        if (value > maximum) return value - maximum;
        return 0L;
    }

    private static long maximumDistanceToInterval(long value, long minimum, long maximum) {
        return Math.max(Math.abs(minimum - value), Math.abs(maximum - value));
    }

    private static long ceilDiv(long dividend, long divisor) {
        return -Math.floorDiv(-dividend, divisor);
    }

    private static long floorSquareRoot(long value) {
        long root = (long) Math.sqrt(value);
        while ((root + 1L) * (root + 1L) <= value) root++;
        while (root * root > value) root--;
        return root;
    }

    private static int checkedInt(long value) {
        if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("结构区域范围超出整数坐标");
        }
        return (int) value;
    }

    public record RegionSpan(int regionX, int minimumRegionZ, int maximumRegionZ) {
        public RegionSpan {
            if (minimumRegionZ > maximumRegionZ) throw new IllegalArgumentException("结构区域行段无效");
        }
        private int width() { return maximumRegionZ - minimumRegionZ + 1; }
    }
}
