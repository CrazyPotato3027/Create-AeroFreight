// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.item.CustomOrderTicketMenu;
import net.minecraft.client.gui.GuiGraphics;
import cn.blockforge.generated.createareofreight.client.ui.DefaultFreightDisplay;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** 自定义订单券的特殊订单分页选择界面。 */
public final class CustomOrderTicketScreen extends CursorPreservingContainerScreen<CustomOrderTicketMenu> {
    private static final int ROW_TOP = 38;
    private static final int ROW_HEIGHT = 36;
    private static final int BUTTON_WIDTH = 54;

    public CustomOrderTicketScreen(CustomOrderTicketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 500;
        imageHeight = 276;
    }

    @Override
    protected void init() {
        super.init();
        for (int index = 0; index < menu.entries().size(); index++) {
            int buttonId = CustomOrderTicketMenu.BIND_BUTTON_BASE + index;
            addRenderableWidget(Button.builder(Component.translatable(
                            "screen.create_aerofreight.custom_ticket.bind"), button -> click(buttonId))
                    .bounds(leftPos + imageWidth - BUTTON_WIDTH - 12,
                            topPos + ROW_TOP + index * ROW_HEIGHT + 8, BUTTON_WIDTH, 20)
                    .build());
        }
        Button previous = Button.builder(Component.literal("<"),
                        button -> changePage(CustomOrderTicketMenu.PREVIOUS_PAGE_BUTTON))
                .bounds(leftPos + 12, topPos + imageHeight - 27, 24, 18).build();
        previous.active = menu.page() > 0;
        addRenderableWidget(previous);
        Button next = Button.builder(Component.literal(">"),
                        button -> changePage(CustomOrderTicketMenu.NEXT_PAGE_BUTTON))
                .bounds(leftPos + imageWidth - 36, topPos + imageHeight - 27, 24, 18).build();
        next.active = menu.page() + 1 < menu.pageCount();
        addRenderableWidget(next);
    }

    private void click(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private void changePage(int id) {
        preserveMouseOnMenuRefresh();
        click(id);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF01D2028);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, 0xFFFF79B7);
        graphics.hLine(leftPos + 8, leftPos + imageWidth - 8, topPos + 31, 0xFFFF79B7);
        for (int index = 0; index < menu.entries().size(); index++) {
            int y = topPos + ROW_TOP + index * ROW_HEIGHT;
            graphics.fill(leftPos + 8, y, leftPos + imageWidth - 8, y + ROW_HEIGHT - 2,
                    index % 2 == 0 ? 0xFF34303A : 0xFF403743);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 10, 10, 0xFFFFB6D7, false);
        graphics.drawString(font, Component.translatable("screen.create_aerofreight.custom_ticket.summary",
                menu.total()), 286, 10, 0xFFD9CDD5, false);
        if (menu.entries().isEmpty()) {
            graphics.drawCenteredString(font, Component.translatable(
                    "screen.create_aerofreight.custom_ticket.empty"), imageWidth / 2, imageHeight / 2, 0xFFFFB6D7);
        }
        for (int index = 0; index < menu.entries().size(); index++) {
            CustomOrderTicketMenu.Entry entry = menu.entries().get(index);
            int y = ROW_TOP + index * ROW_HEIGHT;
            String size = entry.randomSize()
                    ? Component.translatable("screen.create_aerofreight.custom_ticket.random").getString()
                    : entry.width() + "×" + entry.height() + "×" + entry.length();
            String type = Component.translatable(entry.orderType() < 0
                    ? "screen.create_aerofreight.custom_ticket.random"
                    : entry.orderType() == 1 ? "screen.create_aerofreight.custom_ticket.express"
                    : "screen.create_aerofreight.custom_ticket.normal").getString();
            String first = entry.id() + "  |  " + DefaultFreightDisplay.cargo(entry.cargoType()) + "  |  " + size + "  |  " + type;
            graphics.drawString(font, font.plainSubstrByWidth(first, imageWidth - 90), 14, y + 5,
                    0xFFFFD2E5, false);
            String destination = entry.destination() == null
                    ? Component.translatable("screen.create_aerofreight.custom_ticket.auto_destination").getString()
                    : entry.destination().getX() + ", " + entry.destination().getY() + ", " + entry.destination().getZ();
            String second = Component.translatable("screen.create_aerofreight.custom_ticket.details",
                    entry.chance(), entry.payout(), destination).getString();
            graphics.drawString(font, font.plainSubstrByWidth(second, imageWidth - 90), 14, y + 19,
                    0xFFD9CDD5, false);
        }
        graphics.drawCenteredString(font, (menu.page() + 1) + " / " + menu.pageCount(), imageWidth / 2,
                imageHeight - 22, 0xFFD9CDD5);
    }
}
