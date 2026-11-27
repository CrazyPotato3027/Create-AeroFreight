// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.CargoPlacementConfig;

import cn.blockforge.generated.createareofreight.AdminOrderEditorPublishPayload;
import cn.blockforge.generated.createareofreight.admin.AdminEditorReferenceGraph;
import cn.blockforge.generated.createareofreight.admin.AdminOrderEditorMenu;
import cn.blockforge.generated.createareofreight.admin.AdminOrderEditorService;
import cn.blockforge.generated.createareofreight.client.editor.AdminEditorFieldCatalog;
import cn.blockforge.generated.createareofreight.client.editor.AdminEditorFieldCatalog.FieldDef;
import cn.blockforge.generated.createareofreight.client.editor.AdminEditorEntryCodec;
import cn.blockforge.generated.createareofreight.client.editor.AdminEditorLayout;
import cn.blockforge.generated.createareofreight.client.editor.AdminEditorOptions;
import cn.blockforge.generated.createareofreight.client.editor.AdminEditorTabs;
import cn.blockforge.generated.createareofreight.client.editor.AnimalOrderEditorPage;
import cn.blockforge.generated.createareofreight.client.editor.CargoTemplateOptionFormatter;
import cn.blockforge.generated.createareofreight.infrastructure.config.OrderIntroductionEditorConfig;
import cn.blockforge.generated.createareofreight.infrastructure.config.RewardPoolFileConfig;
import net.minecraft.client.gui.GuiGraphics;
import cn.blockforge.generated.createareofreight.client.ui.DefaultFreightDisplay;
import net.minecraft.client.gui.components.Button;
import cn.blockforge.generated.createareofreight.client.ui.AdaptiveButtons;
import cn.blockforge.generated.createareofreight.client.ui.ContainerTextInput;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static cn.blockforge.generated.createareofreight.client.editor.AdminEditorLayout.FORM_ROW_HEIGHT;
import static cn.blockforge.generated.createareofreight.client.editor.AdminEditorLayout.FORM_WIDTH;
import static cn.blockforge.generated.createareofreight.client.editor.AdminEditorLayout.FORM_X;
import static cn.blockforge.generated.createareofreight.client.editor.AdminEditorLayout.LIST_ROW_HEIGHT;
import static cn.blockforge.generated.createareofreight.client.editor.AdminEditorLayout.LIST_X;
import static cn.blockforge.generated.createareofreight.client.editor.AdminEditorLayout.MAX_DROPDOWN_ROWS;
import static cn.blockforge.generated.createareofreight.client.editor.AdminEditorLayout.PANEL_BOTTOM;
import static cn.blockforge.generated.createareofreight.client.editor.AdminEditorLayout.SCROLLBAR_WIDTH;

/** 管理员订单设计器：二级奖励池、搜索、JEI 拖放和服务端校验发布。 */
public final class AdminOrderEditorScreen extends CursorPreservingContainerScreen<AdminOrderEditorMenu> {
    private enum Section { ORDERS, REWARDS, MODIFIER_ORDERS, GLOBAL, INTRODUCTIONS }
    private enum GlobalPage {
        PARAMETERS, ROUTE_SETTINGS, ANNOUNCEMENTS, WILD_STATIONS, CARGO_FILES, ORDER_MACHINE, PACKING_MACHINE, AVAILABLE_ANIMALS
    }
    private enum IntroductionPage { TEMPLATES, TEXTS, VARIABLES, COMMISSIONERS, FACTIONS }

    private final List<String> originalNormal, originalSpecial, originalGeneral, originalRewards, originalPackingInputs;
    private final List<String> originalRewardPoolDefinitions, rewardPoolDefinitions;
    private final List<String> originalRewardPoolWeights, rewardPoolWeights;
    private final List<String> originalWildStationSettings, wildStationSettings, cargoFiles;
    private final Map<String, String> cargoPlacement = new LinkedHashMap<>();
    private final Map<String, String> cargoFileSizes;
    private final List<String> originalModifierRewardPools, modifierRewardPools;
    private final List<String> originalIntroductionTemplates, introductionTemplates;
    private final List<String> originalIntroductionVariants, introductionVariants;
    private final List<String> originalIntroductionVariables, introductionVariables;
    private final List<String> originalIntroductionCommissioners, introductionCommissioners;
    private final List<String> originalIntroductionFactions, introductionFactions;
    private final List<String> normalOrders, specialOrders, generalRewards, specialRewards, packingInputs;
    private final List<String> globalRows = new ArrayList<>(List.of("global"));
    private final List<String> announcementRows = new ArrayList<>(List.of("announcements"));
    private final List<String> orderMachineRows = new ArrayList<>(List.of("order_machine"));
    private final List<String> modifierGeneralRows = new ArrayList<>(List.of("modifier_general"));
    private final List<String> sizeOptions, orderTypeOptions, rewardPresetOptions;
    private final String originalNormalMinDistance, originalNormalMaxDistance, originalRepeatDestinationChance;
    private final String originalMaxOrderLifetime, originalNormalTicketCost, originalSpecialTicketCost;
    private final String originalPackingTargetScore, originalMaxPlayerStations, originalMaxActiveOrders;
    private final String originalAnnouncementMaxLength, originalAnnouncementForbiddenWords;
    private final String originalLongHaulMinDistance, originalLongHaulMaxDistance;
    private final String originalDedicatedLineMinDistance, originalDedicatedLineMaxDistance;
    private final String originalMaxCollisionBreaks, originalMinIntegrityMultiplier;
    private String normalMinDistance, normalMaxDistance, repeatDestinationChance, maxOrderLifetime;
    private String normalTicketCost, specialTicketCost, packingTargetScore;
    private String maxPlayerStations, maxActiveOrders;
    private String announcementMaxLength, announcementForbiddenWords;
    private String longHaulMinDistance, longHaulMaxDistance, dedicatedLineMinDistance, dedicatedLineMaxDistance;
    private String maxCollisionBreaks, minIntegrityMultiplier;
    private final Map<String, String> draft = new LinkedHashMap<>();
    private Section section = Section.ORDERS;
    private GlobalPage globalPage = GlobalPage.PARAMETERS;
    private boolean special;
    private IntroductionPage introductionPage = IntroductionPage.TEMPLATES;
    private int selectedRawIndex, listScroll, formScroll;
    private final List<String> animalSpecies;
    private final List<String> animalOrders;
    private final AnimalOrderEditorPage availableAnimals;
    private final AnimalOrderEditorPage animalTemplates;
    private boolean animalOrdersPage;
    private boolean routeOrdersPage;
    private final List<String> routeOrders = new ArrayList<>();
    private final Map<String, String> routeParameters = new LinkedHashMap<>();
    private static final List<String> ROUTE_PARAMETERS = List.of("max_routes_per_player", "route_min_leg_distance",
            "route_max_leg_distance", "route_max_total_distance", "max_route_orders_per_direction");
    private boolean draftLoaded;
    private String searchQuery = "", selectedRewardPool = "default", selectedIntroductionTemplate = "";
    private EditBox itemIdBox;
    private Button rewardPresetButton;
    private final List<RewardDisplay.RewardIcon> rewardIcons = new ArrayList<>();
    private MultiLineEditBox introductionBodyBox;
    private MultiLineEditBox announcementForbiddenWordsBox;
    private int itemIdInterfaceX = -1, itemIdInterfaceY = -1, itemIdInterfaceWidth;
    private String dropdownKey;
    private int dropdownScroll, dropdownX, dropdownY, dropdownWidth;
    private List<String> stationDropdownOptions = List.of();
    private boolean completingStationOption;
    private EditBox stationSearchFocus;
    private String status = "";
    private int statusColor = 0xFFB8C6C9;
    private boolean rewardPresetPage;
    private boolean rewardWeightsPage;
    private final cn.blockforge.generated.createareofreight.client.editor.RewardPresetEditorPage presetEditor;
    private final Map<String, ItemStack> importedPreviews = new LinkedHashMap<>();

    public AdminOrderEditorScreen(AdminOrderEditorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 680;
        imageHeight = 390;
        presetEditor = new cn.blockforge.generated.createareofreight.client.editor.RewardPresetEditorPage(menu.containerId, this::rebuildWidgets);
        animalSpecies = new ArrayList<>(menu.snapshot().animalSpecies());
        animalOrders = new ArrayList<>(menu.snapshot().animalOrders());
        availableAnimals = new AnimalOrderEditorPage(true, animalSpecies, animalSpecies, List::of, this::rebuildWidgets);
        animalTemplates = new AnimalOrderEditorPage(false, animalOrders, animalSpecies, this::rewardPoolOptions, this::rebuildWidgets);
        originalNormal = List.copyOf(menu.snapshot().normalOrders());
        originalSpecial = List.copyOf(menu.snapshot().specialOrders());
        originalGeneral = List.copyOf(menu.snapshot().generalRewards());
        originalRewards = List.copyOf(menu.snapshot().specialRewards());
        originalRewardPoolDefinitions = List.copyOf(menu.snapshot().rewardPoolDefinitions());
        originalRewardPoolWeights = List.copyOf(menu.snapshot().rewardPoolWeights());
        rewardPoolWeights = new ArrayList<>(originalRewardPoolWeights);
        originalPackingInputs = List.copyOf(menu.snapshot().packingInputs());
        originalWildStationSettings = mergeWildStationSettings(
                menu.snapshot().wildStationFiles(), menu.snapshot().wildStationStructures());
        cargoFiles = List.copyOf(menu.snapshot().cargoFiles());
        cargoFileSizes = CargoTemplateOptionFormatter.parseSizes(menu.snapshot().cargoFileDetails());
        restoreCargoPlacement();
        restoreRouteSettings();
        originalModifierRewardPools = List.copyOf(menu.snapshot().modifierRewardPools());
        originalIntroductionTemplates = List.copyOf(menu.snapshot().introductionTemplates());
        originalIntroductionVariants = List.copyOf(menu.snapshot().introductionVariants());
        originalIntroductionVariables = List.copyOf(menu.snapshot().introductionVariables());
        originalIntroductionCommissioners = List.copyOf(menu.snapshot().introductionCommissioners());
        originalIntroductionFactions = List.copyOf(menu.snapshot().introductionFactions());
        normalOrders = new ArrayList<>(originalNormal);
        specialOrders = new ArrayList<>(originalSpecial);
        generalRewards = new ArrayList<>(originalGeneral);
        specialRewards = new ArrayList<>(originalRewards);
        rewardPoolDefinitions = new ArrayList<>(originalRewardPoolDefinitions);
        packingInputs = new ArrayList<>(originalPackingInputs);
        wildStationSettings = new ArrayList<>(originalWildStationSettings);
        modifierRewardPools = new ArrayList<>(originalModifierRewardPools);
        introductionTemplates = new ArrayList<>(originalIntroductionTemplates);
        introductionVariants = new ArrayList<>(originalIntroductionVariants);
        introductionVariables = new ArrayList<>(originalIntroductionVariables);
        introductionCommissioners = new ArrayList<>(originalIntroductionCommissioners);
        introductionFactions = new ArrayList<>(originalIntroductionFactions);
        sizeOptions = menu.snapshot().sizeOptions();
        orderTypeOptions = menu.snapshot().orderTypeOptions();
        List<String> presets = new ArrayList<>();
        presets.add("");
        presets.addAll(menu.snapshot().rewardPresetIds());
        rewardPresetOptions = new ArrayList<>(presets);
        originalNormalMinDistance = Integer.toString(menu.snapshot().normalMinDistance());
        originalNormalMaxDistance = Integer.toString(menu.snapshot().normalMaxDistance());
        originalRepeatDestinationChance = Integer.toString(menu.snapshot().repeatDestinationChancePercent());
        originalMaxOrderLifetime = Long.toString(menu.snapshot().maxAcceptedOrderLifetimeMinutes());
        originalNormalTicketCost = Integer.toString(menu.snapshot().normalTicketCost());
        originalSpecialTicketCost = Integer.toString(menu.snapshot().specialTicketCost());
        originalPackingTargetScore = Integer.toString(menu.snapshot().packingTargetScore());
        originalMaxPlayerStations = Integer.toString(menu.snapshot().maxPlayerDispatchStations());
        originalMaxActiveOrders = Integer.toString(menu.snapshot().maxActiveOrders());
        originalAnnouncementMaxLength = Integer.toString(menu.snapshot().announcementMaxLength());
        originalAnnouncementForbiddenWords = String.join(",", menu.snapshot().announcementForbiddenWords());
        originalLongHaulMinDistance = Integer.toString(menu.snapshot().longHaulMinDistance());
        originalLongHaulMaxDistance = Integer.toString(menu.snapshot().longHaulMaxDistance());
        originalDedicatedLineMinDistance = Integer.toString(menu.snapshot().dedicatedLineMinDistance());
        originalDedicatedLineMaxDistance = Integer.toString(menu.snapshot().dedicatedLineMaxDistance());
        originalMaxCollisionBreaks = Integer.toString(menu.snapshot().maxCollisionBreaksPerTick());
        originalMinIntegrityMultiplier = Double.toString(menu.snapshot().minIntegrityRewardMultiplier());
        normalMinDistance = originalNormalMinDistance;
        normalMaxDistance = originalNormalMaxDistance;
        repeatDestinationChance = originalRepeatDestinationChance;
        maxOrderLifetime = originalMaxOrderLifetime;
        normalTicketCost = originalNormalTicketCost;
        specialTicketCost = originalSpecialTicketCost;
        packingTargetScore = originalPackingTargetScore;
        maxPlayerStations = originalMaxPlayerStations;
        maxActiveOrders = originalMaxActiveOrders;
        announcementMaxLength = originalAnnouncementMaxLength;
        announcementForbiddenWords = originalAnnouncementForbiddenWords;
        longHaulMinDistance = originalLongHaulMinDistance;
        longHaulMaxDistance = originalLongHaulMaxDistance;
        dedicatedLineMinDistance = originalDedicatedLineMinDistance;
        dedicatedLineMaxDistance = originalDedicatedLineMaxDistance;
        maxCollisionBreaks = originalMaxCollisionBreaks;
        minIntegrityMultiplier = originalMinIntegrityMultiplier;
        selectFirstRewardPool();
        selectFirstIntroductionTemplate();
    }

