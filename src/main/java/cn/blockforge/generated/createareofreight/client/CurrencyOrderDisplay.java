// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.api.economy.OrderEconomy.IconKind;
import cn.blockforge.generated.createareofreight.application.order.OrderEconomyQuote;
import cn.blockforge.generated.createareofreight.application.order.OrderEconomyQuote.Line;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.text.NumberFormat;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

final class CurrencyOrderDisplay {
    static final int EXTRA_HEIGHT = 24;
    private static final int ICON = 9;

    private CurrencyOrderDisplay() {}

    static Component text(String key) {
        return Component.translatable("screen.create_aerofreight.economy." + key);
    }

    static List<Component> details(OrderEconomyQuote quote, boolean feesOnly, boolean accepted) {
        if (quote.unavailable()) return List.of(text("unavailable"));
        List<Component> lines = new ArrayList<>();
        if (!feesOnly) for (Line line : quote.rewards()) {
            MutableComponent entry = text(line.variable() ? "base" : "reward").copy().append(" ").append(label(line));
            if (line.expressMultiplier()) entry.append(" ").append(text("express"));
            if (line.integrityMultiplier()) entry.append(" ").append(text("integrity"));
            lines.add(entry);
        }
        for (Line line : quote.fees()) lines.add(text(accepted ? "paid" : "fee").copy().append(" ").append(label(line)));
        return lines;
    }

    static Component label(Line line) {
        NumberFormat format = NumberFormat.getNumberInstance(Minecraft.getInstance().getLocale());
        format.setMinimumFractionDigits(line.currency().decimals());
        format.setMaximumFractionDigits(line.currency().decimals());
        String amount = format.format(BigDecimal.valueOf(line.amount(), line.currency().decimals()));
        return Component.literal(amount + " ").append(line.currency().displayName());
    }

    static void draw(CursorPreservingContainerScreen<?> screen, GuiGraphics graphics, OrderEconomyQuote quote, int x, int y, int width, boolean accepted) {
        if (quote.unavailable()) {
            screen.drawOrderCardText(graphics, text("unavailable").getString(), x, y, width, 0xFFFF8A72, false);
            return;
        }
        int feeY = y + (quote.rewards().isEmpty() ? 0 : 11);
        row(screen, graphics, quote.rewards(), quote.rewards().stream().anyMatch(Line::variable) ? "base" : "reward",
                x, y, width, 0xFFFFD45C, details(quote, false, accepted));
        row(screen, graphics, quote.fees(), accepted ? "paid" : "fee", x, feeY, width, 0xFFFFD45C,
                details(quote, false, accepted));
    }

    private static void row(CursorPreservingContainerScreen<?> screen, GuiGraphics graphics, List<Line> lines,
                            String title, int x, int y, int width, int color, List<Component> details) {
        if (lines.isEmpty()) return;
        String name = text(title).getString();
        screen.drawOrderCardText(graphics, name, x, y, width, color, false);
        int right = x + width;
        int cursor = x + screen.currencyFont().width(name) + 5;
        for (int index = 0; index < lines.size(); index++) {
            Line line = lines.get(index);
            String label = label(line).getString();
            int tail = index < lines.size() - 1 ? screen.currencyFont().width(" +…") : 0;
            int iconWidth = iconAvailable(line) ? ICON + 2 : 0;
            if (right - cursor <= iconWidth + tail + 4) {
                if (right - cursor >= 5) screen.drawOrderCardText(graphics, "…", cursor, y, right - cursor, color, false);
                break;
            }
            if (iconWidth != 0) renderIcon(graphics, line, cursor, y);
            cursor += iconWidth;
            int available = right - cursor - tail;
            screen.drawOrderCardText(graphics, label, cursor, y, available, color, false);
            int textWidth = screen.currencyFont().width(label);
            cursor += Math.min(textWidth, available) + 4;
            if (textWidth > available) {
                if (tail != 0 && cursor < right) screen.drawOrderCardText(graphics, "…", cursor, y, right - cursor, color, false);
                break;
            }
        }
        screen.registerEconomyTooltip(x, y, width, details);
    }

    private static boolean iconAvailable(Line line) {
        var currency = line.currency();
        return switch (currency.iconKind()) {
            case NONE -> false;
            case TEXTURE -> Minecraft.getInstance().getResourceManager().getResource(currency.icon()).isPresent();
            case ITEM -> BuiltInRegistries.ITEM.containsKey(currency.icon());
        };
    }

    private static void renderIcon(GuiGraphics graphics, Line line, int x, int y) {
        var currency = line.currency();
        if (currency.iconKind() == IconKind.TEXTURE) {
            graphics.blit(currency.icon(), x, y - 1, 0, 0, ICON, ICON, ICON, ICON);
        } else {
            graphics.pose().pushPose();
            graphics.pose().translate(x, y - 1, 0);
            graphics.pose().scale(ICON / 16.0F, ICON / 16.0F, 1.0F);
            graphics.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(currency.icon())), 0, 0);
            graphics.pose().popPose();
        }
    }
}
