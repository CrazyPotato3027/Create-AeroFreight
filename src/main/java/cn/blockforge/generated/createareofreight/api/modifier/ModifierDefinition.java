// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.modifier;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/** 可注册的单条词条定义。value 是稳定存档值，显示文本始终使用翻译键。 */
public record ModifierDefinition(String id, ModifierCategory category, String nameKey,
                                 String effectKey, int score, String value, @Nullable ResourceLocation exclusiveGroup) {
    private static final String LITERAL_PREFIX = "literal:";
    public ModifierDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(nameKey, "nameKey");
        Objects.requireNonNull(effectKey, "effectKey");
        Objects.requireNonNull(value, "value");
        if (id.isBlank() || value.isBlank()) throw new IllegalArgumentException("词条 ID 与值不能为空");
        if (category == ModifierCategory.CUSTOM) {
            ResourceLocation parsed = ResourceLocation.tryParse(id);
            if (parsed == null || !parsed.toString().equals(id) || parsed.getPath().isEmpty() || id.length() > 128) {
                throw new IllegalArgumentException("Invalid custom modifier ID: " + id);
            }
        }
        if (exclusiveGroup != null && (category != ModifierCategory.CUSTOM
                || exclusiveGroup.getPath().isEmpty() || exclusiveGroup.toString().length() > 128)) {
            throw new IllegalArgumentException("Invalid custom modifier group: " + exclusiveGroup);
        }
    }

    public ModifierDefinition(String id, ModifierCategory category, String nameKey,
                              String effectKey, int score, String value) {
        this(id, category, nameKey, effectKey, score, value, null);
    }

    public static MutableComponent display(String translationKeyOrLiteral) {
        return translationKeyOrLiteral.startsWith(LITERAL_PREFIX)
                ? Component.literal(translationKeyOrLiteral.substring(LITERAL_PREFIX.length()))
                : Component.translatable(translationKeyOrLiteral);
    }
}

