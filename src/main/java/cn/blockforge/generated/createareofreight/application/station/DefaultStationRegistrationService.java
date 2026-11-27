// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.LoadedStationBlocks;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Generation only submits notices. World mutation is cooperative, bounded and never loads chunks. */
public final class DefaultStationRegistrationService implements StationRegistrationService {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long TICK_BUDGET_NANOS = 2_000_000L;
    private static final int REGISTRATIONS_PER_TICK = 2;
    private static final int POSITIONS_PER_TICK = 512;
    private static final int MAX_PREPARATIONS = 4;
    private final StationDataRepository stationData;
    private final ConcurrentMap<ServerLevel, PendingRegistrations> pendingByLevel = new ConcurrentHashMap<>();
    private final Set<ServerLevel> closedLevels = Collections.newSetFromMap(new WeakHashMap<>());
    private final Set<CompletableFuture<?>> preparations = new HashSet<>();
    private MinecraftServer budgetServer;
    private int budgetTick = Integer.MIN_VALUE;
    private StationWorkBudget budget;

    public DefaultStationRegistrationService(StationDataRepository stationData) { this.stationData = stationData; }

    @Override public void queueDefault(ServerLevel level, BlockPos anchor) { queueDefault(level, anchor, null, null); }
    @Override public void queueCompatible(ServerLevel level, BlockPos anchor) { queueCompatible(level, anchor, null, null); }
    @Override public void queueDefault(ServerLevel level, BlockPos anchor, String template, ChunkPos changedChunk) {
        if (anchor != null) queue(level, new Entry(anchor.immutable(), Kind.DEFAULT, template, changedChunk));
    }
    @Override public void queueCompatible(ServerLevel level, BlockPos anchor, String template, ChunkPos changedChunk) {
        if (anchor != null) queue(level, new Entry(anchor.immutable(), Kind.COMPATIBLE, template, changedChunk));
    }
    @Override public void queueRejected(ServerLevel level, BlockPos anchor) {
        if (anchor != null) queue(level, new Entry(anchor.immutable(), Kind.REJECTED, null, null));
    }
    @Override public void queueRefresh(ServerLevel level, BlockPos anchor) {
        if (anchor != null) queue(level, new Entry(anchor.immutable(), Kind.REFRESH, null, null));
    }
    @Override public void chunkLoaded(ServerLevel level, ChunkPos chunk) {
        queue(level, new Entry(new BlockPos(chunk.getMinBlockX(), 0, chunk.getMinBlockZ()), Kind.LOADED, null, chunk));
    }

    @Override public void queueRouteStation(ServerLevel level, BlockPos core) {
        queue(level, new Entry(core.immutable(), Kind.ROUTE, null, null));
    }

    private void queue(ServerLevel level, Entry entry) {
        if (level == null) return;
        synchronized (closedLevels) {
            if (closedLevels.contains(level)) return;
            pendingByLevel.compute(level, (ignored, pending) -> {
                if (pending == null) pending = new PendingRegistrations();
                pending.incoming.add(entry, entry);
                return pending;
            });
        }
    }

    @Override public void unload(ServerLevel level) {
        synchronized (closedLevels) {
            closedLevels.add(level);
            PendingRegistrations pending = pendingByLevel.remove(level);
            if (pending != null) for (Job job : pending.jobs.values()) {
                if (job.preparation != null) { job.preparation.cancel(false); preparations.remove(job.preparation); }
            }
        }
        if (pendingByLevel.isEmpty()) { budgetServer = null; budget = null; preparations.clear(); }
    }

