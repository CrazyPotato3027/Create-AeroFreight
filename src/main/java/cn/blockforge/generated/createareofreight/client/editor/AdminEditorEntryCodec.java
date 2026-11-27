// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.editor;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Encodes and decodes the compact configuration rows edited by the admin screen. */
public final class AdminEditorEntryCodec {
    public record SpecialReward(String pool, Map<String, String> values) {
    }

    private AdminEditorEntryCodec() {
    }

    public static Map<String, String> parseOrder(String raw) {
        Map<String, String> values = new LinkedHashMap<>();
        String[] parts = raw.split("\\|", -1);
        values.put("id", parts.length == 0 ? "" : parts[0].trim());
        values.put("cargo", "random");
        values.put("size", "random");
        values.put("type", "normal");
        values.put("reward_pool", "auto");
        values.put("chance", "1.0");
        values.put("templates", "");
        values.put("destination", "auto");
        values.put("min_distance", "");
        values.put("max_distance", "");
        values.put("payout", "0");
        values.put("route_time_seconds", "");
        values.put("general_rewards", "true");
        values.put("special_rewards", "true");
        values.put("experience_reward", "true");
        values.put("legacy_rewards", "");
        values.put("ticket_refresh_disabled", "false");
        values.put("lock_introduction", "false");
        values.put("locked_introduction_template", "");
        values.put("locked_introduction_content", "");
        for (int index = 1; index < parts.length; index++) {
            int separator = parts[index].indexOf('=');
            if (separator <= 0) continue;
            String key = parts[index].substring(0, separator).trim().toLowerCase(Locale.ROOT);
            String value = parts[index].substring(separator + 1).trim();
            switch (key) {
                case "cargotype" -> key = "cargo";
                case "ordertype" -> key = "type";
                case "rewardpool", "pool" -> key = "reward_pool";
                case "weight" -> key = "chance";
                case "template", "nbt", "cargotemplate" -> {
                    key = "templates";
                    if (!value.isBlank()) value += "@1";
                }
                case "nbts", "cargotemplates" -> key = "templates";
                case "dest" -> key = "destination";
                case "mindistance", "minimumdistance" -> {
                    key = "min_distance";
                    if ("auto".equalsIgnoreCase(value) || "自动".equals(value)) value = "";
                }
                case "maxdistance", "maximumdistance" -> {
                    key = "max_distance";
                    if ("auto".equalsIgnoreCase(value) || "自动".equals(value)) value = "";
                }
                case "experience", "xp" -> key = "payout";
                case "routetimeseconds" -> key = "route_time_seconds";
                case "generalrewards", "specialrewards", "experiencereward" -> {
                    key = switch (key) {
                        case "generalrewards" -> "general_rewards";
                        case "specialrewards" -> "special_rewards";
                        default -> "experience_reward";
                    };
                    value = switch (value.toLowerCase(Locale.ROOT)) {
                        case "false", "no", "0", "否" -> "false";
                        default -> "true";
                    };
                }
                case "ticketrefreshdisabled", "nonrefreshable", "unrefreshable" ->
                        key = "ticket_refresh_disabled";
                case "lockintroduction", "introductionlocked" -> key = "lock_introduction";
                case "introductiontemplate" -> key = "locked_introduction_template";
                case "introductioncontent", "introductionvariant" -> key = "locked_introduction_content";
                case "reward", "rewards" -> key = "legacy_rewards";
                default -> {
                }
            }
            if (values.containsKey(key)) values.put(key, value);
        }
        return values;
    }

    public static String serializeOrder(Map<String, String> values) {
        StringBuilder entry = new StringBuilder(value(values, "id", "new_order"));
        append(entry, "cargo", value(values, "cargo", "random"));
        String templates = value(values, "templates", "");
        if (templates.isBlank()) append(entry, "size", value(values, "size", "random"));
        else append(entry, "templates", templates);
        append(entry, "type", value(values, "type", "normal"));
        append(entry, "rewardPool", value(values, "reward_pool", "auto"));
        append(entry, "chance", value(values, "chance", "1.0"));
        append(entry, "destination", value(values, "destination", "auto"));
        append(entry, "mindistance", value(values, "min_distance", "auto"));
        append(entry, "maxdistance", value(values, "max_distance", "auto"));
        append(entry, "payout", value(values, "payout", "0"));
        String routeTime = value(values, "route_time_seconds", "");
        if (!routeTime.isBlank()) append(entry, "routeTimeSeconds", routeTime);
        if ("false".equals(value(values, "general_rewards", "true"))) append(entry, "generalRewards", "false");
        if ("false".equals(value(values, "special_rewards", "true"))) append(entry, "specialRewards", "false");
        if ("false".equals(value(values, "experience_reward", "true"))) append(entry, "experienceReward", "false");
        if (Boolean.parseBoolean(value(values, "ticket_refresh_disabled", "false"))) {
            append(entry, "ticketRefreshDisabled", "true");
        }
        if (Boolean.parseBoolean(value(values, "lock_introduction", "false"))) {
            append(entry, "lockIntroduction", "true");
            append(entry, "introductionTemplate", value(values, "locked_introduction_template", ""));
            append(entry, "introductionContent", value(values, "locked_introduction_content", ""));
        }
        String legacyRewards = value(values, "legacy_rewards", "");
        if (!legacyRewards.isBlank()) append(entry, "reward", legacyRewards);
        return entry.toString();
    }

