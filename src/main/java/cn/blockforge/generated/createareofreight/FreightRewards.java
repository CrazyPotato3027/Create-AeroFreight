// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.api.reward.RewardEntry;
import cn.blockforge.generated.createareofreight.api.cargo.CargoRewardProfile;
import cn.blockforge.generated.createareofreight.bootstrap.CargoServices;
import cn.blockforge.generated.createareofreight.bootstrap.RewardServices;
import cn.blockforge.generated.createareofreight.application.order.WeightedSelector;
import cn.blockforge.generated.createareofreight.modifier.ModifierOrderSnapshot;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * 订单生成时锁定的真实物品奖励；展示和交付使用同一套计算。
 * 通用奖励与特殊奖励池均来自 config/CreateAeroFreight/rewards 下的独立 TOML 文件。
 */
public final class FreightRewards {
    /** 防止异常距离或管理员误填极大数量权重时创建数百万个 ItemStack。 */
    public static final int MAX_REWARD_ITEM_COUNT = RewardEntry.MAX_FIXED_COUNT;

    private FreightRewards() {
    }

    public record RewardAmount(String itemId, int count, String presetId) {
        public RewardAmount(String itemId, int count) {
            this(itemId, count, "");
        }
    }

    public static List<RewardAmount> preview(String cargoType, int weight, int rewardScalePercent, long rewardSeed) {
        return preview(cargoType, weight, -1, -1, -1, rewardScalePercent, rewardSeed, List.of());
    }

    public static List<RewardAmount> preview(String cargoType, int weight, int rewardScalePercent,
                                             long rewardSeed, List<RewardEntry> configuredRewards) {
        return preview(cargoType, weight, -1, -1, -1, rewardScalePercent, rewardSeed, configuredRewards);
    }

    public static List<RewardAmount> preview(String cargoType, int weight, int width, int height, int length,
                                             int rewardScalePercent, long rewardSeed,
                                             List<RewardEntry> configuredRewards) {
        return calculate(cargoType, weight, width, height, length, rewardScalePercent, rewardSeed,
                1.0D, false, configuredRewards);
    }

    public static List<RewardAmount> calculate(String cargoType, int weight, int rewardScalePercent,
                                               long rewardSeed, double timeMultiplier, boolean late) {
        return calculate(cargoType, weight, -1, -1, -1, rewardScalePercent, rewardSeed,
                timeMultiplier, late, List.of());
    }

    public static List<RewardAmount> calculate(String cargoType, int weight, int rewardScalePercent,
                                               long rewardSeed, double timeMultiplier, boolean late,
                                               List<RewardEntry> configuredRewards) {
        return calculate(cargoType, weight, -1, -1, -1, rewardScalePercent, rewardSeed,
                timeMultiplier, late, configuredRewards);
    }

    public static List<RewardAmount> calculate(String cargoType, int weight, int width, int height, int length,
                                               int rewardScalePercent, long rewardSeed, double timeMultiplier,
                                               boolean late, List<RewardEntry> configuredRewards) {
        return calculate(cargoType, weight, width, height, length, rewardScalePercent, rewardSeed, timeMultiplier,
                late, configuredRewards, OrderRewardOptions.ALL);
    }

    public static List<RewardAmount> calculate(String cargoType, int weight, int width, int height, int length,
                                               int rewardScalePercent, long rewardSeed, double timeMultiplier,
                                               boolean late, List<RewardEntry> configuredRewards,
                                               OrderRewardOptions options) {
        return calculateInternal(cargoType, weight, width, height, length, rewardScalePercent, rewardSeed,
                timeMultiplier, late, configuredRewards, true, options);
    }

