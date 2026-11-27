// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.minecraft;

import static cn.blockforge.generated.createareofreight.LocalizedMessages.text;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.failure;

import cn.blockforge.generated.createareofreight.api.reward.RewardStackContext;
import cn.blockforge.generated.createareofreight.api.reward.RewardStackPreset;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** A complete, immutable imported item template, including removed default components. */
public final class StoredRewardStackPreset implements RewardStackPreset {
    private final ResourceLocation id;
    private final ItemStack template;

    public StoredRewardStackPreset(ResourceLocation id, ItemStack template) {
        if (template.isEmpty()) throw failure(text("message.create_aerofreight.validation.preset_empty", "预设物品不能为空"));
        this.id = cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonical(id);
        this.template = template.copyWithCount(1);
    }

    @Override public ResourceLocation id() { return id; }
    @Override public ResourceLocation itemId() { return BuiltInRegistries.ITEM.getKey(template.getItem()); }
    @Override public ItemStack apply(ItemStack stack, RewardStackContext context) {
        return template.copyWithCount(stack.getCount());
    }
}
