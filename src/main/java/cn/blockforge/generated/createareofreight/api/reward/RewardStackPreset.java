// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.reward;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * 奖励物品的数据组件预设。预设 ID 是配置文件中的稳定引用，itemId 用于防止把组件应用到错误物品。
 */
public interface RewardStackPreset {
    ResourceLocation id();

    ResourceLocation itemId();

    ItemStack apply(ItemStack stack, RewardStackContext context);
}
