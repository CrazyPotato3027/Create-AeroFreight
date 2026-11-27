// SPDX-License-Identifier: MPL-2.0

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 保护管理员订单编辑器的权限、滚动布局、事务发布和热加载边界。 */
public final class AdminOrderEditorRegression {
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String service = read(root, "src/main/java/cn/blockforge/generated/createareofreight/admin/AdminOrderEditorService.java");
        String references = read(root, "src/main/java/cn/blockforge/generated/createareofreight/admin/AdminEditorReferenceGraph.java");
        String menu = read(root, "src/main/java/cn/blockforge/generated/createareofreight/admin/AdminOrderEditorMenu.java");
        String screen = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/AdminOrderEditorScreen.java");
        String cargoOptions = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/editor/CargoTemplateOptionFormatter.java");
        String editorLayout = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/editor/AdminEditorLayout.java");
        String editorFields = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/editor/AdminEditorFieldCatalog.java");
        String editorOptions = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/editor/AdminEditorOptions.java");
        String editorTabs = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/editor/AdminEditorTabs.java");
        String animalEditor = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/editor/AnimalOrderEditorPage.java");
        String editorCodec = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/editor/AdminEditorEntryCodec.java");
        String commands = read(root, "src/main/java/cn/blockforge/generated/createareofreight/infrastructure/neoforge/ServerEvents.java");
        String network = read(root, "src/main/java/cn/blockforge/generated/createareofreight/infrastructure/neoforge/ModNetwork.java");
        String jeiPlugin = read(root, "src/main/java/cn/blockforge/generated/createareofreight/jei/PackingMachineJeiPlugin.java");
        String jeiHandler = read(root, "src/main/java/cn/blockforge/generated/createareofreight/jei/AdminOrderEditorGhostIngredientHandler.java");
        String builtins = read(root, "src/main/java/cn/blockforge/generated/createareofreight/compat/reward/BuiltinRewardPoolSource.java");
        String wildConfig = read(root, "src/main/java/cn/blockforge/generated/createareofreight/WildStationStructureConfig.java");
        String modifierConfig = read(root, "src/main/java/cn/blockforge/generated/createareofreight/ModifierOrderConfig.java");
        String introductionEditor = read(root, "src/main/java/cn/blockforge/generated/createareofreight/infrastructure/config/OrderIntroductionEditorConfig.java");

