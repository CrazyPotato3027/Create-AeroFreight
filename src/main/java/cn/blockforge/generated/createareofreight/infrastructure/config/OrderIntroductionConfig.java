// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.config;

import cn.blockforge.generated.createareofreight.api.order.OrderIntroductionVariableContext;
import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import cn.blockforge.generated.createareofreight.application.order.OrderIntroductionVariables;

import static cn.blockforge.generated.createareofreight.LocalizedMessages.text;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.failure;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.stateFailure;

import cn.blockforge.generated.createareofreight.application.order.WeightedSelector;
import cn.blockforge.generated.createareofreight.OrderIntroduction;
import cn.blockforge.generated.createareofreight.BuiltinIntroductionTranslation;
import cn.blockforge.generated.createareofreight.BuiltinFreightNames;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.CargoTemplateService;
import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** 外置订单介绍样板、委托人和匹配规则。 */
public final class OrderIntroductionConfig {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int DEFAULT_VARIANT_COUNT = 4;
    private static final String ANIMAL_TEMPLATE_ID = "animal_transport";
    private static final String ANIMAL_INDEX_ROW = "template=animal_transport|folder=animal_transport|orderTypes=animal|cargoTypes=*|cargoTemplates=*|weight=1|enabled=true";
    private static final Pattern INDEX_ARRAY = Pattern.compile("(?m)^\\h*(?:templates|\"templates\"|'templates')\\h*=\\h*\\[");
    /** 每个样板 variables.toml 中可独立覆盖的文本变量。 */
    public static final List<String> VARIABLE_KEYS = List.of(
            "order_type_normal", "order_type_express",
            "cargo_scale_small", "cargo_scale_medium", "cargo_scale_large", "cargo_scale_docking", "cargo_scale_custom",
            "cargo_description_small", "cargo_description_medium", "cargo_description_large",
            "cargo_description_docking", "cargo_description_custom",
            "scale_intro_small", "scale_intro_medium", "scale_intro_large", "scale_intro_docking", "scale_intro_custom",
            "distance_tier_near", "distance_tier_medium", "distance_tier_far",
            "delivery_priority_normal", "delivery_priority_express",
            "deadline_note_normal", "deadline_note_express",
            "cargo_handling_agricultural", "cargo_handling_industrial", "cargo_handling_special", "cargo_handling_default",
            "route_note_near", "route_note_medium", "route_note_far");
    private static volatile Snapshot current = new Snapshot(List.of(), 0);

    private OrderIntroductionConfig() {}

    public record Prepared(Snapshot snapshot, int fileCount) {
        /** 校验订单模板锁定的样板与介绍文本是否存在于本次待应用快照中。 */
        public String validateLockedReference(String templateId, String contentId) {
            return lockedReferenceError(snapshot, templateId, contentId);
        }
    }

    public static Path directory() {
        return FMLPaths.CONFIGDIR.get().resolve(ModConfigs.CONFIG_DIRECTORY)
                .resolve("orders").resolve("introductions").normalize();
    }

    public static void prepareDefaults() {
        prepareDefaults(directory());
    }

    static void prepareDefaults(Path root) {
        try {
            Files.createDirectories(root);
            boolean generatedDefaults = prepareDefaultIndex(root);
            if (generatedDefaults) {
                for (DefaultTemplate template : DEFAULT_TEMPLATES) {
                    Path folder = root.resolve(template.id());
                    if (legacyDefaultFolderIsGenerated(folder, template)) deleteTree(folder);
                    if (!Files.isDirectory(folder)) writeDefaultTemplateFolder(root, template);
                    else writeIfMissing(folder.resolve("variables.toml"), defaultVariablesFile());
                }
            }
            prepareAnimalTemplate(root, generatedDefaults);
        } catch (IOException exception) {
            throw stateFailure(text("message.create_aerofreight.validation.introduction_prepare", "无法准备订单介绍配置目录：%s", root), exception);
        }
    }

    public static void loadInitial() {
        try {
            Prepared prepared = prepareReload();
            apply(prepared);
        } catch (Exception exception) {
            LOGGER.error("加载订单介绍配置失败，保留空介绍配置：{}", usefulMessage(exception), exception);
        }
    }

    public static Prepared prepareReload() throws IOException {
        return prepareReload(directory());
    }

    static Prepared prepareReload(Path root) throws IOException {
        Path indexPath = root.resolve("templates.toml");
        CommentedConfig index = parse(indexPath, root);
        List<String> entries = stringList(index, "templates", indexPath, root, false);
        if (entries.isEmpty()) throw invalid(root, indexPath, "templates", text("message.create_aerofreight.validation.enabled_entry_required", "至少需要一个启用的样板条目"));
        List<TemplateRule> templates = new ArrayList<>();
        int files = 1;
        Set<String> ids = new LinkedHashSet<>();
        for (int entryIndex = 0; entryIndex < entries.size(); entryIndex++) {
            Map<String, String> values = splitEntry(entries.get(entryIndex), indexPath, root,
                    "templates[" + entryIndex + "]");
            String templateId = required(values, "template", indexPath, root, "templates[" + entryIndex + "]");
            if (!booleanValue(values.getOrDefault("enabled", "true"), indexPath, root,
                    "templates[" + entryIndex + "].enabled")) continue;
            if (!ids.add(templateId)) throw invalid(root, indexPath, "templates[" + entryIndex + "].template", text("message.create_aerofreight.validation.template_id_duplicate", "样板 ID 重复：%s", templateId));
            String fileName = values.getOrDefault("file", "").trim();
            LoadedTemplate loaded;
            if (!fileName.isEmpty()) {
                if (!safeName(fileName) || !fileName.toLowerCase(Locale.ROOT).endsWith(".toml"))
                    throw invalid(root, indexPath, "templates[" + entryIndex + "].file", text("message.create_aerofreight.validation.root_toml", "必须是根目录下的 TOML 文件名"));
                Path file = root.resolve(fileName).normalize();
                if (!file.getParent().equals(root) || !Files.isRegularFile(file))
                    throw invalid(root, indexPath, "templates[" + entryIndex + "].file", text("message.create_aerofreight.validation.template_file", "找不到样板文件：%s", fileName));
                loaded = loadCombinedTemplate(root, file, templateId);
            } else {
                String folderName = values.getOrDefault("folder", templateId).trim();
                if (!safeName(folderName)) throw invalid(root, indexPath, "templates[" + entryIndex + "].folder", text("message.create_aerofreight.validation.simple_folder", "必须是简单文件夹名称"));
                Path folder = root.resolve(folderName).normalize();
                if (!folder.getParent().equals(root) || !Files.isDirectory(folder))
                    throw invalid(root, indexPath, "templates[" + entryIndex + "].folder", text("message.create_aerofreight.validation.template_folder_missing", "找不到样板文件夹：%s", folderName));
                loaded = loadTemplate(root, folder, templateId);
            }
            files += loaded.fileCount();
            templates.add(new TemplateRule(loaded.definition(), matcher(values.get("ordertypes")),
                    matcher(values.get("cargotypes")), matcher(values.get("cargotemplates")),
                    positiveWeight(values.getOrDefault("weight", "1"), indexPath, root,
                            "templates[" + entryIndex + "].weight")));
        }
        if (templates.isEmpty()) throw invalid(root, indexPath, "templates", text("message.create_aerofreight.validation.no_enabled_templates", "没有启用的订单介绍样板"));
        return new Prepared(new Snapshot(List.copyOf(templates), files), files);
    }

    public static void apply(Prepared prepared) {
        current = prepared.snapshot();
    }

    public static int fileCount() {
        return current.fileCount();
    }

    /** 为旧订单快照补全样板显示名称；已经固化的有效名称保持不变。 */
    public static OrderIntroduction withCurrentTemplateDisplayName(OrderIntroduction introduction) {
        if (introduction == null || introduction.isEmpty()) return OrderIntroduction.EMPTY;
        String existing = introduction.templateDisplayName().trim();
        if (!existing.isEmpty() && !existing.equalsIgnoreCase(introduction.templateId())) return introduction;
        String configured = current.templates().stream()
                .map(TemplateRule::definition)
                .filter(template -> template.id().equals(introduction.templateId()))
                .map(TemplateDefinition::displayName)
                .filter(name -> !name.isBlank())
                .findFirst().orElseGet(() -> defaultDisplayName(introduction.templateId()));
        return introduction.withTemplateDisplayName(configured);
    }

    public static OrderIntroduction resolve(String orderId, String orderType, String cargoType,
                                            String cargoTemplate, int width, int height, int length,
                                            int distanceBlocks, String destinationName, long seed) {
        return resolve(orderId, orderType, cargoType, cargoTemplate, width, height, length,
                distanceBlocks, destinationName, seed, "", "");
    }

    /**
     * 生成订单介绍。指定样板和正文 ID 时跳过两级权重选择，但仍从该正文允许的委托人中抽取角色。
     */
    public static OrderIntroduction resolve(String orderId, String orderType, String cargoType,
                                            String cargoTemplate, int width, int height, int length,
                                            int distanceBlocks, String destinationName, long seed,
                                            String lockedTemplateId, String lockedContentId) {
        return resolve(orderId, orderType, cargoType, cargoTemplate, width, height, length, distanceBlocks,
                destinationName, seed, lockedTemplateId, lockedContentId, null);
    }

    public static OrderIntroduction resolve(OrderIntroductionVariableContext order, long seed,
                                            String lockedTemplateId, String lockedContentId) {
        return resolve(order.orderId(), order.orderType(), order.cargoType(), order.cargoTemplate(),
                order.width(), order.height(), order.length(), order.distanceBlocks(), order.destinationName(),
                seed, lockedTemplateId, lockedContentId, order);
    }

    private static OrderIntroduction resolve(String orderId, String orderType, String cargoType,
                                             String cargoTemplate, int width, int height, int length,
                                             int distanceBlocks, String destinationName, long seed,
                                             String lockedTemplateId, String lockedContentId,
                                             OrderIntroductionVariableContext variableContext) {
        String effectiveTemplate = cargoTemplate == null || cargoTemplate.isBlank()
                ? CargoTemplateService.defaultTemplate(width, height, length) : cargoTemplate;
        Context context = new Context(orderId, normalizeOrderType(orderType), cargoType, normalizeTemplate(effectiveTemplate),
                width + "x" + height + "x" + length, width, height, length,
                Math.max(0, distanceBlocks), destinationName == null ? "" : destinationName,
                variableContext != null && variableContext.templateSource() == OrderTemplateSource.ANIMAL);
        RandomSource random = RandomSource.create(seed);
        boolean locked = lockedTemplateId != null && !lockedTemplateId.isBlank()
                && lockedContentId != null && !lockedContentId.isBlank();
        TemplateRule selectedTemplate = locked
                ? current.templates().stream()
                .filter(rule -> rule.definition().id().equals(lockedTemplateId)).findFirst().orElse(null)
                : weighted(random, best(current.templates().stream()
                .filter(rule -> rule.matches(context)).toList()), TemplateRule::weight);
        if (selectedTemplate == null) return OrderIntroduction.EMPTY;
        TemplateDefinition definition = selectedTemplate.definition();
        ContentDefinition content;
        if (locked) {
            content = definition.contents().get(lockedContentId);
        } else {
            List<ContentRule> contentCandidates = definition.rules().stream()
                    .filter(rule -> rule.matches(context) && definition.contents().containsKey(rule.contentId())).toList();
            ContentRule selectedRule = weighted(random, best(contentCandidates), ContentRule::weight);
            content = selectedRule == null ? null : definition.contents().get(selectedRule.contentId());
        }
        if (content == null) return OrderIntroduction.EMPTY;
        List<Commissioner> commissioners = definition.commissioners().stream()
                .filter(person -> content.commissioners().isEmpty() || content.commissioners().contains(person.id()))
                .toList();
        Commissioner commissioner = weighted(random, commissioners, Commissioner::weight);
        if (commissioner == null) return OrderIntroduction.EMPTY;
        Faction faction = definition.factions().stream()
                .filter(candidate -> candidate.commissioners().contains(commissioner.id())).findFirst()
                .orElse(new Faction("", "", 1.0D, Set.of()));
        Map<String, String> placeholders = placeholders(context, commissioner, faction, definition.variables());
        Set<String> runtimeValues = Set.of("order_id", "cargo_type", "cargo_template", "cargo_size", "distance",
                "destination", "commissioner", "faction");
        var renderer = new OrderIntroductionVariables(placeholders, runtimeValues, variableContext);
        OrderIntroduction introduction = new OrderIntroduction(OrderIntroduction.CURRENT_SCHEMA, definition.id(), definition.displayName(),
                definition.layout(),
                renderer.render(content.title()), renderer.render(content.body()),
                commissioner.id(), commissioner.name(), faction.id(), faction.name(),
                renderer.render(content.signature()), commissioner.avatar(),
                definition.accentColor(), definition.secondaryColor());
        int variant = builtinVariant(definition, content, commissioner, faction);
        if (variant < 0) return introduction;
        Map<String, String> literals = new LinkedHashMap<>();
        placeholders.forEach((key, value) -> literals.put(key, runtimeValues.contains(key) ? value : renderer.render(value)));
        return introduction.withBuiltinTranslation(BuiltinIntroductionTranslation.of(introduction, variant + 1, literals,
                builtinVariableKeys(definition, commissioner, context)));
    }

