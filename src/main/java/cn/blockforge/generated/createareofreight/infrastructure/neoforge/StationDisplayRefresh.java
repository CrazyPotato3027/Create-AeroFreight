// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.RouteDispatchStationBlock;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlock;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.lang.ref.WeakReference;
import java.util.*;

/** Server-thread-only, runtime-only subscriptions to station display data. */
public final class StationDisplayRefresh {
    private static final int CHECK_INTERVAL = 200;
    private static final int UPDATE_BUDGET = 64;
    private static final Map<ServerLevel, WorldState> WORLDS = new IdentityHashMap<>();
    private static final Set<ServerLevel> CLOSED = Collections.newSetFromMap(new WeakHashMap<>());

    private StationDisplayRefresh() {}

    /** Called on a normal Create transfer, including explicit configuration/redstone updates. */
    static void observed(ServerLevel level, DisplayLinkBlockEntity link) {
        if (!level.getServer().isSameThread() || link.isVirtual() || CLOSED.contains(level)) return;
        WorldState state = WORLDS.computeIfAbsent(level, ignored -> new WorldState());
        Tracked tracked = track(level, state, link);
        tracked.last = snapshot(level, link);
        state.pending.remove(link.getBlockPos());
    }

    /** Existing links loaded from disk need bootstrap discovery when passive resets are disabled. */
    public static void chunkLoaded(ServerLevel level, LevelChunk chunk) {
        if (chunk.getBlockEntities().isEmpty()) return;
        List<BlockPos> links = chunk.getBlockEntities().values().stream()
                .filter(be -> be instanceof DisplayLinkBlockEntity)
                .map(be -> be.getBlockPos().immutable()).toList();
        if (links.isEmpty()) return;
        level.getServer().execute(() -> {
            if (CLOSED.contains(level) || level.getServer().getLevel(level.dimension()) != level) return;
            for (BlockPos pos : links) {
                if (!level.hasChunkAt(pos)) continue;
                if (level.getBlockEntity(pos) instanceof DisplayLinkBlockEntity link
                        && link.activeSource instanceof StationDisplaySources.TrackedSource) {
                    WorldState state = WORLDS.computeIfAbsent(level, ignored -> new WorldState());
                    track(level, state, link);
                    state.pending.add(pos);
                }
            }
        });
    }

    public static void chunkUnloaded(ServerLevel level, long chunk) {
        WorldState state = WORLDS.get(level);
        if (state == null) return;
        Set<BlockPos> positions = state.chunks.remove(chunk);
        if (positions == null) return;
        for (BlockPos pos : positions) {
            Tracked removed = state.links.remove(pos);
            if (removed != null) unschedule(state, pos, removed);
            state.pending.remove(pos);
        }
    }

    public static void unload(ServerLevel level) { WORLDS.remove(level); CLOSED.add(level); }

    public static void tick(ServerLevel level) {
        if (CLOSED.contains(level)) return;
        var changes = PlayerStationData.get(level).takeDisplayChanges(64);
        WorldState state = WORLDS.get(level);
        if (state == null) return;
        for (var change : changes.entrySet()) {
            for (Direction direction : Direction.values()) {
                BlockPos pos = change.getKey().relative(direction);
                Tracked tracked = state.links.get(pos);
                DisplayLinkBlockEntity link = tracked == null ? null : tracked.link.get();
                if (link == null || !(link.activeSource instanceof StationDisplaySources.TrackedSource source)) continue;
                if ((change.getValue() & source.changeMask()) != 0 && link.getSourcePosition().equals(change.getKey())) state.pending.add(pos);
            }
        }
        int budget = UPDATE_BUDGET;
        while (budget > 0 && !state.pending.isEmpty()) {
            BlockPos pos = state.pending.iterator().next();
            state.pending.remove(pos);
            Tracked tracked = state.links.get(pos);
            if (tracked != null) { refresh(level, state, pos, tracked); budget--; }
        }
        long now = level.getGameTime();
        // Separate budget prevents busy counter updates from starving reload/configuration checks.
        budget = UPDATE_BUDGET;
        while (budget-- > 0 && !state.checks.isEmpty() && state.checks.firstKey() <= now) {
            var bucket = state.checks.firstEntry();
            BlockPos pos = bucket.getValue().iterator().next();
            bucket.getValue().remove(pos);
            if (bucket.getValue().isEmpty()) state.checks.remove(bucket.getKey());
            Tracked tracked = state.links.get(pos);
            if (tracked == null) continue;
            refresh(level, state, pos, tracked);
            if (state.links.get(pos) == tracked) schedule(state, pos, tracked, now + CHECK_INTERVAL);
        }
    }

