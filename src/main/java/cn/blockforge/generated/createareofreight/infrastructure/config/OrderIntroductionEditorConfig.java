// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.config;

import static cn.blockforge.generated.createareofreight.LocalizedMessages.text;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.failure;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.stateFailure;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.detail;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Converts introduction template files to compact, lossless rows used by the in-game editor. */
public final class OrderIntroductionEditorConfig {
    public static final Set<String> LAYOUTS = Set.of(
            "client_profile", "freight_telegram", "faction_contract", "travel_journal", "mission_briefing");
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9_.-]+");
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private OrderIntroductionEditorConfig() {}

    public static List<String> read(Path root) {
        Path indexPath = root.resolve("templates.toml");
        try {
            CommentedConfig index = parse(indexPath);
            Object raw = index.get("templates");
            if (!(raw instanceof List<?> list)) throw failure(text("message.create_aerofreight.validation.templates_array", "templates.toml 缺少 templates 字符串数组"));
            List<String> result = new ArrayList<>();
            for (int row = 0; row < list.size(); row++) {
                if (!(list.get(row) instanceof String entry))
                    throw failure(text("message.create_aerofreight.validation.templates_string", "templates[%s] 不是字符串", row));
                Map<String, String> indexValues = splitIndexEntry(entry);
                String id = required(indexValues, "template", "templates[" + row + "].template");
                String file = indexValues.getOrDefault("file", "").trim();
                String folder = indexValues.getOrDefault("folder", "").trim();
                String sourceKind;
                String sourceReference;
                Path templatePath;
                if (!file.isEmpty()) {
                    if (!safeFile(file)) throw failure(text("message.create_aerofreight.validation.template_filename", "订单介绍样板文件名无效：%s", file));
                    sourceKind = "file";
                    sourceReference = file;
                    templatePath = root.resolve(file).normalize();
                    if (!templatePath.getParent().equals(root)) throw failure(text("message.create_aerofreight.validation.template_path", "订单介绍样板路径越界：%s", file));
                } else {
                    if (!SAFE_ID.matcher(folder).matches()) throw failure(text("message.create_aerofreight.validation.template_folder", "订单介绍样板文件夹名无效：%s", folder));
                    sourceKind = "folder";
                    sourceReference = folder;
                    templatePath = root.resolve(folder).resolve("template.toml").normalize();
                    if (!templatePath.getParent().equals(root.resolve(folder))) throw failure(text("message.create_aerofreight.validation.template_path", "订单介绍样板路径越界：%s", folder));
                }
                if (!Files.isRegularFile(templatePath)) throw failure(text("message.create_aerofreight.validation.template_file_missing", "找不到订单介绍样板文件：%s", templatePath));
                String source = Files.readString(templatePath, StandardCharsets.UTF_8);
                if (sourceKind.equals("folder")) source = folderSource(root.resolve(sourceReference), source);
                CommentedConfig template = parse(templatePath);
                Map<String, String> values = new LinkedHashMap<>();
                values.put("template_id", id);
                values.put("display_name", string(template, "displayName", id));
                values.put("layout", string(template, "layout", "client_profile"));
                values.put("accent_color", string(template, "accentColor", "#D0A85C"));
                values.put("secondary_color", string(template, "secondaryColor", "#49636B"));
                values.put("enabled", indexValues.getOrDefault("enabled", "true"));
                values.put("order_types", indexValues.getOrDefault("ordertypes", "*"));
                values.put("cargo_types", indexValues.getOrDefault("cargotypes", "*"));
                values.put("cargo_templates", indexValues.getOrDefault("cargotemplates", "*"));
                values.put("weight", indexValues.getOrDefault("weight", "1"));
                values.put("source_kind", sourceKind);
                values.put("source_file", sourceReference);
                values.put("source", source);
                result.add(encode(values));
            }
            return List.copyOf(result);
        } catch (IOException exception) {
            throw stateFailure(text("message.create_aerofreight.validation.introduction_read", "读取订单介绍配置失败：%s", detail(exception)), exception);
        }
    }

    public static EditorSnapshot readSnapshot(Path root) {
        List<String> fullTemplates = read(root);
        List<String> variants = extractVariants(fullTemplates);
        List<String> variables = extractVariables(fullTemplates);
        List<String> commissioners = extractCommissioners(fullTemplates);
        List<String> factions = extractFactions(fullTemplates);
        List<String> templates = fullTemplates.stream().map(OrderIntroductionEditorConfig::withoutEditableTables).toList();
        return new EditorSnapshot(templates, variants, variables, commissioners, factions);
    }

    public static Prepared prepare(Path root, List<String> templateRows, List<String> variantRows) {
        return prepare(root, applyVariants(templateRows, variantRows));
    }

    public static Prepared prepare(Path root, List<String> templateRows, List<String> variantRows,
                                   List<String> commissionerRows, List<String> factionRows) {
        return prepare(root, applyVariants(applyParticipants(templateRows, commissionerRows, factionRows), variantRows));
    }

    public static Prepared prepare(Path root, List<String> templateRows, List<String> variantRows,
                                   List<String> variableRows, List<String> commissionerRows, List<String> factionRows) {
        return prepare(root, applyVariants(applyParticipants(applyVariables(templateRows, variableRows),
                commissionerRows, factionRows), variantRows));
    }

    public static Prepared prepare(Path root, List<String> rows) {
        if (rows.isEmpty()) throw failure(text("message.create_aerofreight.validation.template_required", "订单介绍至少需要一个样板"));
        Map<Path, String> files = new LinkedHashMap<>();
        List<Map<String, String>> decoded = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        Set<String> fileNames = new LinkedHashSet<>();
        boolean hasEnabled = false;
        for (int index = 0; index < rows.size(); index++) {
            Map<String, String> values = decode(rows.get(index));
            String label = text("message.create_aerofreight.validation.template_row", "订单介绍样板第 %s 条", (index + 1));
            String id = required(values, "template_id", label + " ID");
            if (!SAFE_ID.matcher(id).matches()) throw failure(text("message.create_aerofreight.validation.id_characters", "%s ID 仅允许字母、数字、下划线、点和连字符", label));
            if (!ids.add(id.toLowerCase(Locale.ROOT))) throw failure(text("message.create_aerofreight.validation.template_duplicate", "订单介绍样板 ID 重复：%s", id));
            String layout = required(values, "layout", text("message.create_aerofreight.validation.label_layout", "%s布局", label)).toLowerCase(Locale.ROOT);
            if (!validLayoutId(layout))
                throw failure(text("message.create_aerofreight.validation.layout_id", "%s布局必须是有效样式 ID，例如 client_profile 或 examplemod:letter：%s", label, layout));
            validateColor(values.get("accent_color"), text("message.create_aerofreight.validation.label_primary", "%s主色", label));
            validateColor(values.get("secondary_color"), text("message.create_aerofreight.validation.label_secondary", "%s辅色", label));
            String enabled = values.getOrDefault("enabled", "true").trim().toLowerCase(Locale.ROOT);
            if (!enabled.equals("true") && !enabled.equals("false")) throw failure(text("message.create_aerofreight.validation.enabled_boolean", "%s启用状态必须为 true 或 false", label));
            hasEnabled |= enabled.equals("true");
            double weight;
            try { weight = Double.parseDouble(values.getOrDefault("weight", "1").trim()); }
            catch (RuntimeException exception) { throw failure(text("message.create_aerofreight.validation.weight_number", "%s权重必须是数字", label)); }
            if (!Double.isFinite(weight) || weight <= 0.0D) throw failure(text("message.create_aerofreight.validation.weight_positive", "%s权重必须大于 0", label));
            String sourceKind = "folder";
            String file = values.getOrDefault("source_kind", "file").equals("folder")
                    ? values.getOrDefault("source_file", id) : id;
            if (!SAFE_ID.matcher(file).matches()) file = id;
            if (!fileNames.add(file.toLowerCase(Locale.ROOT))) throw failure(text("message.create_aerofreight.validation.template_storage_duplicate", "订单介绍样板存储位置重复：%s", file));
            String source = values.getOrDefault("source", "");
            if (source.isBlank()) source = defaultTemplateSource(id, values.getOrDefault("display_name", id), layout,
                    values.getOrDefault("accent_color", "#D0A85C"), values.getOrDefault("secondary_color", "#49636B"));
            source = replaceString(source, "id", id);
            source = replaceString(source, "displayName", values.getOrDefault("display_name", id));
            source = replaceString(source, "layout", layout);
            source = replaceString(source, "accentColor", values.getOrDefault("accent_color", "#D0A85C"));
            source = replaceString(source, "secondaryColor", values.getOrDefault("secondary_color", "#49636B"));
            try {
                new TomlParser().parse(source);
            } catch (RuntimeException exception) {
                throw failure(text("message.create_aerofreight.validation.template_toml", "%s内部内容不是有效 TOML：%s", label, usefulMessage(exception)));
            }
            values.put("template_id", id);
            values.put("layout", layout);
            values.put("enabled", enabled);
            values.put("weight", Double.toString(weight));
            values.put("source_kind", sourceKind);
            values.put("source_file", file);
            values.put("source", source);
            decoded.add(values);
            putFolderFiles(files, root.resolve(file), source, label);
        }
        if (!hasEnabled) throw failure(text("message.create_aerofreight.validation.enabled_template_required", "订单介绍至少需要一个启用的样板"));
        files.put(root.resolve("templates.toml"), serializeIndex(decoded));
        return new Prepared(Map.copyOf(files));
    }

    public static String newTemplateEntry(String id) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("template_id", id);
        values.put("display_name", "新订单样板");
        values.put("layout", "client_profile");
        values.put("accent_color", "#D0A85C");
        values.put("secondary_color", "#49636B");
        values.put("enabled", "true");
        values.put("order_types", "*");
        values.put("cargo_types", "*");
        values.put("cargo_templates", "*");
        values.put("weight", "1");
        values.put("source_file", id);
        values.put("source_kind", "folder");
        values.put("source", defaultTemplateSource(id, "新订单样板", "client_profile", "#D0A85C", "#49636B"));
        return encode(values);
    }

    public static String duplicate(String row, String newId) {
        Map<String, String> values = new LinkedHashMap<>(decode(row));
        values.put("template_id", newId);
        values.put("display_name", values.getOrDefault("display_name", "订单样板") + " 副本");
        values.put("source_file", newId);
        values.put("source_kind", "folder");
        return encode(values);
    }

    public static String withoutEditableTables(String row) {
        Map<String, String> values = new LinkedHashMap<>(decode(row));
        String source = values.getOrDefault("source", "");
        int firstTable = firstEditableTable(source);
        if (firstTable >= 0) values.put("source", source.substring(0, firstTable).stripTrailing() + "\n");
        return encode(values);
    }

    public static List<String> extractCommissioners(List<String> templateRows) {
        List<String> result = new ArrayList<>();
        for (String templateRow : templateRows) {
            Map<String, String> template = decode(templateRow);
            String templateId = template.getOrDefault("template_id", "");
            CommentedConfig parsed = parseSource(template, templateId, "委托人");
            if (parsed == null) continue;
            for (CommentedConfig commissioner : configTables(parsed, "commissioners")) {
                Map<String, String> values = new LinkedHashMap<>();
                values.put("template_id", templateId);
                values.put("commissioner_id", scalar(commissioner, "id", "client"));
                values.put("name", scalar(commissioner, "name", "匿名委托人"));
                values.put("weight", scalar(commissioner, "weight", "1"));
                values.put("avatar", scalar(commissioner, "avatar", "initial"));
                result.add(encode(values));
            }
        }
        return List.copyOf(result);
    }

    public static List<String> extractFactions(List<String> templateRows) {
        List<String> result = new ArrayList<>();
        for (String templateRow : templateRows) {
            Map<String, String> template = decode(templateRow);
            String templateId = template.getOrDefault("template_id", "");
            CommentedConfig parsed = parseSource(template, templateId, "派系");
            if (parsed == null) continue;
            for (CommentedConfig faction : configTables(parsed, "factions")) {
                Map<String, String> values = new LinkedHashMap<>();
                values.put("template_id", templateId);
                values.put("faction_id", scalar(faction, "id", "faction"));
                values.put("name", scalar(faction, "name", "自由货运委托人"));
                values.put("weight", scalar(faction, "weight", "1"));
                values.put("commissioners", String.join(",", stringList(faction, "commissioners", List.of("*"))));
                result.add(encode(values));
            }
        }
        return List.copyOf(result);
    }

    private static CommentedConfig parseSource(Map<String, String> template, String templateId, String label) {
        String source = template.getOrDefault("source", "");
        if (templateId.isBlank() || source.isBlank()) return null;
        try { return new TomlParser().parse(new StringReader(source)); }
        catch (RuntimeException exception) {
            throw failure(text("message.create_aerofreight.validation.template_section_read", "无法读取样板 %s 的%s：%s", templateId, label, usefulMessage(exception)));
        }
    }

    public static List<String> applyParticipants(List<String> templateRows, List<String> commissionerRows,
                                                 List<String> factionRows) {
        Map<String, List<Map<String, String>>> commissionersByTemplate = groupByTemplate(commissionerRows, "委托人");
        Map<String, List<Map<String, String>>> factionsByTemplate = groupByTemplate(factionRows, "派系");
        List<String> result = new ArrayList<>();
        Set<String> knownTemplates = new LinkedHashSet<>();
        for (String row : templateRows) {
            Map<String, String> template = new LinkedHashMap<>(decode(row));
            String templateId = required(template, "template_id", text("message.create_aerofreight.validation.label_template_id", "订单介绍样板 ID"));
            knownTemplates.add(templateId);
            List<Map<String, String>> commissioners = commissionersByTemplate.getOrDefault(templateId, List.of());
            List<Map<String, String>> factions = factionsByTemplate.getOrDefault(templateId, List.of());
            if (commissioners.isEmpty()) throw failure(text("message.create_aerofreight.validation.commissioner_required", "样板 %s 至少需要一个委托人", templateId));
            if (factions.isEmpty()) throw failure(text("message.create_aerofreight.validation.faction_required", "样板 %s 至少需要一个派系", templateId));
            StringBuilder rebuilt = new StringBuilder(template.getOrDefault("source", "").stripTrailing()).append("\n\n");
            Set<String> commissionerIds = new LinkedHashSet<>();
            for (int index = 0; index < commissioners.size(); index++) {
                Map<String, String> commissioner = commissioners.get(index);
                String label = text("message.create_aerofreight.validation.commissioner_row", "样板 %s 的委托人第 %s 条", templateId, (index + 1));
                String id = validUniqueId(commissioner, "commissioner_id", label, commissionerIds);
                String name = required(commissioner, "name", text("message.create_aerofreight.validation.label_name", "%s名称", label));
                double weight = positiveDouble(commissioner.getOrDefault("weight", "1"), text("message.create_aerofreight.validation.label_weight", "%s权重", label));
                String avatar = commissioner.getOrDefault("avatar", "initial").trim();
                if (!"initial".equalsIgnoreCase(avatar) && !"steve".equalsIgnoreCase(avatar)
                        && !avatar.toLowerCase(Locale.ROOT).startsWith("player:"))
                    throw failure(text("message.create_aerofreight.validation.label_avatar", "%s头像必须为 initial、steve 或 player:<正版玩家 UUID>", label));
                rebuilt.append(serializeCommissioner(id, name, weight, avatar));
            }
            Set<String> factionIds = new LinkedHashSet<>();
            StringBuilder factionText = new StringBuilder();
            for (int index = 0; index < factions.size(); index++) {
                Map<String, String> faction = factions.get(index);
                String label = text("message.create_aerofreight.validation.faction_row", "样板 %s 的派系第 %s 条", templateId, (index + 1));
                String id = validUniqueId(faction, "faction_id", label, factionIds);
                String name = required(faction, "name", text("message.create_aerofreight.validation.label_name", "%s名称", label));
                double weight = positiveDouble(faction.getOrDefault("weight", "1"), text("message.create_aerofreight.validation.label_weight", "%s权重", label));
                List<String> linked = splitCsv(faction.getOrDefault("commissioners", "*"));
                if (linked.isEmpty()) linked = List.of("*");
                if (linked.contains("*")) linked = new ArrayList<>(commissionerIds);
                for (String commissioner : linked)
                    if (!commissionerIds.contains(commissioner))
                        throw failure(text("message.create_aerofreight.validation.commissioner_ref", "%s引用了不存在的委托人：%s", label, commissioner));
                factionText.append(serializeFaction(id, name, weight, String.join(",", linked)));
            }
            template.put("source", rebuilt.append(factionText).toString());
            result.add(encode(template));
        }
        validateKnownTemplates(commissionersByTemplate.keySet(), knownTemplates, "委托人");
        validateKnownTemplates(factionsByTemplate.keySet(), knownTemplates, "派系");
        return List.copyOf(result);
    }

    private static Map<String, List<Map<String, String>>> groupByTemplate(List<String> rows, String label) {
        Map<String, List<Map<String, String>>> result = new LinkedHashMap<>();
        for (String row : rows) {
            Map<String, String> values = decode(row);
            String templateId = required(values, "template_id", text("message.create_aerofreight.validation.label_template", "%s所属样板", label));
            result.computeIfAbsent(templateId, ignored -> new ArrayList<>()).add(values);
        }
        return result;
    }

    private static void validateKnownTemplates(Set<String> references, Set<String> known, String label) {
        for (String templateId : references)
            if (!known.contains(templateId)) throw failure(text("message.create_aerofreight.validation.template_ref", "%s引用了不存在的样板：%s", label, templateId));
    }

    private static String validUniqueId(Map<String, String> values, String key, String label, Set<String> ids) {
        String id = required(values, key, label + " ID");
        if (!SAFE_ID.matcher(id).matches()) throw failure(text("message.create_aerofreight.validation.id_characters", "%s ID 仅允许字母、数字、下划线、点和连字符", label));
        if (!ids.add(id)) throw failure(text("message.create_aerofreight.validation.entry_duplicate", "%s ID 重复：%s", label, id));
        return id;
    }

    /** Extracts compact-format [[variants]] tables into independently editable rows. */
    public static List<String> extractVariants(List<String> templateRows) {
        List<String> result = new ArrayList<>();
        for (String templateRow : templateRows) {
            Map<String, String> template = decode(templateRow);
            String templateId = template.getOrDefault("template_id", "");
            String source = template.getOrDefault("source", "");
            if (templateId.isBlank() || source.isBlank()) continue;
            CommentedConfig parsed;
            try { parsed = new TomlParser().parse(new StringReader(source)); }
            catch (RuntimeException exception) { throw failure(text("message.create_aerofreight.validation.template_contents_read", "无法读取样板 %s 的介绍文本：%s", templateId, usefulMessage(exception))); }
            List<CommentedConfig> variants = configTables(parsed, "variants");
            for (CommentedConfig variant : variants) {
                Map<String, String> values = new LinkedHashMap<>();
                values.put("template_id", templateId);
                values.put("variant_id", scalar(variant, "id", "variant"));
                values.put("title", scalar(variant, "title", "货运委托"));
                values.put("body", scalar(variant, "body", ""));
                values.put("signature", scalar(variant, "signature", "${commissioner} · ${faction}"));
                values.put("commissioners", String.join(",", stringList(variant, "commissioners", List.of())));
                values.put("order_types", String.join(",", stringList(variant, "orderTypes", List.of("*"))));
                values.put("cargo_types", String.join(",", stringList(variant, "cargoTypes", List.of("*"))));
                values.put("cargo_templates", String.join(",", stringList(variant, "cargoTemplates", List.of("*"))));
                values.put("sizes", String.join(",", stringList(variant, "sizes", List.of("*"))));
                values.put("min_distance", scalar(variant, "minDistance", "0"));
                values.put("max_distance", scalar(variant, "maxDistance", "30000000"));
                values.put("weight", scalar(variant, "weight", "1"));
                result.add(encode(values));
            }
        }
        return List.copyOf(result);
    }

    /** Replaces each compact template's variant tables while preserving its other tables and comments. */
    public static List<String> applyVariants(List<String> templateRows, List<String> variantRows) {
        Map<String, List<Map<String, String>>> byTemplate = new LinkedHashMap<>();
        for (String row : variantRows) {
            Map<String, String> variant = decode(row);
            String templateId = required(variant, "template_id", text("message.create_aerofreight.validation.label_content_template", "介绍文本所属样板"));
            byTemplate.computeIfAbsent(templateId, ignored -> new ArrayList<>()).add(variant);
        }
        List<String> result = new ArrayList<>();
        for (String row : templateRows) {
            Map<String, String> template = new LinkedHashMap<>(decode(row));
            String templateId = required(template, "template_id", text("message.create_aerofreight.validation.label_template_id", "订单介绍样板 ID"));
            List<Map<String, String>> variants = byTemplate.getOrDefault(templateId, List.of());
            if (variants.isEmpty()) throw failure(text("message.create_aerofreight.validation.content_required", "样板 %s 至少需要一条介绍文本", templateId));
            String source = template.getOrDefault("source", "");
            int firstVariant = firstVariantTable(source);
            String prefix = firstVariant < 0 ? source.stripTrailing() : source.substring(0, firstVariant).stripTrailing();
            StringBuilder rebuilt = new StringBuilder(prefix).append("\n\n");
            Set<String> ids = new LinkedHashSet<>();
            for (int index = 0; index < variants.size(); index++) {
                Map<String, String> variant = variants.get(index);
                String label = text("message.create_aerofreight.validation.content_row", "样板 %s 的介绍文本第 %s 条", templateId, (index + 1));
                String id = required(variant, "variant_id", label + " ID");
                if (!SAFE_ID.matcher(id).matches()) throw failure(text("message.create_aerofreight.validation.id_characters", "%s ID 仅允许字母、数字、下划线、点和连字符", label));
                if (!ids.add(id.toLowerCase(Locale.ROOT))) throw failure(text("message.create_aerofreight.validation.content_duplicate_template", "样板 %s 的介绍文本 ID 重复：%s", templateId, id));
                String body = required(variant, "body", text("message.create_aerofreight.validation.label_body", "%s正文", label));
                if (body.length() > 4096) throw failure(text("message.create_aerofreight.validation.body_length", "%s正文不能超过 4096 个字符", label));
                int minimum = boundedInt(variant.getOrDefault("min_distance", "0"), 0, 30_000_000, text("message.create_aerofreight.validation.label_min_distance", "%s最小距离", label));
                int maximum = boundedInt(variant.getOrDefault("max_distance", "30000000"), 0, 30_000_000, text("message.create_aerofreight.validation.label_max_distance", "%s最大距离", label));
                if (maximum < minimum) throw failure(text("message.create_aerofreight.validation.distance_order", "%s最大距离不能小于最小距离", label));
                double weight = positiveDouble(variant.getOrDefault("weight", "1"), text("message.create_aerofreight.validation.label_weight", "%s权重", label));
                rebuilt.append(serializeVariant(variant, id, body, minimum, maximum, weight));
            }
            template.put("source", rebuilt.toString());
            result.add(encode(template));
        }
        Set<String> known = new LinkedHashSet<>();
        for (String row : templateRows) known.add(decode(row).getOrDefault("template_id", ""));
        for (String templateId : byTemplate.keySet())
            if (!known.contains(templateId)) throw failure(text("message.create_aerofreight.validation.template_contents_ref", "介绍文本引用了不存在的样板：%s", templateId));
        return List.copyOf(result);
    }

    public static String newVariantEntry(String templateId, String variantId) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("template_id", templateId);
        values.put("variant_id", variantId);
        values.put("title", "货运委托");
        values.put("body", "你好，我有${cargo_description}需要送往${destination}。\n航程约 ${distance} 格，麻烦安全送达。");
        values.put("signature", "${commissioner} · ${faction}");
        values.put("commissioners", "");
        values.put("order_types", "*");
        values.put("cargo_types", "*");
        values.put("cargo_templates", "*");
        values.put("sizes", "*");
        values.put("min_distance", "0");
        values.put("max_distance", "30000000");
        values.put("weight", "1");
        return encode(values);
    }

    public static String newCommissionerEntry(String templateId, String commissionerId) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("template_id", templateId);
        values.put("commissioner_id", commissionerId);
        values.put("name", "新委托人");
        values.put("weight", "1");
        values.put("avatar", "initial");
        return encode(values);
    }

    public static String newFactionEntry(String templateId, String factionId) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("template_id", templateId);
        values.put("faction_id", factionId);
        values.put("name", "新派系");
        values.put("weight", "1");
        values.put("commissioners", "*");
        return encode(values);
    }

    public static List<String> extractVariables(List<String> templateRows) {
        List<String> result = new ArrayList<>();
        Map<String, String> defaults = OrderIntroductionConfig.defaultVariableValues();
        for (String templateRow : templateRows) {
            Map<String, String> template = decode(templateRow);
            String templateId = template.getOrDefault("template_id", "");
            CommentedConfig parsed = parseSource(template, templateId, "变量设置");
            Map<String, String> configured = new LinkedHashMap<>();
            if (parsed != null) {
                for (CommentedConfig variable : configTables(parsed, "variables")) {
                    String key = scalar(variable, "key", "");
                    if (!key.isBlank()) configured.put(key, scalar(variable, "value", ""));
                }
            }
            for (String key : OrderIntroductionConfig.VARIABLE_KEYS) {
                Map<String, String> values = new LinkedHashMap<>();
                values.put("template_id", templateId);
                values.put("variable_key", key);
                values.put("value", configured.getOrDefault(key, defaults.getOrDefault(key, "")));
                result.add(encode(values));
            }
        }
        return List.copyOf(result);
    }

    public static List<String> applyVariables(List<String> templateRows, List<String> variableRows) {
        Map<String, List<Map<String, String>>> byTemplate = groupByTemplate(variableRows, "变量设置");
        List<String> result = new ArrayList<>();
        Set<String> knownTemplates = new LinkedHashSet<>();
        for (String row : templateRows) {
            Map<String, String> template = new LinkedHashMap<>(decode(row));
            String templateId = required(template, "template_id", text("message.create_aerofreight.validation.label_template_id", "订单介绍样板 ID"));
            knownTemplates.add(templateId);
            List<Map<String, String>> variables = byTemplate.getOrDefault(templateId, List.of());
            Map<String, String> valuesByKey = new LinkedHashMap<>();
            for (Map<String, String> variable : variables) {
                String key = required(variable, "variable_key", text("message.create_aerofreight.validation.label_variable_name", "样板 %s 的变量名", templateId));
                if (!OrderIntroductionConfig.VARIABLE_KEYS.contains(key))
                    throw failure(text("message.create_aerofreight.validation.variables_unknown", "样板 %s 包含未知变量设置：%s", templateId, key));
                String value = variable.getOrDefault("value", "");
                if (value.length() > 1024) throw failure(text("message.create_aerofreight.validation.variable_length", "样板 %s 的变量 %s 不能超过 1024 个字符", templateId, key));
                if (valuesByKey.putIfAbsent(key, value) != null)
                    throw failure(text("message.create_aerofreight.validation.variables_duplicate", "样板 %s 的变量设置重复：%s", templateId, key));
            }
            for (String key : OrderIntroductionConfig.VARIABLE_KEYS)
                if (!valuesByKey.containsKey(key)) throw failure(text("message.create_aerofreight.validation.variables_missing", "样板 %s 缺少变量设置：%s", templateId, key));
            String source = template.getOrDefault("source", "");
            int firstTable = firstEditableTable(source);
            String prefix = firstTable < 0 ? source.stripTrailing() : source.substring(0, firstTable).stripTrailing();
            StringBuilder rebuilt = new StringBuilder(prefix).append("\n\n");
            for (String key : OrderIntroductionConfig.VARIABLE_KEYS)
                rebuilt.append(serializeVariable(key, valuesByKey.get(key)));
            template.put("source", rebuilt.toString());
            result.add(encode(template));
        }
        validateKnownTemplates(byTemplate.keySet(), knownTemplates, "变量设置");
        return List.copyOf(result);
    }

    private static String serializeVariable(String key, String value) {
        return "[[variables]]\nkey = \"" + escape(key) + "\"\nvalue = \""
                + escape(value).replace("\r", "").replace("\n", "\\n") + "\"\n\n";
    }

    /** 把样板文件夹组合成编辑器使用的单个内存文档；磁盘上仍保持分文件结构。 */
    private static String folderSource(Path folder, String templateSource) throws IOException {
        StringBuilder source = new StringBuilder(templateSource.stripTrailing()).append("\n\n");
        Path variablesPath = folder.resolve("variables.toml");
        Map<String, String> defaults = OrderIntroductionConfig.defaultVariableValues();
        CommentedConfig variables = Files.isRegularFile(variablesPath) ? parse(variablesPath) : null;
        for (String key : OrderIntroductionConfig.VARIABLE_KEYS) {
            Object raw = variables == null ? null : variables.get(key);
            source.append(serializeVariable(key, raw instanceof String text ? text : defaults.getOrDefault(key, "")));
        }

        CommentedConfig participants = parse(folder.resolve("factions.toml"));
        for (String raw : stringList(participants, "commissioners", List.of())) {
            Map<String, String> values = splitIndexEntry(raw);
            source.append(serializeCommissioner(required(values, "id", text("message.create_aerofreight.validation.label_commissioner_id", "委托人 ID")),
                    required(values, "name", text("message.create_aerofreight.validation.label_commissioner_name", "委托人名称")),
                    positiveDouble(values.getOrDefault("weight", "1"), text("message.create_aerofreight.validation.label_commissioner_weight", "委托人权重")),
                    values.getOrDefault("avatar", "initial")));
        }
        for (String raw : stringList(participants, "factions", List.of())) {
            Map<String, String> values = splitIndexEntry(raw);
            source.append(serializeFaction(required(values, "id", text("message.create_aerofreight.validation.label_faction_id", "派系 ID")),
                    required(values, "name", text("message.create_aerofreight.validation.label_faction_name", "派系名称")),
                    positiveDouble(values.getOrDefault("weight", "1"), text("message.create_aerofreight.validation.label_faction_weight", "派系权重")),
                    values.getOrDefault("commissioners", "*")));
        }

        Map<String, CommentedConfig> contents = new LinkedHashMap<>();
        Path contentsFolder = folder.resolve("contents");
        if (!Files.isDirectory(contentsFolder)) throw failure(text("message.create_aerofreight.validation.contents_folder_missing", "样板文件夹缺少 contents：%s", folder.getFileName()));
        try (var stream = Files.list(contentsFolder)) {
            for (Path path : stream.filter(Files::isRegularFile)
                    .filter(entry -> entry.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".toml"))
                    .sorted().toList()) {
                CommentedConfig content = parse(path);
                String fallback = path.getFileName().toString().replaceFirst("(?i)\\.toml$", "");
                String id = string(content, "id", fallback);
                if (contents.putIfAbsent(id, content) != null) throw failure(text("message.create_aerofreight.validation.content_duplicate", "介绍文本 ID 重复：%s", id));
            }
        }
        CommentedConfig rulesConfig = parse(folder.resolve("rules.toml"));
        Set<String> referenced = new LinkedHashSet<>();
        for (String raw : stringList(rulesConfig, "rules", List.of())) {
            Map<String, String> rule = splitIndexEntry(raw);
            String id = required(rule, "content", text("message.create_aerofreight.validation.label_rule_content", "介绍规则 content"));
            CommentedConfig content = contents.get(id);
            if (content == null) throw failure(text("message.create_aerofreight.validation.rule_content_missing", "介绍规则引用了不存在的内容：%s", id));
            if (!referenced.add(id)) throw failure(text("message.create_aerofreight.validation.editor_rule_count", "游戏内编辑器要求每个介绍文本只配置一条规则：%s", id));
            Map<String, String> values = new LinkedHashMap<>();
            values.put("title", string(content, "title", "货运委托"));
            values.put("signature", string(content, "signature", "${commissioner} · ${faction}"));
            values.put("commissioners", String.join(",", stringList(content, "commissioners", List.of())));
            values.put("order_types", rule.getOrDefault("ordertypes", "*"));
            values.put("cargo_types", rule.getOrDefault("cargotypes", "*"));
            values.put("cargo_templates", rule.getOrDefault("cargotemplates", "*"));
            values.put("sizes", rule.getOrDefault("sizes", "*"));
            source.append(serializeVariant(values, id, requiredString(content, "body", "介绍文本 " + id),
                    boundedInt(rule.getOrDefault("mindistance", "0"), 0, 30_000_000, text("message.create_aerofreight.validation.label_minimum", "最小距离")),
                    boundedInt(rule.getOrDefault("maxdistance", "30000000"), 0, 30_000_000, text("message.create_aerofreight.validation.label_maximum", "最大距离")),
                    positiveDouble(rule.getOrDefault("weight", "1"), text("message.create_aerofreight.validation.label_rule_weight", "介绍权重"))));
        }
        // 未被 rules.toml 引用的文本可能是管理员保留的草稿或历史文件。
        // 编辑器只展示当前规则引用的文本，避免发布时为了清理它们而误删用户文件。
        return source.toString();
    }

    /** 将编辑器内存文档拆回 template/factions/variables/rules/contents 文件。 */
    private static void putFolderFiles(Map<Path, String> files, Path folder, String source, String label) {
        CommentedConfig parsed;
        try { parsed = new TomlParser().parse(new StringReader(source)); }
        catch (RuntimeException exception) { throw failure(text("message.create_aerofreight.validation.template_toml", "%s内部内容不是有效 TOML：%s", label, usefulMessage(exception))); }
        int firstTable = firstEditableTable(source);
        files.put(folder.resolve("template.toml"), (firstTable < 0 ? source : source.substring(0, firstTable)).stripTrailing() + "\n");

        Map<String, String> variableValues = new LinkedHashMap<>();
        for (CommentedConfig variable : configTables(parsed, "variables")) {
            String key = scalar(variable, "key", "");
            if (!key.isBlank()) variableValues.put(key, scalar(variable, "value", ""));
        }
        StringBuilder variableFile = new StringBuilder("# 本文件只影响当前样板。文本可引用运行时变量，例如 ${cargo_type}。\n");
        for (String key : OrderIntroductionConfig.VARIABLE_KEYS) {
            if (!variableValues.containsKey(key)) throw failure(text("message.create_aerofreight.validation.variables_missing_row", "%s缺少变量设置：%s", label, key));
            variableFile.append(key).append(" = \"").append(escape(variableValues.get(key)).replace("\r", "").replace("\n", "\\n")).append("\"\n");
        }
        files.put(folder.resolve("variables.toml"), variableFile.toString());

        List<CommentedConfig> commissioners = configTables(parsed, "commissioners");
        List<CommentedConfig> factions = configTables(parsed, "factions");
        if (commissioners.isEmpty()) throw failure(text("message.create_aerofreight.validation.row_commissioner_required", "%s至少需要一个委托人", label));
        if (factions.isEmpty()) throw failure(text("message.create_aerofreight.validation.row_faction_required", "%s至少需要一个派系", label));
        StringBuilder factionFile = new StringBuilder("# 势力与委托人。\nfactions = [\n");
        for (CommentedConfig faction : factions) {
            String id = cleanPipeField(scalar(faction, "id", ""), label + "派系 ID");
            String name = cleanPipeField(scalar(faction, "name", ""), label + "派系名称");
            String linked = String.join(",", stringList(faction, "commissioners", List.of()));
            factionFile.append("  \"id=").append(escape(id)).append("|name=").append(escape(name))
                    .append("|weight=").append(scalar(faction, "weight", "1"))
                    .append("|commissioners=").append(escape(linked)).append("\",\n");
        }
        factionFile.append("]\n\ncommissioners = [\n");
        for (CommentedConfig commissioner : commissioners) {
            String id = cleanPipeField(scalar(commissioner, "id", ""), label + "委托人 ID");
            String name = cleanPipeField(scalar(commissioner, "name", ""), label + "委托人名称");
            factionFile.append("  \"id=").append(escape(id)).append("|name=").append(escape(name))
                    .append("|weight=").append(scalar(commissioner, "weight", "1"))
                    .append("|avatar=").append(escape(scalar(commissioner, "avatar", "initial"))).append("\",\n");
        }
        files.put(folder.resolve("factions.toml"), factionFile.append("]\n").toString());

        List<CommentedConfig> variants = configTables(parsed, "variants");
        if (variants.isEmpty()) throw failure(text("message.create_aerofreight.validation.row_content_required", "%s至少需要一条介绍文本", label));
        StringBuilder rules = new StringBuilder("# 介绍文本匹配规则。\nrules = [\n");
        Set<String> ids = new LinkedHashSet<>();
        for (CommentedConfig variant : variants) {
            String id = scalar(variant, "id", "");
            if (!SAFE_ID.matcher(id).matches() || !ids.add(id)) throw failure(text("message.create_aerofreight.validation.content_id", "%s介绍文本 ID 无效或重复：%s", label, id));
            String body = scalar(variant, "body", "");
            String content = "id = \"" + escape(id) + "\"\n"
                    + "title = \"" + escape(scalar(variant, "title", "货运委托")) + "\"\n"
                    + "body = \"" + escape(body).replace("\r", "").replace("\n", "\\n") + "\"\n"
                    + "commissioners = " + array(stringList(variant, "commissioners", List.of())) + "\n"
                    + "signature = \"" + escape(scalar(variant, "signature", "${commissioner} · ${faction}")) + "\"\n";
            files.put(folder.resolve("contents").resolve(id + ".toml"), content);
            rules.append("  \"content=").append(id)
                    .append("|orderTypes=").append(csv(variant, "orderTypes", "*"))
                    .append("|cargoTypes=").append(csv(variant, "cargoTypes", "*"))
                    .append("|cargoTemplates=").append(csv(variant, "cargoTemplates", "*"))
                    .append("|sizes=").append(csv(variant, "sizes", "*"))
                    .append("|minDistance=").append(scalar(variant, "minDistance", "0"))
                    .append("|maxDistance=").append(scalar(variant, "maxDistance", "30000000"))
                    .append("|weight=").append(scalar(variant, "weight", "1")).append("\",\n");
        }
        files.put(folder.resolve("rules.toml"), rules.append("]\n").toString());
    }

    private static String cleanPipeField(String value, String label) {
        if (value.isBlank() || value.indexOf('|') >= 0) throw failure(text("message.create_aerofreight.validation.label_token", "%s不能为空或包含 | 字符", label));
        return value;
    }

    private static String requiredString(CommentedConfig config, String key, String label) {
        Object value = config.get(key);
        if (!(value instanceof String text) || text.isBlank()) throw failure(text("message.create_aerofreight.validation.label_nonempty", "%s不能为空", label));
        return text;
    }

    private static String array(List<String> values) {
        return values.stream().map(value -> "\"" + escape(value) + "\"")
                .collect(java.util.stream.Collectors.joining(", ", "[", "]"));
    }

    private static String csv(CommentedConfig config, String key, String fallback) {
        List<String> values = stringList(config, key, List.of(fallback));
        return values.isEmpty() ? fallback : String.join(",", values);
    }

    public static String encode(Map<String, String> values) {
        StringBuilder result = new StringBuilder();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            if (!result.isEmpty()) result.append('|');
            result.append(entry.getKey()).append('=').append(ENCODER.encodeToString(entry.getValue().getBytes(StandardCharsets.UTF_8)));
        }
        return result.toString();
    }

    public static Map<String, String> decode(String encoded) {
        Map<String, String> result = new LinkedHashMap<>();
        for (String piece : encoded.split("\\|", -1)) {
            int equals = piece.indexOf('=');
            if (equals <= 0) continue;
            try {
                result.put(piece.substring(0, equals), new String(DECODER.decode(piece.substring(equals + 1)), StandardCharsets.UTF_8));
            } catch (IllegalArgumentException exception) {
                throw failure(text("message.create_aerofreight.validation.introduction_corrupt", "订单介绍编辑数据已损坏"));
            }
        }
        return result;
    }

    private static String serializeIndex(List<Map<String, String>> templates) {
        StringBuilder text = new StringBuilder("# 订单介绍样板索引。可在游戏内管理员编辑器中维护。\ntemplates = [\n");
        for (Map<String, String> values : templates) {
            text.append("    \"template=").append(escape(values.get("template_id")))
                    .append("|").append("folder".equals(values.get("source_kind")) ? "folder=" : "file=")
                    .append(escape(values.get("source_file")))
                    .append("|orderTypes=").append(escape(match(values.get("order_types"))))
                    .append("|cargoTypes=").append(escape(match(values.get("cargo_types"))))
                    .append("|cargoTemplates=").append(escape(match(values.get("cargo_templates"))))
                    .append("|weight=").append(escape(values.getOrDefault("weight", "1")))
                    .append("|enabled=").append(escape(values.getOrDefault("enabled", "true"))).append("\",\n");
        }
        return text.append("]\n").toString();
    }

    private static String defaultTemplateSource(String id, String displayName, String layout, String accent, String secondary) {
        StringBuilder source = new StringBuilder("id = \"").append(escape(id)).append("\"\n")
                .append("displayName = \"").append(escape(displayName)).append("\"\n")
                .append("layout = \"").append(escape(layout)).append("\"\n")
                .append("accentColor = \"").append(escape(accent)).append("\"\n")
                .append("secondaryColor = \"").append(escape(secondary)).append("\"\n\n");
        Map<String, String> defaults = OrderIntroductionConfig.defaultVariableValues();
        for (String key : OrderIntroductionConfig.VARIABLE_KEYS)
            source.append(serializeVariable(key, defaults.getOrDefault(key, "")));
        return source.append("[[factions]]\nid = \"default_faction\"\nname = \"自由货运委托人\"\nweight = 1.0\ncommissioners = [\"default_client\"]\n\n")
                .append("[[commissioners]]\nid = \"default_client\"\nname = \"匿名委托人\"\nweight = 1.0\navatar = \"initial\"\n\n")
                .append("[[variants]]\nid = \"default_request\"\ntitle = \"货运委托\"\n")
                .append("body = \"你好，我有${cargo_description}需要送往${destination}。\\n航程约 ${distance} 格，麻烦安全送达。\"\n")
                .append("signature = \"${commissioner} · ${faction}\"\ncommissioners = [\"default_client\"]\n")
                .append("orderTypes = [\"*\"]\ncargoTypes = [\"*\"]\ncargoTemplates = [\"*\"]\nsizes = [\"*\"]\n")
                .append("minDistance = 0\nmaxDistance = 30000000\nweight = 1.0\n").toString();
    }

    private static String serializeVariant(Map<String, String> values, String id, String body,
                                           int minimum, int maximum, double weight) {
        return "[[variants]]\n"
                + "id = \"" + escape(id) + "\"\n"
                + "title = \"" + escape(values.getOrDefault("title", "货运委托")) + "\"\n"
                + "body = \"" + escape(body).replace("\r", "").replace("\n", "\\n") + "\"\n"
                + "signature = \"" + escape(values.getOrDefault("signature", "${commissioner} · ${faction}")) + "\"\n"
                + "commissioners = " + tomlArray(values.getOrDefault("commissioners", ""), true) + "\n"
                + "orderTypes = " + tomlArray(values.getOrDefault("order_types", "*"), false) + "\n"
                + "cargoTypes = " + tomlArray(values.getOrDefault("cargo_types", "*"), false) + "\n"
                + "cargoTemplates = " + tomlArray(values.getOrDefault("cargo_templates", "*"), false) + "\n"
                + "sizes = " + tomlArray(values.getOrDefault("sizes", "*"), false) + "\n"
                + "minDistance = " + minimum + "\nmaxDistance = " + maximum + "\nweight = " + weight + "\n\n";
    }

    private static String serializeCommissioner(String id, String name, double weight, String avatar) {
        return "[[commissioners]]\n"
                + "id = \"" + escape(id) + "\"\nname = \"" + escape(name) + "\"\n"
                + "weight = " + weight + "\navatar = \"" + escape(avatar) + "\"\n\n";
    }

    private static String serializeFaction(String id, String name, double weight, String commissioners) {
        return "[[factions]]\n"
                + "id = \"" + escape(id) + "\"\nname = \"" + escape(name) + "\"\n"
                + "weight = " + weight + "\ncommissioners = " + tomlArray(commissioners, false) + "\n\n";
    }

    private static String tomlArray(String csv, boolean emptyAllowed) {
        List<String> values = splitCsv(csv);
        if (values.isEmpty() && !emptyAllowed) values = List.of("*");
        StringBuilder result = new StringBuilder("[");
        for (int index = 0; index < values.size(); index++) {
            if (index > 0) result.append(", ");
            result.append('"').append(escape(values.get(index))).append('"');
        }
        return result.append(']').toString();
    }

    private static List<String> splitCsv(String value) {
        List<String> result = new ArrayList<>();
        for (String piece : value.split(",")) if (!piece.isBlank()) result.add(piece.trim());
        return result;
    }

    private static int firstVariantTable(String source) {
        Matcher matcher = Pattern.compile("(?m)^\\h*\\[\\[variants]]\\h*$").matcher(source);
        return matcher.find() ? matcher.start() : -1;
    }

    private static int firstEditableTable(String source) {
        Matcher matcher = Pattern.compile("(?m)^\\h*\\[\\[(?:variables|factions|commissioners|variants)]]\\h*$").matcher(source);
        return matcher.find() ? matcher.start() : -1;
    }

    private static List<CommentedConfig> configTables(CommentedConfig config, String key) {
        Object raw = config.get(key);
        if (!(raw instanceof List<?> list)) return List.of();
        List<CommentedConfig> result = new ArrayList<>();
        for (Object entry : list) {
            if (entry instanceof CommentedConfig commented) result.add(commented);
            else if (entry instanceof Config nested) result.add(CommentedConfig.copy(nested));
        }
        return result;
    }

    private static List<String> stringList(CommentedConfig config, String key, List<String> fallback) {
        Object raw = config.get(key);
        if (!(raw instanceof List<?> list)) return fallback;
        List<String> result = new ArrayList<>();
        for (Object value : list) if (value instanceof String text) result.add(text);
        return result;
    }

    private static String scalar(CommentedConfig config, String key, String fallback) {
        Object value = config.get(key);
        return value == null ? fallback : value.toString();
    }

    private static int boundedInt(String value, int minimum, int maximum, String label) {
        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed >= minimum && parsed <= maximum) return parsed;
        } catch (RuntimeException ignored) {}
        throw failure(text("message.create_aerofreight.validation.label_integer", "%s必须是 %s 到 %s 的整数", label, minimum, maximum));
    }

    private static double positiveDouble(String value, String label) {
        try {
            double parsed = Double.parseDouble(value.trim());
            if (Double.isFinite(parsed) && parsed > 0.0D) return parsed;
        } catch (RuntimeException ignored) {}
        throw failure(text("message.create_aerofreight.validation.label_positive", "%s必须是大于 0 的数字", label));
    }

    private static String replaceString(String source, String key, String value) {
        Pattern pattern = Pattern.compile("(?m)^(\\h*" + Pattern.quote(key) + "\\h*=\\h*)\"(?:\\\\.|[^\"\\\\])*\"\\h*$");
        Matcher matcher = pattern.matcher(source);
        String line = key + " = \"" + escape(value) + "\"";
        if (!matcher.find()) return line + "\n" + source;
        return source.substring(0, matcher.start()) + matcher.group(1) + "\"" + escape(value) + "\"" + source.substring(matcher.end());
    }

    private static CommentedConfig parse(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return new TomlParser().parse(reader);
        }
    }

    private static Map<String, String> splitIndexEntry(String raw) {
        Map<String, String> values = new LinkedHashMap<>();
        for (String piece : raw.split("\\|", -1)) {
            int equals = piece.indexOf('=');
            if (equals <= 0) throw failure(text("message.create_aerofreight.validation.introduction_fragment", "订单介绍索引片段格式应为 key=value：%s", piece));
            values.put(piece.substring(0, equals).trim().toLowerCase(Locale.ROOT), piece.substring(equals + 1).trim());
        }
        return values;
    }

    private static String string(CommentedConfig config, String key, String fallback) {
        Object value = config.get(key);
        return value instanceof String text ? text : fallback;
    }

    private static String required(Map<String, String> values, String key, String label) {
        String value = values.get(key);
        if (value == null || value.isBlank()) throw failure(text("message.create_aerofreight.validation.label_nonempty", "%s不能为空", label));
        return value.trim();
    }

    private static void validateColor(String value, String label) {
        if (value == null || !value.matches("#[0-9A-Fa-f]{6}")) throw failure(text("message.create_aerofreight.validation.label_color", "%s必须使用 #RRGGBB 格式", label));
    }

    private static boolean validLayoutId(String value) {
        if (value == null || value.isBlank() || value.length() > 64) return false;
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return ResourceLocation.tryParse(normalized.contains(":")
                ? normalized : "create_aerofreight:" + normalized) != null;
    }

    private static String match(String value) { return value == null || value.isBlank() ? "*" : value.trim(); }
    private static boolean safeFile(String value) {
        return value.toLowerCase(Locale.ROOT).endsWith(".toml") && SAFE_ID.matcher(value.substring(0, value.length() - 5)).matches();
    }
    private static String escape(String value) { return value.replace("\\", "\\\\").replace("\"", "\\\""); }
    private static String usefulMessage(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) current = current.getCause();
        String message = detail(current);
        return message == null || message.isBlank() ? current.getClass().getSimpleName() : message;
    }

    public record EditorSnapshot(List<String> templates, List<String> variants, List<String> variables,
                                 List<String> commissioners, List<String> factions) {}
    public record Prepared(Map<Path, String> files) {}
}
