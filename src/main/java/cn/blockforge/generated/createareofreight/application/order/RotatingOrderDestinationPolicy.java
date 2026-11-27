// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.order;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;

/** 默认目的地策略：先限制连续重复，再按概率沿用上一站或优先抽选未使用站点。 */
public final class RotatingOrderDestinationPolicy implements OrderDestinationPolicy {
    @Override
    public <T, K> T choose(List<T> candidates, Function<T, K> key,
                           List<K> history, K lastDestination, int consecutiveCount,
                           int historyLimit, int consecutiveLimit, int repeatChancePercent,
                           boolean repeatAllowed, IntUnaryOperator nextInt) {
        List<T> eligible = candidates;
        if (consecutiveCount >= consecutiveLimit) {
            List<T> alternatives = candidates.stream()
                    .filter(candidate -> !Objects.equals(key.apply(candidate), lastDestination))
                    .toList();
            if (!alternatives.isEmpty()) eligible = alternatives;
        }
        if (eligible.isEmpty()) return null;

        if (consecutiveCount < consecutiveLimit && repeatAllowed && repeatChancePercent > 0 && lastDestination != null
                && nextInt.applyAsInt(100) < repeatChancePercent) {
            for (T candidate : eligible) {
                if (Objects.equals(key.apply(candidate), lastDestination)) return candidate;
            }
        }

        List<T> unused = eligible.stream()
                .filter(candidate -> !history.contains(key.apply(candidate)))
                .toList();
        List<T> pool = history.size() < historyLimit && !unused.isEmpty() ? unused : eligible;
        return pool.get(nextInt.applyAsInt(pool.size()));
    }

    @Override
    public <K> RouteProgress<K> advance(K lastDestination, int consecutiveCount, K destination) {
        return Objects.equals(destination, lastDestination)
                ? new RouteProgress<>(lastDestination, consecutiveCount + 1)
                : new RouteProgress<>(destination, 1);
    }

    @Override
    public <K> void remember(List<K> history, K destination, int historyLimit) {
        if (historyLimit <= 0 || history.contains(destination)) return;
        while (history.size() >= historyLimit) history.remove(0);
        history.add(destination);
    }
}
