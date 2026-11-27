// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.block.CargoListMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import cn.blockforge.generated.createareofreight.client.ui.DefaultFreightDisplay;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** /list_cargos 的十条分页界面，并提供逐条复制和删除索引的按钮。 */
public final class CargoListScreen extends CursorPreservingContainerScreen<CargoListMenu> {
    private static final int ROW_TOP = 38;
    private static final int ROW_HEIGHT = 40;
    private static final int ROW_BUTTON_WIDTH = 46;
    private static final int ROW_BUTTON_GAP = 4;
    private static final int ROW_RIGHT_PADDING = 10;

    public CargoListScreen(CargoListMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 520;
        imageHeight = 466;
    }

    @Override
    protected void init() {
        super.init();
        for (int index = 0; index < menu.entries().size(); index++) {
            CargoListMenu.Entry entry = menu.entries().get(index);
            int deleteX = leftPos + imageWidth - ROW_RIGHT_PADDING - ROW_BUTTON_WIDTH;
            int copyX = deleteX - ROW_BUTTON_GAP - ROW_BUTTON_WIDTH;
            addRenderableWidget(Button.builder(Component.translatable("screen.create_aerofreight.cargo_list.copy"),
                            button -> copy(entry))
                    .bounds(copyX, topPos + ROW_TOP + index * ROW_HEIGHT + 10, ROW_BUTTON_WIDTH, 20)
                    .build());
            int buttonId = CargoListMenu.DELETE_ENTRY_BUTTON_BASE + index;
            addRenderableWidget(Button.builder(Component.translatable(
                                    "screen.create_aerofreight.cargo_list.delete").withStyle(ChatFormatting.RED),
                            button -> deleteIndex(buttonId))
                    .bounds(deleteX, topPos + ROW_TOP + index * ROW_HEIGHT + 10, ROW_BUTTON_WIDTH, 20)
                    .build());
        }
        Button previous = Button.builder(Component.literal("<"),
                        button -> changePage(CargoListMenu.PREVIOUS_PAGE_BUTTON))
                .bounds(leftPos + 10, topPos + imageHeight - 26, 24, 18).build();
        previous.active = menu.page() > 1;
        addRenderableWidget(previous);
        Button next = Button.builder(Component.literal(">"),
                        button -> changePage(CargoListMenu.NEXT_PAGE_BUTTON))
                .bounds(leftPos + imageWidth - 34, topPos + imageHeight - 26, 24, 18).build();
        next.active = menu.page() < menu.pageCount();
        addRenderableWidget(next);
    }

    private void changePage(int id) {
        preserveMouseOnMenuRefresh();
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private void deleteIndex(int id) {
        preserveMouseOnMenuRefresh();
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private void copy(CargoListMenu.Entry entry) {
        String dash = "-";
        String text = Component.translatable("command.create_aerofreight.cargo_info.header", entry.uuid()).getString()
                + "\n" + Component.translatable("command.create_aerofreight.cargo_info.dimension", entry.dimension()).getString()
                + "\n" + Component.translatable("command.create_aerofreight.cargo_info.status",
                Component.translatable(entry.statusKey())).getString()
                + "\n" + Component.translatable("command.create_aerofreight.cargo_info.order",
                entry.orderId().isBlank() ? dash : entry.orderId()).getString()
                + "\n" + Component.translatable("command.create_aerofreight.cargo_info.type",
                entry.cargoType().isBlank() ? dash : DefaultFreightDisplay.cargo(entry.cargoType())).getString()
                + "\n" + Component.translatable("command.create_aerofreight.cargo_info.owner", entry.owner()).getString()
                + "\n" + Component.translatable("command.create_aerofreight.cargo_info.accepted_at",
                entry.acceptedAt() <= 0L ? dash : entry.acceptedAt()).getString()
                + "\n" + Component.translatable("command.create_aerofreight.cargo_info.unload_position",
                entry.unloadPosition().isBlank() ? dash : entry.unloadPosition()).getString();
        minecraft.keyboardHandler.setClipboard(text);
        minecraft.player.displayClientMessage(Component.translatable(
                "screen.create_aerofreight.cargo_list.copied", entry.uuid()), false);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF01A2026);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, 0xFFB67B3C);
        graphics.hLine(leftPos + 8, leftPos + imageWidth - 8, topPos + 31, 0xFFB67B3C);
        for (int index = 0; index < menu.entries().size(); index++) {
            int y = topPos + ROW_TOP + index * ROW_HEIGHT;
            graphics.fill(leftPos + 8, y, leftPos + imageWidth - 8, y + ROW_HEIGHT - 2,
                    index % 2 == 0 ? 0xFF28343A : 0xFF303E44);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 10, 10, 0xFFF2D39B, false);
        String filter = menu.ownerName().isBlank() ? ""
                : Component.translatable("screen.create_aerofreight.cargo_list.filter", menu.ownerName()).getString();
        graphics.drawString(font, Component.translatable("screen.create_aerofreight.cargo_list.summary",
                menu.total(), menu.page(), menu.pageCount(), filter), 188, 10, 0xFFD5E0E0, false);
        if (menu.entries().isEmpty()) {
            graphics.drawCenteredString(font, Component.translatable("screen.create_aerofreight.cargo_list.empty"),
                    imageWidth / 2, imageHeight / 2, 0xFFB9D6D0);
        }
        for (int index = 0; index < menu.entries().size(); index++) {
            CargoListMenu.Entry entry = menu.entries().get(index);
            int y = ROW_TOP + index * ROW_HEIGHT;
            String first = "#" + entry.number() + "  "
                    + (entry.cargoType().isBlank() ? "-" : DefaultFreightDisplay.cargo(entry.cargoType())) + "  |  "
                    + Component.translatable(entry.statusKey()).getString() + "  |  " + entry.owner();
            graphics.drawString(font, font.plainSubstrByWidth(first, imageWidth - 126), 14, y + 3,
                    0xFFF2D39B, false);
            String second = entry.uuid() + "  |  " + entry.dimension();
            graphics.drawString(font, font.plainSubstrByWidth(second, imageWidth - 126), 14, y + 15,
                    0xFFB9D6D0, false);
            String third = Component.translatable("command.create_aerofreight.cargo_info.order",
                            entry.orderId().isBlank() ? "-" : entry.orderId()).getString()
                    + "  |  " + Component.translatable("command.create_aerofreight.cargo_info.unload_position",
                            entry.unloadPosition().isBlank() ? "-" : entry.unloadPosition()).getString();
            graphics.drawString(font, font.plainSubstrByWidth(third, imageWidth - 126), 14, y + 27,
                    0xFF9FC5C5, false);
        }
        graphics.drawCenteredString(font, menu.page() + " / " + menu.pageCount(), imageWidth / 2,
                imageHeight - 22, 0xFFD5E0E0);
    }
}
