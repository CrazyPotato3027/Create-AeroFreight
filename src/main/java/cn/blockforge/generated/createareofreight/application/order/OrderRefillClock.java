// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.order;

import net.minecraft.nbt.CompoundTag;

/** A refresh schedule and bounded backlog. Reading or unloading a station never generates orders. */
public final class OrderRefillClock {
    private long nextDue;
    private long retryAt;
    private int credits;

    public boolean accrue(long now, long period, long legacyDue, int vacancies) {
        long oldDue = nextDue;
        int oldCredits = credits;
        if (nextDue <= 0 || nextDue > now + period) {
            nextDue = legacyDue <= 0 ? now + period : Math.clamp(legacyDue, now, now + period);
        }
        if (now >= nextDue) {
            long missed = 1 + (now - nextDue) / period;
            credits = (int) Math.min(vacancies, credits + missed);
            nextDue = now + period - (now - nextDue) % period;
        }
        credits = Math.min(credits, vacancies);
        return oldDue != nextDue || oldCredits != credits;
    }

    public boolean canAttempt(long now) { return credits > 0 && now >= retryAt; }

    public void fillVacancies(int vacancies) { credits = vacancies; }

    public void attempted(long now, boolean success, long retryDelay) {
        if (success) credits--;
        retryAt = success ? 0 : now + retryDelay;
    }

    public long displayDue() { return credits > 0 ? retryAt : nextDue; }

    public void reset(long due) {
        nextDue = due;
        credits = 0;
        retryAt = 0;
    }

    public void save(CompoundTag tag) {
        tag.putLong("RefillDue", nextDue);
        tag.putLong("RefillRetry", retryAt);
        tag.putInt("RefillCredits", credits);
    }

    public void load(CompoundTag tag) {
        nextDue = Math.max(0, tag.getLong("RefillDue"));
        retryAt = Math.max(0, tag.getLong("RefillRetry"));
        credits = Math.max(0, tag.getInt("RefillCredits"));
    }
}
