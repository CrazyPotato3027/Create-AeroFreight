// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.editor;

import java.util.List;

/** Immutable tab definitions for the editor's primary and secondary navigation rows. */
public final class AdminEditorTabs {
    public record Tab(String id, String translationKey, int x, int width) {
    }

    private static final String PREFIX = "screen.create_aerofreight.admin_editor.";

    private AdminEditorTabs() {
    }

    public static List<Tab> primary() {
        return List.of(
                tab("ORDERS", "orders", 12, 44),
                tab("REWARDS", "rewards", 58, 44),
                tab("MODIFIER_ORDERS", "modifier_orders", 104, 44),
                tab("GLOBAL", "global_settings", 150, 44),
                tab("INTRODUCTIONS", "introductions", 196, 44));
    }

    public static List<Tab> globalPages() {
        return List.of(
                tab("PARAMETERS", "global_parameters", AdminEditorLayout.FORM_X, 43),
                tab("ROUTE_SETTINGS", "route_settings", AdminEditorLayout.FORM_X, 134),
                tab("ANNOUNCEMENTS", "announcement_management", AdminEditorLayout.FORM_X + 46, 40),
                tab("WILD_STATIONS", "wild_station_files", AdminEditorLayout.FORM_X + 89, 60),
                tab("CARGO_FILES", "cargo_files", AdminEditorLayout.FORM_X + 152, 51),
                tab("ORDER_MACHINE", "order_machine", AdminEditorLayout.FORM_X + 206, 62),
                tab("PACKING_MACHINE", "packing_machine", AdminEditorLayout.FORM_X + 271, 67),
                new Tab("AVAILABLE_ANIMALS", "screen.create_aerofreight.animal.available", AdminEditorLayout.FORM_X + 341, 67));
    }

    public static List<Tab> introductionPages() {
        return List.of(
                tab("TEMPLATES", "introduction_templates", AdminEditorLayout.FORM_X, 79),
                tab("TEXTS", "introduction_contents", AdminEditorLayout.FORM_X + 82, 79),
                tab("VARIABLES", "introduction_variables", AdminEditorLayout.FORM_X + 164, 79),
                tab("COMMISSIONERS", "introduction_commissioners", AdminEditorLayout.FORM_X + 246, 79),
                tab("FACTIONS", "introduction_factions", AdminEditorLayout.FORM_X + 328, 80));
    }

    public static List<Tab> rewardPages() {
        return List.of(tab("PRIMARY", "general_rewards", AdminEditorLayout.FORM_X, 99),
                tab("SECONDARY", "special_rewards", AdminEditorLayout.FORM_X + 103, 99),
                tab("PRESETS", "component_presets", AdminEditorLayout.FORM_X + 206, 99),
                tab("WEIGHTS", "pool_weights", AdminEditorLayout.FORM_X + 309, 99));
    }

    public static List<Tab> modePages(String primaryTranslation, String secondaryTranslation) {
        return List.of(
                tab("PRIMARY", primaryTranslation, AdminEditorLayout.FORM_X, 166),
                tab("SECONDARY", secondaryTranslation, AdminEditorLayout.FORM_X + 170, 166));
    }

    public static List<Tab> orderPages() {
        return List.of(tab("PRIMARY", "normal_orders", AdminEditorLayout.FORM_X, 134),
                tab("SECONDARY", "special_orders", AdminEditorLayout.FORM_X + 137, 134),
                new Tab("ANIMAL", "screen.create_aerofreight.animal.templates", AdminEditorLayout.FORM_X + 274, 134),
                tab("ROUTE", "route_orders", AdminEditorLayout.FORM_X, 134));
    }

    private static Tab tab(String id, String translationSuffix, int x, int width) {
        return new Tab(id, PREFIX + translationSuffix, x, width);
    }
}