    @Override public void drain(ServerLevel level) {
        PendingRegistrations pending = pendingByLevel.get(level);
        if (pending == null) return;
        if (budget == null || budgetServer != level.getServer() || budgetTick != level.getServer().getTickCount()) {
            budgetServer = level.getServer();
            budgetTick = budgetServer.getTickCount();
            budget = new StationWorkBudget(TICK_BUDGET_NANOS, REGISTRATIONS_PER_TICK, POSITIONS_PER_TICK, 128);
        }
        preparations.removeIf(CompletableFuture::isDone);
        long tick = level.getGameTime();
        for (int i = 0; i < 16 && budget.tryTask(); i++) {
            Entry entry = pending.incoming.poll();
            if (entry == null) break;
            if (entry.kind() == Kind.LOADED) {
                pending.recoveries.putIfAbsent(entry.changedChunk(), new Recovery(entry.changedChunk()));
            } else if (entry.kind() == Kind.ROUTE) {
                pending.routeStations.putIfAbsent(entry.anchor(), tick);
            } else {
                Job job = pending.jobs.computeIfAbsent(entry.anchor(), Job::new);
                if (entry.kind() == Kind.REJECTED) job.rejected = true;
                else {
                    job.registration |= entry.kind() != Kind.REFRESH;
                    job.internal |= entry.kind() == Kind.DEFAULT;
                    if (entry.template() != null) job.template = entry.template();
                    if (entry.changedChunk() == null) job.fullRefresh = true;
                    else job.changedChunks.add(entry.changedChunk());
                }
            }
        }
        LoadedStationBlocks access = new LoadedStationBlocks(level);
        for (int i = Math.min(4, pending.jobs.size()); i > 0 && budget.tryTask(); i--) {
            var iterator = pending.jobs.entrySet().iterator();
            Job job = iterator.next().getValue(); iterator.remove();
            if (tick < job.nextAttempt || !process(level, pending, job, access, tick)) pending.jobs.put(job.anchor, job);
        }
        // Loaded-core recovery makes delayed registration/edge work reconstructible after a restart.
        for (int i = Math.min(2, pending.recoveries.size()); i > 0 && budget.tryTask(); i--) {
            var iterator = pending.recoveries.entrySet().iterator();
            Recovery recovery = iterator.next().getValue(); iterator.remove();
            if (!recover(level, pending, recovery, tick)) pending.recoveries.put(recovery.chunk, recovery);
        }
        for (int i = Math.min(2, pending.routeStations.size()); i > 0 && budget.tryTask(); i--) {
            var iterator = pending.routeStations.entrySet().iterator();
            var entry = iterator.next();
            BlockPos core = entry.getKey();
            long due = entry.getValue();
            iterator.remove();
            if (tick < due) pending.routeStations.put(core, due);
            else if (!registerRouteCore(level, core)) pending.routeStations.put(core, tick + 40);
        }
        for (int i = Math.min(4, pending.refreshes.size()); i > 0 && budget.tryTask(); i--) {
            var iterator = pending.refreshes.entrySet().iterator();
            var entry = iterator.next(); BlockPos anchor = entry.getKey(); StationPlatformRefresh refresh = entry.getValue();
            iterator.remove();
            refresh.step(access, budget, tick, 64);
            if (!refresh.isComplete()) pending.refreshes.put(anchor, refresh);
        }
        pendingByLevel.computeIfPresent(level, (ignored, current) ->
                current == pending && current.isEmpty() ? null : current);
    }

