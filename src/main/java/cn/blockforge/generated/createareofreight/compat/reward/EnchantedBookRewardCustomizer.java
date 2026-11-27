// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.reward;

import cn.blockforge.generated.createareofreight.api.reward.RewardStackContext;
import cn.blockforge.generated.createareofreight.api.reward.RewardStackCustomizer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.List;
import java.util.Random;

/** 按订单奖励种子为附魔书选择一项固定候选附魔。 */
public final class EnchantedBookRewardCustomizer implements RewardStackCustomizer {
    public static final ResourceLocation ITEM_ID = ResourceLocation.withDefaultNamespace("enchanted_book");
    private static final long SEED_SALT = 0x6A09E667F3BCC909L;
    private static final List<BookEnchantment> ENCHANTMENTS = List.of(
            new BookEnchantment(Enchantments.MENDING, 1),
            new BookEnchantment(Enchantments.UNBREAKING, 3),
            new BookEnchantment(Enchantments.LOOTING, 3),
            new BookEnchantment(Enchantments.FORTUNE, 3),
            new BookEnchantment(Enchantments.EFFICIENCY, 5),
            new BookEnchantment(Enchantments.PROTECTION, 4),
            new BookEnchantment(Enchantments.POWER, 5),
            new BookEnchantment(Enchantments.INFINITY, 1),
            new BookEnchantment(Enchantments.SHARPNESS, 5),
            new BookEnchantment(Enchantments.LURE, 3),
            new BookEnchantment(Enchantments.LUCK_OF_THE_SEA, 3),
            new BookEnchantment(Enchantments.SILK_TOUCH, 1));

    @Override
    public String id() {
        return "create_aerofreight:enchanted_book";
    }

    @Override
    public boolean supports(ResourceLocation itemId) {
        return ITEM_ID.equals(itemId);
    }

    @Override
    public ItemStack customize(ResourceLocation itemId, ItemStack stack, RewardStackContext context) {
        Random random = new Random((context.rewardSeed() + context.stackIndex()) ^ SEED_SALT);
        BookEnchantment selected = ENCHANTMENTS.get(random.nextInt(ENCHANTMENTS.size()));
        ItemStack enchanted = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(
                context.registries().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(selected.enchantment()),
                selected.level()));
        enchanted.setCount(stack.getCount());
        return enchanted;
    }

    private record BookEnchantment(ResourceKey<Enchantment> enchantment, int level) {}
}
