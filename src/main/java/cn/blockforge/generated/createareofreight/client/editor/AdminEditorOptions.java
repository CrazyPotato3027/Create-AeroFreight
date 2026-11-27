// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.editor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Pure collection helpers used by editor dropdowns and multi-value fields. */
public final class AdminEditorOptions {
    public static final List<String> INTRODUCTION_VARIABLES = List.of(
            "${commissioner}", "${faction}", "${cargo_description}", "${destination}",
            "${distance}", "${distance_tier}", "${delivery_priority}", "${scale_intro}",
            "${cargo_handling}", "${route_note}", "${deadline_note}");

    private AdminEditorOptions() {
    }

    public record RewardPresetOption(String id, String itemId, String name) {}

    /** Keep stable IDs as values; labels never participate in persistence or matching. */
    public static List<String> rewardPresetsForItem(String itemId, List<RewardPresetOption> presets) {
        String item = itemId.trim();
        if (!item.isBlank() && !item.contains(":")) item = "minecraft:" + item;
        List<String> result = new ArrayList<>();
        result.add("");
        for (RewardPresetOption preset : presets) if (preset.itemId().equals(item)) result.add(preset.id());
        return List.copyOf(result);
    }

    public static String rewardPresetName(String id, List<RewardPresetOption> presets) {
        for (RewardPresetOption preset : presets) if (preset.id().equals(id))
            return preset.name().isBlank() ? preset.id() : preset.name();
        return id;
    }

    public static String appendCsv(String current, String option) {
        if ("*".equals(option)) return "*";
        LinkedHashSet<String> values = new LinkedHashSet<>();
        for (String piece : current.split(",")) {
            String value = piece.trim();
            if (!value.isEmpty() && !"*".equals(value)) values.add(value);
        }
        values.add(option);
        return String.join(",", values);
    }

    public static String selectSearchableCsvOption(String current, String option, boolean completing) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        String committed = completing ? current.substring(0, current.lastIndexOf(',') + 1) : current;
        for (String part : committed.split(",")) {
            String value = part.trim();
            if (!value.isEmpty()) values.add(value);
        }
        if (completing || !values.remove(option)) values.add(option);
        return String.join(",", values);
    }

    public static String appendWeightedCargoTemplate(String current, String selectedFile) {
        String normalized = current.trim();
        if (containsWeightedCargoTemplate(normalized, selectedFile)) return normalized;
        return normalized.isBlank() ? selectedFile + "@1" : normalized + "," + selectedFile + "@1";
    }

    public static boolean containsWeightedCargoTemplate(String current, String selectedFile) {
        for (String piece : current.split(",")) {
            String candidate = piece.trim();
            int separator = candidate.lastIndexOf('@');
            String file = separator < 0 ? candidate : candidate.substring(0, separator).trim();
            if (file.equalsIgnoreCase(selectedFile)) return true;
        }
        return false;
    }

    public static List<String> introductionOrderTypes(List<String> configuredOrderTypes) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        values.add("*");
        values.add("normal");
        values.add("express");
        values.add("animal");
        for (String value : configuredOrderTypes)
            if (!"random".equalsIgnoreCase(value)) values.add(value);
        return List.copyOf(values);
    }

    public static List<String> introductionCargoTypes(List<String> normalOrders, List<String> specialOrders) {
        LinkedHashSet<String> values = new LinkedHashSet<>(List.of(
                "*", "农产", "畜产", "矿物", "建材", "下界", "末地", "机械", "熟食", "酒水", "稀有"));
        normalOrders.forEach(raw -> addOrderValue(values, raw, "cargo"));
        specialOrders.forEach(raw -> addOrderValue(values, raw, "cargo"));
        values.remove("random");
        values.remove("随机");
        return List.copyOf(values);
    }

    public static List<String> introductionCargoTemplates(List<String> cargoFiles) {
        List<String> values = new ArrayList<>(cargoFiles.size() + 1);
        values.add("*");
        values.addAll(cargoFiles);
        return List.copyOf(values);
    }

    public static List<String> rewardPoolNames(List<String> specialRewards) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String raw : specialRewards) {
            String pool = poolOf(raw);
            if (!pool.isBlank()) result.add(pool);
        }
        return List.copyOf(result);
    }

    public static String poolOf(String raw) {
        int equals = raw.indexOf('=');
        int colon = equals < 0 ? -1 : raw.substring(0, equals).indexOf(':');
        return colon <= 0 ? "" : raw.substring(0, colon).trim();
    }

    /** Extracts an item id before weights and optional reward-rule suffixes. */
    public static String rewardItemId(String raw) {
        int equals = raw.indexOf('=');
        String head = equals < 0 ? raw.trim() : raw.substring(0, equals).trim();
        int firstColon = head.indexOf(':');
        int secondColon = firstColon < 0 ? -1 : head.indexOf(':', firstColon + 1);
        return secondColon >= 0 ? head.substring(firstColon + 1).trim() : head;
    }

    /** Extracts the optional data-component preset from a reward rule suffix. */
    public static String rewardPresetId(String raw) {
        int equals = raw.indexOf('=');
        if (equals < 0) return "";
        String[] sections = raw.substring(equals + 1).split(";", -1);
        for (int index = 1; index < sections.length; index++) {
            int separator = sections[index].indexOf('=');
            if (separator <= 0) continue;
            String key = sections[index].substring(0, separator).trim();
            if (key.equalsIgnoreCase("preset") || key.equalsIgnoreCase("componentpreset"))
                return sections[index].substring(separator + 1).trim();
        }
        return "";
    }

    private static void addOrderValue(LinkedHashSet<String> target, String raw, String wantedKey) {
        for (String piece : raw.split("\\|")) {
            int separator = piece.indexOf('=');
            if (separator <= 0) continue;
            String key = piece.substring(0, separator).trim();
            if (key.equalsIgnoreCase(wantedKey)) target.add(piece.substring(separator + 1).trim());
        }
    }
}
