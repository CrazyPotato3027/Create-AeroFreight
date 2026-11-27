// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.block.PackingMachineMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class PackingMachineScreen extends MachineGuiScreen<PackingMachineMenu> {
    // JEI uses these bounds to open the packing recipes.
    public static final int BAR_X = MachineGuiScreen.BAR_X;
    public static final int BAR_Y = MachineGuiScreen.BAR_Y;
    public static final int BAR_WIDTH = MachineGuiScreen.BAR_WIDTH;
    public static final int BAR_HEIGHT = MachineGuiScreen.BAR_HEIGHT;

    public PackingMachineScreen(PackingMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, "packing", 0);
    }

    @Override
    protected int currentProgress() { return menu.score(); }

    @Override
    protected int targetProgress() { return menu.targetScore(); }

    @Override
    protected String progressLabel() { return "score"; }

    /** 悬停任意可投入的物品时，在提示里追加它单件可增加的装货进度。 */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        var display = ServerDisplayState.current();
        int value = display == null ? 0 : display.packing().getOrDefault(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()), 0);
        if (value > 0) {
            lines.add(Component.translatable("jei.create_aerofreight.packing_machine.progress", value)
                    .withStyle(ChatFormatting.GOLD));
        }
        return lines;
    }
}
