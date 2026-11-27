// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/StationSpatialIndexRegression.java .
/** 验证野外站与玩家站共用精确查询和空间分桶索引。 */
public final class StationSpatialIndexRegression {
    private static final String PACKAGE_PATH = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String index = read(root, "application/station/StationSpatialIndex.java");
        String wild = read(root, "StationWorldData.java");
        String player = read(root, "PlayerStationData.java");

        require(index.contains("Map<Long, T> byPosition")
                        && index.contains("Map<GridKey, List<T>> buckets")
                        && index.contains("byPosition.putIfAbsent")
                        && index.contains("byPosition.remove(stationPos.asLong(), station)"),
                "station index must own exact lookup and invalidate safely on additions and removals");
        require(index.contains("if (previous == null) bucketsDirty = true")
                        && index.contains("if (!bucketsDirty) return")
                        && index.contains("Math.floorDiv(pos.getX(), gridSize)")
                        && index.contains("Math.floorDiv(pos.getZ(), gridSize)")
                        && index.contains("cellsToVisit > Math.max(64L, byPosition.size() * 4L)"),
                "spatial buckets must rebuild lazily and support negative coordinates");

        for (String data : new String[]{wild, player}) {
            require(data.contains("StationSpatialIndex<StationRecord> stationIndex")
                            && data.contains("stationIndex.at(")
                            && data.contains("stationIndex.nearby(stations,"),
                    "both station data stores must use the shared index");
            require(!data.contains("destinationGridDirty")
                            && !data.contains("Map<GridKey, List<StationRecord>>"),
                    "station data stores must not retain duplicate spatial-grid implementations");
        }
        require(player.contains("StationRecord station = recordAt(pos);")
                        && player.contains("return station == null ? null : station.view();")
                        && player.contains("stationIndex.remove(station)"),
                "player station lookup and removal must update the exact and spatial indexes");
        require(wild.contains("stationIndex.add(station)")
                        && wild.contains("stationIndex.remove(station)")
                        && wild.contains("nearbyGridCandidates(position, MIN_STATION_DISTANCE)")
                        && wild.contains("if (data.find(station.position) == null)"),
                "wild station mutations must keep the shared index synchronized and tolerate legacy duplicates");

        System.out.println("站点空间索引回归通过：野外站与玩家站共用精确查询、懒重建和删除失效逻辑。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(PACKAGE_PATH + relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
