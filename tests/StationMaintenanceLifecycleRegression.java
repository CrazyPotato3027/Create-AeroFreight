// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.application.station.SourceDiscoveryQueue;
import cn.blockforge.generated.createareofreight.application.station.PeriodicStationSchedule;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 验证拆站、原地重建的请求隔离，以及大量站点的独立 100 tick 周期。 */
public final class StationMaintenanceLifecycleRegression {
    public static void main(String[] args) throws Exception {
        checkDiscoveryCancellation();
        checkExhaustionAndRetry();
        checkPeriodicChecks();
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

    private static void checkPeriodicChecks() {
        for (int count : new int[]{16, 24, 1_600, 10_000}) {
            var schedule = new PeriodicStationSchedule<Integer>(100);
            for (int i = 0; i < count; i++) schedule.add(i, i * 31_337L);
            Map<Integer, Long> last = new HashMap<>();
            Map<Integer, Integer> checks = new HashMap<>();
            for (long tick = 0; tick < 1_000; tick++) {
                for (int station : schedule.due(tick)) {
                    Long previous = last.put(station, tick);
                    if (previous != null) require(tick - previous == 100,
                            "every loaded station must have an exact 100 tick interval");
                    checks.merge(station, 1, Integer::sum);
                }
            }
            require(checks.size() == count && checks.values().stream().allMatch(value -> value == 10),
                    "every station must be checked, regardless of the order-maintenance budget");
            for (int i = 0; i < count; i += 2) schedule.remove(i, i * 31_337L);
            Set<Integer> remaining = new HashSet<>();
            for (long tick = 1_000; tick < 1_100; tick++) remaining.addAll(schedule.due(tick));
            require(remaining.size() == count / 2 && remaining.stream().allMatch(value -> value % 2 == 1),
                    "station removal must clean its scheduled checks without disturbing others");
        }
        var schedule = new PeriodicStationSchedule<String>(100);
        schedule.add("loaded", -12345L);
        schedule.add("temporarily unloaded", Long.MIN_VALUE);
        int unloadedChecks = 0;
        int resumedChecks = 0;
        for (long tick = 0; tick < 300; tick++) {
            for (String station : schedule.due(tick)) {
                boolean loaded = !station.equals("temporarily unloaded") || tick >= 200;
                if (!loaded) continue;
                if (station.equals("temporarily unloaded")) resumedChecks++;
                else unloadedChecks++;
            }
        }
        require(unloadedChecks == 3 && resumedChecks == 1, "unloading must defer checks and loading must resume them");
    }

    private static void checkIntegration(Path root) throws Exception {
        String prefix = "src/main/java/cn/blockforge/generated/createareofreight/";
        String generated = Files.readString(root.resolve(prefix + "GeneratedMod.java"));
        String players = Files.readString(root.resolve(prefix + "PlayerStationData.java"));
        String wild = Files.readString(root.resolve(prefix + "StationWorldData.java"));
        String playerBlock = Files.readString(root.resolve(prefix + "block/PlayerDispatchStationBlock.java"));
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
        int integrity = generated.indexOf(".tickPlatformIntegrity(level)");
        int dimensionGate = generated.indexOf("if (!level.dimension().equals(Level.OVERWORLD)) return;",
                generated.indexOf("public static void tickServerLevel"));
        require(integrity > 0 && integrity < dimensionGate && !players.contains("gameTime % 100L == 0L")
                        && players.contains("platformChecks.due(level.getGameTime())")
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
