// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.modifier;

import cn.blockforge.generated.createareofreight.api.modifier.ModifierCategory;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierDefinition;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 词条券及订单使用的稳定快照；格式仅保存稳定 ID，未知 ID 会在读取时安全忽略。 */
public record ModifierOrderSnapshot(List<String> selectedIds, boolean confirmed) {
    private static final String VERSION = "v1";
    public static final int MAX_ENCODED_LENGTH = 4096;

    public ModifierOrderSnapshot {
        selectedIds = ModifierCatalog.normalize(selectedIds);
    }

    public static ModifierOrderSnapshot empty() {
        return new ModifierOrderSnapshot(List.of(), false);
    }

    public ModifierOrderSnapshot toggle(String id) {
        ModifierOrderSnapshot candidate = withToggledModifier(id);
        return candidate != this && candidate.isValidCombination() ? candidate : this;
    }

    public ModifierOrderSnapshot confirm() {
        return isValidCombination() ? new ModifierOrderSnapshot(selectedIds, true) : this;
    }

    /** 易碎外壳需要足够尺寸；时限词条只允许和快递订单组合。 */
    public boolean isValidCombination() {
        if (encode().length() > MAX_ENCODED_LENGTH) return false;
        Attributes attributes = attributes();
        boolean fragileCompatible = !"fragile".equals(attributes.strength())
                || (attributes.width() >= 3 && attributes.length() >= 3);
        boolean deadlineCompatible = selected(ModifierCategory.DEADLINE) == null || attributes.express();
        return fragileCompatible && deadlineCompatible;
    }

    public boolean canToggle(String id) {
        ModifierOrderSnapshot candidate = withToggledModifier(id);
        return candidate != this && candidate.isValidCombination();
    }

    private ModifierOrderSnapshot withToggledModifier(String id) {
        ModifierDefinition target = ModifierCatalog.find(id);
        if (target == null || confirmed) return this;
        List<String> changed = new ArrayList<>(selectedIds);
        if (!changed.remove(id)) changed.add(id);
        return new ModifierOrderSnapshot(changed, false);
    }

    public Attributes attributes() {
        Map<ModifierCategory, String> defaults = new EnumMap<>(ModifierCategory.class);
        for (ModifierCategory category : ModifierCategory.values()) {
            String id = ModifierCatalog.defaultId(category);
            if (id != null) defaults.put(category, id);
        }
        return resolveAttributes(selectedIds, ModifierCatalog.definitions(), defaults);
    }

    /** 使用指定目录解析显示属性，客户端不得通过本地配置重新解释服务端词条。 */
    public static Attributes resolveAttributes(List<String> selectedIds, List<ModifierDefinition> definitions,
                                               Map<ModifierCategory, String> defaults) {
        Map<String, ModifierDefinition> byId = ModifierCatalog.indexDefinitions(definitions);
        Map<ModifierCategory, ModifierDefinition> values = new EnumMap<>(ModifierCategory.class);
        List<ModifierDefinition> selected = ModifierCatalog.selectedDefinitions(selectedIds, byId);
        for (ModifierDefinition definition : selected) {
            if (definition.category() != ModifierCategory.CUSTOM) values.put(definition.category(), definition);
        }
        for (ModifierCategory category : ModifierCategory.values()) {
            ModifierDefinition definition = byId.get(defaults.get(category));
            if (definition != null) values.putIfAbsent(category, definition);
        }
        long totalScore = selected.stream().mapToLong(ModifierDefinition::score).sum();
        int score = (int) Math.clamp(totalScore, Integer.MIN_VALUE, Integer.MAX_VALUE);
        int diameter = integer(value(values, ModifierCategory.DIAMETER, "2"), 2);
        int length = integer(value(values, ModifierCategory.LENGTH, "3"), 3);
        double deadline = decimal(value(values, ModifierCategory.DEADLINE, "1.0"), 1.0D);
        int rewardScale = (int) Math.clamp(100L + totalScore, 10, 300);
        return new Attributes(diameter, diameter, length,
                value(values, ModifierCategory.FRICTION, "standard"), value(values, ModifierCategory.MASS, "standard"),
                value(values, ModifierCategory.ELASTICITY, "standard"),
                value(values, ModifierCategory.STRENGTH, "standard"), value(values, ModifierCategory.ORDER_TYPE, "normal"),
                deadline, value(values, ModifierCategory.REWARD_POOL, "default"), score, rewardScale,
                "d" + diameter + "_l" + length + ".nbt");
    }

    private ModifierDefinition selected(ModifierCategory category) {
        for (String id : selectedIds) {
            ModifierDefinition definition = ModifierCatalog.find(id);
            if (definition != null && definition.category() == category) return definition;
        }
        return null;
    }

    private static String value(Map<ModifierCategory, ModifierDefinition> values,
                                ModifierCategory category, String fallback) {
        ModifierDefinition definition = values.get(category);
        return definition == null ? fallback : definition.value();
    }

    public String encode() {
        return VERSION + "|" + (confirmed ? "1" : "0") + "|" + String.join(",", selectedIds);
    }

    public static ModifierOrderSnapshot decode(String encoded) {
        if (encoded == null || encoded.isBlank()) return empty();
        String[] fields = encoded.split("\\|", -1);
        if (fields.length != 3 || !VERSION.equals(fields[0])) return empty();
        List<String> ids = fields[2].isBlank() ? List.of() : List.of(fields[2].split(","));
        return new ModifierOrderSnapshot(ids, "1".equals(fields[1]));
    }

    private static int integer(String value, int fallback) {
        try { return Integer.parseInt(value); } catch (RuntimeException ignored) { return fallback; }
    }

    private static double decimal(String value, double fallback) {
        try {
            double parsed = Double.parseDouble(value);
            return Double.isFinite(parsed) ? parsed : fallback;
        } catch (RuntimeException ignored) { return fallback; }
    }

    public record Attributes(int width, int height, int length, String friction, String mass,
                             String elasticity, String strength, String orderType, double deadlineMultiplier,
                             String rewardPool, int score, int rewardScalePercent, String templateName) {
        public boolean express() { return "express".equals(orderType); }
        public boolean longHaul() { return "long_haul".equals(orderType); }
        public boolean dedicatedLine() { return "ultra_long_haul".equals(orderType); }
        public String displayOrderType() {
            return switch (orderType.toLowerCase(Locale.ROOT)) {
                case "express" -> "快递";
                case "long_haul" -> "长途";
                case "ultra_long_haul" -> "超距";
                default -> "普通";
            };
        }
    }
}

