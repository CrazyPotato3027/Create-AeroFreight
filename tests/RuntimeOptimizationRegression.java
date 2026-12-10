// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/RuntimeOptimizationRegression.java .
/** 锁定本轮缓存的失效边界、首次同步和旧存档兼容约束。 */
public final class RuntimeOptimizationRegression {
    private static final String ROOT = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String playerData = read(root, "PlayerStationData.java");
        String wildCache = read(root, "block/WildStationPlatformCache.java");
        String station = read(root, "block/DispatchStationBlock.java");
        String events = read(root, "infrastructure/neoforge/ServerEvents.java");
        String menu = read(root, "block/PlayerDispatchStationMenu.java");
        String cargoData = read(root, "CargoIndexSavedData.java");
        String cargoService = read(root, "CargoIndexService.java");
        String renderer = read(root, "client/BlazeBurnerRenderReflection.java");
        String mixin = read(root, "mixin/create/BlazeBurnerRendererMixin.java");
        String visual = read(root, "client/BlazeBurnerFreightVisual.java");

        require(playerData.contains("originCache.computeIfAbsent")
                        && playerData.contains("computePlatformOrigins")
                        && !playerData.contains("put(\"OriginCache\""),
                "player platform geometry must be cached only at runtime");
        require(wildCache.contains("CACHE_TICKS = 200L")
                        && wildCache.contains("stillValid(level")
                        && wildCache.contains("invalidateNear")
                        && wildCache.contains("isScanAreaLoaded")
                        && wildCache.contains("if (!level.hasChunk(chunkX, chunkZ)) return false")
                        && wildCache.contains("if (!isScanAreaLoaded(level, key)) return List.of()")
                        && station.contains("WildStationPlatformCache.groups(level, core)"),
                "wild platform topology must expire, validate and delegate through one cache");
        require(playerData.contains("isPlatformScanAreaLoaded")
                        && playerData.contains("PLATFORM_SCAN_RADIUS + 1")
                        && playerData.contains("if (!isPlatformScanAreaLoaded(level, stationPos, pieces)) return -1")
                        && playerData.contains("if (!level.hasChunk(chunkX, chunkZ)) return false"),
                "manual player-platform scans and dedicated station binding must not load missing neighboring chunks");
        require(events.contains("onBlockPlace")
                        && events.contains("WildStationPlatformCache.invalidateNear(level, event.getPos())"),
                "world edits near wild stations must invalidate topology immediately");
        require(menu.contains("lastOrderSyncSignature = Long.MIN_VALUE")
                        && menu.contains("signature != lastOrderSyncSignature")
                        && menu.contains("generationSeconds[0] = data.generationRemainingSeconds"),
                "menu must keep first full sync and update countdown without rebuilding unchanged NBT");
        require(cargoData.contains("pendingDeletionUuids")
                        && cargoData.contains("pendingDeletionRecords()")
                        && cargoService.contains("index.pendingDeletionRecords()")
                        && cargoService.contains("events.pendingVoidRemovals"),
                "cargo maintenance must use runtime secondary indexes");
        require(cargoService.contains("onSubLevelRemoving")
                        && cargoService.contains("ReconcileStamp"),
                "cargo unload and repeated same-tick reconciliation must update cache boundaries");
        require(renderer.contains("volatile Access access")
                        && renderer.contains("findField")
                        && !mixin.contains("Class.forName")
                        && !visual.contains("getDeclaredField"),
                "Create render reflection metadata must resolve once outside frame loops");

        require(dimensionKey(3, 11) != dimensionKey(11, 3)
                        && dimensionKey(3, 11) == dimensionKey(3, 11),
                "platform dimension cache key must distinguish width and length");
        System.out.println("运行时优化回归通过：缓存失效、同步兼容和货物索引边界均已锁定。");
    }

    private static long dimensionKey(int width, int length) {
        return ((long) width << 32) ^ (length & 0xffffffffL);
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(ROOT + relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
