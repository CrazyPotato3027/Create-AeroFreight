// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.neoforged.neoforge.common.ModConfigSpec;

/** 普通订单和友谊订单的目的地水平距离范围。 */
public final class OrderDestinationDistanceConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue NORMAL_MIN_DISTANCE;
    private static final ModConfigSpec.IntValue NORMAL_MAX_DISTANCE;
    private static final ModConfigSpec.IntValue FRIEND_MIN_DISTANCE;
    private static final ModConfigSpec.IntValue FRIEND_MAX_DISTANCE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        NORMAL_MIN_DISTANCE = builder.comment(
                        "普通自动目的地订单允许的最小水平距离，单位为方块。",
                        "同时作用于野外配送站和玩家配送站自然刷新、普通订单券及自动目的地特殊订单。",
                        "修改后只影响新生成的订单；已存在、已承接的订单不会被移动或删除。",
                        "野外配送站本身仍受结构生成间距约束，因此默认值 100 不会令野外站生成得更密集。",
                        "示例：normalMinDistance = 500 表示普通订单只选择至少相距 500 格的目的地。")
                .defineInRange("normalMinDistance", 100, 0, 29999);
        NORMAL_MAX_DISTANCE = builder.comment(
                        "普通自动目的地订单允许的最大水平距离，单位为方块。",
                        "若该值小于或等于最小距离，运行时会自动按“最小距离 + 1”处理。",
                        "提高范围会扩大后台理论站点搜索区域，建议按服务器地图规模逐步调整。",
                        "示例：normalMaxDistance = 4000 表示普通订单不会自动选择 4000 格以外的目的地。")
                .defineInRange("normalMaxDistance", 2000, 1, 30000);
        FRIEND_MIN_DISTANCE = builder.comment(
                        "友谊订单允许的最小水平距离，单位为方块。",
                        "只影响已登记且启用的友谊站点，不改变普通目的地范围。",
                        "修改后只影响新生成的友谊订单，已有订单保持原目的地。",
                        "示例：friendMinDistance = 300 表示距离不足 300 格的友谊站点不会成为订单目的地。")
                .defineInRange("friendMinDistance", 100, 0, 29999999);
        FRIEND_MAX_DISTANCE = builder.comment(
                        "友谊订单允许的最大水平距离，单位为方块。",
                        "默认 30000000，等同于保留原有的无实际距离上限行为。",
                        "若该值小于或等于最小距离，运行时会自动按“最小距离 + 1”处理。")
                .defineInRange("friendMaxDistance", 30000000, 1, 30000000);
        SPEC = builder.build();
    }

    private OrderDestinationDistanceConfig() {}

    public record SearchRange(int minimum, int maximum) {
        public SearchRange {
            minimum = Math.max(0, minimum);
            maximum = Math.max(minimum + 1, maximum);
        }
    }

    public static int normalMinDistance() {
        return NORMAL_MIN_DISTANCE.get();
    }

    public static int normalMaxDistance() {
        return Math.max(normalMinDistance() + 1, NORMAL_MAX_DISTANCE.get());
    }

    /** 编辑器展示配置文件原值；运行时仍由 normalMaxDistance() 保证有效上限。 */
    public static int configuredNormalMaxDistance() {
        return NORMAL_MAX_DISTANCE.get();
    }

    public static int friendMinDistance() {
        return FRIEND_MIN_DISTANCE.get();
    }

    public static int friendMaxDistance() {
        return Math.max(friendMinDistance() + 1, FRIEND_MAX_DISTANCE.get());
    }
}