        require(commands.contains("Commands.literal(\"editor\")")
                        && commands.contains("AdminOrderEditorMenu.open(player)"),
                "管理员编辑器必须从统一管理指令打开");
        require(menu.contains("serverPlayer.hasPermissions(2)")
                        && service.contains("!player.hasPermissions(2)")
                        && service.contains("player.containerMenu instanceof AdminOrderEditorMenu"),
                "菜单有效性和发布载荷必须分别在服务端验证管理员权限与会话");
        require(service.contains("createBackup(configRoot, previous)")
                        && service.contains("StandardCopyOption.ATOMIC_MOVE")
                        && service.contains("restore(previous)")
                        && service.contains("ModConfigs.reloadAll()"),
                "发布必须先备份、原子替换、失败回滚并调用统一热加载入口");
        require(service.contains("订单 ID 重复")
                        && service.contains("BuiltInRegistries.ITEM.containsKey")
                        && service.contains("MAX_ENTRIES_PER_LIST = 512"),
                "发布前必须限制输入规模并校验订单 ID 与奖励物品");
        require(network.contains("AdminOrderEditorPublishPayload.TYPE")
                        && network.contains("AdminOrderEditorService.publish(player, payload.snapshot())"),
                "客户端草稿必须通过专用载荷交给服务端发布");
        require(screen.contains("visibleListRows()")
                        && screen.contains("visibleFormRows()")
                        && screen.contains("drawScrollbar")
                        && screen.contains("registerScrollbar(")
                        && screen.contains("handleScrollbarClick(")
                        && screen.contains("toInterface(mouseX)"),
                "条目列表和属性表单必须提供可拖动滚动条并使用自适应界面的坐标换算");
        require(screen.contains("minecraft.options.keyInventory.matches(keyCode, scanCode)")
                        && screen.contains("case \"size\" -> sizeOptions")
                        && screen.contains("case \"type\" -> orderTypeOptions")
                        && screen.contains("case \"templates\" ->")
                        && screen.contains("cargoFileOptionLabel(file)")
                        && screen.contains("cargoFileFromOption(option)")
                        && screen.contains("CargoTemplateOptionFormatter.label")
                        && cargoOptions.contains("rawFile(")
                        && screen.contains("appendCargoTemplateOption")
                        && editorOptions.contains("selectedFile + \"@1\"")
                        && editorCodec.contains("append(entry, \"templates\", templates)")
                        && screen.contains("field.templates_hint")
                        && screen.contains("no_cargo_template"),
                "编辑器必须拦截背包键关闭，并为规格、订单类型和带权重的多货柜 NBT 提供下拉编辑");
        require(service.contains("RewardPoolFileConfig.serialize")
                        && service.contains("REWARDS_DIRECTORY")
                        && service.contains("rewardPoolOptions"),
                "编辑器必须将奖励池发布到独立 rewards 目录并下发可用池选项");
        require(service.contains("validateRewardPoolDefinitions")
                        && service.contains("outgoingPoolFiles.values()")
                        && service.contains("validateIntroductionCargoTemplates")
                        && service.contains("引用了不存在的货物 NBT")
                        && screen.contains("originalRewardPoolDefinitions")
                        && screen.contains("replaceOrderRewardPoolReferences")
                        && screen.contains("status_pool_used_by_order")
                        && references.contains("record RewardPoolDefinition")
                        && references.contains("modifierUsesRewardPoolFile"),
                "奖励池必须拥有独立身份，重命名应级联订单引用，删除应受保护，所有引用应按待发布快照校验");
        require(screen.contains("imageWidth = 680") && screen.contains("imageHeight = 390")
                        && screen.contains("extends CursorPreservingContainerScreen"),
                "编辑器必须使用可完整缩放的大尺寸统一容器界面");
        require(screen.contains("selectedRewardPool")
                        && screen.contains("addRewardPool()")
                        && screen.contains("deleteRewardPool()")
                        && screen.contains("renameSelectedRewardPool"),
                "特殊奖励必须按奖励池二级分类并支持管理员新增、删除和重命名分类");
        require(screen.contains("searchQuery")
                        && screen.contains("itemDisplayName")
                        && screen.contains("graphics.renderItem")
                        && screen.contains("AdminEditorOptions.rewardItemId(raw)")
                        && editorOptions.contains("int equals = raw.indexOf('=')")
                        && editorOptions.contains("public static String rewardItemId(String raw)")
                        && screen.contains("renderDropdownOverlay")
                        && screen.indexOf("super.render(graphics, mouseX, mouseY, partialTick)")
                        < screen.indexOf("renderDropdownOverlay(graphics"),
                "条目列表必须支持 ID/名称搜索和物品预览，下拉层必须最后绘制");
        require(service.contains("FreightRewardsConfig.parseSpecialEntry(raw)")
                        && service.contains("grouped.computeIfAbsent(parsed.getKey()"),
                "带固定规则后缀的特殊奖励必须使用正式解析器完成服务端奖池分组");
        require(screen.contains("translate(0.0F, 0.0F, 500.0F)")
                        && editorFields.contains("field(\"min_distance\"")
                        && editorFields.contains("field(\"max_distance\"")
                        && editorCodec.contains("append(entry, \"mindistance\"")
                        && editorCodec.contains("append(entry, \"maxdistance\""),
                "下拉选项必须使用独立高层渲染，订单表单必须读写目的地距离上下限");
        require(screen.contains("new AdminEditorLayout(")
                        && editorLayout.contains("return listY() - 5")
                        && editorLayout.contains("return PANEL_BOTTOM - panelTop()")
                        && editorLayout.contains("return LIST_WIDTH - 10")
                        && editorLayout.contains("return panelTop() + 11")
                        && !screen.contains("graphics.hLine("),
                "列表和属性面板必须共享上下边界，列表边界必须匹配搜索框且不得保留顶部黄色横线");
        require(screen.contains("rewardOrdinal(rawIndex)")
                        && screen.contains("int numberX = LIST_X + 1 + font.width(\"0\")")
                        && screen.contains("int iconX = numberX + font.width(number) + 4")
                        && screen.contains("graphics.renderItem(stack, iconX")
                        && screen.contains("textX = iconX + 20")
                        && screen.contains("private int rewardOrdinal(int rawIndex)"),
                "奖励条目必须在物品图标左侧显示池内序号");
        require(screen.contains("Section { ORDERS, REWARDS, MODIFIER_ORDERS, GLOBAL, INTRODUCTIONS }")
                        && editorTabs.contains("global_settings")
                        && screen.contains("switchGlobalPage(GlobalPage.valueOf(id))")
                        && editorTabs.contains("wild_station_files")
                        && editorTabs.contains("cargo_files")
                        && editorTabs.contains("announcement_management")
                        && editorTabs.contains("tab(\"ORDER_MACHINE\"")
                        && editorTabs.contains("tab(\"PACKING_MACHINE\"")
                        && editorFields.contains("field(\"normal_min_distance\"")
                        && editorFields.contains("field(\"repeat_destination_chance\"")
                        && editorFields.contains("field(\"max_order_lifetime\"")
                        && editorFields.contains("field(\"max_player_stations\"")
                        && editorFields.contains("field(\"max_active_orders\"")
                        && editorFields.contains("field(\"announcement_max_length\"")
                        && editorFields.contains("field(\"announcement_forbidden_words\"")
                        && screen.contains("announcementForbiddenWordsBox")
                        && screen.contains("announcement_forbidden_words_hint")
                        && service.contains("maxAnnouncementLength\", announcementMaxLength")
                        && service.contains("forbiddenWords\", announcementForbiddenWords"),
                "顶部必须提供全局设定和订单介绍，并在全局设定中包含公告、订单机与打包机页面");
        require(editorTabs.contains("\"AVAILABLE_ANIMALS\"")
                        && screen.contains("globalPage == GlobalPage.AVAILABLE_ANIMALS")
                        && screen.contains("AdminEditorTabs.orderPages()")
                        && screen.contains("animals.init(font, leftPos")
                        && screen.contains("animals.render(graphics, this::drawScrollbar)")
                        && screen.contains("if (!commitAnimalPage()) return;"),
                "可用生物和生物订单必须在编辑器主界面内显示，并共用滚动和发布流程");
        require(animalEditor.contains("if (picking) selectCandidate(entry);")
                        && animalEditor.contains("button -> confirmCandidate()")
                        && animalEditor.contains("String row = candidate.id() + PENDING_SPECIES_SETTINGS;")
                        && animalEditor.contains("if (candidate != null && !shown.contains(candidate)) selectCandidate(null);"),
                "搜索结果只能选中预览，确认后只加入所选物种，过滤掉的结果必须清除选中状态");
        require(animalEditor.contains("add.active = !speciesPage || !query.isBlank();")
                        && screen.contains("openDropdown(\"__editor_page\"")
                        && screen.contains("return animalTemplates.speciesOptions();")
                        && screen.contains("animalTemplates.toggleSpecies(option)"),
                "空生物搜索应禁用新增，分页及候选生物沿用编辑器下拉菜单");
        require(screen.contains("announcementForbiddenWords = draft.getOrDefault(\"announcement_forbidden_words\", announcementForbiddenWords)")
                        && screen.contains("splitCommaSeparated(announcementForbiddenWords)"),
                "清空公告违禁词后必须发布空列表");
        require(editorTabs.contains("modifier_orders")
                        && screen.contains("modifier_general")
                        && screen.contains("modifier_reward_pools")
                        && editorFields.contains("field(\"modifier_name\"")
                        && editorFields.contains("field(\"modifier_score\"")
                        && editorFields.contains("field(\"modifier_reward_pool_file\"")
                        && screen.contains("section == Section.MODIFIER_ORDERS && \"modifier_reward_pool_file\".equals(key)")
                        && screen.contains("return rewardPoolNames"),
                "词条订单必须提供常规与奖励池页面，并通过下拉框选择奖励池 ID");
        require(editorFields.contains("field(\"normal_ticket_cost\"")
                        && editorFields.contains("field(\"special_ticket_cost\"")
                        && editorFields.contains("field(\"packing_target_score\"")
                        && editorFields.contains("field(\"score\", \"input_score\"")
                        && screen.contains("isPackingMachine()"),
                "机器设定必须分为订单机与打包机，并允许编辑券成本、目标分值和原料分值");
        require(editorTabs.contains("introductions")
                        && screen.contains("OrderIntroductionEditorConfig.newTemplateEntry")
                        && editorFields.contains("field(\"introduction_id\"")
                        && editorFields.contains("field(\"introduction_layout\"")
                        && editorFields.contains("field(\"introduction_weight\"")
                        && service.contains("OrderIntroductionEditorConfig.prepare")
                        && service.contains("INTRODUCTION_TEMPLATES")
                        && introductionEditor.contains("values.put(\"source\", source)")
                        && introductionEditor.contains("defaultTemplateSource"),
                "订单介绍页面必须可编辑样板参数、无损保留内部内容并新增可用样板");
        require(editorTabs.contains("introduction_contents")
                        && screen.contains("MultiLineEditBox")
                        && screen.contains("newVariantEntry")
                        && screen.contains("variant_min_distance")
                        && screen.contains("variant_max_distance")
                        && screen.contains("__introduction_variable")
                        && screen.contains("status_last_introduction")
                        && introductionEditor.contains("extractVariants")
                        && introductionEditor.contains("applyVariants")
                        && introductionEditor.contains("[[variants]]")
                        && introductionEditor.contains("至少需要一条介绍文本"),
                "订单介绍页面必须按样板新增、复制、删除和编辑带滚动正文的介绍文本");
        require(screen.contains("IntroductionPage { TEMPLATES, TEXTS, VARIABLES, COMMISSIONERS, FACTIONS }")
                        && editorTabs.contains("introduction_variables")
                        && editorFields.contains("field(\"variable_value\"")
                        && screen.contains("introductionVariables")
                        && editorTabs.contains("introduction_commissioners")
                        && editorTabs.contains("introduction_factions")
                        && editorFields.contains("field(\"commissioner_id\"")
                        && editorFields.contains("field(\"commissioner_avatar\"")
                        && editorFields.contains("field(\"faction_id\"")
                        && editorFields.contains("field(\"faction_commissioners\"")
                        && service.contains("INTRODUCTION_COMMISSIONERS")
                        && service.contains("INTRODUCTION_FACTIONS")
                        && service.contains("INTRODUCTION_VARIABLES")
                        && introductionEditor.contains("extractVariables")
                        && introductionEditor.contains("applyVariables")
                        && introductionEditor.contains("variables.toml")
                        && introductionEditor.contains("putFolderFiles")
                        && introductionEditor.contains("extractCommissioners")
                        && introductionEditor.contains("extractFactions")
                        && introductionEditor.contains("applyParticipants"),
                "订单介绍页面必须可按样板修改变量文本，并新增、复制、删除和修改委托人与派系");
        require(screen.contains("isAppendDropdownField")
                        && screen.contains("appendCsvOption")
                        && editorOptions.contains("introductionOrderTypes")
                        && editorOptions.contains("introductionCargoTypes")
                        && editorOptions.contains("introductionCargoTemplates")
                        && screen.contains("commissionerIds(selectedIntroductionTemplate, false)")
                        && screen.contains("commissionerIds(selectedIntroductionTemplate, true)"),
                "样板和介绍文本的多值条件必须支持可编辑文本框与下拉追加");
        require(service.contains("replaceScalar(previous.get(gameplayPath)")
                        && service.contains("replaceScalar(previous.get(lifetimePath)")
                        && service.contains("replaceScalar(previous.get(distancePath)")
                        && service.contains("replaceScalar(previous.get(orderMachinePath)")
                        && service.contains("replaceStringArray(packingMachineText, \"inputValues\", packingInputs)")
                        && service.contains("replaceScalar(previous.get(playerStationLimitPath)")
                        && service.contains("replaceStringArray(previous.get(wildStationStructuresPath)")
                        && service.contains("validateWildStationStructures")
                        && service.contains("validateSettings("),
                "全局与机器设置必须在服务端校验，并原子写回现有配置文件");
        require(wildConfig.contains("boolean enabled")
                        && wildConfig.contains("normalized.endsWith(\"%\")")
                        && wildConfig.contains("entry.enabled()")
                        && service.contains("nbtFiles(TemplateDirectories.wildStations())")
                        && service.contains("nbtFiles(TemplateDirectories.cargos())"),
                "野外站点页面必须从专用目录枚举文件，并持久化启用、距离与百分比几率");
        require(service.contains("cargoFileDetails(cargoFiles)")
                        && service.contains("CargoTemplateService.configuredSize(file)")
                        && menu.contains("snapshot.cargoFileDetails()")
                        && editorFields.contains("field(\"cargo_file\"")
                        && editorFields.contains("field(\"cargo_size\"")
                        && screen.contains("loadCargoFileDraft"),
                "货柜文件页面必须同步并显示每个 NBT 蓝图的规格大小");
        require(modifierConfig.contains("REWARD_POOL_MODIFIERS")
                        && modifierConfig.contains("Integer.parseInt(value)")
                        && service.contains("validateModifierSettings")
                        && service.contains("replaceStringArray(modifierText")
                        && service.contains("rewardPoolFiles"),
                "词条奖励池配置必须支持负整数分数、文件选择和服务端校验发布");
        require(screen.contains("field.blank_uses_global")
                        && screen.contains("box.setHint(Component.translatable")
                        && screen.contains("private int fieldInputOffset(FieldDef field)")
                        && screen.contains("font.width(Component.translatable(field.label())) + 14")
                        && !screen.contains("目的地距离下限（不填遵循全局设置）"),
                "订单距离字段应使用短标签、动态输入框起点，并在输入框内提示留空沿用全局设置");
        require(jeiPlugin.contains("addGhostIngredientHandler(AdminOrderEditorScreen.class")
                        && jeiHandler.contains("screen.acceptJeiItem(selected)")
                        && screen.contains("jeiItemTargetArea()"),
                "奖励物品 ID 必须支持从 JEI 拖入");
        require(!builtins.contains("yuushya:marble"),
                "默认建材奖励池不得再包含 yuushya:marble");
        require(!screen.contains("admin_editor.save_draft") && !screen.contains("void saveDraft()"),
                "表单已经自动暂存时不得保留重复的保存本条草稿按钮");
        require(screen.contains("AdminEditorFieldCatalog.fields(fieldPage())")
                        && screen.contains("AdminEditorOptions.appendCsv")
                        && screen.contains("registerScrollbar(")
                        && editorFields.contains("public enum Page")
                        && editorOptions.contains("Pure collection helpers")
                        && editorLayout.contains("Centralizes the editor's panel geometry")
                        && screen.contains("AdminEditorTabs.primary()")
                        && editorTabs.contains("Immutable tab definitions")
                        && screen.contains("AdminEditorEntryCodec.serializeOrder(draft)")
                        && editorCodec.contains("Encodes and decodes the compact configuration rows"),
                "Editor 主界面必须将字段目录、下拉集合处理和布局计算委托给独立组件");
        System.out.println("Admin order editor regression checks passed.");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(relative), StandardCharsets.UTF_8);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
