// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 装货机配置；文件为 config/CreateAeroFreight/machines/create_aerofreight-packing-machine-common.toml。 */
public final class PackingMachineConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue TARGET_SCORE;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> INPUT_VALUES;
    private static final Map<ResourceLocation, Integer> DEFAULT_VALUES = new LinkedHashMap<>();
    private static final List<String> LEGACY_DEFAULT_INPUT_VALUES = List.of(
            "minecraft:wheat=1", "minecraft:carrot=1", "minecraft:potato=1",
            "minecraft:iron_ingot=4", "minecraft:copper_ingot=3", "minecraft:gold_ingot=8",
            "minecraft:diamond=32", "minecraft:oak_planks=2", "minecraft:cobblestone=1");
    private static volatile List<? extends String> cachedEntries;
    private static volatile Map<ResourceLocation, Integer> cachedInputValues = Map.of();

    static {
        DEFAULT_VALUES.put(ResourceLocation.withDefaultNamespace("wheat"), 1);
        DEFAULT_VALUES.put(ResourceLocation.withDefaultNamespace("carrot"), 1);
        DEFAULT_VALUES.put(ResourceLocation.withDefaultNamespace("potato"), 1);
        DEFAULT_VALUES.put(ResourceLocation.withDefaultNamespace("iron_ingot"), 4);
        DEFAULT_VALUES.put(ResourceLocation.withDefaultNamespace("copper_ingot"), 3);
        DEFAULT_VALUES.put(ResourceLocation.withDefaultNamespace("gold_ingot"), 8);
        DEFAULT_VALUES.put(ResourceLocation.withDefaultNamespace("diamond"), 32);
    }

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        TARGET_SCORE = builder.comment(
                        "达到该分数后输出一个打包的货物并将分数归零。",
                        "示例：targetScore = 64；若某原料分值为 4，连续输入 16 个即可完成一次打包。",
                        "修改目标分数不会按比例修改下方原料分值；两项需要根据期望消耗量配合设置。")
                .defineInRange("targetScore", 64, 1, Integer.MAX_VALUE);
        INPUT_VALUES = builder.comment(
                        "可输入物品及分值，格式：namespace:item=分值；分值必须是大于 0 的整数。",
                        "示例：inputValues = [\"minecraft:wheat=1\", \"minecraft:iron_ingot=4\", \"create:zinc_ingot=3\"]。",
                        "当 targetScore 为 64 时，上例分别需要 64 个小麦、16 个铁锭或 22 个锌锭才能达到或超过目标。",
                        "列表中没有登记的物品不能作为装货机原料；填写其他模组物品时必须使用完整注册 ID。")
                .defineListAllowEmpty("inputValues", PackingMachineConfig::defaultInputValues,
                        value -> value instanceof String text && parseEntry(text) != null);
        SPEC = builder.build();
    }

    private PackingMachineConfig() {
    }

    public static Map<ResourceLocation, Integer> inputValues() {
        List<? extends String> entries = INPUT_VALUES.get();
        if (LEGACY_DEFAULT_INPUT_VALUES.equals(entries)) {
            // 只迁移旧版本原封不动的完整默认列表；玩家删改或新增过的配置保持不变。
            List<String> migrated = defaultInputValues();
            INPUT_VALUES.set(migrated);
            INPUT_VALUES.save();
            entries = migrated;
        }
        List<? extends String> snapshot = cachedEntries;
        if (snapshot == entries) {
            return cachedInputValues;
        }
        synchronized (PackingMachineConfig.class) {
            snapshot = cachedEntries;
            if (snapshot == entries) {
                return cachedInputValues;
            }
            Map<ResourceLocation, Integer> parsedValues = new LinkedHashMap<>();
            for (String entry : entries) {
                Map.Entry<ResourceLocation, Integer> parsed = parseEntry(entry);
                if (parsed != null) parsedValues.put(parsed.getKey(), parsed.getValue());
            }
            // ConfigValue 在配置重载后会提供新的列表实例；平时按引用命中，查询保持常数开销。
            cachedEntries = entries;
            cachedInputValues = Map.copyOf(parsedValues);
            return cachedInputValues;
        }
    }

    private static List<String> defaultInputValues() {
        return DEFAULT_VALUES.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .toList();
    }

    private static Map.Entry<ResourceLocation, Integer> parseEntry(String text) {
        if (text == null) return null;
        int separator = text.lastIndexOf('=');
        if (separator <= 0 || separator >= text.length() - 1) return null;
        try {
            ResourceLocation id = ResourceLocation.parse(text.substring(0, separator).trim());
            int value = Integer.parseInt(text.substring(separator + 1).trim());
            return value > 0 ? Map.entry(id, value) : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    public static int scoreFor(net.minecraft.world.item.ItemStack stack) {
        ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return inputValues().getOrDefault(id, 0);
    }
}
