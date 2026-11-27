// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.block.PrivateRedstoneMenu;
import cn.blockforge.generated.createareofreight.block.PrivateRedstoneBlock;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstonePackets.MenuEdit;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import dev.simulated_team.simulated.content.blocks.redstone.modulating_receiver.ModulatingLinkedReceiverBlockEntity;
import dev.simulated_team.simulated.content.blocks.redstone.modulating_receiver.ModulatingLinkedReceiverScreen;
import dev.simulated_team.simulated.index.SimBlockEntityTypes;
import dev.simulated_team.simulated.index.SimBlocks;
import dev.simulated_team.simulated.index.SimGUITextures;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PrivateModulatingScreen extends ModulatingLinkedReceiverScreen implements MenuAccess<PrivateRedstoneMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.fromNamespaceAndPath(
            GeneratedMod.MOD_ID, "textures/gui/private_modulating_receiver.png");
    private static final int TITLE_MARGIN = 8;
    private final PrivateRedstoneMenu menu;
    private final Preview preview;
    private final Component privateTitle;
    private int savedMin;
    private int savedMax;

    public PrivateModulatingScreen(PrivateRedstoneMenu menu, Component title) {
        this(menu, title, new Preview(menu));
    }

    private PrivateModulatingScreen(PrivateRedstoneMenu menu, Component title, Preview preview) {
        super(preview);
        this.menu = menu;
        this.preview = preview;
        privateTitle = title;
        savedMin = menu.min();
        savedMax = menu.max();
    }

    @Override public PrivateRedstoneMenu getMenu() { return menu; }
    @Override public Component getTitle() { return privateTitle; }

    public int panelPadding() {
        int available = Math.max(0, (width - SimGUITextures.MODULATINGLINK.width) / 2 - 24);
        int desired = Math.max(12, (font.width(getTitle()) + 2 * TITLE_MARGIN + 8
                - SimGUITextures.MODULATINGLINK.width + 1) / 2);
        return Math.min(desired, available);
    }

    public void renderBackgroundPanel(GuiGraphics graphics, int x, int y) {
        int padding = panelPadding();
        // Split around the fixed controls. The bottom strip moves the confirm-button frame with its widget.
        renderPanelStrip(graphics, x, y, 0, 69, 164, padding);
        renderPanelStrip(graphics, x, y, 69, 30, 140, padding);
    }

    private void renderPanelStrip(GuiGraphics graphics, int x, int y, int v, int height, int right, int padding) {
        int textureWidth = SimGUITextures.MODULATINGLINK.width;
        graphics.blit(BACKGROUND, x - padding, y + v, 0, v, 10, height, 256, 256);
        for (int offset = 0; offset < padding; offset += 2) {
            int stripWidth = Math.min(2, padding - offset);
            graphics.blit(BACKGROUND, x + 10 - padding + offset, y + v, 10, v, stripWidth, height, 256, 256);
            graphics.blit(BACKGROUND, x + right + offset, y + v, right - 2, v, stripWidth, height, 256, 256);
        }
        graphics.blit(BACKGROUND, x + 10, y + v, 10, v, right - 10, height, 256, 256);
        graphics.blit(BACKGROUND, x + right + padding, y + v, right, v, textureWidth - right, height, 256, 256);
    }

    public int renderTitle(GuiGraphics graphics, int x, int y, int color, boolean shadow) {
        int textWidth = font.width(getTitle());
        int available = SimGUITextures.MODULATINGLINK.width - 8 + 2 * panelPadding() - 2 * TITLE_MARGIN;
        if (textWidth <= available) return graphics.drawString(font, getTitle(), x, y, color, shadow);
        float scale = (float) available / textWidth;
        graphics.pose().pushPose();
        graphics.pose().translate(x + textWidth / 2f, y + (1 - scale) * font.lineHeight / 2, 0);
        graphics.pose().scale(scale, scale, 1);
        int end = graphics.drawString(font, getTitle(), -textWidth / 2, 0, color, shadow);
        graphics.pose().popPose();
        return end;
    }

    @Override protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        preview.receivedSignal = menu.receiverOutput();
        super.renderWindow(graphics, mouseX, mouseY, partial);
    }

    @Override protected void send() {
        if (preview.minRange == savedMin && preview.maxRange == savedMax) return;
        if (minecraft.player == null || minecraft.player.containerMenu != menu) return;
        savedMin = preview.minRange;
        savedMax = preview.maxRange;
        PacketDistributor.sendToServer(new MenuEdit(menu.containerId, 1, savedMin, savedMax));
    }

    @Override public void onClose() {
        send();
        if (minecraft.player != null) minecraft.player.closeContainer();
    }

    private static final class Preview extends ModulatingLinkedReceiverBlockEntity {
        private final PrivateRedstoneMenu menu;

        Preview(PrivateRedstoneMenu menu) {
            super(SimBlockEntityTypes.MODULATING_LINKED_RECEIVER.get(), menu.pos(), SimBlocks.MODULATING_LINKED_RECEIVER.getDefaultState());
            this.menu = menu;
            minRange = menu.min();
            maxRange = menu.max();
        }

        @Override public double getClientDistance(float partialTick) {
            double distance = menu.receiverDistance();
            return distance < 0 ? RANGE_LIMIT : distance;
        }
        @Override public BlockState getBlockState() {
            return PrivateRedstone.MODULATING.get().defaultBlockState().setValue(PrivateRedstoneBlock.POWERED, receivedSignal > 0);
        }
    }
}
