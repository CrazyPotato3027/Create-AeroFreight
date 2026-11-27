// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ui;

import net.minecraft.network.chat.Component;
import cn.blockforge.generated.createareofreight.BuiltinFreightNames;

import java.util.Locale;

/** Localize built-in types for display without changing saved values or configuration keys. */
public final class OrderTypeDisplay {
    private OrderTypeDisplay() { }

    /** Color only the type label; the order number and station badges retain their own colors. */
    public static Component component(String type) {
        int color = switch (type.strip().toLowerCase(Locale.ROOT)) {
            case "普通", "normal" -> 0xFFFFFF;
            case "快递", "express" -> 0x9ED8A6;
            default -> 0xF2D39B;
        };
        return BuiltinFreightNames.orderTypeComponent(type).copy().withStyle(style -> style.withColor(color));
    }

    public static String text(String type) {
        return BuiltinFreightNames.orderTypeComponent(type).getString();
    }
}
