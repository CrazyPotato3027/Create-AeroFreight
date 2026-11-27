// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.order;

import java.util.List;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;

/** 订单目的地轮换契约；候选类型和坐标键由调用方决定。 */
public interface OrderDestinationPolicy {
    <T, K> T choose(List<T> candidates, Function<T, K> key,
                    List<K> history, K lastDestination, int consecutiveCount,
                    int historyLimit, int consecutiveLimit, int repeatChancePercent,
                    boolean repeatAllowed, IntUnaryOperator nextInt);

    <K> RouteProgress<K> advance(K lastDestination, int consecutiveCount, K destination);

    <K> void remember(List<K> history, K destination, int historyLimit);

    record RouteProgress<K>(K lastDestination, int consecutiveCount) {}
}
