// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

/** 货物从本模组活动索引中进入删除流程的原因。 */
public enum CargoDeletionReason {
    SUBMITTED,
    ORDER_CANCELLED,
    EXPIRED,
    ADMINISTRATOR,
    ORPHAN_CLEANUP,
    PLATFORM_CLEARED,
    FELL_OUT_OF_WORLD,
    INTERNAL_ROLLBACK,
    UNKNOWN
}
