// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.TreeMap;

/** One deadline per station, cancelled immediately when the core unloads. */
public final class StationOrderSchedule<S> {
    private final Map<S, Long> deadlines = new HashMap<>();
    private final TreeMap<Long, LinkedHashSet<S>> due = new TreeMap<>();

    public void schedule(S station, long tick) {
        Long previous = deadlines.put(station, tick);
        if (previous != null && previous == tick) return;
        if (previous != null) unlink(station, previous);
        due.computeIfAbsent(tick, key -> new LinkedHashSet<>()).add(station);
    }

    public void cancel(S station) {
        Long previous = deadlines.remove(station);
        if (previous != null) unlink(station, previous);
    }

    private void unlink(S station, long tick) {
        var stations = due.get(tick);
        stations.remove(station);
        if (stations.isEmpty()) due.remove(tick);
    }

    public S poll(long now) {
        var first = due.firstEntry();
        if (first == null || first.getKey() > now) return null;
        S station = first.getValue().getFirst();
        cancel(station);
        return station;
    }
}
