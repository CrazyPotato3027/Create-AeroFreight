// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import java.util.Map;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Display metadata only. Chinese identifiers remain the persistent/configuration/API values. */
public final class BuiltinFreightNames {
    public record Name(String key, String english) { }
    private static final Map<String, Name> NAMES = Map.ofEntries(
            Map.entry("农产", new Name("produce", "Produce")),
            Map.entry("畜产", new Name("animal_products", "Animal Products")),
            Map.entry("矿物", new Name("minerals", "Minerals")),
            Map.entry("建材", new Name("building_materials", "Building Materials")),
            Map.entry("下界", new Name("nether", "Nether Supplies")),
            Map.entry("末地", new Name("end", "End Supplies")),
            Map.entry("机械", new Name("machinery", "Machinery")),
            Map.entry("熟食", new Name("prepared_food", "Prepared Food")),
            Map.entry("酒水", new Name("beverages", "Beverages")),
            Map.entry("稀有", new Name("valuables", "Valuables")));

    private BuiltinFreightNames() { }

    public static Name find(String identifier) { return NAMES.get(identifier); }

    public static Component orderTypeComponent(String type) {
        String key = switch (type.strip().toLowerCase(Locale.ROOT)) {
            case "普通", "normal", "regular" -> "normal";
            case "快递", "express" -> "express";
            case "长途", "long_haul" -> "long_haul";
            case "超距", "ultra_long_haul" -> "ultra_long_haul";
            default -> "";
        };
        return key.isEmpty() ? Component.literal(type)
                : Component.translatable("screen.create_aerofreight.order_type." + key);
    }

    public static Component stationComponent(String name) {
        return "野外配送站".equals(name)
                ? Component.translatable("screen.create_aerofreight.wild_station_name") : Component.literal(name);
    }

    /** Explicit metadata keeps player names literal, even when they resemble generated names. */
    public static Component platformComponent(String name, boolean defaultName) {
        if (defaultName && name.matches("平台[1-9][0-9]*"))
            return Component.translatable("screen.create_aerofreight.platform_default_name", name.substring(2));
        if (defaultName && name.matches("编组 [1-9][0-9]*"))
            return Component.translatable("screen.create_aerofreight.platform_default_group", name.substring(3));
        return Component.literal(name);
    }
    public static Component cargoComponent(String identifier) {
        Name name = find(identifier);
        if (name != null) return Component.translatable("freight.create_aerofreight.category." + name.key());
        if ("随机".equals(identifier) || "random".equalsIgnoreCase(identifier))
            return Component.translatable("screen.create_aerofreight.custom_ticket.random");
        return Component.literal(identifier);
    }

    public static Component poolComponent(String identifier) {
        if ("random".equalsIgnoreCase(identifier)) return Component.translatable("screen.create_aerofreight.admin_editor.random_pool");
        if ("default".equals(identifier)) return Component.translatable("freight.create_aerofreight.pool.default");
        if ("auto".equalsIgnoreCase(identifier) || "自动".equals(identifier))
            return Component.translatable("screen.create_aerofreight.custom_ticket.auto_destination");
        return cargoComponent(identifier);
    }
    public static String english(String identifier) {
        Name name = find(identifier);
        return name == null ? identifier : name.english();
    }
}
