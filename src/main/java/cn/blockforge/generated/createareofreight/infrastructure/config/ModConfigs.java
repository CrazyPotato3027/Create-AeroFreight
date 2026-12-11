// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.config;

import static cn.blockforge.generated.createareofreight.LocalizedMessages.text;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.stateFailure;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.detail;

import cn.blockforge.generated.createareofreight.AcceptedOrderLifetimeConfig;
import cn.blockforge.generated.createareofreight.FreightGameplayConfig;
import cn.blockforge.generated.createareofreight.FreightOrdersConfig;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.RewardPoolWeightsConfig;
import cn.blockforge.generated.createareofreight.OrderMachineConfig;
import cn.blockforge.generated.createareofreight.OrderDestinationDistanceConfig;
import cn.blockforge.generated.createareofreight.OrderDestinationDistanceConfig.SearchRange;
import cn.blockforge.generated.createareofreight.PackingMachineConfig;
import cn.blockforge.generated.createareofreight.PlayerStationLimitConfig;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementConfig;
import cn.blockforge.generated.createareofreight.SpecialFreightOrdersConfig;
import cn.blockforge.generated.createareofreight.ModifierOrderConfig;
import cn.blockforge.generated.createareofreight.WildStationStructureConfig;
import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.ConfigSpec;
import com.electronwill.nightconfig.core.UnmodifiableCommentedConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.neoforged.bus.api.IEventBus;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/** 注册所有 COMMON 配置，并负责旧配置文件向统一目录的一次性迁移。 */
public final class ModConfigs {
    public static final String CONFIG_DIRECTORY = "CreateAeroFreight";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final List<ReloadableConfig> RELOADABLE_CONFIGS = new ArrayList<>();
    /** 成功热加载后递增，使已打开的订单界面重新取得服务端计算结果。 */
    private static final AtomicLong ORDER_DISPLAY_REVISION = new AtomicLong();
    private static Map<String, Set<SearchRange>> appliedSearchRanges = Map.of();

    private ModConfigs() {}

