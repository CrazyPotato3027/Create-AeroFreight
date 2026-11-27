// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;
import java.util.UUID;

/** 已接受订单在未完成交付的情况下从活动订单记录移除后发布。 */
public final class OrderCancelledEvent extends FreightOrderEvent {
    private final OrderCancellationReason reason;

    public OrderCancelledEvent(ServerLevel level, UUID ownerId, ServerPlayer owner,
                               FreightOrderSnapshot order, OrderCancellationReason reason) {
        super(level, ownerId, owner, order);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public OrderCancellationReason reason() { return reason; }
}