    @Override
    protected void init() {
        super.init();
        itemIdBox = null;
        rewardPresetButton = null;
        introductionBodyBox = null;
        announcementForbiddenWordsBox = null;
        itemIdInterfaceX = itemIdInterfaceY = -1;
        AnimalOrderEditorPage animals = animalPage();
        if (!isRewardPresetPage() && animals == null && !draftLoaded) loadDraft();
        for (AdminEditorTabs.Tab tab : AdminEditorTabs.primary()) {
            Section target = Section.valueOf(tab.id());
            Button button = AdaptiveButtons.builder(Component.translatable(tab.translationKey()), b -> switchSection(target))
                    .bounds(leftPos + tab.x(), topPos + 34, tab.width(), 20).build();
            button.active = section != target;
            addRenderableWidget(button);
        }

        int pageX = leftPos + FORM_X, pageY = topPos + 34;
        int pageWidth = 204;
        Button pageSelector = AdaptiveButtons.builder(Component.literal(pageLabel(selectedPage()) + " ▼"),
                b -> openDropdown("__editor_page", pageX, pageY, pageWidth)).bounds(pageX, pageY, pageWidth, 20).build();
        pageSelector.active = section != Section.REWARDS || !presetEditor.pending();
        addRenderableWidget(pageSelector);
        if (isRewardPresetPage()) {
            presetEditor.init(font, leftPos, topPos, widget -> addRenderableWidget(widget), this::onClose);
            return;
        }
        if (animals != null) {
            animals.init(font, leftPos, topPos, interfaceScale(), this::addRenderableWidget, this::openAnimalSpeciesDropdown);
            addEditorFooter();
            return;
        }
        if (isSpecialRewards()) {
            addRenderableWidget(AdaptiveButtons.builder(Component.literal(DefaultFreightDisplay.option(selectedRewardPool) + " ▼"),
                            b -> openDropdown("__pool_category", leftPos + LIST_X, topPos + 66, 126))
                    .bounds(leftPos + LIST_X, topPos + 66, 126, 20).build());
            addRenderableWidget(AdaptiveButtons.builder(Component.translatable("screen.create_aerofreight.admin_editor.add_pool"), b -> addRewardPool())
                    .bounds(leftPos + LIST_X + 130, topPos + 66, 50, 20).build());
            Button deletePool = AdaptiveButtons.builder(Component.translatable("screen.create_aerofreight.admin_editor.delete_pool"), b -> deleteRewardPool())
                    .bounds(leftPos + LIST_X + 184, topPos + 66, 54, 20).build();
            deletePool.active = !specialRewards.isEmpty();
            addRenderableWidget(deletePool);
        } else if (isIntroductionChildPage()) {
            addRenderableWidget(AdaptiveButtons.builder(Component.literal(selectedIntroductionTemplate + " ▼"),
                            b -> openDropdown("__introduction_template", leftPos + LIST_X, topPos + 66, listPanelWidth()))
                    .bounds(leftPos + LIST_X, topPos + 66, listPanelWidth(), 20).build());
        }
        EditBox search = new EditBox(font, leftPos + LIST_X, topPos + searchY(), listPanelWidth(), 20,
                Component.translatable("screen.create_aerofreight.admin_editor.search"));
        search.setHint(Component.translatable("screen.create_aerofreight.admin_editor.search_hint"));
        search.setMaxLength(128);
        search.setValue(searchQuery);
        search.setResponder(value -> { searchQuery = value; listScroll = 0; });
        addRenderableWidget(search);
        Button add = AdaptiveButtons.builder(Component.translatable("screen.create_aerofreight.admin_editor.add"), b -> addEntry())
                .bounds(leftPos + 12, topPos + 326, 70, 20).build();
        add.active = entriesEditable();
        addRenderableWidget(add);
        Button duplicate = AdaptiveButtons.builder(Component.translatable("screen.create_aerofreight.admin_editor.duplicate"), b -> duplicateEntry())
                .bounds(leftPos + 86, topPos + 326, 76, 20).build();
        duplicate.active = entriesEditable() && !visibleIndices().isEmpty();
        addRenderableWidget(duplicate);
        Button remove = AdaptiveButtons.builder(Component.translatable("screen.create_aerofreight.admin_editor.delete"), b -> deleteEntry())
                .bounds(leftPos + 166, topPos + 326, 72, 20).build();
        remove.active = entriesEditable() && !visibleIndices().isEmpty();
        addRenderableWidget(remove);

        List<FieldDef> fields = fieldDefinitions();
        int first = Math.min(formScroll, Math.max(0, fields.size() - visibleFormRows()));
        int end = Math.min(fields.size(), first + visibleFormRows());
        for (int index = first; index < end; index++) {
            FieldDef definition = fields.get(index);
            int row = index - first;
            int inputOffset = fieldInputOffset(definition);
            int x = leftPos + FORM_X + inputOffset, y = topPos + formY() + row * FORM_ROW_HEIGHT - 4;
            int width = FORM_WIDTH - inputOffset - 16;
            if ("item_preview".equals(definition.key())) continue;
            if ("announcement_forbidden_words".equals(definition.key())) {
                int expandedX = leftPos + FORM_X + 8;
                int expandedY = y + 16;
                int expandedWidth = FORM_WIDTH - 28;
                int expandedHeight = Math.max(52, topPos + PANEL_BOTTOM - expandedY - 12);
                MultiLineEditBox forbiddenWords = new ScaledMultiLineEditBox(font, expandedX, expandedY,
                        expandedWidth, expandedHeight, Component.translatable(definition.label()),
                        Component.translatable("screen.create_aerofreight.admin_editor.field.announcement_forbidden_words_hint"));
                forbiddenWords.setCharacterLimit(AdminOrderEditorService.MAX_ENTRY_LENGTH);
                forbiddenWords.setValue(draft.getOrDefault(definition.key(), ""));
                forbiddenWords.setValueListener(value -> draft.put(definition.key(), value));
                announcementForbiddenWordsBox = forbiddenWords;
                addRenderableWidget(forbiddenWords);
                continue;
            }
            if (isCheckboxField(definition.key())) {
                boolean checked = Boolean.parseBoolean(draft.getOrDefault(definition.key(), "false"));
                String stateKey = checked ? "screen.create_aerofreight.admin_editor.checkbox.enabled"
                        : "screen.create_aerofreight.admin_editor.checkbox.disabled";
                addRenderableWidget(AdaptiveButtons.builder(Component.translatable(stateKey), button -> {
                    boolean next = !checked;
                    draft.put(definition.key(), Boolean.toString(next));
                    if (next && "lock_introduction".equals(definition.key())) ensureLockedIntroductionDefaults();
                    closeDropdown();
                    rebuildWidgets();
                }).bounds(x, y, width, 20).build());
                continue;
            }
            if (isStationFilter(definition.key())) {
                String key = definition.key();
                EditBox box = new EditBox(font, x, y, width - 24, 20, Component.translatable(definition.label()));
                box.setMaxLength(AdminOrderEditorService.MAX_ENTRY_LENGTH);
                box.setFilter(value -> value.indexOf('|') == -1);
                box.setValue(draft.getOrDefault(key, ""));
                box.setHint(Component.translatable("screen.create_aerofreight.admin_editor.field.station_filter_hint"));
                box.setResponder(value -> {
                    draft.put(key, value);
                    showStationOptions(key, x, y, width, true);
                });
                addRenderableWidget(box);
                addRenderableWidget(AdaptiveButtons.builder(Component.literal("▼"), button -> {
                    if (key.equals(dropdownKey) && !completingStationOption) closeDropdown();
                    else {
                        stationSearchFocus = box;
                        showStationOptions(key, x, y, width, false);
                    }
                }).bounds(x + width - 22, y, 22, 20).build());
                continue;
            }
            List<String> options = optionsFor(definition.key());
            if ((isAppendDropdownField(definition.key()) || "templates".equals(definition.key())
                    || "introduction_layout".equals(definition.key()))
                    && !options.isEmpty()) {
                int buttonWidth = 22;
                EditBox box = new EditBox(font, x, y, width - buttonWidth - 2, 20, Component.translatable(definition.label()));
                box.setMaxLength(AdminOrderEditorService.MAX_ENTRY_LENGTH);
                box.setValue(draft.getOrDefault(definition.key(), ""));
                if ("templates".equals(definition.key()))
                    box.setHint(Component.translatable("screen.create_aerofreight.admin_editor.field.templates_hint"));
                box.setResponder(value -> draft.put(definition.key(), value));
                addRenderableWidget(box);
                Button dropdown = AdaptiveButtons.builder(Component.literal("▼"),
                                b -> openDropdown(definition.key(), x, y, width))
                        .bounds(x + width - buttonWidth, y, buttonWidth, 20).build();
                dropdown.active = isRewardFieldEnabled(definition.key());
                addRenderableWidget(dropdown);
                continue;
            }
            if (!options.isEmpty()) {
                String selected = draft.getOrDefault(definition.key(), "");
                Button dropdown = AdaptiveButtons.builder(Component.literal(dropdownDisplay(definition.key(), selected) + " ▼"),
                                b -> openDropdown(definition.key(), x, y, width)).bounds(x, y, width, 20).build();
                dropdown.active = isRewardFieldEnabled(definition.key());
                if ("reward_preset".equals(definition.key())) rewardPresetButton = dropdown;
                addRenderableWidget(dropdown);
                continue;
            }
            if ("variant_body".equals(definition.key())) {
                addRenderableWidget(AdaptiveButtons.builder(Component.translatable("screen.create_aerofreight.admin_editor.insert_variable"),
                                b -> openDropdown("__introduction_variable", leftPos + FORM_X + 5, y + 18, inputOffset - 14))
                        .bounds(leftPos + FORM_X + 5, y + 18, inputOffset - 14, 16).build());
                MultiLineEditBox body = new ScaledMultiLineEditBox(font, x, y, width, 52,
                        Component.translatable(definition.label()), Component.translatable("screen.create_aerofreight.admin_editor.field.variant_body_hint"));
                body.setCharacterLimit(4096);
                body.setValue(draft.getOrDefault(definition.key(), ""));
                body.setValueListener(value -> draft.put(definition.key(), value));
                introductionBodyBox = body;
                addRenderableWidget(body);
                continue;
            }
            EditBox box = new EditBox(font, x, y, width, 20, Component.translatable(definition.label()));
            box.setMaxLength(AdminOrderEditorService.MAX_ENTRY_LENGTH);
            box.setValue(draft.getOrDefault(definition.key(), ""));
            if ("min_distance".equals(definition.key()) || "max_distance".equals(definition.key()))
                box.setHint(Component.translatable("screen.create_aerofreight.admin_editor.field.blank_uses_global"));
            boolean readOnly = "template_file".equals(definition.key()) || "cargo_file".equals(definition.key())
                    || "cargo_size".equals(definition.key());
            boolean enabled = isRewardFieldEnabled(definition.key());
            box.setEditable(!readOnly && enabled);
            box.active = enabled;
            box.setResponder("pool_name".equals(definition.key()) ? this::renameSelectedRewardPool
                    : "item".equals(definition.key()) ? this::changeRewardItem : value -> draft.put(definition.key(), value));
            if ("item".equals(definition.key())) {
                itemIdBox = box;
                itemIdInterfaceX = x;
                itemIdInterfaceY = y;
                itemIdInterfaceWidth = width;
            }
            addRenderableWidget(box);
        }
        addEditorFooter();
    }

    private void addEditorFooter() {
        addRenderableWidget(AdaptiveButtons.builder(Component.translatable("screen.create_aerofreight.admin_editor.reset"), b -> resetDraft())
                .bounds(leftPos + FORM_X, topPos + 326, 154, 20).build());
        addRenderableWidget(AdaptiveButtons.builder(Component.translatable("screen.create_aerofreight.admin_editor.publish"), b -> publish())
                .bounds(leftPos + FORM_X + 158, topPos + 326, 250, 20).build());
        addRenderableWidget(AdaptiveButtons.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(leftPos + imageWidth - 90, topPos + 358, 78, 20).build());
    }

    public void onRewardImport(cn.blockforge.generated.createareofreight.RewardImportResultPayload payload) {
        if (payload.containerId() != menu.containerId) return;
        presetEditor.receive(payload.result());
        if (!payload.result().contains("error")) {
            rewardPresetOptions.clear(); rewardPresetOptions.add(""); rewardPresetOptions.addAll(presetEditor.ids());
            importedPreviews.clear(); importedPreviews.putAll(presetEditor.previews());
        }
    }
    private boolean isRewardPresetPage() { return section == Section.REWARDS && rewardPresetPage; }

    private List<AdminEditorTabs.Tab> editorPages() {
        return switch (section) {
            case GLOBAL -> AdminEditorTabs.globalPages();
            case INTRODUCTIONS -> AdminEditorTabs.introductionPages();
            case REWARDS -> AdminEditorTabs.rewardPages();
            case ORDERS -> AdminEditorTabs.orderPages();
            case MODIFIER_ORDERS -> AdminEditorTabs.modePages("modifier_general", "modifier_reward_pools");
        };
    }

    private String selectedPage() {
        return switch (section) {
            case GLOBAL -> globalPage.name();
            case INTRODUCTIONS -> introductionPage.name();
            case REWARDS -> rewardPresetPage ? "PRESETS" : rewardWeightsPage ? "WEIGHTS" : special ? "SECONDARY" : "PRIMARY";
            case ORDERS -> routeOrdersPage ? "ROUTE" : animalOrdersPage ? "ANIMAL" : special ? "SECONDARY" : "PRIMARY";
            case MODIFIER_ORDERS -> special ? "SECONDARY" : "PRIMARY";
        };
    }

    private String pageLabel(String id) {
        return editorPages().stream().filter(tab -> tab.id().equals(id)).findFirst()
                .map(tab -> Component.translatable(tab.translationKey()).getString()).orElse(id);
    }

    private void selectEditorPage(String id) {
        if (selectedPage().equals(id)) return;
        switch (section) {
            case GLOBAL -> switchGlobalPage(GlobalPage.valueOf(id));
            case INTRODUCTIONS -> switchIntroductionPage(IntroductionPage.valueOf(id));
            case ORDERS -> switchOrderPage("ANIMAL".equals(id), "SECONDARY".equals(id), "ROUTE".equals(id));
            case MODIFIER_ORDERS -> switchKind("SECONDARY".equals(id));
            case REWARDS -> {
                if (presetEditor.pending()) return;
                if ("PRESETS".equals(id)) {
                    commitDraft(); rewardPresetPage = true; rewardWeightsPage = false;
                    rebuildWidgets(); presetEditor.open();
                } else if ("WEIGHTS".equals(id)) {
                    commitDraft(); rewardPresetPage = false; rewardWeightsPage = true; resetSelection();
                } else switchKind("SECONDARY".equals(id));
            }
        }
    }

    private void openAnimalSpeciesDropdown(int x, int y, int width) {
        openDropdown("__animal_species", x, y, width);
    }

    private AnimalOrderEditorPage animalPage() {
        if (section == Section.GLOBAL && globalPage == GlobalPage.AVAILABLE_ANIMALS) return availableAnimals;
        return section == Section.ORDERS && animalOrdersPage ? animalTemplates : null;
    }

    private boolean isRewardWeightsPage() { return section == Section.REWARDS && rewardWeightsPage; }
    private boolean isSpecialRewards() { return section == Section.REWARDS && special && !rewardPresetPage && !rewardWeightsPage; }
    private boolean isIntroductionTexts() { return section == Section.INTRODUCTIONS && introductionPage == IntroductionPage.TEXTS; }
    private boolean isIntroductionVariables() { return section == Section.INTRODUCTIONS && introductionPage == IntroductionPage.VARIABLES; }
    private boolean isIntroductionCommissioners() { return section == Section.INTRODUCTIONS && introductionPage == IntroductionPage.COMMISSIONERS; }
    private boolean isIntroductionFactions() { return section == Section.INTRODUCTIONS && introductionPage == IntroductionPage.FACTIONS; }
    private boolean isIntroductionChildPage() { return section == Section.INTRODUCTIONS && introductionPage != IntroductionPage.TEMPLATES; }
    private boolean isPackingMachine() { return section == Section.GLOBAL && globalPage == GlobalPage.PACKING_MACHINE; }
    private boolean isModifierRewardPools() { return section == Section.MODIFIER_ORDERS && special; }
    private boolean entriesEditable() {
        if (isIntroductionVariables() || isRewardWeightsPage()) return false;
        if (isIntroductionChildPage()) return introductionTemplateSupportsTextEditing(selectedIntroductionTemplate);
        return section == Section.ORDERS || section == Section.REWARDS || isPackingMachine()
                || isModifierRewardPools() || section == Section.INTRODUCTIONS;
    }
    private boolean introductionTemplateSupportsTextEditing(String templateId) {
        for (String row : introductionTemplates) {
            Map<String, String> values = OrderIntroductionEditorConfig.decode(row);
            if (templateId.equals(values.get("template_id"))) return true;
        }
        return false;
    }
    private AdminEditorLayout layout() {
        return new AdminEditorLayout(isSpecialRewards() || isIntroductionChildPage());
    }
    private int searchY() { return layout().searchY(); }
    private int listY() { return layout().listY(); }
    private int panelTop() { return layout().panelTop(); }
    private int panelHeight() { return layout().panelHeight(); }
    private int listPanelWidth() { return layout().listPanelWidth(); }
    private int listScrollbarX() { return layout().listScrollbarX(); }
    private int listContentRight() { return layout().listContentRight(); }
    private int listHeight() { return layout().listHeight(); }
    private int visibleListRows() { return layout().visibleListRows(); }
    private int formY() { return layout().formY(); }
    private int formTrackHeight() { return layout().formTrackHeight(); }
    private int visibleFormRows() { return layout().visibleFormRows(); }
    private int fieldInputOffset(FieldDef field) {
        return Math.min(190, Math.max(126, font.width(Component.translatable(field.label())) + 14));
    }