    private static Tracked track(ServerLevel level, WorldState state, DisplayLinkBlockEntity link) {
        BlockPos pos = link.getBlockPos().immutable();
        Tracked tracked = state.links.get(pos);
        if (tracked != null && tracked.link.get() == link) return tracked;
        if (tracked != null) unschedule(state, pos, tracked);
        tracked = new Tracked(link);
        state.links.put(pos, tracked);
        state.chunks.computeIfAbsent(chunkKey(pos), ignored -> new HashSet<>()).add(pos);
        // Distribute checks over the interval rather than refreshing all loaded links together.
        schedule(state, pos, tracked, level.getGameTime() + 1 + Math.floorMod(pos.asLong(), CHECK_INTERVAL));
        return tracked;
    }

    private static void schedule(WorldState state, BlockPos pos, Tracked tracked, long due) {
        tracked.due = due;
        state.checks.computeIfAbsent(due, ignored -> new LinkedHashSet<>()).add(pos);
    }

    private static void unschedule(WorldState state, BlockPos pos, Tracked tracked) {
        Set<BlockPos> bucket = state.checks.get(tracked.due);
        if (bucket != null && bucket.remove(pos) && bucket.isEmpty()) state.checks.remove(tracked.due);
    }

    private static void refresh(ServerLevel level, WorldState state, BlockPos pos, Tracked tracked) {
        DisplayLinkBlockEntity link = tracked.link.get();
        if (link == null || link.isRemoved() || !level.hasChunkAt(pos)
                || level.getBlockEntity(pos) != link || !(link.activeSource instanceof StationDisplaySources.TrackedSource)) {
            forget(state, pos, tracked);
            return;
        }
        if (level.hasChunkAt(link.getSourcePosition())
                && !RouteDispatchStationBlock.isPlayerOwnedStation(level.getBlockState(link.getSourcePosition()))) {
            link.updateGatheredData(); // Let Create invalidate its now-missing source once.
            forget(state, pos, tracked);
            return;
        }
        Snapshot next = snapshot(level, link);
        if (next == null) { tracked.last = null; return; }
        if (link.getBlockState().getValue(DisplayLinkBlock.POWERED)) return;
        if (tracked.last != null && tracked.last.matches(next)) return;
        link.updateGatheredData();
        tracked.last = next;
        // provideText records the actual transfer. Never return EMPTY to mean "unchanged".
    }

    private static void forget(WorldState state, BlockPos pos, Tracked tracked) {
        state.links.remove(pos);
        state.pending.remove(pos);
        unschedule(state, pos, tracked);
        Set<BlockPos> chunk = state.chunks.get(chunkKey(pos));
        if (chunk != null && chunk.remove(pos) && chunk.isEmpty()) state.chunks.remove(chunkKey(pos));
    }

    private static Snapshot snapshot(ServerLevel level, DisplayLinkBlockEntity link) {
        BlockPos sourcePos = link.getSourcePosition(), targetPos = link.getTargetPosition();
        if (!level.hasChunkAt(sourcePos) || !level.hasChunkAt(targetPos)) return null;
        if (!(link.activeSource instanceof StationDisplaySources.TrackedSource source)
                || !RouteDispatchStationBlock.isPlayerOwnedStation(level.getBlockState(sourcePos))) return null;
        PlayerStationData data = PlayerStationData.get(level);
        var counters = data.displayCountersAt(sourcePos);
        return new Snapshot(counters == null ? null : counters.stationId(),
                source.textAt(data, sourcePos, counters),
                source, sourcePos, targetPos, link.targetLine, link.getSourceConfig().copy(),
                level.getBlockState(targetPos), new WeakReference<>(level.getBlockEntity(targetPos)));
    }

    private static long chunkKey(BlockPos pos) {
        return net.minecraft.world.level.ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static final class WorldState {
        final Map<BlockPos, Tracked> links = new HashMap<>();
        final Map<Long, Set<BlockPos>> chunks = new HashMap<>();
        final Set<BlockPos> pending = new LinkedHashSet<>();
        final NavigableMap<Long, Set<BlockPos>> checks = new TreeMap<>();
    }
    private static final class Tracked {
        final WeakReference<DisplayLinkBlockEntity> link;
        Snapshot last;
        long due;
        Tracked(DisplayLinkBlockEntity link) { this.link = new WeakReference<>(link); }
    }
    private record Snapshot(UUID stationId, String text, StationDisplaySources.TrackedSource source, BlockPos sourcePos, BlockPos targetPos,
                            int line, CompoundTag config, BlockState targetState, WeakReference<BlockEntity> target) {
        boolean matches(Snapshot other) {
            return Objects.equals(stationId, other.stationId) && text.equals(other.text) && source == other.source
                    && sourcePos.equals(other.sourcePos) && targetPos.equals(other.targetPos) && line == other.line
                    && config.equals(other.config) && targetState.equals(other.targetState) && target.get() == other.target.get();
        }
    }
}
