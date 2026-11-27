// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ui;

import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Button labels must share the screen's transform, including their clipping rectangle. */
public final class AdaptiveButtons {
    private AdaptiveButtons() { }

    public static Button.Builder builder(Component message, Button.OnPress action) {
        return new Button.Builder(message, action) {
            @Override
            public Button build() {
                return build(AdaptiveButton::new);
            }
        };
    }

    public static void renderLabel(GuiGraphics graphics, Font font, Component message,
                                   int x, int y, int width, int height, int color, float minimumScale) {
        renderLabel(graphics, font, message, x, y, width, height, color, minimumScale, false);
    }

    public static void renderLabel(GuiGraphics graphics, Font font, Component message,
                                   int x, int y, int width, int height, int color, float minimumScale,
                                   boolean alignToPixels) {
        int textWidth = font.width(message);
        if (textWidth == 0) return;
        int available = Math.max(1, width - 6);
        float scale = Math.min(1.0F, Math.max(minimumScale, (float) available / textWidth));
        float renderedWidth = textWidth * scale;
        float textX = x + Math.round((width - renderedWidth) / 2.0F);
        float textY = y + Math.round((height - font.lineHeight * scale) / 2.0F);
        boolean scrolling = renderedWidth > available;
        if (scrolling) {
            double overflow = renderedWidth - available;
            double seconds = Util.getMillis() / 1000.0;
            double period = Math.max(overflow * 0.5, 3.0);
            double phase = Math.sin(Math.PI / 2 * Math.cos(Math.PI * 2 * seconds / period)) / 2 + 0.5;
            textX = x + 3 - (int) (phase * overflow);
            // GuiGraphics.enableScissor does not apply the current pose itself.
            WidgetClipBounds clip = WidgetClipBounds.transformed(graphics.pose().last().pose(),
                    x + 3, y, x + width - 3, y + height);
            graphics.enableScissor(clip.left(), clip.top(), clip.right(), clip.bottom());
        }
        graphics.pose().pushPose();
        if (alignToPixels) GuiPixelAlignment.translate(graphics, textX, textY);
        else graphics.pose().translate(textX, textY, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, message, 0, 0, color, false);
        graphics.pose().popPose();
        if (scrolling) graphics.disableScissor();
    }

    /** A field label has its own column; long translations can use two lines within a row. */
    public static void renderFieldLabel(GuiGraphics graphics, Font font, Component message,
                                        int x, int y, int width, int height, int color) {
        var lines = font.split(message, width);
        if (lines.size() * font.lineHeight <= height) {
            int lineY = y + (height - lines.size() * font.lineHeight) / 2;
            for (var line : lines) {
                graphics.drawString(font, line, x, lineY, color, false);
                lineY += font.lineHeight;
            }
        } else {
            float scale = Math.min(1.0F, (float) width / Math.max(1, font.width(message)));
            graphics.pose().pushPose();
            graphics.pose().translate(x, y + (height - font.lineHeight * scale) / 2, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, message, 0, 0, color, false);
            graphics.pose().popPose();
        }
    }

    private static final class AdaptiveButton extends Button {
        private AdaptiveButton(Button.Builder builder) { super(builder); }

        @Override
        public void renderString(GuiGraphics graphics, Font font, int color) {
            renderLabel(graphics, font, getMessage(), getX(), getY(), getWidth(), getHeight(), color, 0.85F);
        }
    }
}