    private static List<RewardAmount> calculateInternal(
            String cargoType, int weight, int width, int height, int length,
            int rewardScalePercent, long rewardSeed, double timeMultiplier,
            boolean late, List<RewardEntry> configuredRewards, boolean deriveUnregisteredDimensions,
            OrderRewardOptions options) {
        if (!options.hasItemRewards()) return List.of();
        RewardProfile profile = rewardProfile(weight, width, height, length, deriveUnregisteredDimensions);
        int scaledCount = scaledRewardCount(profile, rewardScalePercent, timeMultiplier, late);
        if (!options.specialEnabled()) {
            return rewardAmounts(scaledCount, timeMultiplier, late, List.of(), false, options);
        }
        int specialtyCount = profile.specialtyDrawCount();
        List<RewardEntry> configuredPool = configuredRewards.isEmpty()
                ? FreightOrdersConfig.rewardsForCargo(cargoType) : configuredRewards;
        boolean fixedRewards = !configuredPool.isEmpty();
        List<RewardEntry> pool = fixedRewards
                ? configuredPool : chooseRewards(cargoType, rewardSeed, specialtyCount);
        return rewardAmounts(scaledCount, timeMultiplier, late, pool, fixedRewards, options);
    }

    public static List<RewardAmount> calculateAnimal(String pool,
            cn.blockforge.generated.createareofreight.api.event.AnimalOrderRequirement animal,
            int distanceScale, long seed, double timeMultiplier, boolean late, OrderRewardOptions options) {
        if (!options.hasItemRewards()) return List.of();
        var profile = CargoRewardProfile.forDimensions(animal.cageWidth(), animal.cageHeight(), animal.cageWidth());
        double scale = distanceScale / 100.0 * animal.dangerMultiplier() * timeMultiplier;
        int count = positiveRewardCount(profile.rewardUnitScale() * scale);
        if (late) count = Math.max(1, count / 2);
        var special = options.specialEnabled() ? chooseRewards(pool, seed, profile.specialtyDrawCount()) : List.<RewardEntry>of();
        return rewardAmounts(count, timeMultiplier, late, special, false, options);
    }

    private static int scaledRewardCount(RewardProfile profile, int rewardScalePercent,
                                         double timeMultiplier, boolean late) {
        int scaledCount = positiveRewardCount(
                (double) profile.unitScale() * Math.max(1, rewardScalePercent) / 100.0D);
        if (timeMultiplier != 1.0D) {
            scaledCount = positiveRewardCount(scaledCount * timeMultiplier);
        }
        return late ? Math.max(1, scaledCount / 2) : scaledCount;
    }

    private static List<RewardAmount> rewardAmounts(int scaledCount, double timeMultiplier, boolean late,
                                                     List<RewardEntry> specialties, boolean fixedRewards,
                                                     OrderRewardOptions options) {
        List<RewardAmount> rewards = new ArrayList<>();
        List<RewardEntry> generalRewards = options.generalEnabled() ? FreightRewardsConfig.generalRewards() : List.of();
        for (RewardEntry general : generalRewards) {
            int count = general.hasFixedCount() ? general.fixedCount() : positiveRewardCountCeil(
                    scaledCount * general.quantityWeight());
            rewards.add(new RewardAmount(general.itemId(), count, general.presetId()));
        }
        for (RewardEntry specialty : specialties) {
            int count = specialty.hasFixedCount() ? specialty.fixedCount() : fixedRewards
                    ? positiveRewardCount(specialty.quantityWeight() * timeMultiplier)
                    : positiveRewardCount(scaledCount * specialty.quantityWeight());
            if (late && !specialty.hasFixedCount()) count = Math.max(1, count / 2);
            rewards.add(new RewardAmount(specialty.itemId(), count, specialty.presetId()));
        }
        return List.copyOf(rewards);
    }

    public static List<ItemStack> previewStacks(String cargoType, int weight, int rewardScalePercent, long rewardSeed,
                                                RegistryAccess registryAccess) {
        return previewStacks(cargoType, weight, -1, -1, -1, rewardScalePercent, rewardSeed, registryAccess);
    }