    public static void register(IEventBus modBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClientMapConfig.SPEC,
                configPath("create_aerofreight-client.toml"));
        modBus.addListener(ModConfigs::onConfigLoading);
        modBus.addListener(ModConfigs::onConfigReloading);
        TemplateDirectories.prepareDefaults();
        migrateLegacyOrderTemplates();
        RewardPoolFileConfig.prepareDefaultsAndMigrate();
        OrderIntroductionConfig.prepareDefaults();
        OrderIntroductionConfig.loadInitial();
        registerConfig(modContainer, PackingMachineConfig.SPEC,
                configPath("machines", "create_aerofreight-packing-machine-common.toml"));
        registerConfig(modContainer, OrderMachineConfig.SPEC,
                configPath("machines", "create_aerofreight-order-machine-common.toml"));
        registerConfig(modContainer, RewardPoolWeightsConfig.SPEC,
                configPath(RewardPoolWeightsConfig.FILE_NAME));
        registerConfig(modContainer, FreightGameplayConfig.SPEC,
                configPath("create_aerofreight-common.toml"));
        registerConfig(modContainer, cn.blockforge.generated.createareofreight.AnimalOrderConfig.SPEC,
                configPath("orders", cn.blockforge.generated.createareofreight.AnimalOrderConfig.FILE_NAME));
        registerConfig(modContainer, AcceptedOrderLifetimeConfig.SPEC,
                configPath("create_aerofreight-accepted-order-lifetime-common.toml"));
        registerConfig(modContainer, PlayerStationLimitConfig.SPEC,
                configPath("stations", "create_aerofreight-player-station-limit-common.toml"));
        registerConfig(modContainer, PlayerStationAnnouncementConfig.SPEC,
                configPath("stations", "create_aerofreight-player-station-announcement-common.toml"));
        registerConfig(modContainer, FreightOrdersConfig.SPEC,
                configPath("orders", "create_aerofreight-normal-order-templates-common.toml"));
        registerConfig(modContainer, OrderDestinationDistanceConfig.SPEC,
                configPath("orders", "create_aerofreight-order-destination-distance-common.toml"));
        registerConfig(modContainer, SpecialFreightOrdersConfig.SPEC,
                configPath("orders", "create_aerofreight-special-order-templates-common.toml"));
        registerConfig(modContainer, ModifierOrderConfig.SPEC,
                configPath("orders", "create_aerofreight-modifier-orders-common.toml"));
        registerConfig(modContainer, cn.blockforge.generated.createareofreight.CargoPlacementConfig.SPEC,
                configPath("orders", cn.blockforge.generated.createareofreight.CargoPlacementConfig.FILE_NAME));
        registerConfig(modContainer, WildStationStructureConfig.SPEC,
                configPath("stations", "create_aerofreight-wild-station-structures-common.toml"));
    }

    private static void onConfigLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getType() == ModConfig.Type.CLIENT) return;
        try {
            TomlStringArrayFormatter.formatLoadedFile(event.getConfig().getFileName());
        } catch (IOException exception) {
            LOGGER.warn("无法格式化配置文件 {}", event.getConfig().getFileName(), exception);
        }
        refreshDestinationSearchRanges();
    }

    private static void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getType() == ModConfig.Type.CLIENT) return;
        refreshDestinationSearchRanges();
        if (!event.getConfig().getFileName().replace('\\', '/').endsWith("/create_aerofreight-wild-station-structures-common.toml")) return;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) server.execute(GeneratedMod::clearConfigurationCaches);
    }

    private static synchronized void refreshDestinationSearchRanges() {
        if (!OrderDestinationDistanceConfig.SPEC.isLoaded() || !FreightOrdersConfig.SPEC.isLoaded()
                || !SpecialFreightOrdersConfig.SPEC.isLoaded() || !ModifierOrderConfig.SPEC.isLoaded()) return;
        Map<String, Set<SearchRange>> current = new HashMap<>();
        current.put("normal", Set.of(new SearchRange(OrderDestinationDistanceConfig.normalMinDistance(),
                OrderDestinationDistanceConfig.normalMaxDistance())));
        current.put("long_haul", Set.of(new SearchRange(ModifierOrderConfig.longHaulMinDistance(),
                ModifierOrderConfig.longHaulMaxDistance())));
        current.put("dedicated_line", Set.of(new SearchRange(ModifierOrderConfig.dedicatedLineMinDistance(),
                ModifierOrderConfig.dedicatedLineMaxDistance())));
        addTemplateSearchRanges(current, "normal:", FreightOrdersConfig.templates());
        addTemplateSearchRanges(current, "special:", SpecialFreightOrdersConfig.templates());
        addTemplateSearchRanges(current, "animal:", cn.blockforge.generated.createareofreight.AnimalOrderConfig.routeTemplates());

        Set<String> profiles = new HashSet<>(appliedSearchRanges.keySet());
        profiles.addAll(current.keySet());
        Set<SearchRange> affected = new HashSet<>();
        for (String profile : profiles) {
            Set<SearchRange> before = appliedSearchRanges.getOrDefault(profile, Set.of());
            Set<SearchRange> after = current.getOrDefault(profile, Set.of());
            for (SearchRange old : before) if (!after.contains(old)) affected.add(old);
            for (SearchRange added : after) if (!before.contains(added)) affected.add(added);
        }
        appliedSearchRanges = current;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (!affected.isEmpty() && server != null) {
            server.execute(() -> server.getAllLevels().forEach(level -> GeneratedMod.invalidateDestinationDiscoveryRanges(level, affected)));
        }
    }

    private static void addTemplateSearchRanges(Map<String, Set<SearchRange>> ranges, String prefix,
                                                List<FreightOrdersConfig.OrderTemplate> templates) {
        for (var template : templates) {
            if (template.fixedDestination() != null || !template.hasCustomDestinationDistance()) continue;
            ranges.computeIfAbsent(prefix + template.id(), ignored -> new HashSet<>()).add(
                    new SearchRange(template.resolveMinimumDestinationDistance(), template.resolveMaximumDestinationDistance()));
        }
    }

    private static void registerConfig(ModContainer container, ModConfigSpec spec, String fileName) {
        IConfigSpec loggingSpec = new DetailedLoggingConfigSpec(fileName, spec);
        ModConfig config = ConfigTracker.INSTANCE.registerConfig(
                ModConfig.Type.COMMON, loggingSpec, container, fileName);
        RELOADABLE_CONFIGS.add(new ReloadableConfig(config, spec));
    }

    /**
     * 仅重载本模组的 COMMON 配置。所有文件先完成语法与值校验，再一次性切换；
     * 任一文件无效时不会改变当前运行值，也不会触碰其他模组的配置监听器。
     */
    public static synchronized ReloadResult reloadAll() {
        if (RELOADABLE_CONFIGS.isEmpty()) {
            return ReloadResult.failure(text("message.create_aerofreight.validation.config_unregistered", "配置尚未完成注册"));
        }

        try {
            TomlStringArrayFormatter.formatManagedFiles();
        } catch (IOException exception) {
            return ReloadResult.failure(text("message.create_aerofreight.validation.config_format", "无法格式化订单或野外站点配置：%s", detail(exception)));
        }

        RewardPresetFileConfig.Prepared preparedPresets;
        try {
            preparedPresets = RewardPresetFileConfig.prepareReload();
        } catch (Exception exception) {
            LOGGER.error("奖励物品预设配置无效：{}", detail(exception), exception);
            return ReloadResult.failure(text("message.create_aerofreight.validation.config_presets", "奖励物品预设配置无效：%s", detail(exception)));
        }
        RewardPoolFileConfig.Snapshot preparedRewards;
        try {
            preparedRewards = RewardPoolFileConfig.prepareReload();
            RewardPresetFileConfig.validateReferences(preparedRewards, preparedPresets);
        } catch (Exception exception) {
            String message = detail(exception);
            return ReloadResult.failure(text("message.create_aerofreight.validation.config_pools", "无法解析奖励池配置%s", (message == null || message.isBlank() ? "" : "：" + message)));
        }

        OrderIntroductionConfig.Prepared preparedIntroductions;
        try {
            preparedIntroductions = OrderIntroductionConfig.prepareReload();
        } catch (Exception exception) {
            String message = detail(exception);
            LOGGER.error("无法解析订单介绍配置：{}",
                    message == null || message.isBlank() ? exception.getClass().getSimpleName() : message, exception);
            return ReloadResult.failure(text("message.create_aerofreight.validation.config_introductions", "订单介绍配置无效%s", (message == null || message.isBlank() ? "" : "：" + message)));
        }

        List<PreparedConfig> prepared = new ArrayList<>(RELOADABLE_CONFIGS.size());
        for (ReloadableConfig target : RELOADABLE_CONFIGS) {
            Path path = FMLPaths.CONFIGDIR.get().resolve(target.config().getFileName()).normalize();
            if (!Files.isRegularFile(path)) {
                return ReloadResult.failure(text("message.create_aerofreight.validation.config_missing", "找不到配置文件：%s", displayPath(path)));
            }
            try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                CommentedConfig parsed = new TomlParser().parse(reader);
                CommentedConfig checked = CommentedConfig.copy(parsed);
                List<ConfigIssue> corrections = new ArrayList<>();
                ConfigSpec.CorrectionListener invalidValue = (action, keyPath, oldValue, newValue) ->
                        corrections.add(new ConfigIssue(action, List.copyOf(keyPath), oldValue, newValue));
                ConfigSpec.CorrectionListener commentOnly = (action, keyPath, oldValue, newValue) -> {};
                target.spec().correct(checked, invalidValue, commentOnly);
                if (!corrections.isEmpty()) {
                    for (ConfigIssue issue : corrections) {
                        logInvalidValue(displayPath(path), target.spec(), issue);
                    }
                    return ReloadResult.failure(text("message.create_aerofreight.validation.config_values", "配置值无效：%s（%s）", displayPath(path), corrections.stream()
                            .map(issue -> String.join(".", issue.keyPath()))
                            .distinct().collect(java.util.stream.Collectors.joining("、"))));
                }
                prepared.add(new PreparedConfig(target, checked));
            } catch (Exception exception) {
                String message = detail(exception);
                LOGGER.error("无法解析配置文件：文件={}，原因={}", displayPath(path),
                        message == null || message.isBlank() ? exception.getClass().getSimpleName() : message,
                        exception);
                return ReloadResult.failure(text("message.create_aerofreight.validation.config_parse", "无法解析 %s%s", displayPath(path), (message == null || message.isBlank() ? "" : "：" + message)));
            }
        }

        for (PreparedConfig candidate : prepared) {
            if (candidate.target().spec() != RewardPoolWeightsConfig.SPEC) continue;
            try {
                List<String> rows = candidate.checked().get("poolWeights");
                if (!RewardPoolWeightsConfig.hasEnabledPool(rows, preparedRewards.pools().keySet()))
                    return ReloadResult.failure(text("message.create_aerofreight.validation.pool_weights_empty", "至少一个现存奖励池的权重必须大于 0"));
            } catch (RuntimeException exception) {
                return ReloadResult.failure(text("message.create_aerofreight.validation.pool_weights_invalid", "奖励池权重无效：%s", detail(exception)));
            }
        }

        String lockedIntroductionError = validateLockedOrderIntroductions(prepared, preparedIntroductions);
        if (lockedIntroductionError != null) {
            return ReloadResult.failure(text("message.create_aerofreight.validation.config_locked", "订单锁定介绍配置无效：%s", lockedIntroductionError));
        }

        List<AppliedConfig> applied = new ArrayList<>(prepared.size());
        try {
            for (PreparedConfig candidate : prepared) {
                IConfigSpec.ILoadedConfig loaded = candidate.target().config().getLoadedConfig();
                if (loaded == null) {
                    throw stateFailure(text("message.create_aerofreight.validation.config_unloaded", "配置尚未加载：%s", candidate.target().config().getFileName()));
                }
                CommentedConfig previous = CommentedConfig.copy(loaded.config());
                applied.add(new AppliedConfig(candidate.target(), loaded, previous));
                replaceConfig(loaded.config(), candidate.checked());
                candidate.target().spec().acceptConfig(loaded);
            }
        } catch (RuntimeException exception) {
            for (int i = applied.size() - 1; i >= 0; i--) {
                AppliedConfig rollback = applied.get(i);
                replaceConfig(rollback.loaded().config(), rollback.previous());
                rollback.target().spec().acceptConfig(rollback.loaded());
            }
            String message = detail(exception);
            return ReloadResult.failure(text("message.create_aerofreight.validation.config_apply", "应用配置失败%s", (message == null || message.isBlank() ? "" : "：" + message)));
        }
        RewardPoolFileConfig.apply(preparedRewards);
        RewardPresetFileConfig.apply(preparedPresets);
        OrderIntroductionConfig.apply(preparedIntroductions);
        refreshDestinationSearchRanges();
        ORDER_DISPLAY_REVISION.incrementAndGet();
        return ReloadResult.success(prepared.size() + preparedRewards.fileCount()
                + preparedIntroductions.fileCount());
    }

    public static long orderDisplayRevision() {
        return ORDER_DISPLAY_REVISION.get();
    }

    public static void markOrderDisplayChanged() { ORDER_DISPLAY_REVISION.incrementAndGet(); }

    private static String validateLockedOrderIntroductions(List<PreparedConfig> configs,
                                                            OrderIntroductionConfig.Prepared introductions) {
        for (PreparedConfig candidate : configs) {
            if (candidate.target().spec() != FreightOrdersConfig.SPEC
                    && candidate.target().spec() != SpecialFreightOrdersConfig.SPEC) continue;
            Object rawOrders = candidate.checked().get("orders");
            if (!(rawOrders instanceof List<?> orders)) continue;
            for (Object raw : orders) {
                if (!(raw instanceof String row)) continue;
                FreightOrdersConfig.OrderTemplate template = FreightOrdersConfig.parseEntry(row);
                if (template == null || !template.introductionLocked()) continue;
                String error = introductions.validateLockedReference(
                        template.introductionTemplate(), template.introductionContent());
                if (error != null) return text("message.create_aerofreight.validation.order_reason", "订单 %s：%s", template.id(), error);
            }
        }
        return null;
    }

    private static void replaceConfig(CommentedConfig destination, CommentedConfig source) {
        destination.clear();
        destination.clearComments();
        destination.putAll(source);
        destination.putAllComments(source);
    }

    private static String displayPath(Path path) {
        Path root = FMLPaths.CONFIGDIR.get().toAbsolutePath().normalize();
        Path absolute = path.toAbsolutePath().normalize();
        return absolute.startsWith(root) ? root.relativize(absolute).toString() : absolute.toString();
    }

    private static void logInvalidValue(String fileName, ModConfigSpec spec, ConfigIssue issue) {
        String field = String.join(".", issue.keyPath());
        String invalidValue = issue.action() == ConfigSpec.CorrectionAction.ADD
                ? "<缺少字段>" : describeInvalidValue(issue.oldValue(), issue.correctedValue());
        String expected = describeExpectedValue(spec, issue);
        LOGGER.warn("配置值不正确：文件={}，字段={}，错误值={}，期望={}，NeoForge 将修正为={}",
                fileName, field, invalidValue, expected, formatValue(issue.correctedValue()));
    }

    private static String describeInvalidValue(Object oldValue, Object correctedValue) {
        if (oldValue instanceof List<?> oldList && correctedValue instanceof List<?> correctedList) {
            List<Object> remaining = new ArrayList<>(correctedList);
            List<Object> rejected = new ArrayList<>();
            for (Object value : oldList) {
                int match = indexOfEqual(remaining, value);
                if (match >= 0) {
                    remaining.remove(match);
                } else {
                    rejected.add(value);
                }
            }
            if (!rejected.isEmpty()) return formatValue(rejected);
        }
        return formatValue(oldValue);
    }

    private static int indexOfEqual(List<?> values, Object expected) {
        for (int i = 0; i < values.size(); i++) {
            if (Objects.equals(values.get(i), expected)) return i;
        }
        return -1;
    }

    private static String describeExpectedValue(ModConfigSpec spec, ConfigIssue issue) {
        if (issue.action() == ConfigSpec.CorrectionAction.REMOVE) {
            return "该字段未在配置规格中定义，应删除";
        }
        Object correctedValue = issue.correctedValue();
        Object rawSpec = spec.getSpec().get(issue.keyPath());
        if (!(rawSpec instanceof ModConfigSpec.ValueSpec valueSpec)) {
            return correctedValue == null ? "符合配置规格的值"
                    : "类型 " + displayType(correctedValue.getClass());
        }

        List<String> parts = new ArrayList<>();
        Class<?> valueClass = valueSpec.getClazz();
        if (valueClass == null && correctedValue != null) valueClass = correctedValue.getClass();
        if (valueClass != null) parts.add("类型 " + displayType(valueClass));

        ModConfigSpec.Range<?> range = valueSpec.getRange();
        if (range != null) {
            parts.add("范围 " + range.getMin() + " 到 " + range.getMax());
        }
        if (valueSpec instanceof ModConfigSpec.ListValueSpec listSpec) {
            ModConfigSpec.Range<Integer> sizeRange = listSpec.getSizeRange();
            if (sizeRange != null && (sizeRange.getMin() > 0 || sizeRange.getMax() < Integer.MAX_VALUE)) {
                parts.add("条目数量 " + sizeRange.getMin() + " 到 " + sizeRange.getMax());
            }
            parts.add("每个列表项必须符合该字段注明的格式");
        }

        String constraint = relevantConstraint(valueSpec.getComment());
        if (!constraint.isBlank()) parts.add(constraint);
        if (parts.isEmpty()) parts.add("符合配置规格的值");
        return String.join("；", parts);
    }

    private static String relevantConstraint(String comment) {
        if (comment == null || comment.isBlank()) return "";
        List<String> matches = new ArrayList<>();
        for (String rawLine : comment.split("\\R")) {
            String line = rawLine.strip();
            if (line.contains("有效范围") || line.contains("格式：") || line.contains("必须")) {
                matches.add(line);
                if (matches.size() == 2) break;
            }
        }
        return String.join("；", matches);
    }

    private static String displayType(Class<?> type) {
        if (type == Integer.class || type == int.class) return "整数";
        if (type == Long.class || type == long.class) return "长整数";
        if (type == Double.class || type == double.class || type == Float.class || type == float.class) return "小数";
        if (type == Boolean.class || type == boolean.class) return "布尔值（true/false）";
        if (type == String.class) return "字符串";
        if (List.class.isAssignableFrom(type)) return "列表";
        return type.getSimpleName();
    }

    private static String formatValue(Object value) {
        String text = value instanceof String string ? '"' + string + '"' : String.valueOf(value);
        int limit = 500;
        return text.length() <= limit ? text : text.substring(0, limit) + "…（已截断）";
    }

    public record ReloadResult(boolean success, int loadedFiles, String detail) {
        static ReloadResult success(int loadedFiles) {
            return new ReloadResult(true, loadedFiles, "");
        }

        static ReloadResult failure(String detail) {
            return new ReloadResult(false, 0, detail);
        }
    }

    private static final class ReloadableConfig {
        private final ModConfig config;
        private final ModConfigSpec spec;

        private ReloadableConfig(ModConfig config, ModConfigSpec spec) {
            this.config = config;
            this.spec = spec;
        }

        private ModConfig config() { return config; }
        private ModConfigSpec spec() { return spec; }
    }

    private record PreparedConfig(ReloadableConfig target, CommentedConfig checked) {}
    private record AppliedConfig(ReloadableConfig target, IConfigSpec.ILoadedConfig loaded,
                                 CommentedConfig previous) {}
    private record ConfigIssue(ConfigSpec.CorrectionAction action, List<String> keyPath,
                               Object oldValue, Object correctedValue) {}

    /**
     * 保留 NeoForge 原有的加载、备份与修正流程，只为值修正补充可定位的日志。
     */
    private static final class DetailedLoggingConfigSpec implements IConfigSpec {
        private final String fileName;
        private final ModConfigSpec delegate;

        private DetailedLoggingConfigSpec(String fileName, ModConfigSpec delegate) {
            this.fileName = fileName;
            this.delegate = delegate;
        }

        @Override
        public boolean isEmpty() {
            return delegate.isEmpty();
        }

        @Override
        public void validateSpec(ModConfig config) {
            delegate.validateSpec(config);
        }

        @Override
        public boolean isCorrect(UnmodifiableCommentedConfig config) {
            return delegate.isCorrect(config);
        }

        @Override
        public void correct(CommentedConfig config) {
            delegate.correct(config, (action, keyPath, oldValue, newValue) ->
                    logInvalidValue(fileName, delegate,
                            new ConfigIssue(action, List.copyOf(keyPath), oldValue, newValue)));
        }

        @Override
        public void acceptConfig(ILoadedConfig config) {
            delegate.acceptConfig(config);
        }
    }

    static String configPath(String fileName) {
        return migrateConfig(Path.of(""), fileName);
    }

    static String configPath(String category, String fileName) {
        return migrateConfig(Path.of(category), fileName);
    }

    private static String migrateConfig(Path relativeDirectory, String fileName) {
        Path configRoot = FMLPaths.CONFIGDIR.get();
        Path sharedDirectory = configRoot.resolve(CONFIG_DIRECTORY);
        Path configDirectory = sharedDirectory.resolve(relativeDirectory);
        Path targetPath = configDirectory.resolve(fileName);
        try {
            Files.createDirectories(configDirectory);
            if (!Files.exists(targetPath)) {
                List<Path> legacyPaths = new ArrayList<>();
                String category = relativeDirectory.toString().replace('\\', '/');
                if ("machines".equals(category)) legacyPaths.add(sharedDirectory.resolve("machine").resolve(fileName));
                if ("stations".equals(category)) legacyPaths.add(sharedDirectory.resolve("station").resolve(fileName));
                legacyPaths.add(sharedDirectory.resolve(fileName));
                legacyPaths.add(configRoot.resolve(fileName));
                for (Path legacyPath : legacyPaths) {
                    if (Files.isRegularFile(legacyPath) && !legacyPath.equals(targetPath)) {
                        Files.move(legacyPath, targetPath);
                        break;
                    }
                }
            }
        } catch (IOException exception) {
            throw stateFailure(text("message.create_aerofreight.validation.config_prepare", "无法准备 Create: AeroFreight 配置目录: %s", configDirectory), exception);
        }
        String relative = relativeDirectory.toString().replace('\\', '/');
        return CONFIG_DIRECTORY + "/" + (relative.isEmpty() ? "" : relative + "/") + fileName;
    }

    /**
     * 旧文件同时承担自然订单和特殊券订单。升级时保留 default 为普通模板，
     * 其余自定义模板移入特殊模板文件，保持旧版“特殊券只抽自定义模板”的含义。
     */
    private static void migrateLegacyOrderTemplates() {
        Path configRoot = FMLPaths.CONFIGDIR.get();
        Path sharedDirectory = configRoot.resolve(CONFIG_DIRECTORY);
        Path oldNested = sharedDirectory.resolve("create_aerofreight-order-templates-common.toml");
        Path oldRoot = configRoot.resolve("create_aerofreight-order-templates-common.toml");
        Path source = Files.isRegularFile(oldNested) ? oldNested : Files.isRegularFile(oldRoot) ? oldRoot : null;
        if (source == null) return;

        Path ordersDirectory = sharedDirectory.resolve("orders");
        Path normalTarget = ordersDirectory.resolve("create_aerofreight-normal-order-templates-common.toml");
        Path specialTarget = ordersDirectory.resolve("create_aerofreight-special-order-templates-common.toml");
        try {
            Files.createDirectories(ordersDirectory);
            List<String> entries = readTomlStringArray(source, "orders");
            List<String> normal = entries.stream().filter(ModConfigs::isDefaultOrder).toList();
            List<String> special = entries.stream().filter(entry -> !isDefaultOrder(entry)).toList();
            if (normal.isEmpty()) normal = List.of("default|cargo=random|size=random|type=random|chance=1.0");
            if (!Files.exists(normalTarget)) writeOrderTemplateConfig(normalTarget, normal);
            if (!Files.exists(specialTarget)) writeOrderTemplateConfig(specialTarget, special);
            if (Files.exists(normalTarget) && Files.exists(specialTarget)) {
                Path backup = ordersDirectory.resolve("create_aerofreight-order-templates-common.legacy.toml.bak");
                int suffix = 1;
                while (Files.exists(backup)) {
                    backup = ordersDirectory.resolve("create_aerofreight-order-templates-common.legacy-" + suffix++ + ".toml.bak");
                }
                Files.move(source, backup);
            }
        } catch (IOException exception) {
            throw stateFailure(text("message.create_aerofreight.validation.config_split", "无法拆分旧订单模板配置: %s", source), exception);
        }
    }

    private static boolean isDefaultOrder(String entry) {
        int separator = entry.indexOf('|');
        String id = (separator < 0 ? entry : entry.substring(0, separator)).trim();
        return "default".equalsIgnoreCase(id);
    }

    private static List<String> readTomlStringArray(Path path, String key) throws IOException {
        String text = Files.readString(path);
        int assignment = text.indexOf(key);
        int opening = assignment < 0 ? -1 : text.indexOf('[', assignment + key.length());
        if (opening < 0) return List.of();
        List<String> values = new ArrayList<>();
        boolean inString = false;
        boolean escaped = false;
        StringBuilder value = new StringBuilder();
        for (int i = opening + 1; i < text.length(); i++) {
            char current = text.charAt(i);
            if (!inString && current == ']') break;
            if (!inString) {
                if (current == '"') {
                    inString = true;
                    value.setLength(0);
                }
                continue;
            }
            if (escaped) {
                value.append(switch (current) {
                    case 'n' -> '\n';
                    case 'r' -> '\r';
                    case 't' -> '\t';
                    default -> current;
                });
                escaped = false;
            } else if (current == '\\') {
                escaped = true;
            } else if (current == '"') {
                values.add(value.toString());
                inString = false;
            } else {
                value.append(current);
            }
        }
        return values;
    }

    private static void writeOrderTemplateConfig(Path path, List<String> entries) throws IOException {
        StringBuilder text = new StringBuilder("orders = [\n");
        for (String entry : entries) {
            text.append("    \"").append(entry.replace("\\", "\\\\").replace("\"", "\\\""))
                    .append("\",\n");
        }
        text.append("]\n");
        Files.writeString(path, text);
    }
}
