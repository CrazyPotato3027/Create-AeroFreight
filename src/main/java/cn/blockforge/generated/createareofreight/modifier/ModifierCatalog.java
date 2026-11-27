// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.modifier;

import cn.blockforge.generated.createareofreight.api.modifier.ModifierCategory;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierDefinition;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.ModifierOrderConfig;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 词条注册表。业务代码只依赖分类和值；新增词条不需要修改票券、菜单或存档格式。
 */
public final class ModifierCatalog {
    private static final Map<String, ModifierDefinition> BY_ID = new LinkedHashMap<>();
    private static final Map<ModifierCategory, String> DEFAULTS = new EnumMap<>(ModifierCategory.class);

    static {
        register("dimension/diameter_compact", ModifierCategory.DIAMETER, -6, "1", false);
        register("dimension/diameter_wide", ModifierCategory.DIAMETER, 12, "3", false);
        register("dimension/diameter_superwide", ModifierCategory.DIAMETER, 30, "5", false);

        register("dimension/length_short", ModifierCategory.LENGTH, -6, "1", false);
        register("dimension/length_long", ModifierCategory.LENGTH, 6, "5", false);
        register("dimension/length_extended", ModifierCategory.LENGTH, 15, "11", false);

        register("physics/friction_slippery", ModifierCategory.FRICTION, 15, "slippery", false);
        register("physics/friction_grippy", ModifierCategory.FRICTION, -6, "grippy", false);
        register("physics/friction_sticky", ModifierCategory.FRICTION, -10, "sticky", false);

        register("physics/mass_extreme_light", ModifierCategory.MASS, -15, "extreme_light", false);
        register("physics/mass_ultralight", ModifierCategory.MASS, -10, "ultralight", false);
        register("physics/mass_light", ModifierCategory.MASS, -5, "light", false);
        register("physics/mass_heavy", ModifierCategory.MASS, 10, "heavy", false);
        register("physics/mass_ultraheavy", ModifierCategory.MASS, 20, "ultraheavy", false);

        register("physics/elastic_bouncy", ModifierCategory.ELASTICITY, 15, "bouncy", false);

        register("physics/strength_fragile", ModifierCategory.STRENGTH, 20, "fragile", false);

        register("order/express", ModifierCategory.ORDER_TYPE, 8, "express", false);
        register("order/long_haul", ModifierCategory.ORDER_TYPE, 12, "long_haul", false);
        register("order/ultra_long_haul", ModifierCategory.ORDER_TYPE, 20, "ultra_long_haul", false);

        register("deadline/x030", ModifierCategory.DEADLINE, 25, "0.3", false);
        register("deadline/x050", ModifierCategory.DEADLINE, 15, "0.5", false);
        register("deadline/x150", ModifierCategory.DEADLINE, -8, "1.5", false);
        register("deadline/x200", ModifierCategory.DEADLINE, -12, "2.0", false);

        // 混乱奖励是特殊算法，不对应 rewards 文件；其余奖励池词条由 ModifierOrderConfig 动态提供。
        register("reward/chaos", ModifierCategory.REWARD_POOL, 5, "chaos", false);
    }

    private ModifierCatalog() {}

    public static synchronized void register(ModifierDefinition definition, boolean defaultForCategory) {
        if (BY_ID.containsKey(definition.id())) {
            throw new IllegalArgumentException("词条 ID 重复: " + definition.id());
        }
        if (defaultForCategory) {
            if (definition.category() == ModifierCategory.CUSTOM) {
                throw new IllegalArgumentException("Custom modifiers must be selected explicitly: " + definition.id());
            }
            if (DEFAULTS.putIfAbsent(definition.category(), definition.id()) != null) {
                throw new IllegalArgumentException("词条分类默认值重复: " + definition.category());
            }
        }
        BY_ID.put(definition.id(), definition);
    }

    private static void register(String path, ModifierCategory category, int score, String value,
                                 boolean defaultForCategory) {
        String id = GeneratedMod.MOD_ID + ":" + path;
        String translationPath = path.replace('/', '.');
        register(new ModifierDefinition(id, category,
                "modifier." + GeneratedMod.MOD_ID + "." + translationPath + ".name",
                "modifier." + GeneratedMod.MOD_ID + "." + translationPath + ".effect",
                score, value), defaultForCategory);
    }

    public static List<ModifierDefinition> definitions() {
        return List.copyOf(currentDefinitions().values());
    }

