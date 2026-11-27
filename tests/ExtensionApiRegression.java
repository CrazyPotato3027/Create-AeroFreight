// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/ExtensionApiRegression.java .
/** 验证外部兼容模组只通过公共 API 注册奖励与站点资源。 */
public final class ExtensionApiRegression {
    private static final String PACKAGE_PATH = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String api = read(root, "api/CreateAeroFreightApi.java");
        String pool = read(root, "api/reward/RewardPoolSource.java");
        String customizer = read(root, "api/reward/RewardStackCustomizer.java");
        String cargoSpecification = read(root, "api/cargo/CargoSpecification.java");
        String cargoCatalog = read(root, "application/cargo/DefaultCargoSpecificationCatalog.java");
        String cargoServices = read(root, "bootstrap/CargoServices.java");
        String variant = read(root, "api/station/StationStructureVariant.java");
        String poolRegistry = read(root, "application/reward/DefaultRewardPoolRegistry.java");
        String stackFactory = read(root, "infrastructure/minecraft/DefaultRewardStackFactory.java");
        String template = read(root, "infrastructure/minecraft/TemplateFreightStationVariant.java");

        require(api.contains("public static final int VERSION = 14")
                        && api.contains("registerRewardPoolSource(RewardPoolSource source)")
                        && api.contains("registerRewardStackCustomizer(RewardStackCustomizer customizer)")
                        && api.contains("registerCargoSpecification(CargoSpecification specification)")
                        && api.contains("List<CargoSpecification> cargoSpecifications()")
                        && api.contains("registerModifier(ModifierDefinition definition")
                        && api.contains("List<ModifierDefinition> modifierDefinitions()")
                        && api.contains("registerStationStructure(StationStructureVariant variant)")
                        && api.contains("registerStationTemplate(ResourceLocation variantId"),
                "public API must expose versioned reward and station registration methods");
        require(api.contains("RewardServices.pools().register")
                        && api.contains("RewardServices.stacks().register")
                        && api.contains("CargoServices.specifications().register")
                        && api.contains("ModifierCatalog.register")
                        && api.contains("StationServices.structures().register"),
                "public API must delegate registration to the composition roots");
        require(cargoSpecification.contains("Supplier<? extends Block> coreBlock")
                        && cargoSpecification.contains("Supplier<? extends Block> shellBlock")
                        && cargoSpecification.contains("boolean randomOrderEligible")
                        && cargoSpecification.contains("List.copyOf")
                        && cargoCatalog.contains("重复的货物规格 ID")
                        && cargoCatalog.contains("重复的货物规格尺寸")
                        && cargoServices.contains("CARGO_SHELL_SMALL::get")
                        && cargoServices.contains("CARGO_CONTAINER_YELLOW::get"),
                "cargo specifications must be lazy, validated and composed from the four built-in sizes");
        require(pool.contains("package cn.blockforge.generated.createareofreight.api.reward")
                        && customizer.contains("package cn.blockforge.generated.createareofreight.api.reward")
                        && variant.contains("package cn.blockforge.generated.createareofreight.api.station"),
                "extension contracts must live under the stable API namespace");
        require(poolRegistry.contains("ResourceLocation.parse(sourceId)")
                        && stackFactory.contains("ResourceLocation.parse(customizerId)"),
                "external source and customizer IDs must be validated during registration");
        require(template.contains("this(EmbeddedFreightStationVariant.ID, DEFAULT_TEMPLATE_ID, 1)")
                        && template.contains("this.variantId = Objects.requireNonNull")
                        && template.contains("this.templateId = Objects.requireNonNull")
                        && template.contains("selectionWeight <= 0"),
                "template adapter must retain the default variant and validate external registrations");

        System.out.println("兼容扩展 API 回归通过：货物规格、奖励来源、物品定制和站点模板均可注册。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(PACKAGE_PATH + relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
