// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.infrastructure.config.ClientMapConfig;
import cn.blockforge.generated.createareofreight.infrastructure.config.ClientMapConfig.Source;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** NeoForge Mod List > Configure, deliberately limited to client map integration. */
public final class MapSourceSettingsScreen extends Screen {
    private static final String KEY = "screen.create_aerofreight.map_settings.";
    private final Screen parent;
    private Source tiles = ClientMapConfig.MAP_TILES.get();
    private Source waypoints = ClientMapConfig.WAYPOINTS.get();

    public MapSourceSettingsScreen(Screen parent) {
        super(Component.translatable(KEY + "title"));
        this.parent = parent;
    }

    @Override protected void init() {
        int w = Math.min(300, width - 24), x = (width - w) / 2, y = height / 2 - 42;
        addRenderableWidget(CycleButton.<Source>builder(s -> Component.translatable(s.translationKey()))
                .withValues(Source.values()).withInitialValue(tiles)
                .create(x, y, w, 20, Component.translatable(KEY + "tiles"), (button, value) -> tiles = value));
        addRenderableWidget(CycleButton.<Source>builder(s -> Component.translatable(s.translationKey()))
                .withValues(Source.values()).withInitialValue(waypoints)
                .create(x, y + 28, w, 20, Component.translatable(KEY + "waypoints"), (button, value) -> waypoints = value));
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> {
            ClientMapConfig.MAP_TILES.set(tiles);
            ClientMapConfig.WAYPOINTS.set(waypoints);
            ClientMapConfig.SPEC.save();
            ClientMapIntegrations.clearTerrain();
            onClose();
        }).bounds(x, height - 30, w, 20).build());
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 16, 0xFFFFFF);
        graphics.drawCenteredString(font, Component.translatable(KEY + "hint"), width / 2, height / 2 + 13, 0xB0B0B0);
        graphics.drawCenteredString(font, Component.translatable(KEY + "available_tiles",
                Component.translatable(ClientMapIntegrations.availableTiles(tiles).translationKey())),
                width / 2, height / 2 + 25, 0xB0B0B0);
        graphics.drawCenteredString(font, Component.translatable(KEY + "available_waypoints",
                Component.translatable(ClientMapIntegrations.availableWaypoints(waypoints).translationKey())),
                width / 2, height / 2 + 37, 0xB0B0B0);
    }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