    private boolean process(ServerLevel level, PendingRegistrations pending, Job job, LoadedStationBlocks access, long tick) {
        if (job.rejected && !job.registration) {
            if (!budget.tryRegistration()) return false;
            stationData.wildStations(level).rejectGeneratedStation(level, job.anchor);
            return true;
        }
        CoreProbe probe = findCore(access, job.anchor);
        BlockPos core = probe.core();
        if (core == null) {
            if (!probe.waiting()) return true; // Already loaded but removed/absent: never resurrect it.
            job.nextAttempt = tick + 20; return false;
        }
        StationWorldData knownData = stationData.wildStations(level);
        List<BlockPos> storedChecks = knownData.platformEdgeChecks(job.anchor);
        if (job.template == null && knownData.isConfirmedStation(job.anchor) && storedChecks != null) {
            if (!budget.tryRegistration()) return false;
            StationPlatformRefresh refresh = pending.refreshes.computeIfAbsent(core,
                    ignored -> new StationPlatformRefresh(core.getY() - 1));
            storedChecks.forEach(refresh::includePoint);
            return true;
        }
        long revision = GeneratedMod.stationConfigurationRevision();
        if (job.preparation == null) {
            if (preparations.size() >= MAX_PREPARATIONS) return false;
            job.revision = revision;
            job.preparedTemplate = job.template;
            job.preparedInternal = job.internal;
            job.preparation = GeneratedMod.prepareStationRegistration(level, job.anchor,
                    job.internal && !stationData.wildStations(level).isConfirmedStation(job.anchor), job.template);
            preparations.add(job.preparation);
            return false;
        }
        if (!job.preparation.isDone()) return false;
        GeneratedMod.RegistrationPlan plan;
        try { plan = job.preparation.getNow(null); }
        catch (RuntimeException failure) {
            LOGGER.warn("Station preparation failed at {}; postponing registration", job.anchor, failure);
            job.preparation = null; job.nextAttempt = tick + 200; return false;
        }
        if (revision != job.revision || !Objects.equals(job.template, job.preparedTemplate) || job.internal != job.preparedInternal) {
            job.preparation = null; return false;
        }
        if (!plan.allowed()) return true;
        if (!budget.tryRegistration()) return false;
        StationWorldData data = stationData.wildStations(level);
        if (job.registration && !data.isConfirmedStation(job.anchor)) {
            // The worker already validated internal placement. Never recompute terrain on this thread.
            boolean newlyRegistered = job.internal ? data.registerValidatedGeneratedStation(level, job.anchor)
                    : job.declaredExternal && core.equals(job.anchor)
                            ? registerDeclaredStation(data, level, core)
                            : data.registerCompatGeneratedStation(level, job.anchor);
            if (newlyRegistered) level.playSound(null, core, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, .7f, 1.1f);
        }
        StationPlatformRefresh refresh = pending.refreshes.computeIfAbsent(core,
                ignored -> new StationPlatformRefresh(core.getY() - 1));
        if (job.template != null && plan.layout() != null && core.equals(job.anchor)) {
            BlockPos origin = plan.layout().origin(core);
            List<BlockPos> checks = plan.boundaryChecks().stream().map(origin::offset)
                    .filter(pos -> pos.getY() == core.getY() - 1).toList();
            data.rememberPlatformEdgeChecks(job.anchor, checks);
        }
        List<BlockPos> knownChecks = data.platformEdgeChecks(job.anchor);
        if (knownChecks != null) {
            for (BlockPos pos : knownChecks) {
                if (job.fullRefresh || job.changedChunks.isEmpty() || job.changedChunks.stream().anyMatch(chunk ->
                        pos.getX() >= chunk.getMinBlockX() - 1 && pos.getX() <= chunk.getMaxBlockX() + 1
                                && pos.getZ() >= chunk.getMinBlockZ() - 1 && pos.getZ() <= chunk.getMaxBlockZ() + 1))
                    refresh.includePoint(pos);
            }
            return true;
        }
        // Legacy anchors can differ from the physical core. Retain the original scan envelope there.
        var layout = core.equals(job.anchor) ? plan.layout() : null;
        // Refresh pre-existing platforms immediately outside the template as well. Structure writes
        // skip neighbour notifications, so clipping exactly to the template would leave their edges stale.
        var area = layout == null
                ? new StationPlatformRefresh.Area(core.getX() - 32, core.getZ() - 32, core.getX() + 32, core.getZ() + 32)
                : StationPlatformRefresh.Area.template(core.getX(), core.getZ(), layout.minXOffset(), layout.minZOffset(),
                        layout.maxXOffset(), layout.maxZOffset());
        if (job.fullRefresh || job.changedChunks.isEmpty()) refresh.include(area);
        else for (ChunkPos chunk : job.changedChunks) {
            // One-block halo covers neighbour edges changed by another structure-piece callback.
            refresh.include(area.chunkHalo(chunk.x, chunk.z));
        }
        return true;
    }

    private record CoreProbe(BlockPos core, boolean waiting) {}

    private static boolean registerDeclaredStation(StationWorldData data, ServerLevel level, BlockPos core) {
        data.registerStation(level, core);
        return true;
    }
    private static CoreProbe findCore(LoadedStationBlocks access, BlockPos anchor) {
        boolean waiting = false;
        for (BlockPos pos : new BlockPos[]{anchor, anchor.offset(0, 0, 2), anchor.offset(0, 0, 7), anchor.offset(-1, 0, -9)}) {
            BlockState state = access.read(pos);
            if (state == null) waiting = true;
            else if (state.is(GeneratedMod.DISPATCH_STATION.get())) return new CoreProbe(pos, false);
        }
        return new CoreProbe(null, waiting);
    }

