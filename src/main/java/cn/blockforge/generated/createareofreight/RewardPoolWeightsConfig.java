// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import static cn.blockforge.generated.createareofreight.LocalizedMessages.failure;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.text;

import cn.blockforge.generated.createareofreight.application.order.WeightedSelector;
import cn.blockforge.generated.createareofreight.infrastructure.config.RewardPoolFileConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleSupplier;

/** Server-owned relative weights for random reward-pool selection, independent of cargo categories. */
public final class RewardPoolWeightsConfig {
    public static final String FILE_NAME = "reward-pool-weights.toml";
    public static final double MAX_WEIGHT = 1_000_000.0D;
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> POOL_WEIGHTS;

    public record Entry(String poolId, double weight) {}

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        POOL_WEIGHTS = builder.comment(
                        "随机奖励池的相对出现权重；不影响池内物品权重、货物种类或明确指定的奖励池。",
                        "用于订单 rewardPool=random，以及词条订单的默认概率与混乱奖励。auto 仍跟随货物种类。",
                        "格式：奖励池ID|weight=权重。权重范围 0 到 1000000；0 或未配置表示不参与随机抽取。",
                        "只抽取 rewards 中现存的 kind=pool 奖励池；kind=general 不参与。至少一个现存池的权重必须大于 0。",
                        "示例：poolWeights = [\"农产|weight=12\", \"机械|weight=6\", \"my_pool|weight=2\"]",
                        "修改后使用 editor 校验、发布并热加载，或 /create_aerofreight reload_config。")
                .defineListAllowEmpty("poolWeights", RewardPoolWeightsConfig::defaults,
                        value -> value instanceof String row && validRow(row));
        SPEC = builder.build();
    }

    private RewardPoolWeightsConfig() {}

    public static List<String> defaults() {
        return List.of("农产|weight=12", "畜产|weight=12", "矿物|weight=12", "建材|weight=12",
                "下界|weight=8", "末地|weight=8", "机械|weight=10", "熟食|weight=12",
                "酒水|weight=12", "稀有|weight=2");
    }

    public static Entry parse(String row) {
        int separator = row.indexOf("|weight=");
        if (separator <= 0) throw failure(text("message.create_aerofreight.validation.pool_weight_format", "奖励池权重格式应为 奖励池ID|weight=数字：%s", row));
        String id = row.substring(0, separator).trim();
        double weight;
        try { weight = Double.parseDouble(row.substring(separator + 8).trim()); }
        catch (NumberFormatException exception) {
            throw failure(text("message.create_aerofreight.validation.pool_weight_format", "奖励池权重格式应为 奖励池ID|weight=数字：%s", row));
        }
        if (id.isBlank() || id.contains("|") || id.indexOf('\n') >= 0 || id.indexOf('\r') >= 0
                || !Double.isFinite(weight) || weight < 0 || weight > MAX_WEIGHT)
            throw failure(text("message.create_aerofreight.validation.pool_weight_range", "奖励池权重必须为 0 到 1000000 的有限数字，且 ID 不能为空：%s", row));
        return new Entry(id, weight);
    }

    private static boolean validRow(String row) {
        try { parse(row); return true; } catch (RuntimeException exception) { return false; }
    }

    public static Map<String, Double> weights(List<? extends String> rows) {
        Map<String, Double> result = new LinkedHashMap<>();
        for (String row : rows) {
            Entry entry = parse(row);
            if (result.putIfAbsent(entry.poolId(), entry.weight()) != null)
                throw failure(text("message.create_aerofreight.validation.pool_weight_duplicate", "奖励池权重中存在重复 ID：%s", entry.poolId()));
        }
        return result;
    }

    public static boolean hasEnabledPool(List<? extends String> rows, Set<String> available) {
        return weights(rows).entrySet().stream().anyMatch(entry -> available.contains(entry.getKey()) && entry.getValue() > 0);
    }

    /** Include new custom pools in the editor, disabled until an administrator assigns a weight. */
    public static List<String> editorRows(List<? extends String> rows, List<String> available) {
        Map<String, Double> configured = weights(rows);
        return available.stream().map(id -> id + "|weight=" + configured.getOrDefault(id, 0.0D)).toList();
    }

    public static String select(DoubleSupplier random) {
        return select(POOL_WEIGHTS.get(), RewardPoolFileConfig.current().pools().keySet(), random);
    }

    public static String select(List<? extends String> rows, Set<String> available, DoubleSupplier random) {
        List<Entry> candidates = new ArrayList<>();
        weights(rows).forEach((id, weight) -> {
            if (weight > 0 && available.contains(id)) candidates.add(new Entry(id, weight));
        });
        // Keep startup safe if a pack removed every configured pool; editor/reload reject this state.
        if (candidates.isEmpty()) return "default";
        return WeightedSelector.select(candidates, Entry::weight, random).poolId();
    }
}