    /** Default translations are opt-in by exact source text, never by a user-controlled ID alone. */
    private static int builtinVariant(TemplateDefinition definition, ContentDefinition content,
                                      Commissioner commissioner, Faction faction) {
        DefaultTemplate original = definition.id().equals(ANIMAL_TEMPLATE_ID)
                ? (commissioner.id().equals("steve") ? ANIMAL_TEMPLATE : LEGACY_ANIMAL_TEMPLATE)
                : DEFAULT_TEMPLATES.stream().filter(template -> template.id().equals(definition.id())).findFirst().orElse(null);
        if (original == null || !definition.displayName().equals(original.displayName())
                || !content.title().equals(original.titlePattern())
                || !content.signature().equals(original.signaturePattern())
                || !definition.variables().values().equals(defaultVariableValues())
                || !faction.id().equals(original.factionId()) || !faction.name().equals(original.factionName())
                || original.commissioners().stream().noneMatch(person -> person.id().equals(commissioner.id())
                        && person.name().equals(commissioner.name()))) return -1;
        return original.bodyPatterns().indexOf(content.body());
    }

    private static Map<String, String> builtinVariableKeys(TemplateDefinition definition, Commissioner commissioner, Context context) {
        String prefix = BuiltinIntroductionTranslation.PREFIX;
        String variablePrefix = prefix + "variable.";
        String type = "express".equals(context.orderType()) ? "express" : "normal";
        String scale = scaleKey(context.width(), context.height(), context.length());
        String distance = distanceKey(context.distance());
        Map<String, String> keys = new LinkedHashMap<>();
        for (String variable : List.of("order_type", "delivery_priority", "deadline_note"))
            keys.put(variable, variablePrefix + variable + "_" + type);
        for (String variable : List.of("cargo_scale", "cargo_description", "scale_intro"))
            keys.put(variable, variablePrefix + variable + "_" + scale);
        keys.put("distance_tier", variablePrefix + "distance_tier_" + distance);
        keys.put("route_note", variablePrefix + "route_note_" + distance);
        keys.put("cargo_handling", variablePrefix + "cargo_handling_" + cargoHandlingKey(context.cargoType()));
        keys.put("commissioner", prefix + definition.id() + ".commissioner." + commissioner.id());
        keys.put("faction", prefix + definition.id() + ".faction");
        var cargo = BuiltinFreightNames.find(context.cargoType());
        if (cargo != null) keys.put("cargo_type", "freight.create_aerofreight.category." + cargo.key());
        if ("野外配送站".equals(context.destination()))
            keys.put("destination", "screen.create_aerofreight.wild_station_name");
        return Map.copyOf(keys);
    }

    private static String lockedReferenceError(Snapshot snapshot, String templateId, String contentId) {
        if (templateId == null || templateId.isBlank()) return text("message.create_aerofreight.validation.introduction_unselected", "未选择介绍样板");
        if (contentId == null || contentId.isBlank()) return text("message.create_aerofreight.validation.content_unselected", "未选择介绍文本");
        TemplateDefinition definition = snapshot.templates().stream()
                .map(TemplateRule::definition)
                .filter(candidate -> candidate.id().equals(templateId))
                .findFirst().orElse(null);
        if (definition == null) return text("message.create_aerofreight.validation.template_unavailable", "介绍样板不存在或未启用：%s", templateId);
        if (!definition.contents().containsKey(contentId))
            return text("message.create_aerofreight.validation.content_unavailable", "样板 %s 中不存在介绍文本：%s", templateId, contentId);
        return null;
    }

