// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.reward;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** 为指定奖励物品附加组件、附魔或其他模组元数据。 */
public interface RewardStackCustomizer {
    String id();

    boolean supports(ResourceLocation itemId);

    ItemStack customize(ResourceLocation itemId, ItemStack stack, RewardStackContext context);
}
