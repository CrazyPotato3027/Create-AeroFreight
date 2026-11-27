// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.reward;

import cn.blockforge.generated.createareofreight.api.reward.RewardStackCustomizer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** 奖励物品构造扩展点，确保预览与实际发放使用同一组修饰器。 */
public interface RewardStackFactory {
    void register(RewardStackCustomizer customizer);

    default ItemStack preview(String itemId, int count, long rewardSeed, RegistryAccess registries) {
        return preview(itemId, "", count, rewardSeed, registries);
    }

    ItemStack preview(String itemId, String presetId, int count, long rewardSeed, RegistryAccess registries);

    default List<ItemStack> delivery(String itemId, int count, long rewardSeed, RegistryAccess registries) {
        return delivery(itemId, "", count, rewardSeed, registries);
    }

    List<ItemStack> delivery(String itemId, String presetId, int count, long rewardSeed,
                             RegistryAccess registries);
}
