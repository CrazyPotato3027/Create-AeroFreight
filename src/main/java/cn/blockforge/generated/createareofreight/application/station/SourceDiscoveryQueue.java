// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Main-thread discovery scheduler. Request identity protects against results from demolished stations. */
public final class SourceDiscoveryQueue<K, S, J> {
    private static final int MAX_BUFFERED_JOBS = 32;
    private static final int JOBS_PER_REQUEST = 2;
    private static final int PAUSE_RECHECK_TICKS = 20;
    private static final int FAILED_JOB_RETRY_TICKS = 600;
    private final Map<K, Request<K, J>> requests = new HashMap<>();
    private final Map<S, Set<K>> sources = new HashMap<>();
    private final Set<Request<K, J>> enumerating = new LinkedHashSet<>();
    private final Set<Request<K, J>> ready = new LinkedHashSet<>();
    private final ArrayDeque<Retry<K, J>> retries = new ArrayDeque<>();
    private int bufferedJobs;

    public interface Cursor<J> {
        boolean hasNext();
        J advance();
    }

    public static final class Work<K, J> {
        private final Request<K, J> request;
        private final J job;

        private Work(Request<K, J> request, J job) {
            this.request = request;
            this.job = job;
        }

        public K key() { return request.key; }
        public J job() { return job; }
    }

    private static final class Request<K, J> {
        private final K key;
        private Cursor<J> cursor;
        private final ArrayDeque<J> pending = new ArrayDeque<>();
        private int inFlight;
        private int retryCount;
        private boolean paused;
        private long retryAt;

        private Request(K key, Cursor<J> cursor) {
            this.key = key;
            this.cursor = cursor;
        }
    }

    private record Retry<K, J>(Work<K, J> work, long readyAt) {}

    public void request(K key, S source, long now, BooleanSupplier needsCandidates, Supplier<Cursor<J>> start) {
        Request<K, J> request = requests.get(key);
        if (request != null) {
            if (!request.paused || now < request.retryAt) return;
            request.retryAt = now + PAUSE_RECHECK_TICKS;
        }
        if (!needsCandidates.getAsBoolean()) return;
        if (request == null) {
            request = new Request<>(key, start.get());
            requests.put(key, request);
            sources.computeIfAbsent(source, ignored -> new HashSet<>()).add(key);
        }
        if (request.paused) {
            bufferedJobs += request.pending.size();
            request.paused = false;
        }
        schedule(request);
    }

    private void schedule(Request<K, J> request) {
        if (request.paused || request.cursor == null) return;
        boolean hasRegions = request.cursor.hasNext();
        if (hasRegions && request.retryCount == 0 && request.pending.size() < JOBS_PER_REQUEST) enumerating.add(request);
        else enumerating.remove(request);
        if (!request.pending.isEmpty()) ready.add(request);
        if (!hasRegions && request.pending.isEmpty() && request.inFlight == 0 && request.retryCount == 0) {
            request.cursor = null; // Exhausted for this world session. Release the traversal state.
            enumerating.remove(request);
        }
    }

    /** Advance one cursor, rotating it behind the other active sources. */
    public boolean enumerate(long now) {
        releaseRetries(now);
        if (bufferedJobs >= MAX_BUFFERED_JOBS) return false;
        var iterator = enumerating.iterator();
        if (!iterator.hasNext()) return false;
        Request<K, J> request = iterator.next();
        iterator.remove();
        J job = request.cursor.advance();
        if (job != null) {
            request.pending.addLast(job);
            bufferedJobs++;
        }
        schedule(request);
        return true;
    }

    public Work<K, J> poll(long now) {
        var iterator = ready.iterator();
        if (!iterator.hasNext()) return null;
        Request<K, J> request = iterator.next();
        iterator.remove();
        J job = request.pending.removeFirst();
        bufferedJobs--;
        request.inFlight++;
        schedule(request);
        return new Work<>(request, job);
    }

    public void complete(Work<K, J> work, long now, boolean retry) {
        if (!isCurrent(work)) return;
        Request<K, J> request = work.request;
        request.inFlight--;
        if (retry) {
            request.retryCount++;
            enumerating.remove(request);
            retries.addLast(new Retry<>(work, now + FAILED_JOB_RETRY_TICKS));
        }
        schedule(request);
    }

    private void releaseRetries(long now) {
        while (!retries.isEmpty() && retries.peekFirst().readyAt() <= now && bufferedJobs < MAX_BUFFERED_JOBS) {
            Work<K, J> work = retries.removeFirst().work();
            Request<K, J> request = work.request;
            request.retryCount--;
            request.pending.addLast(work.job());
            if (!request.paused) bufferedJobs++;
            schedule(request);
        }
    }

    public boolean isCurrent(Work<K, J> work) {
        return requests.get(work.key()) == work.request;
    }

    /** Put the unsubmitted job back so a later refresh can resume at exactly this point. */
    public void pause(Work<K, J> work, long now) {
        Request<K, J> request = work.request;
        if (!isCurrent(work)) return;
        request.inFlight--;
        request.paused = true;
        request.retryAt = now + PAUSE_RECHECK_TICKS;
        enumerating.remove(request);
        ready.remove(request);
        bufferedJobs -= request.pending.size();
        request.pending.addFirst(work.job);
    }

    public void cancelSource(S source) {
        Set<K> keys = sources.remove(source);
        if (keys == null) return;
        keys.forEach(this::removeRequest);
        retries.removeIf(retry -> !isCurrent(retry.work()));
    }

    public void invalidate(Predicate<K> affected) {
        sources.values().removeIf(keys -> {
            keys.removeIf(key -> {
                if (!affected.test(key)) return false;
                removeRequest(key);
                return true;
            });
            return keys.isEmpty();
        });
        retries.removeIf(retry -> !isCurrent(retry.work()));
    }

    private void removeRequest(K key) {
        Request<K, J> request = requests.remove(key);
        enumerating.remove(request);
        ready.remove(request);
        if (!request.paused) bufferedJobs -= request.pending.size();
        request.pending.clear();
    }

    public void clear() {
        requests.clear();
        sources.clear();
        enumerating.clear();
        ready.clear();
        retries.clear();
        bufferedJobs = 0;
    }

    public int requestCount() { return requests.size(); }
    public int pendingCount() { return bufferedJobs; }
}
