// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.block.OrderMachineMenu;
import cn.blockforge.generated.createareofreight.client.ui.AdaptiveButtons;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class OrderMachineScreen extends MachineGuiScreen<OrderMachineMenu> {
    private static final ResourceLocation MODE_NORMAL = sprite("ticket_mode_normal");
    private static final ResourceLocation MODE_HOVERED = sprite("ticket_mode_hovered");
    private static final ResourceLocation MODE_SELECTED = sprite("ticket_mode_selected");
    public static final int BAR_X = MachineGuiScreen.BAR_X;
    public static final int BAR_Y = MachineGuiScreen.BAR_Y + OrderMachineMenu.MODE_ROW_HEIGHT;
    public static final int BAR_WIDTH = MachineGuiScreen.BAR_WIDTH;
    public static final int BAR_HEIGHT = MachineGuiScreen.BAR_HEIGHT;

    public OrderMachineScreen(OrderMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, "order", OrderMachineMenu.MODE_ROW_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(new ModeButton(12, OrderMachineMenu.NORMAL_MODE_BUTTON, "normal"));
        addRenderableWidget(new ModeButton(90, OrderMachineMenu.SPECIAL_MODE_BUTTON, "special"));
    }

    private void click(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected int currentProgress() { return menu.progress(); }

    @Override
    protected int targetProgress() { return menu.targetProgress(); }

    @Override
    protected String progressLabel() { return "progress"; }

    private final class ModeButton extends Button {
        private final int mode;

        private ModeButton(int x, int mode, String label) {
            super(leftPos + x, topPos + 17, 74, 18,
                    Component.translatable("screen.create_aerofreight.order_machine." + label),
                    ignored -> OrderMachineScreen.this.click(mode), DEFAULT_NARRATION);
            this.mode = mode;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            ResourceLocation icon = menu.mode() == mode ? MODE_SELECTED
                    : isHoveredOrFocused() ? MODE_HOVERED : MODE_NORMAL;
            graphics.blitSprite(icon, getX(), getY(), getWidth(), getHeight());
            AdaptiveButtons.renderLabel(graphics, font, getMessage(),
                    getX(), getY(), getWidth(), getHeight() - 1, INK, 0.75F, true);
        }
    }
}
