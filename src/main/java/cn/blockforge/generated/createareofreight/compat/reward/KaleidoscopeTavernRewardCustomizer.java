// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.reward;

import cn.blockforge.generated.createareofreight.api.reward.RewardStackContext;
import cn.blockforge.generated.createareofreight.api.reward.RewardStackCustomizer;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

/** 将酒馆奖励酒类统一设置为普通品质。 */
public final class KaleidoscopeTavernRewardCustomizer implements RewardStackCustomizer {
    private static final ResourceLocation BREW_LEVEL = ResourceLocation.fromNamespaceAndPath(
            "kaleidoscope_tavern", "brew_level");
    private static final int COMMON_BREW_LEVEL = 3;
    private static final Set<ResourceLocation> QUALITY_DRINKS = Set.of(
            id("wine"), id("champagne"), id("brandy"), id("vodka"), id("whiskey"), id("rum"),
            id("honey_wine"), id("ice_wine"), id("sakura_wine"));

    @Override
    public String id() {
        return "create_aerofreight:kaleidoscope_tavern_quality";
    }

    @Override
    public boolean supports(ResourceLocation itemId) {
        return QUALITY_DRINKS.contains(itemId);
    }

    @Override
    public ItemStack customize(ResourceLocation itemId, ItemStack stack, RewardStackContext context) {
        BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(BREW_LEVEL).ifPresent(type -> {
            @SuppressWarnings("unchecked")
            DataComponentType<Integer> brewLevel = (DataComponentType<Integer>) (DataComponentType<?>) type;
            stack.set(brewLevel, COMMON_BREW_LEVEL);
        });
        return stack;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("kaleidoscope_tavern", path);
    }
}
