// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station;

import java.util.LinkedHashMap;

/** Short critical sections only: generation producers cannot lose a notification during a drain. */
public final class CoalescingStationQueue<K, V> {
    private final LinkedHashMap<K, V> entries = new LinkedHashMap<>();
    public synchronized void add(K key, V value) { entries.putIfAbsent(key, value); }
    public synchronized V poll() {
        var iterator = entries.values().iterator();
        if (!iterator.hasNext()) return null;
        V value = iterator.next();
        iterator.remove();
        return value;
    }
    public synchronized boolean isEmpty() { return entries.isEmpty(); }
    public synchronized int size() { return entries.size(); }
}
