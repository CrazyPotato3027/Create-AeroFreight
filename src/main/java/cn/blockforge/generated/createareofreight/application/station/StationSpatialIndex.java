// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * 同时提供精确坐标查询和按网格分桶的邻近站点查询。
 *
 * <p>站点集合仍由各自 SavedData 维护；本索引只保存派生数据，增删后自动使空间桶失效。
 */
public final class StationSpatialIndex<T> {
    private final int gridSize;
    private final Function<T, BlockPos> position;
    private final Map<Long, T> byPosition = new HashMap<>();
    private final Map<GridKey, List<T>> buckets = new HashMap<>();
    private boolean bucketsDirty = true;

    public StationSpatialIndex(int gridSize, Function<T, BlockPos> position) {
        if (gridSize <= 0) throw new IllegalArgumentException("站点网格尺寸必须大于零");
        this.gridSize = gridSize;
        this.position = Objects.requireNonNull(position, "position");
    }

    public void add(T station) {
        Objects.requireNonNull(station, "station");
        BlockPos stationPos = Objects.requireNonNull(position.apply(station), "station position");
        T previous = byPosition.putIfAbsent(stationPos.asLong(), station);
        if (previous != null && previous != station) {
            throw new IllegalArgumentException("站点坐标重复: " + stationPos.toShortString());
        }
        if (previous == null) bucketsDirty = true;
    }

    public void remove(T station) {
        if (station == null) return;
        BlockPos stationPos = Objects.requireNonNull(position.apply(station), "station position");
        if (byPosition.remove(stationPos.asLong(), station)) bucketsDirty = true;
    }

    public T at(BlockPos stationPos) {
        return stationPos == null ? null : byPosition.get(stationPos.asLong());
    }

    public List<T> nearby(Iterable<T> orderedStations, BlockPos origin, int radiusBlocks) {
        List<T> result = new ArrayList<>();
        visitNearby(orderedStations, origin, radiusBlocks, station -> {
            result.add(station);
            return false;
        });
        return result;
    }

    public boolean hasAtLeastNearby(Iterable<T> orderedStations, BlockPos origin, int radiusBlocks,
                                    int limit, Predicate<T> filter) {
        if (limit <= 0) return true;
        int[] remaining = {limit};
        return visitNearby(orderedStations, origin, radiusBlocks, station -> filter.test(station) && --remaining[0] == 0);
    }

    private boolean visitNearby(Iterable<T> orderedStations, BlockPos origin, int radiusBlocks, Predicate<T> stop) {
        Objects.requireNonNull(orderedStations, "orderedStations");
        Objects.requireNonNull(origin, "origin");
        int radius = Math.max(1, (Math.max(0, radiusBlocks) + gridSize - 1) / gridSize);
        long diameter = radius * 2L + 1L;
        long cellsToVisit = diameter * diameter;
        // 可配置的大半径若仍逐格查桶，会在站点很少时制造大量空 Map 查询。
        // 此时线性扫描实际站点并做同样的方形范围过滤更便宜。
        if (cellsToVisit > Math.max(64L, byPosition.size() * 4L)) {
            long range = Math.max(0, radiusBlocks);
            for (T station : orderedStations) {
                BlockPos stationPos = position.apply(station);
                if (Math.abs((long) stationPos.getX() - origin.getX()) <= range
                        && Math.abs((long) stationPos.getZ() - origin.getZ()) <= range && stop.test(station)) return true;
            }
            return false;
        }
        rebuildBucketsIfNeeded(orderedStations);
        GridKey center = gridKey(origin);
        for (int x = center.x - radius; x <= center.x + radius; x++) {
            for (int z = center.z - radius; z <= center.z + radius; z++) {
                List<T> bucket = buckets.get(new GridKey(x, z));
                if (bucket == null) continue;
                for (T station : bucket) if (stop.test(station)) return true;
            }
        }
        return false;
    }

    private void rebuildBucketsIfNeeded(Iterable<T> orderedStations) {
        if (!bucketsDirty) return;
        buckets.clear();
        for (T station : orderedStations) {
            BlockPos stationPos = Objects.requireNonNull(position.apply(station), "station position");
            buckets.computeIfAbsent(gridKey(stationPos), ignored -> new ArrayList<>()).add(station);
        }
        bucketsDirty = false;
    }

    private GridKey gridKey(BlockPos pos) {
        return new GridKey(Math.floorDiv(pos.getX(), gridSize), Math.floorDiv(pos.getZ(), gridSize));
    }

    private record GridKey(int x, int z) {}
}
