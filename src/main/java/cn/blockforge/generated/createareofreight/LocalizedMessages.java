// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.Arrays;
import java.util.Base64;
import java.util.regex.Pattern;

/** Carries translatable components through existing string-valued diagnostic APIs, without resolving a locale. */
public final class LocalizedMessages {
    private static final Pattern TOKEN = Pattern.compile("\\[\\[caf:([A-Za-z0-9_-]+)]]");
    private static final int MAX_ENCODED_LENGTH = 262_144;

    private LocalizedMessages() { }

    public static String text(String key, String fallback, Object... arguments) {
        Object[] translated = Arrays.stream(arguments)
                .map(argument -> {
                    if (argument instanceof Component || argument instanceof Number || argument instanceof Boolean) return argument;
                    String value = String.valueOf(argument);
                    return value.contains("[[caf:") ? component(value) : value;
                })
                .toArray();
        return encode(Component.translatableWithFallback(key, fallback, translated));
    }

    public static String encode(Component message) {
        String json = ComponentSerialization.CODEC.encodeStart(JsonOps.INSTANCE, message).getOrThrow().toString();
        return "[[caf:" + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(json.getBytes(StandardCharsets.UTF_8)) + "]]";
    }

    public static boolean hasKey(String message, String key) {
        return component(message).getContents() instanceof TranslatableContents contents && contents.getKey().equals(key);
    }

    public static String detail(Throwable failure) {
        return failure instanceof EncodedFailure encoded ? encoded.encodedMessage() : failure.getMessage();
    }

    public static IllegalArgumentException failure(String message) { return failure(message, null); }
    public static IllegalArgumentException failure(String message, Throwable cause) {
        return new ArgumentFailure(message, cause);
    }
    public static IllegalStateException stateFailure(String message) { return stateFailure(message, null); }
    public static IllegalStateException stateFailure(String message, Throwable cause) {
        return new StateFailure(message, cause);
    }
    public static IOException ioFailure(String message) { return ioFailure(message, null); }
    public static IOException ioFailure(String message, Throwable cause) { return new IoFailure(message, cause); }

    private interface EncodedFailure { String encodedMessage(); }
    private static final class ArgumentFailure extends IllegalArgumentException implements EncodedFailure {
        private final String encoded;
        private ArgumentFailure(String encoded, Throwable cause) {
            super(component(encoded).getString(), cause);
            this.encoded = encoded;
        }
        @Override public String encodedMessage() { return encoded; }
    }
    private static final class StateFailure extends IllegalStateException implements EncodedFailure {
        private final String encoded;
        private StateFailure(String encoded, Throwable cause) {
            super(component(encoded).getString(), cause);
            this.encoded = encoded;
        }
        @Override public String encodedMessage() { return encoded; }
    }
    private static final class IoFailure extends IOException implements EncodedFailure {
        private final String encoded;
        private IoFailure(String encoded, Throwable cause) {
            super(component(encoded).getString(), cause);
            this.encoded = encoded;
        }
        @Override public String encodedMessage() { return encoded; }
    }

    /** Unknown/third-party text and literal prefixes remain intact; malformed tokens never break an error screen. */
    public static MutableComponent component(String text) {
        if (text == null || text.isEmpty()) return Component.empty();
        if (text.length() > MAX_ENCODED_LENGTH || !text.contains("[[caf:")) return Component.literal(text);
        var matcher = TOKEN.matcher(text);
        MutableComponent result = Component.empty();
        int previous = 0;
        while (matcher.find()) {
            result.append(Component.literal(text.substring(previous, matcher.start())));
            try {
                String json = new String(Base64.getUrlDecoder().decode(matcher.group(1)), StandardCharsets.UTF_8);
                if (!(json.startsWith("{") || json.startsWith("\"") || json.startsWith("[")))
                    throw new IllegalArgumentException("Invalid encoded message JSON");
                Component decoded = ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
                if (matcher.start() == 0 && matcher.end() == text.length()) return decoded.copy();
                result.append(decoded);
            } catch (RuntimeException exception) {
                result.append(Component.literal(matcher.group()));
            }
            previous = matcher.end();
        }
        return result.append(Component.literal(text.substring(previous)));
    }
}
