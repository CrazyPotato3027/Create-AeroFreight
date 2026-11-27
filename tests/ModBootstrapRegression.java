// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/ModBootstrapRegression.java .
/** 验证模组主入口只负责组合，配置、注册表和 NeoForge 事件由独立适配器承接。 */
public final class ModBootstrapRegression {
    private static final String PACKAGE_PATH = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String generated = read(root, "GeneratedMod.java");
        String bootstrap = read(root, "bootstrap/ModBootstrap.java");
        String clientEvents = read(root, "ClientModEvents.java");
        String configs = read(root, "infrastructure/config/ModConfigs.java");
        String normalOrders = read(root, "FreightOrdersConfig.java");
        String specialOrders = read(root, "SpecialFreightOrdersConfig.java");
        String playerStations = read(root, "PlayerStationData.java");
        String registries = read(root, "registry/ModRegistries.java");
        String capabilities = read(root, "infrastructure/neoforge/ModCapabilities.java");
        String network = read(root, "infrastructure/neoforge/ModNetwork.java");
        String serverEvents = read(root, "infrastructure/neoforge/ServerEvents.java");

        String constructor = section(generated, "public GeneratedMod(", "private static DeferredItem<BlockItem>");
        require(constructor.contains("ModBootstrap.initialize(modBus, modContainer);"),
                "the mod constructor must delegate to the bootstrap composition root");
        require(!constructor.contains("registerConfig(")
                        && !constructor.contains(".register(modBus)")
                        && !constructor.contains("addListener("),
                "the mod constructor must not contain infrastructure wiring details");

        for (String dependency : new String[]{"ModConfigs", "ModRegistries", "ModCapabilities", "ModNetwork", "ServerEvents"}) {
            require(bootstrap.contains(dependency + ".register("),
                    "bootstrap must wire " + dependency);
        }
        require(!bootstrap.contains("ClientModEvents")
                        && !bootstrap.contains("net.minecraft.client"),
                "common bootstrap must not link client-only classes on a dedicated server");
        require(clientEvents.contains("@EventBusSubscriber(modid = GeneratedMod.MOD_ID, value = Dist.CLIENT)"),
                "client mod event handlers must run only on the physical client");
        for (String listener : new String[]{"registerCageParticles", "registerTractorRenderer", "registerScreens",
                "registerClientReloadListeners", "registerItemProperties"}) {
            require(java.util.regex.Pattern.compile("@SubscribeEvent\\s+public static void " + listener + "\\(")
                            .matcher(clientEvents).find(), "unregistered client listener: " + listener);
        }

        String[] configFiles = {
                "create_aerofreight-packing-machine-common.toml",
                "create_aerofreight-order-machine-common.toml",
                "create_aerofreight-common.toml",
                "create_aerofreight-accepted-order-lifetime-common.toml",
                "create_aerofreight-player-station-limit-common.toml",
                "create_aerofreight-normal-order-templates-common.toml",
                "create_aerofreight-special-order-templates-common.toml"
        };
        for (String configFile : configFiles) {
            require(configs.contains(configFile), "missing config registration: " + configFile);
        }
        require(configs.contains("CONFIG_DIRECTORY = \"CreateAeroFreight\"")
                        && configs.contains("configPath(\"orders\"")
                        && configs.contains("configPath(\"machines\"")
                        && configs.contains("configPath(\"stations\"")
                        && configs.contains("RewardPoolFileConfig.prepareDefaultsAndMigrate()")
                        && configs.contains("migrateLegacyOrderTemplates()")
                        && configs.contains("Files.move(source, backup)"),
                "config adapter must preserve the shared directory and legacy migration");
        require(configs.contains("public static synchronized ReloadResult reloadAll()")
                        && configs.contains("new TomlParser().parse(reader)")
                        && configs.contains("target.spec().correct(checked, invalidValue, commentOnly)")
                        && configs.contains("replaceConfig(loaded.config(), candidate.checked())")
                        && configs.contains("candidate.target().spec().acceptConfig(loaded)")
                        && !configs.contains("implements IConfigSpec.ILoadedConfig"),
                "config adapter must validate every local TOML before atomically applying a hot reload");
        require(normalOrders.contains("参与配送站自然刷新")
                        && specialOrders.contains("不会自然刷新")
                        && specialOrders.contains("ticketRefreshDisabled=true")
                        && playerStations.contains("SpecialFreightOrdersConfig.templates()")
                        && playerStations.contains("!template.ticketRefreshDisabled()")
                        && playerStations.contains("isConfiguredStationDestination"),
                "normal and special templates must have separate refresh boundaries and destination validation");

        for (String registry : new String[]{"BLOCKS", "BLOCK_ENTITY_TYPES", "ITEMS", "MENUS",
                "CREATIVE_TABS", "STRUCTURE_TYPES", "STRUCTURE_PIECES"}) {
            require(registries.contains("GeneratedMod." + registry + ".register(modBus);"),
                    "missing deferred register binding: " + registry);
        }

        require(capabilities.contains("GeneratedMod.PACKING_MACHINE.get()")
                        && capabilities.contains("GeneratedMod.ORDER_MACHINE.get()"),
                "both machine item capabilities must remain registered");
        for (String payload : new String[]{"PlatformGroupPayload", "PlayerPlatformSyncPayload",
                "PlayerOrderSyncPayload", "WaypointSyncPayload", "WaypointRequestPayload"}) {
            require(network.contains(payload + ".TYPE"), "missing payload registration: " + payload);
        }

        require(!serverEvents.contains("ServerEvents::onRightClickItem")
                        && serverEvents.contains("ServerEvents::onRegisterCommands")
                        && serverEvents.contains("ServerEvents::onServerTick")
                        && serverEvents.contains("GeneratedMod.tickServerLevel(level);"),
                "服务器事件适配器必须移除磁石指南针复位监听，并保留指令和服务器 tick 路由");
        require(!serverEvents.contains("adminCommand(\"createaerofreight\")")
                        && serverEvents.contains("COMMAND_ROOT = \"create_aerofreight\"")
                        && serverEvents.contains("adminCommand(COMMAND_ROOT)")
                        && !serverEvents.contains("adminCommand(GeneratedMod.MOD_ID)")
                        && serverEvents.contains("Commands.literal(\"reload_config\")")
                        && serverEvents.contains("ModConfigs.reloadAll()")
                        && serverEvents.contains("CargoTemplateService.clearCache()")
                        && serverEvents.contains("WildStationTemplateService.clearCache()")
                        && serverEvents.contains("GeneratedMod.clearConfigurationCaches()"),
                "reload_config must remain administrator-only and invalidate all configuration-derived caches");
        require(generated.contains("public static void tickServerLevel(ServerLevel level)")
                        && generated.contains("pumpDestinationDiscovery(level);")
                        && generated.contains("data.tick(level);")
                        && generated.contains("StationServices.data().playerStations(level).tick(level);"),
                "the extracted server tick entry must retain station and order maintenance");

        System.out.println("模组入口回归通过：配置、注册表、能力、网络和服务器事件已分层且接线完整。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(PACKAGE_PATH + relative));
    }

    private static String section(String source, String startMarker, String endMarker) {
        int start = source.indexOf(startMarker);
        int end = source.indexOf(endMarker, start);
        require(start >= 0 && end > start, "source section markers not found");
        return source.substring(start, end);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
