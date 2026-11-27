// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.config;

import cn.blockforge.generated.createareofreight.AnimalOrderConfig;
import cn.blockforge.generated.createareofreight.BuiltinFreightNames;
import cn.blockforge.generated.createareofreight.OrderIntroduction;
import cn.blockforge.generated.createareofreight.BuiltinIntroductionEnglish;
import cn.blockforge.generated.createareofreight.BuiltinIntroductionTranslation;
import cn.blockforge.generated.createareofreight.api.CreateAeroFreightApi;
import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import cn.blockforge.generated.createareofreight.api.order.OrderIntroductionVariableContext;
import cn.blockforge.generated.createareofreight.client.ui.DefaultFreightDisplay;
import cn.blockforge.generated.createareofreight.compat.kubejs.RegisterOrderIntroductionVariablesKubeEvent;
import com.electronwill.nightconfig.toml.TomlParser;
import com.google.gson.JsonParser;
import dev.latvian.mods.rhino.ContextFactory;
import dev.latvian.mods.rhino.ScriptableObject;
import io.netty.buffer.Unpooled;
import net.minecraft.locale.Language;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.nio.file.Files;
import java.nio.file.Path;
import java.lang.reflect.Method;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/** Execute default generation, resource-pack translations, edited-config safety and legacy wire/NBT reads. */
public final class BuiltinLocalizationRegression {
    private static void checkAnimalIntroductions(Map<String, String> en, Map<String, String> zh) {
        var texts = new HashSet<String>();
        var people = new HashSet<String>();
        var random = new java.util.Random(278);
        for (boolean express : new boolean[]{false, true}) {
            var order = new OrderIntroductionVariableContext("AFR-TEST", "stock", OrderTemplateSource.ANIMAL,
                    express ? "express" : "normal", express, "畜产", "", 1, 2, 1, 1, 800, "default", 100, 30, 0L,
                    true, true, true, ResourceLocation.parse("minecraft:overworld"), BlockPos.ZERO, new BlockPos(800, 64, 0), "野外配送站");
            for (int i = 0; i < 100; i++) {
                var snapshot = OrderIntroductionConfig.resolve(order, random.nextLong(), "", "");
                require(snapshot.templateId().equals("animal_transport"), "new animal orders must use the animal waybill by default");
                require(snapshot.commissionerName().equals("史蒂夫") && snapshot.avatar().equals("steve")
                                && snapshot.title().equals("委托纸条 AFR-TEST") && snapshot.signature().equals("——史蒂夫")
                                && translated(snapshot, en).commissionerName().equals("Steve"),
                        "animal notes must use the fixed Steve avatar, title and signature in both languages");
                require(translated(snapshot, zh).body().equals(snapshot.body()) && !hasHan(translated(snapshot, en).body())
                                && !translated(snapshot, en).body().contains("${"),
                        "the animal template must preserve the source and localize its body and placeholders");
                texts.add(Integer.toString(snapshot.builtinTranslation().variant()));
                people.add(snapshot.commissionerId());
            }
        }
        require(texts.size() == 4 && people.equals(java.util.Set.of("steve")), "the animal template must draw four texts with Steve as sole commissioner");
        var livestockCrates = OrderIntroductionConfig.resolve("PFR-TEST", "normal", "畜产", "", 1, 1, 1, 800, "野外配送站", 33L);
        require(!livestockCrates.templateId().equals("animal_transport"), "ordinary livestock freight must not receive the animal waybill");
    }

