// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/CargoSpecificationBoundaryRegression.java .
/** 验证订单、生成器和货柜识别统一依赖可注册货物规格目录。 */
public final class CargoSpecificationBoundaryRegression {
    private static final String ROOT = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String generated = read(root, "GeneratedMod.java");
        String orders = read(root, "FreightOrdersConfig.java");
        String orderParser = read(root, "application/order/OrderTemplateParser.java");
        String cargoResolver = read(root, "application/order/CargoTemplateResolver.java");
        String playerStations = read(root, "PlayerStationData.java");
        String stationData = read(root, "StationWorldData.java");
        String orderFactory = read(root, "FreightOrderFactory.java");
        String playerStationBlock = read(root, "block/PlayerDispatchStationBlock.java");
        String station = read(root, "block/DispatchStationBlock.java");
        String generator = read(root, "block/CargoGenerator.java");
        String assembly = read(root, "block/CargoAssembly.java");
        String cargoServices = read(root, "bootstrap/CargoServices.java");
        String catalog = read(root, "application/cargo/DefaultCargoSpecificationCatalog.java");
        String physicalCargo = read(root, "application/cargo/PhysicalCargoService.java");
        String cargoTemplates = read(root, "infrastructure/minecraft/CargoTemplateService.java");
        String rewards = read(root, "FreightRewards.java");

        require(generated.contains("CargoServices.specifications().resolveOrLegacy")
                        && !generated.contains("if (width == 3 && height == 3 && length == 11) return CARGO_SHELL_YELLOW"),
                "legacy cargo helpers must delegate to the specification catalog");
        require(cargoResolver.contains("randomOrderSpecifications()")
                        && !orders.contains("int size = random.nextInt(3)"),
                "random order sizes must come from registered eligible specifications");
        require(orders.contains("record CargoTemplateCandidate")
                        && orders.contains("templates=文件@权重,文件@权重")
                        && orders.contains("CargoTemplateResolver.resolve(this, random, fallback)")
                        && orders.contains("OrderTemplateParser.parse(text)")
                        && cargoResolver.contains("WeightedSelector.select(")
                        && cargoResolver.contains("return selected == null ? null : resolved(selected)")
                        && cargoResolver.contains("new FreightOrdersConfig.ResolvedCargoTemplate(candidate.file()")
                        && orderParser.contains("parseCargoTemplates(cargoTemplatePool)"),
                "order templates must support validated weighted NBT candidates and resolve one stable file with its dimensions");
        require(playerStations.contains("ResolvedCargoTemplate cargo = template.resolveCargoTemplate")
                        && playerStations.contains("OrderTemplateSource.NORMAL, cargo.file()")
                        && stationData.contains("String selectedCargoTemplate")
                        && orderFactory.replaceAll("\\s+", " ").contains("cargoType, selectedCargoTemplate, normalizedWidth")
                        && orderFactory.contains("false, selectedCargoTemplate"),
                "player and wild orders must lock one selected NBT before introduction, placement and persistence");
        require(playerStations.contains("CargoServices.specifications().specifications()")
                        && !playerStations.contains("int[][] sizes = {{1, 1, 1}"),
                "player station size selection must enumerate the catalog");
        require(catalog.contains("public boolean recognizes(Block block)")
                        && physicalCargo.contains("GeneratedModOrderId")
                        && !station.contains("matchesCargo(")
                        && !station.contains("findCargo("),
                "cargo specifications must remain extensible while runtime discovery only accepts indexed Sable cargo");
        require(generator.contains("CargoServices.specifications().specifications()")
                        && assembly.contains("CargoTemplateService.load(cargoTemplate, width, height, length")
                        && cargoTemplates.contains("defaultTemplate(int width, int height, int length)")
                        && cargoTemplates.contains("docking.nbt"),
                "debug generation must resolve catalog metadata and assembly must resolve an external NBT layout");
        require(!cargoTemplates.contains("occupied().contains(net.minecraft.core.BlockPos.ZERO)")
                        && assembly.contains("BlockPos assemblyAnchor = blocks.stream()")
                        && assembly.contains("assembleBlocks(serverLevel, assemblyAnchor, blocks, bounds)"),
                "external cargo templates must select an occupied assembly anchor instead of requiring local 0,0,0");
        require(playerStations.contains("CargoAssembly.canPlace(level, origin")
                        && assembly.contains("hasValidTemplate(ServerLevel level")
                        && playerStationBlock.contains("CargoAssembly.hasValidTemplate(level")
                        && playerStationBlock.contains("message.create_aerofreight.cargo_template_invalid")
                        && station.contains("CargoAssembly.hasValidTemplate(level"),
                "player platforms must validate custom cargo templates independently from platform capacity");
        require(cargoServices.contains("CARGO_CONTAINER_YELLOW::get), 20, 4)")
                        && rewards.contains("specification.rewardUnitScale()")
                        && rewards.contains("specification.specialtyDrawCount()"),
                "the 3x3x11 specification must use reward scale 20 and draw four specialties");

        System.out.println("货物规格目录回归通过：生成、订单、平台与结构识别已统一使用注册目录。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(ROOT + relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
