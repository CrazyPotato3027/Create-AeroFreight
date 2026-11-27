// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.jei;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** 装货机在 JEI 中的配方页：左侧输入物品，右侧打包的货物，下方说明单件进度与填满所需件数。 */
public final class PackingMachineCategory implements IRecipeCategory<PackingMachineRecipeInfo> {
    public static final RecipeType<PackingMachineRecipeInfo> TYPE =
            RecipeType.create(GeneratedMod.MOD_ID, "packing_machine", PackingMachineRecipeInfo.class);

    private static final int WIDTH = 132;
    private static final int HEIGHT = 56;
    /** 槽内物品（16x16）左上角坐标；原版槽边框由 slot 背景自动绘制。 */
    private static final int INPUT_X = 15;
    private static final int INPUT_Y = 7;
    private static final int OUTPUT_X = 101;
    private static final int OUTPUT_Y = 7;

    private final IDrawable icon;
    private final IDrawableAnimated arrow;

    public PackingMachineCategory(IGuiHelper helper) {
        icon = helper.createDrawableItemLike(GeneratedMod.PACKING_MACHINE_ITEM.get());
        arrow = helper.createAnimatedRecipeArrow(12);
    }

    @Override
    public RecipeType<PackingMachineRecipeInfo> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block." + GeneratedMod.MOD_ID + ".packing_machine");
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, PackingMachineRecipeInfo recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, INPUT_X, INPUT_Y)
                .setStandardSlotBackground()
                .addIngredients(VanillaTypes.ITEM_STACK, List.of(recipe.input()))
                .setSlotName("input");
        builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_X, OUTPUT_Y)
                .setOutputSlotBackground()
                .addIngredients(VanillaTypes.ITEM_STACK,
                        List.of(new ItemStack(GeneratedMod.PACKED_CARGO.get())))
                .setSlotName("output");
    }

    @Override
    public void draw(PackingMachineRecipeInfo recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics graphics,
                     double mouseX, double mouseY) {
        arrow.draw(graphics, (WIDTH - arrow.getWidth()) / 2, INPUT_Y + 1);
        var font = Minecraft.getInstance().font;
        graphics.drawCenteredString(font,
                Component.translatable("jei." + GeneratedMod.MOD_ID + ".packing_machine.progress",
                        recipe.progressPerItem()),
                WIDTH / 2, 28, 0xFFFFD46A);
        graphics.drawCenteredString(font,
                Component.translatable("jei." + GeneratedMod.MOD_ID + ".packing_machine.needed",
                        recipe.requiredCount(), recipe.targetScore()),
                WIDTH / 2, 38, 0xFFB8C4C8);
    }
}