    private static LoadedTemplate loadTemplate(Path root, Path folder, String expectedId) throws IOException {
        Path templatePath = folder.resolve("template.toml");
        Path factionPath = folder.resolve("factions.toml");
        Path rulesPath = folder.resolve("rules.toml");
        Path variablesPath = folder.resolve("variables.toml");
        CommentedConfig template = parse(templatePath, root);
        String id = string(template, "id", expectedId);
        if (!expectedId.equals(id)) throw invalid(root, templatePath, "id", text("message.create_aerofreight.validation.template_id_matches", "必须与 templates.toml 中的样板 ID 一致"));
        String displayName = displayName(string(template, "displayName", defaultDisplayName(id)),
                defaultDisplayName(id), templatePath, root);
        String layout = layoutId(string(template, "layout", expectedId), templatePath, root);
        int accent = color(string(template, "accentColor", "#D0A85C"), templatePath, root, "accentColor");
        int secondary = color(string(template, "secondaryColor", "#49636B"), templatePath, root, "secondaryColor");
        VariableTexts variables = loadVariables(root, variablesPath);

        CommentedConfig factionConfig = parse(factionPath, root);
        List<Commissioner> commissioners = parseCommissioners(stringList(factionConfig, "commissioners", factionPath, root, false), factionPath, root);
        if (commissioners.isEmpty()) throw invalid(root, factionPath, "commissioners", text("message.create_aerofreight.validation.commissioner_entry_required", "至少需要一名委托人"));
        Set<String> commissionerIds = commissioners.stream().map(Commissioner::id).collect(java.util.stream.Collectors.toSet());
        List<Faction> factions = parseFactions(stringList(factionConfig, "factions", factionPath, root, false), factionPath, root, commissionerIds);
        if (factions.isEmpty()) throw invalid(root, factionPath, "factions", text("message.create_aerofreight.validation.faction_entry_required", "至少需要一个势力"));

        Path contentsFolder = folder.resolve("contents");
        if (!Files.isDirectory(contentsFolder)) throw invalid(root, templatePath, "contents", text("message.create_aerofreight.validation.missing_contents", "缺少 contents 文件夹"));
        Map<String, ContentDefinition> contents = new LinkedHashMap<>();
        int contentFiles = 0;
        try (Stream<Path> stream = Files.list(contentsFolder)) {
            for (Path contentPath : stream.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".toml"))
                    .sorted().toList()) {
                CommentedConfig parsed = parse(contentPath, root);
                String fallbackId = contentPath.getFileName().toString().replaceFirst("(?i)\\.toml$", "");
                String contentId = string(parsed, "id", fallbackId);
                if (!safeId(contentId)) throw invalid(root, contentPath, "id", text("message.create_aerofreight.validation.id_charset", "仅允许字母、数字、下划线、点和连字符"));
                if (contents.containsKey(contentId)) throw invalid(root, contentPath, "id", text("message.create_aerofreight.validation.content_id_duplicate", "介绍内容 ID 重复：%s", contentId));
                String title = string(parsed, "title", "货运委托");
                String body = requiredString(parsed, "body", contentPath, root);
                if (body.length() > 4096) throw invalid(root, contentPath, "body", text("message.create_aerofreight.validation.length_4096", "长度不能超过 4096 个字符"));
                Set<String> allowed = Set.copyOf(stringList(parsed, "commissioners", contentPath, root, true));
                for (String commissioner : allowed) if (!commissionerIds.contains(commissioner))
                    throw invalid(root, contentPath, "commissioners", text("message.create_aerofreight.validation.commissioner_unknown", "未知委托人 ID：%s", commissioner));
                contents.put(contentId, new ContentDefinition(contentId, title, body,
                        string(parsed, "signature", "${commissioner} · ${faction}"), allowed));
                contentFiles++;
            }
        }
        if (contents.isEmpty()) throw invalid(root, templatePath, "contents", text("message.create_aerofreight.validation.content_file_required", "至少需要一个介绍内容文件"));

        CommentedConfig ruleConfig = parse(rulesPath, root);
        List<String> rawRules = stringList(ruleConfig, "rules", rulesPath, root, false);
        List<ContentRule> rules = new ArrayList<>();
        for (int index = 0; index < rawRules.size(); index++) {
            String field = "rules[" + index + "]";
            Map<String, String> values = splitEntry(rawRules.get(index), rulesPath, root, field);
            String contentId = required(values, "content", rulesPath, root, field);
            if (!contents.containsKey(contentId)) throw invalid(root, rulesPath, field + ".content", text("message.create_aerofreight.validation.content_unknown", "未知介绍内容：%s", contentId));
            int minimum = nonNegativeInt(values.getOrDefault("mindistance", "0"), rulesPath, root, field + ".minDistance");
            int maximum = nonNegativeInt(values.getOrDefault("maxdistance", "30000000"), rulesPath, root, field + ".maxDistance");
            if (maximum < minimum) throw invalid(root, rulesPath, field, text("message.create_aerofreight.validation.distance_min_max", "maxDistance 不能小于 minDistance"));
            rules.add(new ContentRule(contentId, matcher(values.get("ordertypes")), matcher(values.get("cargotypes")),
                    matcher(values.get("cargotemplates")), matcher(values.get("sizes")), minimum, maximum,
                    positiveWeight(values.getOrDefault("weight", "1"), rulesPath, root, field + ".weight")));
        }
        if (rules.isEmpty()) throw invalid(root, rulesPath, "rules", text("message.create_aerofreight.validation.matching_rule_required", "至少需要一条内容匹配规则"));
        return new LoadedTemplate(new TemplateDefinition(id, displayName, layout, accent, secondary,
                Map.copyOf(contents), List.copyOf(rules), List.copyOf(factions), List.copyOf(commissioners), variables),
                4 + contentFiles);
    }

    /** 新版紧凑格式：一个 TOML 同时保存显示设置、势力、委托人、正文和匹配规则。 */
    private static LoadedTemplate loadCombinedTemplate(Path root, Path path, String expectedId) throws IOException {
        CommentedConfig parsed = parse(path, root);
        String id = string(parsed, "id", expectedId);
        if (!expectedId.equals(id)) throw invalid(root, path, "id", text("message.create_aerofreight.validation.template_id_matches", "必须与 templates.toml 中的样板 ID 一致"));
        String displayName = displayName(string(parsed, "displayName", defaultDisplayName(id)),
                defaultDisplayName(id), path, root);
        String layout = layoutId(string(parsed, "layout", expectedId), path, root);
        int accent = color(string(parsed, "accentColor", "#D0A85C"), path, root, "accentColor");
        int secondary = color(string(parsed, "secondaryColor", "#49636B"), path, root, "secondaryColor");

        List<Commissioner> commissioners = new ArrayList<>();
        Set<String> commissionerIds = new LinkedHashSet<>();
        List<CommentedConfig> commissionerTables = configTables(parsed, "commissioners", path, root);
        for (int index = 0; index < commissionerTables.size(); index++) {
            CommentedConfig table = commissionerTables.get(index);
            String field = "commissioners[" + index + "]";
            String commissionerId = tableRequired(table, "id", path, root, field + ".id");
            if (!commissionerIds.add(commissionerId))
                throw invalid(root, path, field + ".id", text("message.create_aerofreight.validation.commissioner_duplicate", "委托人 ID 重复：%s", commissionerId));
            commissioners.add(new Commissioner(commissionerId,
                    tableRequired(table, "name", path, root, field + ".name"),
                    positiveWeight(tableScalar(table, "weight", "1"), path, root, field + ".weight"),
                    avatarValue(tableScalar(table, "avatar", "initial"), path, root, field + ".avatar")));
        }
        if (commissioners.isEmpty()) throw invalid(root, path, "commissioners", text("message.create_aerofreight.validation.commissioner_entry_required", "至少需要一名委托人"));

        List<Faction> factions = new ArrayList<>();
        Set<String> factionIds = new LinkedHashSet<>();
        List<CommentedConfig> factionTables = configTables(parsed, "factions", path, root);
        for (int index = 0; index < factionTables.size(); index++) {
            CommentedConfig table = factionTables.get(index);
            String field = "factions[" + index + "]";
            String factionId = tableRequired(table, "id", path, root, field + ".id");
            if (!factionIds.add(factionId)) throw invalid(root, path, field + ".id", text("message.create_aerofreight.validation.faction_duplicate", "势力 ID 重复：%s", factionId));
            Set<String> linked = Set.copyOf(tableStringList(table, "commissioners", path, root,
                    field + ".commissioners", false));
            for (String commissioner : linked) if (!commissionerIds.contains(commissioner))
                throw invalid(root, path, field + ".commissioners", text("message.create_aerofreight.validation.commissioner_unknown", "未知委托人 ID：%s", commissioner));
            factions.add(new Faction(factionId, tableRequired(table, "name", path, root, field + ".name"),
                    positiveWeight(tableScalar(table, "weight", "1"), path, root, field + ".weight"), linked));
        }
        if (factions.isEmpty()) throw invalid(root, path, "factions", text("message.create_aerofreight.validation.faction_entry_required", "至少需要一个势力"));

        Map<String, ContentDefinition> contents = new LinkedHashMap<>();
        List<ContentRule> rules = new ArrayList<>();
        List<CommentedConfig> variantTables = configTables(parsed, "variants", path, root);
        for (int index = 0; index < variantTables.size(); index++) {
            CommentedConfig table = variantTables.get(index);
            String field = "variants[" + index + "]";
            String contentId = tableRequired(table, "id", path, root, field + ".id");
            if (!safeId(contentId)) throw invalid(root, path, field + ".id", text("message.create_aerofreight.validation.id_charset", "仅允许字母、数字、下划线、点和连字符"));
            if (contents.containsKey(contentId)) throw invalid(root, path, field + ".id", text("message.create_aerofreight.validation.content_id_duplicate", "介绍内容 ID 重复：%s", contentId));
            String body = tableRequired(table, "body", path, root, field + ".body");
            if (body.length() > 4096) throw invalid(root, path, field + ".body", text("message.create_aerofreight.validation.length_4096", "长度不能超过 4096 个字符"));
            Set<String> allowed = Set.copyOf(tableStringList(table, "commissioners", path, root,
                    field + ".commissioners", true));
            for (String commissioner : allowed) if (!commissionerIds.contains(commissioner))
                throw invalid(root, path, field + ".commissioners", text("message.create_aerofreight.validation.commissioner_unknown", "未知委托人 ID：%s", commissioner));
            contents.put(contentId, new ContentDefinition(contentId,
                    tableScalar(table, "title", "货运委托"), body,
                    tableScalar(table, "signature", "${commissioner} · ${faction}"), allowed));

            int minimum = nonNegativeInt(tableScalar(table, "minDistance", "0"), path, root, field + ".minDistance");
            int maximum = nonNegativeInt(tableScalar(table, "maxDistance", "30000000"), path, root, field + ".maxDistance");
            if (maximum < minimum) throw invalid(root, path, field, text("message.create_aerofreight.validation.distance_min_max", "maxDistance 不能小于 minDistance"));
            rules.add(new ContentRule(contentId,
                    matcher(String.join(",", tableStringList(table, "orderTypes", path, root, field + ".orderTypes", true))),
                    matcher(String.join(",", tableStringList(table, "cargoTypes", path, root, field + ".cargoTypes", true))),
                    matcher(String.join(",", tableStringList(table, "cargoTemplates", path, root, field + ".cargoTemplates", true))),
                    matcher(String.join(",", tableStringList(table, "sizes", path, root, field + ".sizes", true))),
                    minimum, maximum,
                    positiveWeight(tableScalar(table, "weight", "1"), path, root, field + ".weight")));
        }
        if (contents.isEmpty()) throw invalid(root, path, "variants", text("message.create_aerofreight.validation.variant_required", "至少需要一个介绍文本变体"));
        return new LoadedTemplate(new TemplateDefinition(id, displayName, layout, accent, secondary,
                Map.copyOf(contents), List.copyOf(rules), List.copyOf(factions), List.copyOf(commissioners),
                new VariableTexts(defaultVariableValues())), 1);
    }

    private static List<Commissioner> parseCommissioners(List<String> entries, Path path, Path root) {
        List<Commissioner> result = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        for (int index = 0; index < entries.size(); index++) {
            String field = "commissioners[" + index + "]";
            Map<String, String> values = splitEntry(entries.get(index), path, root, field);
            String id = required(values, "id", path, root, field);
            if (!ids.add(id)) throw invalid(root, path, field, text("message.create_aerofreight.validation.commissioner_duplicate", "委托人 ID 重复：%s", id));
            result.add(new Commissioner(id, required(values, "name", path, root, field),
                    positiveWeight(values.getOrDefault("weight", "1"), path, root, field + ".weight"),
                    avatarValue(values.getOrDefault("avatar", "initial"), path, root, field + ".avatar")));
        }
        return result;
    }

    private static String avatarValue(String value, Path path, Path root, String field) {
        String avatar = value == null ? "initial" : value.trim();
        if (avatar.isEmpty() || "initial".equalsIgnoreCase(avatar)) return "initial";
        if ("steve".equalsIgnoreCase(avatar)) return "steve";
        if (!avatar.toLowerCase(Locale.ROOT).startsWith("player:"))
            throw invalid(root, path, field, text("message.create_aerofreight.validation.expected_avatar", "期望 initial、steve 或 player:<正版玩家 UUID>，错误值：%s", avatar));
        String profileId = avatar.substring("player:".length()).trim();
        try {
            return "player:" + UUID.fromString(profileId);
        } catch (IllegalArgumentException exception) {
            throw invalid(root, path, field, text("message.create_aerofreight.validation.expected_uuid", "玩家 UUID 格式不正确，错误值：%s", profileId));
        }
    }

    private static List<Faction> parseFactions(List<String> entries, Path path, Path root, Set<String> commissionerIds) {
        List<Faction> result = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        for (int index = 0; index < entries.size(); index++) {
            String field = "factions[" + index + "]";
            Map<String, String> values = splitEntry(entries.get(index), path, root, field);
            String id = required(values, "id", path, root, field);
            if (!ids.add(id)) throw invalid(root, path, field, text("message.create_aerofreight.validation.faction_duplicate", "势力 ID 重复：%s", id));
            Set<String> linked = matcher(values.get("commissioners"));
            if (linked.contains("*")) linked = commissionerIds;
            for (String commissioner : linked) if (!commissionerIds.contains(commissioner))
                throw invalid(root, path, field + ".commissioners", text("message.create_aerofreight.validation.commissioner_unknown", "未知委托人 ID：%s", commissioner));
            result.add(new Faction(id, required(values, "name", path, root, field),
                    positiveWeight(values.getOrDefault("weight", "1"), path, root, field + ".weight"), Set.copyOf(linked)));
        }
        return result;
    }

    private static Map<String, String> placeholders(Context context, Commissioner commissioner, Faction faction,
                                                    VariableTexts variables) {
        Map<String, String> values = new HashMap<>();
        values.put("order_id", context.orderId());
        boolean express = "express".equals(context.orderType());
        values.put("order_type", variables.get(express ? "order_type_express" : "order_type_normal"));
        values.put("cargo_type", context.cargoType());
        values.put("cargo_template", context.cargoTemplate());
        values.put("cargo_size", context.size());
        String scale = scaleKey(context.width(), context.height(), context.length());
        values.put("cargo_scale", variables.get("cargo_scale_" + scale));
        values.put("cargo_description", variables.get("cargo_description_" + scale));
        values.put("scale_intro", variables.get("scale_intro_" + scale));
        values.put("distance", Integer.toString(context.distance()));
        String distanceTier = distanceKey(context.distance());
        values.put("distance_tier", variables.get("distance_tier_" + distanceTier));
        values.put("destination", context.destination());
        values.put("commissioner", commissioner.name());
        values.put("faction", faction.name());
        values.put("delivery_priority", variables.get(express ? "delivery_priority_express" : "delivery_priority_normal"));
        values.put("deadline_note", variables.get(express ? "deadline_note_express" : "deadline_note_normal"));
        values.put("cargo_handling", variables.get("cargo_handling_" + cargoHandlingKey(context.cargoType())));
        values.put("route_note", variables.get("route_note_" + distanceTier));
        return values;
    }

    private static String scaleKey(int width, int height, int length) {
        if (width == 1 && height == 1 && length == 1) return "small";
        if (width == 2 && height == 2 && length == 3) return "medium";
        if (width == 3 && height == 3 && length == 5) return "large";
        if (width == 3 && height == 3 && length == 11) return "docking";
        return "custom";
    }

    private static String distanceKey(int distance) {
        if (distance < 2000) return "near";
        if (distance < 6000) return "medium";
        return "far";
    }

    private static String cargoHandlingKey(String cargoType) {
        return switch (cargoType) {
            case "农产", "畜产", "熟食", "酒水" -> "agricultural";
            case "机械", "矿物", "建材" -> "industrial";
            case "下界", "末地", "稀有" -> "special";
            default -> "default";
        };
    }

    private static <T> List<T> best(List<T> candidates) {
        if (candidates.isEmpty()) return candidates;
        int maximum = candidates.stream().mapToInt(value -> value instanceof TemplateRule rule
                ? rule.specificity() : ((ContentRule) value).specificity()).max().orElse(0);
        return candidates.stream().filter(value -> (value instanceof TemplateRule rule
                ? rule.specificity() : ((ContentRule) value).specificity()) == maximum).toList();
    }

    private static <T> T weighted(RandomSource random, List<T> values, java.util.function.ToDoubleFunction<T> weight) {
        return WeightedSelector.select(values, weight, random::nextDouble);
    }

    private static VariableTexts loadVariables(Path root, Path path) throws IOException {
        CommentedConfig config = parse(path, root);
        Map<String, String> values = new LinkedHashMap<>();
        for (String key : VARIABLE_KEYS) {
            Object raw = config.get(key);
            if (!(raw instanceof String text))
                throw invalid(root, path, key, text("message.create_aerofreight.validation.expected_string", "期望字符串"));
            if (text.length() > 1024) throw invalid(root, path, key, text("message.create_aerofreight.validation.length_1024", "长度不能超过 1024 个字符"));
            values.put(key, text);
        }
        return new VariableTexts(Map.copyOf(values));
    }

    /** 新建样板与旧单文件样板迁移时使用的完整默认变量词库。 */
    public static Map<String, String> defaultVariableValues() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("order_type_normal", "普通");
        values.put("order_type_express", "快递");
        values.put("cargo_scale_small", "小号货箱");
        values.put("cargo_scale_medium", "一些货物");
        values.put("cargo_scale_large", "大量货物");
        values.put("cargo_scale_docking", "重型货物");
        values.put("cargo_scale_custom", "特殊规格货物");
        values.put("cargo_description_small", "小号${cargo_type}货物");
        values.put("cargo_description_medium", "一些${cargo_type}货物");
        values.put("cargo_description_large", "大量${cargo_type}货物");
        values.put("cargo_description_docking", "一批重型${cargo_type}货物");
        values.put("cargo_description_custom", "一批特殊规格的${cargo_type}货物");
        values.put("scale_intro_small", CargoScale.SMALL.introduction());
        values.put("scale_intro_medium", CargoScale.MEDIUM.introduction());
        values.put("scale_intro_large", CargoScale.LARGE.introduction());
        values.put("scale_intro_docking", CargoScale.DOCKING.introduction());
        values.put("scale_intro_custom", CargoScale.CUSTOM.introduction());
        values.put("distance_tier_near", "近程");
        values.put("distance_tier_medium", "中程");
        values.put("distance_tier_far", "远程");
        values.put("delivery_priority_normal", "常规运输");
        values.put("delivery_priority_express", "优先快运");
        values.put("deadline_note_normal", "时限宽裕，请以货物完整为先");
        values.put("deadline_note_express", "时限严格，请避免中途停靠");
        values.put("cargo_handling_agricultural", "货物对温度和碰撞较敏感，请保持平稳并尽快交接");
        values.put("cargo_handling_industrial", "货物重心偏高或质量较大，请确认平台锁定与承重");
        values.put("cargo_handling_special", "货物来源特殊，请避免擅自拆封并远离无关人员");
        values.put("cargo_handling_default", "请按标准货运流程固定、运输并完整交付");
        values.put("route_note_near", "航程较短，重点检查起降与装卸环节");
        values.put("route_note_medium", "航程适中，建议预留稳定的补给和转向余量");
        values.put("route_note_far", "长距离航线，请提前规划燃料、天气与备用停靠点");
        return Map.copyOf(values);
    }

    private static CommentedConfig parse(Path path, Path root) throws IOException {
        if (!Files.isRegularFile(path)) throw invalid(root, path, "<文件>", text("message.create_aerofreight.validation.file_missing", "文件不存在"));
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return new TomlParser().parse(reader);
        } catch (RuntimeException exception) {
            throw invalid(root, path, "<TOML>", usefulMessage(exception));
        }
    }

    private static List<String> stringList(CommentedConfig config, String key, Path path, Path root, boolean optional) {
        Object raw = config.get(key);
        if (raw == null && optional) return List.of();
        if (!(raw instanceof List<?> list)) throw invalid(root, path, key, text("message.create_aerofreight.validation.expected_strings", "期望字符串列表"));
        List<String> result = new ArrayList<>();
        for (int index = 0; index < list.size(); index++) {
            if (!(list.get(index) instanceof String value))
                throw invalid(root, path, key + "[" + index + "]", text("message.create_aerofreight.validation.expected_string", "期望字符串"));
            result.add(value);
        }
        return result;
    }

    private static List<CommentedConfig> configTables(CommentedConfig config, String key, Path path, Path root) {
        Object raw = config.get(key);
        if (!(raw instanceof List<?> list)) throw invalid(root, path, key, text("message.create_aerofreight.validation.toml_tables", "必须是 TOML 表数组 [[%s]] ", key));
        List<CommentedConfig> result = new ArrayList<>();
        for (int index = 0; index < list.size(); index++) {
            Object entry = list.get(index);
            if (entry instanceof CommentedConfig commented) result.add(commented);
            else if (entry instanceof Config nested) result.add(CommentedConfig.copy(nested));
            else throw invalid(root, path, key + "[" + index + "]", text("message.create_aerofreight.validation.toml_table", "必须是 TOML 表"));
        }
        return result;
    }

    private static String tableRequired(CommentedConfig table, String key, Path path, Path root, String field) {
        Object value = table.get(key);
        if (!(value instanceof String text) || text.isBlank())
            throw invalid(root, path, field, text("message.create_aerofreight.validation.nonempty_string", "不能为空且必须是字符串"));
        return text;
    }

    private static String tableScalar(CommentedConfig table, String key, String fallback) {
        Object value = table.get(key);
        return value == null ? fallback : value.toString();
    }

    private static List<String> tableStringList(CommentedConfig table, String key, Path path, Path root,
                                                String field, boolean optional) {
        Object raw = table.get(key);
        if (raw == null && optional) return List.of();
        if (!(raw instanceof List<?> list)) throw invalid(root, path, field, text("message.create_aerofreight.validation.strings_required", "必须是字符串数组"));
        List<String> result = new ArrayList<>();
        for (int index = 0; index < list.size(); index++) {
            Object value = list.get(index);
            if (!(value instanceof String text)) throw invalid(root, path, field + "[" + index + "]", text("message.create_aerofreight.validation.string_required", "必须是字符串"));
            result.add(text);
        }
        return result;
    }

    private static String requiredString(CommentedConfig config, String key, Path path, Path root) {
        Object value = config.get(key);
        if (!(value instanceof String text) || text.isBlank()) throw invalid(root, path, key, text("message.create_aerofreight.validation.nonempty_string", "不能为空且必须是字符串"));
        return text;
    }

    private static String string(CommentedConfig config, String key, String fallback) {
        Object value = config.get(key);
        return value instanceof String text ? text : fallback;
    }

    private static Map<String, String> splitEntry(String entry, Path path, Path root, String field) {
        Map<String, String> result = new LinkedHashMap<>();
        String[] pieces = entry.split("\\|");
        for (int index = 0; index < pieces.length; index++) {
            String piece = pieces[index].trim();
            int separator = piece.indexOf('=');
            if (separator < 1 || separator == piece.length() - 1)
                throw invalid(root, path, field, text("message.create_aerofreight.validation.entry_fragment", "条目片段格式应为 key=value：%s", piece));
            String key = piece.substring(0, separator).trim().toLowerCase(Locale.ROOT);
            String value = piece.substring(separator + 1).trim();
            result.put(key, value);
        }
        return result;
    }

    private static String required(Map<String, String> values, String key, Path path, Path root, String field) {
        String value = values.get(key.toLowerCase(Locale.ROOT));
        if (value == null || value.isBlank()) throw invalid(root, path, field + "." + key, text("message.create_aerofreight.validation.required_value", "缺少必填值"));
        return value;
    }

    private static Set<String> matcher(String value) {
        if (value == null || value.isBlank() || "*".equals(value.trim())) return Set.of("*");
        Set<String> result = new LinkedHashSet<>();
        for (String piece : value.split(",")) if (!piece.isBlank()) result.add(normalize(piece));
        return result.isEmpty() ? Set.of("*") : Set.copyOf(result);
    }

    private static boolean matches(Set<String> matcher, String value) {
        return matcher.contains("*") || matcher.contains(normalize(value));
    }

    @SafeVarargs
    private static int specificity(Set<String>... matchers) {
        int value = 0;
        for (Set<String> matcher : matchers) if (!matcher.contains("*")) value++;
        return value;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeTemplate(String value) {
        return normalize(value).replace('\\', '/');
    }

    private static String normalizeOrderType(String value) {
        String normalized = normalize(value);
        return normalized.equals("快递") || normalized.equals("express") ? "express" : "normal";
    }

    private static double positiveWeight(String value, Path path, Path root, String field) {
        try {
            double parsed = Double.parseDouble(value);
            if (Double.isFinite(parsed) && parsed > 0.0D) return parsed;
        } catch (RuntimeException ignored) {}
        throw invalid(root, path, field, text("message.create_aerofreight.validation.expected_positive", "期望大于 0 的有限小数，错误值：%s", value));
    }

    private static int nonNegativeInt(String value, Path path, Path root, String field) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed >= 0 && parsed <= 30_000_000) return parsed;
        } catch (RuntimeException ignored) {}
        throw invalid(root, path, field, text("message.create_aerofreight.validation.expected_distance", "期望 0 到 30000000 的整数，错误值：%s", value));
    }

    private static boolean booleanValue(String value, Path path, Path root, String field) {
        if ("true".equalsIgnoreCase(value)) return true;
        if ("false".equalsIgnoreCase(value)) return false;
        throw invalid(root, path, field, text("message.create_aerofreight.validation.expected_boolean", "期望 true 或 false，错误值：%s", value));
    }

    private static int color(String value, Path path, Path root, String field) {
        try {
            String normalized = value.trim().replace("#", "").replace("0x", "");
            if (normalized.length() == 6) return Integer.parseInt(normalized, 16);
        } catch (RuntimeException ignored) {}
        throw invalid(root, path, field, text("message.create_aerofreight.validation.expected_color", "期望 #RRGGBB 颜色，错误值：%s", value));
    }

    private static boolean safeName(String value) {
        return value != null && value.matches("[A-Za-z0-9_.-]+") && !value.equals(".") && !value.equals("..");
    }

    private static boolean safeId(String value) {
        return safeName(value);
    }

    private static String displayName(String value, String fallback, Path path, Path root) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.isEmpty()) return fallback;
        if (normalized.length() > 128) throw invalid(root, path, "displayName", text("message.create_aerofreight.validation.length_128", "长度不能超过 128 个字符"));
        return normalized;
    }

    private static String defaultDisplayName(String templateId) {
        if (ANIMAL_TEMPLATE_ID.equals(templateId)) return ANIMAL_TEMPLATE.displayName();
        return DEFAULT_TEMPLATES.stream().filter(template -> template.id().equals(templateId))
                .map(DefaultTemplate::displayName).findFirst().orElse(templateId);
    }

    private static String layoutId(String value, Path path, Path root) {
        String layout = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        String qualified = layout.contains(":") ? layout : "create_aerofreight:" + layout;
        if (layout.length() > 64 || ResourceLocation.tryParse(qualified) == null)
            throw invalid(root, path, "layout", text("message.create_aerofreight.validation.style_id", "必须是有效的样式 ID，例如 client_profile 或 examplemod:letter"));
        return layout;
    }

    private static IllegalArgumentException invalid(Path root, Path file, String field, String reason) {
        Path relative = file.toAbsolutePath().normalize().startsWith(root.toAbsolutePath().normalize())
                ? root.toAbsolutePath().normalize().relativize(file.toAbsolutePath().normalize()) : file;
        return failure(text("message.create_aerofreight.validation.introduction_file_field", "文件 %s，字段 %s：%s", relative, field, reason));
    }

    private static String usefulMessage(Throwable throwable) {
        String message = throwable.getMessage();
        return message == null || message.isBlank() ? throwable.getClass().getSimpleName() : message;
    }

    private static void writeIfMissing(Path path, String text) throws IOException {
        if (Files.isRegularFile(path)) return;
        Files.writeString(path, text, StandardCharsets.UTF_8);
    }

    private static String normalizeNewlines(String text) {
        return text.replace("\r\n", "\n").replace('\r', '\n');
    }

    /**
     * 只有旧目录仍与任一历史内置版本完全一致时才允许自动压缩。
     * 这样管理员增加文件、删减条目或修改任意字符后，旧目录都会原样保留并继续由兼容加载器读取。
     */
    private static boolean legacyDefaultFolderIsGenerated(Path folder, DefaultTemplate template) throws IOException {
        if (!Files.isDirectory(folder)) return false;
        Set<String> requiredRootEntries = Set.of("template.toml", "factions.toml", "rules.toml", "contents");
        Set<String> allowedRootEntries = Set.of("template.toml", "factions.toml", "rules.toml", "variables.toml", "contents");
        try (Stream<Path> stream = Files.list(folder)) {
            List<Path> entries = stream.toList();
            Set<String> names = entries.stream().map(path -> path.getFileName().toString())
                    .collect(java.util.stream.Collectors.toSet());
            if (!names.containsAll(requiredRootEntries)
                    || names.stream().anyMatch(name -> !allowedRootEntries.contains(name)))
                return false;
        }

        if (!fileEqualsAny(folder.resolve("template.toml"), defaultTemplateFile(template))) return false;
        if (!fileEqualsAny(folder.resolve("factions.toml"),
                previousDefaultFactionFile(template), defaultFactionFile(template))) return false;
        if (!fileEqualsAny(folder.resolve("rules.toml"), previousDefaultRulesFile(), version5DefaultRulesFile())) return false;
        Path variables = folder.resolve("variables.toml");
        if (Files.exists(variables) && !fileEqualsAny(variables, defaultVariablesFile())) return false;

        Path contents = folder.resolve("contents");
        if (!Files.isDirectory(contents)) return false;
        Map<String, List<String>> acceptedFiles = new LinkedHashMap<>();
        for (CargoScale scale : CargoScale.values()) {
            acceptedFiles.put(scale.fileName() + ".toml", List.of(
                    legacyDefaultContentFile(template, scale),
                    version2DefaultContentFile(template, scale),
                    version3DefaultContentFile(template, scale),
                    version4DefaultContentFile(template, scale),
                    defaultContentFile(template, scale)));
            for (int variant = 2; variant <= DEFAULT_VARIANT_COUNT; variant++)
                acceptedFiles.put(contentId(scale, variant) + ".toml",
                        List.of(defaultContentFile(template, scale, variant)));
        }

        List<Path> contentEntries;
        try (Stream<Path> stream = Files.list(contents)) {
            contentEntries = stream.toList();
        }
        if (contentEntries.stream().anyMatch(path -> !Files.isRegularFile(path)
                || !acceptedFiles.containsKey(path.getFileName().toString()))) return false;
        for (CargoScale scale : CargoScale.values())
            if (contentEntries.stream().noneMatch(path -> path.getFileName().toString().equals(scale.fileName() + ".toml")))
                return false;

        long additionalVariants = contentEntries.stream()
                .filter(path -> path.getFileName().toString().matches(".*_v[234]\\.toml"))
                .count();
        int expectedAdditionalVariants = CargoScale.values().length * (DEFAULT_VARIANT_COUNT - 1);
        if (additionalVariants != 0 && additionalVariants != expectedAdditionalVariants) return false;
        if (contentEntries.size() != CargoScale.values().length + additionalVariants) return false;

        for (Path content : contentEntries) {
            List<String> accepted = acceptedFiles.get(content.getFileName().toString());
            if (!fileEqualsAny(content, accepted.toArray(String[]::new))) return false;
        }
        return true;
    }

    private static boolean fileEqualsAny(Path path, String... expected) throws IOException {
        if (!Files.isRegularFile(path)) return false;
        String existing = normalizeNewlines(Files.readString(path, StandardCharsets.UTF_8));
        for (String candidate : expected)
            if (matchesGeneratedText(existing, candidate)) return true;
        return false;
    }

    /** Recognize untouched historical defaults after correcting the reload-command comment. */
    private static boolean matchesGeneratedText(String existing, String expected) {
        String normalized = normalizeNewlines(expected);
        return existing.equals(normalized) || existing.equals(normalized.replace(
                "/create_aerofreight reload_config", "/create_areofreight reload_config"));
    }

    private static void deleteTree(Path path) throws IOException {
        if (!Files.exists(path)) return;
        try (Stream<Path> stream = Files.walk(path)) {
            for (Path entry : stream.sorted(java.util.Comparator.reverseOrder()).toList())
                Files.deleteIfExists(entry);
        }
    }

    private static boolean prepareDefaultIndex(Path root) throws IOException {
        Path indexPath = root.resolve("templates.toml");
        String updated = defaultTemplateIndex();
        if (!Files.isRegularFile(indexPath)) {
            Files.writeString(indexPath, updated, StandardCharsets.UTF_8);
            return true;
        }
        String existing = normalizeNewlines(Files.readString(indexPath, StandardCharsets.UTF_8));
        if (matchesGeneratedText(existing, insertAnimalIndexRow(updated))) return true;
        if (matchesGeneratedText(existing, updated)) {
            if (!existing.equals(normalizeNewlines(updated))) Files.writeString(indexPath, updated, StandardCharsets.UTF_8);
            return true;
        }
        if (matchesGeneratedText(existing, combinedDefaultTemplateIndex()) && combinedDefaultFilesAreGenerated(root)) {
            Files.writeString(indexPath, updated, StandardCharsets.UTF_8);
            for (DefaultTemplate template : DEFAULT_TEMPLATES)
                Files.deleteIfExists(root.resolve(template.id() + ".toml"));
            return true;
        }
        return false;
    }

    private static String insertAnimalIndexRow(String index) {
        var array = INDEX_ARRAY.matcher(index);
        if (!array.find()) return index;
        String newline = index.contains("\r\n") ? "\r\n" : "\n";
        return index.substring(0, array.end()) + newline + "  \"" + ANIMAL_INDEX_ROW + "\"," + index.substring(array.end());
    }

    private static void prepareAnimalTemplate(Path root, boolean stockIndex) throws IOException {
        Path index = root.resolve("templates.toml");
        Path folder = root.resolve(ANIMAL_TEMPLATE_ID);
        String source = Files.readString(index, StandardCharsets.UTF_8);
        var parser = new TomlParser();
        try {
            List<String> rows = parser.parse(source).get("templates");
            if (rows == null || rows.isEmpty()) return;
            boolean registered = rows.stream().anyMatch(row -> java.util.Arrays.stream(row.split("\\|"))
                    .anyMatch(field -> field.strip().matches("(?i)template\\s*=\\s*animal_transport")));
            if (registered) {
                if (stockIndex && !Files.exists(folder)) writeDefaultTemplateFolder(root, ANIMAL_TEMPLATE);
                upgradeAnimalDefaultText(folder);
                return;
            }
            // Removed custom entries stay removed, and existing administrator files stay intact.
            if (Files.exists(folder)) return;
            String updated = insertAnimalIndexRow(source);
            if (!updated.equals(source)) {
                List<String> expected = new ArrayList<>(rows.size() + 1);
                expected.add(ANIMAL_INDEX_ROW);
                expected.addAll(rows);
                if (!expected.equals(new TomlParser().parse(updated).get("templates"))) return;
                writeDefaultTemplateFolder(root, ANIMAL_TEMPLATE);
                Files.writeString(index, updated, StandardCharsets.UTF_8);
            }
        } catch (com.electronwill.nightconfig.core.io.ParsingException | ClassCastException exception) {
            // Leave malformed configuration intact so the regular reload reports its exact error.
        }
    }

    private static void upgradeAnimalDefaultText(Path folder) throws IOException {
        Path contents = folder.resolve("contents");
        if (!Files.isDirectory(contents)
                || !fileEqualsAny(folder.resolve("template.toml"), defaultTemplateFile(LEGACY_ANIMAL_TEMPLATE))
                || !fileEqualsAny(folder.resolve("rules.toml"), defaultRulesFile())
                || !fileEqualsAny(folder.resolve("variables.toml"), defaultVariablesFile())) return;
        try (var files = Files.list(contents)) {
            if (files.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".toml")).count()
                    != DEFAULT_VARIANT_COUNT) return;
        }
        // Replace the texts and their referenced commissioner together, only for untouched defaults.
        // Accept already updated files so a restart can finish an interrupted update.
        Map<Path, String> replacements = new LinkedHashMap<>();
        for (int variant = 1; variant <= DEFAULT_VARIANT_COUNT; variant++) {
            Path path = contents.resolve(compactContentId(variant) + ".toml");
            String updated = compactDefaultContentFile(ANIMAL_TEMPLATE, variant);
            if (fileEqualsAny(path, compactDefaultContentFile(LEGACY_ANIMAL_TEMPLATE, variant))) replacements.put(path, updated);
            else if (!fileEqualsAny(path, updated)) return;
        }
        Path factions = folder.resolve("factions.toml");
        String updatedFactions = defaultFactionFile(ANIMAL_TEMPLATE);
        if (fileEqualsAny(factions, defaultFactionFile(LEGACY_ANIMAL_TEMPLATE))) replacements.put(factions, updatedFactions);
        else if (!fileEqualsAny(factions, updatedFactions)) return;
        for (var replacement : replacements.entrySet()) {
            replaceDefaultFile(replacement.getKey(), replacement.getValue());
        }
    }

    private static void replaceDefaultFile(Path path, String text) throws IOException {
        Path temporary = Files.createTempFile(path.getParent(), path.getFileName().toString(), ".tmp");
        try {
            Files.writeString(temporary, text, StandardCharsets.UTF_8);
            try {
                Files.move(temporary, path, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
                Files.move(temporary, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static String defaultTemplateIndex() {
        StringBuilder text = new StringBuilder("# 订单介绍样板抽取规则。修改后使用 /create_aerofreight reload_config 热加载。\n");
        text.append("# orderTypes: normal/express/*；cargoTypes: 货物种类；cargoTemplates: cargos 中的 NBT 文件名。\n");
        text.append("templates = [\n");
        for (DefaultTemplate template : DEFAULT_TEMPLATES)
            text.append("  \"template=").append(template.id()).append("|folder=").append(template.id())
                    .append("|orderTypes=*|cargoTypes=*|cargoTemplates=*|weight=1|enabled=true\",\n");
        return text.append("]\n").toString();
    }

    private static String combinedDefaultTemplateIndex() {
        StringBuilder text = new StringBuilder("# 订单介绍样板抽取规则。修改后使用 /create_aerofreight reload_config 热加载。\n");
        text.append("# orderTypes: normal/express/*；cargoTypes: 货物种类；cargoTemplates: cargos 中的 NBT 文件名。\n");
        text.append("templates = [\n");
        for (DefaultTemplate template : DEFAULT_TEMPLATES)
            text.append("  \"template=").append(template.id()).append("|file=").append(template.id()).append(".toml")
                    .append("|orderTypes=*|cargoTypes=*|cargoTemplates=*|weight=1|enabled=true\",\n");
        return text.append("]\n").toString();
    }

    private static boolean combinedDefaultFilesAreGenerated(Path root) throws IOException {
        for (DefaultTemplate template : DEFAULT_TEMPLATES)
            if (!fileEqualsAny(root.resolve(template.id() + ".toml"), defaultCombinedTemplateFile(template))) return false;
        return true;
    }

    private static void writeDefaultTemplateFolder(Path root, DefaultTemplate template) throws IOException {
        Path folder = root.resolve(template.id());
        Path contents = folder.resolve("contents");
        Files.createDirectories(contents);
        writeIfMissing(folder.resolve("template.toml"), defaultTemplateFile(template));
        writeDefaultFactions(folder.resolve("factions.toml"), template);
        writeIfMissing(folder.resolve("rules.toml"), defaultRulesFile());
        writeIfMissing(folder.resolve("variables.toml"), defaultVariablesFile());
        for (int variant = 1; variant <= DEFAULT_VARIANT_COUNT; variant++)
            writeIfMissing(contents.resolve(compactContentId(variant) + ".toml"),
                    compactDefaultContentFile(template, variant));
    }

    public static String defaultVariablesFile() {
        StringBuilder text = new StringBuilder("# 本文件只影响当前样板。文本可引用运行时变量，例如 ${cargo_type}。\n");
        text.append("# 距离分段固定为：近程 < 2000，中程 < 6000，其余为远程。\n");
        Map<String, String> defaults = defaultVariableValues();
        for (String key : VARIABLE_KEYS)
            text.append(key).append(" = \"").append(escape(defaults.get(key))).append("\"\n");
        return text.toString();
    }

    private static String defaultCombinedTemplateFile(DefaultTemplate template) {
        StringBuilder text = new StringBuilder("# 单文件订单介绍样板。修改后使用 /create_aerofreight reload_config 热加载。\n");
        text.append("# 正文变量在订单生成时替换，包括 scale_intro、cargo_description、destination、distance 等。\n")
                .append("id = \"").append(template.id()).append("\"\n")
                .append("displayName = \"").append(escape(template.displayName())).append("\"\n")
                .append("layout = \"").append(template.id()).append("\"\n")
                .append("accentColor = \"").append(template.accent()).append("\"\n")
                .append("secondaryColor = \"").append(template.secondary()).append("\"\n\n")
                .append("[[factions]]\n")
                .append("id = \"").append(template.factionId()).append("\"\n")
                .append("name = \"").append(escape(template.factionName())).append("\"\n")
                .append("weight = 1\n")
                .append("commissioners = ").append(tomlArray(template.commissioners().stream().map(DefaultCommissioner::id).toList())).append("\n\n");
        for (int index = 0; index < template.commissioners().size(); index++) {
            DefaultCommissioner commissioner = template.commissioners().get(index);
            text.append("[[commissioners]]\n")
                    .append("id = \"").append(commissioner.id()).append("\"\n")
                    .append("name = \"").append(escape(commissioner.name())).append("\"\n")
                    .append("weight = ").append(index < 2 ? 2 : 1).append("\n")
                    .append("avatar = \"").append(defaultPlayerAvatar(commissioner.id())).append("\"\n\n");
        }
        List<String> commissionerIds = template.commissioners().stream().map(DefaultCommissioner::id).toList();
        for (int index = 0; index < template.bodyPatterns().size(); index++) {
            text.append("[[variants]]\n")
                    .append("id = \"variant_").append(index + 1).append("\"\n")
                    .append("title = \"").append(escape(template.titlePattern())).append("\"\n")
                    .append("body = \"").append(escape(template.bodyPatterns().get(index))).append("\"\n")
                    .append("signature = \"").append(escape(template.signaturePattern())).append("\"\n")
                    .append("commissioners = ").append(tomlArray(commissionerIds)).append("\n")
                    .append("orderTypes = [\"*\"]\n")
                    .append("cargoTypes = [\"*\"]\n")
                    .append("cargoTemplates = [\"*\"]\n")
                    .append("sizes = [\"*\"]\n")
                    .append("minDistance = 0\n")
                    .append("maxDistance = 30000000\n")
                    .append("weight = 1\n\n");
        }
        return text.toString();
    }

    private static String tomlArray(List<String> values) {
        return values.stream().map(value -> "\"" + escape(value) + "\"")
                .collect(java.util.stream.Collectors.joining(", ", "[", "]"));
    }

    private static String defaultTemplateFile(DefaultTemplate template) {
        return "# 固定界面样板及其配色。layout 可使用五种内置布局之一。\n"
                + "id = \"" + template.id() + "\"\n"
                + "displayName = \"" + template.displayName() + "\"\n"
                + "layout = \"" + (template.id().equals(ANIMAL_TEMPLATE_ID) ? "client_profile" : template.id()) + "\"\n"
                + "accentColor = \"" + template.accent() + "\"\n"
                + "secondaryColor = \"" + template.secondary() + "\"\n";
    }

    private static void writeDefaultFactions(Path path, DefaultTemplate template) throws IOException {
        String updated = defaultFactionFile(template);
        if (!Files.isRegularFile(path)) {
            Files.writeString(path, updated, StandardCharsets.UTF_8);
            return;
        }
        String existing = normalizeNewlines(Files.readString(path, StandardCharsets.UTF_8));
        if (existing.equals(normalizeNewlines(previousDefaultFactionFile(template))))
            Files.writeString(path, updated, StandardCharsets.UTF_8);
    }

    private static String defaultFactionFile(DefaultTemplate template) {
        StringBuilder text = new StringBuilder("# 势力通过 commissioners 关联可出现的委托人。weight 为相对权重。\n");
        if (template == ANIMAL_TEMPLATE) {
            text.append("# avatar = steve 固定使用史蒂夫头像；也可使用 initial 或 player:<正版玩家 UUID>。\n");
        } else {
            text.append("# avatar 可使用 initial，或 player:<正版玩家 UUID>。皮肤不可用时自动显示默认玩家皮肤。\n");
        }
        text.append("factions = [\n  \"id=").append(template.factionId()).append("|name=")
                .append(template.factionName()).append("|weight=1|commissioners=")
                .append(String.join(",", template.commissioners().stream().map(DefaultCommissioner::id).toList()))
                .append("\",\n]\n\ncommissioners = [\n");
        for (int index = 0; index < template.commissioners().size(); index++) {
            DefaultCommissioner commissioner = template.commissioners().get(index);
            text.append("  \"id=").append(commissioner.id()).append("|name=").append(commissioner.name())
                    .append("|weight=").append(index < 2 ? 2 : 1).append("|avatar=")
                    .append(defaultPlayerAvatar(commissioner.id())).append("\",\n");
        }
        return text.append("]\n").toString();
    }

    private static String previousDefaultFactionFile(DefaultTemplate template) {
        return "# 势力通过 commissioners 关联可出现的委托人。weight 为相对权重。\n"
                + "factions = [\n"
                + "  \"id=" + template.factionId() + "|name=" + template.factionName() + "|weight=1|commissioners="
                + template.firstCommissionerId() + "," + template.secondCommissionerId() + "\",\n]\n\n"
                + "commissioners = [\n"
                + "  \"id=" + template.firstCommissionerId() + "|name=" + template.firstCommissionerName() + "|weight=2|avatar=initial\",\n"
                + "  \"id=" + template.secondCommissionerId() + "|name=" + template.secondCommissionerName() + "|weight=1|avatar=initial\",\n]\n";
    }

    private static String defaultPlayerAvatar(String commissionerId) {
        if ("steve".equals(commissionerId)) return "steve";
        UUID profileId = UUID.nameUUIDFromBytes(("CreateAeroFreight:" + commissionerId).getBytes(StandardCharsets.UTF_8));
        return "player:" + profileId;
    }

    private static String defaultRulesFile() {
        StringBuilder text = new StringBuilder("# 介绍文本匹配规则。显式条件比 * 优先，同等精度时按 weight 抽取。\n");
        text.append("# 可按 orderTypes、cargoTypes、cargoTemplates、sizes、minDistance、maxDistance 限定。\n");
        text.append("rules = [\n");
        for (int variant = 1; variant <= DEFAULT_VARIANT_COUNT; variant++)
            text.append("  \"content=").append(compactContentId(variant))
                    .append("|orderTypes=*|cargoTypes=*|cargoTemplates=*|sizes=*")
                    .append("|minDistance=0|maxDistance=30000000|weight=1\",\n");
        return text.append("]\n").toString();
    }

    /** 上一版按五种货物规格拆分成二十份近似文本的原样默认规则。 */
    private static String version5DefaultRulesFile() {
        StringBuilder text = new StringBuilder("# 介绍文本匹配规则。显式条件比 * 优先，同等精度时按 weight 抽取。\n");
        text.append("# 可按 orderTypes、cargoTypes、cargoTemplates、sizes、minDistance、maxDistance 限定。\n");
        text.append("rules = [\n");
        for (CargoScale scale : CargoScale.values()) {
            for (int variant = 1; variant <= DEFAULT_VARIANT_COUNT; variant++) {
                text.append("  \"content=").append(contentId(scale, variant))
                        .append("|orderTypes=*|cargoTypes=*|cargoTemplates=")
                        .append(scale.template()).append("|sizes=").append(scale.size())
                        .append("|minDistance=0|maxDistance=30000000|weight=1\",\n");
            }
        }
        return text.append("]\n").toString();
    }

    private static String previousDefaultRulesFile() {
        StringBuilder text = new StringBuilder("# 介绍文本匹配规则。显式条件比 * 优先，同等精度时按 weight 抽取。\n");
        text.append("# 可按 orderTypes、cargoTypes、cargoTemplates、sizes、minDistance、maxDistance 限定。\n");
        text.append("rules = [\n");
        for (CargoScale scale : CargoScale.values())
            text.append("  \"content=").append(scale.fileName()).append("|orderTypes=*|cargoTypes=*|cargoTemplates=")
                    .append(scale.template()).append("|sizes=").append(scale.size()).append("|minDistance=0|maxDistance=30000000|weight=1\",\n");
        return text.append("]\n").toString();
    }

    private static String contentId(CargoScale scale, int variant) {
        return variant <= 1 ? scale.fileName() : scale.fileName() + "_v" + variant;
    }

    private static String compactContentId(int variant) {
        return "variant_" + Math.max(1, Math.min(DEFAULT_VARIANT_COUNT, variant));
    }

    private static String compactDefaultContentFile(DefaultTemplate template, int variant) {
        int variantIndex = Math.max(1, Math.min(DEFAULT_VARIANT_COUNT, variant)) - 1;
        return "# 内置默认文案版本：6。货物规格与 NBT 默认使用 *，具体描述由运行时变量生成。\n"
                + "# 可用变量包括 order_id、order_type、cargo_type、cargo_template、cargo_size、cargo_scale、cargo_description、distance、distance_tier、destination、commissioner、faction、delivery_priority、deadline_note、cargo_handling、route_note。\n"
                + "id = \"" + compactContentId(variant) + "\"\n"
                + "title = \"" + escape(template.titlePattern()) + "\"\n"
                + "body = \"" + escape(template.bodyPatterns().get(variantIndex)) + "\"\n"
                + "commissioners = [" + template.commissioners().stream()
                .map(commissioner -> "\"" + commissioner.id() + "\"").collect(java.util.stream.Collectors.joining(", ")) + "]\n"
                + "signature = \"" + escape(template.signaturePattern()) + "\"\n";
    }

    private static String defaultContentFile(DefaultTemplate template, CargoScale scale) {
        return defaultContentFile(template, scale, 1);
    }

    private static String defaultContentFile(DefaultTemplate template, CargoScale scale, int variant) {
        int variantIndex = Math.max(1, Math.min(DEFAULT_VARIANT_COUNT, variant)) - 1;
        String body = template.bodyPatterns().get(variantIndex).replace("${scale_intro}", scale.introduction());
        return "# 内置默认文案版本：5。人工修改后不会被自动覆盖。\n"
                + "# 可用变量包括 order_id、order_type、cargo_type、cargo_template、cargo_size、cargo_scale、cargo_description、distance、distance_tier、destination、commissioner、faction、delivery_priority、deadline_note、cargo_handling、route_note。\n"
                + "id = \"" + contentId(scale, variant) + "\"\n"
                + "title = \"" + escape(template.titlePattern()) + "\"\n"
                + "body = \"" + escape(body) + "\"\n"
                + "commissioners = [" + template.commissioners().stream()
                .map(commissioner -> "\"" + commissioner.id() + "\"").collect(java.util.stream.Collectors.joining(", ")) + "]\n"
                + "signature = \"" + escape(template.signaturePattern()) + "\"\n";
    }

    private static String legacyDefaultContentFile(DefaultTemplate template, CargoScale scale) {
        String body = legacyBodyPattern(template.id()).replace("${scale_intro}", scale.legacyIntroduction());
        return "# 可用变量包括 order_id、order_type、cargo_type、cargo_template、cargo_size、cargo_scale、distance、distance_tier、destination、commissioner、faction、delivery_priority、deadline_note、cargo_handling、route_note。\n"
                + "id = \"" + scale.fileName() + "\"\n"
                + "title = \"" + escape(template.titlePattern()) + "\"\n"
                + "body = \"" + escape(body) + "\"\n"
                + "commissioners = [\"" + template.firstCommissionerId() + "\", \"" + template.secondCommissionerId() + "\"]\n"
                + "signature = \"" + escape(previousSignaturePattern(template.id())) + "\"\n";
    }

    private static String version2DefaultContentFile(DefaultTemplate template, CargoScale scale) {
        String body = version2BodyPattern(template.id()).replace("${scale_intro}", scale.introduction());
        return "# 内置默认文案版本：2。人工修改后不会被自动覆盖。\n"
                + "# 可用变量包括 order_id、order_type、cargo_type、cargo_template、cargo_size、cargo_scale、cargo_description、distance、distance_tier、destination、commissioner、faction、delivery_priority、deadline_note、cargo_handling、route_note。\n"
                + "id = \"" + scale.fileName() + "\"\n"
                + "title = \"" + escape(template.titlePattern()) + "\"\n"
                + "body = \"" + escape(body) + "\"\n"
                + "commissioners = [\"" + template.firstCommissionerId() + "\", \"" + template.secondCommissionerId() + "\"]\n"
                + "signature = \"" + escape(previousSignaturePattern(template.id())) + "\"\n";
    }

    private static String version2BodyPattern(String templateId) {
        return switch (templateId) {
            case "client_profile" -> "货物：${cargo_description}\n目的地：${destination}\n航程：${distance_tier} · ${distance} 格\n方式：${delivery_priority}\n\n装卸提示：${scale_intro}\n运输要求：${cargo_handling}。\n航路建议：${route_note}。";
            case "freight_telegram" -> "【收报地】${destination}\n【托运物】${cargo_description}\n【航　程】${distance_tier} · ${distance} 格\n【级　别】${delivery_priority}\n【装　卸】${scale_intro}\n【指　令】${deadline_note}；${cargo_handling}。";
            case "faction_contract" -> "委托事项：运送${cargo_description}\n交付地点：${destination}\n运输等级：${order_type} · ${delivery_priority}\n货运里程：${distance} 格（${distance_tier}）\n\n承运条款：\n一、${scale_intro}\n二、${cargo_handling}。\n三、${route_note}。";
            case "travel_journal" -> "目的地：${destination}\n捎带货物：${cargo_description}\n路程：${distance} 格的${distance_tier}航线\n\n${scale_intro}\n${cargo_handling}。${route_note}。\n${deadline_note}。";
            case "mission_briefing" -> "任务目标：向${destination}完成交付\n任务载荷：${cargo_description}\n任务航程：${distance_tier} · ${distance} 格\n任务优先级：${delivery_priority}\n\n装卸：${scale_intro}\n运输：${cargo_handling}。\n航路：${route_note}。\n时限：${deadline_note}。";
            default -> "";
        };
    }

    private static String version3DefaultContentFile(DefaultTemplate template, CargoScale scale) {
        String body = version3BodyPattern(template.id()).replace("${scale_intro}", scale.introduction());
        return "# 内置默认文案版本：3。人工修改后不会被自动覆盖。\n"
                + "# 可用变量包括 order_id、order_type、cargo_type、cargo_template、cargo_size、cargo_scale、cargo_description、distance、distance_tier、destination、commissioner、faction、delivery_priority、deadline_note、cargo_handling、route_note。\n"
                + "id = \"" + scale.fileName() + "\"\n"
                + "title = \"" + escape(template.titlePattern()) + "\"\n"
                + "body = \"" + escape(body) + "\"\n"
                + "commissioners = [\"" + template.firstCommissionerId() + "\", \"" + template.secondCommissionerId() + "\"]\n"
                + "signature = \"" + escape(previousSignaturePattern(template.id())) + "\"\n";
    }

    private static String version3BodyPattern(String templateId) {
        return switch (templateId) {
            case "client_profile" -> "货物：${cargo_description}\n目的地：${destination}\n航程：${distance_tier} · ${distance} 格\n方式：${delivery_priority}\n\n装卸提示：${scale_intro}\n运输要求：${cargo_handling}。\n航路建议：${route_note}。";
            case "freight_telegram" -> "【收报地】${destination}\n【托运物】${cargo_description}\n【航　程】${distance_tier} · ${distance} 格\n【级　别】${delivery_priority}\n【装　卸】${scale_intro}\n【指　令】${deadline_note}；${cargo_handling}。";
            case "faction_contract" -> "委托事项：运送${cargo_description}\n交付地点：${destination}\n运输等级：${order_type} · ${delivery_priority}\n货运里程：${distance} 格（${distance_tier}）\n\n承运条款：\n一、${scale_intro}\n二、${cargo_handling}。\n三、${route_note}。";
            case "travel_journal" -> "嗨，接班的朋友：\n\n这趟麻烦你把${cargo_description}捎到${destination}。路上大约 ${distance} 格，算是一段${distance_tier}航程。\n\n${scale_intro}\n装货时记得：${cargo_handling}。\n路上嘛，${route_note}。\n${deadline_note}。到了替我向收货人问声好！";
            case "mission_briefing" -> "任务目标：向${destination}完成交付\n任务载荷：${cargo_description}\n任务航程：${distance_tier} · ${distance} 格\n任务优先级：${delivery_priority}\n\n装卸：${scale_intro}\n运输：${cargo_handling}。\n航路：${route_note}。\n时限：${deadline_note}。";
            default -> "";
        };
    }

    private static String version4DefaultContentFile(DefaultTemplate template, CargoScale scale) {
        String body = template.bodyPatterns().getFirst().replace("${scale_intro}", scale.introduction());
        return "# 内置默认文案版本：4。人工修改后不会被自动覆盖。\n"
                + "# 可用变量包括 order_id、order_type、cargo_type、cargo_template、cargo_size、cargo_scale、cargo_description、distance、distance_tier、destination、commissioner、faction、delivery_priority、deadline_note、cargo_handling、route_note。\n"
                + "id = \"" + scale.fileName() + "\"\n"
                + "title = \"" + escape(template.titlePattern()) + "\"\n"
                + "body = \"" + escape(body) + "\"\n"
                + "commissioners = [\"" + template.firstCommissionerId() + "\", \"" + template.secondCommissionerId() + "\"]\n"
                + "signature = \"" + escape(template.signaturePattern()) + "\"\n";
    }

    private static String previousSignaturePattern(String templateId) {
        return "freight_telegram".equals(templateId)
                ? "调度员 ${commissioner}｜${faction}"
                : DEFAULT_TEMPLATES.stream().filter(template -> template.id().equals(templateId))
                .map(DefaultTemplate::signaturePattern).findFirst().orElse("");
    }

    private static String legacyBodyPattern(String templateId) {
        return switch (templateId) {
            case "client_profile" -> "委托人希望将${cargo_type}安全送往${destination}。${scale_intro}本次为${delivery_priority}，航程 ${distance} 格（${distance_tier}）。${cargo_handling}。${route_note}。";
            case "freight_telegram" -> "收报：${destination}。托运品类：${cargo_type}；规格：${cargo_scale}。${scale_intro}航线等级：${distance_tier}，里程 ${distance} 格。执行级别：${delivery_priority}。${deadline_note}；${cargo_handling}。";
            case "faction_contract" -> "兹委托承运人运送${cargo_type}至${destination}。契约货物为${cargo_scale}，${scale_intro}约定航程 ${distance} 格，按${order_type}订单标准交付。承运期间须遵守：${cargo_handling}。路线建议：${route_note}。";
            case "travel_journal" -> "我在${destination}等这批${cargo_type}。${scale_intro}地图上是 ${distance} 格的${distance_tier}航程，但真正需要留心的是风向和货物的重心。${cargo_handling}。${route_note}。若这是快递单，请把时间留给最后一次进场校正。";
            case "mission_briefing" -> "目标：向${destination}交付${cargo_type}。载荷：${cargo_scale}。${scale_intro}航程：${distance} 格，判定为${distance_tier}任务。优先级：${delivery_priority}。操作提示：${cargo_handling}。航路提示：${route_note}。${deadline_note}。";
            default -> "";
        };
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private record Snapshot(List<TemplateRule> templates, int fileCount) {}
    private record LoadedTemplate(TemplateDefinition definition, int fileCount) {}
    private record TemplateDefinition(String id, String displayName, String layout, int accentColor, int secondaryColor,
                                      Map<String, ContentDefinition> contents, List<ContentRule> rules,
                                      List<Faction> factions, List<Commissioner> commissioners,
                                      VariableTexts variables) {}
    private record ContentDefinition(String id, String title, String body, String signature,
                                     Set<String> commissioners) {}
    private record Commissioner(String id, String name, double weight, String avatar) {}
    private record Faction(String id, String name, double weight, Set<String> commissioners) {}
    private record Context(String orderId, String orderType, String cargoType, String cargoTemplate,
                           String size, int width, int height, int length, int distance, String destination, boolean animal) {
        boolean matchesOrderType(Set<String> orderTypes) {
            return OrderIntroductionConfig.matches(orderTypes, orderType) || animal && orderTypes.contains("animal");
        }
    }
    private record VariableTexts(Map<String, String> values) {
        String get(String key) { return values.getOrDefault(key, ""); }
    }

    private record TemplateRule(TemplateDefinition definition, Set<String> orderTypes, Set<String> cargoTypes,
                                Set<String> cargoTemplates, double weight) {
        boolean matches(Context context) {
            return context.matchesOrderType(orderTypes)
                    && OrderIntroductionConfig.matches(cargoTypes, context.cargoType())
                    && OrderIntroductionConfig.matches(cargoTemplates, context.cargoTemplate());
        }
        int specificity() { return OrderIntroductionConfig.specificity(orderTypes, cargoTypes, cargoTemplates); }
    }

    private record ContentRule(String contentId, Set<String> orderTypes, Set<String> cargoTypes,
                               Set<String> cargoTemplates, Set<String> sizes, int minimumDistance,
                               int maximumDistance, double weight) {
        boolean matches(Context context) {
            return context.distance() >= minimumDistance && context.distance() <= maximumDistance
                    && context.matchesOrderType(orderTypes)
                    && OrderIntroductionConfig.matches(cargoTypes, context.cargoType())
                    && OrderIntroductionConfig.matches(cargoTemplates, context.cargoTemplate())
                    && OrderIntroductionConfig.matches(sizes, context.size());
        }
        int specificity() {
            int result = OrderIntroductionConfig.specificity(orderTypes, cargoTypes, cargoTemplates, sizes);
            if (minimumDistance > 0 || maximumDistance < 30_000_000) result++;
            return result;
        }
    }

    private enum CargoScale {
        SMALL("small_1x1x1", "small.nbt", "1x1x1",
                "小号货箱便于快速装卸，交接时核对封装即可。",
                "单件小型货箱，可直接放置于最小规格平台上。"),
        MEDIUM("medium_2x2x3", "medium.nbt", "2x2x3",
                "这批货物数量适中，装卸时请给货柜两侧留出操作空间。",
                "中型货柜占用 2×3 平台区域，请为装卸保留侧向空间。"),
        LARGE("large_3x3x5", "large.nbt", "3x3x5",
                "本次货量较大，启航前请复核平台承载与全部锁定点。",
                "大型货柜需要完整的 3×5 承载面，运输前务必复核锁定。"),
        DOCKING("docking_3x3x11", "docking.nbt", "3x3x11",
                "这批重型货物占用空间较长，转向、停靠和装卸都应预留充足余量。",
                "超长对接货柜横跨 11 格，转向、停靠和平台净空都需要额外余量。"),
        CUSTOM("generic", "*", "*",
                "这批货物采用特殊规格，装卸前请按实际外廓检查平台与净空。",
                "该货物采用自定义蓝图，装卸前请按实际外廓检查平台与净空。");
        private final String fileName;
        private final String template;
        private final String size;
        private final String introduction;
        private final String legacyIntroduction;
        CargoScale(String fileName, String template, String size, String introduction, String legacyIntroduction) {
            this.fileName = fileName; this.template = template; this.size = size;
            this.introduction = introduction; this.legacyIntroduction = legacyIntroduction;
        }
        String fileName() { return fileName; }
        String template() { return template; }
        String size() { return size; }
        String introduction() { return introduction; }
        String legacyIntroduction() { return legacyIntroduction; }
    }

    private record DefaultCommissioner(String id, String name) {}

    private record DefaultTemplate(String id, String displayName, String accent, String secondary,
                                   String factionId, String factionName,
                                   List<DefaultCommissioner> commissioners,
                                   String titlePattern, List<String> bodyPatterns, String signaturePattern) {
        DefaultTemplate {
            commissioners = List.copyOf(commissioners);
            bodyPatterns = List.copyOf(bodyPatterns);
            int minimumCommissioners = ANIMAL_TEMPLATE_ID.equals(id) ? 1 : 4;
            if (commissioners.size() < minimumCommissioners || bodyPatterns.size() != DEFAULT_VARIANT_COUNT)
                throw failure(text("message.create_aerofreight.validation.default_introduction", "默认订单介绍样板缺少委托人或四种文案变体：%s", id));
        }

        String firstCommissionerId() { return commissioners.get(0).id(); }
        String firstCommissionerName() { return commissioners.get(0).name(); }
        String secondCommissionerId() { return commissioners.get(1).id(); }
        String secondCommissionerName() { return commissioners.get(1).name(); }
    }

    private static final DefaultTemplate ANIMAL_TEMPLATE = new DefaultTemplate(
            ANIMAL_TEMPLATE_ID, "活体托运单", "#90B77C", "#425D53", "airfield_animal_service", "空港生物转运处",
            List.of(new DefaultCommissioner("steve", "史蒂夫")),
            "委托纸条 ${order_id}",
            List.of(
                    "前几天我追踪猎物的时候遇到了大雨，特别大的暴雨，把那畜生的踪迹都冲没了……真是活见鬼。总之，我在一个${destination}呆了一晚，用了人家的毯子和口粮，现在惦记着回报点啥。\n\n但我不懂你们是怎么用那些机器的，也脱不开身。所以我也在这儿留了些东西当报酬，只要能把我画的这东西送到 ${destination}就行。",
                    "上回路过 ${destination}，我靴底开了口，走一步灌一脚水。从站里找了点针线，剩得不多，刚好够把靴底缝回去，也不知道是谁留下的。\n\n但那人留下的可不止针线，还有张纸，说那边缺几只活物。我帮着宣传一下，也算回报个恩情，用货笼送到 ${destination}就行。",
                    "我原本打算自己去找这东西，在野地里蹲了几个晚上，竟然碰到一只白色的幻翼！它一直追到我家里，把屋顶都撞漏了！\n\n但是${destination} 那边留的单子还压在我桌上，只能先让出来，要几只这上面都写了。我这两天得先把屋顶补完，然后去找那只幻翼，实在抽不出空。",
                    "我在 ${destination} 歇脚时，看见平台边挂着一块旧木板。上头记着收过几笼，还特意标了不要碰笼门。最底下夹着一张新纸，是要找活物的单子。我照着抄了一份，原件还压在原处。\n\n我是没兴趣，谁要肯接，就照单子装笼送到 ${destination} 的交货平台去，送到了记得别碰笼门。"),
            "——${commissioner}");

    private static final DefaultTemplate LEGACY_ANIMAL_TEMPLATE = new DefaultTemplate(
            ANIMAL_TEMPLATE_ID, "活体托运单", "#90B77C", "#425D53", "airfield_animal_service", "空港生物转运处",
            List.of(new DefaultCommissioner("liu_qing", "柳青"), new DefaultCommissioner("ye_ning", "叶宁"),
                    new DefaultCommissioner("jiang_he", "江禾"), new DefaultCommissioner("lu_ming", "路鸣")),
            "第 ${order_id} 号活体托运单",
            List.of(
                    "收件站：${destination}\n运输级别：${delivery_priority}\n\n请将订单所列生物分别装入合适的货笼。启航前检查笼门，抵达后将货笼停放在启用的交货平台上，由站点核对物种和数量。",
                    "活体转运委托\n\n请将订单所列生物送往${destination}，航程约 ${distance} 格。行前请检查每个货笼的尺寸和锁扣，停靠后由站点接收笼内生物，空笼可带走。",
                    "交接备忘\n\n${destination}正在等候这批生物。请按照订单要求准备物种、数量和年龄。到了以后，把货笼放在已启用的交货平台上，再向站点提交订单。",
                    "航前检查\n\n目的地：${destination}\n航程：${distance_tier}，约 ${distance} 格\n时限：${deadline_note}\n\n请确认活体均已装笼，航行中保持货笼固定。抵达后核对订单，再交付笼内生物。"),
            "经办：${commissioner}｜${faction}");

    private static final List<DefaultTemplate> DEFAULT_TEMPLATES = List.of(
            new DefaultTemplate("client_profile", "委托人档案", "#63C7B2", "#315B63", "aero_union", "空港联合商会",
                    List.of(new DefaultCommissioner("lin_lan", "林岚"), new DefaultCommissioner("qiao_mu", "乔木"),
                            new DefaultCommissioner("gu_tang", "顾棠"), new DefaultCommissioner("bai_yu", "白榆")),
                    "${commissioner}的货运委托",
                    List.of(
                            "货物：${cargo_description}\n目的地：${destination}\n航程：${distance_tier} · ${distance} 格\n方式：${delivery_priority}\n\n装卸提示：${scale_intro}\n运输要求：${cargo_handling}。\n航路建议：${route_note}。",
                            "委托人：${commissioner}\n所属：${faction}\n\n委托缘由\n${destination}正在等待${cargo_description}，希望有人尽快把它送到。\n\n个人留言\n“${scale_intro}麻烦一路稳当些，到了替我确认收货。”\n\n参考航程：${distance} 格（${distance_tier}）",
                            "档案编号：${order_id}\n委托人：${commissioner}\n目的地：${destination}\n\n需求\n请代为运送${cargo_description}。${deadline_note}。\n\n委托人备注\n“${cargo_handling}。辛苦你跑这一趟。”",
                            "来自${commissioner}的请求\n\n“你好，我有${cargo_description}需要送到${destination}。这段路大约 ${distance} 格，${route_note}。${scale_intro}如果方便的话，就拜托你了。”"),
                    "委托人：${commissioner}｜${faction}"),
            new DefaultTemplate("freight_telegram", "货运电报", "#E0B85A", "#73582B", "rail_dispatch", "大陆联运调度局",
                    List.of(new DefaultCommissioner("du_heng", "杜衡"), new DefaultCommissioner("su_ye", "苏叶"),
                            new DefaultCommissioner("han_chuan", "韩川"), new DefaultCommissioner("xu_kui", "许葵")),
                    "第 ${order_id} 号货运电报",
                    List.of(
                            "收报：${destination}\n货物：${cargo_description}\n路程：${distance_tier}，约 ${distance} 格\n时限：${delivery_priority}\n\n捎话：\n${scale_intro}\n路上留心点，${cargo_handling}。\n到了以后回个信就行。",
                            "收报：${destination}\n带上：${cargo_description}\n有多远：约 ${distance} 格\n急不急：${delivery_priority}\n\n留言：\n${cargo_handling}。\n顺利送到就好，路上别赶得太凶。",
                            "去处：${destination}\n东西：${cargo_description}\n路程：${distance_tier}\n安排：${deadline_note}\n\n备注：\n${scale_intro}\n出发前看一眼固定，剩下按平时来。",
                            "调度便笺\n→ ${destination}\n→ ${cargo_description}\n→ ${distance} 格\n\n${deadline_note}。\n${route_note}。\n有情况再回报，没情况就直接送到。"),
                    "发报：${commissioner}｜${faction}"),
            new DefaultTemplate("faction_contract", "势力契约", "#C9826B", "#6A3F42", "frontier_consortium", "边境建设财团",
                    List.of(new DefaultCommissioner("yan_zhou", "严舟"), new DefaultCommissioner("luo_sha", "洛莎"),
                            new DefaultCommissioner("tang_jin", "唐谨"), new DefaultCommissioner("cheng_ke", "程珂")),
                    "${faction}运输契约",
                    List.of(
                            "委托事项\n烦请将${cargo_description}运送至${destination}。\n\n运输要求\n${scale_intro}\n请依照标准货运流程妥善固定，并在运输期间保持封装完整。\n\n交付要求\n请按${delivery_priority}要求送达，并由目的地配送站完成接收。\n\n感谢您接受本次委托，并请谨慎承运。\n\n${faction}保留对货物损失、短缺或损坏的追责权利。",
                            "运输委托确认\n\n委托方：${faction}\n承运内容：${cargo_description}\n交付地点：${destination}\n\n烦请在运输前确认固定状态，并以货物完整为优先。约定航程为 ${distance} 格。感谢您的承运与配合。\n\n${faction}保留对货物损失、短缺或损坏的追责权利。",
                            "交付协议摘要\n\n一、请将${cargo_description}完整送达${destination}。\n二、请遵守${delivery_priority}要求，并妥善保管货物。\n三、交付完成后，请由目的地配送站确认接收。\n\n感谢您接受本项委托。\n\n${faction}保留对货物损失、短缺或损坏的追责权利。",
                            "承运函\n\n承运人您好：\n现诚请您负责${cargo_description}的运输工作，目的地为${destination}。${scale_intro}请谨慎装卸，并按照约定完成交付。\n\n感谢您的协助，祝运输顺利。\n\n${faction}保留对货物损失、短缺或损坏的追责权利。"),
                    "签发：${commissioner}｜契约编号 ${order_id}"),
            new DefaultTemplate("travel_journal", "航路手记", "#8DB3D3", "#40576D", "skyfarer_guild", "远航者互助会",
                    List.of(new DefaultCommissioner("ai_luo", "艾洛"), new DefaultCommissioner("wen_xi", "闻溪"),
                            new DefaultCommissioner("xia_fan", "夏帆"), new DefaultCommissioner("lu_yao", "陆遥")),
                    "写给下一位远航者",
                    List.of(
                            "嗨，接班的朋友：\n\n这趟麻烦你把${cargo_description}捎到${destination}。路上大约 ${distance} 格，算是一段${distance_tier}航程。\n\n${scale_intro}\n装货时记得：${cargo_handling}。\n路上嘛，${route_note}。\n${deadline_note}。到了替我向收货人问声好！",
                            "给后来接这单的人：\n\n${destination}那边正等着${cargo_description}。地图上约 ${distance} 格，不算太难找。${scale_intro}\n\n我的建议是，${route_note}。别把自己逼得太急，货物稳稳送到最要紧。",
                            "我刚从${destination}附近回来，顺手留几句。\n\n这单要送的是${cargo_description}，${cargo_handling}。路程算${distance_tier}，天气好的话会很顺。\n\n${deadline_note}。到站以后歇一会儿，别忘了看看沿途的风景。",
                            "如果你看见这张便条，多半已经接下这趟活了。\n\n目的地是${destination}，带的是${cargo_description}。${scale_intro}\n路上约 ${distance} 格，${route_note}。\n\n就这些。一路顺风，替我向站里的人问好。"),
                    "祝顺风，${commissioner}｜${faction}"),
            new DefaultTemplate("mission_briefing", "任务简报", "#B692E6", "#54426E", "aerial_command", "航空货运指挥部",
                    List.of(new DefaultCommissioner("shen_kuo", "沈阔"), new DefaultCommissioner("jiu_yue", "九月"),
                            new DefaultCommissioner("gu_lin", "顾临"), new DefaultCommissioner("ji_heng", "纪衡")),
                    "任务简报：${order_id}",
                    List.of(
                            "密级：内部流转\n\n目标\n将${cargo_description}送往${destination}。\n\n航程\n${distance} 格，${distance_tier}航线。\n\n执行要求\n${cargo_handling}。\n${deadline_note}。\n抵达后完成交付，不必等待进一步指令。\n\n原执行单位：[记录缺失]\n批准人员：[字段已删除]\n任务来源：[无法读取]\n\n调度备注：\n本任务不在公开派单清单中。\n若你通过配送站终端看到此文件，请勿追查来源，照常完成交付。",
                            "文件状态：回收失败\n传阅范围：[已撤销]\n\n行动目标\n向${destination}转运${cargo_description}。\n\n执行参数\n航程 ${distance} 格；级别 ${delivery_priority}。\n${cargo_handling}。\n\n附注：\n该任务已从正式目录移除，但配送站终端仍在发布。接取后请直接执行，不要重新登记来源。",
                            "内部简报／副本\n抄送记录：[损坏]\n授权编号：[不存在]\n\n目标：${destination}\n载荷：${cargo_description}\n航程：${distance_tier}\n\n${deadline_note}。抵达后只进行常规交接。\n\n异常备注：\n若本简报出现在民用终端，请忽略密级标记。原始文件去向不明。",
                            "回收指令：[已删除]\n原任务组：[空白]\n任务来源：[拒绝访问]\n\n执行内容\n将${cargo_description}送至${destination}，预计航程 ${distance} 格。\n${scale_intro}\n${route_note}。\n\n终端留言：\n不要询问本任务为何仍可领取。完成交付后，记录会自行关闭。"),
                    "任务官 ${commissioner}｜${faction}")
    );
}
