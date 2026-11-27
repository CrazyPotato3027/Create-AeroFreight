// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;

/** 特殊货运订单模板；由特殊订单券或管理员自定义订单券生成，不参与配送站自然刷新。 */
public final class SpecialFreightOrdersConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ORDERS;
    private static volatile Snapshot snapshot;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        ORDERS = builder.comment(
                        "特殊货运订单模板，每行一条；这些模板不会自然刷新，由特殊订单券或管理员自定义订单券生成。",
                        "格式：id|cargo=货物种类|size=宽x高x长|templates=文件@权重,文件@权重|rewardPool=奖励池ID|chance=权重|ticketRefreshDisabled=true/false|type=normal/express/random|destination=x,y,z|mindistance=下限|maxdistance=上限|payout=经验|lockIntroduction=true|introductionTemplate=样板ID|introductionContent=文本ID。",
                        "可选开关：generalRewards=false 跳过通用奖励，specialRewards=false 跳过特殊奖励，experienceReward=false 跳过经验奖励；未设置时均开启。",
                        "destination=auto 时自动选择目的地；destination=x,y,z 时，该坐标必须是已登记且实际存在的野外或玩家配送站核心。",
                        "mindistance 与 maxdistance 仅控制自动目的地；填 auto 或省略时分别沿用全局订单距离设置。",
                        "ticketRefreshDisabled=true 时，普通特殊订单券不会随机刷新出该模板；创造模式自定义订单券仍可精确指定。",
                        "template 可填写一个 NBT 文件；templates 可填写多个 文件@权重，生成订单时按相对权重抽取一个并锁定其文件与尺寸。",
                        "rewardPool 对应 config/CreateAeroFreight/rewards 中某个文件的 id；auto 跟随货物类型；random 按 reward-pool-weights.toml 抽取。",
                        "lockIntroduction=true 时固定使用 introductionTemplate 与 introductionContent 指定的介绍；否则按介绍规则随机选择。",
                        "示例：ancient_delivery|cargo=稀有|template=ancient_crate.nbt|chance=1.0|type=express|destination=120,70,-340|payout=200。",
                        "示例：mixed_delivery|cargo=机械|templates=small.nbt@60,medium.nbt@30,heavy.nbt@10|chance=1.0|type=random。",
                        "上例只有在 120,70,-340 确实存在配送站核心时才可生成；NBT 不存在、尺寸超限或坐标无效时不会生成订单。",
                        "多个特殊模板的 chance 按相对权重抽取；例如 0.75 与 0.25 分别约占四分之三和四分之一。",
                        "每个示例都应作为 orders 列表中的一个带引号字符串；这里的示例仍只是配置注释。")
                .defineListAllowEmpty("orders", List::of,
                        value -> value instanceof String text && FreightOrdersConfig.parseEntry(text) != null);
        SPEC = builder.build();
    }

    private SpecialFreightOrdersConfig() {}

    private record Snapshot(List<? extends String> raw,
                            List<FreightOrdersConfig.OrderTemplate> templates) {}

    public static List<FreightOrdersConfig.OrderTemplate> templates() {
        List<? extends String> raw = ORDERS.get();
        Snapshot current = snapshot;
        if (current == null || !raw.equals(current.raw())) {
            List<FreightOrdersConfig.OrderTemplate> parsed = new ArrayList<>();
            for (String entry : raw) {
                FreightOrdersConfig.OrderTemplate template = FreightOrdersConfig.parseEntry(entry);
                if (template != null && template.chance() > 0.0D) parsed.add(template);
            }
            current = new Snapshot(List.copyOf(raw), List.copyOf(parsed));
            snapshot = current;
        }
        return current.templates();
    }
}
