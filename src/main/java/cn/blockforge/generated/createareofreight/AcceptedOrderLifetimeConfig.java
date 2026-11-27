// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.neoforged.neoforge.common.ModConfigSpec;

/** 玩家承接订单后，活动订单与对应物理货物的自动清理配置。 */
public final class AcceptedOrderLifetimeConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.LongValue MAX_LIFETIME_MINUTES;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        MAX_LIFETIME_MINUTES = builder.comment(
                        "玩家承接订单后，活动订单及对应货物允许存在的最长时间（分钟）。",
                        "默认 0 表示无限制，不会执行超时清理。",
                        "示例：maxAcceptedOrderLifetimeMinutes = 120 表示订单最多保留 2 小时；1440 表示保留 1 天。",
                        "超过限制后，仅在货物所在区块已加载或货物已经不存在时清除订单；",
                        "未加载的物理货物不会被强制加载，订单会保留并在之后继续尝试清理。",
                        "有效范围：0 到 5256000（约十年）。")
                .defineInRange("maxAcceptedOrderLifetimeMinutes", 0L, 0L, 5_256_000L);
        SPEC = builder.build();
    }

    private AcceptedOrderLifetimeConfig() {
    }

    public static long maxLifetimeTicks() {
        long minutes = Math.max(0L, MAX_LIFETIME_MINUTES.get());
        if (minutes == 0L) return 0L;
        return Math.multiplyExact(minutes, 60L * 20L);
    }
}
