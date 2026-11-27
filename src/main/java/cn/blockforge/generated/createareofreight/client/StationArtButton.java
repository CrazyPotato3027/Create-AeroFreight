// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.api.client.StationGuiSprites;
import cn.blockforge.generated.createareofreight.api.client.StationGuiType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import cn.blockforge.generated.createareofreight.client.ui.AdaptiveButtons;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.Objects;

/** Uses the themed sprite or layers a legacy resource-pack sprite over the vanilla button. */
class StationArtButton extends Button {
    private final StationGuiType stationType;
    private final FreightGuiTheme.Surface surface;

    StationArtButton(int x, int y, int width, int height, Component message,
                             OnPress onPress, StationGuiType stationType, FreightGuiTheme.Surface surface) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        this.stationType = stationType;
        this.surface = surface;
    }

    static Builder builder(StationGuiType stationType, Component message, OnPress onPress) {
        return new Builder(Objects.requireNonNull(stationType), null, message, onPress);
    }

    static Builder builder(FreightGuiTheme.Surface surface, Component message, OnPress onPress) {
        return new Builder(null, Objects.requireNonNull(surface), message, onPress);
    }

    private FreightGuiTheme theme() {
        return stationType != null ? FreightGuiTheme.of(stationType) : FreightGuiTheme.of(surface);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        FreightGuiTheme theme = theme();
        if (!theme.paper) {
            Component message = getMessage();
            setMessage(CommonComponents.EMPTY);
            try {
                super.renderWidget(graphics, mouseX, mouseY, partialTick);
            } finally {
                setMessage(message);
            }
        }
        boolean highlighted = isHoveredOrFocused();
        theme.blit(graphics, stationType != null ? StationGuiSprites.button(stationType, active, highlighted)
                        : FreightGuiTheme.button(surface, active, highlighted),
                getX(), getY(), getWidth(), getHeight());
        renderString(graphics, theme.font(Minecraft.getInstance().font), theme.buttonColor(active));
    }

    @Override
    public void renderString(GuiGraphics graphics, Font font, int color) {
        FreightGuiTheme theme = theme();
        int labelHeight = theme.paper ? getHeight() - 2 : getHeight();
        AdaptiveButtons.renderLabel(graphics, font, theme.buttonLabel(getMessage(), active),
                getX(), getY(), getWidth(), labelHeight, color,
                surface == FreightGuiTheme.Surface.MANIFEST ? 1.0F : 0.85F, stationType != null);
    }

    static final class Builder {
        private final StationGuiType stationType;
        private final FreightGuiTheme.Surface surface;
        private final Component message;
        private final OnPress onPress;
        private int x;
        private int y;
        private int width = DEFAULT_WIDTH;
        private int height = DEFAULT_HEIGHT;

        private Builder(StationGuiType stationType, FreightGuiTheme.Surface surface, Component message, OnPress onPress) {
            this.stationType = stationType;
            this.surface = surface;
            this.message = Objects.requireNonNull(message, "message");
            this.onPress = Objects.requireNonNull(onPress, "onPress");
        }

        Builder bounds(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            return this;
        }

        StationArtButton build() {
            return new StationArtButton(x, y, width, height, message, onPress, stationType, surface);
        }
    }
}
