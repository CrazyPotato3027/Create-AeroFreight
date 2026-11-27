// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;

/** Resumable platform scan. Missing chunks/border neighbours are deferred, never treated as air. */
public final class StationPlatformRefresh {
    public record Area(int minX, int minZ, int maxX, int maxZ) {
        public static Area template(int coreX, int coreZ, int minX, int minZ, int maxX, int maxZ) {
            return new Area(coreX + Math.max(-32, minX - 1), coreZ + Math.max(-32, minZ - 1),
                    coreX + Math.min(32, maxX + 1), coreZ + Math.min(32, maxZ + 1));
        }
        public Area chunkHalo(int chunkX, int chunkZ) {
            return new Area(Math.max(minX, chunkX * 16 - 1), Math.max(minZ, chunkZ * 16 - 1),
                    Math.min(maxX, chunkX * 16 + 16), Math.min(maxZ, chunkZ * 16 + 16));
        }
    }
    public interface Access {
        /** Null means unavailable, with no loading or waiting allowed. */
        BlockState read(BlockPos position);
        boolean isPlatform(BlockState state);
        BlockState edges(BlockState state, boolean north, boolean south, boolean east, boolean west);
        void write(BlockPos position, BlockState state);
    }

    private final int y;
    private final Map<Long, Tile> tiles = new LinkedHashMap<>();
    private final Map<BlockPos, Long> points = new LinkedHashMap<>();
    public void includePoint(BlockPos position) { points.put(position.immutable(), 0L); }

    public StationPlatformRefresh(int y) { this.y = y; }

    public void include(Area area) { include(area.minX(), area.minZ(), area.maxX(), area.maxZ()); }

    public void include(int minX, int minZ, int maxX, int maxZ) {
        if (minX > maxX || minZ > maxZ) return;
        for (int cx = Math.floorDiv(minX, 16); cx <= Math.floorDiv(maxX, 16); cx++) {
            for (int cz = Math.floorDiv(minZ, 16); cz <= Math.floorDiv(maxZ, 16); cz++) {
                long key = ((long) cx << 32) ^ (cz & 0xffffffffL);
                int left = Math.max(minX, cx * 16), right = Math.min(maxX, cx * 16 + 15);
                int top = Math.max(minZ, cz * 16), bottom = Math.min(maxZ, cz * 16 + 15);
                Tile old = tiles.get(key);
                tiles.put(key, old == null ? new Tile(left, top, right, bottom)
                        : new Tile(Math.min(left, old.minX), Math.min(top, old.minZ),
                                Math.max(right, old.maxX), Math.max(bottom, old.maxZ)));
            }
        }
    }

    /** At most limit candidate positions per quantum, also charged to the shared tick budget. */
    public void step(Access access, StationWorkBudget budget, long tick, int limit) {
        int remaining = limit;
        int sparseCount = Math.min(limit, points.size());
        while (sparseCount-- > 0 && !points.isEmpty() && remaining > 0) {
            var iterator = points.entrySet().iterator();
            var entry = iterator.next();
            BlockPos pos = entry.getKey(); long retryAt = entry.getValue(); iterator.remove();
            // Rotate deferred points as well: a long unloaded prefix must not starve ready chunks.
            if (retryAt > tick) { points.put(pos, retryAt); continue; }
            if (!budget.tryPosition()) { points.put(pos, retryAt); return; }
            remaining--;
            BlockState state = access.read(pos);
            if (state == null) { points.put(pos, tick + 20); continue; }
            if (!access.isPlatform(state)) continue;
            BlockState n = access.read(pos.north()), s = access.read(pos.south());
            BlockState e = access.read(pos.east()), w = access.read(pos.west());
            if (n == null || s == null || e == null || w == null) { points.put(pos, tick + 20); continue; }
            BlockState updated = access.edges(state, !access.isPlatform(n), !access.isPlatform(s), !access.isPlatform(e), !access.isPlatform(w));
            if (!updated.equals(state)) access.write(pos, updated);
        }
        var iterator = tiles.entrySet().iterator();
        while (iterator.hasNext() && remaining > 0 && budget.hasTime()) {
            Tile tile = iterator.next().getValue();
            if (tick < tile.nextAttempt) continue;
            int initialDeferred = tile.deferred.size();
            while ((tile.cursor < tile.size() || initialDeferred > 0) && remaining > 0) {
                if (!budget.tryPosition()) return;
                remaining--;
                int index;
                if (tile.cursor < tile.size()) index = tile.cursor++;
                else { index = tile.deferred.removeFirst(); initialDeferred--; }
                BlockPos pos = new BlockPos(tile.minX + index % tile.width(), y,
                        tile.minZ + index / tile.width());
                BlockState state = access.read(pos);
                if (state == null) {
                    tile.deferred.addLast(index);
                    // The entire tile is in one chunk. Do not probe every absent block.
                    tile.nextAttempt = tick + 20;
                    break;
                }
                if (!access.isPlatform(state)) continue;
                BlockState north = access.read(pos.north()), south = access.read(pos.south());
                BlockState east = access.read(pos.east()), west = access.read(pos.west());
                if (north == null || south == null || east == null || west == null) {
                    tile.deferred.addLast(index);
                    continue;
                }
                BlockState updated = access.edges(state, !access.isPlatform(north), !access.isPlatform(south),
                        !access.isPlatform(east), !access.isPlatform(west));
                if (!updated.equals(state)) access.write(pos, updated);
            }
            if (tile.cursor == tile.size()) {
                if (tile.deferred.isEmpty()) iterator.remove();
                else tile.nextAttempt = tick + 20;
            }
        }
    }

    public boolean isComplete() { return tiles.isEmpty() && points.isEmpty(); }

    private static final class Tile {
        final int minX, minZ, maxX, maxZ;
        final ArrayDeque<Integer> deferred = new ArrayDeque<>();
        int cursor;
        long nextAttempt;
        Tile(int minX, int minZ, int maxX, int maxZ) {
            this.minX = minX; this.minZ = minZ; this.maxX = maxX; this.maxZ = maxZ;
        }
        int width() { return maxX - minX + 1; }
        int size() { return width() * (maxZ - minZ + 1); }
    }
}
