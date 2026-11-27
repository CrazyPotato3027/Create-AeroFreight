// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station;

import java.util.function.LongSupplier;

/** A shared, cooperative server-tick budget; each world receives small work quanta. */
public final class StationWorkBudget {
    private final LongSupplier clock;
    private final long started;
    private final long duration;
    private int registrations;
    private int positions;
    private int tasks;

    public StationWorkBudget(long duration, int registrations, int positions, int tasks) {
        this(System::nanoTime, duration, registrations, positions, tasks);
    }

    public StationWorkBudget(LongSupplier clock, long duration, int registrations, int positions, int tasks) {
        this.clock = clock;
        this.started = clock.getAsLong();
        this.duration = duration;
        this.registrations = registrations;
        this.positions = positions;
        this.tasks = tasks;
    }

    public boolean hasTime() { return clock.getAsLong() - started < duration; }
    public boolean tryRegistration() {
        if (registrations <= 0 || !hasTime()) return false;
        registrations--;
        return true;
    }
    public boolean tryPosition() {
        if (positions <= 0 || !hasTime()) return false;
        positions--;
        return true;
    }
    public boolean tryTask() {
        if (tasks <= 0 || !hasTime()) return false;
        tasks--;
        return true;
    }
}
