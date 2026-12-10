// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.RouteStationData;
import cn.blockforge.generated.createareofreight.application.station.SourceDiscoveryQueue;
import cn.blockforge.generated.createareofreight.application.station.PlatformIntegritySchedule;
import cn.blockforge.generated.createareofreight.application.station.StationOrderSchedule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.ChunkPos;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 验证拆站、原地重建的请求隔离，以及大量站点的独立 区块事件驱动 周期。 */
public final class StationMaintenanceLifecycleRegression {
    public static void main(String[] args) throws Exception {
        checkDiscoveryCancellation();
        checkExhaustionAndRetry();
        checkPlatformChecks();
        checkOrderDeadlines();
        checkSavedRouteChunkIndex();
        checkIntegration(args.length == 0 ? Path.of(".") : Path.of(args[0]));
        System.out.println("Station maintenance lifecycle regression checks passed.");
    }

    private static void checkDiscoveryCancellation() {
        var queue = new SourceDiscoveryQueue<String, String, Integer>();
        request(queue, "A:normal", "A", 0, List.of(1, 2, 3));
        request(queue, "A:normal", "A", 0, List.of(99));
        request(queue, "A:long", "A", 0, List.of(3, 4));
        request(queue, "B:normal", "B", 0, List.of(5, 6));
        while (queue.enumerate(0)) {}
        var started = queue.poll(0);
        require(started.job() == 1 && queue.isCurrent(started), "started work must be valid before cancellation");
        require(queue.pendingCount() == 5, "active searches must buffer at most two jobs per request");
        queue.cancelSource("A");
        require(!queue.isCurrent(started), "already started work must become invalid when source is removed");
        require(queue.requestCount() == 1 && queue.pendingCount() == 2,
                "all ranges of A must be released while B is retained");
        request(queue, "A:normal", "A", 1, List.of(1, 2));
        require(!queue.isCurrent(started), "same coordinates and range must never reactivate an old result");
        var other = queue.poll(1);
        require(other.key().equals("B:normal") && queue.isCurrent(other), "other stations must remain valid");
        queue.pause(other, 1);
        require(queue.isCurrent(other), "paused requests must retain current in-flight results");
        while (queue.enumerate(1)) {}
        var rebuilt = queue.poll(1);
        require(rebuilt.key().equals("A:normal") && queue.isCurrent(rebuilt), "rebuilt request must have a new identity");
        queue.cancelSource("A");
        request(queue, "B:normal", "B", 20, List.of(98));
        require(queue.poll(20) == null, "paused requests must respect their recheck interval");
        request(queue, "B:normal", "B", 21, List.of(99));
        var resumedFirst = queue.poll(21);
        var resumedSecond = queue.poll(21);
        require(resumedFirst.job() == 5 && resumedSecond.job() == 6,
                "refill must reuse the paused request and keep its candidate order");
        queue.complete(resumedFirst, 21, false);
        queue.complete(resumedSecond, 21, false);
        request(queue, "B:normal", "B", 22, List.of(98));
        require(!queue.enumerate(22), "exhausted searches must stay dormant");
        request(queue, "B:normal", "B", 6021, List.of(98));
        require(!queue.enumerate(6021), "exhausted searches must not restart after the old backoff");
        queue.cancelSource("B");
        require(queue.requestCount() == 0 && queue.pendingCount() == 0 && queue.poll(6022) == null,
                "completed and queued request records must both be released");
        for (int i = 0; i < 10_000; i++) {
            request(queue, "A:normal", "A", 0, List.of(1));
            queue.cancelSource("A");
        }
        require(queue.requestCount() == 0 && queue.pendingCount() == 0,
                "repeated demolition/rebuild must not accumulate request records");
        request(queue, "C:normal", "C", 0, List.of(7, 8));
        queue.enumerate(0);
        var unloading = queue.poll(0);
        queue.clear();
        require(!queue.isCurrent(unloading) && queue.requestCount() == 0 && queue.pendingCount() == 0,
                "world unload must invalidate outstanding results and free pending jobs");
    }

    private static void checkExhaustionAndRetry() {
        var queue = new SourceDiscoveryQueue<String, String, Integer>();
        request(queue, "normal-A", "station", 0, List.of(1, 2, 3));
        for (int expected = 1; expected <= 3; expected++) {
            require(queue.enumerate(0), "a small ring must enumerate all three cells");
            var work = queue.poll(0);
            require(work.job() == expected, "unexpected candidate order");
            if (expected != 3) queue.complete(work, 0, false);
            else {
                queue.request("normal-A", "station", 6001, () -> { throw new AssertionError("scanned while a result was in flight"); },
                        () -> { throw new AssertionError("recreated the cursor before the last result"); });
                queue.complete(work, 6001, true);
            }
        }
        require(!queue.enumerate(6600) && queue.poll(6600) == null, "a failed cell must wait for its retry interval");
        queue.enumerate(6601);
        var retry = queue.poll(6601);
        require(retry != null && retry.job() == 3, "retry must only rerun the failed cell");
        queue.complete(retry, 6601, false);
        require(!queue.enumerate(6601), "successful retry must exhaust the ring");
        request(queue, "unrelated", "station", 6601, List.of());
        queue.invalidate("normal-A"::equals);
        require(queue.requestCount() == 1, "range edits must retain unrelated exhaustion markers");
        request(queue, "normal-B", "station", 6601, List.of(9));
        queue.enumerate(6601);
        var oldRange = queue.poll(6601);
        queue.invalidate("normal-B"::equals);
        require(!queue.isCurrent(oldRange), "range edits must drop results already in flight");
        request(queue, "normal-A", "station", 6602, List.of(7));
        require(queue.enumerate(6602) && queue.poll(6602).job() == 7,
                "switching back to the original range must start a fresh scan");
    }

