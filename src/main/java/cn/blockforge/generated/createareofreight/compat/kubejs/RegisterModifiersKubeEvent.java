// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.kubejs;

import cn.blockforge.generated.createareofreight.api.CreateAeroFreightApi;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierCategory;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierDefinition;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** 启动脚本可用的词条注册入口。 */
public final class RegisterModifiersKubeEvent implements KubeEvent {
    public void register(String id, String category, String nameKey, String effectKey,
                         int score, String value) {
        register(id, category, nameKey, effectKey, score, value, false);
    }

    public void register(String id, String category, String nameKey, String effectKey,
                         int score, String value, boolean defaultForCategory) {
        register(id, category, nameKey, effectKey, score, value, defaultForCategory, null);
    }

    public void register(String id, String category, String nameKey, String effectKey,
                         int score, String value, boolean defaultForCategory, @Nullable String exclusiveGroup) {
        String normalized = category.trim().replace('-', '_').toUpperCase(Locale.ROOT);
        ModifierCategory parsed = ModifierCategory.valueOf(normalized);
        if (exclusiveGroup != null && exclusiveGroup.indexOf(':') <= 0) {
            throw new IllegalArgumentException("Use a namespaced custom modifier group ID: " + exclusiveGroup);
        }
        ResourceLocation group = exclusiveGroup == null ? null : ResourceLocation.parse(exclusiveGroup);
        CreateAeroFreightApi.registerModifier(
                new ModifierDefinition(id, parsed, nameKey, effectKey, score, value, group),
                defaultForCategory);
    }
}
