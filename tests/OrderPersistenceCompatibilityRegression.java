// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

/** Locks the NBT schema, migration fallback and isolated GameTest boundary used by saved orders. */
public final class OrderPersistenceCompatibilityRegression {
    private static final String ROOT = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String schema = read(root, "infrastructure/persistence/FreightPersistenceSchema.java");
        String versions = read(root, "infrastructure/persistence/FreightDataVersions.java");
        String provenance = read(root, "infrastructure/persistence/OrderProvenanceCodec.java");
        String source = read(root, "api/event/OrderTemplateSource.java");
        String build = Files.readString(root.resolve("build.gradle"));
        String gameTests = Files.readString(root.resolve(
                "src/gameTest/java/cn/blockforge/generated/createareofreight/gametest/FreightPersistenceGameTests.java"));
        Path emptyStructure = root.resolve("src/gameTest/resources/data/create_aerofreight/structure/empty.nbt");

        require(schema.contains("SAVED_DATA_VERSION = \"DataVersion\"")
                        && schema.contains("ORDER_DATA_VERSION = \"OrderDataVersion\"")
                        && schema.contains("ORDER_TEMPLATE_ID = \"OrderTemplateId\"")
                        && schema.contains("ORDER_TEMPLATE_SOURCE = \"OrderTemplateSource\""),
                "published NBT key names must remain centralized and stable");
        require(versions.contains("CURRENT_SAVED_DATA = 2") && versions.contains("CURRENT_ORDER = 2")
                        && versions.contains("FreightPersistenceSchema.SAVED_DATA_VERSION"),
                "saved-data and order records must retain explicit version markers");
        require(provenance.contains("FreightPersistenceSchema.ORDER_TEMPLATE_ID")
                        && provenance.contains("FreightPersistenceSchema.ORDER_TEMPLATE_SOURCE")
                        && provenance.contains("modifierData == null || modifierData.isBlank()")
                        && provenance.contains("OrderTemplateSource.UNKNOWN : OrderTemplateSource.MODIFIER"),
                "provenance must use the stable schema and preserve the pre-provenance modifier fallback");
        require(source.contains("fromSerializedName") && source.contains("return UNKNOWN"),
                "unknown future or damaged source values must degrade safely");
        require(build.contains("sourceSets.gameTest")
                        && build.contains("type = 'gameTestServer'")
                        && build.contains("loadedMods = [mods.\"${mod_id}\"]")
                        && build.contains("gameTestImplementation.extendsFrom implementation")
                        && build.contains("sourceSet = sourceSets.gameTest")
                        && !build.contains("from sourceSets.gameTest"),
                "runtime compatibility tests must remain isolated from normal client/server and release JAR inputs");
        require(gameTests.contains("@GameTestHolder(\"create_aerofreight\")")
                        && gameTests.contains("provenanceRoundTrip")
                        && gameTests.contains("legacyOrdersUseSafeSourceFallback")
                        && Files.isRegularFile(emptyStructure)
                        && Files.size(emptyStructure) > 32,
                "the isolated GameTest source set must include NBT round-trip, legacy fallback and an empty fixture");
        System.out.println("订单持久化兼容回归通过：NBT 字段、版本、旧订单回退和 GameTest 隔离边界均已锁定。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(ROOT + relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
