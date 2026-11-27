// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.block.CargoGenerator;
import cn.blockforge.generated.createareofreight.block.CargoGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** 创造模式货柜生成器：先选货物种类和规格，再在玩家面前生成。 */
public final class CargoGeneratorScreen extends CursorPreservingContainerScreen<CargoGeneratorMenu> {
    private int selectedType;
    private int selectedSize = 2;

    public CargoGeneratorScreen(CargoGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 360;
        imageHeight = 224;
    }

    @Override
    protected void init() {
        super.init();
        int typeY = topPos + 48;
        for (int type = 0; type < CargoGeneratorMenu.TYPE_COUNT; type++) {
            final int option = type;
            int column = type % 5;
            int row = type / 5;
            Button button = Button.builder(Component.translatable("screen.create_aerofreight.cargo_generator.type" + type),
                            ignored -> {
                                selectedType = option;
                                click(option);
                                rebuildWidgets();
                            })
                    .bounds(leftPos + 12 + column * 69, typeY + row * 24, 66, 20).build();
            addRenderableWidget(button);
        }
        int sizeY = topPos + 118;
        for (int size = 0; size < CargoGeneratorMenu.SIZE_COUNT; size++) {
            final int option = size;
            Button button = Button.builder(Component.translatable("screen.create_aerofreight.cargo_generator.size" + size),
                            ignored -> {
                                selectedSize = option;
                                click(CargoGeneratorMenu.SIZE_BUTTON_BASE + option);
                            })
                    .bounds(leftPos + 12 + size * 86, sizeY, 82, 20).build();
            button.active = CargoGenerator.dimensions(selectedType, size) != null;
            addRenderableWidget(button);
        }
        addRenderableWidget(Button.builder(Component.translatable("screen.create_aerofreight.cargo_generator.spawn"),
                        ignored -> click(CargoGeneratorMenu.SPAWN_BUTTON))
                .bounds(leftPos + 86, topPos + 160, 188, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.create_aerofreight.cargo_generator.close"),
                        ignored -> click(CargoGeneratorMenu.CLOSE_BUTTON))
                .bounds(leftPos + 130, topPos + 190, 100, 20).build());
    }

    private void click(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF01A2026);
        graphics.fill(leftPos + 8, topPos + 34, leftPos + imageWidth - 8, topPos + imageHeight - 8, 0xFF28343A);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, 0xFFB67B3C);
        graphics.hLine(leftPos + 8, leftPos + imageWidth - 8, topPos + 30, 0xFFB67B3C);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 12, 10, 0xFFFFFFFF);
        graphics.drawString(font, Component.translatable("screen.create_aerofreight.cargo_generator.type_label"),
                12, 37, 0xFFD5E0E0);
        graphics.drawString(font, Component.translatable("screen.create_aerofreight.cargo_generator.size_label"),
                12, 107, 0xFFD5E0E0);
        int[] dimensions = CargoGenerator.dimensions(selectedType, selectedSize);
        if (dimensions != null) {
            graphics.drawString(font, Component.translatable("screen.create_aerofreight.cargo_generator.selected",
                    dimensions[0], dimensions[1], dimensions[2]), 12, 145, 0xFFFFD45C);
        }
    }
}