    public static Map<String, String> parseWildStation(String raw) {
        Map<String, String> values = new LinkedHashMap<>();
        String[] parts = raw.split("\\|", -1);
        values.put("template_file", parts.length == 0 ? "" : parts[0].trim());
        values.put("enabled", "true");
        values.put("minimum_distance", "512");
        values.put("generation_chance", "1.0");
        for (int index = 1; index < parts.length; index++) {
            int separator = parts[index].indexOf('=');
            if (separator <= 0) continue;
            String key = parts[index].substring(0, separator).trim().toLowerCase(Locale.ROOT);
            String entryValue = parts[index].substring(separator + 1).trim();
            if (key.equals("enabled") || key.equals("enable")) values.put("enabled", entryValue);
            else if (key.equals("minimumdistance") || key.equals("mindistance") || key.equals("distance"))
                values.put("minimum_distance", entryValue);
            else if (key.equals("chance") || key.equals("probability")) values.put("generation_chance", entryValue);
            else if (key.equals("dimensions")) values.put("station_dimensions", entryValue);
            else if (key.equals("biomes")) values.put("station_biomes", entryValue);
        }
        return values;
    }

    public static String serializeWildStation(Map<String, String> values) {
        StringBuilder row = new StringBuilder(value(values, "template_file", "default.nbt")
                + "|enabled=" + value(values, "enabled", "true")
                + "|minimumDistance=" + value(values, "minimum_distance", "512")
                + "|chance=" + value(values, "generation_chance", "1.0"));
        String dimensions = value(values, "station_dimensions", "");
        String biomes = value(values, "station_biomes", "");
        if (!dimensions.isBlank()) append(row, "dimensions", dimensions);
        if (!biomes.isBlank()) append(row, "biomes", biomes);
        return row.toString();
    }

    public static String serializeCargoPlacement(Map<String, String> values) {
        String dimensions = value(values, "station_dimensions", "").trim();
        String biomes = value(values, "station_biomes", "").trim();
        if (dimensions.isEmpty() && biomes.isEmpty()) return "";
        StringBuilder row = new StringBuilder(value(values, "cargo_file", ""));
        if (!dimensions.isEmpty()) append(row, "dimensions", dimensions);
        if (!biomes.isEmpty()) append(row, "biomes", biomes);
        return row.toString();
    }

    public static Map<String, String> parseModifierRewardPool(String raw, String defaultRewardPoolFile) {
        Map<String, String> values = new LinkedHashMap<>();
        String[] parts = raw.split("\\|", -1);
        values.put("modifier_name", parts.length == 0 ? "" : parts[0].trim());
        values.put("modifier_score", "0");
        values.put("modifier_reward_pool_file", defaultRewardPoolFile);
        for (int index = 1; index < parts.length; index++) {
            int separator = parts[index].indexOf('=');
            if (separator <= 0) continue;
            String key = parts[index].substring(0, separator).trim().toLowerCase(Locale.ROOT);
            String entryValue = parts[index].substring(separator + 1).trim();
            if (key.equals("score")) values.put("modifier_score", entryValue);
            else if (key.equals("rewardpool") || key.equals("pool") || key.equals("file"))
                values.put("modifier_reward_pool_file", entryValue);
        }
        return values;
    }

    public static Map<String, String> parsePackingInput(String raw) {
        Map<String, String> values = new LinkedHashMap<>();
        int separator = raw.lastIndexOf('=');
        values.put("item", separator < 0 ? raw : raw.substring(0, separator).trim());
        values.put("score", separator < 0 ? "1" : raw.substring(separator + 1).trim());
        return values;
    }

