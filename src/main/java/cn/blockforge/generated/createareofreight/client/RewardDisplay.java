// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 订单卡片中的原版物品图标和堆叠数量绘制。 */
public final class RewardDisplay {
    private RewardDisplay() {
    }

    public static List<RewardIcon> draw(GuiGraphics graphics, Font font, int x, int y,
                                        List<ItemStack> rewardSnapshot, int maxWidth) {
        return drawRow(graphics, font, x, y, rewardSnapshot, rewardSnapshot.size(), maxWidth).icons();
    }

    public static Row drawRow(GuiGraphics graphics, Font font, int x, int y,
                               List<ItemStack> rewardSnapshot, int total, int maxWidth) {
        return drawRow(graphics, font, x, y, rewardSnapshot, total, maxWidth, true);
    }

    public static Row drawRow(GuiGraphics graphics, Font font, int x, int y,
                               List<ItemStack> rewardSnapshot, int total, int maxWidth, boolean textShadow) {
        return drawRow(graphics, font, x, y, rewardSnapshot, total, maxWidth, textShadow, FreightGuiTheme.LEGACY);
    }

    static Row drawRow(GuiGraphics graphics, Font font, int x, int y, List<ItemStack> rewardSnapshot,
                       int total, int maxWidth, boolean textShadow, FreightGuiTheme theme) {
        if (total == 0 && rewardSnapshot.isEmpty()) return new Row(List.of(), x, y, 0, 0);
        Component label = Component.translatable("screen.create_aerofreight.expected_reward");
        String more = "+" + Math.max(0, total);
        var layout = cn.blockforge.generated.createareofreight.client.ui.RewardPreviewLayout.inline(
                maxWidth, font.width(label), font.width(more) + 7, rewardSnapshot.size(), total);
        theme.draw(graphics, font, font.plainSubstrByWidth(label.getString(), layout.labelWidth()), x, y + 4, 0xFFFFD45C, textShadow);
        int cursor = x + layout.labelWidth() + 4;
        int capacity = layout.icons();
        int moreWidth = layout.buttonWidth();
        boolean overflow = moreWidth > 0;
        List<RewardIcon> icons = new ArrayList<>(rewardSnapshot.size());
        for (ItemStack stack : rewardSnapshot) {
            if (icons.size() >= capacity) break;
            graphics.renderItem(stack, cursor, y);
            graphics.renderItemDecorations(font, stack, cursor, y);
            icons.add(new RewardIcon(stack, cursor, y));
            cursor += 19;
        }
        int hidden = Math.max(0, total - icons.size());
        int moreX = x + maxWidth - moreWidth;
        if (overflow) {
            theme.panel(graphics, FreightGuiTheme.PANEL, moreX, y, moreWidth, 16, 0xFF445762, 0xFFB9D6D0);
            theme.draw(graphics, font, font.plainSubstrByWidth("+" + hidden, Math.max(0, moreWidth - 6)),
                    moreX + 3, y + 4, 0xFFFFD45C, textShadow);
        }
        return new Row(List.copyOf(icons), moreX, y, moreWidth, hidden);
    }

    public record Row(List<RewardIcon> icons, int moreX, int y, int moreWidth, int hidden) {}

    /** 在订单卡片的奖励图标上绘制与物品栏一致的原版物品提示框。 */
    public static boolean renderTooltipIfHovered(GuiGraphics graphics, Font font, int mouseX, int mouseY,
                                                 List<RewardIcon> icons) {
        for (RewardIcon icon : icons) {
            if (mouseX >= icon.x() && mouseX < icon.x() + 16
                    && mouseY >= icon.y() && mouseY < icon.y() + 16) {
                graphics.renderTooltip(font, icon.stack(), mouseX, mouseY);
                return true;
            }
        }
        return false;
    }

    public record RewardIcon(ItemStack stack, int x, int y) {
    }
}
