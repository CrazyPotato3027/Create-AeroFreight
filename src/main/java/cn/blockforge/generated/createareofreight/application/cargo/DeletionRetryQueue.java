// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.cargo;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Predicate;

/** Per-container retry scheduling. Stores identifiers only; never retains worlds or cargo NBT. */
public final class DeletionRetryQueue<K> {
    private final Set<K> pending = new LinkedHashSet<>();
    private final long interval;
    private final int budget;
    private long nextAttempt;

    public DeletionRetryQueue(long interval, int budget) {
        if (interval < 1 || budget < 1) throw new IllegalArgumentException("Retry interval and budget must be positive");
        this.interval = interval;
        this.budget = budget;
    }

    public boolean contains(K key) { return pending.contains(key); }

    public void remove(K key) { pending.remove(key); }

    public void schedule(K key, long now) {
        if (pending.add(key) && pending.size() == 1) nextAttempt = now + interval;
    }

    public void retryDue(long now, Predicate<K> completed) {
        if (pending.isEmpty() || now < nextAttempt) return;
        nextAttempt = now + interval;
        int count = Math.min(budget, pending.size());
        for (int i = 0; i < count; i++) {
            K key = pending.iterator().next();
            pending.remove(key);
            boolean done = false;
            try {
                done = completed.test(key);
            } finally {
                if (!done) pending.add(key);
            }
        }
    }

    public int size() { return pending.size(); }
}