    /** 词条奖励池直接保存现有池标识；混乱池会为每个特殊奖励槽位按配置权重独立抽取奖励池。 */
    public static List<RewardAmount> calculateModifier(ModifierOrderSnapshot snapshot, int weight,
                                                        int width, int height, int length,
                                                        int rewardScalePercent, long rewardSeed,
                                                        double timeMultiplier, boolean late) {
        return calculateModifier(snapshot, weight, width, height, length, rewardScalePercent, rewardSeed,
                timeMultiplier, late, OrderRewardOptions.ALL);
    }

    public static List<RewardAmount> calculateModifier(ModifierOrderSnapshot snapshot, int weight,
                                                        int width, int height, int length,
                                                        int rewardScalePercent, long rewardSeed,
                                                        double timeMultiplier, boolean late, OrderRewardOptions options) {
        if (options.specialEnabled() && "chaos".equals(snapshot.attributes().rewardPool())) {
            RewardProfile profile = rewardProfile(weight, width, height, length, false);
            int scaledCount = scaledRewardCount(profile, rewardScalePercent, timeMultiplier, late);
            List<RewardEntry> specialties = chooseChaosRewards(
                    rewardSeed, profile.specialtyDrawCount());
            return rewardAmounts(scaledCount, timeMultiplier, late, specialties, false, options);
        }
        String cargoType = options.specialEnabled() ? modifierCargoType(snapshot, rewardSeed) : "";
        return calculateInternal(cargoType, weight, width, height, length, rewardScalePercent,
                rewardSeed, timeMultiplier, late, List.of(), false, options);
    }

    private static String modifierCargoType(ModifierOrderSnapshot snapshot, long rewardSeed) {
        String pool = snapshot.attributes().rewardPool();
        return switch (pool) {
            // 兼容首版词条券中保存的英文值。
            case "rare" -> "稀有";
            case "normal", "default" -> RewardPoolWeightsConfig.select(
                    new Random(rewardSeed ^ 0x4F1BBCDCBFA54001L)::nextDouble);
            default -> pool;
        };
    }

    public static List<ItemStack> previewModifierStacks(ModifierOrderSnapshot snapshot, int weight,
                                                         int width, int height, int length,
                                                         int rewardScalePercent, long rewardSeed,
                                                         RegistryAccess registryAccess) {
        return previewModifierStacks(snapshot, weight, width, height, length, rewardScalePercent, rewardSeed,
                OrderRewardOptions.ALL, registryAccess);
    }

    static List<ItemStack> previewModifierStacks(ModifierOrderSnapshot snapshot, int weight,
                                                 int width, int height, int length,
                                                 int rewardScalePercent, long rewardSeed,
                                                 OrderRewardOptions options, RegistryAccess registryAccess) {
        return calculateModifier(snapshot, weight, width, height, length, rewardScalePercent,
                rewardSeed, 1.0D, false, options).stream()
                .map(reward -> RewardServices.stacks().preview(
                        reward.itemId(), reward.presetId(), reward.count(), rewardSeed, registryAccess))
                .filter(stack -> !stack.isEmpty())
                .toList();
    }

    public static List<ItemStack> previewStacks(String cargoType, int weight, int width, int height, int length,
                                                int rewardScalePercent, long rewardSeed,
                                                RegistryAccess registryAccess) {
        return previewStacks(cargoType, weight, width, height, length, rewardScalePercent, rewardSeed,
                OrderRewardOptions.ALL, registryAccess);
    }

    static List<ItemStack> previewStacks(String cargoType, int weight, int width, int height, int length,
                                         int rewardScalePercent, long rewardSeed,
                                         OrderRewardOptions options, RegistryAccess registryAccess) {
        return calculate(cargoType, weight, width, height, length, rewardScalePercent, rewardSeed,
                1.0D, false, List.of(), options).stream()
                .map(reward -> RewardServices.stacks().preview(
                        reward.itemId(), reward.presetId(), reward.count(), rewardSeed, registryAccess))
                .filter(stack -> !stack.isEmpty())
                .toList();
    }

