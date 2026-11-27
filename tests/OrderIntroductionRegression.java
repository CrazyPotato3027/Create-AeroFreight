// SPDX-License-Identifier: MPL-2.0

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 保护结构化订单介绍的配置、生成快照、同步、界面和错误提示边界。 */
public final class OrderIntroductionRegression {
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String config = read(root, "src/main/java/cn/blockforge/generated/createareofreight/infrastructure/config/OrderIntroductionConfig.java");
        String snapshot = read(root, "src/main/java/cn/blockforge/generated/createareofreight/OrderIntroduction.java");
        String orders = read(root, "src/main/java/cn/blockforge/generated/createareofreight/FreightOrdersConfig.java");
        String world = read(root, "src/main/java/cn/blockforge/generated/createareofreight/StationWorldData.java");
        String orderFactory = read(root, "src/main/java/cn/blockforge/generated/createareofreight/FreightOrderFactory.java");
        String modConfigs = read(root, "src/main/java/cn/blockforge/generated/createareofreight/infrastructure/config/ModConfigs.java");
        String service = read(root, "src/main/java/cn/blockforge/generated/createareofreight/admin/AdminOrderEditorService.java");
        String wildScreen = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/DispatchStationScreen.java");
        String playerScreen = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/PlayerDispatchStationScreen.java");
        String stationScreen = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/StationOrderScreen.java");
        String panel = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/OrderIntroductionPanel.java");
        String adminScreen = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/AdminOrderEditorScreen.java");
        String zh = read(root, "src/main/resources/assets/create_aerofreight/lang/zh_cn.json");

