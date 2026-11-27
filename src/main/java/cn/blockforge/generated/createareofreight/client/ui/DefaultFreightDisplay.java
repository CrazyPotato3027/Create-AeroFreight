// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ui;

import cn.blockforge.generated.createareofreight.BuiltinFreightNames;
import cn.blockforge.generated.createareofreight.OrderIntroduction;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;

/** Literal custom names are never interpreted as keys or replaced with translated identifiers. */
public final class DefaultFreightDisplay {
    private record CachedIntroduction(OrderIntroduction source, Language language, String locale, OrderIntroduction display) { }
    private static CachedIntroduction cachedIntroduction;
    private DefaultFreightDisplay() { }

    public static String cargo(String identifier) {
        return BuiltinFreightNames.cargoComponent(identifier).getString();
    }

    public static String pool(String identifier) {
        return BuiltinFreightNames.poolComponent(identifier).getString();
    }

    public static String option(String identifier) {
        String name = pool(identifier);
        return name.equals(identifier) ? identifier : name + " [" + identifier + "]";
    }

    public static OrderIntroduction introduction(OrderIntroduction introduction) {
        OrderIntroduction snapshot = introduction == null ? OrderIntroduction.EMPTY : introduction;
        Language language = Language.getInstance();
        // Only schema-4 orders without a recipe use the previously frozen English snapshot.
        String locale = snapshot.builtinTranslation().isEmpty()
                ? Minecraft.getInstance().getLanguageManager().getSelected() : "";
        // Header, wrapping and every visible body line share one immutable display view.
        CachedIntroduction cached = cachedIntroduction;
        if (cached == null || cached.source() != snapshot || cached.language() != language || !cached.locale().equals(locale)) {
            OrderIntroduction display = snapshot.builtinTranslation().isEmpty()
                    ? (locale.startsWith("en_") ? snapshot.englishView() : snapshot)
                    : snapshot.builtinTranslation().display(snapshot, key -> language.has(key) ? language.getOrDefault(key) : null);
            cached = new CachedIntroduction(snapshot, language, locale, display);
            cachedIntroduction = cached;
        }
        return cached.display();
    }
}