    private static List<RewardEntry> chooseRewards(String cargoType, long seed, int count) {
        List<RewardEntry> pool = new ArrayList<>(FreightRewardsConfig.poolFor(cargoType));
        List<RewardEntry> selected = new ArrayList<>(pool.stream().filter(RewardEntry::guaranteed).toList());
        pool.removeIf(RewardEntry::guaranteed);
        Random random = new Random(seed);
        for (int i = 0; i < count && !pool.isEmpty(); i++) {
            RewardEntry choice = chooseWeightedAndRemove(pool, random);
            if (choice != null) selected.add(choice);
        }
        return selected;
    }

    /** 每个槽位先按可配置权重抽奖励池，再按该池的几率权重抽一种物品。 */
    private static List<RewardEntry> chooseChaosRewards(long seed, int count) {
        Random random = new Random(seed ^ 0x2D6F5A0B91C347E8L);
        List<RewardEntry> selected = new ArrayList<>();
        Set<String> selectedItems = new HashSet<>();
        for (int draw = 0; draw < count; draw++) {
            String cargoType = RewardPoolWeightsConfig.select(random::nextDouble);
            List<RewardEntry> completePool = new ArrayList<>(FreightRewardsConfig.poolFor(cargoType));
            completePool.stream().filter(RewardEntry::guaranteed)
                    .filter(entry -> selectedItems.add(rewardIdentity(entry)))
                    .forEach(selected::add);
            List<RewardEntry> available = completePool.stream()
                    .filter(entry -> !entry.guaranteed())
                    .filter(entry -> !selectedItems.contains(rewardIdentity(entry)))
                    .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
            // 极小的自定义池可能已无未选物品；此时允许重复，保证奖励槽位不会凭空消失。
            if (available.isEmpty()) available = completePool.stream()
                    .filter(entry -> !entry.guaranteed()).toList();
            RewardEntry choice = chooseWeightedAndRemove(available, random);
            if (choice != null) {
                selected.add(choice);
                selectedItems.add(rewardIdentity(choice));
            }
        }
        return selected;
    }

    private static RewardEntry chooseWeightedAndRemove(List<RewardEntry> pool, Random random) {
        if (pool.isEmpty()) return null;
        RewardEntry choice = WeightedSelector.select(pool, RewardEntry::chanceWeight, random::nextDouble);
        if (choice != null) pool.remove(choice);
        return choice;
    }

    private static String rewardIdentity(RewardEntry entry) {
        return entry.itemId() + "\u0000" + entry.presetId();
    }

    private static RewardProfile rewardProfile(int weight, int width, int height, int length,
                                               boolean deriveUnregisteredDimensions) {
        if (width > 0 && height > 0 && length > 0) {
            var registered = CargoServices.specifications().find(width, height, length)
                    .map(specification -> new RewardProfile(
                            specification.rewardUnitScale(), specification.specialtyDrawCount()));
            if (registered.isPresent()) return registered.get();
            if (deriveUnregisteredDimensions) {
                CargoRewardProfile derived = CargoRewardProfile.forDimensions(width, height, length);
                return new RewardProfile(derived.rewardUnitScale(), derived.specialtyDrawCount());
            }
        }
        return new RewardProfile(weight <= 1 ? 1 : weight == 2 ? 5 : 10,
                Math.min(Math.max(1, weight), 3));
    }

    private static int positiveRewardCount(double value) {
        return clampRewardCount(Math.round(value));
    }

    private static int positiveRewardCountCeil(double value) {
        if (Double.isNaN(value) || value <= 1.0D) return 1;
        if (value >= MAX_REWARD_ITEM_COUNT) return MAX_REWARD_ITEM_COUNT;
        return clampRewardCount((long) Math.ceil(value));
    }

    private static int clampRewardCount(long value) {
        return (int) Math.max(1L, Math.min(MAX_REWARD_ITEM_COUNT, value));
    }

    private record RewardProfile(int unitScale, int specialtyDrawCount) {}
}
