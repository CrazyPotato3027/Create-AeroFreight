// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.minecraft;

import cn.blockforge.generated.createareofreight.api.reward.RewardStackContext;
import cn.blockforge.generated.createareofreight.api.reward.RewardStackCustomizer;
import cn.blockforge.generated.createareofreight.application.reward.RewardStackFactory;
import cn.blockforge.generated.createareofreight.application.reward.RewardStackPresetRegistry;
import com.mojang.logging.LogUtils;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;

/** 使用 Minecraft 物品注册表构造奖励，并按注册顺序应用兼容修饰器。 */
public final class DefaultRewardStackFactory implements RewardStackFactory {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final List<RewardStackCustomizer> customizers = new CopyOnWriteArrayList<>();
    private final RewardStackPresetRegistry presets;

    public DefaultRewardStackFactory(RewardStackPresetRegistry presets) {
        this.presets = Objects.requireNonNull(presets, "presets");
    }

    @Override
    public synchronized void register(RewardStackCustomizer customizer) {
        Objects.requireNonNull(customizer, "customizer");
        String customizerId = Objects.requireNonNull(customizer.id(), "customizer.id");
        ResourceLocation.parse(customizerId);
        if (customizers.stream().anyMatch(existing -> existing.id().equals(customizerId))) {
            throw new IllegalArgumentException("重复的奖励物品修饰器: " + customizerId);
        }
        customizers.add(customizer);
    }

    @Override
    public ItemStack preview(String itemId, String presetId, int count, long rewardSeed,
                             RegistryAccess registries) {
        ResourceLocation id = ResourceLocation.parse(itemId);
        return BuiltInRegistries.ITEM.getOptional(id)
                .map(item -> customize(id, parsePresetId(presetId),
                        new ItemStack(item, Math.max(1, count)), registries, rewardSeed, 0))
                .orElse(ItemStack.EMPTY);
    }

    @Override
    public List<ItemStack> delivery(String itemId, String presetId, int count, long rewardSeed,
                                    RegistryAccess registries) {
        ResourceLocation id = ResourceLocation.parse(itemId);
        ResourceLocation selectedPreset = parsePresetId(presetId);
        Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        if (item == null || count <= 0) return List.of();

        List<ItemStack> stacks = new ArrayList<>();
        int remaining = count;
        int stackIndex = 0;
        ItemStack sizingStack = applyPreset(id, selectedPreset, new ItemStack(item),
                new RewardStackContext(registries, rewardSeed, 0, selectedPreset));
        int maxStackSize = Math.max(1, sizingStack.getMaxStackSize());
        while (remaining > 0) {
            int amount = Math.min(maxStackSize, remaining);
            stacks.add(customize(id, selectedPreset, new ItemStack(item, amount),
                    registries, rewardSeed, stackIndex++));
            remaining -= amount;
        }
        return List.copyOf(stacks);
    }

    private ItemStack customize(ResourceLocation itemId, ResourceLocation presetId, ItemStack stack,
                                RegistryAccess registries,
                                long rewardSeed, int stackIndex) {
        RewardStackContext context = new RewardStackContext(registries, rewardSeed, stackIndex, presetId);
        stack = applyPreset(itemId, presetId, stack, context);
        // Imported finished items must not be rewritten by random-book or compatibility customizers.
        if (presetId != null && presets.find(presetId).filter(preset ->
                preset instanceof StoredRewardStackPreset && preset.itemId().equals(itemId)).isPresent()) return stack;
        for (RewardStackCustomizer customizer : customizers) {
            if (customizer.supports(itemId)) stack = customizer.customize(itemId, stack, context);
        }
        return stack;
    }

    private ItemStack applyPreset(ResourceLocation itemId, ResourceLocation presetId, ItemStack stack,
                                  RewardStackContext context) {
        if (presetId == null) return stack;
        var preset = presets.find(presetId).orElse(null);
        if (preset == null) {
            LOGGER.warn("奖励数据组件预设不存在：{}，物品 {} 将使用原始组件", presetId, itemId);
            return stack;
        }
        if (!cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonical(preset.itemId()).equals(
                cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonical(itemId))) {
            LOGGER.warn("奖励数据组件预设 {} 只适用于 {}，不能应用到 {}", presetId, preset.itemId(), itemId);
            return stack;
        }
        ItemStack applied = preset.apply(stack, context);
        return applied == null || applied.isEmpty() ? stack : applied;
    }

    private static ResourceLocation parsePresetId(String presetId) {
        return presetId == null || presetId.isBlank() ? null : ResourceLocation.parse(presetId.trim());
    }
}
