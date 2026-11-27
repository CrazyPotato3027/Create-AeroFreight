// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.neoforged.neoforge.common.ModConfigSpec;

/** 订单机的两种订单券消耗配置。 */
public final class OrderMachineConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue NORMAL_TICKET_COST;
    public static final ModConfigSpec.IntValue SPECIAL_TICKET_COST;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        NORMAL_TICKET_COST = builder.comment(
                        "订单机产出一张普通订单券需要消耗的打包货物数量。",
                        "示例：normalTicketCost = 8 表示每制作一张普通订单券消耗 8 个打包货物。",
                        "这里计算的是打包货物物品数量，与装货机内部累计分数无关。")
                .defineInRange("normalTicketCost", 8, 1, 64 * 1024);
        SPECIAL_TICKET_COST = builder.comment(
                        "订单机产出一张特殊订单券需要消耗的打包货物数量。",
                        "示例：specialTicketCost = 16 表示每制作一张特殊订单券消耗 16 个打包货物。",
                        "普通券与特殊券分别计价，修改其中一项不会影响另一项。")
                .defineInRange("specialTicketCost", 16, 1, 64 * 1024);
        SPEC = builder.build();
    }

    private OrderMachineConfig() {
    }

    public static int cost(int mode) {
        return Math.max(1, mode == 2 ? SPECIAL_TICKET_COST.get() : NORMAL_TICKET_COST.get());
    }
}
