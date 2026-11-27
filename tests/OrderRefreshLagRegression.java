// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

// Run with JDK 21: java tests/OrderRefreshLagRegression.java
// 性能回归守卫：调试工具刷新订单（以及每秒订单维护）不得在服务器主线程同步完成邻域地形扫描。
public final class OrderRefreshLagRegression {
    private static final String PACKAGE_PATH = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String generated = Files.readString(root.resolve(PACKAGE_PATH + "GeneratedMod.java"));
        String stations = Files.readString(root.resolve(PACKAGE_PATH + "StationWorldData.java"));
        String players = Files.readString(root.resolve(PACKAGE_PATH + "PlayerStationData.java"));

        require(stations.contains("GeneratedMod.queueDestinationDiscovery(level, source, minimumDistance, maximumDistance)"),
                "neighborhood discovery must hand terrain work to the background queue");
        require(!stations.contains("ensureSeededDestinationStations(level, source, Integer.MAX_VALUE)"),
                "the unbounded inline ring scan must stay gone");
        require(generated.contains("CompletableFuture.supplyAsync") && generated.contains("STATION_DISCOVERY_EXECUTOR)"),
                "candidate terrain resolution must run off the server thread");
        require(generated.contains("DESTINATION_JOBS_PER_TICK") && generated.contains("DESTINATION_REGISTRATIONS_PER_TICK"),
                "the discovery pump must keep per-tick budgets");
        require(generated.contains("pumpDestinationDiscovery(level)"),
                "the server tick must drain discovery results");
        require(generated.contains("LevelHeightAccessor.create"),
                "candidate height must use a pure height-range view, never the live level");
        require(!generated.contains("synchronized (cache)"),
                "terrain resolution must never run while holding the candidate cache lock");
        require(generated.contains("queueDestinationDiscovery(level, source);")
                        && generated.contains("discovery.deliver(resolveDestination(level, task), discovery.results)")
                        && !generated.contains("ENSURE_SEEDED_TIME_BUDGET_NANOS"),
                "the bootstrap path must queue terrain and chunk-state checks instead of blocking");
        require(generated.contains("chunkMap.read(candidateChunk).thenApply")
                        && !generated.contains("chunkMap.read(candidateChunk).join()")
                        && generated.contains("validationQueue")
                        && stations.contains("DestinationValidationComplete"),
                "old-world validation must run through the bounded background queue and persist its verdict");
        require(players.contains("discoverDestinationsAround(level, source.position)")
                        && players.contains("GeneratedMod.ensureSeededDestinationStations(level, source.position, 1)"),
                "player stations must use the same bounded bootstrap");
        int cacheEntries = Integer.parseInt(Pattern.compile("MAX_SEEDED_STATION_CACHE_ENTRIES = (\\d+)")
                .matcher(generated).results().findFirst().orElseThrow().group(1));
        require(cacheEntries >= 4096, "the candidate cache must outlive a full station network");
        int budget = Integer.parseInt(Pattern.compile("DESTINATION_JOBS_PER_TICK = (\\d+)")
                .matcher(generated).results().findFirst().orElseThrow().group(1));
        require(budget > 0 && budget <= 16, "the pump must submit a bounded number of jobs per tick");
        int inFlight = Integer.parseInt(Pattern.compile("DESTINATION_IN_FLIGHT_LIMIT = (\\d+)")
                .matcher(generated).results().findFirst().orElseThrow().group(1));
        require(inFlight > 0 && inFlight <= 16, "background terrain work must retain a small in-flight cap");
        require(!generated.contains("materializeLoadedPredictedStation")
                        && !stations.contains("PREDICTED_MATERIALIZATION_BUDGET_PER_TICK"),
                "station backfill and its write budget must stay removed");
        int playerTick = players.indexOf("public boolean tick(ServerLevel level)");
        int loadedGuard = players.indexOf("if (!level.hasChunkAt(record.position)) continue;", playerTick);
        int coreRead = players.indexOf("level.getBlockState(record.position)", playerTick);
        require(playerTick >= 0 && loadedGuard > playerTick && coreRead > loadedGuard,
                "player station maintenance must never read an unloaded station core");
        require(players.contains("platformChunksLoaded(level, platform)")
                        && players.contains("platform.chunks.stream().allMatch(chunk -> level.hasChunk(chunk.x, chunk.z))"),
                "platform integrity checks must skip platform chunks that are not already loaded");
        require(players.contains("private static boolean isLoadedPhysicalStation")
                        && players.contains("return level.hasChunkAt(position)"),
                "unloaded player destinations must stay eligible without a physical-structure lookup");
        System.out.println("回归通过：调试刷新与订单维护不再于主线程同步执行邻域地形扫描（排队 + 预算泵 + 后台解析）。");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
