// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.client.editor.AdminEditorEntryCodec;
import cn.blockforge.generated.createareofreight.client.editor.AdminEditorFieldCatalog;
import cn.blockforge.generated.createareofreight.client.editor.AdminEditorLayout;
import cn.blockforge.generated.createareofreight.client.editor.AdminEditorOptions;
import cn.blockforge.generated.createareofreight.client.editor.AdminEditorTabs;

import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** Executes the editor's extracted pure logic instead of only inspecting source strings. */
public final class AdminEditorComponentBehaviorRegression {
    public static void main(String[] args) {
        orderRowsRoundTripAcrossLegacyAliases();
        rewardSwitchesRoundTrip();
        auxiliaryRowsRoundTrip();
        multiValueOptionsRemainDeterministic();
        everyPageHasUniqueFields();
        navigationAndLayoutRemainStable();
        rewardPresetChoicesUseNamesAndItemFilters();
        System.out.println("Editor 组件行为回归通过：配置行、候选值、字段页和布局计算均保持兼容。");
    }

    private static void orderRowsRoundTripAcrossLegacyAliases() {
        Map<String, String> legacy = AdminEditorEntryCodec.parseOrder(
                "legacy|cargotype=矿物|size=2x2x3|ordertype=express|pool=special|weight=0.5"
                        + "|nbt=heavy.nbt|dest=1,2,3|minimumdistance=auto|maximumdistance=800"
                        + "|xp=5|reward=minecraft:emerald=1|unrefreshable=true"
                        + "|lockIntroduction=true|introductionTemplate=travel_journal"
                        + "|introductionContent=variant_2");
        require("legacy".equals(legacy.get("id")), "legacy order id must be preserved");
        require("矿物".equals(legacy.get("cargo")), "cargotype alias must map to cargo");
        require("express".equals(legacy.get("type")), "ordertype alias must map to type");
        require("special".equals(legacy.get("reward_pool")), "pool alias must map to reward_pool");
        require("heavy.nbt@1".equals(legacy.get("templates")), "single legacy NBT must gain weight 1");
        require(legacy.get("min_distance").isEmpty(), "auto minimum distance must remain an empty editor value");
        require("800".equals(legacy.get("max_distance")), "maximum distance must be preserved");
        require("true".equals(legacy.get("ticket_refresh_disabled")),
                "special-ticket refresh exclusion aliases must remain editable");
        require("true".equals(legacy.get("lock_introduction"))
                        && "travel_journal".equals(legacy.get("locked_introduction_template"))
                        && "variant_2".equals(legacy.get("locked_introduction_content")),
                "locked introduction template and content ids must remain editable");

        String canonical = AdminEditorEntryCodec.serializeOrder(legacy);
        require(canonical.contains("|templates=heavy.nbt@1"), "canonical order must persist weighted templates");
        require(!canonical.contains("|size="), "an explicit cargo template must replace the size field");
        require(canonical.contains("|mindistance=auto") && canonical.contains("|maxdistance=800"),
                "canonical order must preserve automatic and explicit bounds");
        require(canonical.contains("|ticketRefreshDisabled=true"),
                "canonical orders must persist special-ticket refresh exclusion");
        require(canonical.contains("|lockIntroduction=true")
                        && canonical.contains("|introductionTemplate=travel_journal")
                        && canonical.contains("|introductionContent=variant_2"),
                "canonical orders must persist their exact locked introduction reference");
        Map<String, String> reparsed = AdminEditorEntryCodec.parseOrder(canonical);
        require("heavy.nbt@1".equals(reparsed.get("templates")), "canonical order must parse again without drift");
    }

