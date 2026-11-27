// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.infrastructure.config.RewardPoolFileConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 词条订单的服务端规则，文件位于 orders 分类目录。 */
public final class ModifierOrderConfig {
    public record RewardPoolModifier(String name, int score, String rewardPoolFile) {}

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> REWARD_POOL_MODIFIERS;
    private static final ModConfigSpec.IntValue LONG_HAUL_MIN_DISTANCE;
    private static final ModConfigSpec.IntValue LONG_HAUL_MAX_DISTANCE;
    private static final ModConfigSpec.IntValue DEDICATED_LINE_MIN_DISTANCE;
    private static final ModConfigSpec.IntValue DEDICATED_LINE_MAX_DISTANCE;
    private static final ModConfigSpec.IntValue MAX_COLLISION_BREAKS_PER_TICK;
    private static final ModConfigSpec.DoubleValue MIN_INTEGRITY_REWARD_MULTIPLIER;
    private static final ModConfigSpec.BooleanValue GENERAL_REWARDS;
    private static final ModConfigSpec.BooleanValue SPECIAL_REWARDS;
    private static final ModConfigSpec.BooleanValue EXPERIENCE_REWARD;
    private static volatile RewardSnapshot rewardSnapshot;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        LONG_HAUL_MIN_DISTANCE = builder.comment(
                        "长途词条寻找目的地时允许的最小水平距离，单位为方块。",
                        "只查询已登记配送站索引，不会为了寻找目的地加载远端区块。")
                .defineInRange("longHaulMinDistance", 4500, 100, 30000);
        LONG_HAUL_MAX_DISTANCE = builder.comment(
                        "长途词条寻找目的地时允许的最大水平距离，单位为方块。",
                        "该值小于最小距离时，运行时会自动按最小距离处理。")
                .defineInRange("longHaulMaxDistance", 5500, 100, 30000);
        DEDICATED_LINE_MIN_DISTANCE = builder.comment(
                        "专线订单词条寻找目的地时允许的最小水平距离，单位为方块。",
                        "默认 7500 格；目的地发现沿用后台索引，不会主动加载远端区块。")
                .defineInRange("dedicatedLineMinDistance", 7500, 100, 30000);
        DEDICATED_LINE_MAX_DISTANCE = builder.comment(
                        "专线订单词条寻找目的地时允许的最大水平距离，单位为方块。",
                        "默认 8500 格；小于最小距离时运行时自动按最小距离处理。")
                .defineInRange("dedicatedLineMaxDistance", 8500, 100, 30000);
        MAX_COLLISION_BREAKS_PER_TICK = builder.comment(
                        "每个维度每 tick 最多实际破坏多少个词条货柜外壳。",
                        "碰撞回调会先保留接触冲量，再在 tick 末尾按坐标去重执行破坏。")
                .defineInRange("maxCollisionBreaksPerTick", 64, 1, 1024);
        MIN_INTEGRITY_REWARD_MULTIPLIER = builder.comment(
                        "旧版兼容配置，当前货柜完整度结算已不使用此值。")
                .defineInRange("minIntegrityRewardMultiplier", 0.1D, 0.0D, 1.0D);
        GENERAL_REWARDS = builder.comment("新生成的词条订单交付时是否发放通用奖励。")
                .define("generalRewards", true);
        SPECIAL_REWARDS = builder.comment("新生成的词条订单交付时是否从特殊奖励池发放奖励。")
                .define("specialRewards", true);
        EXPERIENCE_REWARD = builder.comment("新生成的词条订单交付时是否发放经验。")
                .define("experienceReward", true);
        REWARD_POOL_MODIFIERS = builder.comment(
                        "词条订单券中可选择的奖励池词条。",
                        "格式：词条名|score=分数|rewardPool=奖励池文件名。分数允许为负数，例如 -9。",
                        "rewardPool 必须是 config/CreateAeroFreight/rewards 中 kind=pool 的 TOML 文件。",
                        "示例：\"稀有奖励|score=-50|rewardPool=rare.toml\"。",
                        "删除一条配置后，新打开的词条订单券不再显示它；已经绑定该词条的旧券会安全忽略未知词条。")
                .defineListAllowEmpty("rewardPoolModifiers", ModifierOrderConfig::defaultRewardPoolModifiers,
                        value -> value instanceof String text && parseRewardPoolModifier(text) != null);
        SPEC = builder.build();
    }

    private ModifierOrderConfig() {}

    public static int longHaulMinDistance() { return LONG_HAUL_MIN_DISTANCE.get(); }
    public static int longHaulMaxDistance() {
        return Math.max(longHaulMinDistance(), LONG_HAUL_MAX_DISTANCE.get());
    }
    public static int dedicatedLineMinDistance() { return DEDICATED_LINE_MIN_DISTANCE.get(); }
    public static int dedicatedLineMaxDistance() {
        return Math.max(dedicatedLineMinDistance(), DEDICATED_LINE_MAX_DISTANCE.get());
    }
    public static int maxCollisionBreaksPerTick() { return MAX_COLLISION_BREAKS_PER_TICK.get(); }
    public static double minIntegrityRewardMultiplier() {
        return Math.max(0.0D, Math.min(1.0D, MIN_INTEGRITY_REWARD_MULTIPLIER.get()));
    }

    public static List<RewardPoolModifier> rewardPoolModifiers() {
        List<? extends String> raw = REWARD_POOL_MODIFIERS.get();
        RewardSnapshot current = rewardSnapshot;
        if (current == null || !raw.equals(current.raw())) {
            List<RewardPoolModifier> parsed = new ArrayList<>();
            for (String line : raw) {
                RewardPoolModifier entry = parseRewardPoolModifier(line);
                if (entry != null) parsed.add(entry);
            }
            current = new RewardSnapshot(List.copyOf(raw), List.copyOf(parsed));
            rewardSnapshot = current;
        }
        return current.entries();
    }

    static OrderRewardOptions rewardOptions() {
        return new OrderRewardOptions(GENERAL_REWARDS.get(), SPECIAL_REWARDS.get(), EXPERIENCE_REWARD.get());
    }

    public static String rewardPoolId(String fileName) {
        if (fileName == null) return null;
        for (Map.Entry<String, String> entry : RewardPoolFileConfig.current().poolFiles().entrySet()) {
            if (entry.getValue().equalsIgnoreCase(fileName.trim())) return entry.getKey();
        }
        return null;
    }

    public static RewardPoolModifier parseRewardPoolModifier(String text) {
        if (text == null || text.isBlank()) return null;
        String[] parts = text.split("\\|", -1);
        String name = parts[0].trim();
        int score = 0;
        String rewardPool = "";
        if (name.isBlank()) return null;
        try {
            for (int index = 1; index < parts.length; index++) {
                int separator = parts[index].indexOf('=');
                if (separator <= 0) continue;
                String key = parts[index].substring(0, separator).trim().toLowerCase(Locale.ROOT);
                String value = parts[index].substring(separator + 1).trim();
                if (key.equals("score")) score = Integer.parseInt(value);
                else if (key.equals("rewardpool") || key.equals("pool") || key.equals("file")) rewardPool = value;
            }
        } catch (RuntimeException ignored) {
            return null;
        }
        if (score < -10_000 || score > 10_000 || rewardPool.isBlank() || rewardPool.contains("/")
                || rewardPool.contains("\\") || rewardPool.contains("..")) return null;
        if (!rewardPool.toLowerCase(Locale.ROOT).endsWith(".toml")) rewardPool += ".toml";
        return new RewardPoolModifier(name, score, rewardPool);
    }

    private static List<String> defaultRewardPoolModifiers() {
        return List.of(
                reward("农产", -3, "农产"), reward("畜产", -3, "畜产"),
                reward("矿物", -5, "矿物"), reward("建材", -3, "建材"),
                reward("下界", -7, "下界"), reward("末地", -7, "末地"),
                reward("机械", -5, "机械"), reward("熟食", -3, "熟食"),
                reward("酒水", -3, "酒水"), reward("稀有", -50, "稀有"));
    }

    private static String reward(String name, int score, String poolId) {
        return name + "|score=" + score + "|rewardPool=" + RewardPoolFileConfig.fileNameFor(poolId);
    }

    private record RewardSnapshot(List<? extends String> raw, List<RewardPoolModifier> entries) {}
}
