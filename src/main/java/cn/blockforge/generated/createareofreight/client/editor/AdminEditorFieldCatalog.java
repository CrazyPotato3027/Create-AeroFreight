// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.editor;

import java.util.List;

/** Defines each editor page's form without tying the schema to widget creation. */
public final class AdminEditorFieldCatalog {
    public enum Page {
        GLOBAL_PARAMETERS,
        ROUTE_SETTINGS,
        ANNOUNCEMENTS,
        WILD_STATIONS,
        CARGO_FILES,
        ORDER_MACHINE,
        PACKING_MACHINE,
        INTRODUCTION_TEMPLATES,
        INTRODUCTION_TEXTS,
        INTRODUCTION_VARIABLES,
        INTRODUCTION_COMMISSIONERS,
        INTRODUCTION_FACTIONS,
        MODIFIER_GENERAL,
        MODIFIER_REWARD_POOLS,
        POOL_WEIGHTS,
        GENERAL_REWARDS,
        SPECIAL_REWARDS,
        ORDERS,
        SPECIAL_ORDERS,
        ROUTE_ORDERS
    }

    public record FieldDef(String key, String label) {
    }

    private AdminEditorFieldCatalog() {
    }

    public static List<FieldDef> fields(Page page) {
        return switch (page) {
            case GLOBAL_PARAMETERS -> List.of(
                    field("normal_min_distance"), field("normal_max_distance"),
                    field("repeat_destination_chance"), field("max_order_lifetime"),
                    field("max_player_stations"), field("max_active_orders"));
            case ROUTE_SETTINGS -> List.of(field("max_routes_per_player"),
                    field("route_min_leg_distance"), field("route_max_leg_distance"), field("route_max_total_distance"),
                    field("max_route_orders_per_direction"));
            case ANNOUNCEMENTS -> List.of(
                    field("announcement_max_length"), field("announcement_forbidden_words"));
            case WILD_STATIONS -> List.of(
                    field("template_file"), field("enabled"), field("minimum_distance"),
                    field("generation_chance"), field("station_dimensions"), field("station_biomes"));
            case CARGO_FILES -> List.of(field("cargo_file"), field("cargo_size"),
                    field("station_dimensions"), field("station_biomes"));
            case ORDER_MACHINE -> List.of(field("normal_ticket_cost"), field("special_ticket_cost"));
            case PACKING_MACHINE -> List.of(
                    field("packing_target_score"), field("item_preview"),
                    field("item", "item_jei"), field("score", "input_score"));
            case INTRODUCTION_TEMPLATES -> List.of(
                    field("introduction_id"), field("introduction_name"), field("introduction_layout"),
                    field("introduction_accent"), field("introduction_secondary"),
                    field("introduction_enabled"), field("introduction_order_types"),
                    field("introduction_cargo_types"), field("introduction_cargo_templates"),
                    field("introduction_weight"));
            case INTRODUCTION_TEXTS -> List.of(
                    field("variant_id"), field("variant_title"), field("variant_signature"),
                    field("variant_commissioners"), field("variant_order_types"),
                    field("variant_cargo_types"), field("variant_cargo_templates"),
                    field("variant_sizes"), field("variant_min_distance"),
                    field("variant_max_distance"), field("variant_weight"), field("variant_body"));
            case INTRODUCTION_VARIABLES -> List.of(field("variable_value"));
            case INTRODUCTION_COMMISSIONERS -> List.of(
                    field("commissioner_id"), field("commissioner_name"),
                    field("commissioner_weight"), field("commissioner_avatar"));
            case INTRODUCTION_FACTIONS -> List.of(
                    field("faction_id"), field("faction_name"),
                    field("faction_weight"), field("faction_commissioners"));
            case MODIFIER_GENERAL -> List.of(
                    field("long_haul_min_distance"), field("long_haul_max_distance"),
                    field("dedicated_line_min_distance"), field("dedicated_line_max_distance"),
                    field("max_collision_breaks"));
            case MODIFIER_REWARD_POOLS -> List.of(
                    field("modifier_name"), field("modifier_score"), field("modifier_reward_pool_file"));
            case POOL_WEIGHTS -> List.of(field("weight_pool_id"), field("pool_weight"));
            case GENERAL_REWARDS -> List.of(
                    field("item_preview"), field("item", "item_jei"), field("reward_preset"), field("amount"),
                    field("fixed_quantity"), field("fixed_count"));
            case SPECIAL_REWARDS -> List.of(
                    field("pool_name", "pool"), field("item_preview"), field("item", "item_jei"),
                    field("reward_preset"), field("guaranteed"), field("chance", "chance_weight"), field("fixed_quantity"),
                    field("fixed_count"), field("quantity", "quantity_weight"));
            case ORDERS -> List.of(
                    field("id"), field("cargo"), field("size"), field("type"),
                    field("general_rewards"), field("special_rewards"), field("reward_pool"),
                    field("chance"), field("templates"), field("lock_introduction"),
                    field("locked_introduction_template"), field("locked_introduction_content"), field("destination"),
                    field("min_distance"), field("max_distance"), field("experience_reward"), field("payout"));
            case SPECIAL_ORDERS -> List.of(
                    field("id"), field("cargo"), field("size"), field("type"),
                    field("general_rewards"), field("special_rewards"), field("reward_pool"),
                    field("chance"), field("ticket_refresh_disabled"), field("templates"),
                    field("lock_introduction"), field("locked_introduction_template"),
                    field("locked_introduction_content"), field("destination"),
                    field("min_distance"), field("max_distance"), field("experience_reward"), field("payout"));
            case ROUTE_ORDERS -> List.of(
                    field("id"), field("cargo"), field("size"), field("type"),
                    field("general_rewards"), field("special_rewards"), field("reward_pool"), field("chance"), field("templates"),
                    field("lock_introduction"), field("locked_introduction_template"), field("locked_introduction_content"),
                    field("min_distance"), field("max_distance"), field("route_time_seconds"),
                    field("experience_reward"), field("payout"));
        };
    }

    private static FieldDef field(String key) {
        return field(key, key);
    }

    private static FieldDef field(String key, String translationSuffix) {
        return new FieldDef(key, "screen.create_aerofreight.admin_editor.field." + translationSuffix);
    }
}