    private static void auxiliaryRowsRoundTrip() {
        Map<String, String> wild = AdminEditorEntryCodec.parseWildStation(
                "station.nbt|enable=false|distance=1024|probability=70%");
        require("false".equals(wild.get("enabled")), "wild station enable alias must parse");
        require("1024".equals(wild.get("minimum_distance")), "wild station distance alias must parse");
        require("70%".equals(wild.get("generation_chance")), "percentage chance must remain editable");
        require(AdminEditorEntryCodec.serializeWildStation(wild).equals(
                        "station.nbt|enabled=false|minimumDistance=1024|chance=70%"),
                "wild station rows must serialize canonically");
        String filtered = AdminEditorEntryCodec.serializeWildStation(AdminEditorEntryCodec.parseWildStation(
                "station.nbt|dimensions=minecraft:overworld,example:sky|biomes=minecraft:beach,#minecraft:is_ocean"));
        require(filtered.endsWith("|dimensions=minecraft:overworld,example:sky|biomes=minecraft:beach,#minecraft:is_ocean"),
                "station filters must survive the editor round trip without reducing either list to one value");
        require("medium.nbt|dimensions=minecraft:overworld,example:sky|biomes=minecraft:beach,#minecraft:is_ocean".equals(
                        AdminEditorEntryCodec.serializeCargoPlacement(Map.of("cargo_file", "medium.nbt",
                                "station_dimensions", "minecraft:overworld,example:sky", "station_biomes", "minecraft:beach,#minecraft:is_ocean")))
                        && AdminEditorEntryCodec.serializeCargoPlacement(Map.of("cargo_file", "small.nbt")).isEmpty(),
                "cargo rules must keep multiple choices and clear the rule when both filters are empty");

        Map<String, String> modifier = AdminEditorEntryCodec.parseModifierRewardPool(
                "fragile|score=-9|pool=fragile.toml", "default.toml");
        require("-9".equals(modifier.get("modifier_score")), "negative modifier scores must remain valid editor text");
        require(AdminEditorEntryCodec.serializeModifierRewardPool(modifier).equals(
                        "fragile|score=-9|rewardPool=fragile.toml"),
                "modifier reward-pool rows must serialize canonically");

        AdminEditorEntryCodec.SpecialReward reward = AdminEditorEntryCodec.parseSpecialReward(
                "rare:minecraft:diamond=0.25,2.0", "default");
        require("rare".equals(reward.pool()), "special reward pool must parse before the item namespace");
        require("minecraft:diamond".equals(reward.values().get("item")), "namespaced reward item must remain intact");
        require(AdminEditorEntryCodec.serializeSpecialReward(reward.values(), reward.pool()).equals(
                        "rare:minecraft:diamond=0.25,2.0"),
                "special reward rows must round-trip exactly");

        AdminEditorEntryCodec.SpecialReward fixedReward = AdminEditorEntryCodec.parseSpecialReward(
                "rare:minecraft:nether_star=0.05,0.25;guaranteed=true;fixed=3", "default");
        require("true".equals(fixedReward.values().get("guaranteed")),
                "guaranteed rewards must remain enabled in the editor draft");
        require("true".equals(fixedReward.values().get("fixed_quantity"))
                        && "3".equals(fixedReward.values().get("fixed_count")),
                "fixed reward quantity must remain editable independently from quantity weight");
        require(AdminEditorEntryCodec.serializeSpecialReward(fixedReward.values(), fixedReward.pool()).equals(
                        "rare:minecraft:nether_star=0.05,0.25;guaranteed=true;fixed=3"),
                "guaranteed fixed rewards must round-trip exactly");

        Map<String, String> fixedGeneral = AdminEditorEntryCodec.parseGeneralReward(
                "minecraft:emerald=0.4;fixed=12");
        require("true".equals(fixedGeneral.get("fixed_quantity"))
                        && "12".equals(fixedGeneral.get("fixed_count")),
                "general rewards must support a fixed quantity without losing their amount multiplier");
        require("minecraft:emerald=0.4;fixed=12".equals(
                        AdminEditorEntryCodec.serializeGeneralReward(fixedGeneral)),
                "general fixed reward quantity must round-trip exactly");

        require("rare".equals(AdminEditorOptions.poolOf(
                        "rare:minecraft:nether_star=0.05,0.25;guaranteed=true;fixed=3")),
                "reward rule suffixes must not alter the pool name shown by the editor");
        require("minecraft:nether_star".equals(AdminEditorOptions.rewardItemId(
                        "rare:minecraft:nether_star=0.05,0.25;guaranteed=true;fixed=3")),
                "combined reward rule suffixes must not become part of the displayed item id");
        require("minecraft:diamond".equals(AdminEditorOptions.rewardItemId(
                        "rare:minecraft:diamond=1.0,0.5;guaranteed=true")),
                "guaranteed-only reward rows must retain their displayed item id");
        require("minecraft:emerald".equals(AdminEditorOptions.rewardItemId(
                        "minecraft:emerald=0.4;fixed=12")),
                "general fixed rewards must retain their displayed item id");
    }

