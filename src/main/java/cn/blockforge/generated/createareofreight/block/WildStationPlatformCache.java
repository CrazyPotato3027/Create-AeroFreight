// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 野外配送站平台拓扑的短时运行时缓存。
 *
 * <p>缓存不进入存档，也不改变结构模板。方块变化会主动失效，遗漏事件的管理员或模组
 * 批量修改最多保留十秒，之后按真实世界方块完整重扫。</p>
 */
public final class WildStationPlatformCache {
    private static final int SCAN_RADIUS = 32;
    private static final long CACHE_TICKS = 200L;
    private static final Map<ServerLevel, Map<BlockPos, CachedGroups>> CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());

    private WildStationPlatformCache() {}

    public static List<List<BlockPos>> groups(ServerLevel level, BlockPos core) {
        BlockPos key = core.immutable();
        // getBlockState 会同步取得目标区块。扫描前先确认整个 65x65 范围已经由玩家或其它
        // 正常机制加载；范围不完整时返回空结果，绝不为了平台拓扑主动加载邻近区块。
        if (!isScanAreaLoaded(level, key)) return List.of();
        long gameTime = level.getGameTime();
        Map<BlockPos, CachedGroups> levelCache;
        synchronized (CACHE) {
            levelCache = CACHE.computeIfAbsent(level, ignored -> new java.util.HashMap<>());
        }
        CachedGroups cached = levelCache.get(key);
        if (cached != null && gameTime <= cached.expiresAt() && stillValid(level, cached.groups())) {
            return cached.groups();
        }
        List<List<BlockPos>> scanned = scan(level, key);
        levelCache.put(key, new CachedGroups(scanned, gameTime + CACHE_TICKS));
        return scanned;
    }

    public static boolean isScanAreaLoaded(ServerLevel level, BlockPos core) {
        BlockPos center = core.below();
        int minChunkX = Math.floorDiv(center.getX() - SCAN_RADIUS, 16);
        int maxChunkX = Math.floorDiv(center.getX() + SCAN_RADIUS, 16);
        int minChunkZ = Math.floorDiv(center.getZ() - SCAN_RADIUS, 16);
        int maxChunkZ = Math.floorDiv(center.getZ() + SCAN_RADIUS, 16);
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!level.hasChunk(chunkX, chunkZ)) return false;
            }
        }
        return true;
    }

    /** 任何靠近已扫描站点的平台或核心变化都会立即丢弃该站点缓存。 */
    public static void invalidateNear(ServerLevel level, BlockPos changedPos) {
        Map<BlockPos, CachedGroups> levelCache;
        synchronized (CACHE) {
            levelCache = CACHE.get(level);
        }
        if (levelCache == null || levelCache.isEmpty()) return;
        levelCache.keySet().removeIf(core -> Math.abs(core.getX() - changedPos.getX()) <= SCAN_RADIUS
                && Math.abs(core.getZ() - changedPos.getZ()) <= SCAN_RADIUS
                && Math.abs(core.getY() - changedPos.getY()) <= 2);
    }

    private static boolean stillValid(ServerLevel level, List<List<BlockPos>> groups) {
        for (List<BlockPos> group : groups) {
            for (BlockPos position : group) {
                if (!level.getBlockState(position).is(GeneratedMod.FREIGHT_PLATFORM.get())) return false;
            }
        }
        return true;
    }

    private static List<List<BlockPos>> scan(ServerLevel level, BlockPos core) {
        BlockPos center = core.below();
        Set<BlockPos> remaining = new HashSet<>();
        for (int z = -SCAN_RADIUS; z <= SCAN_RADIUS; z++) {
            for (int x = -SCAN_RADIUS; x <= SCAN_RADIUS; x++) {
                BlockPos position = center.offset(x, 0, z);
                if (level.getBlockState(position).is(GeneratedMod.FREIGHT_PLATFORM.get())) {
                    remaining.add(position.immutable());
                }
            }
        }
        List<List<BlockPos>> groups = new ArrayList<>();
        while (!remaining.isEmpty()) {
            BlockPos start = remaining.iterator().next();
            List<BlockPos> component = new ArrayList<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            queue.add(start);
            remaining.remove(start);
            while (!queue.isEmpty()) {
                BlockPos current = queue.removeFirst();
                component.add(current);
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    BlockPos neighbor = current.relative(direction);
                    if (remaining.remove(neighbor)) queue.addLast(neighbor);
                }
            }
            component.sort(Comparator.comparingInt((BlockPos position) -> position.getZ())
                    .thenComparingInt(BlockPos::getX));
            groups.add(List.copyOf(component));
        }
        groups.sort(Comparator
                .comparingInt((List<BlockPos> group) -> group.stream().mapToInt(BlockPos::getZ).min().orElse(0))
                .thenComparingInt(group -> group.stream().mapToInt(BlockPos::getX).min().orElse(0)));
        return groups.size() <= 8 ? List.copyOf(groups) : List.copyOf(groups.subList(0, 8));
    }

    private record CachedGroups(List<List<BlockPos>> groups, long expiresAt) {}
}
