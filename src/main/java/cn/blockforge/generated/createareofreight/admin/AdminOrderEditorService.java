// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.admin;

import cn.blockforge.generated.createareofreight.CargoPlacementConfig;

import static cn.blockforge.generated.createareofreight.LocalizedMessages.text;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.failure;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.detail;

import cn.blockforge.generated.createareofreight.AnimalOrderConfig;
import cn.blockforge.generated.createareofreight.FreightOrdersConfig;
import cn.blockforge.generated.createareofreight.RewardPoolWeightsConfig;
import cn.blockforge.generated.createareofreight.FreightRewardsConfig;
import cn.blockforge.generated.createareofreight.FreightGameplayConfig;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.AcceptedOrderLifetimeConfig;
import cn.blockforge.generated.createareofreight.OrderDestinationDistanceConfig;
import cn.blockforge.generated.createareofreight.OrderMachineConfig;
import cn.blockforge.generated.createareofreight.ModifierOrderConfig;
import cn.blockforge.generated.createareofreight.PackingMachineConfig;
import cn.blockforge.generated.createareofreight.PlayerStationLimitConfig;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementConfig;
import cn.blockforge.generated.createareofreight.SpecialFreightOrdersConfig;
import cn.blockforge.generated.createareofreight.WildStationStructureConfig;
import cn.blockforge.generated.createareofreight.bootstrap.RewardServices;
import cn.blockforge.generated.createareofreight.bootstrap.CargoServices;
import cn.blockforge.generated.createareofreight.api.reward.RewardEntry;
import cn.blockforge.generated.createareofreight.infrastructure.config.ModConfigs;
import cn.blockforge.generated.createareofreight.infrastructure.config.OrderIntroductionConfig;
import cn.blockforge.generated.createareofreight.infrastructure.config.OrderIntroductionEditorConfig;
import cn.blockforge.generated.createareofreight.infrastructure.config.RewardPoolFileConfig;
import cn.blockforge.generated.createareofreight.infrastructure.config.TemplateDirectories;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.CargoTemplateService;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.WildStationTemplateService;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 服务端管理员订单编辑器：校验草稿、备份配置、原子写入并热加载。 */
public final class AdminOrderEditorService {
    public static final int MAX_ENTRIES_PER_LIST = 512;
    public static final int MAX_ENTRY_LENGTH = 32_767;
    public static final String NORMAL_ORDERS = "normalOrders";
    public static final String ANIMAL_SPECIES = "animalSpecies";
    public static final String ANIMAL_ORDERS = "animalOrders";
    public static final String ROUTE_ORDERS = "routeOrders";
    public static final String ROUTE_SETTINGS = "routeSettings";
    public static final String SPECIAL_ORDERS = "specialOrders";
    public static final String GENERAL_REWARDS = "generalRewards";
    public static final String SPECIAL_REWARDS = "specialRewards";
    public static final String REWARD_POOL_DEFINITIONS = "rewardPoolDefinitions";
    public static final String REWARD_POOL_WEIGHTS = "rewardPoolWeights";
    public static final String PACKING_INPUTS = "packingInputs";
    public static final String WILD_STATION_STRUCTURES = "wildStationStructures";
    public static final String CARGO_PLACEMENT = "cargoPlacement";
    public static final String MODIFIER_REWARD_POOLS = "modifierRewardPools";
    public static final String INTRODUCTION_TEMPLATES = "introductionTemplates";
    public static final String INTRODUCTION_VARIANTS = "introductionVariants";
    public static final String INTRODUCTION_VARIABLES = "introductionVariables";
    public static final String INTRODUCTION_COMMISSIONERS = "introductionCommissioners";
    public static final String INTRODUCTION_FACTIONS = "introductionFactions";
    public static final String NORMAL_MIN_DISTANCE = "normalMinDistance";
    public static final String NORMAL_MAX_DISTANCE = "normalMaxDistance";
    public static final String REPEAT_DESTINATION_CHANCE = "repeatDestinationChancePercent";
    public static final String MAX_ORDER_LIFETIME = "maxAcceptedOrderLifetimeMinutes";
    public static final String NORMAL_TICKET_COST = "normalTicketCost";
    public static final String SPECIAL_TICKET_COST = "specialTicketCost";
    public static final String PACKING_TARGET_SCORE = "packingTargetScore";
    public static final String MAX_PLAYER_STATIONS = "maxPlayerDispatchStations";
    public static final String MAX_ACTIVE_ORDERS = "maxActiveOrders";
    public static final String ANNOUNCEMENT_MAX_LENGTH = "announcementMaxLength";
    public static final String ANNOUNCEMENT_FORBIDDEN_WORDS = "announcementForbiddenWords";
    public static final String LONG_HAUL_MIN_DISTANCE = "longHaulMinDistance";
    public static final String LONG_HAUL_MAX_DISTANCE = "longHaulMaxDistance";
    public static final String DEDICATED_LINE_MIN_DISTANCE = "dedicatedLineMinDistance";
    public static final String DEDICATED_LINE_MAX_DISTANCE = "dedicatedLineMaxDistance";
    public static final String MAX_COLLISION_BREAKS = "maxCollisionBreaksPerTick";
    public static final String MIN_INTEGRITY_MULTIPLIER = "minIntegrityRewardMultiplier";

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final DateTimeFormatter BACKUP_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
    private static final Path NORMAL_PATH = Path.of(ModConfigs.CONFIG_DIRECTORY, "orders",
            "create_aerofreight-normal-order-templates-common.toml");
    private static final Path SPECIAL_PATH = Path.of(ModConfigs.CONFIG_DIRECTORY, "orders",
            "create_aerofreight-special-order-templates-common.toml");
    private static final Path REWARDS_DIRECTORY = Path.of(ModConfigs.CONFIG_DIRECTORY, "rewards");
    private static final Path GAMEPLAY_PATH = Path.of(ModConfigs.CONFIG_DIRECTORY, "create_aerofreight-common.toml");
    private static final Path LIFETIME_PATH = Path.of(ModConfigs.CONFIG_DIRECTORY,
            "create_aerofreight-accepted-order-lifetime-common.toml");
    private static final Path DISTANCE_PATH = Path.of(ModConfigs.CONFIG_DIRECTORY, "orders",
            "create_aerofreight-order-destination-distance-common.toml");
    private static final Path ORDER_MACHINE_PATH = Path.of(ModConfigs.CONFIG_DIRECTORY, "machines",
            "create_aerofreight-order-machine-common.toml");
    private static final Path PACKING_MACHINE_PATH = Path.of(ModConfigs.CONFIG_DIRECTORY, "machines",
            "create_aerofreight-packing-machine-common.toml");
    private static final Path PLAYER_STATION_LIMIT_PATH = Path.of(ModConfigs.CONFIG_DIRECTORY, "stations",
            "create_aerofreight-player-station-limit-common.toml");
    private static final Path PLAYER_STATION_ANNOUNCEMENT_PATH = Path.of(ModConfigs.CONFIG_DIRECTORY, "stations",
            "create_aerofreight-player-station-announcement-common.toml");
    private static final Path WILD_STATION_STRUCTURES_PATH = Path.of(ModConfigs.CONFIG_DIRECTORY, "stations",
            "create_aerofreight-wild-station-structures-common.toml");
    private static final Path CARGO_PLACEMENT_PATH = Path.of(ModConfigs.CONFIG_DIRECTORY, "orders", CargoPlacementConfig.FILE_NAME);
    private static final Path MODIFIER_ORDER_PATH = Path.of(ModConfigs.CONFIG_DIRECTORY, "orders",
            "create_aerofreight-modifier-orders-common.toml");
    private static final Path INTRODUCTIONS_DIRECTORY = Path.of(ModConfigs.CONFIG_DIRECTORY, "orders", "introductions");

    private AdminOrderEditorService() {}