    private static void rewardSwitchesRoundTrip() {
        Map<String, String> old = AdminEditorEntryCodec.parseOrder("old|chance=1.0");
        for (String key : List.of("general_rewards", "special_rewards", "experience_reward")) {
            require("true".equals(old.get(key)), "missing reward options must remain enabled");
        }
        Map<String, String> choices = AdminEditorEntryCodec.parseOrder(
                "new|chance=1.0|generalRewards=no|specialRewards=false|experienceReward=0|rewardPool=random|payout=60");
        String serialized = AdminEditorEntryCodec.serializeOrder(choices);
        require(serialized.contains("|generalRewards=false") && serialized.contains("|specialRewards=false")
                        && serialized.contains("|experienceReward=false"),
                "explicitly disabled rewards must survive saving");
        Map<String, String> reloaded = AdminEditorEntryCodec.parseOrder(serialized);
        require(List.of("general_rewards", "special_rewards", "experience_reward", "reward_pool", "payout").stream()
                        .allMatch(key -> choices.get(key).equals(reloaded.get(key))),
                "editor round trip must retain disabled choices, the selected pool and the configured payout");
    }

    private static void multiValueOptionsRemainDeterministic() {
        require("minecraft:overworld,minecraft:the_end".equals(AdminEditorOptions.selectSearchableCsvOption(
                        "minecraft:overworld, end", "minecraft:the_end", true)),
                "choosing a search match must replace the query and retain the preceding selections");
        require("#minecraft:is_ocean".equals(AdminEditorOptions.selectSearchableCsvOption(
                        "minecraft:beach,#minecraft:is_ocean", "minecraft:beach", false)),
                "choosing a checked station option from the unfiltered list must remove that option only");
        require("*".equals(AdminEditorOptions.appendCsv("normal,express", "*")),
                "wildcard selection must replace explicit CSV entries");
        require("normal,express".equals(AdminEditorOptions.appendCsv("normal", "express")),
                "CSV append must retain insertion order");
        require("normal".equals(AdminEditorOptions.appendCsv("normal", "normal")),
                "CSV append must remove duplicates");
        require("small.nbt@2,large.nbt@1".equals(AdminEditorOptions.appendWeightedCargoTemplate(
                        "small.nbt@2", "large.nbt")),
                "new cargo templates must receive the default weight");
        require("small.nbt@2".equals(AdminEditorOptions.appendWeightedCargoTemplate(
                        "small.nbt@2", "SMALL.NBT")),
                "cargo template comparison must be case-insensitive");
        require(AdminEditorOptions.containsWeightedCargoTemplate("small.nbt@2, large.nbt @3", "LARGE.NBT")
                        && !AdminEditorOptions.containsWeightedCargoTemplate("small_ship.nbt@2", "ship.nbt"),
                "the dropdown check mark must match complete filenames independently of their weights");

        List<String> cargoTypes = AdminEditorOptions.introductionCargoTypes(
                List.of("first|cargo=机械", "second|cargo=random"), List.of("third|cargo=熟食"));
        require(cargoTypes.containsAll(List.of("*", "机械", "熟食")) && !cargoTypes.contains("random"),
                "introduction cargo choices must merge configured values without random sentinels");
    }

    private static void everyPageHasUniqueFields() {
        for (AdminEditorFieldCatalog.Page page : AdminEditorFieldCatalog.Page.values()) {
            List<AdminEditorFieldCatalog.FieldDef> fields = AdminEditorFieldCatalog.fields(page);
            require(!fields.isEmpty(), page + " must expose at least one field");
            HashSet<String> keys = new HashSet<>();
            for (AdminEditorFieldCatalog.FieldDef field : fields)
                require(keys.add(field.key()), page + " must not expose duplicate field " + field.key());
        }
        List<String> specialRewardFields = AdminEditorFieldCatalog.fields(
                AdminEditorFieldCatalog.Page.SPECIAL_REWARDS).stream()
                .map(AdminEditorFieldCatalog.FieldDef::key).toList();
        require(specialRewardFields.containsAll(List.of(
                        "guaranteed", "fixed_quantity", "fixed_count", "chance", "quantity")),
                "special reward editor must expose guaranteed and fixed-quantity controls");
        List<String> specialOrderFields = AdminEditorFieldCatalog.fields(
                AdminEditorFieldCatalog.Page.SPECIAL_ORDERS).stream()
                .map(AdminEditorFieldCatalog.FieldDef::key).toList();
        require(specialOrderFields.contains("ticket_refresh_disabled")
                        && !AdminEditorFieldCatalog.fields(AdminEditorFieldCatalog.Page.ORDERS).stream()
                        .map(AdminEditorFieldCatalog.FieldDef::key).toList().contains("ticket_refresh_disabled"),
                "ticket refresh exclusion must appear only on the special-order editor page");
        List<String> normalOrderFields = AdminEditorFieldCatalog.fields(
                AdminEditorFieldCatalog.Page.ORDERS).stream()
                .map(AdminEditorFieldCatalog.FieldDef::key).toList();
        require(normalOrderFields.containsAll(List.of("lock_introduction",
                        "locked_introduction_template", "locked_introduction_content"))
                        && specialOrderFields.containsAll(List.of("lock_introduction",
                        "locked_introduction_template", "locked_introduction_content")),
                "normal and special orders must expose the linked introduction lock controls");
    }

