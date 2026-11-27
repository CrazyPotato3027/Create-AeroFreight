// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station;

import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.function.IntBinaryOperator;

/** Bounded shared terrain results, including nulls; calculation never holds the cache monitor. */
public final class StationSiteCache<K, V> {
    private final int capacity;
    private final Map<K, CompletableFuture<V>> entries = new LinkedHashMap<>(16, .75f, true);

    public StationSiteCache(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("capacity");
        this.capacity = capacity;
    }

    /** Only used on generation/discovery workers, never waited on by registration's main-thread pump. */
    public V resolve(K key, Supplier<V> calculation) {
        return resolve(key, calculation, true);
    }

    public V resolve(K key, Supplier<V> calculation, boolean mayWait) {
        CompletableFuture<V> result;
        boolean owner = false;
        synchronized (this) {
            result = entries.get(key);
            if (result == null) {
                owner = true;
                result = new CompletableFuture<>();
                entries.put(key, result);
                while (entries.size() > capacity) entries.remove(entries.keySet().iterator().next());
            }
        }
        // Compatibility callers can still request a site synchronously. Never make them wait for
        // a discovery worker; deterministic duplicate work is preferable to a new main-thread stall.
        if (!owner && !mayWait && !result.isDone()) return calculation.get();
        if (owner) {
            try {
                result.complete(calculation.get());
            } catch (RuntimeException | Error failure) {
                synchronized (this) { entries.remove(key, result); }
                result.completeExceptionally(failure);
                throw failure;
            }
        }
        return result.join();
    }

    public synchronized int size() { return entries.size(); }

    /** Per-resolution samples only: do not turn terrain columns into an unbounded world cache. */
    public static IntBinaryOperator memoizedHeight(IntBinaryOperator source) {
        Map<Long, Integer> samples = new HashMap<>();
        return (x, z) -> samples.computeIfAbsent(((long) x << 32) ^ (z & 0xffffffffL),
                ignored -> source.applyAsInt(x, z));
    }
}
