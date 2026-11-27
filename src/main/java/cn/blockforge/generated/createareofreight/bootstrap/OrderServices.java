// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.bootstrap;

import cn.blockforge.generated.createareofreight.application.order.OrderDestinationPolicy;
import cn.blockforge.generated.createareofreight.application.order.RotatingOrderDestinationPolicy;

/** 订单领域策略的组合入口。 */
public final class OrderServices {
    private static final OrderDestinationPolicy DESTINATIONS = new RotatingOrderDestinationPolicy();

    private OrderServices() {}

    public static OrderDestinationPolicy destinations() {
        return DESTINATIONS;
    }
}