    public static ModifierDefinition find(String id) {
        return currentDefinitions().get(id);
    }

    public static String defaultId(ModifierCategory category) {
        return DEFAULTS.get(category);
    }

    /** 清理未知和互斥词条，保留每个互斥位置最后一次选择。 */
    public static List<String> normalize(List<String> selected) {
        return selectedDefinitions(selected, currentDefinitions()).stream().map(ModifierDefinition::id).toList();
    }

    public static List<ModifierDefinition> selectedDefinitions(List<String> selected, List<ModifierDefinition> definitions) {
        return selectedDefinitions(selected, indexDefinitions(definitions));
    }

    static Map<String, ModifierDefinition> indexDefinitions(List<ModifierDefinition> definitions) {
        Map<String, ModifierDefinition> byId = new LinkedHashMap<>();
        for (ModifierDefinition definition : definitions) byId.put(definition.id(), definition);
        return byId;
    }

    static List<ModifierDefinition> selectedDefinitions(List<String> selected, Map<String, ModifierDefinition> definitions) {
        if (selected == null || selected.isEmpty()) return List.of();
        Map<Object, ModifierDefinition> choices = new LinkedHashMap<>();
        for (String id : selected) {
            ModifierDefinition definition = definitions.get(id);
            if (definition != null) choices.put(selectionSlot(definition), definition);
        }
        return definitions.values().stream()
                .filter(definition -> definition.equals(choices.get(selectionSlot(definition))))
                .toList();
    }

    // Built-in slots use their enum, exclusive groups use a ResourceLocation, and independent slots use their string ID.
    static Object selectionSlot(ModifierDefinition definition) {
        if (definition.category() != ModifierCategory.CUSTOM) return definition.category();
        return definition.exclusiveGroup() == null ? definition.id() : definition.exclusiveGroup();
    }

    private static synchronized Map<String, ModifierDefinition> currentDefinitions() {
        Map<String, ModifierDefinition> definitions = new LinkedHashMap<>(BY_ID);
        for (ModifierOrderConfig.RewardPoolModifier configured : ModifierOrderConfig.rewardPoolModifiers()) {
            String poolId = ModifierOrderConfig.rewardPoolId(configured.rewardPoolFile());
            if (poolId == null || poolId.isBlank()) continue;
            String path = knownRewardPath(poolId);
            String id = GeneratedMod.MOD_ID + ":reward/" + (path == null ? customRewardPath(configured.rewardPoolFile()) : path);
            String defaultName = defaultRewardName(poolId);
            boolean standardName = defaultName != null && defaultName.equals(configured.name());
            String name = standardName
                    ? "modifier." + GeneratedMod.MOD_ID + ".reward." + path + ".name"
                    : "literal:" + configured.name();
            String effect = standardName
                    ? "modifier." + GeneratedMod.MOD_ID + ".reward." + path + ".effect"
                    : "literal:" + configured.name() + "（" + poolId + "）";
            definitions.put(id, new ModifierDefinition(id, ModifierCategory.REWARD_POOL,
                    name, effect, configured.score(), poolId));
        }
        return definitions;
    }

    private static String knownRewardPath(String poolId) {
        return switch (poolId) {
            case "农产" -> "agriculture";
            case "畜产" -> "livestock";
            case "矿物" -> "minerals";
            case "建材" -> "building";
            case "下界" -> "nether";
            case "末地" -> "end";
            case "机械" -> "machinery";
            case "熟食" -> "cooked_food";
            case "酒水" -> "drinks";
            case "稀有", "rare" -> "rare";
            default -> null;
        };
    }

    private static String defaultRewardName(String poolId) {
        return switch (poolId) {
            case "农产" -> "农产";
            case "畜产" -> "畜产";
            case "矿物" -> "矿物";
            case "建材" -> "建材";
            case "下界" -> "下界";
            case "末地" -> "末地";
            case "机械" -> "机械";
            case "熟食" -> "熟食";
            case "酒水" -> "酒水";
            case "稀有", "rare" -> "稀有";
            default -> null;
        };
    }

    private static String customRewardPath(String fileName) {
        return "custom_" + UUID.nameUUIDFromBytes(fileName.toLowerCase(java.util.Locale.ROOT)
                .getBytes(StandardCharsets.UTF_8)).toString().replace("-", "").substring(0, 12);
    }
}

