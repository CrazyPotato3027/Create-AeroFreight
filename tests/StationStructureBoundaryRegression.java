// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/StationStructureBoundaryRegression.java .
/** 验证配置目录 NBT 的选择、持久化和放置边界，同时保留旧扩展 API。 */
public final class StationStructureBoundaryRegression {
    private static final String PACKAGE_PATH = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String contract = read(root, "api/station/StationStructureVariant.java");
        String catalogContract = read(root, "application/station/structure/StationStructureCatalog.java");
        String catalog = read(root, "application/station/structure/DefaultStationStructureCatalog.java");
        String services = read(root, "bootstrap/StationServices.java");
        String embedded = read(root, "infrastructure/minecraft/EmbeddedFreightStationVariant.java");
        String template = read(root, "infrastructure/minecraft/TemplateFreightStationVariant.java");
        String defaultStructure = read(root, "FreightStationDefaultStructure.java");
        String compatStructure = read(root, "FreightStationStructure.java");
        String defaultPiece = read(root, "FreightStationDefaultPiece.java");
        String compatPiece = read(root, "FreightStationPiece.java");
        String generated = read(root, "GeneratedMod.java");
        String configured = read(root, "WildStationStructureConfig.java");
        String external = read(root, "infrastructure/minecraft/WildStationTemplateService.java");
        String directories = read(root, "infrastructure/config/TemplateDirectories.java");
        String dispatch = read(root, "block/DispatchStationBlock.java");
        String wildPlatformCache = read(root, "block/WildStationPlatformCache.java");
        String orderConfig = read(root, "FreightOrdersConfig.java");
        String orderParser = read(root, "application/order/OrderTemplateParser.java");
        String stationData = read(root, "StationWorldData.java");
        String nbtReader = read(root, "infrastructure/minecraft/ExternalNbtTemplate.java");

        require(contract.contains("interface StationStructureVariant")
                        && contract.contains("ResourceLocation id()")
                        && contract.contains("int selectionWeight()")
                        && contract.contains("void place("),
                "station layouts must use an explicit variant contract");
        require(catalogContract.contains("void register(StationStructureVariant variant)")
                        && catalogContract.contains("resolveOrDefault(ResourceLocation id)")
                        && catalogContract.contains("select(long worldSeed, BlockPos anchor)"),
                "station layout catalog must support registration, restoration and deterministic selection");
        require(catalog.contains("CopyOnWriteArrayList")
                        && catalog.contains("putIfAbsent(variant.id(), variant)")
                        && catalog.contains("worldSeed ^ anchor.asLong() ^ SELECTION_SALT")
                        && catalog.contains("Math.floorMod"),
                "default catalog must reject duplicate IDs and choose variants deterministically");

        require(services.contains("StationStructureCatalog STRUCTURES")
                        && services.contains("structures.register(new TemplateFreightStationVariant())"),
                "station composition root must register the resource-backed layout");
        require(embedded.contains("implements StationStructureVariant")
                        && embedded.contains("FreightStationLayout.place(")
                        && embedded.contains("embedded/default_freight_station"),
                "embedded adapter must remain available as a safe resource fallback");
        require(template.contains("getStructureManager().get(templateId)")
                        && template.contains("TemplateFreightStationVariant(ResourceLocation variantId")
                        && template.contains("this.selectionWeight = selectionWeight")
                        && template.contains("new EmbeddedFreightStationVariant()")
                        && template.contains("setBoundingBox(chunkBox)")
                        && template.contains("placeInWorld(level, origin, origin, settings, random, flags)"),
                "default layout must load a bounded template and retain the embedded fallback");
        require(defaultStructure.contains("GeneratedMod.stationPlan(context, chunk, true)")
                        && defaultStructure.contains("new FreightStationDefaultPiece(plan.anchor(), plan.file())")
                        && compatStructure.contains("new FreightStationPiece(plan.anchor(), plan.file())"),
                "both structure entry points must select and persist a configured NBT file");

        for (String piece : new String[]{defaultPiece, compatPiece}) {
            require(piece.contains("StationTemplate")
                            && piece.contains("tag.putString(TEMPLATE_TAG, templateFile)")
                            && piece.contains("random, true, templateFile"),
                    "structure pieces must persist and reuse their selected external template");
        }
        require(generated.contains("WildStationTemplateService.place(level, center, templateFile")
                        && generated.contains("FreightStationPlacement.prepareGround(level, center, templateFile")
                        && !generated.contains("FreightStationLayout.place("),
                "station construction must use the external NBT service rather than embedded layout code");
        require(configured.contains("minimumDistance") && configured.contains("chance")
                        && configured.contains("select(long worldSeed, ChunkPos candidateChunk)"),
                "wild station config must provide deterministic file, distance and chance selection");
        require(directories.contains("structures/wildedispatchstaions")
                        && directories.contains("cargos")
                        && !directories.contains("com.simibubi.create")
                        && external.contains("TemplateDirectories.wildStations()")
                        && external.contains("stationCores().size() != 1")
                        && !external.contains("getLastModifiedTime")
                        && !external.contains("Files.size"),
                "external templates must stay in this mod's private config directories and validate one core");
        require(external.contains("coreYAtBottom(int bottomY)")
                        && external.contains("int bottomY = layout.bottomY(core)")
                        && generated.contains("layout.coreYAtBottom(bottomY)"),
                "station terrain height must place the full NBT bottom on the selected generation baseline");
        require(nbtReader.contains("NbtIo.readCompressed") && nbtReader.contains("NbtIo.read(input")
                        && nbtReader.contains("palette") && nbtReader.contains("palettes"),
                "template reader must accept compressed or plain vanilla/Create structure-template NBT");
        require(dispatch.contains("stationPlatformGroups")
                        && dispatch.contains("WildStationPlatformCache.groups(level, core)")
                        && wildPlatformCache.contains("comparingInt((List<BlockPos> group) -> group.stream().mapToInt(BlockPos::getZ)")
                        && wildPlatformCache.contains("thenComparingInt(group -> group.stream().mapToInt(BlockPos::getX)")
                        && wildPlatformCache.contains("groups.subList(0, 8)")
                        && dispatch.contains("for (List<BlockPos> group : groups)"),
                "wild station platforms must be north-south/west-east numbered, capped at eight and used in order");
        require(dispatch.contains("if (!stationData.hasStation(stationPos))")
                        && dispatch.contains("stationData.registerStation(serverLevel, stationPos)"),
                "opening an existing station menu must not repeat the registration workflow");
        require(orderParser.contains("case \"template\", \"nbt\", \"cargotemplate\"")
                        && stationData.contains("CargoTemplate")
                        && stationData.contains("template.resolveCargoTemplate(")
                        && stationData.contains("level.random, new int[]{width, height, length}")
                        && stationData.contains("cargo.file()"),
                "order config and persisted orders must retain the selected cargo NBT filename");

        System.out.println("站点布局边界回归通过：外部 NBT 选择、持久化、放置和旧扩展 API 均有效。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(PACKAGE_PATH + relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
