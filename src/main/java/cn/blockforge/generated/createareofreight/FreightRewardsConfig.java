// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.api.reward.RewardEntry;
import cn.blockforge.generated.createareofreight.infrastructure.config.RewardPoolFileConfig;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 奖励配置门面；实际内容来自 config/CreateAeroFreight/rewards 下的独立 TOML 文件。 */
public final class FreightRewardsConfig {
    private static final List<RewardEntry> EMERGENCY_POOL = List.of(
            new RewardEntry("minecraft:iron_nugget", 1.0D, 1.0D));

    private FreightRewardsConfig() {}

    public static List<RewardEntry> generalRewards() {
        return RewardPoolFileConfig.current().general();
    }

    /** 指定奖励池；不存在时回退 default，default 也被删除时使用铁粒安全兜底。 */
    public static List<RewardEntry> poolFor(String poolId) {
        Map<String, List<RewardEntry>> pools = RewardPoolFileConfig.current().pools();
        String id = poolId == null || poolId.isBlank() ? "default" : poolId;
        List<RewardEntry> configured = pools.get(id);
        if (configured != null && !configured.isEmpty()) return configured;
        List<RewardEntry> fallback = pools.get("default");
        return fallback == null || fallback.isEmpty() ? EMERGENCY_POOL : fallback;
    }

    public static List<String> poolIds() {
        return RewardPoolFileConfig.poolIds();
    }

    public static RewardEntry parseGeneralEntry(String text) {
        if (text == null) return null;
        int separator = text.indexOf('=');
        if (separator <= 0 || separator >= text.length() - 1) return null;
        try {
            ResourceLocation id = ResourceLocation.parse(text.substring(0, separator).trim());
            ParsedRewardValues values = parseValues(text.substring(separator + 1), false);
            if (values == null) return null;
            return new RewardEntry(id.toString(), values.chanceWeight(), values.quantityWeight(),
                    values.guaranteed(), values.fixedCount(), values.presetId());
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    /** 奖励池格式：namespace:item=几率权重,数量权重;guaranteed=true;fixed=固定数量。 */
    public static RewardEntry parsePoolEntry(String text) {
        if (text == null) return null;
        int separator = text.indexOf('=');
        if (separator <= 0 || separator >= text.length() - 1) return null;
        try {
            ResourceLocation id = ResourceLocation.parse(text.substring(0, separator).trim());
            ParsedRewardValues values = parseValues(text.substring(separator + 1), true);
            if (values == null) return null;
            return new RewardEntry(id.toString(), values.chanceWeight(), values.quantityWeight(),
                    values.guaranteed(), values.fixedCount(), values.presetId());
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    /** 兼容旧合并配置及管理员编辑器的“奖励池:物品=权重”格式。 */
    public static Map.Entry<String, RewardEntry> parseSpecialEntry(String text) {
        if (text == null) return null;
        int separator = text.indexOf('=');
        if (separator <= 0) return null;
        String head = text.substring(0, separator);
        int colon = head.indexOf(':');
        if (colon <= 0 || colon >= head.length() - 1) return null;
        String pool = head.substring(0, colon).trim();
        RewardEntry reward = parsePoolEntry(head.substring(colon + 1) + text.substring(separator));
        return pool.isEmpty() || reward == null ? null : Map.entry(pool, reward);
    }

    public static String serializePoolEntry(RewardEntry entry) {
        return entry.itemId() + "=" + number(entry.chanceWeight()) + ","
                + number(entry.quantityWeight()) + suffix(entry);
    }

    private static ParsedRewardValues parseValues(String raw, boolean separateChanceAndQuantity) {
        String[] sections = raw.trim().split(";", -1);
        String[] weights = sections[0].trim().split(",", -1);
        if (weights.length < 1 || weights.length > (separateChanceAndQuantity ? 2 : 1)) return null;
        double chanceWeight = Double.parseDouble(weights[0].trim());
        double quantityWeight = separateChanceAndQuantity && weights.length == 2
                ? Double.parseDouble(weights[1].trim()) : chanceWeight;
        if (!Double.isFinite(chanceWeight) || chanceWeight <= 0.0D
                || !Double.isFinite(quantityWeight) || quantityWeight <= 0.0D) return null;
        boolean guaranteed = false;
        int fixedCount = 0;
        String presetId = "";
        for (int index = 1; index < sections.length; index++) {
            String option = sections[index].trim();
            if (option.isEmpty()) return null;
            int equals = option.indexOf('=');
            String key = (equals < 0 ? option : option.substring(0, equals)).trim().toLowerCase(Locale.ROOT);
            String value = equals < 0 ? "true" : option.substring(equals + 1).trim();
            if (key.equals("guaranteed") || key.equals("always")) {
                if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) return null;
                guaranteed = Boolean.parseBoolean(value);
            } else if (key.equals("fixed") || key.equals("fixedcount")) {
                fixedCount = Integer.parseInt(value);
                if (fixedCount < 1 || fixedCount > RewardEntry.MAX_FIXED_COUNT) return null;
            } else if (key.equals("preset") || key.equals("componentpreset")) {
                if (!presetId.isEmpty() || value.isBlank()) return null;
                presetId = ResourceLocation.parse(value).toString();
            } else return null;
        }
        return new ParsedRewardValues(chanceWeight, quantityWeight, guaranteed, fixedCount, presetId);
    }

    private static String suffix(RewardEntry entry) {
        StringBuilder result = new StringBuilder();
        if (entry.guaranteed()) result.append(";guaranteed=true");
        if (entry.hasFixedCount()) result.append(";fixed=").append(entry.fixedCount());
        if (entry.hasPreset()) result.append(";preset=").append(entry.presetId());
        return result.toString();
    }

    private static String number(double value) {
        return Double.toString(value);
    }

    private record ParsedRewardValues(double chanceWeight, double quantityWeight,
                                      boolean guaranteed, int fixedCount, String presetId) {}
}