    private boolean recover(ServerLevel level, PendingRegistrations pending, Recovery recovery, long tick) {
        if (tick < recovery.nextAttempt) return false;
        var chunk = level.getChunkSource().getChunkNow(recovery.chunk.x, recovery.chunk.z);
        if (chunk == null) { recovery.nextAttempt = tick + 20; return false; }
        var sections = chunk.getSections();
        int inspected = 0;
        while (recovery.section < sections.length && inspected < 64) {
            if (!budget.tryPosition()) return false;
            var section = sections[recovery.section];
            if (recovery.index == 0 && !section.maybeHas(DefaultStationRegistrationService::isStationCore)) {
                recovery.section++; inspected++; continue;
            }
            int index = recovery.index++;
            int x = index & 15, z = (index >> 4) & 15, y = index >> 8;
            var state = section.getBlockState(x, y, z);
            if (isStationCore(state)) {
                BlockPos core = new BlockPos(recovery.chunk.getMinBlockX() + x,
                        level.getSectionYFromSectionIndex(recovery.section) * 16 + y, recovery.chunk.getMinBlockZ() + z);
                if (state.is(GeneratedMod.ROUTE_DISPATCH_STATION.get())) {
                    var stations = stationData.playerStations(level);
                    if (stations.routeStationNeedsPlatformScan(core)) pending.routeStations.putIfAbsent(core, tick);
                } else {
                    BlockPos anchor = DispatchStationBlock.stationAnchor(level, core);
                    Job job = pending.jobs.computeIfAbsent(anchor, Job::new);
                    job.registration = !stationData.wildStations(level).isConfirmedStation(anchor);
                    if (job.registration) job.declaredExternal = cn.blockforge.generated.createareofreight.infrastructure.minecraft
                            .ExternalStationStructures.world(level).matchesLoadedStructure(level, chunk, core);
                    job.fullRefresh = true;
                }
            }
            if (recovery.index == 4096) { recovery.index = 0; recovery.section++; }
            inspected++;
        }
        return recovery.section == sections.length;
    }

    private static boolean isStationCore(BlockState state) {
        return state.is(GeneratedMod.DISPATCH_STATION.get()) || state.is(GeneratedMod.ROUTE_DISPATCH_STATION.get());
    }

    private boolean registerRouteCore(ServerLevel level, BlockPos core) {
        var chunk = level.getChunkSource().getChunkNow(core.getX() >> 4, core.getZ() >> 4);
        // The next natural load reconstructs unfinished work.
        if (chunk == null || !chunk.getBlockState(core).is(GeneratedMod.ROUTE_DISPATCH_STATION.get())
                || cn.blockforge.generated.createareofreight.block.PlayerDispatchStationBlock.isOnPhysicalStructure(level, core))
            return true;
        var stations = stationData.playerStations(level);
        var structure = cn.blockforge.generated.createareofreight.infrastructure.minecraft.ExternalStationStructures
                .world(level).loadedStructureAt(level, chunk, core);
        if (structure.waiting()) return false;
        if (stations.routeStationId(core) == null) {
            if (structure.pieces().isEmpty()) return true;
            if (!budget.tryRegistration()) return false;
            stations.registerRouteStation(level, core);
        }
        if (!stations.routeStationNeedsPlatformScan(core)) return true;
        if (!budget.tryRegistration()) return false;
        return stations.scanRoutePlatforms(level, core, structure.pieces()) >= 0;
    }

    private enum Kind { DEFAULT, COMPATIBLE, REJECTED, REFRESH, LOADED, ROUTE }
    private record Entry(BlockPos anchor, Kind kind, String template, ChunkPos changedChunk) {}
    private static final class Job {
        final BlockPos anchor;
        final Set<ChunkPos> changedChunks = new HashSet<>();
        boolean internal, rejected, registration, fullRefresh, declaredExternal;
        String template, preparedTemplate;
        boolean preparedInternal;
        long nextAttempt, revision;
        CompletableFuture<GeneratedMod.RegistrationPlan> preparation;
        Job(BlockPos anchor) { this.anchor = anchor; }
    }
    private static final class Recovery {
        final ChunkPos chunk;
        int section, index;
        long nextAttempt;
        Recovery(ChunkPos chunk) { this.chunk = chunk; }
    }
    private static final class PendingRegistrations {
        final CoalescingStationQueue<Entry, Entry> incoming = new CoalescingStationQueue<>();
        final LinkedHashMap<BlockPos, Job> jobs = new LinkedHashMap<>();
        final LinkedHashMap<BlockPos, StationPlatformRefresh> refreshes = new LinkedHashMap<>();
        final LinkedHashMap<ChunkPos, Recovery> recoveries = new LinkedHashMap<>();
        final LinkedHashMap<BlockPos, Long> routeStations = new LinkedHashMap<>();
        boolean isEmpty() { return incoming.isEmpty() && jobs.isEmpty() && refreshes.isEmpty() && recoveries.isEmpty()
                && routeStations.isEmpty(); }
    }
}
