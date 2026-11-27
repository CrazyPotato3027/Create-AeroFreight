// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.api.reward.RewardEntry;
import cn.blockforge.generated.createareofreight.application.order.CargoTemplateResolver;
import cn.blockforge.generated.createareofreight.application.order.OrderTemplateParser;
import cn.blockforge.generated.createareofreight.application.order.WeightedSelector;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;

/** 普通货运订单模板；这些模板会参与配送站的自然订单刷新。 */
public final class FreightOrdersConfig {
    public record CargoTemplateCandidate(String file, double weight, int width, int height, int length) {
        public CargoTemplateCandidate {
            if (file == null || file.isBlank()) throw new IllegalArgumentException("NBT 文件名不能为空");
            if (!Double.isFinite(weight) || weight <= 0.0D)
                throw new IllegalArgumentException("NBT 权重必须是大于零的有限数字");
            if (width < 1 || height < 1 || length < 1)
                throw new IllegalArgumentException("NBT 规格必须大于零");
        }
    }

    public record ResolvedCargoTemplate(String file, int width, int height, int length) {
        public int[] dimensions() {
            return new int[]{width, height, length};
        }
    }

    public record OrderTemplate(String id, String cargoType, int width, int height, int length,
                                boolean randomSize, Boolean express, double chance,
                                int payout, String rewardPool, List<RewardEntry> rewards,
                                BlockPos fixedDestination, String cargoTemplate,
                                List<CargoTemplateCandidate> cargoTemplates,
                                Integer minimumDestinationDistance, Integer maximumDestinationDistance,
                                boolean ticketRefreshDisabled, boolean introductionLocked,
                                String introductionTemplate, String introductionContent,
                                OrderRewardOptions rewardOptions) {
        public OrderTemplate(String id, String cargoType, int width, int height, int length,
                             boolean randomSize, Boolean express, double chance,
                             int payout, String rewardPool, List<RewardEntry> rewards,
                             BlockPos fixedDestination, String cargoTemplate,
                             List<CargoTemplateCandidate> cargoTemplates,
                             Integer minimumDestinationDistance, Integer maximumDestinationDistance,
                             boolean ticketRefreshDisabled, boolean introductionLocked,
                             String introductionTemplate, String introductionContent) {
            this(id, cargoType, width, height, length, randomSize, express, chance, payout, rewardPool,
                    rewards, fixedDestination, cargoTemplate, cargoTemplates, minimumDestinationDistance,
                    maximumDestinationDistance, ticketRefreshDisabled, introductionLocked, introductionTemplate,
                    introductionContent, OrderRewardOptions.ALL);
        }
        /** 保留旧扩展调用使用的单 NBT 构造方式。 */
        public OrderTemplate(String id, String cargoType, int width, int height, int length,
                             boolean randomSize, Boolean express, double chance,
                             int payout, String rewardPool, List<RewardEntry> rewards,
                             BlockPos fixedDestination, String cargoTemplate,
                             Integer minimumDestinationDistance, Integer maximumDestinationDistance) {
            this(id, cargoType, width, height, length, randomSize, express, chance, payout, rewardPool,
                    rewards, fixedDestination, cargoTemplate, List.of(), minimumDestinationDistance,
                    maximumDestinationDistance, false, false, "", "");
        }

        /** 保留旧扩展调用使用的多 NBT 构造方式。 */
        public OrderTemplate(String id, String cargoType, int width, int height, int length,
                             boolean randomSize, Boolean express, double chance,
                             int payout, String rewardPool, List<RewardEntry> rewards,
                             BlockPos fixedDestination, String cargoTemplate,
                             List<CargoTemplateCandidate> cargoTemplates,
                             Integer minimumDestinationDistance, Integer maximumDestinationDistance) {
            this(id, cargoType, width, height, length, randomSize, express, chance, payout, rewardPool,
                    rewards, fixedDestination, cargoTemplate, cargoTemplates, minimumDestinationDistance,
                    maximumDestinationDistance, false, false, "", "");
        }

        /** 保留不可刷新标记加入后使用的构造签名。 */
        public OrderTemplate(String id, String cargoType, int width, int height, int length,
                             boolean randomSize, Boolean express, double chance,
                             int payout, String rewardPool, List<RewardEntry> rewards,
                             BlockPos fixedDestination, String cargoTemplate,
                             List<CargoTemplateCandidate> cargoTemplates,
                             Integer minimumDestinationDistance, Integer maximumDestinationDistance,
                             boolean ticketRefreshDisabled) {
            this(id, cargoType, width, height, length, randomSize, express, chance, payout, rewardPool,
                    rewards, fixedDestination, cargoTemplate, cargoTemplates, minimumDestinationDistance,
                    maximumDestinationDistance, ticketRefreshDisabled, false, "", "");
        }

        public OrderTemplate {
            cargoTemplate = cargoTemplate == null ? "" : cargoTemplate;
            cargoTemplates = cargoTemplates == null ? List.of() : List.copyOf(cargoTemplates);
            introductionTemplate = introductionTemplate == null ? "" : introductionTemplate;
            introductionContent = introductionContent == null ? "" : introductionContent;
            rewardOptions = rewardOptions == null ? OrderRewardOptions.ALL : rewardOptions;
        }

        /** 生成订单时调用一次，同时锁定 NBT 文件与它的实际规格。 */
        public ResolvedCargoTemplate resolveCargoTemplate(RandomSource random, int[] fallback) {
            return CargoTemplateResolver.resolve(this, random, fallback);
        }

        public ResolvedCargoTemplate resolveCargoTemplate(RandomSource random, int[] fallback,
                                                           java.util.function.Predicate<String> allowed) {
            return CargoTemplateResolver.resolve(this, random, fallback, allowed);
        }

        public boolean resolveExpress(RandomSource random) {
            return express == null ? random.nextBoolean() : express;
        }

        public String resolveCargoType(RandomSource random) {
            if (!"随机".equals(cargoType) && !"random".equalsIgnoreCase(cargoType)) return cargoType;
            return randomCargoType(random.nextInt(100));
        }

        public String resolveRewardPool(String resolvedCargoType) {
            return rewardPool == null || rewardPool.isBlank() || "auto".equalsIgnoreCase(rewardPool)
                    || "自动".equals(rewardPool) ? resolvedCargoType : rewardPool;
        }

        public String resolveRewardPool(String resolvedCargoType, RandomSource random) {
            return rewardOptions.specialEnabled() && "random".equalsIgnoreCase(rewardPool)
                    ? RewardPoolWeightsConfig.select(random::nextDouble) : resolveRewardPool(resolvedCargoType);
        }

        public boolean hasCustomDestinationDistance() {
            return minimumDestinationDistance != null || maximumDestinationDistance != null;
        }

        public int resolveMinimumDestinationDistance() {
            return minimumDestinationDistance == null
                    ? OrderDestinationDistanceConfig.normalMinDistance() : minimumDestinationDistance;
        }

        public int resolveMaximumDestinationDistance() {
            return maximumDestinationDistance == null
                    ? OrderDestinationDistanceConfig.normalMaxDistance() : maximumDestinationDistance;
        }

        public boolean acceptsDestinationDistance(BlockPos source, BlockPos destination) {
            long dx = (long) destination.getX() - source.getX();
            long dz = (long) destination.getZ() - source.getZ();
            long distanceSqr = dx * dx + dz * dz;
            long minimum = resolveMinimumDestinationDistance();
            long maximum = resolveMaximumDestinationDistance();
            return distanceSqr >= minimum * minimum && distanceSqr < maximum * maximum;
        }

        /** 普通随机订单的货物种类概率；随机奖励池使用独立的权重配置。 */
        public static String randomCargoType(int roll) {
            roll = Math.floorMod(roll, 100);
            if (roll < 12) return "农产";
            if (roll < 24) return "畜产";
            if (roll < 36) return "矿物";
            if (roll < 48) return "建材";
            if (roll < 56) return "下界";
            if (roll < 64) return "末地";
            if (roll < 74) return "机械";
            if (roll < 86) return "熟食";
            if (roll < 98) return "酒水";
            return "稀有";
        }
    }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ORDERS;
    private static final OrderTemplate BUILTIN_DEFAULT = new OrderTemplate(
            "default", "随机", 1, 1, 1, true, null, 1.0D, 0, "auto", List.of(), null, "",
            List.of(), null, null, false, false, "", "");
    private static volatile Snapshot snapshot;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        ORDERS = builder.comment(
                        "普通货运订单模板，每行一条；这些模板会参与配送站自然刷新。",
                        "格式：id|cargo=货物种类|size=宽x高x长|templates=文件@权重,文件@权重|rewardPool=奖励池ID|chance=几率|type=normal/express/random|destination=x,y,z|mindistance=下限|maxdistance=上限|payout=经验|lockIntroduction=true|introductionTemplate=样板ID|introductionContent=文本ID。",
                        "可选开关：generalRewards=false 跳过通用奖励，specialRewards=false 跳过特殊奖励，experienceReward=false 跳过经验奖励；未设置时均开启。",
                        "cargo 填具体货物种类，或填 random/随机；size 填 random/随机可沿用游戏的随机尺寸。",
                        "chance 是 0.0 到 1.0 的相对生成几率；type=normal 为普通订单，type=express 为快递订单。",
                        "destination 留空或填 auto 时自动选择目的地；填写 x,y,z 后只会生成到该坐标的已登记配送站。",
                        "mindistance 与 maxdistance 控制自动目的地的水平距离范围；填 auto 或省略时分别沿用全局订单距离设置。",
                        "template 可填写一个 NBT 文件；templates 可填写多个 文件@权重，生成订单时按相对权重抽取一个并锁定其文件与尺寸。",
                        "rewardPool 填 rewards 文件夹中某个文件的 id；填 auto 或不填时使用货物类型同名奖励池；random 按 reward-pool-weights.toml 抽取。",
                        "旧版 reward=物品ID=数量 仍可读取，但建议迁移到独立奖励池文件。",
                        "payout 是交付时给予的经验值基础；不填或填 0 时按距离和货物重量计算。",
                        "订单介绍默认由 orders/introductions 中的规则生成；lockIntroduction=true 时固定使用 introductionTemplate 与 introductionContent 指定的样板和文本。",
                        "示例：随机目的地订单可写为 farm_small|cargo=农产|size=2x2x3|chance=0.8|type=normal|destination=auto。",
                        "示例：NBT 货柜订单可写为 machine_crate|cargo=机械|template=machine_crate.nbt|chance=0.2|type=express|payout=80。",
                        "示例：多 NBT 候选可写为 mixed_crate|cargo=机械|templates=small.nbt@60,medium.nbt@30,heavy.nbt@10|chance=0.4|type=random。",
                        "示例：固定目的地和奖励可写为 capital_run|cargo=稀有|size=3x3x5|chance=0.1|destination=120,70,-340|reward=minecraft:diamond=2。",
                        "chance 必须大于 0 且不超过 1；候选模板按相对权重抽取，例如 0.8 与 0.2 约为八成和两成。",
                        "每个示例都应作为 orders 列表中的一个带引号字符串；示例文字本身不会被模组执行。")
                .defineListAllowEmpty("orders", () -> List.of(
                                "default|cargo=random|size=random|type=random|chance=1.0"),
                        value -> value instanceof String text && parseEntry(text) != null);
        SPEC = builder.build();
    }

    private FreightOrdersConfig() {
    }

    private record Snapshot(List<? extends String> raw, List<OrderTemplate> templates) {
    }

    /** 返回当前有效模板；配置为空或全部无效时保留一个兼容旧逻辑的默认模板。 */
    public static List<OrderTemplate> templates() {
        List<? extends String> raw = ORDERS.get();
        Snapshot current = snapshot;
        if (current == null || !raw.equals(current.raw())) {
            List<OrderTemplate> parsed = new ArrayList<>();
            for (String entry : raw) {
                OrderTemplate template = parseEntry(entry);
                if (template != null && template.chance() > 0.0D) parsed.add(template);
            }
            if (parsed.isEmpty()) parsed.add(BUILTIN_DEFAULT);
            current = new Snapshot(List.copyOf(raw), List.copyOf(parsed));
            snapshot = current;
        }
        return current.templates();
    }

    public static OrderTemplate select(RandomSource random, List<OrderTemplate> candidates) {
        return WeightedSelector.select(candidates, OrderTemplate::chance, random::nextDouble);
    }

    public static OrderTemplate select(RandomSource random) {
        return select(random, templates());
    }

    /** 返回货物类型对应的自定义奖励；没有自定义奖励时交给内置奖励池处理。 */
    public static List<RewardEntry> rewardsForCargo(String cargoType) {
        if (cargoType == null || cargoType.isBlank()) return List.of();
        List<RewardEntry> randomRewards = List.of();
        List<OrderTemplate> allTemplates = new ArrayList<>(templates());
        allTemplates.addAll(SpecialFreightOrdersConfig.templates());
        for (OrderTemplate template : allTemplates) {
            if (template.rewards().isEmpty()) continue;
            if (template.rewardPool() != null && !template.rewardPool().isBlank()
                    && !"auto".equalsIgnoreCase(template.rewardPool()) && !"自动".equals(template.rewardPool())) continue;
            if (template.cargoType().equals(cargoType)) return template.rewards();
            if ("随机".equals(template.cargoType()) || "random".equalsIgnoreCase(template.cargoType())) {
                randomRewards = template.rewards();
            }
        }
        return randomRewards;
    }

    /** 供管理员编辑器与扩展工具复用的单条模板校验入口。 */
    public static OrderTemplate parseEntry(String text) {
        return OrderTemplateParser.parse(text);
    }
}
