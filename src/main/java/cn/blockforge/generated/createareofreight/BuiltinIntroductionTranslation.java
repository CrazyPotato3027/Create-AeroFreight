// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Server-approved default text recipe. The complete original text remains the authoritative snapshot. */
public record BuiltinIntroductionTranslation(int variant, Map<String, String> literals,
                                              Map<String, String> variableKeys, String sourceHash) {
    public static final String PREFIX = "introduction.create_aerofreight.";
    public static final BuiltinIntroductionTranslation EMPTY = new BuiltinIntroductionTranslation(0, Map.of(), Map.of(), "");
    private static final int MAX_VARIABLES = 32;
    private static final int MAX_VALUE = 1024;
    private static final Set<String> TEMPLATES = Set.of("client_profile", "freight_telegram", "faction_contract",
            "travel_journal", "mission_briefing", "animal_transport");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^{}]+)}");

    public BuiltinIntroductionTranslation {
        literals = literals == null ? Map.of() : Map.copyOf(literals);
        variableKeys = variableKeys == null ? Map.of() : Map.copyOf(variableKeys);
        sourceHash = sourceHash == null ? "" : sourceHash;
        if (variant < 1 || variant > 4 || !sourceHash.matches("[0-9a-f]{64}")
                || !validMap(literals, MAX_VALUE) || !validMap(variableKeys, 192)
                || !literals.keySet().containsAll(variableKeys.keySet())) {
            variant = 0;
            literals = Map.of();
            variableKeys = Map.of();
            sourceHash = "";
        }
    }

    public static BuiltinIntroductionTranslation of(OrderIntroduction source, int variant,
                                                    Map<String, String> literals, Map<String, String> variableKeys) {
        return new BuiltinIntroductionTranslation(variant, literals, variableKeys, fingerprint(source));
    }

    public boolean isEmpty() { return variant == 0; }

    /** No config or global locale access: the client supplies its current resource-pack language lookup. */
    public OrderIntroduction display(OrderIntroduction source, Function<String, String> translations) {
        if (isEmpty() || !TEMPLATES.contains(source.templateId()) || !sourceHash.equals(fingerprint(source))) return source;
        String prefix = PREFIX + source.templateId();
        // Older animal orders keep their original localized text with the same template ID.
        String textPrefix = "animal_transport".equals(source.templateId()) && "steve".equals(source.commissionerId())
                ? prefix + ".steve" : prefix;
        Map<String, String> resolved = new HashMap<>();
        String name = translated(prefix + ".name", source.templateDisplayName(), translations, resolved, 128);
        String title = translated(textPrefix + ".title", source.title(), translations, resolved, 256);
        String body = translated(textPrefix + ".body." + variant, source.body(), translations, resolved, 4096);
        String commissioner = variable("commissioner", translations, resolved, Set.of());
        String faction = variable("faction", translations, resolved, Set.of());
        String signature = translated(textPrefix + ".signature", source.signature(), translations, resolved, 256);
        return new OrderIntroduction(OrderIntroduction.CURRENT_SCHEMA, source.templateId(), name, source.layout(),
                title, body, source.commissionerId(), bounded(commissioner, source.commissionerName(), 128),
                source.factionId(), bounded(faction, source.factionName(), 128), signature, source.avatar(),
                source.accentColor(), source.secondaryColor(), source.destinationStationName(), source.destinationStationAnnouncement());
    }

    private String translated(String key, String fallback, Function<String, String> translations,
                              Map<String, String> resolved, int maximum) {
        String pattern = translations.apply(key);
        if (pattern == null) return fallback;
        return bounded(expand(pattern, translations, resolved, Set.of()), fallback, maximum);
    }

    private String variable(String name, Function<String, String> translations, Map<String, String> resolved,
                            Set<String> visiting) {
        if (resolved.containsKey(name)) return resolved.get(name);
        if (!literals.containsKey(name) || visiting.contains(name) || visiting.size() >= MAX_VARIABLES) return null;
        String key = variableKeys.get(name);
        String pattern = key == null ? null : translations.apply(key);
        // Literal runtime values (including player station names) are never parsed as translation templates.
        if (pattern == null) return literals.get(name);
        var next = new java.util.HashSet<>(visiting);
        next.add(name);
        String value = expand(pattern, translations, resolved, next);
        if (value != null) resolved.put(name, value);
        return value;
    }

    private String expand(String pattern, Function<String, String> translations, Map<String, String> resolved,
                          Set<String> visiting) {
        if (pattern.length() > 4096) return null;
        var matcher = PLACEHOLDER.matcher(pattern);
        StringBuilder result = new StringBuilder();
        int end = 0;
        while (matcher.find()) {
            result.append(pattern, end, matcher.start());
            String value = variable(matcher.group(1), translations, resolved, visiting);
            if (value == null || result.length() + value.length() > 4096) return null;
            result.append(value);
            end = matcher.end();
        }
        result.append(pattern, end, pattern.length());
        return result.length() > 4096 ? null : result.toString();
    }

    private static String bounded(String value, String fallback, int maximum) {
        return value == null || value.length() > maximum ? fallback : value;
    }

    private static boolean validMap(Map<String, String> values, int maximum) {
        return values.size() <= MAX_VARIABLES && values.entrySet().stream().allMatch(entry ->
                entry.getKey().matches("[a-z0-9_]{1,64}") && entry.getValue().length() <= maximum);
    }

    private static String fingerprint(OrderIntroduction source) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String text : new String[]{source.templateId(), source.templateDisplayName(), source.title(), source.body(),
                    source.commissionerId(), source.commissionerName(), source.factionId(), source.factionName(), source.signature()}) {
                byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
                digest.update(ByteBuffer.allocate(4).putInt(bytes.length).array());
                digest.update(bytes);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeBoolean(!isEmpty());
        if (isEmpty()) return;
        buffer.writeVarInt(variant);
        buffer.writeUtf(sourceHash, 64);
        writeMap(buffer, literals);
        writeMap(buffer, variableKeys);
    }

    public static BuiltinIntroductionTranslation read(FriendlyByteBuf buffer) {
        if (!buffer.readBoolean()) return EMPTY;
        int variant = buffer.readVarInt();
        String hash = buffer.readUtf(64);
        return new BuiltinIntroductionTranslation(variant, readMap(buffer), readMap(buffer), hash);
    }

    private static void writeMap(FriendlyByteBuf buffer, Map<String, String> values) {
        buffer.writeVarInt(values.size());
        values.forEach((key, value) -> { buffer.writeUtf(key, 64); buffer.writeUtf(value, MAX_VALUE); });
    }

    private static Map<String, String> readMap(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_VARIABLES) throw new IllegalArgumentException("Too many introduction translation variables");
        Map<String, String> values = new LinkedHashMap<>();
        for (int index = 0; index < count; index++) values.put(buffer.readUtf(64), buffer.readUtf(MAX_VALUE));
        return values;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Version", 1);
        tag.putInt("Variant", variant);
        tag.putString("SourceHash", sourceHash);
        tag.put("Literals", saveMap(literals));
        tag.put("VariableKeys", saveMap(variableKeys));
        return tag;
    }

    public static BuiltinIntroductionTranslation load(CompoundTag tag) {
        if (tag.getInt("Version") != 1) return EMPTY;
        return new BuiltinIntroductionTranslation(tag.getInt("Variant"), loadMap(tag.getCompound("Literals")),
                loadMap(tag.getCompound("VariableKeys")), tag.getString("SourceHash"));
    }

    private static CompoundTag saveMap(Map<String, String> values) {
        CompoundTag tag = new CompoundTag();
        values.forEach(tag::putString);
        return tag;
    }

    private static Map<String, String> loadMap(CompoundTag tag) {
        if (tag.size() > MAX_VARIABLES) return Map.of();
        Map<String, String> values = new LinkedHashMap<>();
        for (String key : tag.getAllKeys()) values.put(key, tag.getString(key));
        return values;
    }
}
