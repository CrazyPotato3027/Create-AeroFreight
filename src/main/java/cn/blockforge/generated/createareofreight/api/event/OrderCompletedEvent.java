// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;

/** 货物提交、奖励发放和活动订单移除全部完成后发布。 */
public final class OrderCompletedEvent extends FreightOrderEvent {
    private final ServerPlayer submitter;
    private final BlockPos destinationStation;

    public OrderCompletedEvent(ServerLevel level, ServerPlayer owner, ServerPlayer submitter,
                               BlockPos destinationStation, FreightOrderSnapshot order) {
        super(level, owner.getUUID(), owner, order);
        this.submitter = Objects.requireNonNull(submitter, "submitter");
        this.destinationStation = Objects.requireNonNull(destinationStation, "destinationStation").immutable();
    }

    /** 实际触发提交的玩家；在玩家配送站中可能与订单持有者不同。 */
    public ServerPlayer submitter() { return submitter; }
    public BlockPos destinationStation() { return destinationStation; }
}
