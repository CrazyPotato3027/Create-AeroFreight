// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.LocalizedMessages;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementConfig;
import cn.blockforge.generated.createareofreight.block.FreightRadioMenu;
import cn.blockforge.generated.createareofreight.client.ui.ContainerTextInput;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightRadioNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Optional;

public final class FreightRadioScreen extends AbstractContainerScreen<FreightRadioMenu> {
    private static final String PREFIX = "screen.create_aerofreight.radio.";
    private MultiLineEditBox messageBox;
    private Button save;
    private boolean saving;
    private Component error = Component.empty();

    public FreightRadioScreen(FreightRadioMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 160;
    }

    @Override
    protected void init() {
        imageWidth = Math.min(272, width - 12);
        super.init();
        int fieldWidth = imageWidth - 24;
        String draft = messageBox == null ? menu.initialMessage() : messageBox.getValue();
        messageBox = new MultiLineEditBox(font, leftPos + 12, topPos + 29, fieldWidth, 56,
                Component.translatable(PREFIX + "placeholder"), Component.translatable(PREFIX + "message")) {
            @Override protected void renderDecorations(GuiGraphics graphics) {}
        };
        messageBox.setCharacterLimit(FreightRadioNetwork.MAX_TEXT_UNITS);
        messageBox.setValue(draft);
        messageBox.setValueListener(value -> updateSave());
        addRenderableWidget(messageBox);
        int buttonWidth = (fieldWidth - 6) / 2;
        int buttonY = topPos + imageHeight - 31;
        save = addRenderableWidget(Button.builder(Component.translatable(PREFIX + "save"), button -> saveSettings())
                .bounds(leftPos + 12, buttonY, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
                .bounds(leftPos + 18 + buttonWidth, buttonY, buttonWidth, 20).build());
        setInitialFocus(messageBox);
        updateSave();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return ContainerTextInput.handleShortcut(minecraft.options, getFocused(), keyCode, scanCode, modifiers)
                || super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void updateSave() {
        if (save != null) save.active = !saving && length() <= PlayerStationAnnouncementConfig.RADIO_MAX_LENGTH;
    }

    private int length() {
        String value = messageBox.getValue();
        return value.codePointCount(0, value.length());
    }

    private void saveSettings() {
        saving = true;
        error = Component.empty();
        updateSave();
        PacketDistributor.sendToServer(new FreightRadioNetwork.Edit(menu.containerId, messageBox.getValue(), menu.initialRange()));
    }

    private void showResult(FreightRadioNetwork.EditResult result) {
        if (result.containerId() != menu.containerId) return;
        if (result.error().isEmpty()) {
            onClose();
        } else {
            saving = false;
            error = LocalizedMessages.component(result.error());
            updateSave();
        }
    }

    public static void registerNetworkHandlers() {
        FreightRadioNetwork.setClientHandlers(FreightRadioScreen::selectSource, result -> {
            if (Minecraft.getInstance().screen instanceof FreightRadioScreen screen) screen.showResult(result);
        });
    }

    private static void selectSource(FreightRadioNetwork.Snapshot snapshot) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        Optional<BlockPos> source = snapshot.candidates().stream()
                .filter(pos -> level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)).findFirst();
        PacketDistributor.sendToServer(new FreightRadioNetwork.Selection(snapshot.receiver(), snapshot.request(), source));
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFFB0874B);
        graphics.fill(leftPos + 2, topPos + 2, leftPos + imageWidth - 2, topPos + imageHeight - 2, 0xFF282E30);
        graphics.fill(leftPos + 10, topPos + 21, leftPos + imageWidth - 10, topPos + 22, 0xFF6E583A);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 12, 9, 0xFFE6CAA0, false);
        String count = length() + "/" + PlayerStationAnnouncementConfig.RADIO_MAX_LENGTH;
        graphics.drawString(font, count, imageWidth - 12 - font.width(count), 89, 0xFFC3D1C8, false);
        int y = 100;
        for (var line : font.split(error, imageWidth - 24)) {
            if (y + font.lineHeight > imageHeight - 33) break;
            graphics.drawString(font, line, 12, y, 0xFFFFA091, false);
            y += font.lineHeight;
        }
    }

}