    private static void checkAnimalDefaultMigration(Path root, Method defaults, Map<String, String> en, Map<String, String> zh) throws Exception {
        Path legacyRoot = Files.createDirectory(root.resolve("legacy-animal-defaults"));
        defaults.invoke(null, legacyRoot);
        var legacy = OrderIntroductionConfig.class.getDeclaredField("LEGACY_ANIMAL_TEMPLATE");
        legacy.setAccessible(true);
        Object legacyTemplate = legacy.get(null);
        var content = OrderIntroductionConfig.class.getDeclaredMethod("compactDefaultContentFile", legacy.getType(), int.class);
        var factions = OrderIntroductionConfig.class.getDeclaredMethod("defaultFactionFile", legacy.getType());
        content.setAccessible(true);
        factions.setAccessible(true);
        Path folder = legacyRoot.resolve("animal_transport");
        Path contacts = folder.resolve("factions.toml");
        String updatedContacts = Files.readString(contacts);
        String legacyContacts = (String) factions.invoke(null, legacyTemplate);
        Files.writeString(contacts, legacyContacts);
        for (int variant = 1; variant <= 4; variant++) {
            Files.writeString(folder.resolve("contents/variant_" + variant + ".toml"), (String) content.invoke(null, legacyTemplate, variant));
        }
        reload(legacyRoot);
        var oldOrder = OrderIntroductionConfig.resolve("AFR-OLD", "normal", "畜产", "", 1, 2, 1, 500, "野外配送站", 5L,
                "animal_transport", "variant_1");
        require(!oldOrder.builtinTranslation().isEmpty() && translated(oldOrder, zh).body().equals(oldOrder.body())
                        && translated(oldOrder, en).body().startsWith("Receiving station"),
                "old animal snapshots must keep their original text and translations");

        Path first = folder.resolve("contents/variant_1.toml");
        String original = Files.readString(first);
        String custom = original + "\n# Local customization\n";
        Files.writeString(first, custom);
        defaults.invoke(null, legacyRoot);
        require(Files.readString(first).equals(custom) && Files.readString(contacts).equals(legacyContacts),
                "upgrading the default contacts must leave edited texts and their legacy commissioner references intact");
        Files.writeString(first, original);
        defaults.invoke(null, legacyRoot);
        require(Files.readString(contacts).equals(updatedContacts), "untouched old defaults must upgrade their commissioner");
        reload(legacyRoot);
        checkAnimalIntroductions(en, zh);
        require(translated(OrderIntroduction.load(oldOrder.save()), en).body().startsWith("Receiving station"),
                "an old order loaded after migration must still use its own English text");
    }

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("aerofreight-builtin-localization-").toAbsolutePath().normalize();
        Path project = Path.of(args[0]);
        Map<String, String> en = language(project, "en_us"), zh = language(project, "zh_cn");
        try {
            checkAnimalTemplateDocumentation(project);
            var defaults = OrderIntroductionConfig.class.getDeclaredMethod("prepareDefaults", Path.class);
            defaults.setAccessible(true);
            defaults.invoke(null, root);
            checkAnimalDefaultMigration(root, defaults, en, zh);
            Path index = root.resolve("templates.toml");
            String correctedIndex = Files.readString(index);
            require(correctedIndex.contains("/create_aerofreight reload_config"), "new config comments must use the corrected command");
            Path previous = Files.createDirectory(root.resolve("previous-index"));
            Path previousIndex = previous.resolve("templates.toml");
            String previousText = correctedIndex.replaceAll("(?m)^.*template=animal_transport[^\\r\\n]*\\R", "") + "\n# Preserve this comment\n";
            Files.writeString(previousIndex, previousText);
            defaults.invoke(null, previous);
            String migrated = Files.readString(previousIndex);
            require(migrated.contains("orderTypes=animal")
                            && migrated.replaceAll("(?m)^.*template=animal_transport[^\\r\\n]*\\R", "").equals(previousText),
                    "registering the animal waybill must preserve every existing line of the administrator's index");
            String oldIndex = correctedIndex.replace("/create_aerofreight reload_config", "/create_aerofreight reload_config");
            Files.writeString(index, oldIndex);
            defaults.invoke(null, root);
            require(Files.readString(index).equals(correctedIndex), "untouched old index comments must upgrade safely");
            String customizedIndex = oldIndex + "\n# Administrator customization\n";
            Files.writeString(index, customizedIndex);
            defaults.invoke(null, root);
            require(Files.readString(index).equals(customizedIndex), "correcting command comments must not overwrite custom configuration");
            Files.writeString(index, correctedIndex);
            var generatedFileMatches = OrderIntroductionConfig.class.getDeclaredMethod("fileEqualsAny", Path.class, String[].class);
            generatedFileMatches.setAccessible(true);
            Files.writeString(index, oldIndex);
            require((boolean) generatedFileMatches.invoke(null, index, new String[]{correctedIndex}),
                    "historical generated-file recognition must accept the old command comment");
            Files.writeString(index, correctedIndex);
            reload(root);
            checkAnimalIntroductions(en, zh);
            String[] templates = {"client_profile", "freight_telegram", "faction_contract", "travel_journal", "mission_briefing"};
            String[] cargos = {"农产", "畜产", "矿物", "建材", "下界", "末地", "机械", "熟食", "酒水", "稀有"};
            int[][] sizes = {{1, 1, 1}, {2, 2, 3}, {3, 3, 5}, {3, 3, 11}};
            int[] distances = {1000, 3000, 8000};
            var people = new HashSet<String>();
            var seeds = new java.util.Random(5286);
            int cases = 0;
            OrderIntroduction frozen = null;
            for (String template : templates) for (int variant = 1; variant <= 4; variant++)
                for (String cargo : cargos) for (int[] size : sizes) for (String type : new String[]{"normal", "express"}) {
                    OrderIntroduction snapshot = OrderIntroductionConfig.resolve("LOC-" + cases, type, cargo, "custom.nbt",
                            size[0], size[1], size[2], distances[cases % 3], "野外配送站", seeds.nextLong(), template, "variant_" + variant);
                    require(!snapshot.builtinTranslation().isEmpty() && snapshot.builtinEnglish().isEmpty(),
                            "every unchanged default must have a client recipe instead of server-generated English: " + template);
                    OrderIntroduction english = translated(snapshot, en);
                    OrderIntroduction chinese = translated(snapshot, zh);
                    require(chinese.body().equals(snapshot.body()) && chinese.title().equals(snapshot.title())
                                    && chinese.signature().equals(snapshot.signature()),
                            "Chinese language resources must reproduce the original defaults exactly");
                    for (String text : new String[]{english.templateDisplayName(), english.title(), english.body(),
                            english.commissionerName(), english.factionName(), english.signature()}) {
                        require(!text.contains("${") && !hasHan(text), "all default variables and names must be translated: " + text);
                    }
                    require(snapshot.body().contains("货") || hasHan(snapshot.body()), "original Chinese text must stay frozen");
                    require(english.commissionerId().equals(snapshot.commissionerId())
                                    && english.factionId().equals(snapshot.factionId()) && english.avatar().equals(snapshot.avatar())
                                    && english.layout().equals(snapshot.layout()), "display language must not change identities or appearance");
                    require(OrderIntroduction.load(snapshot.save()).equals(snapshot), "original text and recipe must survive saving and loading");
                    checkWire(snapshot);
                    if (template.equals("faction_contract")) require(english.body().endsWith(
                            "reserves the right to hold the carrier liable for any loss, shortage or damage to the cargo."),
                            "every contract must retain its liability clause");
                    people.add(snapshot.commissionerId());
                    frozen = snapshot;
                    cases++;
                }
            require(cases == 1600 && people.size() == 20, "exercise all templates, texts, cargo types, sizes and commissioners: cases=" + cases + ", people=" + people.size());
            require(BuiltinFreightNames.english("农产").equals("Produce")
                    && BuiltinFreightNames.english("Custom cargo").equals("Custom cargo"), "custom names must remain literal");

            var announcement = frozen.withDestinationStationAnnouncement("玩家配送站", "玩家自定义公告");
            require(translated(announcement, en).destinationStationAnnouncement().equals("玩家自定义公告")
                    && !announcement.builtinTranslation().isEmpty(), "player announcements must stay literal without losing the recipe");
            require(translated(frozen.withTemplateDisplayName("管理员名称"), en).templateDisplayName().equals("管理员名称"),
                    "an explicit template rename must disable default translation");

            checkResourcePacks(resolve("travel_journal", 1), en, zh);
            var modifiedTag = frozen.save();
            modifiedTag.putString("Body", "服务器修改后的订单正文");
            var modifiedSnapshot = OrderIntroduction.load(modifiedTag);
            require(translated(modifiedSnapshot, en) == modifiedSnapshot,
                    "stale metadata must not translate a changed snapshot with the same default ID");

            var legacyTag = frozen.save();
            legacyTag.remove("BuiltinEnglish");
            legacyTag.remove("BuiltinTranslation");
            legacyTag.putInt("Schema", 3);
            var legacy = OrderIntroduction.load(legacyTag);
            require(legacy.builtinTranslation().isEmpty() && translated(legacy, en) == legacy && legacy.body().equals(frozen.body()),
                    "old orders must keep their saved text rather than guessing a translation");
            checkWire(legacy);
            var oldEnglish = translated(frozen, en);
            legacyTag.putInt("Schema", 4);
            legacyTag.put("BuiltinEnglish", new BuiltinIntroductionEnglish(oldEnglish.templateDisplayName(), oldEnglish.title(),
                    oldEnglish.body(), oldEnglish.commissionerName(), oldEnglish.factionName(), oldEnglish.signature()).save());
            var schema4 = OrderIntroduction.load(legacyTag);
            require(schema4.builtinTranslation().isEmpty() && schema4.englishView().body().equals(oldEnglish.body()),
                    "schema-4 orders must retain their existing English snapshot without inventing a recipe");
            checkWire(schema4);

            Path body = root.resolve("travel_journal/contents/variant_1.toml");
            String originalBody = Files.readString(body);
            Files.writeString(body, originalBody.replace("嗨，接班的朋友", "管理员改写的留言"));
            reload(root);
            var custom = resolve("travel_journal", 1);
            require(custom.builtinTranslation().isEmpty() && translated(custom, en) == custom && custom.body().contains("管理员改写的留言"),
                    "editing a default body must disable automatic default translation");
            Files.writeString(body, originalBody);
            Path variables = root.resolve("travel_journal/variables.toml");
            String originalVariables = Files.readString(variables);
            Files.writeString(variables, originalVariables.replace("一些${cargo_type}货物", "管理员特别指定的${cargo_type}"));
            reload(root);
            require(resolve("travel_journal", 1).builtinTranslation().isEmpty(), "edited variables must not be replaced with defaults");
            Files.writeString(variables, originalVariables);
            Path faction = root.resolve("travel_journal/factions.toml");
            String originalFaction = Files.readString(faction);
            Files.writeString(faction, originalFaction.replace("远航者互助会", "管理员派系"));
            reload(root);
            require(resolve("travel_journal", 1).builtinTranslation().isEmpty(), "edited faction names must remain untouched");
            Files.writeString(faction, originalFaction);
            for (String name : new String[]{"艾洛", "闻溪", "夏帆", "陆遥"})
                originalFaction = originalFaction.replace(name, "管理员" + name);
            Files.writeString(faction, originalFaction);
            reload(root);
            require(resolve("travel_journal", 1).builtinTranslation().isEmpty(), "same-ID commissioners with edited names must remain literal");
            // Restore the generated configuration before checking each other text field independently.
            Files.writeString(faction, originalFaction.replace("管理员", ""));
            checkEditedField(root, body, "写给下一位远航者", "管理员自定义标题");
            checkEditedField(root, body, "祝顺风，", "管理员签名：");
            checkEditedField(root, root.resolve("travel_journal/template.toml"), "航路手记", "管理员样板名");
            checkCustomVariables(root, body, variables, en);
            require(OrderIntroduction.load(frozen.save()).equals(frozen), "config hot reload must not rewrite an existing snapshot");
            System.out.println("Order introductions passed: 1600 defaults, translations, Java and KubeJS variables, and schema 3/4/5 round trips.");
        } finally {
            // Only remove the exact temporary directory allocated by this test.
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    require(path.toAbsolutePath().normalize().startsWith(root), "test cleanup must stay inside its temporary directory");
                    Files.delete(path);
                }
            }
        }
    }

    private static void checkAnimalTemplateDocumentation(Path project) throws Exception {
        String docs = Files.readString(project.resolve("docs/public-api-and-kubejs.md"));
        for (String heading : new String[]{"#### Animal order templates", "#### 生物订单模板"}) {
            int start = docs.indexOf(heading);
            require(start >= 0, "the public API documentation must cover animal templates in both languages");
            int code = docs.indexOf("```toml", start) + "```toml".length();
            String example = docs.substring(code, docs.indexOf("```", code)).strip();
            var config = new TomlParser().parse(example);
            List<String> animals = config.get("animals"), orders = config.get("orders");
            AnimalOrderConfig.validate(animals, orders);
            var sheep = AnimalOrderConfig.parseSpecies(animals.getFirst());
            var template = AnimalOrderConfig.parseTemplate(orders.getFirst());
            require(template.species().equals(List.of(sheep.id())) && template.adultOnly()
                            && template.quantity() == 2 && sheep.maxQuantity() == 3,
                    "both documented templates must request two adult sheep within the configured limit");
        }
    }

    private static void checkEditedField(Path root, Path file, String originalText, String replacement) throws Exception {
        String original = Files.readString(file);
        require(original.contains(originalText), "mutation must change the selected field");
        try {
            Files.writeString(file, original.replace(originalText, replacement));
            reload(root);
            require(resolve("travel_journal", 1).builtinTranslation().isEmpty(), "edited text must disable the recipe: " + originalText);
        } finally { Files.writeString(file, original); reload(root); }
    }

    private static void checkCustomVariables(Path root, Path content, Path variables, Map<String, String> english)
            throws Exception {
        var calls = new AtomicInteger();
        var javaId = ResourceLocation.parse("aerotest:java");
        CreateAeroFreightApi.registerOrderIntroductionVariable(javaId, order -> {
            calls.incrementAndGet();
            return order.distanceBlocks() + " / ${distance}";
        });
        try {
            CreateAeroFreightApi.registerOrderIntroductionVariable(javaId, order -> "duplicate");
            throw new AssertionError("duplicate IDs must be rejected");
        } catch (IllegalArgumentException expected) {
            require(expected.getMessage().contains(javaId.toString()), "duplicate variable diagnostics must name the ID");
        }
        CreateAeroFreightApi.registerOrderIntroductionVariable(ResourceLocation.parse("aerotest:failed"), order -> {
            throw new IllegalStateException("intentional failing provider");
        });
        var literalCalls = new AtomicInteger();
        CreateAeroFreightApi.registerOrderIntroductionVariable(ResourceLocation.parse("aerotest:literal"), order -> {
            literalCalls.incrementAndGet();
            return "must not run";
        });

        var rhino = new ContextFactory().enter();
        var scope = rhino.initStandardObjects();
        ScriptableObject.putProperty(scope, "event", rhino.javaToJS(
                new RegisterOrderIntroductionVariablesKubeEvent(), scope), rhino);
        rhino.evaluateString(scope,
                "event.register('aerotest:money', order => String(order.distanceBlocks() * 2));",
                "startup_scripts/order_variables.js", 1, null);

        Files.writeString(content, """
                title = "Reward ${aerotest:money}"
                body = "${cargo_description} | ${aerotest:java} | ${destination} | ${aerotest:failed} | ${aerotest:missing}"
                signature = "${aerotest:money} / ${aerotest:java}"
                commissioners = []
                """);
        Files.writeString(variables, Files.readString(variables)
                .replace("一些${cargo_type}货物", "货物 ${aerotest:money}"));
        reload(root);
        var order = new OrderIntroductionVariableContext("TEST", "normal", OrderTemplateSource.NORMAL, "normal",
                false, "机械", "medium.nbt", 2, 2, 3, 2, 500, "机械", 120, 50, 0L,
                false, false, false, ResourceLocation.parse("minecraft:overworld"),
                BlockPos.ZERO, new BlockPos(500, 64, 0), "Harbor ${aerotest:literal}");
        var snapshot = OrderIntroductionConfig.resolve(order, 19L, "travel_journal", "variant_1");
        require(snapshot.title().equals("Reward 1000")
                        && snapshot.body().equals("货物 1000 | 500 / ${distance} | Harbor ${aerotest:literal}"
                        + " | ${aerotest:failed} | ${aerotest:missing}")
                        && snapshot.signature().equals("1000 / 500 / ${distance}")
                        && calls.get() == 1 && literalCalls.get() == 0,
                "registered variables must resolve once from order context and preserve literal data and failed tokens: "
                        + snapshot);
        require(snapshot.builtinTranslation().isEmpty() && translated(snapshot, english) == snapshot,
                "client translation must not override a custom introduction using the default template ID");
        require(OrderIntroduction.load(snapshot.save()).equals(snapshot), "custom values must survive saving");
        checkWire(snapshot);
        require(calls.get() == 1, "reading or sending a saved introduction must not rerun providers");
    }

    private static Map<String, String> language(Path project, String locale) throws Exception {
        var json = JsonParser.parseString(Files.readString(project.resolve(
                "src/main/resources/assets/create_aerofreight/lang/" + locale + ".json"))).getAsJsonObject();
        Map<String, String> result = new HashMap<>();
        json.entrySet().forEach(entry -> result.put(entry.getKey(), entry.getValue().getAsString()));
        return result;
    }

    private static OrderIntroduction translated(OrderIntroduction source, Map<String, String> language) {
        return source.builtinTranslation().display(source, language::get);
    }

    private static void checkResourcePacks(OrderIntroduction source, Map<String, String> en, Map<String, String> zh) {
        String bodyKey = BuiltinIntroductionTranslation.PREFIX + "travel_journal.body.1";
        String nestedKey = BuiltinIntroductionTranslation.PREFIX + "variable.cargo_description_medium";
        var pack = new HashMap<>(en);
        pack.put(bodyKey, "Livraison : ${cargo_description} / ${destination} / ${distance}");
        pack.put(nestedKey, "un lot de ${cargo_type}");
        require(translated(source, pack).body().contains("Livraison : un lot de Prepared Food"),
                "a third-language resource pack must translate nested variables without any Java language branch");
        Language previous = Language.getInstance();
        try {
            injectLanguage(en);
            require(DefaultFreightDisplay.introduction(source).body().equals(translated(source, en).body()), "client English view");
            injectLanguage(zh);
            require(DefaultFreightDisplay.introduction(source).body().equals(source.body()), "locale switch must invalidate cached text");
            injectLanguage(pack);
            require(DefaultFreightDisplay.introduction(source).body().equals(translated(source, pack).body()),
                    "resource reload must invalidate cached text even for the same order");
        } finally { Language.inject(previous); }
        var missing = new HashMap<>(en);
        missing.remove(bodyKey);
        var partial = translated(source, missing);
        require(partial.body().equals(source.body()) && partial.templateDisplayName().equals("Route Notes"),
                "missing text must fall back field by field to the original snapshot");
        require(translated(source, Map.of()).body().equals(source.body()), "missing language keys must not display raw keys");
        for (String broken : new String[]{"${unknown}", "x".repeat(4097)}) {
            var invalid = new HashMap<>(en); invalid.put(bodyKey, broken);
            require(translated(source, invalid).body().equals(source.body()), "bad resource text must fall back to the original");
        }
        var cyclic = new HashMap<>(en); cyclic.put(nestedKey, "${cargo_description}");
        require(translated(source, cyclic).body().equals(source.body()), "recursive resource variables must terminate safely");
        var destination = OrderIntroductionConfig.resolve("LITERAL", "normal", "熟食", "medium.nbt", 2, 2, 3,
                3000, "玩家港口${order_id}", 19, "travel_journal", "variant_1");
        require(translated(destination, en).body().contains("玩家港口${order_id}"),
                "player station names must stay literal even when they contain placeholder syntax");
    }

    private static void injectLanguage(Map<String, String> texts) {
        Language.inject(new Language() {
            @Override public String getOrDefault(String key, String fallback) { return texts.getOrDefault(key, fallback); }
            @Override public boolean has(String key) { return texts.containsKey(key); }
            @Override public boolean isDefaultRightToLeft() { return false; }
            @Override public FormattedCharSequence getVisualOrder(FormattedText text) { return FormattedCharSequence.EMPTY; }
        });
    }

    private static void reload(Path root) throws Exception {
        var loader = OrderIntroductionConfig.class.getDeclaredMethod("prepareReload", Path.class);
        loader.setAccessible(true);
        OrderIntroductionConfig.apply((OrderIntroductionConfig.Prepared) loader.invoke(null, root));
    }
    private static OrderIntroduction resolve(String template, int variant) {
        return OrderIntroductionConfig.resolve("CUSTOM", "normal", "熟食", "medium.nbt", 2, 2, 3,
                3000, "野外配送站", 19, template, "variant_" + variant);
    }
    private static void checkWire(OrderIntroduction introduction) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            introduction.write(buffer);
            buffer.writeInt(0x1234ABCD);
            require(OrderIntroduction.read(buffer).equals(introduction) && buffer.readInt() == 0x1234ABCD && !buffer.isReadable(),
                    "schema-dependent wire reads must consume exactly one introduction");
        } finally { buffer.release(); }
    }
    private static boolean hasHan(String text) {
        return text.codePoints().anyMatch(point -> Character.UnicodeScript.of(point) == Character.UnicodeScript.HAN);
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