    private static boolean isCheckboxField(String key) {
        return "guaranteed".equals(key) || "fixed_quantity".equals(key)
                || "ticket_refresh_disabled".equals(key) || "lock_introduction".equals(key)
                || "general_rewards".equals(key) || "special_rewards".equals(key) || "experience_reward".equals(key);
    }

    private boolean isRewardFieldEnabled(String key) {
        if (section == Section.ORDERS) {
            if ("reward_pool".equals(key)) return Boolean.parseBoolean(draft.getOrDefault("special_rewards", "true"));
            if ("payout".equals(key)) return Boolean.parseBoolean(draft.getOrDefault("experience_reward", "true"));
        }
        if (section == Section.ORDERS && ("locked_introduction_template".equals(key)
                || "locked_introduction_content".equals(key))) {
            return Boolean.parseBoolean(draft.getOrDefault("lock_introduction", "false"));
        }
        if (isRewardWeightsPage()) return !"weight_pool_id".equals(key);
        if (section != Section.REWARDS) return true;
        if ("reward_preset".equals(key)) return presetEditor.loaded() && !presetEditor.pending();
        boolean fixed = Boolean.parseBoolean(draft.getOrDefault("fixed_quantity", "false"));
        if ("fixed_count".equals(key)) return fixed;
        if ("quantity".equals(key) || "amount".equals(key)) return !fixed;
        return true;
    }

    private void openDropdown(String key, int x, int anchorY, int width) {
        if (key.equals(dropdownKey)) { closeDropdown(); return; }
        positionDropdown(key, x, anchorY, width);
    }

    private void positionDropdown(String key, int x, int anchorY, int width) {
        dropdownKey = key;
        dropdownScroll = 0;
        dropdownX = x;
        dropdownWidth = width;
        int rows = Math.min(MAX_DROPDOWN_ROWS, dropdownOptions().size());
        int below = anchorY + 21;
        dropdownY = below + rows * 18 <= topPos + imageHeight - 8 ? below : anchorY - rows * 18;
    }
    private void closeDropdown() { handleScrollbarRelease(0); dropdownKey = null; dropdownScroll = 0; }
    private List<String> dropdownOptions() {
        if (dropdownKey == null) return List.of();
        if (isStationFilter(dropdownKey)) return stationDropdownOptions;
        if ("__editor_page".equals(dropdownKey)) return editorPages().stream().map(AdminEditorTabs.Tab::id).toList();
        if ("__animal_species".equals(dropdownKey)) return animalTemplates.speciesOptions();
        if ("__pool_category".equals(dropdownKey)) return rewardPoolNames();
        if ("__introduction_template".equals(dropdownKey)) return introductionTemplateIds();
        if ("__introduction_variable".equals(dropdownKey)) return AdminEditorOptions.INTRODUCTION_VARIABLES;
        return optionsFor(dropdownKey);
    }

    private static boolean isStationFilter(String key) {
        return "station_dimensions".equals(key) || "station_biomes".equals(key);
    }

    private void showStationOptions(String key, int x, int y, int width, boolean completing) {
        var connection = minecraft == null ? null : minecraft.getConnection();
        if (connection == null) return;
        var options = new java.util.TreeSet<String>();
        if ("station_dimensions".equals(key)) {
            connection.levels().forEach(level -> options.add(level.location().toString()));
        } else {
            var registry = connection.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
            registry.keySet().forEach(biome -> options.add(biome.toString()));
            registry.getTagNames().forEach(tag -> options.add("#" + tag.location()));
        }
        String value = draft.getOrDefault(key, "");
        String query = completing ? value.substring(value.lastIndexOf(',') + 1).trim().toLowerCase(Locale.ROOT) : "";
        stationDropdownOptions = options.stream().filter(id -> query.isEmpty() || id.contains(query)
                || dropdownDisplay(key, id).toLowerCase(Locale.ROOT).contains(query)).toList();
        completingStationOption = completing && !query.isEmpty();
        positionDropdown(key, x, y, width);
    }
    private List<String> optionsFor(String key) {
        if (section == Section.GLOBAL && globalPage == GlobalPage.WILD_STATIONS && "enabled".equals(key))
            return List.of("true", "false");
        if (section == Section.INTRODUCTIONS) {
            if ("introduction_layout".equals(key)) return OrderIntroductionEditorConfig.LAYOUTS.stream().sorted().toList();
            if ("introduction_enabled".equals(key)) return List.of("true", "false");
            if (key.equals("introduction_order_types") || key.equals("variant_order_types"))
                return AdminEditorOptions.introductionOrderTypes(orderTypeOptions);
            if (key.equals("introduction_cargo_types") || key.equals("variant_cargo_types"))
                return AdminEditorOptions.introductionCargoTypes(normalOrders, specialOrders);
            if (key.equals("introduction_cargo_templates") || key.equals("variant_cargo_templates"))
                return AdminEditorOptions.introductionCargoTemplates(cargoFiles);
            if (key.equals("variant_commissioners")) return commissionerIds(selectedIntroductionTemplate, false);
            if (key.equals("faction_commissioners")) return commissionerIds(selectedIntroductionTemplate, true);
        }
        if (section == Section.MODIFIER_ORDERS && "modifier_reward_pool_file".equals(key))
            return rewardPoolNames();
        if (section == Section.REWARDS && "reward_preset".equals(key))
            return presetEditor.presetsForItem(draft.getOrDefault("item", ""));
        if (section != Section.ORDERS) return List.of();
        return switch (key) {
            case "size" -> sizeOptions;
            case "templates" -> {
                List<String> options = new ArrayList<>(cargoFiles.size() + 1);
                options.add(noCargoTemplateOption());
                for (String file : cargoFiles) options.add(cargoFileOptionLabel(file));
                yield List.copyOf(options);
            }
            case "type" -> orderTypeOptions;
            case "locked_introduction_template" -> lockableIntroductionTemplateIds();
            case "locked_introduction_content" -> introductionContentIds(
                    draft.getOrDefault("locked_introduction_template", ""));
            case "reward_pool" -> {
                LinkedHashSet<String> options = new LinkedHashSet<>();
                options.add("auto");
                options.addAll(rewardPoolNames());
                yield List.copyOf(options);
            }
            default -> List.of();
        };
    }
    private void selectDropdownOption(String option) {
        if ("__editor_page".equals(dropdownKey)) {
            closeDropdown();
            selectEditorPage(option);
            return;
        }
        if ("__animal_species".equals(dropdownKey)) {
            animalTemplates.toggleSpecies(option);
            closeDropdown();
            rebuildWidgets();
            return;
        }
        if (isStationFilter(dropdownKey)) {
            draft.put(dropdownKey, AdminEditorOptions.selectSearchableCsvOption(
                    draft.getOrDefault(dropdownKey, ""), option, completingStationOption));
        } else if ("__pool_category".equals(dropdownKey)) {
            commitDraft();
            selectedRewardPool = option;
            selectFirstVisibleRaw();
            formScroll = 0;
            draftLoaded = false;
            searchQuery = "";
        } else if ("__introduction_template".equals(dropdownKey)) {
            commitDraft();
            selectedIntroductionTemplate = option;
            selectFirstVisibleRaw();
            formScroll = 0;
            draftLoaded = false;
            searchQuery = "";
        } else if ("__introduction_variable".equals(dropdownKey)) {
            String next = draft.getOrDefault("variant_body", "") + option;
            draft.put("variant_body", next);
            if (introductionBodyBox != null) introductionBodyBox.setValue(next);
        } else if ("templates".equals(dropdownKey)) {
            appendCargoTemplateOption(option);
        } else if ("locked_introduction_template".equals(dropdownKey)) {
            draft.put(dropdownKey, option);
            List<String> contents = introductionContentIds(option);
            draft.put("locked_introduction_content", contents.isEmpty() ? "" : contents.get(0));
        } else if ("modifier_reward_pool_file".equals(dropdownKey)) {
            draft.put(dropdownKey, rewardPoolFile(option));
        } else if (isAppendDropdownField(dropdownKey)) appendCsvOption(dropdownKey, option);
        else draft.put(dropdownKey, option);
        closeDropdown();
        rebuildWidgets();
    }

    private boolean isAppendDropdownField(String key) {
        return key != null && switch (key) {
            case "introduction_order_types", "introduction_cargo_types", "introduction_cargo_templates",
                    "variant_commissioners", "variant_order_types", "variant_cargo_types",
                    "variant_cargo_templates", "faction_commissioners" -> true;
            default -> false;
        };
    }

    private void appendCsvOption(String key, String option) {
        draft.put(key, AdminEditorOptions.appendCsv(draft.getOrDefault(key, ""), option));
    }

    private void appendCargoTemplateOption(String option) {
        if (noCargoTemplateOption().equals(option)) {
            draft.put("templates", "");
            return;
        }
        String selectedFile = cargoFileFromOption(option);
        draft.put("templates", AdminEditorOptions.appendWeightedCargoTemplate(
                draft.getOrDefault("templates", ""), selectedFile));
    }

    private void ensureLockedIntroductionDefaults() {
        String template = draft.getOrDefault("locked_introduction_template", "");
        List<String> templates = lockableIntroductionTemplateIds();
        if (!templates.contains(template)) template = templates.isEmpty() ? "" : templates.get(0);
        draft.put("locked_introduction_template", template);
        List<String> contents = introductionContentIds(template);
        String content = draft.getOrDefault("locked_introduction_content", "");
        if (!contents.contains(content)) content = contents.isEmpty() ? "" : contents.get(0);
        draft.put("locked_introduction_content", content);
    }
    private void switchSection(Section target) {
        if (section == target || !commitAnimalPage()) return;
        commitDraft(); section = target; special = false; animalOrdersPage = false; rewardPresetPage = false; rewardWeightsPage = false;
        if (target == Section.INTRODUCTIONS) selectFirstIntroductionTemplate();
        resetSelection();
        if (target == Section.REWARDS) presetEditor.open();
    }
    private void switchGlobalPage(GlobalPage target) {
        if (globalPage == target || !commitAnimalPage()) return;
        commitDraft();
        globalPage = target;
        resetSelection();
    }
    private void switchIntroductionPage(IntroductionPage page) {
        if (introductionPage == page) return;
        commitDraft();
        introductionPage = page;
        if (page != IntroductionPage.TEMPLATES) selectFirstIntroductionTemplate();
        resetSelection();
    }
    private void switchKind(boolean targetSpecial) {
        if (special == targetSpecial && !rewardPresetPage && !rewardWeightsPage) return;
        commitDraft(); special = targetSpecial; rewardPresetPage = false; rewardWeightsPage = false;
        if (isSpecialRewards()) selectFirstRewardPool();
        resetSelection();
    }
    private void switchOrderPage(boolean targetAnimal, boolean targetSpecial, boolean targetRoute) {
        if (!commitAnimalPage()) return;
        commitDraft();
        animalOrdersPage = targetAnimal;
        routeOrdersPage = targetRoute;
        special = targetSpecial;
        resetSelection();
    }
    private void resetSelection() {
        selectedRawIndex = listScroll = formScroll = 0;
        searchQuery = "";
        closeDropdown();
        draftLoaded = false;
        selectFirstVisibleRaw();
        rebuildWidgets();
    }
    private void addEntry() {
        if (!entriesEditable()) return;
        commitDraft();
        List<String> entries = currentRawList();
        String entry = defaultEntry();
        if (section == Section.INTRODUCTIONS && introductionPage == IntroductionPage.TEMPLATES) {
            introductionVariants.addAll(OrderIntroductionEditorConfig.extractVariants(List.of(entry)));
            introductionVariables.addAll(OrderIntroductionEditorConfig.extractVariables(List.of(entry)));
            introductionCommissioners.addAll(OrderIntroductionEditorConfig.extractCommissioners(List.of(entry)));
            introductionFactions.addAll(OrderIntroductionEditorConfig.extractFactions(List.of(entry)));
            entry = OrderIntroductionEditorConfig.withoutEditableTables(entry);
            selectedIntroductionTemplate = valueFromIntroduction(entry, "template_id", selectedIntroductionTemplate);
        }
        entries.add(entry);
        selectedRawIndex = entries.size() - 1;
        if (isSpecialRewards()) selectedRewardPool = poolOf(entry);
        listScroll = Math.max(0, visibleIndices().size() - visibleListRows());
        formScroll = 0; searchQuery = ""; draftLoaded = false;
        setStatus("screen.create_aerofreight.admin_editor.status_added", 0xFF85D7B1);
        rebuildWidgets();
    }
    private void duplicateEntry() {
        if (!entriesEditable()) return;
        commitDraft();
        List<String> entries = currentRawList();
        if (entries.isEmpty() || selectedRawIndex < 0 || selectedRawIndex >= entries.size()) return;
        if (isIntroductionTexts()) {
            String base = valueFromIntroduction(entries.get(selectedRawIndex), "variant_id", "variant") + "_copy";
            String newId = uniqueVariantId(selectedIntroductionTemplate, base);
            Map<String, String> values = new LinkedHashMap<>(OrderIntroductionEditorConfig.decode(entries.get(selectedRawIndex)));
            values.put("variant_id", newId);
            entries.add(selectedRawIndex + 1, OrderIntroductionEditorConfig.encode(values));
        } else if (isIntroductionCommissioners()) {
            duplicateIntroductionChild(entries, "commissioner_id",
                    uniqueCommissionerId(selectedIntroductionTemplate,
                            valueFromIntroduction(entries.get(selectedRawIndex), "commissioner_id", "client") + "_copy"));
        } else if (isIntroductionFactions()) {
            duplicateIntroductionChild(entries, "faction_id",
                    uniqueFactionId(selectedIntroductionTemplate,
                            valueFromIntroduction(entries.get(selectedRawIndex), "faction_id", "faction") + "_copy"));
        } else if (section == Section.INTRODUCTIONS) {
            String oldId = valueFromIntroduction(entries.get(selectedRawIndex), "template_id", "template");
            String newId = uniqueIntroductionId(oldId + "_copy");
            String duplicate = OrderIntroductionEditorConfig.withoutEditableTables(
                    OrderIntroductionEditorConfig.duplicate(entries.get(selectedRawIndex), newId));
            entries.add(selectedRawIndex + 1, duplicate);
            List<String> copiedVariants = copyIntroductionChildren(introductionVariants, oldId, newId);
            if (copiedVariants.isEmpty())
                copiedVariants.add(OrderIntroductionEditorConfig.newVariantEntry(newId, "default_request"));
            introductionVariants.addAll(copiedVariants);
            List<String> copiedVariables = copyIntroductionChildren(introductionVariables, oldId, newId);
            if (copiedVariables.isEmpty()) copiedVariables.addAll(OrderIntroductionEditorConfig.extractVariables(List.of(
                    OrderIntroductionEditorConfig.newTemplateEntry(newId))));
            introductionVariables.addAll(copiedVariables);
            List<String> copiedCommissioners = copyIntroductionChildren(introductionCommissioners, oldId, newId);
            if (copiedCommissioners.isEmpty())
                copiedCommissioners.add(OrderIntroductionEditorConfig.newCommissionerEntry(newId, "default_client"));
            introductionCommissioners.addAll(copiedCommissioners);
            List<String> copiedFactions = copyIntroductionChildren(introductionFactions, oldId, newId);
            if (copiedFactions.isEmpty())
                copiedFactions.add(OrderIntroductionEditorConfig.newFactionEntry(newId, "default_faction"));
            introductionFactions.addAll(copiedFactions);
            selectedIntroductionTemplate = newId;
        } else entries.add(selectedRawIndex + 1, entries.get(selectedRawIndex));
        selectedRawIndex++;
        searchQuery = ""; formScroll = 0; draftLoaded = false;
        setStatus("screen.create_aerofreight.admin_editor.status_duplicated", 0xFFFFD36A);
        rebuildWidgets();
    }
    private void deleteEntry() {
        if (!entriesEditable()) return;
        List<String> entries = currentRawList();
        if (entries.isEmpty() || selectedRawIndex < 0 || selectedRawIndex >= entries.size()) return;
        if (section == Section.INTRODUCTIONS && introductionPage == IntroductionPage.TEMPLATES) {
            String templateId = valueFromIntroduction(entries.get(selectedRawIndex), "template_id", "");
            if (introductionReferenceInUse(templateId, null)) {
                setStatus("screen.create_aerofreight.admin_editor.status_introduction_locked_by_order", 0xFFFF8F7A);
                return;
            }
        } else if (isIntroductionTexts()) {
            String contentId = valueFromIntroduction(entries.get(selectedRawIndex), "variant_id", "");
            if (introductionReferenceInUse(selectedIntroductionTemplate, contentId)) {
                setStatus("screen.create_aerofreight.admin_editor.status_introduction_locked_by_order", 0xFFFF8F7A);
                return;
            }
        }
        if (isSpecialRewards() && entriesForPool(selectedRewardPool).size() <= 1) {
            setStatus("screen.create_aerofreight.admin_editor.status_last_pool_reward", 0xFFFF8F7A);
            return;
        }
        if (isIntroductionChildPage() && entriesForSelectedIntroductionPage().size() <= 1) {
            String key = isIntroductionTexts() ? "screen.create_aerofreight.admin_editor.status_last_introduction"
                    : isIntroductionCommissioners() ? "screen.create_aerofreight.admin_editor.status_last_commissioner"
                    : "screen.create_aerofreight.admin_editor.status_last_faction";
            setStatus(key, 0xFFFF8F7A);
            return;
        }
        if (section == Section.INTRODUCTIONS && introductionPage == IntroductionPage.TEMPLATES) {
            String removedTemplate = valueFromIntroduction(entries.get(selectedRawIndex), "template_id", "");
            introductionVariants.removeIf(row -> removedTemplate.equals(valueFromIntroduction(row, "template_id", "")));
            introductionVariables.removeIf(row -> removedTemplate.equals(valueFromIntroduction(row, "template_id", "")));
            introductionCommissioners.removeIf(row -> removedTemplate.equals(valueFromIntroduction(row, "template_id", "")));
            introductionFactions.removeIf(row -> removedTemplate.equals(valueFromIntroduction(row, "template_id", "")));
        } else if (isIntroductionCommissioners()) {
            removeCommissionerReferences(valueFromIntroduction(entries.get(selectedRawIndex), "commissioner_id", ""));
        }
        if (isPackingMachine() && draftLoaded)
            packingTargetScore = value("packing_target_score", packingTargetScore);
        entries.remove(selectedRawIndex);
        selectedRawIndex = Math.max(0, Math.min(selectedRawIndex, entries.size() - 1));
        if (isSpecialRewards() && entriesForPool(selectedRewardPool).isEmpty()) selectFirstRewardPool();
        if (section == Section.INTRODUCTIONS && introductionPage == IntroductionPage.TEMPLATES) selectFirstIntroductionTemplate();
        selectFirstVisibleRaw();
        listScroll = Math.min(listScroll, maxListScroll());
        formScroll = 0; draftLoaded = false;
        setStatus("screen.create_aerofreight.admin_editor.status_deleted", 0xFFFF8F7A);
        rebuildWidgets();
    }

