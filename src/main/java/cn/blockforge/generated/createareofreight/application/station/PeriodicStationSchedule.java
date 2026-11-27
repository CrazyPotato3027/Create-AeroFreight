// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 独立固定周期调度；分散检查相位，每个站点每周期出现一次，不受订单轮转预算影响。 */
public final class PeriodicStationSchedule<T> {
    private final List<Set<T>> phases;
    public PeriodicStationSchedule(int interval) {
        if (interval <= 0) throw new IllegalArgumentException("interval must be positive");
        phases = new ArrayList<>(interval);
        for (int i = 0; i < interval; i++) phases.add(new LinkedHashSet<>());
    }

    public void add(T station, long position) { phases.get(phase(position)).add(station); }
    public void remove(T station, long position) { phases.get(phase(position)).remove(station); }
    public List<T> due(long gameTime) {
        return List.copyOf(phases.get(Math.floorMod(gameTime, phases.size())));
    }

    private int phase(long position) {
        // 混合方块坐标，避免规则网格站点全部集中到同一检查 tick。
        long mixed = position;
        mixed = (mixed ^ (mixed >>> 30)) * 0xbf58476d1ce4e5b9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94d049bb133111ebL;
        mixed ^= mixed >>> 31;
        return Math.floorMod(Long.hashCode(mixed), phases.size());
    }
}
