// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** 订单、物理货物和玩家活动订单记录全部创建成功后发布。 */
public final class OrderAcceptedEvent extends FreightOrderEvent {
    public OrderAcceptedEvent(ServerLevel level, ServerPlayer owner, FreightOrderSnapshot order) {
        super(level, owner.getUUID(), owner, order);
    }
}