    private void duplicateIntroductionChild(List<String> entries, String idKey, String newId) {
        Map<String, String> values = new LinkedHashMap<>(OrderIntroductionEditorConfig.decode(entries.get(selectedRawIndex)));
        values.put(idKey, newId);
        entries.add(selectedRawIndex + 1, OrderIntroductionEditorConfig.encode(values));
    }

    private static List<String> copyIntroductionChildren(List<String> source, String oldTemplate, String newTemplate) {
        List<String> result = new ArrayList<>();
        for (String row : source) {
            Map<String, String> values = new LinkedHashMap<>(OrderIntroductionEditorConfig.decode(row));
            if (!oldTemplate.equals(values.get("template_id"))) continue;
            values.put("template_id", newTemplate);
            result.add(OrderIntroductionEditorConfig.encode(values));
        }
        return result;
    }

    private void removeCommissionerReferences(String commissionerId) {
        if (commissionerId.isBlank()) return;
        replaceCommissionerReferences(introductionVariants, "commissioners", commissionerId, "");
        replaceCommissionerReferences(introductionFactions, "commissioners", commissionerId, "*");
    }

    private void replaceCommissionerReferences(List<String> rows, String key, String commissionerId, String fallback) {
        for (int index = 0; index < rows.size(); index++) {
            Map<String, String> values = new LinkedHashMap<>(OrderIntroductionEditorConfig.decode(rows.get(index)));
            if (!selectedIntroductionTemplate.equals(values.get("template_id"))) continue;
            List<String> retained = new ArrayList<>();
            for (String piece : values.getOrDefault(key, "").split(","))
                if (!piece.trim().isEmpty() && !piece.trim().equals(commissionerId)) retained.add(piece.trim());
            values.put(key, retained.isEmpty() ? fallback : String.join(",", retained));
            rows.set(index, OrderIntroductionEditorConfig.encode(values));
        }
    }
    private void addRewardPool() {
        commitDraft();
        LinkedHashSet<String> existing = new LinkedHashSet<>(rewardPoolNames());
        String name = "new_pool";
        int suffix = 2;
        while (existing.contains(name)) name = "new_pool_" + suffix++;
        rewardPoolDefinitions.add(AdminEditorReferenceGraph.encodePoolDefinition(
                name, RewardPoolFileConfig.fileNameFor(name)));
        specialRewards.add(name + ":minecraft:iron_nugget=1.0,1.0");
        rewardPoolWeights.add(name + "|weight=0");
        selectedRewardPool = name;
        selectedRawIndex = specialRewards.size() - 1;
        searchQuery = ""; formScroll = 0; draftLoaded = false;
        setStatus("screen.create_aerofreight.admin_editor.status_pool_added", 0xFF85D7B1);
        rebuildWidgets();
    }
    private void deleteRewardPool() {
        if (!isSpecialRewards()) return;
        commitDraft();
        if (rewardPoolDefinitions.size() <= 1) {
            setStatus("screen.create_aerofreight.admin_editor.status_last_pool", 0xFFFF8F7A);
            return;
        }
        boolean usedByOrder = normalOrders.stream().anyMatch(row ->
                AdminEditorReferenceGraph.orderUsesRewardPool(row, selectedRewardPool))
                || specialOrders.stream().anyMatch(row ->
                AdminEditorReferenceGraph.orderUsesRewardPool(row, selectedRewardPool))
                || routeOrders.stream().anyMatch(row -> AdminEditorReferenceGraph.orderUsesRewardPool(row, selectedRewardPool));
        if (usedByOrder) {
            setStatus("screen.create_aerofreight.admin_editor.status_pool_used_by_order", 0xFFFF8F7A);
            return;
        }
        String file = rewardPoolFile(selectedRewardPool);
        if (modifierRewardPools.stream().anyMatch(row ->
                AdminEditorReferenceGraph.modifierUsesRewardPoolFile(row, file))) {
            setStatus("screen.create_aerofreight.admin_editor.status_pool_used_by_modifier", 0xFFFF8F7A);
            return;
        }
        specialRewards.removeIf(entry -> selectedRewardPool.equals(poolOf(entry)));
        rewardPoolWeights.removeIf(entry -> entry.startsWith(selectedRewardPool + "|weight="));
        rewardPoolDefinitions.removeIf(entry ->
                AdminEditorReferenceGraph.parsePoolDefinition(entry).id().equals(selectedRewardPool));
        selectFirstRewardPool();
        selectFirstVisibleRaw();
        listScroll = formScroll = 0; searchQuery = ""; draftLoaded = false;
        setStatus("screen.create_aerofreight.admin_editor.status_pool_deleted", 0xFFFF8F7A);
        rebuildWidgets();
    }
    private void renameSelectedRewardPool(String value) {
        draft.put("pool_name", value);
        String next = value.trim();
        if (next.isEmpty() || next.equals(selectedRewardPool) || next.indexOf(':') >= 0 || next.indexOf('|') >= 0) return;
        if (rewardPoolNames().stream().anyMatch(pool -> pool.equalsIgnoreCase(next)
                && !pool.equalsIgnoreCase(selectedRewardPool))) return;
        String previous = selectedRewardPool;
        for (int i = 0; i < rewardPoolWeights.size(); i++) {
            String row = rewardPoolWeights.get(i);
            if (row.startsWith(previous + "|weight=")) rewardPoolWeights.set(i, next + row.substring(previous.length()));
        }
        for (int index = 0; index < specialRewards.size(); index++) {
            String raw = specialRewards.get(index);
            if (previous.equals(poolOf(raw))) specialRewards.set(index, next + raw.substring(raw.indexOf(':')));
        }
        replaceOrderRewardPoolReferences(normalOrders, previous, next);
        replaceOrderRewardPoolReferences(specialOrders, previous, next);
        replaceOrderRewardPoolReferences(routeOrders, previous, next);
        List<String> renamedDefinitions = AdminEditorReferenceGraph.renamePoolDefinition(
                rewardPoolDefinitions, previous, next);
        rewardPoolDefinitions.clear();
        rewardPoolDefinitions.addAll(renamedDefinitions);
        selectedRewardPool = next;
    }

    private static void replaceOrderRewardPoolReferences(List<String> orders, String previous, String next) {
        for (int index = 0; index < orders.size(); index++) {
            orders.set(index, AdminEditorReferenceGraph.replaceOrderRewardPool(orders.get(index), previous, next));
        }
    }

    private static void replaceLockedIntroductionTemplateReferences(List<String> orders,
                                                                     String previous, String next) {
        for (int index = 0; index < orders.size(); index++) {
            Map<String, String> values = AdminEditorEntryCodec.parseOrder(orders.get(index));
            if (!Boolean.parseBoolean(values.getOrDefault("lock_introduction", "false"))
                    || !previous.equals(values.get("locked_introduction_template"))) continue;
            values.put("locked_introduction_template", next);
            orders.set(index, AdminEditorEntryCodec.serializeOrder(values));
        }
    }

    private static void replaceLockedIntroductionContentReferences(List<String> orders, String templateId,
                                                                    String previous, String next) {
        for (int index = 0; index < orders.size(); index++) {
            Map<String, String> values = AdminEditorEntryCodec.parseOrder(orders.get(index));
            if (!Boolean.parseBoolean(values.getOrDefault("lock_introduction", "false"))
                    || !templateId.equals(values.get("locked_introduction_template"))
                    || !previous.equals(values.get("locked_introduction_content"))) continue;
            values.put("locked_introduction_content", next);
            orders.set(index, AdminEditorEntryCodec.serializeOrder(values));
        }
    }

    private boolean introductionReferenceInUse(String templateId, String contentId) {
        return normalOrders.stream().anyMatch(row -> orderLocksIntroduction(row, templateId, contentId))
                || specialOrders.stream().anyMatch(row -> orderLocksIntroduction(row, templateId, contentId))
                || routeOrders.stream().anyMatch(row -> orderLocksIntroduction(row, templateId, contentId));
    }

    private static boolean orderLocksIntroduction(String row, String templateId, String contentId) {
        Map<String, String> values = AdminEditorEntryCodec.parseOrder(row);
        if (!Boolean.parseBoolean(values.getOrDefault("lock_introduction", "false"))
                || !templateId.equals(values.get("locked_introduction_template"))) return false;
        return contentId == null || contentId.equals(values.get("locked_introduction_content"));
    }
    private void resetDraft() {
        animalSpecies.clear(); animalSpecies.addAll(menu.snapshot().animalSpecies());
        availableAnimals.resetSelection();
        animalOrders.clear(); animalOrders.addAll(menu.snapshot().animalOrders());
        animalTemplates.resetSelection();
        restoreRouteSettings();
        normalOrders.clear(); normalOrders.addAll(originalNormal);
        specialOrders.clear(); specialOrders.addAll(originalSpecial);
        generalRewards.clear(); generalRewards.addAll(originalGeneral);
        specialRewards.clear(); specialRewards.addAll(originalRewards);
        rewardPoolDefinitions.clear(); rewardPoolDefinitions.addAll(originalRewardPoolDefinitions);
        rewardPoolWeights.clear(); rewardPoolWeights.addAll(originalRewardPoolWeights);
        packingInputs.clear(); packingInputs.addAll(originalPackingInputs);
        wildStationSettings.clear(); wildStationSettings.addAll(originalWildStationSettings);
        restoreCargoPlacement();
        modifierRewardPools.clear(); modifierRewardPools.addAll(originalModifierRewardPools);
        introductionTemplates.clear(); introductionTemplates.addAll(originalIntroductionTemplates);
        introductionVariants.clear(); introductionVariants.addAll(originalIntroductionVariants);
        introductionVariables.clear(); introductionVariables.addAll(originalIntroductionVariables);
        introductionCommissioners.clear(); introductionCommissioners.addAll(originalIntroductionCommissioners);
        introductionFactions.clear(); introductionFactions.addAll(originalIntroductionFactions);
        normalMinDistance = originalNormalMinDistance;
        normalMaxDistance = originalNormalMaxDistance;
        repeatDestinationChance = originalRepeatDestinationChance;
        maxOrderLifetime = originalMaxOrderLifetime;
        normalTicketCost = originalNormalTicketCost;
        specialTicketCost = originalSpecialTicketCost;
        packingTargetScore = originalPackingTargetScore;
        maxPlayerStations = originalMaxPlayerStations;
        maxActiveOrders = originalMaxActiveOrders;
        announcementMaxLength = originalAnnouncementMaxLength;
        announcementForbiddenWords = originalAnnouncementForbiddenWords;
        longHaulMinDistance = originalLongHaulMinDistance;
        longHaulMaxDistance = originalLongHaulMaxDistance;
        dedicatedLineMinDistance = originalDedicatedLineMinDistance;
        dedicatedLineMaxDistance = originalDedicatedLineMaxDistance;
        maxCollisionBreaks = originalMaxCollisionBreaks;
        minIntegrityMultiplier = originalMinIntegrityMultiplier;
        selectedRawIndex = listScroll = formScroll = 0;
        searchQuery = "";
        selectFirstRewardPool();
        selectFirstIntroductionTemplate();
        draftLoaded = false;
        setStatus("screen.create_aerofreight.admin_editor.status_reset", 0xFFFFD36A);
        rebuildWidgets();
    }
    private void publish() {
        if (!commitAnimalPage()) return;
        commitDraft();
        AdminOrderEditorService.Snapshot snapshot = new AdminOrderEditorService.Snapshot(
                List.copyOf(normalOrders), List.copyOf(specialOrders), List.copyOf(generalRewards),
                List.copyOf(specialRewards), List.copyOf(rewardPoolDefinitions),
                sizeOptions, orderTypeOptions, rewardPoolOptions(),
                parseInt(normalMinDistance, Integer.MIN_VALUE), parseInt(normalMaxDistance, Integer.MIN_VALUE),
                parseInt(repeatDestinationChance, Integer.MIN_VALUE), parseLong(maxOrderLifetime, -1L),
                parseInt(normalTicketCost, Integer.MIN_VALUE), parseInt(specialTicketCost, Integer.MIN_VALUE),
                parseInt(packingTargetScore, Integer.MIN_VALUE), List.copyOf(packingInputs),
                List.copyOf(wildStationSettings), List.of(), List.copyOf(cargoFiles),
                menu.snapshot().cargoFileDetails(),
                parseInt(maxPlayerStations, Integer.MIN_VALUE), parseInt(maxActiveOrders, Integer.MIN_VALUE),
                parseInt(announcementMaxLength, Integer.MIN_VALUE), splitCommaSeparated(announcementForbiddenWords),
                List.copyOf(modifierRewardPools), rewardPoolFiles(), rewardPresetOptions.stream()
                        .filter(value -> !value.isBlank()).toList(),
                parseInt(longHaulMinDistance, Integer.MIN_VALUE), parseInt(longHaulMaxDistance, Integer.MIN_VALUE),
                parseInt(dedicatedLineMinDistance, Integer.MIN_VALUE), parseInt(dedicatedLineMaxDistance, Integer.MIN_VALUE),
                parseInt(maxCollisionBreaks, Integer.MIN_VALUE), parseDouble(minIntegrityMultiplier, Double.NaN),
                List.copyOf(introductionTemplates), List.copyOf(introductionVariants),
                List.copyOf(introductionVariables), List.copyOf(introductionCommissioners),
                List.copyOf(introductionFactions), List.copyOf(rewardPoolWeights), List.copyOf(animalSpecies), List.copyOf(animalOrders),
                List.copyOf(cargoPlacement.values()), List.copyOf(routeOrders), new AdminOrderEditorService.RouteSettings(
                        routeParameter(0), routeParameter(1), routeParameter(2), routeParameter(3), routeParameter(4)));
        PacketDistributor.sendToServer(new AdminOrderEditorPublishPayload(AdminOrderEditorService.encode(snapshot)));
        setStatus("screen.create_aerofreight.admin_editor.status_publishing", 0xFF78DCE8);
    }
    private void setStatus(String key, int color) { status = Component.translatable(key).getString(); statusColor = color; }
    private boolean commitAnimalPage() {
        AnimalOrderEditorPage animals = animalPage();
        return animals == null || animals.commit();
    }