    private static void request(SourceDiscoveryQueue<String, String, Integer> queue,
                                String key, String source, long now, List<Integer> jobs) {
        queue.request(key, source, now, () -> true, () -> {
            var iterator = jobs.iterator();
            return new SourceDiscoveryQueue.Cursor<>() {
                @Override public boolean hasNext() { return iterator.hasNext(); }
                @Override public Integer advance() { return iterator.next(); }
            };
        });
    }

    private static void checkPlatformChecks() {
        var schedule = new PlatformIntegritySchedule<String, String>();
        schedule.reindex("A", Set.of(1L, 2L));
        schedule.reindex("B", Set.of(2L, 3L));
        require(schedule.poll() == null, "station registration alone must not schedule a scan");
        require(schedule.inChunk(2L).equals(Set.of("A", "B")) && schedule.inChunk(1L).equals(Set.of("A")),
                "shared and cross-chunk platforms must be discoverable through the chunk index");
        schedule.enqueue("A", null);
        schedule.enqueue("A", "platform 1");
        schedule.enqueue("A", "platform 1");
        schedule.enqueue("B", "platform 2");
        require(schedule.poll().equals(new PlatformIntegritySchedule.Check<>("A", null)),
                "a core-only check must survive deduplication");
        require(schedule.poll().equals(new PlatformIntegritySchedule.Check<>("B", "platform 2")),
                "queued stations must take turns");
        require(schedule.poll().equals(new PlatformIntegritySchedule.Check<>("A", "platform 1"))
                        && schedule.poll() == null,
                "duplicate checks must run once and the queue must remain idle without new events");
        schedule.reindex("A", Set.of(1L, 4L));
        require(schedule.inChunk(2L).equals(Set.of("B")) && schedule.inChunk(4L).equals(Set.of("A")),
                "rescanning must replace old chunk associations");
        schedule.enqueue("A", "platform 3");
        schedule.remove("A");
        require(schedule.inChunk(1L).isEmpty() && schedule.inChunk(4L).isEmpty() && schedule.poll() == null,
                "station removal must discard both index entries and pending checks");
    }

    private static void checkOrderDeadlines() {
        var schedule = new StationOrderSchedule<String>();
        schedule.schedule("A", 100);
        schedule.schedule("B", 50);
        schedule.schedule("A", 10);
        require(schedule.poll(9) == null && "A".equals(schedule.poll(10)),
                "a loaded station must run at its rescheduled deadline");
        schedule.cancel("B");
        require(schedule.poll(100) == null, "unloading must remove the deadline and rescheduling must replace it");
        schedule.schedule("B", 101);
        schedule.schedule("B", 101);
        require("B".equals(schedule.poll(101)) && schedule.poll(101) == null,
                "reloading must resume maintenance without duplicate notifications");
        for (int i = 0; i < 12; i++) schedule.schedule("station " + i, 102);
        for (int i = 0; i < 8; i++) require(("station " + i).equals(schedule.poll(102)),
                "the due queue must retain insertion order within a deadline");
        require("station 8".equals(schedule.poll(103)), "work outside the tick budget must remain queued");
    }

    private static void checkSavedRouteChunkIndex() throws Exception {
        var save = new CompoundTag();
        var routes = new ListTag();
        var route = new CompoundTag();
        route.putUUID("Id", UUID.randomUUID());
        route.putUUID("Owner", UUID.randomUUID());
        route.putBoolean("Enabled", true);
        var stops = new ListTag();
        for (int x : new int[]{0, 160, 320}) {
            var stop = new CompoundTag();
            stop.putLong("Position", new BlockPos(x, 64, 0).asLong());
            stop.putUUID("Id", UUID.randomUUID());
            stops.add(stop);
        }
        route.put("Stops", stops);
        routes.add(route);
        save.put("Routes", routes);

        var load = RouteStationData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        load.setAccessible(true);
        var restored = (RouteStationData) load.invoke(null, save, null);
        var field = RouteStationData.class.getDeclaredField("orderMaintenance");
        field.setAccessible(true);
        var due = (StationOrderSchedule<?>) field.get(restored);
        long terminus = ChunkPos.asLong(0, 0);
        long middle = ChunkPos.asLong(10, 0);
        require(due.poll(10L) == null, "saved routes must not wake unloaded pools");
        restored.stationChunkChanged(terminus, true, 11L);
        restored.stationChunkChanged(middle, true, 11L);
        restored.stationChunkChanged(terminus, false, 11L);
        require(due.poll(10L) == null && due.poll(11L) != null && due.poll(11L) != null && due.poll(11L) == null,
                "only the two direction pools at the loaded middle stop must wake");
        restored.stationChunkChanged(terminus, true, 12L);
        require(due.poll(12L) != null && due.poll(12L) == null,
                "only one direction pool must resume when the terminus is reloaded");
    }

