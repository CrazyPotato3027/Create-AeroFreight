// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

import java.util.function.BiFunction;
import java.util.function.IntUnaryOperator;
import java.util.function.ToIntFunction;

/** Shares the title budget and badge spacing across both station order screens. */
public final class OrderTitleBadges {
    private static final int GAP = 4;
    public static final int RETURN_COLOR = 0xFFFFAAAA;

    private OrderTitleBadges() {}

    public static void draw(GuiGraphics graphics, Font font, String title, int x, int y,
                            int availableWidth, boolean friendOrder, boolean returnOrder) {
        draw(graphics, font, Component.literal(title), x, y, availableWidth, friendOrder, returnOrder);
    }

    public static void draw(GuiGraphics graphics, Font font, Component title, int x, int y,
                            int availableWidth, boolean friendOrder, boolean returnOrder) {
        draw(graphics, font, title, x, y, availableWidth, friendOrder, returnOrder, IntUnaryOperator.identity(), true);
    }

    public static void draw(GuiGraphics graphics, Font font, Component title, int x, int y,
                            int availableWidth, boolean friendOrder, boolean returnOrder,
                            IntUnaryOperator ink, boolean shadow) {
        String returnLabel = returnLabel();
        String friendLabel = friendLabel();
        Layout layout = layout(title.getString(), availableWidth, friendOrder, returnOrder, friendLabel, returnLabel,
                font::width, font::plainSubstrByWidth);
        var visibleTitle = font.substrByWidth(title, font.width(layout.title()));
        drawAligned(graphics, font, Language.getInstance().getVisualOrder(visibleTitle), x, y, ink.applyAsInt(0xFFF2D39B), shadow);
        if (layout.friendX() >= 0) drawAligned(graphics, font, Component.literal(friendLabel).getVisualOrderText(),
                x + layout.friendX(), y, ink.applyAsInt(0xFF55FF55), shadow);
        if (layout.returnX() >= 0) drawAligned(graphics, font, Component.literal(returnLabel).getVisualOrderText(),
                x + layout.returnX(), y, ink.applyAsInt(RETURN_COLOR), shadow);
    }

    private static void drawAligned(GuiGraphics graphics, Font font, net.minecraft.util.FormattedCharSequence text,
                                    int x, int y, int color, boolean shadow) {
        graphics.pose().pushPose();
        GuiPixelAlignment.translate(graphics, x, y);
        graphics.drawString(font, text, 0, 0, color, shadow);
        graphics.pose().popPose();
    }

    private static String returnLabel() {
        return Component.translatableWithFallback("screen.create_aerofreight.order_badge.return", "返").getString();
    }

    private static String friendLabel() {
        return Component.translatableWithFallback("screen.create_aerofreight.order_badge.friend", "友").getString();
    }

    /** Uses the current font's metrics, including resource-pack fonts, before truncating the title. */
    public static Layout layout(String title, int availableWidth, boolean friendOrder, boolean returnOrder,
                                ToIntFunction<String> width, BiFunction<String, Integer, String> truncate) {
        return layout(title, availableWidth, friendOrder, returnOrder, returnLabel(), width, truncate);
    }

    public static Layout layout(String title, int availableWidth, boolean friendOrder, boolean returnOrder,
                                String returnLabel, ToIntFunction<String> width,
                                BiFunction<String, Integer, String> truncate) {
        return layout(title, availableWidth, friendOrder, returnOrder, friendLabel(), returnLabel, width, truncate);
    }

    public static Layout layout(String title, int availableWidth, boolean friendOrder, boolean returnOrder,
                                String friendLabel, String returnLabel, ToIntFunction<String> width,
                                BiFunction<String, Integer, String> truncate) {
        int badgeWidth = (friendOrder ? GAP + width.applyAsInt(friendLabel) : 0)
                + (returnOrder ? GAP + width.applyAsInt(returnLabel) : 0);
        String visibleTitle = truncate.apply(title, Math.max(0, availableWidth - badgeWidth));
        int badgeX = width.applyAsInt(visibleTitle) + GAP;
        int friendX = friendOrder ? badgeX : -1;
        if (friendOrder) badgeX += GAP + width.applyAsInt(friendLabel);
        return new Layout(visibleTitle, friendX, returnOrder ? badgeX : -1);
    }

    public record Layout(String title, int friendX, int returnX) {}
}
