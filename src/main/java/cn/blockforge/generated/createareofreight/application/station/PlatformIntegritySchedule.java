// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Server-thread index and deduplicated queue for player station platform checks. */
public final class PlatformIntegritySchedule<S, P> {
    private final Map<S, Set<Long>> stationChunks = new HashMap<>();
    private final Map<Long, Set<S>> chunkStations = new HashMap<>();
    private final Map<S, Set<P>> pending = new LinkedHashMap<>();

    public void reindex(S station, Set<Long> chunks) {
        Set<Long> previous = stationChunks.put(station, Set.copyOf(chunks));
        unlink(station, previous);
        for (long chunk : chunks) {
            chunkStations.computeIfAbsent(chunk, key -> new HashSet<>()).add(station);
        }
    }

    public void remove(S station) {
        unlink(station, stationChunks.remove(station));
        pending.remove(station);
    }

    private void unlink(S station, Set<Long> chunks) {
        if (chunks == null) return;
        for (long chunk : chunks) {
            Set<S> stations = chunkStations.get(chunk);
            stations.remove(station);
            if (stations.isEmpty()) chunkStations.remove(chunk);
        }
    }

    public Set<S> inChunk(long chunk) {
        return chunkStations.getOrDefault(chunk, Set.of());
    }

    /** A null platform requests a check of the station core only. */
    public void enqueue(S station, P platform) {
        pending.computeIfAbsent(station, key -> new LinkedHashSet<>()).add(platform);
    }

    public boolean hasPending() {
        return !pending.isEmpty();
    }

    public Check<S, P> poll() {
        var stations = pending.entrySet().iterator();
        if (!stations.hasNext()) return null;
        var entry = stations.next();
        S station = entry.getKey();
        Set<P> checks = entry.getValue();
        var platforms = checks.iterator();
        P platform = platforms.next();
        platforms.remove();
        stations.remove();
        if (!checks.isEmpty()) pending.put(station, checks);
        return new Check<>(station, platform);
    }

    public record Check<S, P>(S station, P platform) {}
}
