// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.order;

import cn.blockforge.generated.createareofreight.api.order.OrderIntroductionVariable;
import cn.blockforge.generated.createareofreight.api.order.OrderIntroductionVariableContext;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/** Resolves template text without interpreting placeholders inside callback results or order data. */
public final class OrderIntroductionVariables {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([a-z0-9_.-]+(?::[a-z0-9/._-]+)?)\\}");
    private static final int MAX_VALUE_LENGTH = 1_024;
    // The saved fields impose tighter bounds after trimming.
    private static final int MAX_EXPANDED_LENGTH = 8_192;
    private static final Map<String, Registration> VARIABLES = new ConcurrentHashMap<>();

    private final Map<String, String> builtins;
    private final Set<String> literalKeys;
    private final OrderIntroductionVariableContext context;
    private final Map<String, String> resolved = new HashMap<>();

    public OrderIntroductionVariables(Map<String, String> builtins, Set<String> literalKeys,
                                      OrderIntroductionVariableContext context) {
        this.builtins = builtins;
        this.literalKeys = literalKeys;
        this.context = context;
    }

    public static void register(ResourceLocation id, OrderIntroductionVariable provider) {
        String key = Objects.requireNonNull(id, "id").toString();
        if (VARIABLES.putIfAbsent(key, new Registration(Objects.requireNonNull(provider, "provider"))) != null) {
            throw new IllegalArgumentException("Duplicate order introduction variable " + key);
        }
    }

    public String render(String text) {
        if (text == null) return "";
        if (!text.contains("${")) return text;
        StringBuilder result = new StringBuilder(text.length());
        renderInto(text, result, 4);
        return result.toString();
    }

    private void renderInto(String text, StringBuilder result, int depth) {
        var matcher = PLACEHOLDER.matcher(text);
        int end = 0;
        while (result.length() < MAX_EXPANDED_LENGTH && matcher.find()) {
            append(result, text, end, matcher.start());
            if (result.length() == MAX_EXPANDED_LENGTH) return;
            String key = matcher.group(1);
            String value = builtins.get(key);
            if (value != null && depth > 1 && !literalKeys.contains(key)) {
                renderInto(value, result, depth - 1);
            } else {
                if (value == null) value = customValue(key);
                if (value != null) append(result, value, 0, value.length());
                else append(result, text, matcher.start(), matcher.end());
            }
            end = matcher.end();
        }
        append(result, text, end, text.length());
    }

    private String customValue(String key) {
        if (context == null || key.indexOf(':') == -1) return null;
        // Use containsKey so a missing or failed result is also cached for this introduction.
        if (!resolved.containsKey(key)) {
            Registration registration = VARIABLES.get(key);
            resolved.put(key, registration == null ? null : registration.resolve(key, context));
        }
        return resolved.get(key);
    }

    private static void append(StringBuilder result, String text, int start, int end) {
        result.append(text, start, start + Math.min(end - start, MAX_EXPANDED_LENGTH - result.length()));
    }

    private record Registration(OrderIntroductionVariable provider, AtomicBoolean warned) {
        Registration(OrderIntroductionVariable provider) {
            this(provider, new AtomicBoolean());
        }

        String resolve(String key, OrderIntroductionVariableContext context) {
            try {
                String value = provider.resolve(context);
                if (value != null && value.length() > MAX_VALUE_LENGTH) {
                    throw new IllegalArgumentException("Variable value exceeds " + MAX_VALUE_LENGTH + " characters");
                }
                return value;
            } catch (RuntimeException exception) {
                if (warned.compareAndSet(false, true)) {
                    LOGGER.warn("Failed to evaluate order introduction variable {}", key, exception);
                }
                return null;
            }
        }
    }
}