    private List<String> currentRawList() {
        if (animalPage() != null) return List.of();
        if (section == Section.ORDERS) return routeOrdersPage ? routeOrders : special ? specialOrders : normalOrders;
        if (isRewardWeightsPage()) return rewardPoolWeights;
        if (section == Section.REWARDS) return special ? specialRewards : generalRewards;
        if (section == Section.GLOBAL) return switch (globalPage) {
            case PARAMETERS -> globalRows;
            case ROUTE_SETTINGS -> List.of("route_settings");
            case ANNOUNCEMENTS -> announcementRows;
            case WILD_STATIONS -> wildStationSettings;
            case CARGO_FILES -> cargoFiles;
            case ORDER_MACHINE -> orderMachineRows;
            case PACKING_MACHINE -> packingInputs;
            case AVAILABLE_ANIMALS -> List.of();
        };
        if (section == Section.MODIFIER_ORDERS) return special ? modifierRewardPools : modifierGeneralRows;
        return switch (introductionPage) {
            case TEMPLATES -> introductionTemplates;
            case TEXTS -> introductionVariants;
            case VARIABLES -> introductionVariables;
            case COMMISSIONERS -> introductionCommissioners;
            case FACTIONS -> introductionFactions;
        };
    }
    private String defaultEntry() {
        if (section == Section.ORDERS)
            return "new_order|cargo=random|size=random|type=normal|rewardPool=auto|chance=1.0|destination=auto|mindistance=auto|maxdistance=auto|payout=0";
        if (section == Section.REWARDS)
            return special ? selectedRewardPool + ":minecraft:iron_nugget=1.0,1.0" : "minecraft:emerald=0.4";
        if (isModifierRewardPools()) {
            List<String> files = rewardPoolFiles();
            String file = files.isEmpty() ? "missing.toml" : files.get(0);
            return "new_modifier|score=0|rewardPool=" + file;
        }
        if (isPackingMachine()) return "minecraft:wheat=1";
        if (section == Section.INTRODUCTIONS) {
            return switch (introductionPage) {
                case TEXTS -> OrderIntroductionEditorConfig.newVariantEntry(
                        selectedIntroductionTemplate, uniqueVariantId(selectedIntroductionTemplate, "new_variant"));
                case VARIABLES -> throw new IllegalStateException("变量设置条目固定，不能新增");
                case COMMISSIONERS -> OrderIntroductionEditorConfig.newCommissionerEntry(
                        selectedIntroductionTemplate, uniqueCommissionerId(selectedIntroductionTemplate, "new_client"));
                case FACTIONS -> OrderIntroductionEditorConfig.newFactionEntry(
                        selectedIntroductionTemplate, uniqueFactionId(selectedIntroductionTemplate, "new_faction"));
                case TEMPLATES -> OrderIntroductionEditorConfig.newTemplateEntry(uniqueIntroductionId("new_template"));
            };
        }
        return "settings";
    }
    private void loadDraft() {
        draft.clear();
        List<String> entries = currentRawList();
        if (!entries.isEmpty()) {
            if (selectedRawIndex < 0 || selectedRawIndex >= entries.size() || !visibleIndices().contains(selectedRawIndex))
                selectFirstVisibleRaw();
            if (selectedRawIndex >= 0 && selectedRawIndex < entries.size()) {
                if (section == Section.ORDERS) parseOrder(entries.get(selectedRawIndex));
                else if (isRewardWeightsPage()) {
                    String[] row = entries.get(selectedRawIndex).split("\\|weight=", 2);
                    draft.put("weight_pool_id", row[0]);
                    draft.put("pool_weight", row.length == 2 ? row[1] : "0");
                }
                else if (section == Section.REWARDS && special) parseSpecialReward(entries.get(selectedRawIndex));
                else if (section == Section.REWARDS) parseGeneralReward(entries.get(selectedRawIndex));
                else if (section == Section.GLOBAL) {
                    if (globalPage == GlobalPage.PARAMETERS) loadGlobalDraft();
                    else if (globalPage == GlobalPage.ROUTE_SETTINGS) draft.putAll(routeParameters);
                    else if (globalPage == GlobalPage.ANNOUNCEMENTS) loadAnnouncementDraft();
                    else if (globalPage == GlobalPage.WILD_STATIONS) parseWildStation(entries.get(selectedRawIndex));
                    else if (globalPage == GlobalPage.CARGO_FILES) loadCargoFileDraft(entries.get(selectedRawIndex));
                    else if (globalPage == GlobalPage.ORDER_MACHINE) loadOrderMachineDraft();
                    else if (globalPage == GlobalPage.PACKING_MACHINE) parsePackingInput(entries.get(selectedRawIndex));
                }
                else if (section == Section.MODIFIER_ORDERS && special)
                    parseModifierRewardPool(entries.get(selectedRawIndex));
                else if (section == Section.MODIFIER_ORDERS) loadModifierGeneralDraft();
                else if (section == Section.INTRODUCTIONS) {
                    switch (introductionPage) {
                        case TEXTS -> parseIntroductionVariant(entries.get(selectedRawIndex));
                        case VARIABLES -> parseIntroductionVariable(entries.get(selectedRawIndex));
                        case COMMISSIONERS -> parseIntroductionCommissioner(entries.get(selectedRawIndex));
                        case FACTIONS -> parseIntroductionFaction(entries.get(selectedRawIndex));
                        case TEMPLATES -> parseIntroduction(entries.get(selectedRawIndex));
                    }
                }
            }
        }
        draftLoaded = true;
    }
    private void commitDraft() {
        if (isRewardPresetPage() || animalPage() != null) return;
        List<String> entries = currentRawList();
        if (!draftLoaded || entries.isEmpty() || selectedRawIndex < 0 || selectedRawIndex >= entries.size()) return;
        if (section == Section.GLOBAL) {
            if (globalPage == GlobalPage.PARAMETERS) {
                normalMinDistance = value("normal_min_distance", normalMinDistance);
                normalMaxDistance = value("normal_max_distance", normalMaxDistance);
                repeatDestinationChance = value("repeat_destination_chance", repeatDestinationChance);
                maxOrderLifetime = value("max_order_lifetime", maxOrderLifetime);
                maxPlayerStations = value("max_player_stations", maxPlayerStations);
                maxActiveOrders = value("max_active_orders", maxActiveOrders);
            } else if (globalPage == GlobalPage.ROUTE_SETTINGS) {
                routeParameters.replaceAll((key, current) -> value(key, current));
            } else if (globalPage == GlobalPage.ANNOUNCEMENTS) {
                announcementMaxLength = value("announcement_max_length", announcementMaxLength);
                announcementForbiddenWords = draft.getOrDefault("announcement_forbidden_words", announcementForbiddenWords);
            } else if (globalPage == GlobalPage.WILD_STATIONS) {
                entries.set(selectedRawIndex, serializeWildStation());
            } else if (globalPage == GlobalPage.CARGO_FILES) {
                String file = CargoPlacementConfig.fileKey(entries.get(selectedRawIndex));
                String rule = AdminEditorEntryCodec.serializeCargoPlacement(draft);
                if (rule.isEmpty()) cargoPlacement.remove(file);
                else cargoPlacement.put(file, rule);
            } else if (globalPage == GlobalPage.ORDER_MACHINE) {
                normalTicketCost = value("normal_ticket_cost", normalTicketCost);
                specialTicketCost = value("special_ticket_cost", specialTicketCost);
            } else if (globalPage == GlobalPage.PACKING_MACHINE) {
                packingTargetScore = value("packing_target_score", packingTargetScore);
                entries.set(selectedRawIndex, serializeDraft());
            }
            return;
        }
        if (section == Section.MODIFIER_ORDERS && !special) {
            longHaulMinDistance = value("long_haul_min_distance", longHaulMinDistance);
            longHaulMaxDistance = value("long_haul_max_distance", longHaulMaxDistance);
            dedicatedLineMinDistance = value("dedicated_line_min_distance", dedicatedLineMinDistance);
            dedicatedLineMaxDistance = value("dedicated_line_max_distance", dedicatedLineMaxDistance);
            maxCollisionBreaks = value("max_collision_breaks", maxCollisionBreaks);
            minIntegrityMultiplier = value("min_integrity_multiplier", minIntegrityMultiplier);
            return;
        }
        if (isPackingMachine()) packingTargetScore = value("packing_target_score", packingTargetScore);
        entries.set(selectedRawIndex, serializeDraft());
    }
    private String serializeDraft() {
        if (isRewardWeightsPage()) return draft.getOrDefault("weight_pool_id", "") + "|weight=" + value("pool_weight", "0");
        if (isModifierRewardPools()) return AdminEditorEntryCodec.serializeModifierRewardPool(draft);
        if (isPackingMachine()) return AdminEditorEntryCodec.serializePackingInput(draft);
        if (section == Section.INTRODUCTIONS) return switch (introductionPage) {
            case TEXTS -> serializeIntroductionVariant();
            case VARIABLES -> serializeIntroductionVariable();
            case COMMISSIONERS -> serializeIntroductionCommissioner();
            case FACTIONS -> serializeIntroductionFaction();
            case TEMPLATES -> serializeIntroduction();
        };
        if (section == Section.REWARDS) {
            if (!special) return AdminEditorEntryCodec.serializeGeneralReward(draft);
            return AdminEditorEntryCodec.serializeSpecialReward(draft, selectedRewardPool);
        }
        return AdminEditorEntryCodec.serializeOrder(draft);
    }
    private String value(String key, String fallback) {
        String value = draft.get(key);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static int parseInt(String value, int fallback) {
        try { return Integer.parseInt(value.trim()); } catch (RuntimeException ignored) { return fallback; }
    }

    private static long parseLong(String value, long fallback) {
        try { return Long.parseLong(value.trim()); } catch (RuntimeException ignored) { return fallback; }
    }

    private static double parseDouble(String value, double fallback) {
        try {
            double parsed = Double.parseDouble(value.trim());
            return Double.isFinite(parsed) ? parsed : fallback;
        } catch (RuntimeException ignored) { return fallback; }
    }

    private String noCargoTemplateOption() {
        return Component.translatable("screen.create_aerofreight.admin_editor.no_cargo_template").getString();
    }

    private String cargoFileOptionLabel(String file) {
        return CargoTemplateOptionFormatter.label(file, cargoFileSizes,
                Component.translatable("screen.create_aerofreight.admin_editor.cargo_size_unknown").getString());
    }

    private String cargoFileFromOption(String option) {
        return CargoTemplateOptionFormatter.rawFile(option, cargoFiles, cargoFileSizes,
                Component.translatable("screen.create_aerofreight.admin_editor.cargo_size_unknown").getString());
    }

    private void loadCargoFileDraft(String file) {
        draft.put("cargo_file", file);
        String size = cargoFileSizes.getOrDefault(file, "unknown");
        draft.put("cargo_size", "unknown".equals(size)
                ? Component.translatable("screen.create_aerofreight.admin_editor.cargo_size_unknown").getString()
                : size);
        String rule = cargoPlacement.get(CargoPlacementConfig.fileKey(file));
        if (rule != null) {
            var fields = AdminEditorEntryCodec.parseWildStation(rule);
            draft.put("station_dimensions", fields.getOrDefault("station_dimensions", ""));
            draft.put("station_biomes", fields.getOrDefault("station_biomes", ""));
        }
    }

    private void restoreCargoPlacement() {
        cargoPlacement.clear();
        for (String rule : menu.snapshot().cargoPlacement()) {
            String file = CargoPlacementConfig.entryKey(rule);
            if (!file.isEmpty()) cargoPlacement.putIfAbsent(file, rule);
        }
    }

    private static List<String> mergeWildStationSettings(List<String> files, List<String> configured) {
        Map<String, String> byFile = new LinkedHashMap<>();
        for (String raw : configured) {
            int separator = raw.indexOf('|');
            String file = (separator < 0 ? raw : raw.substring(0, separator)).trim();
            if (!file.isBlank()) byFile.putIfAbsent(file, raw);
        }
        List<String> result = new ArrayList<>();
        for (String file : files) {
            String raw = byFile.get(file);
            if (raw == null) raw = file + "|enabled=false|minimumDistance=512|chance=1.0";
            else if (!raw.toLowerCase(Locale.ROOT).contains("|enabled="))
                raw = file + "|enabled=true" + (raw.length() > file.length() ? raw.substring(file.length()) : "");
            result.add(raw);
        }
        return List.copyOf(result);
    }

    private void loadGlobalDraft() {
        draft.put("normal_min_distance", normalMinDistance);
        draft.put("normal_max_distance", normalMaxDistance);
        draft.put("repeat_destination_chance", repeatDestinationChance);
        draft.put("max_order_lifetime", maxOrderLifetime);
        draft.put("max_player_stations", maxPlayerStations);
        draft.put("max_active_orders", maxActiveOrders);
    }

    private int routeParameter(int index) {
        return parseInt(routeParameters.get(ROUTE_PARAMETERS.get(index)), Integer.MIN_VALUE);
    }

    private void restoreRouteSettings() {
        routeOrders.clear();
        routeOrders.addAll(menu.snapshot().routeOrders());
        var settings = menu.snapshot().routeSettings();
        int[] values = {settings.ownerLimit(), settings.minLeg(), settings.maxLeg(), settings.total(), settings.directionLimit()};
        for (int index = 0; index < values.length; index++)
            routeParameters.put(ROUTE_PARAMETERS.get(index), Integer.toString(values[index]));
    }

    private void loadAnnouncementDraft() {
        draft.put("announcement_max_length", announcementMaxLength);
        draft.put("announcement_forbidden_words", announcementForbiddenWords);
    }

    private void parseWildStation(String raw) {
        draft.putAll(AdminEditorEntryCodec.parseWildStation(raw));
    }

    private String serializeWildStation() {
        return AdminEditorEntryCodec.serializeWildStation(draft);
    }

    private void loadOrderMachineDraft() {
        draft.put("normal_ticket_cost", normalTicketCost);
        draft.put("special_ticket_cost", specialTicketCost);
    }

    private void loadModifierGeneralDraft() {
        draft.put("long_haul_min_distance", longHaulMinDistance);
        draft.put("long_haul_max_distance", longHaulMaxDistance);
        draft.put("dedicated_line_min_distance", dedicatedLineMinDistance);
        draft.put("dedicated_line_max_distance", dedicatedLineMaxDistance);
        draft.put("max_collision_breaks", maxCollisionBreaks);
        draft.put("min_integrity_multiplier", minIntegrityMultiplier);
    }

    private void parseModifierRewardPool(String raw) {
        List<String> files = rewardPoolFiles();
        String fallback = files.isEmpty() ? "" : files.get(0);
        draft.putAll(AdminEditorEntryCodec.parseModifierRewardPool(raw, fallback));
    }

    private void parsePackingInput(String raw) {
        draft.putAll(AdminEditorEntryCodec.parsePackingInput(raw));
        draft.put("packing_target_score", packingTargetScore);
    }

    private void parseIntroduction(String raw) {
        Map<String, String> values = OrderIntroductionEditorConfig.decode(raw);
        draft.put("introduction_id", values.getOrDefault("template_id", ""));
        draft.put("introduction_name", values.getOrDefault("display_name", ""));
        draft.put("introduction_layout", values.getOrDefault("layout", "client_profile"));
        draft.put("introduction_accent", values.getOrDefault("accent_color", "#D0A85C"));
        draft.put("introduction_secondary", values.getOrDefault("secondary_color", "#49636B"));
        draft.put("introduction_enabled", values.getOrDefault("enabled", "true"));
        draft.put("introduction_order_types", values.getOrDefault("order_types", "*"));
        draft.put("introduction_cargo_types", values.getOrDefault("cargo_types", "*"));
        draft.put("introduction_cargo_templates", values.getOrDefault("cargo_templates", "*"));
        draft.put("introduction_weight", values.getOrDefault("weight", "1"));
    }

    private String serializeIntroduction() {
        List<String> entries = currentRawList();
        Map<String, String> values = new LinkedHashMap<>(OrderIntroductionEditorConfig.decode(entries.get(selectedRawIndex)));
        String previousId = values.getOrDefault("template_id", "");
        String nextId = value("introduction_id", "new_template");
        values.put("template_id", nextId);
        values.put("display_name", value("introduction_name", "新订单样板"));
        values.put("layout", value("introduction_layout", "client_profile"));
        values.put("accent_color", value("introduction_accent", "#D0A85C"));
        values.put("secondary_color", value("introduction_secondary", "#49636B"));
        values.put("enabled", value("introduction_enabled", "true"));
        values.put("order_types", value("introduction_order_types", "*"));
        values.put("cargo_types", value("introduction_cargo_types", "*"));
        values.put("cargo_templates", value("introduction_cargo_templates", "*"));
        values.put("weight", value("introduction_weight", "1"));
        if (!previousId.equals(nextId)) {
            renameIntroductionTemplateReferences(introductionVariants, previousId, nextId);
            renameIntroductionTemplateReferences(introductionVariables, previousId, nextId);
            renameIntroductionTemplateReferences(introductionCommissioners, previousId, nextId);
            renameIntroductionTemplateReferences(introductionFactions, previousId, nextId);
            replaceLockedIntroductionTemplateReferences(normalOrders, previousId, nextId);
            replaceLockedIntroductionTemplateReferences(specialOrders, previousId, nextId);
            replaceLockedIntroductionTemplateReferences(routeOrders, previousId, nextId);
            if (previousId.equals(selectedIntroductionTemplate)) selectedIntroductionTemplate = nextId;
        }
        return OrderIntroductionEditorConfig.encode(values);
    }

    private static void renameIntroductionTemplateReferences(List<String> rows, String previousId, String nextId) {
        for (int index = 0; index < rows.size(); index++) {
            Map<String, String> values = new LinkedHashMap<>(OrderIntroductionEditorConfig.decode(rows.get(index)));
            if (!previousId.equals(values.get("template_id"))) continue;
            values.put("template_id", nextId);
            rows.set(index, OrderIntroductionEditorConfig.encode(values));
        }
    }

    private void parseIntroductionVariant(String raw) {
        Map<String, String> values = OrderIntroductionEditorConfig.decode(raw);
        draft.put("variant_id", values.getOrDefault("variant_id", ""));
        draft.put("variant_title", values.getOrDefault("title", "货运委托"));
        draft.put("variant_signature", values.getOrDefault("signature", "${commissioner} · ${faction}"));
        draft.put("variant_commissioners", values.getOrDefault("commissioners", ""));
        draft.put("variant_order_types", values.getOrDefault("order_types", "*"));
        draft.put("variant_cargo_types", values.getOrDefault("cargo_types", "*"));
        draft.put("variant_cargo_templates", values.getOrDefault("cargo_templates", "*"));
        draft.put("variant_sizes", values.getOrDefault("sizes", "*"));
        draft.put("variant_min_distance", values.getOrDefault("min_distance", "0"));
        draft.put("variant_max_distance", values.getOrDefault("max_distance", "30000000"));
        draft.put("variant_weight", values.getOrDefault("weight", "1"));
        draft.put("variant_body", values.getOrDefault("body", ""));
    }

    private String serializeIntroductionVariant() {
        Map<String, String> values = new LinkedHashMap<>(OrderIntroductionEditorConfig.decode(
                introductionVariants.get(selectedRawIndex)));
        String previousId = values.getOrDefault("variant_id", "");
        String nextId = value("variant_id", "new_variant");
        values.put("template_id", selectedIntroductionTemplate);
        values.put("variant_id", nextId);
        values.put("title", value("variant_title", "货运委托"));
        values.put("signature", value("variant_signature", "${commissioner} · ${faction}"));
        values.put("commissioners", draft.getOrDefault("variant_commissioners", "").trim());
        values.put("order_types", value("variant_order_types", "*"));
        values.put("cargo_types", value("variant_cargo_types", "*"));
        values.put("cargo_templates", value("variant_cargo_templates", "*"));
        values.put("sizes", value("variant_sizes", "*"));
        values.put("min_distance", value("variant_min_distance", "0"));
        values.put("max_distance", value("variant_max_distance", "30000000"));
        values.put("weight", value("variant_weight", "1"));
        values.put("body", draft.getOrDefault("variant_body", ""));
        if (!previousId.equals(nextId)) {
            replaceLockedIntroductionContentReferences(normalOrders, selectedIntroductionTemplate, previousId, nextId);
            replaceLockedIntroductionContentReferences(specialOrders, selectedIntroductionTemplate, previousId, nextId);
            replaceLockedIntroductionContentReferences(routeOrders, selectedIntroductionTemplate, previousId, nextId);
        }
        return OrderIntroductionEditorConfig.encode(values);
    }

    private void parseIntroductionVariable(String raw) {
        Map<String, String> values = OrderIntroductionEditorConfig.decode(raw);
        draft.put("variable_value", values.getOrDefault("value", ""));
    }

    private String serializeIntroductionVariable() {
        Map<String, String> values = new LinkedHashMap<>(OrderIntroductionEditorConfig.decode(
                introductionVariables.get(selectedRawIndex)));
        values.put("template_id", selectedIntroductionTemplate);
        values.put("value", draft.getOrDefault("variable_value", ""));
        return OrderIntroductionEditorConfig.encode(values);
    }

    private void parseIntroductionCommissioner(String raw) {
        Map<String, String> values = OrderIntroductionEditorConfig.decode(raw);
        draft.put("commissioner_id", values.getOrDefault("commissioner_id", ""));
        draft.put("commissioner_name", values.getOrDefault("name", "匿名委托人"));
        draft.put("commissioner_weight", values.getOrDefault("weight", "1"));
        draft.put("commissioner_avatar", values.getOrDefault("avatar", "initial"));
    }

    private String serializeIntroductionCommissioner() {
        Map<String, String> values = new LinkedHashMap<>(OrderIntroductionEditorConfig.decode(
                introductionCommissioners.get(selectedRawIndex)));
        String previousId = values.getOrDefault("commissioner_id", "");
        String nextId = value("commissioner_id", "new_client");
        values.put("template_id", selectedIntroductionTemplate);
        values.put("commissioner_id", nextId);
        values.put("name", value("commissioner_name", "匿名委托人"));
        values.put("weight", value("commissioner_weight", "1"));
        values.put("avatar", value("commissioner_avatar", "initial"));
        if (!previousId.equals(nextId)) renameCommissionerReferences(previousId, nextId);
        return OrderIntroductionEditorConfig.encode(values);
    }

    private void parseIntroductionFaction(String raw) {
        Map<String, String> values = OrderIntroductionEditorConfig.decode(raw);
        draft.put("faction_id", values.getOrDefault("faction_id", ""));
        draft.put("faction_name", values.getOrDefault("name", "自由货运委托人"));
        draft.put("faction_weight", values.getOrDefault("weight", "1"));
        draft.put("faction_commissioners", values.getOrDefault("commissioners", "*"));
    }

    private String serializeIntroductionFaction() {
        Map<String, String> values = new LinkedHashMap<>(OrderIntroductionEditorConfig.decode(
                introductionFactions.get(selectedRawIndex)));
        values.put("template_id", selectedIntroductionTemplate);
        values.put("faction_id", value("faction_id", "new_faction"));
        values.put("name", value("faction_name", "新派系"));
        values.put("weight", value("faction_weight", "1"));
        values.put("commissioners", value("faction_commissioners", "*"));
        return OrderIntroductionEditorConfig.encode(values);
    }

    private void renameCommissionerReferences(String previousId, String nextId) {
        replaceCsvReference(introductionVariants, "commissioners", previousId, nextId);
        replaceCsvReference(introductionFactions, "commissioners", previousId, nextId);
    }

    private void replaceCsvReference(List<String> rows, String key, String previousId, String nextId) {
        for (int index = 0; index < rows.size(); index++) {
            Map<String, String> values = new LinkedHashMap<>(OrderIntroductionEditorConfig.decode(rows.get(index)));
            if (!selectedIntroductionTemplate.equals(values.get("template_id"))) continue;
            List<String> replaced = new ArrayList<>();
            for (String piece : values.getOrDefault(key, "").split(",")) {
                String current = piece.trim();
                if (!current.isEmpty()) replaced.add(current.equals(previousId) ? nextId : current);
            }
            values.put(key, String.join(",", replaced));
            rows.set(index, OrderIntroductionEditorConfig.encode(values));
        }
    }

    private String uniqueIntroductionId(String base) {
        String normalized = base == null || base.isBlank() ? "new_template" : base.trim();
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        for (String row : introductionTemplates)
            ids.add(valueFromIntroduction(row, "template_id", "").toLowerCase(Locale.ROOT));
        String candidate = normalized;
        int suffix = 2;
        while (ids.contains(candidate.toLowerCase(Locale.ROOT))) candidate = normalized + "_" + suffix++;
        return candidate;
    }

    private String uniqueVariantId(String templateId, String base) {
        String normalized = base == null || base.isBlank() ? "new_variant" : base.trim();
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        for (String row : introductionVariants) {
            if (!templateId.equals(valueFromIntroduction(row, "template_id", ""))) continue;
            ids.add(valueFromIntroduction(row, "variant_id", "").toLowerCase(Locale.ROOT));
        }
        String candidate = normalized;
        int suffix = 2;
        while (ids.contains(candidate.toLowerCase(Locale.ROOT))) candidate = normalized + "_" + suffix++;
        return candidate;
    }

    private String uniqueCommissionerId(String templateId, String base) {
        return uniqueChildId(introductionCommissioners, templateId, "commissioner_id", base, "new_client");
    }

    private String uniqueFactionId(String templateId, String base) {
        return uniqueChildId(introductionFactions, templateId, "faction_id", base, "new_faction");
    }

    private static String uniqueChildId(List<String> rows, String templateId, String key,
                                        String base, String fallback) {
        String normalized = base == null || base.isBlank() ? fallback : base.trim();
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        for (String row : rows) {
            if (!templateId.equals(valueFromIntroduction(row, "template_id", ""))) continue;
            ids.add(valueFromIntroduction(row, key, "").toLowerCase(Locale.ROOT));
        }
        String candidate = normalized;
        int suffix = 2;
        while (ids.contains(candidate.toLowerCase(Locale.ROOT))) candidate = normalized + "_" + suffix++;
        return candidate;
    }

    private static String valueFromIntroduction(String raw, String key, String fallback) {
        try { return OrderIntroductionEditorConfig.decode(raw).getOrDefault(key, fallback); }
        catch (RuntimeException ignored) { return fallback; }
    }

    private void parseOrder(String raw) {
        draft.putAll(AdminEditorEntryCodec.parseOrder(raw));
    }
    private void parseGeneralReward(String raw) {
        draft.putAll(AdminEditorEntryCodec.parseGeneralReward(raw));
    }
    private void parseSpecialReward(String raw) {
        AdminEditorEntryCodec.SpecialReward parsed = AdminEditorEntryCodec.parseSpecialReward(raw, selectedRewardPool);
        selectedRewardPool = parsed.pool();
        draft.putAll(parsed.values());
    }
    private List<FieldDef> fieldDefinitions() {
        return animalPage() != null ? List.of() : AdminEditorFieldCatalog.fields(fieldPage());
    }

    private AdminEditorFieldCatalog.Page fieldPage() {
        if (section == Section.GLOBAL) {
            return switch (globalPage) {
                case PARAMETERS -> AdminEditorFieldCatalog.Page.GLOBAL_PARAMETERS;
                case ROUTE_SETTINGS -> AdminEditorFieldCatalog.Page.ROUTE_SETTINGS;
                case ANNOUNCEMENTS -> AdminEditorFieldCatalog.Page.ANNOUNCEMENTS;
                case WILD_STATIONS -> AdminEditorFieldCatalog.Page.WILD_STATIONS;
                case CARGO_FILES -> AdminEditorFieldCatalog.Page.CARGO_FILES;
                case ORDER_MACHINE -> AdminEditorFieldCatalog.Page.ORDER_MACHINE;
                case PACKING_MACHINE -> AdminEditorFieldCatalog.Page.PACKING_MACHINE;
                case AVAILABLE_ANIMALS -> throw new IllegalStateException("Available animal fields use the species editor");
            };
        }
        if (section == Section.INTRODUCTIONS) {
            return switch (introductionPage) {
                case TEMPLATES -> AdminEditorFieldCatalog.Page.INTRODUCTION_TEMPLATES;
                case TEXTS -> AdminEditorFieldCatalog.Page.INTRODUCTION_TEXTS;
                case VARIABLES -> AdminEditorFieldCatalog.Page.INTRODUCTION_VARIABLES;
                case COMMISSIONERS -> AdminEditorFieldCatalog.Page.INTRODUCTION_COMMISSIONERS;
                case FACTIONS -> AdminEditorFieldCatalog.Page.INTRODUCTION_FACTIONS;
            };
        }
        if (section == Section.MODIFIER_ORDERS) {
            return special ? AdminEditorFieldCatalog.Page.MODIFIER_REWARD_POOLS
                    : AdminEditorFieldCatalog.Page.MODIFIER_GENERAL;
        }
        if (section == Section.REWARDS) {
            if (isRewardWeightsPage()) return AdminEditorFieldCatalog.Page.POOL_WEIGHTS;
            return special ? AdminEditorFieldCatalog.Page.SPECIAL_REWARDS
                    : AdminEditorFieldCatalog.Page.GENERAL_REWARDS;
        }
        if (routeOrdersPage) return AdminEditorFieldCatalog.Page.ROUTE_ORDERS;
        return special ? AdminEditorFieldCatalog.Page.SPECIAL_ORDERS
                : AdminEditorFieldCatalog.Page.ORDERS;
    }
    private List<Integer> visibleIndices() {
        List<String> entries = currentRawList();
        String query = searchQuery.trim().toLowerCase(Locale.ROOT);
        List<Integer> result = new ArrayList<>();
        for (int index = 0; index < entries.size(); index++) {
            String raw = entries.get(index);
            if (isSpecialRewards() && !selectedRewardPool.equals(poolOf(raw))) continue;
            if (isIntroductionChildPage() && !selectedIntroductionTemplate.equals(
                    valueFromIntroduction(raw, "template_id", ""))) continue;
            if (!query.isEmpty() && !searchText(raw).contains(query)) continue;
            result.add(index);
        }
        return result;
    }
    private String searchText(String raw) {
        if (isRewardWeightsPage()) return (raw + " " + DefaultFreightDisplay.option(raw.split("\\|", 2)[0])).toLowerCase(Locale.ROOT);
        if (section == Section.ORDERS) return raw.toLowerCase(Locale.ROOT);
        if (section == Section.GLOBAL) return (raw + " global 全局 目的地 概率 时间 站点 货柜 订单机 打包机").toLowerCase(Locale.ROOT);
        if (section == Section.INTRODUCTIONS) {
            Map<String, String> values = OrderIntroductionEditorConfig.decode(raw);
            return (values.getOrDefault("template_id", "") + " " + values.getOrDefault("display_name", "")
                    + " " + values.getOrDefault("layout", "") + " " + values.getOrDefault("variant_id", "")
                    + " " + values.getOrDefault("title", "") + " " + values.getOrDefault("body", "")
                    + " " + values.getOrDefault("variable_key", "") + " " + values.getOrDefault("value", "")
                    + " " + values.getOrDefault("commissioner_id", "") + " " + values.getOrDefault("faction_id", "")
                    + " " + values.getOrDefault("name", ""))
                    .toLowerCase(Locale.ROOT);
        }
        if (section == Section.MODIFIER_ORDERS) return (raw + " modifier 词条 奖励池 分数").toLowerCase(Locale.ROOT);
        String itemId = itemIdOf(raw);
        return (raw + " " + itemDisplayName(itemId, AdminEditorOptions.rewardPresetId(raw))).toLowerCase(Locale.ROOT);
    }
    private int maxListScroll() { return Math.max(0, visibleIndices().size() - visibleListRows()); }
    private int maxFormScroll() { return Math.max(0, fieldDefinitions().size() - visibleFormRows()); }
    private void selectFirstVisibleRaw() {
        List<Integer> visible = visibleIndices();
        if (!visible.isEmpty()) selectedRawIndex = visible.get(0);
        else selectedRawIndex = -1;
    }
    private void selectFirstRewardPool() {
        List<String> pools = rewardPoolNames();
        selectedRewardPool = pools.isEmpty() ? "default" : pools.get(0);
    }
    private void selectFirstIntroductionTemplate() {
        List<String> ids = introductionTemplateIds();
        if (ids.isEmpty()) selectedIntroductionTemplate = "";
        else if (!ids.contains(selectedIntroductionTemplate)) selectedIntroductionTemplate = ids.get(0);
    }
    private List<String> introductionTemplateIds() {
        List<String> result = new ArrayList<>();
        for (String row : introductionTemplates) {
            String id = valueFromIntroduction(row, "template_id", "");
            if (!id.isBlank()) result.add(id);
        }
        return List.copyOf(result);
    }

    private List<String> lockableIntroductionTemplateIds() {
        List<String> result = new ArrayList<>();
        for (String row : introductionTemplates) {
            Map<String, String> values = OrderIntroductionEditorConfig.decode(row);
            if (!Boolean.parseBoolean(values.getOrDefault("enabled", "true"))) continue;
            String id = values.getOrDefault("template_id", "").trim();
            if (!id.isEmpty() && !introductionContentIds(id).isEmpty()) result.add(id);
        }
        return List.copyOf(result);
    }

    private List<String> introductionContentIds(String templateId) {
        if (templateId == null || templateId.isBlank()) return List.of();
        List<String> result = new ArrayList<>();
        for (String row : introductionVariants) {
            Map<String, String> values = OrderIntroductionEditorConfig.decode(row);
            if (!templateId.equals(values.get("template_id"))) continue;
            String id = values.getOrDefault("variant_id", "").trim();
            if (!id.isEmpty()) result.add(id);
        }
        return List.copyOf(result);
    }

    private String introductionTemplateDisplayName(String templateId) {
        for (String row : introductionTemplates) {
            Map<String, String> values = OrderIntroductionEditorConfig.decode(row);
            if (templateId.equals(values.get("template_id")))
                return values.getOrDefault("display_name", templateId) + " [" + templateId + "]";
        }
        return templateId;
    }

    private String introductionContentDisplayName(String templateId, String contentId) {
        for (String row : introductionVariants) {
            Map<String, String> values = OrderIntroductionEditorConfig.decode(row);
            if (templateId.equals(values.get("template_id")) && contentId.equals(values.get("variant_id")))
                return values.getOrDefault("title", contentId) + " [" + contentId + "]";
        }
        return contentId;
    }
    private List<Integer> entriesForSelectedIntroductionPage() {
        List<Integer> result = new ArrayList<>();
        List<String> rows = currentRawList();
        for (int index = 0; index < rows.size(); index++)
            if (selectedIntroductionTemplate.equals(valueFromIntroduction(rows.get(index), "template_id", ""))) result.add(index);
        return result;
    }

    private List<String> commissionerIds(String templateId, boolean includeAll) {
        List<String> result = new ArrayList<>();
        if (includeAll) result.add("*");
        for (String row : introductionCommissioners) {
            if (!templateId.equals(valueFromIntroduction(row, "template_id", ""))) continue;
            String id = valueFromIntroduction(row, "commissioner_id", "");
            if (!id.isBlank()) result.add(id);
        }
        return List.copyOf(result);
    }
    private List<String> rewardPoolNames() {
        return List.copyOf(AdminEditorReferenceGraph.poolFilesById(rewardPoolDefinitions).keySet());
    }

    private List<String> rewardPoolFiles() {
        return List.copyOf(AdminEditorReferenceGraph.poolFilesById(rewardPoolDefinitions).values());
    }

    private List<String> rewardPoolOptions() {
        List<String> result = new ArrayList<>(rewardPoolDefinitions.size() + 1);
        result.add("auto");
        result.add("random");
        result.addAll(rewardPoolNames());
        return List.copyOf(result);
    }

    private String rewardPoolFile(String poolId) {
        return AdminEditorReferenceGraph.poolFilesById(rewardPoolDefinitions).getOrDefault(poolId, "");
    }
    private List<Integer> entriesForPool(String pool) {
        List<Integer> result = new ArrayList<>();
        for (int index = 0; index < specialRewards.size(); index++)
            if (pool.equals(poolOf(specialRewards.get(index)))) result.add(index);
        return result;
    }
    private static String poolOf(String raw) {
        return AdminEditorOptions.poolOf(raw);
    }
    private static String itemIdOf(String raw) {
        return AdminEditorOptions.rewardItemId(raw);
    }
    private ItemStack itemStack(String itemId, String presetId) {
        try {
            ResourceLocation id = cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonical(ResourceLocation.parse(itemId));
            if (!BuiltInRegistries.ITEM.containsKey(id)) return ItemStack.EMPTY;
            ItemStack imported = importedPreviews.get(presetId);
            if (imported != null && imported.is(BuiltInRegistries.ITEM.get(id))) return imported.copy();
            if (minecraft != null && minecraft.level != null) {
                var display = ServerDisplayState.current();
                if (display != null) {
                    ItemStack preview = display.reward(itemId, presetId);
                    if (!preview.isEmpty()) return preview;
                }
            }
            return BuiltInRegistries.ITEM.get(id).getDefaultInstance();
        } catch (RuntimeException ignored) { return ItemStack.EMPTY; }
    }
    private String itemDisplayName(String itemId) {
        return itemDisplayName(itemId, "");
    }
    private String itemDisplayName(String itemId, String presetId) {
        ItemStack stack = itemStack(itemId, presetId);
        return stack.isEmpty() ? itemId : stack.getHoverName().getString();
    }

    private String dropdownDisplay(String key, String value) {
        if (isStationFilter(key) && !value.startsWith("#")) {
            var id = net.minecraft.resources.ResourceLocation.parse(value);
            return Component.translatableWithFallback(id.toLanguageKey(
                    "station_biomes".equals(key) ? "biome" : "dimension"), value).getString();
        }
        if ("__editor_page".equals(key)) return pageLabel(value);
        if ("__animal_species".equals(key)) return animalTemplates.speciesOptionLabel(value);
        if ("__pool_category".equals(key) || "reward_pool".equals(key)
                || "introduction_cargo_types".equals(key) || "variant_cargo_types".equals(key))
            return DefaultFreightDisplay.option(value);
        if ("modifier_reward_pool_file".equals(key)) {
            return DefaultFreightDisplay.option(AdminEditorReferenceGraph.poolIdForFile(rewardPoolDefinitions, value));
        }
        if ("reward_preset".equals(key)) {
            if (!presetEditor.loaded()) return Component.translatable("screen.create_aerofreight.admin_editor.preset_loading").getString();
            if (value.isBlank()) return Component.translatable("screen.create_aerofreight.admin_editor.reward_preset.none").getString();
            return presetEditor.displayName(value);
        }
        if ("locked_introduction_template".equals(key)) return introductionTemplateDisplayName(value);
        if ("locked_introduction_content".equals(key)) return introductionContentDisplayName(
                draft.getOrDefault("locked_introduction_template", ""), value);
        return value;
    }

    private boolean isDropdownOptionSelected(String key, String option) {
        return switch (key) {
            case "__editor_page" -> selectedPage().equals(option);
            case "__animal_species" -> animalTemplates.isSpeciesOptionSelected(option);
            case "__pool_category" -> selectedRewardPool.equals(option);
            case "__introduction_template" -> selectedIntroductionTemplate.equals(option);
            case "__introduction_variable" -> draft.getOrDefault("variant_body", "").contains(option);
            case "templates" -> {
                String current = draft.getOrDefault(key, "");
                yield noCargoTemplateOption().equals(option) ? current.isBlank()
                        : AdminEditorOptions.containsWeightedCargoTemplate(current, cargoFileFromOption(option));
            }
            case "modifier_reward_pool_file" -> draft.getOrDefault(key, "").equals(rewardPoolFile(option));
            default -> {
                String current = draft.getOrDefault(key, "");
                if (!isAppendDropdownField(key) && !isStationFilter(key)) yield current.equals(option);
                if (current.isBlank()) yield "*".equals(option);
                yield java.util.Arrays.stream(current.split(",")).map(String::trim).anyMatch(option::equals);
            }
        };
    }

    private void changeRewardItem(String value) {
        draft.put("item", value);
        if (section != Section.REWARDS) return;
        if (!presetEditor.presetsForItem(value).contains(draft.getOrDefault("reward_preset", "")))
            draft.put("reward_preset", "");
        closeDropdown();
        if (rewardPresetButton != null) rewardPresetButton.setMessage(Component.literal(
                dropdownDisplay("reward_preset", draft.getOrDefault("reward_preset", "")) + " ▼"));
    }

    @Override
    protected void renderCustomTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (dropdownKey != null) return;
        AnimalOrderEditorPage animals = animalPage();
        if (animals != null) animals.tooltip(graphics, mouseX, mouseY);
        else if (isRewardPresetPage()) presetEditor.tooltip(graphics, font, mouseX, mouseY, leftPos, topPos);
        else if (section == Section.REWARDS) RewardDisplay.renderTooltipIfHovered(graphics, font, mouseX, mouseY, rewardIcons);
    }

