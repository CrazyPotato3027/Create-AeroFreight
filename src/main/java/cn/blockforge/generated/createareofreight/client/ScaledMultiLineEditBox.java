// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.client.ui.WidgetClipBounds;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.network.chat.Component;

/** 保留原版多行编辑行为，仅修正父界面缩放后的内容裁剪坐标。 */
public final class ScaledMultiLineEditBox extends MultiLineEditBox {
    private boolean characterCountVisible = true;
    private final cn.blockforge.generated.createareofreight.client.ui.ScrollbarDrag scrollbarDrag =
            new cn.blockforge.generated.createareofreight.client.ui.ScrollbarDrag();

    public void setCharacterCountVisible(boolean visible) {
        characterCountVisible = visible;
    }

    public ScaledMultiLineEditBox(Font font, int x, int y, int width, int height,
                                  Component placeholder, Component message) {
        super(font, x, y, width, height, placeholder, message);
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!visible) return;
        renderBackground(graphics);
        // 应先确定固定视口，再平移正文；否则滚动正文时裁剪框也会跟着移动。
        WidgetClipBounds clip = WidgetClipBounds.transformed(graphics.pose().last().pose(),
                getX() + 1, getY() + 1, getX() + getWidth() - 1, getY() + getHeight() - 1);
        graphics.enableScissor(clip.left(), clip.top(), clip.right(), clip.bottom());
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0.0D, -scrollAmount(), 0.0D);
            renderContents(graphics, mouseX, mouseY, partialTick);
        } finally {
            graphics.pose().popPose();
            graphics.disableScissor();
        }
        if (characterCountVisible) renderDecorations(graphics);
        else if (scrollbarVisible()) {
            int thumb = thumbHeight();
            int y = getY() + (int) ((getHeight() - thumb) * scrollAmount() / Math.max(1, getMaxScrollAmount()));
            graphics.blitSprite(net.minecraft.resources.ResourceLocation.withDefaultNamespace("widget/scroller"),
                    getX() + getWidth(), y, 8, thumb);
        }
    }

    private int thumbHeight() {
        return cn.blockforge.generated.createareofreight.client.ui.ScrollbarDrag.thumb(
                getHeight(), getHeight(), getInnerHeight() + 4, 32);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (visible && active && button == 0 && scrollbarVisible()
                && scrollbarDrag.begin(x, y, getX() + getWidth(), getY(), scrollbarWidth(), getHeight(),
                    thumbHeight(), (int) scrollAmount(), getMaxScrollAmount())) {
            setFocused(true);
            setScrollAmount(scrollbarDrag.position(y, getY(), getHeight(), thumbHeight(), getMaxScrollAmount()));
            return true;
        }
        return super.mouseClicked(x, y, button);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button == 0 && scrollbarDrag.dragging()) {
            setScrollAmount(scrollbarDrag.position(y, getY(), getHeight(), thumbHeight(), getMaxScrollAmount()));
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0 && scrollbarDrag.dragging()) { scrollbarDrag.release(); return true; }
        return super.mouseReleased(x, y, button);
    }
    @Override public boolean isMouseOver(double x, double y) {
        return super.isMouseOver(x, y) || visible && active && scrollbarVisible()
                && x >= getX() + getWidth() && x < getX() + getWidth() + scrollbarWidth()
                && y >= getY() && y < getY() + getHeight();
    }
}