    private static void checkIntegration(Path root) throws Exception {
        String prefix = "src/main/java/cn/blockforge/generated/createareofreight/";
        String generated = Files.readString(root.resolve(prefix + "GeneratedMod.java"));
        String players = Files.readString(root.resolve(prefix + "PlayerStationData.java"));
        String wild = Files.readString(root.resolve(prefix + "StationWorldData.java"));
        String playerBlock = Files.readString(root.resolve(prefix + "block/PlayerDispatchStationBlock.java"));
        String routes = Files.readString(root.resolve(prefix + "RouteStationData.java"));
        String cargo = Files.readString(root.resolve(prefix + "CargoIndexService.java"));
        String events = Files.readString(root.resolve(prefix + "infrastructure/neoforge/ServerEvents.java"));
        require(events.contains("wildStations.stationChunkChanged(level, chunk, loaded)")
                        && events.contains("routeStations.stationChunkChanged(chunk, loaded, level.getGameTime())")
                        && wild.contains("orderMaintenance.poll(now)") && wild.contains("predictionValidation.poll(now)")
                        && wild.contains("orderMaintenance.cancel(station)")
                        && routes.contains("orderMaintenance.poll(now)") && routes.contains("deactivatePool(pool)")
                        && routes.contains("routeStationRevision()") && !routes.contains("schedule.get(cursor"),
                "only loaded stations should schedule due pool orders, with independent prediction validation");
        int expiration = cargo.indexOf("public static void cleanupExpiredCargo");
        int endExpiration = cargo.indexOf("\n    }", expiration);
        String expireMethod = cargo.substring(expiration, endExpiration);
        require(expireMethod.contains("index.pollExpired(cutoff)") && !expireMethod.contains("index.records()")
                        && !expireMethod.contains("tick(level)"),
                "expiration must read only due cargo and must not re-enter cargo tick maintenance");
        int resultLoop = generated.indexOf("done = discovery.results.poll()");
        int release = generated.indexOf("discovery.inFlight = Math.max(0, discovery.inFlight - 1)", resultLoop);
        int apply = generated.indexOf("applyDiscoveryResult(level, data, discovery, done, now)", resultLoop);
        int applyMethod = generated.indexOf("private static void applyDiscoveryResult(");
        int validate = generated.indexOf("discovery.requests.isCurrent(task)", applyMethod);
        int register = generated.indexOf("registerDiscoveryResult(level, data", applyMethod);
        require(resultLoop >= 0 && release > resultLoop && release < apply && validate > applyMethod && validate < register,
                "cancelled results must release concurrency slots before being rejected, before any world registration");
        require(players.contains("forgetDiscoverySource(level, pos)") && playerBlock.contains("protected void onRemove")
                        && wild.contains("GeneratedMod.cancelDestinationDiscovery(level, source)"),
                "block replacement and fallback removal must clean all layers of source deduplication");
        String platform = Files.readString(root.resolve(prefix + "block/FreightPlatformBlock.java"));
        int integrity = generated.indexOf(".tickPlatformIntegrity(level)");
        int worldgenGate = generated.indexOf("if (!canDiscoverInternalStations(level)", integrity);
        int orderTick = generated.indexOf(".playerStations(level).tick(level)", integrity);
        require(integrity > 0 && orderTick > integrity && worldgenGate > orderTick
                        && !players.contains("PeriodicStationSchedule")
                        && players.contains("platformChecks.poll()")
                        && players.contains("platformBlockChanged(position)")
                        && events.contains("data.stationChunkLoaded(level, chunk)")
                        && events.contains("data.stationChunkUnloaded(chunk)")
                        && players.contains("orderMaintenance.poll(gameTime)")
                        && !players.contains("refreshCursor")
                        && platform.contains("routePlatformChanged(server, pos)")
                        && players.contains("platformChunksLoaded(level, platform)"),
                "loaded player station checks must run in every dimension, outside refresh rotation, without forcing platform chunks");
        require(wild.contains("tag.putBoolean(\"DiscoverySourceRemoved\", discoverySourceRemoved)")
                        && wild.contains("station.discoverySourceRemoved = tag.getBoolean(\"DiscoverySourceRemoved\")"),
                "a removed wild source must not restart its discovery requests after a server restart");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
