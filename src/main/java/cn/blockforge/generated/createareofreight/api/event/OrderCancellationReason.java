// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

/** 已接受订单被移除但没有完成交付的原因。 */
public enum OrderCancellationReason {
    PLAYER_REQUEST,
    EXPIRED,
    ADMINISTRATOR,
    CARGO_LOST,
    PLATFORM_CLEARED,
    UNKNOWN
}
