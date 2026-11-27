// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.client.ui.AdaptiveButtons;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/** Shared geometry and text rendering for the two machine work orders. */
abstract class MachineGuiScreen<T extends AbstractContainerMenu> extends CursorPreservingContainerScreen<T> {
    static final int BAR_X = 44;
    static final int BAR_Y = 38;
    static final int BAR_WIDTH = 88;
    static final int BAR_HEIGHT = 8;
    static final int INK = 0xFF36281E;
    private static final ResourceLocation PROGRESS_FILL = sprite("progress_fill");

    private final ResourceLocation background;
    private final String translationPrefix;
    private final int modeRowHeight;

    MachineGuiScreen(T menu, Inventory inventory, Component title, String machine, int modeRowHeight) {
        super(menu, inventory, title);
        background = sprite(machine + "_background");
        translationPrefix = "screen.create_aerofreight." + machine + "_machine.";
        this.modeRowHeight = modeRowHeight;
        imageWidth = 176;
        imageHeight = 166 + modeRowHeight;
        inventoryLabelY = 74 + modeRowHeight;
    }

    static ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "machine/" + name);
    }

    protected abstract int currentProgress();

    protected abstract int targetProgress();

    protected abstract String progressLabel();

    @Override
    protected final void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blitSprite(background, leftPos, topPos, imageWidth, imageHeight);
        int progress = (int) Math.clamp((long) currentProgress() * BAR_WIDTH / targetProgress(), 0, BAR_WIDTH);
        if (progress > 0) {
            graphics.blitSprite(PROGRESS_FILL, BAR_WIDTH, BAR_HEIGHT, 0, 0,
                    leftPos + BAR_X, topPos + BAR_Y + modeRowHeight, progress, BAR_HEIGHT);
        }
    }

    @Override
    protected final void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 16, 6, INK, false);
        renderSlotLabel(graphics, menu.getSlot(0), "input");
        renderSlotLabel(graphics, menu.getSlot(1), "output");
        Component progress = Component.translatable(translationPrefix + progressLabel(), currentProgress(), targetProgress());
        AdaptiveButtons.renderLabel(graphics, font, progress, 12, 53 + modeRowHeight,
                imageWidth - 24, font.lineHeight, INK, 0.65F, true);
        graphics.drawString(font, Component.translatable("screen.create_aerofreight.inventory"),
                8, inventoryLabelY, INK, false);
    }

    private void renderSlotLabel(GuiGraphics graphics, Slot slot, String suffix) {
        Component label = Component.translatable(translationPrefix + suffix);
        graphics.drawString(font, label, slot.x + (16 - font.width(label)) / 2, slot.y - 11, INK, false);
    }
}
