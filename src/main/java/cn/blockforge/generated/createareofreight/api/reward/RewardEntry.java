// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.reward;

import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/** 可由兼容模组注册的奖励物品、相对抽取权重、数量倍率和固定规则。 */
public record RewardEntry(String itemId, double chanceWeight, double quantityWeight,
                          boolean guaranteed, int fixedCount, String presetId) {
    public static final int MAX_FIXED_COUNT = 4_096;

    public RewardEntry {
        Objects.requireNonNull(itemId, "itemId");
        itemId = cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonicalId(itemId);
        ResourceLocation.parse(itemId);
        presetId = presetId == null ? "" : cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonicalId(presetId.trim());
        if (!presetId.isEmpty()) ResourceLocation.parse(presetId);
        if (!Double.isFinite(chanceWeight) || chanceWeight <= 0.0D) {
            throw new IllegalArgumentException("奖励几率权重必须大于零: " + chanceWeight);
        }
        if (!Double.isFinite(quantityWeight) || quantityWeight <= 0.0D) {
            throw new IllegalArgumentException("奖励数量权重必须大于零: " + quantityWeight);
        }
        if (fixedCount < 0 || fixedCount > MAX_FIXED_COUNT) {
            throw new IllegalArgumentException("固定奖励数量必须在 0 到 " + MAX_FIXED_COUNT + " 之间: " + fixedCount);
        }
    }

    public RewardEntry(String itemId, double chanceWeight, double quantityWeight) {
        this(itemId, chanceWeight, quantityWeight, false, 0, "");
    }

    public RewardEntry(String itemId, double chanceWeight, double quantityWeight,
                       boolean guaranteed, int fixedCount) {
        this(itemId, chanceWeight, quantityWeight, guaranteed, fixedCount, "");
    }

    /** 兼容旧扩展：只提供一个权重时，几率权重和数量权重使用相同值。 */
    public RewardEntry(String itemId, double weight) {
        this(itemId, weight, weight, false, 0, "");
    }

    public boolean hasFixedCount() {
        return fixedCount > 0;
    }

    public boolean hasPreset() {
        return !presetId.isEmpty();
    }

    /** 兼容旧版二合一权重读取；新代码应明确选择 chanceWeight 或 quantityWeight。 */
    @Deprecated
    public double amount() {
        return quantityWeight;
    }
}