    public static Map<String, String> parseGeneralReward(String raw) {
        Map<String, String> values = new LinkedHashMap<>();
        int separator = raw.indexOf('=');
        values.put("item", separator < 0 ? raw : raw.substring(0, separator).trim());
        String rules = separator < 0 ? "" : raw.substring(separator + 1);
        String[] sections = rules.split(";", -1);
        values.put("amount", sections.length == 0 || sections[0].isBlank() ? "1.0" : sections[0].trim());
        putRewardRules(values, sections);
        return values;
    }

    public static SpecialReward parseSpecialReward(String raw, String fallbackPool) {
        Map<String, String> values = new LinkedHashMap<>();
        int equals = raw.indexOf('=');
        String head = equals < 0 ? raw : raw.substring(0, equals).trim();
        int colon = head.indexOf(':');
        String pool = colon < 0 ? fallbackPool : head.substring(0, colon).trim();
        values.put("pool_name", pool);
        values.put("item", colon < 0 ? head : head.substring(colon + 1).trim());
        String[] sections = equals < 0 ? new String[0] : raw.substring(equals + 1).split(";", -1);
        String[] weights = sections.length == 0 ? new String[0] : sections[0].split(",", -1);
        values.put("chance", weights.length == 0 ? "1.0" : weights[0].trim());
        values.put("quantity", weights.length < 2 ? values.get("chance") : weights[1].trim());
        putRewardRules(values, sections);
        return new SpecialReward(pool, Map.copyOf(values));
    }

    public static String serializeModifierRewardPool(Map<String, String> values) {
        return value(values, "modifier_name", "new_modifier")
                + "|score=" + value(values, "modifier_score", "0")
                + "|rewardPool=" + value(values, "modifier_reward_pool_file", "missing.toml");
    }

    public static String serializePackingInput(Map<String, String> values) {
        return value(values, "item", "minecraft:air") + "=" + value(values, "score", "1");
    }

    public static String serializeGeneralReward(Map<String, String> values) {
        return value(values, "item", "minecraft:air") + "=" + value(values, "amount", "1.0")
                + rewardRuleSuffix(values, false);
    }

    public static String serializeSpecialReward(Map<String, String> values, String selectedPool) {
        return selectedPool + ":" + value(values, "item", "minecraft:air") + "="
                + value(values, "chance", "1.0") + "," + value(values, "quantity", "1.0")
                + rewardRuleSuffix(values, true);
    }

    private static void putRewardRules(Map<String, String> values, String[] sections) {
        values.put("guaranteed", "false");
        values.put("fixed_quantity", "false");
        values.put("fixed_count", "1");
        values.put("reward_preset", "");
        for (int index = 1; index < sections.length; index++) {
            String option = sections[index].trim();
            int separator = option.indexOf('=');
            String key = (separator < 0 ? option : option.substring(0, separator)).trim()
                    .toLowerCase(Locale.ROOT);
            String optionValue = separator < 0 ? "true" : option.substring(separator + 1).trim();
            if (key.equals("guaranteed") || key.equals("always")) {
                values.put("guaranteed", Boolean.toString(Boolean.parseBoolean(optionValue)));
            } else if (key.equals("fixed") || key.equals("fixedcount")) {
                values.put("fixed_quantity", "true");
                values.put("fixed_count", optionValue);
            } else if (key.equals("preset") || key.equals("componentpreset")) {
                values.put("reward_preset", optionValue);
            }
        }
    }

    private static String rewardRuleSuffix(Map<String, String> values, boolean supportsGuaranteed) {
        StringBuilder suffix = new StringBuilder();
        if (supportsGuaranteed && Boolean.parseBoolean(value(values, "guaranteed", "false"))) {
            suffix.append(";guaranteed=true");
        }
        if (Boolean.parseBoolean(value(values, "fixed_quantity", "false"))) {
            suffix.append(";fixed=").append(value(values, "fixed_count", "1"));
        }
        String preset = values.getOrDefault("reward_preset", "").trim();
        if (!preset.isEmpty()) suffix.append(";preset=").append(preset);
        return suffix.toString();
    }

    private static String value(Map<String, String> values, String key, String fallback) {
        String current = values.get(key);
        return current == null || current.isBlank() ? fallback : current.trim();
    }

    private static void append(StringBuilder target, String key, String value) {
        target.append('|').append(key).append('=').append(value.trim());
    }
}
