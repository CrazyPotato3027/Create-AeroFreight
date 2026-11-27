// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import static cn.blockforge.generated.createareofreight.LocalizedMessages.text;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/** 玩家配送站公告的长度和违禁词规则。 */
public final class PlayerStationAnnouncementConfig {
    public static final int ABSOLUTE_MAX_LENGTH = 300;
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue MAX_LENGTH;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> FORBIDDEN_WORDS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        MAX_LENGTH = builder.comment(
                        "玩家配送站公告允许输入的最大字符数。有效范围为 0 到 300，0 表示禁用公告发布与显示。",
                        "按 Unicode 字符计数；默认值 100。降低上限不会截断存档中的旧公告，但旧公告不会再附加到新订单。")
                .defineInRange("maxAnnouncementLength", 100, 0, ABSOLUTE_MAX_LENGTH);
        FORBIDDEN_WORDS = builder.comment(
                        "玩家配送站公告违禁词。Editor 中使用英文逗号分隔，这里保存为字符串数组。",
                        "公告发布前会进行全角/半角和英文大小写归一化，再进行连续文本包含检查。",
                        "示例：forbiddenWords = [\"违禁词一\", \"forbidden word\"]")
                .defineListAllowEmpty("forbiddenWords", List::of,
                        value -> value instanceof String text && validForbiddenWord(text));
        SPEC = builder.build();
    }

    private PlayerStationAnnouncementConfig() {
    }

    public static int maxLength() {
        return Math.max(0, Math.min(ABSOLUTE_MAX_LENGTH, MAX_LENGTH.get()));
    }

    public static List<String> forbiddenWords() {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String raw : FORBIDDEN_WORDS.get()) {
            String word = raw == null ? "" : raw.strip();
            if (!word.isEmpty()) result.add(word);
        }
        return List.copyOf(result);
    }

    public static Validation validate(String value) {
        String normalized = normalizeText(value);
        int maximum = maxLength();
        if (maximum == 0 && !normalized.isEmpty()) {
            return Validation.failure(normalized, text("message.create_aerofreight.validation.announcement_disabled", "服务器已禁用玩家配送站公告"));
        }
        int length = normalized.codePointCount(0, normalized.length());
        if (length > maximum) {
            return Validation.failure(normalized,
                    text("message.create_aerofreight.validation.announcement_length", "公告长度为 %s 个字，超过上限 %s 个字", length, maximum));
        }
        List<String> matches = matchingForbiddenWords(normalized);
        if (!matches.isEmpty()) {
            return Validation.failure(normalized, text("message.create_aerofreight.validation.announcement_forbidden", "公告包含违禁词：%s", String.join("、", matches)));
        }
        return Validation.success(normalized);
    }

    public static final int RADIO_MAX_LENGTH = 100;

    public static Validation validateRadio(String value) {
        String normalized = normalizeText(value);
        if (normalized.codePointCount(0, normalized.length()) > RADIO_MAX_LENGTH) {
            return Validation.failure(normalized, text("message.create_aerofreight.radio.length", "发信内容最多 %s 个字", RADIO_MAX_LENGTH));
        }
        List<String> matches = matchingForbiddenWords(normalized);
        if (!matches.isEmpty()) {
            return Validation.failure(normalized, text("message.create_aerofreight.radio.forbidden", "发信内容包含违禁词：%s", matches.getFirst()));
        }
        return Validation.success(normalized);
    }

    private static List<String> matchingForbiddenWords(String normalized) {
        String searchText = searchable(normalized);
        String spaced = searchText.replace('\n', ' ');
        String joined = searchText.replace("\n", "");
        List<String> matches = new ArrayList<>();
        for (String word : forbiddenWords()) {
            String needle = searchable(word);
            if (spaced.contains(needle) || joined.contains(needle)) matches.add(word);
        }
        return matches;
    }

    /** 订单生成时再次校验，确保热加载后的规则立即影响新订单。 */
    public static String publishableText(String value) {
        Validation validation = validate(value);
        return validation.success() ? validation.normalizedText() : "";
    }

    private static String normalizeText(String value) {
        if (value == null) return "";
        String source = value.replace("\r\n", "\n").replace('\r', '\n');
        StringBuilder result = new StringBuilder(Math.min(source.length(), ABSOLUTE_MAX_LENGTH));
        source.codePoints().forEach(codePoint -> {
            if (codePoint == '\n') {
                result.append('\n');
            } else if (codePoint == '\t') {
                result.append(' ');
            } else if (codePoint != '\u00A7' && !Character.isISOControl(codePoint)) {
                result.appendCodePoint(codePoint);
            }
        });
        return result.toString().isBlank() ? "" : result.toString();
    }

    private static String searchable(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }

    private static boolean validForbiddenWord(String text) {
        if (text == null) return false;
        String stripped = text.strip();
        return !stripped.isEmpty() && stripped.codePointCount(0, stripped.length()) <= 64
                && stripped.indexOf('\n') < 0 && stripped.indexOf('\r') < 0 && stripped.indexOf(',') < 0;
    }

    public record Validation(boolean success, String normalizedText, String message) {
        private static Validation success(String normalizedText) {
            return new Validation(true, normalizedText, "");
        }

        private static Validation failure(String normalizedText, String message) {
            return new Validation(false, normalizedText, message);
        }
    }
}