    private static void navigationAndLayoutRemainStable() {
        require(AdminEditorTabs.primary().size() == 5, "the primary navigation must retain five sections");
        var globalTabs = AdminEditorTabs.globalPages();
        require(globalTabs.stream().map(AdminEditorTabs.Tab::id).toList().equals(List.of(
                        "PARAMETERS", "ANNOUNCEMENTS", "WILD_STATIONS", "CARGO_FILES", "ORDER_MACHINE",
                        "PACKING_MACHINE", "AVAILABLE_ANIMALS")),
                "available animals must be a tab alongside the existing global settings pages");
        for (int i = 1; i < globalTabs.size(); i++) require(
                globalTabs.get(i - 1).x() + globalTabs.get(i - 1).width() < globalTabs.get(i).x(),
                "global navigation buttons must not overlap");
        var lastGlobalTab = globalTabs.getLast();
        require(lastGlobalTab.x() + lastGlobalTab.width() <= AdminEditorLayout.FORM_X + AdminEditorLayout.FORM_WIDTH,
                "all global tabs must fit inside the scaled editor");
        require(AdminEditorTabs.introductionPages().size() == 5, "introduction settings must retain five pages");

        var rewardTabs = AdminEditorTabs.rewardPages();
        require(rewardTabs.size() == 4 && rewardTabs.get(2).id().equals("PRESETS")
                        && rewardTabs.get(3).id().equals("WEIGHTS"),
                "reward navigation must put component presets to the right of special pools");
        for (int i = 1; i < rewardTabs.size(); i++) require(
                rewardTabs.get(i - 1).x() + rewardTabs.get(i - 1).width() < rewardTabs.get(i).x(),
                "reward navigation buttons must not overlap");
        require(rewardTabs.get(3).x() + rewardTabs.get(3).width() <= 668,
                "all reward tabs must fit inside the scaled editor");

        AdminEditorLayout standard = new AdminEditorLayout(false);
        AdminEditorLayout secondary = new AdminEditorLayout(true);
        require(standard.searchY() == 66 && standard.listY() == 92,
                "standard list controls must retain their coordinates");
        require(secondary.searchY() == 90 && secondary.listY() == 116,
                "secondary selector pages must retain their coordinates");
        require(standard.panelTop() < secondary.panelTop()
                        && standard.listPanelWidth() == secondary.listPanelWidth(),
                "secondary selectors may move the panel down but must not change its width");
        require(AdminEditorLayout.scrollFromMouse(100, 0, 100, 20, 5) == 15,
                "dragging to the bottom of a scrollbar must select its maximum offset");
    }

    private static void rewardPresetChoicesUseNamesAndItemFilters() {
        var presets = List.of(
                new AdminEditorOptions.RewardPresetOption("test:blade", "minecraft:diamond_sword", "佩剑"),
                new AdminEditorOptions.RewardPresetOption("test:book", "minecraft:book", "佩剑"),
                new AdminEditorOptions.RewardPresetOption("test:blade2", "minecraft:diamond_sword", "备用佩剑"));
        require(AdminEditorOptions.rewardPresetsForItem("minecraft:diamond_sword", presets)
                        .equals(List.of("", "test:blade", "test:blade2")),
                "reward preset choices must only include presets bound to the selected item plus the none option");
        require(AdminEditorOptions.rewardPresetsForItem(" book ", presets).equals(List.of("", "test:book")),
                "unqualified item IDs must use the minecraft namespace when matching preset metadata");
        require(AdminEditorOptions.rewardPresetsForItem("missing:item", presets).equals(List.of("")),
                "items without presets must still allow clearing a preset");
        require(AdminEditorOptions.rewardPresetName("test:blade", presets).equals("佩剑")
                        && AdminEditorOptions.rewardPresetName("test:book", presets).equals("佩剑"),
                "display names may coincide while IDs and item bindings remain distinct");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