    public static Snapshot snapshot() {
        List<String> sizes = new ArrayList<>();
        sizes.add("random");
        CargoServices.specifications().specifications().stream()
                .map(specification -> specification.width() + "x" + specification.height() + "x" + specification.length())
                .distinct().forEach(sizes::add);
        List<String> pools = new ArrayList<>();
        pools.add("auto");
        pools.add("random");
        pools.addAll(FreightRewardsConfig.poolIds());
        OrderIntroductionEditorConfig.EditorSnapshot introductions =
                OrderIntroductionEditorConfig.readSnapshot(OrderIntroductionConfig.directory());
        List<String> cargoFiles = nbtFiles(TemplateDirectories.cargos());
        List<String> rewardPoolDefinitions = RewardPoolFileConfig.current().poolFiles().entrySet().stream()
                .map(entry -> AdminEditorReferenceGraph.encodePoolDefinition(entry.getKey(), entry.getValue()))
                .toList();
        return new Snapshot(copy(FreightOrdersConfig.ORDERS.get()), copy(SpecialFreightOrdersConfig.ORDERS.get()),
                RewardPoolFileConfig.current().generalRaw(), RewardPoolFileConfig.flattenedSpecialRaw(),
                rewardPoolDefinitions,
                sizes, List.of("normal", "express", "random"), pools,
                OrderDestinationDistanceConfig.normalMinDistance(), OrderDestinationDistanceConfig.configuredNormalMaxDistance(),
                FreightGameplayConfig.repeatDestinationChancePercent(), AcceptedOrderLifetimeConfig.MAX_LIFETIME_MINUTES.get(),
                OrderMachineConfig.NORMAL_TICKET_COST.get(), OrderMachineConfig.SPECIAL_TICKET_COST.get(),
                PackingMachineConfig.TARGET_SCORE.get(), copy(PackingMachineConfig.INPUT_VALUES.get()),
                copy(WildStationStructureConfig.STRUCTURES.get()), nbtFiles(TemplateDirectories.wildStations()),
                cargoFiles, cargoFileDetails(cargoFiles), PlayerStationLimitConfig.maxPlayerDispatchStations(),
                FreightGameplayConfig.maxActiveOrders(), PlayerStationAnnouncementConfig.maxLength(),
                copy(PlayerStationAnnouncementConfig.FORBIDDEN_WORDS.get()),
                copy(ModifierOrderConfig.REWARD_POOL_MODIFIERS.get()),
                RewardPoolFileConfig.current().poolFiles().values().stream().sorted(String.CASE_INSENSITIVE_ORDER).toList(),
                RewardServices.presets().ids().stream().map(ResourceLocation::toString).toList(),
                ModifierOrderConfig.longHaulMinDistance(), ModifierOrderConfig.longHaulMaxDistance(),
                ModifierOrderConfig.dedicatedLineMinDistance(), ModifierOrderConfig.dedicatedLineMaxDistance(),
                ModifierOrderConfig.maxCollisionBreaksPerTick(), ModifierOrderConfig.minIntegrityRewardMultiplier(),
                introductions.templates(), introductions.variants(), introductions.variables(),
                introductions.commissioners(), introductions.factions(),
                RewardPoolWeightsConfig.editorRows(RewardPoolWeightsConfig.POOL_WEIGHTS.get(), FreightRewardsConfig.poolIds()),
                copy(AnimalOrderConfig.ANIMALS.get()), copy(AnimalOrderConfig.ORDERS.get()), CargoPlacementConfig.configuredRows(),
                copy(FreightGameplayConfig.ROUTE_ORDERS.get()), RouteSettings.current());
    }

    private static List<String> copy(List<? extends String> source) {
        return source.stream().map(String::valueOf).toList();
    }

    private static List<String> nbtFiles(Path directory) {
        if (!Files.isDirectory(directory)) return List.of();
        try (var files = Files.list(directory)) {
            return files.filter(Files::isRegularFile)
                    .map(path -> path.getFileName().toString())
                    .filter(name -> name.toLowerCase(Locale.ROOT).endsWith(".nbt"))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();
        } catch (IOException exception) {
            LOGGER.warn("无法读取 NBT 模板目录 {}", directory, exception);
            return List.of();
        }
    }

    private static List<String> cargoFileDetails(List<String> files) {
        List<String> details = new ArrayList<>(files.size());
        for (String file : files) {
            int[] size = CargoTemplateService.configuredSize(file);
            details.add(file + "|size=" + (size == null ? "unknown" : size[0] + "x" + size[1] + "x" + size[2]));
        }
        return List.copyOf(details);
    }