    /** JEI 幽灵配料处理器使用；只在物品 ID 输入框可见时返回目标区域。 */
    public Rect2i jeiItemTargetArea() {
        if (itemIdBox == null || itemIdInterfaceX < 0) return null;
        int x = toScreenCoordinate(itemIdInterfaceX), y = toScreenCoordinate(itemIdInterfaceY);
        int width = Math.max(1, toScreenCoordinate(itemIdInterfaceX + itemIdInterfaceWidth) - x);
        int height = Math.max(1, toScreenCoordinate(itemIdInterfaceY + 20) - y);
        return new Rect2i(x, y, width, height);
    }
    public void acceptJeiItem(ItemStack stack) {
        if (stack == null || stack.isEmpty() || itemIdBox == null) return;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        draft.put("item", id);
        itemIdBox.setValue(id);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (handleScrollbarClick(mouseX, mouseY, button)) return true;
        double ix = toInterface(mouseX), iy = toInterface(mouseY);
        if (button == 0 && dropdownKey != null) {
            int selected = dropdownOptionAt(ix, iy);
            if (selected >= 0) {
                List<String> options = dropdownOptions();
                if (selected < options.size()) selectDropdownOption(options.get(selected));
                return true;
            }
            boolean stationFilter = isStationFilter(dropdownKey);
            closeDropdown();
            if (!stationFilter) return true;
        }
        if (isRewardPresetPage()) return super.mouseClicked(mouseX, mouseY, button);
        AnimalOrderEditorPage animals = animalPage();
        if (animals != null) return animals.mouseClicked(ix, iy, button) || super.mouseClicked(mouseX, mouseY, button);
        double x = ix - leftPos, y = iy - topPos;
        if (button == 0 && x >= LIST_X && x < listContentRight()
                && y >= listY() && y < listY() + listHeight()) {
            List<Integer> visible = visibleIndices();
            int visibleIndex = listScroll + (int) ((y - listY()) / LIST_ROW_HEIGHT);
            if (visibleIndex < visible.size()) {
                commitDraft();
                selectedRawIndex = visible.get(visibleIndex);
                formScroll = 0; draftLoaded = false;
                rebuildWidgets();
                return true;
            }
        }
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (stationSearchFocus != null) {
            setFocused(stationSearchFocus);
            stationSearchFocus = null;
        }
        return handled;
    }
    private int dropdownOptionAt(double x, double y) {
        List<String> options = dropdownOptions();
        int visible = Math.min(MAX_DROPDOWN_ROWS, options.size());
        if (x < dropdownX || x >= dropdownX + dropdownWidth || y < dropdownY || y >= dropdownY + visible * 18) return -1;
        return dropdownScroll + (int) ((y - dropdownY) / 18);
    }
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double ix = toInterface(mouseX), iy = toInterface(mouseY);
        if (dropdownKey != null && ix >= dropdownX && ix < dropdownX + dropdownWidth
                && iy >= dropdownY && iy < dropdownY + Math.min(MAX_DROPDOWN_ROWS, dropdownOptions().size()) * 18) {
            List<String> options = dropdownOptions();
            dropdownScroll = Math.max(0, Math.min(Math.max(0, options.size() - MAX_DROPDOWN_ROWS),
                    dropdownScroll - (int) Math.signum(scrollY)));
            return true;
        }
        if (dropdownKey != null) return true;
        AnimalOrderEditorPage animals = animalPage();
        if (animals != null) return animals.mouseScrolled(ix, iy, scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        if (isRewardPresetPage()) return presetEditor.scroll(ix, iy, scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        if (introductionBodyBox != null && introductionBodyBox.isMouseOver(ix, iy))
            return introductionBodyBox.mouseScrolled(ix, iy, scrollX, scrollY);
        if (announcementForbiddenWordsBox != null && announcementForbiddenWordsBox.isMouseOver(ix, iy))
            return announcementForbiddenWordsBox.mouseScrolled(ix, iy, scrollX, scrollY);
        double x = ix - leftPos, y = iy - topPos;
        if (x >= LIST_X && x < LIST_X + listPanelWidth() && y >= listY() && y < listY() + listHeight()) {
            listScroll = Math.max(0, Math.min(maxListScroll(), listScroll - (int) Math.signum(scrollY)));
            return true;
        }
        if (x >= FORM_X && x < FORM_X + FORM_WIDTH && y >= formY() && y < formY() + formTrackHeight()) {
            int next = Math.max(0, Math.min(maxFormScroll(), formScroll - (int) Math.signum(scrollY)));
            if (next != formScroll) { formScroll = next; closeDropdown(); rebuildWidgets(); }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && dropdownKey != null) { closeDropdown(); return true; }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) return super.keyPressed(keyCode, scanCode, modifiers);
        if (minecraft != null && minecraft.options.keyInventory.matches(keyCode, scanCode)
                && !ContainerTextInput.isEditing(getFocused())) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (dropdownKey == null) return;
        // Item icons, text and plain GUI quads use different render batches. Merely raising the
        // dropdown's Z value is not enough when an earlier list batch is submitted afterwards,
        // because that batch can still paint over the popup. Finish the normal screen first,
        // then submit the complete dropdown as the final GUI layer.
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().scale(interfaceScale(), interfaceScale(), 1.0F);
        graphics.pose().translate(0.0F, 0.0F, 500.0F);
        renderDropdownOverlay(graphics, toInterface(mouseX), toInterface(mouseY));
        graphics.flush();
        graphics.pose().popPose();
    }
    private void renderDropdownOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
        clearScrollbarTargets();
        List<String> options = dropdownOptions();
        int visible = Math.min(MAX_DROPDOWN_ROWS, options.size());
        if (visible <= 0) return;
        int height = visible * 18;
        int labelCenter = dropdownX + dropdownWidth / 2;
        String checkmark = "✔";
        // Equal side gutters keep the label centered and clear of the checkmark and scrollbar.
        int sideGutter = Math.max(16, 8 + font.width(checkmark));
        int labelWidth = Math.max(0, dropdownWidth - 2 * sideGutter);
        graphics.fill(dropdownX - 1, dropdownY - 1, dropdownX + dropdownWidth + 1, dropdownY + height + 1, 0xFF0A0D0F);
        for (int row = 0; row < visible; row++) {
            int y = dropdownY + row * 18;
            boolean hovered = mouseX >= dropdownX && mouseX < dropdownX + dropdownWidth && mouseY >= y && mouseY < y + 18;
            graphics.fill(dropdownX, y, dropdownX + dropdownWidth, y + 17,
                    hovered ? 0xFF2A727B : row % 2 == 0 ? 0xFF3A454B : 0xFF323C42);
            String option = options.get(dropdownScroll + row);
            String label = "modifier_reward_pool_file".equals(dropdownKey)
                    ? DefaultFreightDisplay.option(option) : dropdownDisplay(dropdownKey, option);
            int textY = y + (18 - font.lineHeight) / 2;
            if (isDropdownOptionSelected(dropdownKey, option)) {
                graphics.drawString(font, checkmark, dropdownX + 5, textY, 0xFF83E684, false);
            }
            String visibleLabel = font.plainSubstrByWidth(label, labelWidth);
            graphics.drawString(font, visibleLabel, labelCenter - font.width(visibleLabel) / 2,
                    textY, 0xFFF1F4F4, false);
        }
        graphics.renderOutline(dropdownX - 1, dropdownY - 1, dropdownWidth + 2, height + 2, 0xFFC18A43);
        drawScrollbar(graphics, dropdownX + dropdownWidth - 5, dropdownY, height,
                options.size(), MAX_DROPDOWN_ROWS, dropdownScroll, value -> dropdownScroll = value);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF01B2024);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, 0xFFC18A43);
        graphics.fill(leftPos + LIST_X, topPos + panelTop(),
                leftPos + LIST_X + listPanelWidth(), topPos + PANEL_BOTTOM, 0xFF252D32);
        graphics.fill(leftPos + FORM_X - 4, topPos + panelTop(),
                leftPos + FORM_X + FORM_WIDTH, topPos + PANEL_BOTTOM, 0xFF28343A);
        graphics.renderOutline(leftPos + LIST_X, topPos + panelTop(),
                listPanelWidth(), panelHeight(), 0xFF6F8288);
        graphics.renderOutline(leftPos + FORM_X - 4, topPos + panelTop(),
                FORM_WIDTH + 4, panelHeight(), 0xFF6F8288);
        AnimalOrderEditorPage animals = animalPage();
        if (animals != null) {
            animals.render(graphics, this::drawScrollbar);
            return;
        }
        if (isRewardPresetPage()) return;
        List<Integer> visible = visibleIndices();
        int rows = Math.min(visibleListRows(), Math.max(0, visible.size() - listScroll));
        for (int row = 0; row < rows; row++) {
            int rawIndex = visible.get(listScroll + row);
            int top = topPos + listY() + row * LIST_ROW_HEIGHT;
            int color = rawIndex == selectedRawIndex ? 0xFF17656D : row % 2 == 0 ? 0xFF303A40 : 0xFF2A3338;
            graphics.fill(leftPos + LIST_X + 1, top, leftPos + listContentRight(), top + LIST_ROW_HEIGHT - 1, color);
        }
        drawScrollbar(graphics, leftPos + listScrollbarX(), topPos + listY(),
                listHeight(), visible.size(), visibleListRows(), listScroll, value -> listScroll = value);
        drawScrollbar(graphics, leftPos + FORM_X + FORM_WIDTH - SCROLLBAR_WIDTH, topPos + formY(),
                formTrackHeight(), fieldDefinitions().size(), visibleFormRows(), formScroll, value -> {
                    if (value != formScroll) { formScroll = value; dropdownKey = null; dropdownScroll = 0; rebuildWidgets(); }
                });
    }
    private void drawScrollbar(GuiGraphics graphics, int x, int y, int height, int total, int visible, int scroll, java.util.function.IntConsumer change) {
        if (total <= visible) return;
        graphics.fill(x, y, x + SCROLLBAR_WIDTH, y + height, 0xFF151A1D);
        int thumb = Math.max(18, height * visible / total);
        int travel = height - thumb;
        int offset = travel * scroll / Math.max(1, total - visible);
        graphics.fill(x + 1, y + offset, x + SCROLLBAR_WIDTH - 1, y + offset + thumb, 0xFFC18A43);
        registerScrollbar(x, y, SCROLLBAR_WIDTH, height, thumb, scroll, total - visible, change);
    }
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        rewardIcons.clear();
        AdaptiveButtons.renderFieldLabel(graphics, font, title, 12, 7, 238, 18, 0xFFF2E7D0);
        AdaptiveButtons.renderFieldLabel(graphics, font,
                Component.translatable("screen.create_aerofreight.admin_editor.server_authoritative"),
                FORM_X, 7, FORM_WIDTH, 18, 0xFF91A8AD);
        AnimalOrderEditorPage animals = animalPage();
        if (animals != null) {
            String error = animals.error().getString();
            if (error.isBlank()) renderPublishStatus(graphics);
            else graphics.drawString(font, font.plainSubstrByWidth(error, 330), FORM_X, 359, 0xFFFF988A, false);
            return;
        }
        if (isRewardPresetPage()) { presetEditor.labels(graphics, font); return; }
        List<Integer> visible = visibleIndices();
        graphics.drawString(font, Component.translatable("screen.create_aerofreight.admin_editor.entries", visible.size()),
                LIST_X, 58, 0xFFD8E1E2, false);
        graphics.drawString(font, Component.translatable("screen.create_aerofreight.admin_editor.form"),
                FORM_X, 58, 0xFFD8E1E2, false);

        graphics.enableScissor(scissorStart(leftPos + LIST_X), scissorStart(topPos + listY()),
                scissorEnd(leftPos + listContentRight()), scissorEnd(topPos + listY() + listHeight()));
        int rows = Math.min(visibleListRows(), Math.max(0, visible.size() - listScroll));
        for (int row = 0; row < rows; row++) {
            int rawIndex = visible.get(listScroll + row);
            String raw = currentRawList().get(rawIndex);
            int y = listY() + row * LIST_ROW_HEIGHT;
            int textX = LIST_X + 6;
            if ((section == Section.REWARDS && !isRewardWeightsPage()) || isPackingMachine()) {
                String number = rewardOrdinal(rawIndex) + ".";
                int numberX = LIST_X + 1 + font.width("0");
                int iconX = numberX + font.width(number) + 4;
                graphics.drawString(font, number, numberX, y + 8,
                        rawIndex == selectedRawIndex ? 0xFFFFFFFF : 0xFFD0DADD, false);
                ItemStack stack = itemStack(itemIdOf(raw), AdminEditorOptions.rewardPresetId(raw));
                if (!stack.isEmpty()) {
                    graphics.renderItem(stack, iconX, y + 3);
                    if (section == Section.REWARDS) rewardIcons.add(new RewardDisplay.RewardIcon(stack, leftPos + iconX, topPos + y + 3));
                }
                textX = iconX + 20;
            }
            String name = entryName(raw, rawIndex);
            graphics.drawString(font, font.plainSubstrByWidth(name, listContentRight() - 4 - textX),
                    textX, y + 8, rawIndex == selectedRawIndex ? 0xFFFFFFFF : 0xFFD0DADD, false);
        }
        graphics.disableScissor();

        List<FieldDef> fields = fieldDefinitions();
        int first = Math.min(formScroll, Math.max(0, fields.size() - visibleFormRows()));
        int end = Math.min(fields.size(), first + visibleFormRows());
        for (int index = first; index < end; index++) {
            FieldDef field = fields.get(index);
            int row = index - first;
            int y = formY() + row * FORM_ROW_HEIGHT + 2;
            int labelColor = isRewardFieldEnabled(field.key()) ? 0xFFCDD9DB : 0xFF748388;
            int labelWidth = "announcement_forbidden_words".equals(field.key())
                    ? FORM_WIDTH - 28 : fieldInputOffset(field) - 14;
            AdaptiveButtons.renderFieldLabel(graphics, font, Component.translatable(field.label()),
                    FORM_X + 5, y - 6, labelWidth, 20, labelColor);
            if ("item_preview".equals(field.key())) {
                int inputOffset = fieldInputOffset(field);
                ItemStack stack = itemStack(draft.getOrDefault("item", ""),
                        draft.getOrDefault("reward_preset", ""));
                if (!stack.isEmpty()) {
                    graphics.renderItem(stack, FORM_X + inputOffset, y - 5);
                    if (section == Section.REWARDS) rewardIcons.add(new RewardDisplay.RewardIcon(stack, leftPos + FORM_X + inputOffset, topPos + y - 5));
                }
                String name = stack.isEmpty()
                        ? Component.translatable("screen.create_aerofreight.admin_editor.invalid_item").getString()
                        : stack.getHoverName().getString();
                graphics.drawString(font, font.plainSubstrByWidth(name, FORM_WIDTH - inputOffset - 40),
                        FORM_X + inputOffset + 22, y, stack.isEmpty() ? 0xFFFF8F7A : 0xFFF1E7C9, false);
            }
        }
        if (isRewardWeightsPage()) {
            AdaptiveButtons.renderFieldLabel(graphics, font, Component.translatable("screen.create_aerofreight.admin_editor.pool_weights_hint"),
                    FORM_X + 8, formY() + 2 * FORM_ROW_HEIGHT + 12, FORM_WIDTH - 24, 24, 0xFF91A8AD);
        }
        if (visible.isEmpty()) {
            graphics.drawCenteredString(font, Component.translatable("screen.create_aerofreight.admin_editor.empty"),
                    LIST_X + listPanelWidth() / 2, listY() + 88, 0xFFFFC76B);
        }
        renderPublishStatus(graphics);
    }

    private void renderPublishStatus(GuiGraphics graphics) {
        if (!status.isBlank()) {
            graphics.drawString(font, font.plainSubstrByWidth(status, 330), FORM_X, 359, statusColor, false);
        } else {
            String hint = Component.translatable("screen.create_aerofreight.admin_editor.publish_hint").getString();
            graphics.drawString(font, font.plainSubstrByWidth(hint, 330), FORM_X, 359, 0xFF91A8AD, false);
        }
    }

    private String entryName(String raw, int rawIndex) {
        if (isRewardWeightsPage()) {
            String[] row = raw.split("\\|weight=", 2);
            return DefaultFreightDisplay.option(row[0]) + "  (" + (row.length == 2 ? row[1] : "0") + ")";
        }
        if (section == Section.ORDERS) {
            int separator = raw.indexOf('|');
            String id = separator < 0 ? raw : raw.substring(0, separator);
            return (rawIndex + 1) + ". " + id;
        }
        if (section == Section.GLOBAL) {
            if (globalPage == GlobalPage.PARAMETERS) return Component.translatable(
                    "screen.create_aerofreight.admin_editor.global_parameters").getString();
            if (globalPage == GlobalPage.ROUTE_SETTINGS) return pageLabel(globalPage.name());
            if (globalPage == GlobalPage.ANNOUNCEMENTS) return Component.translatable(
                    "screen.create_aerofreight.admin_editor.announcement_management").getString();
            if (globalPage == GlobalPage.ORDER_MACHINE) return Component.translatable(
                    "screen.create_aerofreight.admin_editor.order_machine").getString();
            if (globalPage == GlobalPage.PACKING_MACHINE) {
                String itemId = itemIdOf(raw);
                return itemDisplayName(itemId) + "  [" + itemId + "]";
            }
            int separator = raw.indexOf('|');
            return separator < 0 ? raw : raw.substring(0, separator);
        }
        if (section == Section.INTRODUCTIONS) {
            Map<String, String> values = OrderIntroductionEditorConfig.decode(raw);
            if (isIntroductionTexts()) {
                String id = values.getOrDefault("variant_id", "?");
                String name = values.getOrDefault("title", id);
                return (rewardOrdinal(rawIndex)) + ". " + name + "  [" + id + "]";
            }
            if (isIntroductionVariables()) {
                String key = values.getOrDefault("variable_key", "?");
                String label = Component.translatable("screen.create_aerofreight.admin_editor.variable." + key).getString();
                return (rewardOrdinal(rawIndex)) + ". " + label + "  [" + key + "]";
            }
            if (isIntroductionCommissioners()) {
                String id = values.getOrDefault("commissioner_id", "?");
                String name = values.getOrDefault("name", id);
                return (rewardOrdinal(rawIndex)) + ". " + name + "  [" + id + "]";
            }
            if (isIntroductionFactions()) {
                String id = values.getOrDefault("faction_id", "?");
                String name = values.getOrDefault("name", id);
                return (rewardOrdinal(rawIndex)) + ". " + name + "  [" + id + "]";
            }
            String id = values.getOrDefault("template_id", "?");
            String name = values.getOrDefault("display_name", id);
            return (rawIndex + 1) + ". " + name + "  [" + id + "]";
        }
        if (section == Section.MODIFIER_ORDERS) {
            if (!special) return Component.translatable(
                    "screen.create_aerofreight.admin_editor.modifier_general").getString();
            int separator = raw.indexOf('|');
            return separator < 0 ? raw : raw.substring(0, separator);
        }
        String itemId = itemIdOf(raw);
        String display = itemDisplayName(itemId, AdminEditorOptions.rewardPresetId(raw));
        return display + "  [" + itemId + "]";
    }

    private static List<String> splitCommaSeparated(String value) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String piece : value.replace('，', ',').replace('\r', ',').replace('\n', ',').split(",")) {
            String word = piece.strip();
            if (!word.isEmpty()) result.add(word);
        }
        return List.copyOf(result);
    }

    private int rewardOrdinal(int rawIndex) {
        if (isIntroductionChildPage()) {
            int index = entriesForSelectedIntroductionPage().indexOf(rawIndex);
            return index < 0 ? rawIndex + 1 : index + 1;
        }
        if (!isSpecialRewards()) return rawIndex + 1;
        int index = entriesForPool(selectedRewardPool).indexOf(rawIndex);
        return index < 0 ? rawIndex + 1 : index + 1;
    }
}