        require(config.contains(".resolve(\"orders\").resolve(\"introductions\")")
                        && config.contains("templates.toml") && config.contains("|folder=")
                        && config.contains("variables.toml") && config.contains("loadVariables")
                        && config.contains("writeDefaultTemplateFolder")
                        && config.contains("new VariableTexts(defaultVariableValues())"),
                "每个介绍样板必须使用独立文件夹和可编辑 variables.toml");
        for (String layout : new String[]{"client_profile", "freight_telegram", "faction_contract", "travel_journal", "mission_briefing"})
            require(config.contains("\"" + layout + "\""), "缺少内置介绍样板：" + layout);
        require(config.contains("compactDefaultContentFile") && config.contains("compactContentId")
                        && config.contains("|orderTypes=*|cargoTypes=*|cargoTemplates=*|sizes=*")
                        && config.contains("货物规格与 NBT 默认使用 *")
                        && config.contains("legacyDefaultFolderIsGenerated(folder, template)")
                        && config.contains("deleteTree(folder)"),
                "默认样板必须仅生成四份通用文案，货物 NBT 与规格使用 *，并只迁移未经修改的旧默认目录");
        require(config.contains("orderTypes") && config.contains("cargoTypes")
                        && config.contains("cargoTemplates") && config.contains("minimumDistance")
                        && config.contains("specificity()") && config.contains("weighted("),
                "样板与文本必须按订单类型、货物种类、NBT、距离和权重选择");
        require(config.contains("cargo_handling") && config.contains("route_note")
                        && config.contains("deadline_note") && config.contains("cargo_scale")
                        && config.contains("cargo_description") && config.contains("values.put(\"scale_intro\"")
                        && config.contains("variables.get(\"scale_intro_\" + scale)")
                        && config.contains("defaultVariableValues()"),
                "预置文案必须从当前样板变量词库读取货物类型、距离、订单类型和规格文本");
        for (String spokenScale : new String[]{"小号货箱", "一些货物", "大量货物", "重型货物"})
            require(config.contains("\"" + spokenScale + "\""), "缺少口语化货物规格：" + spokenScale);
        require(config.contains("小号${cargo_type}货物")
                        && config.contains("一些${cargo_type}货物")
                        && config.contains("大量${cargo_type}货物")
                        && config.contains("一批重型${cargo_type}货物"),
                "组合后的货物种类描述必须追加“货物”后缀");
        require(config.contains("捎话：") && config.contains("到了以后回个信就行。")
                        && config.contains("烦请将") && config.contains("保留对货物损失、短缺或损坏的追责权利。")
                        && config.contains("密级：内部流转") && config.contains("[记录缺失]")
                        && config.contains("本任务不在公开派单清单中。") && config.contains("装卸提示："),
                "五种预生成介绍必须使用规整且彼此鲜明的文案风格");
        require(config.contains("嗨，接班的朋友：") && config.contains("路上嘛，")
                        && config.contains("到了替我向收货人问声好！"),
                "航路手记必须保持口语化留言风格");
        require(config.contains("DEFAULT_VARIANT_COUNT = 4") && config.contains("contentId(scale, variant)")
                        && config.contains("List<DefaultCommissioner> commissioners")
                        && config.contains("gu_tang") && config.contains("han_chuan")
                        && config.contains("tang_jin") && config.contains("xia_fan")
                        && config.contains("gu_lin"),
                "五个默认样板必须各自包含四种文案变体，并新增两名委托人");
        require(config.contains("player:<正版玩家 UUID>") && config.contains("defaultPlayerAvatar")
                        && config.contains("UUID.fromString(profileId)")
                        && panel.contains("PlayerFaceRenderer.draw")
                        && panel.contains("fetchProfile(profileId, false)")
                        && panel.contains("getSkinManager().getOrLoad(profile)")
                        && panel.contains("DefaultPlayerSkin.get(profileId)"),
                "委托人头像必须支持正版玩家 UUID、异步皮肤加载和默认皮肤回退");
        require(config.contains("combinedDefaultFilesAreGenerated") && config.contains("fileEqualsAny")
                        && config.contains("combinedDefaultTemplateIndex")
                        && config.contains("legacyDefaultContentFile")
                        && config.contains("version2DefaultContentFile")
                        && config.contains("version3DefaultContentFile")
                        && config.contains("version4DefaultContentFile")
                        && config.contains("writeDefaultFactions") && config.contains("version5DefaultRulesFile")
                        && config.contains("人工修改后不会被自动覆盖"),
                "旧默认单文件只有逐文件验证通过后才能迁移，管理员修改的内容不得被覆盖或删除");
        require(snapshot.contains("schemaVersion") && snapshot.contains("commissionerName")
                        && snapshot.contains("templateDisplayName") && snapshot.contains("TemplateDisplayName")
                        && snapshot.contains("withTemplateDisplayName")
                        && snapshot.contains("destinationStationName")
                        && snapshot.contains("destinationStationAnnouncement")
                        && snapshot.contains("DestinationStationAnnouncement")
                        && snapshot.contains("factionName") && snapshot.contains("write(FriendlyByteBuf")
                        && snapshot.contains("CompoundTag save()"),
                "订单介绍必须保存结构化字段并支持网络与 NBT 快照");
        require(orderFactory.contains("OrderIntroductionConfig.resolve")
                        && orderFactory.contains("template.introductionLocked()")
                        && orderFactory.contains("withDestinationAnnouncement")
                        && orderFactory.contains("PlayerStationAnnouncementConfig.publishableText")
                        && world.contains("OrderIntroductionConfig.withCurrentTemplateDisplayName(introduction).write(buffer)")
                        && world.contains("OrderIntroductionConfig.withCurrentTemplateDisplayName(introduction).save()")
                        && world.contains("tag.put(\"Introduction\"")
                        && world.contains("OrderIntroduction.read(buffer)")
                        && !world.contains("getString(\"Description\")"),
                "新订单必须生成并固化介绍快照，旧订单必须补全当前样板名称，且不得读取旧 Description 字段");
        require(config.contains("String lockedTemplateId, String lockedContentId")
                        && config.contains("definition.contents().get(lockedContentId)")
                        && modConfigs.contains("validateLockedOrderIntroductions")
                        && service.contains("validateLockedIntroductions")
                        && adminScreen.contains("locked_introduction_template")
                        && adminScreen.contains("locked_introduction_content")
                        && adminScreen.contains("status_introduction_locked_by_order"),
                "锁定介绍必须绕过随机正文选择，并在热加载、Editor 发布、联动选择和删除时保护引用");
        require(!orders.contains("String description") && !orders.contains("case \"description\"")
                        && !adminScreen.contains("new FieldDef(\"description\"")
                        && !adminScreen.contains("append(entry, \"description\""),
                "订单模板与编辑器不得继续兼容旧 description 字段");
        require(modConfigs.contains("OrderIntroductionConfig.prepareReload()")
                        && modConfigs.contains("OrderIntroductionConfig.apply(preparedIntroductions)"),
                "介绍配置必须参与热加载的先校验后原子应用流程");
        require(wildScreen.contains("extends StationOrderScreen<")
                        && playerScreen.contains("extends StationOrderScreen<")
                        && stationScreen.contains("OrderIntroductionPanel.renderHeader")
                        && stationScreen.contains("OrderIntroductionPanel.renderBodyLine")
                        && stationScreen.contains("announcementScroll, value -> announcementScroll = value")
                        && stationScreen.contains("descriptionScroll, value -> descriptionScroll = value")
                        && stationScreen.contains("int noticeHeight = hasAnnouncement ? contentHeight / 3 : 0")
                        && stationScreen.contains("y + descriptionHeight + GAP, panelWidth, noticeHeight")
                        && stationScreen.contains("if (sameDescription && sameAnnouncement) return previous")
                        && playerScreen.contains("if (!selectedId.equals(selectedMapOrderId())) resetOrderDetailsScroll()")
                        && panel.contains("renderAnnouncementHeader")
                        && panel.contains("introduction.templateDisplayName()")
                        && !panel.contains("layoutName(introduction.layout())"),
                "两个配送站必须共用右侧详情，介绍和公告按二比一排列并独立滚动");
        require(config.contains("ResourceLocation.tryParse(qualified)")
                        && config.contains("examplemod:letter"),
                "订单介绍配置必须允许第三方模组提供带命名空间的样式 ID");
        require(zh.contains("\"command.create_aerofreight.reload_config.failure\": \"加载错误：%s\""),
                "热加载失败必须在聊天栏显示“加载错误：原因”");
        System.out.println("Order introduction regression checks passed.");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(relative), StandardCharsets.UTF_8);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