    public static synchronized PublishResult publish(ServerPlayer player, CompoundTag payload) {
        if (player == null || !player.hasPermissions(2)) return PublishResult.failure(text("message.create_aerofreight.validation.admin_required", "仅管理员可以发布配置"));
        if (!(player.containerMenu instanceof AdminOrderEditorMenu editorMenu)) {
            return PublishResult.failure(text("message.create_aerofreight.validation.editor_expired", "订单编辑器会话已经失效，请重新打开界面"));
        }

        List<String> animalSpecies;
        List<String> animalOrders;
        List<String> normal;
        List<String> special;
        List<String> general;
        List<String> rewards;
        List<String> rewardPoolDefinitions;
        List<String> rewardPoolWeights;
        List<String> packingInputs;
        List<String> wildStationStructures;
        List<String> cargoPlacement;
        List<String> routeOrders;
        RouteSettings routeSettings;
        List<String> modifierRewardPools;
        List<String> introductionTemplates;
        List<String> introductionVariants;
        List<String> introductionVariables;
        List<String> introductionCommissioners;
        List<String> introductionFactions;
        int normalMinDistance;
        int normalMaxDistance;
        int repeatDestinationChance;
        long maxOrderLifetime;
        int normalTicketCost;
        int specialTicketCost;
        int packingTargetScore;
        int maxPlayerStations;
        int maxActiveOrders;
        int announcementMaxLength;
        List<String> announcementForbiddenWords;
        int longHaulMinDistance;
        int longHaulMaxDistance;
        int dedicatedLineMinDistance;
        int dedicatedLineMaxDistance;
        int maxCollisionBreaks;
        double minIntegrityMultiplier;
        try {
            animalSpecies = readList(payload, ANIMAL_SPECIES);
            animalOrders = readList(payload, ANIMAL_ORDERS);
            AnimalOrderConfig.validate(animalSpecies, animalOrders);
            routeOrders = payload.contains(ROUTE_ORDERS, Tag.TAG_LIST) ? readList(payload, ROUTE_ORDERS)
                    : copy(FreightGameplayConfig.ROUTE_ORDERS.get());
            routeSettings = payload.contains(ROUTE_SETTINGS, Tag.TAG_COMPOUND)
                    ? RouteSettings.read(payload.getCompound(ROUTE_SETTINGS)) : RouteSettings.current();
            normal = readList(payload, NORMAL_ORDERS);
            special = readList(payload, SPECIAL_ORDERS);
            general = readList(payload, GENERAL_REWARDS);
            rewards = readList(payload, SPECIAL_REWARDS);
            rewardPoolDefinitions = readList(payload, REWARD_POOL_DEFINITIONS);
            rewardPoolWeights = readList(payload, REWARD_POOL_WEIGHTS);
            packingInputs = readList(payload, PACKING_INPUTS);
            wildStationStructures = readList(payload, WILD_STATION_STRUCTURES);
            cargoPlacement = readList(payload, CARGO_PLACEMENT).stream()
                    .filter(row -> !CargoPlacementConfig.isLegacyModifierRow(row)).toList();
            modifierRewardPools = readList(payload, MODIFIER_REWARD_POOLS);
            introductionTemplates = readList(payload, INTRODUCTION_TEMPLATES);
            introductionVariants = readList(payload, INTRODUCTION_VARIANTS);
            introductionVariables = readList(payload, INTRODUCTION_VARIABLES);
            introductionCommissioners = readList(payload, INTRODUCTION_COMMISSIONERS);
            introductionFactions = readList(payload, INTRODUCTION_FACTIONS);
            normalMinDistance = payload.getInt(NORMAL_MIN_DISTANCE);
            normalMaxDistance = payload.getInt(NORMAL_MAX_DISTANCE);
            repeatDestinationChance = payload.getInt(REPEAT_DESTINATION_CHANCE);
            maxOrderLifetime = payload.getLong(MAX_ORDER_LIFETIME);
            normalTicketCost = payload.getInt(NORMAL_TICKET_COST);
            specialTicketCost = payload.getInt(SPECIAL_TICKET_COST);
            packingTargetScore = payload.getInt(PACKING_TARGET_SCORE);
            maxPlayerStations = payload.getInt(MAX_PLAYER_STATIONS);
            maxActiveOrders = payload.getInt(MAX_ACTIVE_ORDERS);
            announcementMaxLength = payload.getInt(ANNOUNCEMENT_MAX_LENGTH);
            announcementForbiddenWords = readList(payload, ANNOUNCEMENT_FORBIDDEN_WORDS);
            longHaulMinDistance = payload.getInt(LONG_HAUL_MIN_DISTANCE);
            longHaulMaxDistance = payload.getInt(LONG_HAUL_MAX_DISTANCE);
            dedicatedLineMinDistance = payload.getInt(DEDICATED_LINE_MIN_DISTANCE);
            dedicatedLineMaxDistance = payload.getInt(DEDICATED_LINE_MAX_DISTANCE);
            maxCollisionBreaks = payload.getInt(MAX_COLLISION_BREAKS);
            minIntegrityMultiplier = payload.getDouble(MIN_INTEGRITY_MULTIPLIER);
        } catch (IllegalArgumentException exception) {
            return PublishResult.failure(detail(exception));
        }

        Map<String, String> outgoingPoolFiles;
        try {
            outgoingPoolFiles = validateRewardPoolDefinitions(rewardPoolDefinitions, rewards);
            if (!RewardPoolWeightsConfig.hasEnabledPool(rewardPoolWeights, outgoingPoolFiles.keySet()))
                return PublishResult.failure(text("message.create_aerofreight.validation.pool_weights_empty", "至少一个现存奖励池的权重必须大于 0"));
            if (!outgoingPoolFiles.keySet().containsAll(RewardPoolWeightsConfig.weights(rewardPoolWeights).keySet()))
                return PublishResult.failure(text("message.create_aerofreight.validation.pool_weights_missing", "权重配置引用了不存在的奖励池"));
        } catch (IllegalArgumentException exception) {
            return PublishResult.failure(text("message.create_aerofreight.validation.pool_weights_invalid", "奖励池或权重配置无效：%s", detail(exception)));
        }
        Set<String> availableCargoFiles = new HashSet<>(nbtFiles(TemplateDirectories.cargos()));
        String validation = validate(normal, special, general, rewards, outgoingPoolFiles.keySet(), availableCargoFiles);
        if (validation != null) return PublishResult.failure(validation);
        validation = validateOrders(text("screen.create_aerofreight.admin_editor.route_orders", "专线订单"),
                routeOrders, new HashSet<>(), outgoingPoolFiles.keySet(), availableCargoFiles);
        if (validation != null) return PublishResult.failure(validation);
        if (!routeSettings.valid() || routeOrders.stream().anyMatch(row -> FreightOrdersConfig.parseEntry(row).fixedDestination() != null
                || cn.blockforge.generated.createareofreight.RouteStationData.timeLimitTicks(row) < 0)) {
            return PublishResult.failure(text("message.create_aerofreight.route.invalid_editor", "专线参数无效，专线模板的目的地必须为自动"));
        }
        validation = validateSettings(normalMinDistance, normalMaxDistance, repeatDestinationChance,
                maxOrderLifetime, normalTicketCost, specialTicketCost, packingTargetScore, packingInputs,
                maxPlayerStations, maxActiveOrders, announcementMaxLength, announcementForbiddenWords);
        if (validation != null) return PublishResult.failure(validation);
        validation = validateWildStationStructures(wildStationStructures);
        if (validation != null) return PublishResult.failure(validation);
        Set<String> cargoRuleFiles = new HashSet<>();
        for (String row : cargoPlacement) {
            String key = CargoPlacementConfig.entryKey(row);
            if (key.isEmpty() || !cargoRuleFiles.add(key)) {
                return PublishResult.failure(text("message.create_aerofreight.validation.cargo_placement", "货物文件规则无效或重复：%s", row));
            }
        }
        validation = validateModifierSettings(modifierRewardPools, outgoingPoolFiles.values(),
                longHaulMinDistance, longHaulMaxDistance,
                dedicatedLineMinDistance, dedicatedLineMaxDistance, maxCollisionBreaks, minIntegrityMultiplier);
        if (validation != null) return PublishResult.failure(validation);
        validation = validateIntroductionCargoTemplates(introductionTemplates, introductionVariants, availableCargoFiles);
        if (validation != null) return PublishResult.failure(validation);
        validation = validateOrders("Animal orders", animalOrders, new HashSet<>(), outgoingPoolFiles.keySet(), availableCargoFiles);
        if (validation != null) return PublishResult.failure(validation);
        validation = validateLockedIntroductions(normal, special, routeOrders, introductionTemplates, introductionVariants);
        if (validation != null) return PublishResult.failure(validation);

        Path configRoot = FMLPaths.CONFIGDIR.get().toAbsolutePath().normalize();
        Map<Path, String> previous = new LinkedHashMap<>();
        Map<Path, String> updated = new LinkedHashMap<>();
        try {
            Path animalPath = configRoot.resolve(ModConfigs.CONFIG_DIRECTORY).resolve("orders").resolve(AnimalOrderConfig.FILE_NAME);
            Path normalPath = configRoot.resolve(NORMAL_PATH).normalize();
            Path specialPath = configRoot.resolve(SPECIAL_PATH).normalize();
            Path rewardsDirectory = configRoot.resolve(REWARDS_DIRECTORY).normalize();
            Path gameplayPath = configRoot.resolve(GAMEPLAY_PATH).normalize();
            Path lifetimePath = configRoot.resolve(LIFETIME_PATH).normalize();
            Path distancePath = configRoot.resolve(DISTANCE_PATH).normalize();
            Path orderMachinePath = configRoot.resolve(ORDER_MACHINE_PATH).normalize();
            Path packingMachinePath = configRoot.resolve(PACKING_MACHINE_PATH).normalize();
            Path playerStationLimitPath = configRoot.resolve(PLAYER_STATION_LIMIT_PATH).normalize();
            Path playerStationAnnouncementPath = configRoot.resolve(PLAYER_STATION_ANNOUNCEMENT_PATH).normalize();
            Path wildStationStructuresPath = configRoot.resolve(WILD_STATION_STRUCTURES_PATH).normalize();
            Path cargoPlacementPath = configRoot.resolve(CARGO_PLACEMENT_PATH).normalize();
            Path modifierOrderPath = configRoot.resolve(MODIFIER_ORDER_PATH).normalize();
            Path poolWeightsPath = configRoot.resolve(ModConfigs.CONFIG_DIRECTORY).resolve(RewardPoolWeightsConfig.FILE_NAME).normalize();
            Path introductionsDirectory = configRoot.resolve(INTRODUCTIONS_DIRECTORY).normalize();
            ensureInside(configRoot, normalPath);
            ensureInside(configRoot, specialPath);
            ensureInside(configRoot, rewardsDirectory);
            ensureInside(configRoot, gameplayPath);
            ensureInside(configRoot, lifetimePath);
            ensureInside(configRoot, distancePath);
            ensureInside(configRoot, orderMachinePath);
            ensureInside(configRoot, packingMachinePath);
            ensureInside(configRoot, playerStationLimitPath);
            ensureInside(configRoot, playerStationAnnouncementPath);
            ensureInside(configRoot, wildStationStructuresPath);
            ensureInside(configRoot, cargoPlacementPath);
            ensureInside(configRoot, modifierOrderPath);
            ensureInside(configRoot, poolWeightsPath);
            ensureInside(configRoot, introductionsDirectory);
            OrderIntroductionEditorConfig.Prepared preparedIntroductions =
                    OrderIntroductionEditorConfig.prepare(introductionsDirectory, introductionTemplates, introductionVariants,
                            introductionVariables, introductionCommissioners, introductionFactions);
            previous.put(animalPath, Files.readString(animalPath, StandardCharsets.UTF_8));
            previous.put(normalPath, Files.readString(normalPath, StandardCharsets.UTF_8));
            previous.put(specialPath, Files.readString(specialPath, StandardCharsets.UTF_8));
            previous.put(gameplayPath, Files.readString(gameplayPath, StandardCharsets.UTF_8));
            previous.put(lifetimePath, Files.readString(lifetimePath, StandardCharsets.UTF_8));
            previous.put(distancePath, Files.readString(distancePath, StandardCharsets.UTF_8));
            previous.put(orderMachinePath, Files.readString(orderMachinePath, StandardCharsets.UTF_8));
            previous.put(packingMachinePath, Files.readString(packingMachinePath, StandardCharsets.UTF_8));
            previous.put(playerStationLimitPath, Files.readString(playerStationLimitPath, StandardCharsets.UTF_8));
            previous.put(playerStationAnnouncementPath,
                    Files.readString(playerStationAnnouncementPath, StandardCharsets.UTF_8));
            previous.put(wildStationStructuresPath, Files.readString(wildStationStructuresPath, StandardCharsets.UTF_8));
            previous.put(cargoPlacementPath, Files.readString(cargoPlacementPath, StandardCharsets.UTF_8));
            previous.put(modifierOrderPath, Files.readString(modifierOrderPath, StandardCharsets.UTF_8));
            previous.put(poolWeightsPath, Files.readString(poolWeightsPath, StandardCharsets.UTF_8));
            if (Files.isDirectory(rewardsDirectory)) {
                try (var stream = Files.list(rewardsDirectory)) {
                    for (Path path : stream.filter(Files::isRegularFile)
                            .filter(path -> path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".toml"))
                            .toList()) {
                        previous.put(path, Files.readString(path, StandardCharsets.UTF_8));
                    }
                }
            }
            if (Files.isDirectory(introductionsDirectory)) {
                try (var stream = Files.walk(introductionsDirectory)) {
                    for (Path path : stream.filter(Files::isRegularFile)
                            .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".toml"))
                            .toList()) {
                        previous.put(path, Files.readString(path, StandardCharsets.UTF_8));
                    }
                }
            }
            String animalText = replaceStringArray(previous.get(animalPath), "animals", animalSpecies);
            updated.put(animalPath, replaceStringArray(animalText, "orders", animalOrders));
            updated.put(normalPath, replaceStringArray(previous.get(normalPath), "orders", normal));
            updated.put(specialPath, replaceStringArray(previous.get(specialPath), "orders", special));
            String gameplayText = replaceScalar(previous.get(gameplayPath),
                    "repeatDestinationChancePercent", repeatDestinationChance);
            gameplayText = replaceScalar(gameplayText, "maxActiveOrders", maxActiveOrders);
            updated.put(gameplayPath, replaceStringArray(routeSettings.updateToml(gameplayText), "routeOrders", routeOrders));
            updated.put(lifetimePath, replaceScalar(previous.get(lifetimePath),
                    "maxAcceptedOrderLifetimeMinutes", maxOrderLifetime));
            String distanceText = replaceScalar(previous.get(distancePath), "normalMinDistance", normalMinDistance);
            updated.put(distancePath, replaceScalar(distanceText, "normalMaxDistance", normalMaxDistance));
            String orderMachineText = replaceScalar(previous.get(orderMachinePath), "normalTicketCost", normalTicketCost);
            updated.put(orderMachinePath, replaceScalar(orderMachineText, "specialTicketCost", specialTicketCost));
            String packingMachineText = replaceScalar(previous.get(packingMachinePath), "targetScore", packingTargetScore);
            updated.put(packingMachinePath, replaceStringArray(packingMachineText, "inputValues", packingInputs));
            updated.put(playerStationLimitPath, replaceScalar(previous.get(playerStationLimitPath),
                    "maxPlayerDispatchStations", maxPlayerStations));
            String announcementText = replaceScalar(previous.get(playerStationAnnouncementPath),
                    "maxAnnouncementLength", announcementMaxLength);
            updated.put(playerStationAnnouncementPath, replaceStringArray(announcementText,
                    "forbiddenWords", announcementForbiddenWords));
            updated.put(wildStationStructuresPath, replaceStringArray(previous.get(wildStationStructuresPath),
                    "structures", wildStationStructures));
            updated.put(cargoPlacementPath, replaceStringArray(previous.get(cargoPlacementPath), "files", cargoPlacement));
            String modifierText = replaceScalar(previous.get(modifierOrderPath),
                    "longHaulMinDistance", longHaulMinDistance);
            modifierText = replaceScalar(modifierText, "longHaulMaxDistance", longHaulMaxDistance);
            modifierText = replaceScalar(modifierText, "dedicatedLineMinDistance", dedicatedLineMinDistance);
            modifierText = replaceScalar(modifierText, "dedicatedLineMaxDistance", dedicatedLineMaxDistance);
            modifierText = replaceScalar(modifierText, "maxCollisionBreaksPerTick", maxCollisionBreaks);
            modifierText = replaceDecimal(modifierText, "minIntegrityRewardMultiplier", minIntegrityMultiplier);
            updated.put(modifierOrderPath, replaceStringArray(modifierText,
                    "rewardPoolModifiers", modifierRewardPools));
            updated.put(poolWeightsPath, replaceStringArray(previous.get(poolWeightsPath), "poolWeights", rewardPoolWeights));
            updated.put(rewardsDirectory.resolve("general.toml"),
                    RewardPoolFileConfig.serialize("general", true, general));
            Map<String, List<String>> groupedRewards = groupRewards(rewards);
            for (Map.Entry<String, List<String>> entry : groupedRewards.entrySet()) {
                String fileName = outgoingPoolFiles.get(entry.getKey());
                updated.put(rewardsDirectory.resolve(fileName),
                        RewardPoolFileConfig.serialize(entry.getKey(), false, entry.getValue()));
            }
            updated.putAll(preparedIntroductions.files());

            Path backup = createBackup(configRoot, previous);
            for (Map.Entry<Path, String> entry : updated.entrySet()) atomicWrite(entry.getKey(), entry.getValue());
            for (Path path : previous.keySet()) {
                if ((path.startsWith(rewardsDirectory)
                        || path.getParent().equals(introductionsDirectory))
                        && !updated.containsKey(path)) Files.deleteIfExists(path);
            }

            ModConfigs.ReloadResult reload = ModConfigs.reloadAll();
            if (!reload.success()) {
                restorePublishedFiles(previous, updated);
                ModConfigs.reloadAll();
                return PublishResult.failure(text("message.create_aerofreight.validation.reload_rollback", "加载错误：%s（已恢复发布前配置）", reload.detail()));
            }
            clearCaches();
            LOGGER.info("管理员 {} 发布订单、介绍与机器配置：普通订单 {} 条，特殊订单 {} 条，通用奖励 {} 条，特殊奖励 {} 条，打包原料 {} 条，介绍样板 {} 个；备份 {}",
                    player.getGameProfile().getName(), normal.size(), special.size(), general.size(), rewards.size(),
                    packingInputs.size(), introductionTemplates.size(), backup);
            return PublishResult.success(reload.loadedFiles(), backup.toString());
        } catch (Exception exception) {
            try {
                if (!previous.isEmpty()) {
                    restorePublishedFiles(previous, updated);
                    ModConfigs.reloadAll();
                    clearCaches();
                }
            } catch (Exception rollback) {
                exception.addSuppressed(rollback);
            }
            LOGGER.error("管理员订单配置发布失败", exception);
            String message = detail(exception);
            return PublishResult.failure(text("message.create_aerofreight.validation.publish_exception", "发布失败%s", (message == null || message.isBlank() ? "" : "：" + message)));
        }
    }

    public static CompoundTag encode(Snapshot snapshot) {
        CompoundTag tag = new CompoundTag();
        putList(tag, NORMAL_ORDERS, snapshot.normalOrders());
        putList(tag, SPECIAL_ORDERS, snapshot.specialOrders());
        putList(tag, ANIMAL_SPECIES, snapshot.animalSpecies());
        putList(tag, ANIMAL_ORDERS, snapshot.animalOrders());
        putList(tag, ROUTE_ORDERS, snapshot.routeOrders());
        tag.put(ROUTE_SETTINGS, snapshot.routeSettings().save());
        putList(tag, GENERAL_REWARDS, snapshot.generalRewards());
        putList(tag, SPECIAL_REWARDS, snapshot.specialRewards());
        putList(tag, REWARD_POOL_DEFINITIONS, snapshot.rewardPoolDefinitions());
        putList(tag, REWARD_POOL_WEIGHTS, snapshot.rewardPoolWeights());
        putList(tag, "sizeOptions", snapshot.sizeOptions());
        putList(tag, "orderTypeOptions", snapshot.orderTypeOptions());
        putList(tag, "rewardPoolOptions", snapshot.rewardPoolOptions());
        putList(tag, PACKING_INPUTS, snapshot.packingInputs());
        putList(tag, WILD_STATION_STRUCTURES, snapshot.wildStationStructures());
        putList(tag, CARGO_PLACEMENT, snapshot.cargoPlacement());
        putList(tag, MODIFIER_REWARD_POOLS, snapshot.modifierRewardPools());
        putList(tag, INTRODUCTION_TEMPLATES, snapshot.introductionTemplates());
        putList(tag, INTRODUCTION_VARIANTS, snapshot.introductionVariants());
        putList(tag, INTRODUCTION_VARIABLES, snapshot.introductionVariables());
        putList(tag, INTRODUCTION_COMMISSIONERS, snapshot.introductionCommissioners());
        putList(tag, INTRODUCTION_FACTIONS, snapshot.introductionFactions());
        putList(tag, ANNOUNCEMENT_FORBIDDEN_WORDS, snapshot.announcementForbiddenWords());
        tag.putInt(NORMAL_MIN_DISTANCE, snapshot.normalMinDistance());
        tag.putInt(NORMAL_MAX_DISTANCE, snapshot.normalMaxDistance());
        tag.putInt(REPEAT_DESTINATION_CHANCE, snapshot.repeatDestinationChancePercent());
        tag.putLong(MAX_ORDER_LIFETIME, snapshot.maxAcceptedOrderLifetimeMinutes());
        tag.putInt(NORMAL_TICKET_COST, snapshot.normalTicketCost());
        tag.putInt(SPECIAL_TICKET_COST, snapshot.specialTicketCost());
        tag.putInt(PACKING_TARGET_SCORE, snapshot.packingTargetScore());
        tag.putInt(MAX_PLAYER_STATIONS, snapshot.maxPlayerDispatchStations());
        tag.putInt(MAX_ACTIVE_ORDERS, snapshot.maxActiveOrders());
        tag.putInt(ANNOUNCEMENT_MAX_LENGTH, snapshot.announcementMaxLength());
        tag.putInt(LONG_HAUL_MIN_DISTANCE, snapshot.longHaulMinDistance());
        tag.putInt(LONG_HAUL_MAX_DISTANCE, snapshot.longHaulMaxDistance());
        tag.putInt(DEDICATED_LINE_MIN_DISTANCE, snapshot.dedicatedLineMinDistance());
        tag.putInt(DEDICATED_LINE_MAX_DISTANCE, snapshot.dedicatedLineMaxDistance());
        tag.putInt(MAX_COLLISION_BREAKS, snapshot.maxCollisionBreaksPerTick());
        tag.putDouble(MIN_INTEGRITY_MULTIPLIER, snapshot.minIntegrityRewardMultiplier());
        return tag;
    }

    public static List<String> readList(CompoundTag tag, String key) {
        ListTag list = tag.getList(key, Tag.TAG_STRING);
        if (list.size() > MAX_ENTRIES_PER_LIST) throw failure(text("message.create_aerofreight.validation.entry_count", "%s 条目数量超过上限", key));
        List<String> result = new ArrayList<>(list.size());
        for (int index = 0; index < list.size(); index++) {
            String value = list.getString(index).trim();
            if (value.length() > MAX_ENTRY_LENGTH) throw failure(text("message.create_aerofreight.validation.entry_length", "%s 中存在过长条目", key));
            if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0 || value.indexOf('\0') >= 0) {
                throw failure(text("message.create_aerofreight.validation.entry_controls", "%s 中存在非法控制字符", key));
            }
            if (!value.isEmpty()) result.add(value);
        }
        return List.copyOf(result);
    }

    private static void putList(CompoundTag tag, String key, List<String> values) {
        ListTag list = new ListTag();
        for (String value : values) list.add(StringTag.valueOf(value));
        tag.put(key, list);
    }

    private static String validate(List<String> normal, List<String> special,
                                   List<String> general, List<String> rewards,
                                   Set<String> poolIds, Set<String> availableCargoFiles) {
        for (int index = 0; index < general.size(); index++) {
            var parsed = FreightRewardsConfig.parseGeneralEntry(general.get(index));
            if (parsed == null) return text("message.create_aerofreight.validation.general_format", "通用奖励第 %s 条格式无效", (index + 1));
            if (!itemExists(parsed.itemId())) return text("message.create_aerofreight.validation.general_item", "通用奖励物品不存在：%s", parsed.itemId());
            String presetError = validatePreset(parsed);
            if (presetError != null) return text("message.create_aerofreight.validation.general_entry", "通用奖励第 %s 条%s", (index + 1), presetError);
        }
        for (int index = 0; index < rewards.size(); index++) {
            var parsed = FreightRewardsConfig.parseSpecialEntry(rewards.get(index));
            if (parsed == null) return text("message.create_aerofreight.validation.special_format", "特殊奖励第 %s 条格式无效", (index + 1));
            if (!itemExists(parsed.getValue().itemId())) return text("message.create_aerofreight.validation.special_item", "特殊奖励物品不存在：%s", parsed.getValue().itemId());
            String presetError = validatePreset(parsed.getValue());
            if (presetError != null) return text("message.create_aerofreight.validation.special_entry", "特殊奖励第 %s 条%s", (index + 1), presetError);
        }
        Set<String> orderIds = new HashSet<>();
        String error = validateOrders(text("message.create_aerofreight.validation.normal_label", "普通订单"), normal, orderIds, poolIds, availableCargoFiles);
        if (error != null) return error;
        error = validateOrders(text("message.create_aerofreight.validation.special_label", "特殊订单"), special, orderIds, poolIds, availableCargoFiles);
        if (error != null) return error;
        return null;
    }

    private static String validatePreset(RewardEntry entry) {
        if (!entry.hasPreset()) return null;
        ResourceLocation id;
        try {
            id = ResourceLocation.parse(entry.presetId());
        } catch (RuntimeException exception) {
            return text("message.create_aerofreight.validation.preset_id", "引用的数据组件预设 ID 无效：%s", entry.presetId());
        }
        var preset = RewardServices.presets().find(id).orElse(null);
        if (preset == null) return text("message.create_aerofreight.validation.preset_missing", "引用了不存在的数据组件预设：%s", id);
        ResourceLocation item = ResourceLocation.parse(entry.itemId());
        if (!cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonical(preset.itemId()).equals(cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonical(item))) {
            return text("message.create_aerofreight.validation.preset_item", "的数据组件预设 %s 仅适用于 %s", id, preset.itemId());
        }
        return null;
    }

    private static String validateOrders(String label, List<String> orders, Set<String> ids, Set<String> poolIds,
                                         Set<String> availableCargoFiles) {
        for (int index = 0; index < orders.size(); index++) {
            FreightOrdersConfig.OrderTemplate template = FreightOrdersConfig.parseEntry(orders.get(index));
            if (template == null) return text("message.create_aerofreight.validation.entry_format", "%s第 %s 条格式无效", label, (index + 1));
            if (!ids.add(template.id())) return text("message.create_aerofreight.validation.order_duplicate", "订单 ID 重复：%s", template.id());
            String pool = template.rewardPool();
            if (pool != null && !pool.isBlank() && !"auto".equalsIgnoreCase(pool) && !"自动".equals(pool)
                    && !"random".equalsIgnoreCase(pool) && !poolIds.contains(pool)) return text("message.create_aerofreight.validation.order_pool", "订单 %s 引用了不存在的奖励池：%s", template.id(), pool);
            for (FreightOrdersConfig.CargoTemplateCandidate candidate : template.cargoTemplates()) {
                if (!containsIgnoreCase(availableCargoFiles, candidate.file()))
                    return text("message.create_aerofreight.validation.order_cargo", "订单 %s 引用了不存在的货物 NBT：%s", template.id(), candidate.file());
            }
            if (template.cargoTemplates().isEmpty() && !template.cargoTemplate().isBlank()
                    && !containsIgnoreCase(availableCargoFiles, template.cargoTemplate()))
                return text("message.create_aerofreight.validation.order_cargo", "订单 %s 引用了不存在的货物 NBT：%s", template.id(), template.cargoTemplate());
            for (var reward : template.rewards()) {
                if (!itemExists(reward.itemId())) return text("message.create_aerofreight.validation.order_item", "订单 %s 的奖励物品不存在：%s", template.id(), reward.itemId());
            }
        }
        return null;
    }

    private static String validateLockedIntroductions(List<String> normal, List<String> special, List<String> routeOrders,
                                                       List<String> templateRows, List<String> variantRows) {
        Map<String, Set<String>> contentsByTemplate = new LinkedHashMap<>();
        for (String row : templateRows) {
            Map<String, String> values = OrderIntroductionEditorConfig.decode(row);
            if (!Boolean.parseBoolean(values.getOrDefault("enabled", "true"))) continue;
            String templateId = values.getOrDefault("template_id", "").trim();
            if (!templateId.isEmpty()) contentsByTemplate.putIfAbsent(templateId, new HashSet<>());
        }
        for (String row : variantRows) {
            Map<String, String> values = OrderIntroductionEditorConfig.decode(row);
            Set<String> contents = contentsByTemplate.get(values.getOrDefault("template_id", "").trim());
            String contentId = values.getOrDefault("variant_id", "").trim();
            if (contents != null && !contentId.isEmpty()) contents.add(contentId);
        }
        String error = validateLockedIntroductionRows(text("message.create_aerofreight.validation.normal_label", "普通订单"), normal, contentsByTemplate);
        if (error != null) return error;
        error = validateLockedIntroductionRows(text("message.create_aerofreight.validation.special_label", "特殊订单"), special, contentsByTemplate);
        return error != null ? error : validateLockedIntroductionRows(
                text("screen.create_aerofreight.admin_editor.route_orders", "专线订单"), routeOrders, contentsByTemplate);
    }

    private static String validateLockedIntroductionRows(String label, List<String> rows,
                                                          Map<String, Set<String>> contentsByTemplate) {
        for (int index = 0; index < rows.size(); index++) {
            FreightOrdersConfig.OrderTemplate order = FreightOrdersConfig.parseEntry(rows.get(index));
            if (order == null || !order.introductionLocked()) continue;
            Set<String> contents = contentsByTemplate.get(order.introductionTemplate());
            if (contents == null) return text("message.create_aerofreight.validation.locked_template", "%s %s 锁定的介绍样板不存在或未启用：%s", label, order.id(), order.introductionTemplate());
            if (!contents.contains(order.introductionContent()))
                return text("message.create_aerofreight.validation.locked_content", "%s %s 锁定的介绍文本不存在：%s/%s", label, order.id(), order.introductionTemplate(), order.introductionContent());
        }
        return null;
    }

    private static String validateSettings(int minDistance, int maxDistance, int repeatChance, long lifetime,
                                           int normalCost, int specialCost, int targetScore,
                                           List<String> packingInputs, int maxPlayerStations, int maxActiveOrders,
                                           int announcementMaxLength, List<String> announcementForbiddenWords) {
        if (minDistance < 0 || minDistance > 29_999) return text("message.create_aerofreight.validation.min_distance", "默认目的地距离下限必须在 0 到 29999 之间");
        if (maxDistance < 1 || maxDistance > 30_000) return text("message.create_aerofreight.validation.max_distance", "默认目的地距离上限必须在 1 到 30000 之间");
        if (repeatChance < 0 || repeatChance > 100) return text("message.create_aerofreight.validation.repeat_chance", "沿用上一个目的地的概率必须在 0 到 100 之间");
        if (lifetime < 0L || lifetime > 5_256_000L) return text("message.create_aerofreight.validation.lifetime", "订单最长存在时间必须在 0 到 5256000 分钟之间");
        if (normalCost < 1 || normalCost > 64 * 1024 || specialCost < 1 || specialCost > 64 * 1024)
            return text("message.create_aerofreight.validation.ticket_cost", "订单机消耗数量必须在 1 到 65536 之间");
        if (targetScore < 1) return text("message.create_aerofreight.validation.packing_target", "打包机目标分值必须大于 0");
        if (maxPlayerStations < 0) return text("message.create_aerofreight.validation.station_limit", "玩家配送站绑定上限不能小于 0");
        if (maxActiveOrders < 1 || maxActiveOrders > 512) return text("message.create_aerofreight.validation.order_limit", "进行中订单数量上限必须在 1 到 512 之间");
        if (announcementMaxLength < 0 || announcementMaxLength > PlayerStationAnnouncementConfig.ABSOLUTE_MAX_LENGTH)
            return text("message.create_aerofreight.validation.announcement_limit", "公告文字上限必须在 0 到 300 之间");
        Set<String> announcementWords = new HashSet<>();
        for (String word : announcementForbiddenWords) {
            String normalized = word.strip().toLowerCase(Locale.ROOT);
            if (normalized.isEmpty() || normalized.codePointCount(0, normalized.length()) > 64
                    || normalized.indexOf(',') >= 0) return text("message.create_aerofreight.validation.forbidden_word_format", "公告违禁词必须为 1 到 64 个字且不能包含逗号");
            if (!announcementWords.add(normalized)) return text("message.create_aerofreight.validation.forbidden_word_duplicate", "公告违禁词重复：%s", word);
        }
        Set<String> items = new HashSet<>();
        for (int index = 0; index < packingInputs.size(); index++) {
            String raw = packingInputs.get(index);
            int separator = raw.lastIndexOf('=');
            if (separator <= 0 || separator >= raw.length() - 1) return text("message.create_aerofreight.validation.packing_format", "打包机原料第 %s 条格式无效", (index + 1));
            String item = raw.substring(0, separator).trim();
            int score;
            try {
                score = Integer.parseInt(raw.substring(separator + 1).trim());
            } catch (NumberFormatException ignored) {
                return text("message.create_aerofreight.validation.packing_score", "打包机原料第 %s 条分值必须是整数", (index + 1));
            }
            if (!itemExists(item)) return text("message.create_aerofreight.validation.packing_item", "打包机原料物品不存在：%s", item);
            if (!items.add(item)) return text("message.create_aerofreight.validation.packing_duplicate", "打包机原料重复：%s", item);
            if (score < 1) return text("message.create_aerofreight.validation.packing_positive", "打包机原料分值必须大于 0：%s", item);
        }
        return null;
    }

    private static String validateWildStationStructures(List<String> structures) {
        Set<String> available = new HashSet<>(nbtFiles(TemplateDirectories.wildStations()));
        Set<String> configured = new HashSet<>();
        for (int index = 0; index < structures.size(); index++) {
            String raw = structures.get(index);
            String[] parts = raw.split("\\|", -1);
            String file = parts.length == 0 ? "" : parts[0].trim();
            if (!available.contains(file)) return text("message.create_aerofreight.validation.structure_missing", "野外站点文件不存在：%s", file);
            if (!configured.add(file)) return text("message.create_aerofreight.validation.structure_duplicate", "野外站点文件重复：%s", file);
            boolean hasEnabled = false;
            boolean hasDistance = false;
            boolean hasChance = false;
            for (int part = 1; part < parts.length; part++) {
                int separator = parts[part].indexOf('=');
                if (separator <= 0) continue;
                String key = parts[part].substring(0, separator).trim().toLowerCase(Locale.ROOT);
                String value = parts[part].substring(separator + 1).trim();
                try {
                    switch (key) {
                        case "enabled", "enable" -> {
                            if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false"))
                                return text("message.create_aerofreight.validation.structure_enabled", "野外站点启用状态必须为 true 或 false：%s", file);
                            hasEnabled = true;
                        }
                        case "minimumdistance", "mindistance", "distance" -> {
                            int distance = Integer.parseInt(value);
                            if (distance < 512 || distance > 100_000)
                                return text("message.create_aerofreight.validation.structure_distance", "野外站点生成距离必须在 512 到 100000 之间：%s", file);
                            hasDistance = true;
                        }
                        case "chance", "probability" -> {
                            double chance = parseChance(value);
                            if (!Double.isFinite(chance) || chance <= 0.0D || chance > 1.0D)
                                return text("message.create_aerofreight.validation.structure_chance", "野外站点生成几率必须大于 0 且不超过 1（或 100%%）：%s", file);
                            hasChance = true;
                        }
                        default -> { }
                    }
                } catch (RuntimeException ignored) {
                    return text("message.create_aerofreight.validation.structure_format", "野外站点参数格式无效：%s", file);
                }
            }
            if (!hasEnabled || !hasDistance || !hasChance) return text("message.create_aerofreight.validation.structure_fields", "野外站点配置字段不完整：%s", file);
            if (WildStationStructureConfig.parse(raw) == null)
                return text("message.create_aerofreight.validation.structure_filters", "野外站点的维度或群系格式无效：%s", file);
        }
        return null;
    }

    private static double parseChance(String value) {
        String normalized = value.trim();
        if (normalized.endsWith("%"))
            return Double.parseDouble(normalized.substring(0, normalized.length() - 1).trim()) / 100.0D;
        return Double.parseDouble(normalized);
    }

    private static String validateModifierSettings(List<String> entries, Iterable<String> outgoingPoolFiles,
                                                   int longMin, int longMax,
                                                   int dedicatedMin, int dedicatedMax, int collisionBreaks,
                                                   double integrityMultiplier) {
        if (longMin < 100 || longMin > 30_000 || longMax < longMin || longMax > 30_000)
            return text("message.create_aerofreight.validation.long_haul_distance", "长途目的地距离必须在 100 到 30000 之间，且上限不能小于下限");
        if (dedicatedMin < 100 || dedicatedMin > 30_000 || dedicatedMax < dedicatedMin || dedicatedMax > 30_000)
            return text("message.create_aerofreight.validation.dedicated_distance", "专线目的地距离必须在 100 到 30000 之间，且上限不能小于下限");
        if (collisionBreaks < 1 || collisionBreaks > 1024)
            return text("message.create_aerofreight.validation.collision_limit", "每 tick 碰撞破坏上限必须在 1 到 1024 之间");
        if (!Double.isFinite(integrityMultiplier) || integrityMultiplier < 0.0D || integrityMultiplier > 1.0D)
            return text("message.create_aerofreight.validation.integrity_multiplier", "最低完整度奖励倍率必须在 0 到 1 之间");
        Set<String> poolFiles = new HashSet<>();
        outgoingPoolFiles.forEach(file -> poolFiles.add(file.toLowerCase(Locale.ROOT)));
        Set<String> names = new HashSet<>();
        Set<String> files = new HashSet<>();
        for (int index = 0; index < entries.size(); index++) {
            ModifierOrderConfig.RewardPoolModifier parsed = ModifierOrderConfig.parseRewardPoolModifier(entries.get(index));
            if (parsed == null) return text("message.create_aerofreight.validation.modifier_pool_format", "词条奖励池第 %s 条格式无效", (index + 1));
            if (!names.add(parsed.name())) return text("message.create_aerofreight.validation.modifier_duplicate", "词条名重复：%s", parsed.name());
            String actualFile = parsed.rewardPoolFile().toLowerCase(Locale.ROOT);
            if (!poolFiles.contains(actualFile)) return text("message.create_aerofreight.validation.modifier_pool_missing", "词条奖励池文件不存在：%s", parsed.rewardPoolFile());
            if (!files.add(actualFile)) return text("message.create_aerofreight.validation.modifier_pool_duplicate", "同一个奖励池文件不能配置多个词条：%s", parsed.rewardPoolFile());
        }
        return null;
    }

    private static boolean itemExists(String itemId) {
        try {
            return BuiltInRegistries.ITEM.containsKey(cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonical(ResourceLocation.parse(itemId)));
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static String replaceStringArray(String source, String key, List<String> values) {
        int keyStart = findKey(source, key);
        if (keyStart < 0) throw failure(text("message.create_aerofreight.validation.field_missing", "配置中找不到字段 %s", key));
        int opening = source.indexOf('[', keyStart + key.length());
        if (opening < 0) throw failure(text("message.create_aerofreight.validation.field_array_missing", "配置字段 %s 缺少数组", key));
        int closing = findArrayEnd(source, opening);
        if (closing < 0) throw failure(text("message.create_aerofreight.validation.field_array_unclosed", "配置字段 %s 数组未闭合", key));
        StringBuilder array = new StringBuilder("[\n");
        for (String value : values) array.append("    \"").append(escapeToml(value)).append("\",\n");
        array.append(']');
        return source.substring(0, opening) + array + source.substring(closing + 1);
    }

    private static String replaceScalar(String source, String key, long value) {
        return replaceValue(source, key, Long.toString(value));
    }

    private static String replaceDecimal(String source, String key, double value) {
        return replaceValue(source, key, Double.toString(value));
    }

    private static String replaceValue(String source, String key, String value) {
        var matcher = java.util.regex.Pattern.compile("(?m)^(\\h*" + java.util.regex.Pattern.quote(key)
                + "\\h*=\\h*)[^#\\r\\n]*(#.*)?$").matcher(source);
        if (!matcher.find()) throw failure(text("message.create_aerofreight.validation.field_missing", "配置中找不到字段 %s", key));
        String comment = matcher.group(2);
        return source.substring(0, matcher.start()) + matcher.group(1) + value
                + (comment == null ? "" : " " + comment) + source.substring(matcher.end());
    }

    private static int findKey(String source, String key) {
        var matcher = java.util.regex.Pattern.compile(
                "(?m)^\\s*" + java.util.regex.Pattern.quote(key) + "\\s*=").matcher(source);
        return matcher.find() ? matcher.start() : -1;
    }

    private static int findArrayEnd(String source, int opening) {
        boolean quoted = false;
        boolean escaped = false;
        int depth = 0;
        for (int index = opening; index < source.length(); index++) {
            char current = source.charAt(index);
            if (quoted) {
                if (escaped) escaped = false;
                else if (current == '\\') escaped = true;
                else if (current == '"') quoted = false;
            } else if (current == '"') quoted = true;
            else if (current == '[') depth++;
            else if (current == ']' && --depth == 0) return index;
        }
        return -1;
    }

    private static String escapeToml(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static Path createBackup(Path configRoot, Map<Path, String> previous) throws IOException {
        Path backup = configRoot.resolve(ModConfigs.CONFIG_DIRECTORY).resolve("backups").resolve("editor")
                .resolve(BACKUP_TIME.format(LocalDateTime.now()));
        for (Map.Entry<Path, String> entry : previous.entrySet()) {
            Path target = backup.resolve(configRoot.relativize(entry.getKey()));
            Files.createDirectories(target.getParent());
            Files.writeString(target, entry.getValue(), StandardCharsets.UTF_8);
        }
        return backup;
    }

    private static void restore(Map<Path, String> previous) throws IOException {
        for (Map.Entry<Path, String> entry : previous.entrySet()) atomicWrite(entry.getKey(), entry.getValue());
    }

    private static void restorePublishedFiles(Map<Path, String> previous, Map<Path, String> updated) throws IOException {
        for (Path path : updated.keySet()) {
            if (!previous.containsKey(path)) Files.deleteIfExists(path);
        }
        restore(previous);
    }

    private static Map<String, List<String>> groupRewards(List<String> rewards) {
        Map<String, List<String>> grouped = new LinkedHashMap<>();
        for (String raw : rewards) {
            Map.Entry<String, RewardEntry> parsed = FreightRewardsConfig.parseSpecialEntry(raw);
            int colon = raw.indexOf(':');
            if (parsed == null || colon <= 0) continue;
            grouped.computeIfAbsent(parsed.getKey(), key -> new ArrayList<>())
                    .add(raw.substring(colon + 1).trim());
        }
        return grouped;
    }

    private static Map<String, String> validateRewardPoolDefinitions(List<String> definitions, List<String> rewards) {
        if (definitions.isEmpty()) throw failure(text("message.create_aerofreight.validation.special_pool_required", "至少需要一个特殊奖励池"));
        Map<String, String> poolFiles = new LinkedHashMap<>();
        Set<String> normalizedIds = new HashSet<>();
        Set<String> normalizedFiles = new HashSet<>();
        for (int index = 0; index < definitions.size(); index++) {
            AdminEditorReferenceGraph.RewardPoolDefinition definition =
                    AdminEditorReferenceGraph.parsePoolDefinition(definitions.get(index));
            String id = definition.id().trim();
            String file = definition.file().trim();
            if (id.isEmpty() || id.indexOf(':') >= 0 || id.indexOf('|') >= 0)
                throw failure(text("message.create_aerofreight.validation.pool_entry_id", "奖励池第 %s 条 ID 无效", (index + 1)));
            if (!normalizedIds.add(id.toLowerCase(Locale.ROOT)))
                throw failure(text("message.create_aerofreight.validation.pool_duplicate", "奖励池 ID 重复：%s", id));
            if (file.isEmpty() || !file.toLowerCase(Locale.ROOT).endsWith(".toml")
                    || !Path.of(file).getFileName().toString().equals(file)
                    || file.equalsIgnoreCase("general.toml"))
                throw failure(text("message.create_aerofreight.validation.pool_file", "奖励池 %s 的文件名无效：%s", id, file));
            if (!normalizedFiles.add(file.toLowerCase(Locale.ROOT)))
                throw failure(text("message.create_aerofreight.validation.pool_file_duplicate", "奖励池文件名重复：%s", file));
            poolFiles.put(id, file);
        }
        Map<String, List<String>> grouped = groupRewards(rewards);
        for (String pool : grouped.keySet())
            if (!poolFiles.containsKey(pool)) throw failure(text("message.create_aerofreight.validation.pool_undefined", "奖励条目引用了未定义的奖励池：%s", pool));
        for (String pool : poolFiles.keySet())
            if (!grouped.containsKey(pool) || grouped.get(pool).isEmpty())
                throw failure(text("message.create_aerofreight.validation.pool_empty", "奖励池不能为空：%s", pool));
        return Map.copyOf(poolFiles);
    }

    private static String validateIntroductionCargoTemplates(List<String> templates, List<String> variants,
                                                             Set<String> availableCargoFiles) {
        for (String row : templates) {
            Map<String, String> values = OrderIntroductionEditorConfig.decode(row);
            String error = validateCargoTemplateCsv("订单介绍样板 " + values.getOrDefault("template_id", ""),
                    values.getOrDefault("cargo_templates", "*"), availableCargoFiles);
            if (error != null) return error;
        }
        for (String row : variants) {
            Map<String, String> values = OrderIntroductionEditorConfig.decode(row);
            String error = validateCargoTemplateCsv("介绍文本 " + values.getOrDefault("variant_id", ""),
                    values.getOrDefault("cargo_templates", "*"), availableCargoFiles);
            if (error != null) return error;
        }
        return null;
    }

    private static String validateCargoTemplateCsv(String label, String csv, Set<String> availableCargoFiles) {
        for (String piece : csv.split(",")) {
            String file = piece.trim();
            if (file.isEmpty() || file.equals("*")) continue;
            if (!containsIgnoreCase(availableCargoFiles, file)) return text("message.create_aerofreight.validation.cargo_reference", "%s 引用了不存在的货物 NBT：%s", label, file);
        }
        return null;
    }

    private static boolean containsIgnoreCase(Set<String> values, String expected) {
        for (String value : values) if (value.equalsIgnoreCase(expected)) return true;
        return false;
    }

    private static void atomicWrite(Path path, String text) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = path.resolveSibling(path.getFileName() + ".editor.tmp");
        Files.writeString(temporary, text, StandardCharsets.UTF_8);
        try {
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void ensureInside(Path root, Path path) {
        if (!path.startsWith(root)) throw failure(text("message.create_aerofreight.validation.path_outside", "配置路径越界"));
    }

    private static void clearCaches() {
        RewardServices.clearConfigurationCaches();
        CargoTemplateService.clearCache();
        WildStationTemplateService.clearCache();
        WildStationTemplateService.preloadConfigured();
        GeneratedMod.clearConfigurationCaches();
    }

    public record Snapshot(List<String> normalOrders, List<String> specialOrders,
                           List<String> generalRewards, List<String> specialRewards,
                           List<String> rewardPoolDefinitions,
                           List<String> sizeOptions, List<String> orderTypeOptions,
                           List<String> rewardPoolOptions, int normalMinDistance, int normalMaxDistance,
                           int repeatDestinationChancePercent, long maxAcceptedOrderLifetimeMinutes,
                           int normalTicketCost, int specialTicketCost, int packingTargetScore,
                           List<String> packingInputs, List<String> wildStationStructures,
                           List<String> wildStationFiles, List<String> cargoFiles,
                           List<String> cargoFileDetails,
                           int maxPlayerDispatchStations, int maxActiveOrders,
                           int announcementMaxLength, List<String> announcementForbiddenWords,
                           List<String> modifierRewardPools, List<String> rewardPoolFiles,
                           List<String> rewardPresetIds,
                           int longHaulMinDistance, int longHaulMaxDistance,
                           int dedicatedLineMinDistance, int dedicatedLineMaxDistance,
                           int maxCollisionBreaksPerTick, double minIntegrityRewardMultiplier,
                           List<String> introductionTemplates, List<String> introductionVariants,
                           List<String> introductionVariables, List<String> introductionCommissioners,
                           List<String> introductionFactions, List<String> rewardPoolWeights,
                           List<String> animalSpecies, List<String> animalOrders, List<String> cargoPlacement,
                           List<String> routeOrders, RouteSettings routeSettings) {}

    public record RouteSettings(int ownerLimit, int minLeg, int maxLeg, int total, int directionLimit) {
        public static RouteSettings current() {
            return new RouteSettings(FreightGameplayConfig.MAX_ROUTES_PER_PLAYER.get(), FreightGameplayConfig.ROUTE_MIN_LEG_DISTANCE.get(),
                    FreightGameplayConfig.ROUTE_MAX_LEG_DISTANCE.get(), FreightGameplayConfig.ROUTE_MAX_TOTAL_DISTANCE.get(),
                    FreightGameplayConfig.MAX_ROUTE_ORDERS_PER_DIRECTION.get());
        }

        boolean valid() {
            return ownerLimit >= 1 && ownerLimit <= 64 && minLeg >= 0 && maxLeg >= Math.max(minLeg, 1)
                    && maxLeg <= 60000000 && total >= 0 && directionLimit >= 1 && directionLimit <= 32;
        }

        CompoundTag save() {
            var tag = new CompoundTag();
            tag.putInt("maxRoutesPerPlayer", ownerLimit); tag.putInt("routeMinLegDistance", minLeg);
            tag.putInt("routeMaxLegDistance", maxLeg); tag.putInt("routeMaxTotalDistance", total);
            tag.putInt("maxRouteOrdersPerDirection", directionLimit);
            return tag;
        }

        static RouteSettings read(CompoundTag tag) {
            return new RouteSettings(tag.getInt("maxRoutesPerPlayer"), tag.getInt("routeMinLegDistance"),
                    tag.getInt("routeMaxLegDistance"), tag.getInt("routeMaxTotalDistance"), tag.getInt("maxRouteOrdersPerDirection"));
        }

        String updateToml(String toml) {
            var tag = save();
            for (String key : tag.getAllKeys()) toml = replaceScalar(toml, key, tag.getInt(key));
            return toml;
        }
    }

    public record PublishResult(boolean success, int loadedFiles, String detail, String backup) {
        static PublishResult success(int files, String backup) {
            return new PublishResult(true, files, "", backup);
        }

        static PublishResult failure(String detail) {
            return new PublishResult(false, 0, detail, "");
        }
    }
}
