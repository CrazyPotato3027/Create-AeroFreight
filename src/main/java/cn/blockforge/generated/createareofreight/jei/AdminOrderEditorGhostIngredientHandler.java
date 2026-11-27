// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.jei;

import cn.blockforge.generated.createareofreight.client.AdminOrderEditorScreen;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Allows administrators to drag an item from JEI directly into the reward item field. */
public final class AdminOrderEditorGhostIngredientHandler
        implements IGhostIngredientHandler<AdminOrderEditorScreen> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(AdminOrderEditorScreen screen,
                                                ITypedIngredient<I> ingredient,
                                                boolean doStart) {
        ItemStack stack = ingredient.getItemStack().orElse(ItemStack.EMPTY);
        Rect2i area = screen.jeiItemTargetArea();
        if (stack.isEmpty() || area == null) return List.of();
        ItemStack selected = stack.copyWithCount(1);
        return List.of(new Target<>() {
            @Override
            public Rect2i getArea() {
                return area;
            }

            @Override
            public void accept(I ignored) {
                screen.acceptJeiItem(selected);
            }
        });
    }

    @Override
    public void onComplete() {
    }
}
