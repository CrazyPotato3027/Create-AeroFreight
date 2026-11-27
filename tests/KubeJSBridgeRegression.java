// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/KubeJSBridgeRegression.java .
/** 验证 KubeJS 桥接保持可选，并覆盖公共注册点与生命周期事件。 */
public final class KubeJSBridgeRegression {
    private static final String JAVA_ROOT =
            "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String api = read(root, JAVA_ROOT + "api/CreateAeroFreightApi.java");
        String catalog = read(root, JAVA_ROOT + "compat/kubejs/AeroFreightKubeJSEvents.java");
        String plugin = read(root, JAVA_ROOT + "compat/kubejs/CreateAeroFreightKubeJSPlugin.java");
        String mods = read(root, "src/main/resources/META-INF/neoforge.mods.toml");
        String plugins = read(root, "src/main/resources/kubejs.plugins.txt").trim();
        String classFilter = read(root, "src/main/resources/kubejs.classfilter.txt").trim();

        require(api.contains("public static final int VERSION = 14"),
                "KubeJS bridge must advance the public API version");
        require(mods.contains("modId=\"kubejs\"") && mods.contains("type=\"optional\"")
                        && mods.contains("versionRange=\"[2101.7.0,)\""),
                "KubeJS must remain an optional dependency");
        require(plugins.equals(
                        "cn.blockforge.generated.createareofreight.compat.kubejs.CreateAeroFreightKubeJSPlugin create_aerofreight"),
                "KubeJS must discover the bridge through its plugin descriptor");
        require(classFilter.equals("+cn.blockforge.generated.createareofreight.api"),
                "scripts must only receive direct Java access to the stable public API package");
        require(catalog.contains("EventGroup.of(\"AeroFreightEvents\")"),
                "bridge must expose the documented AeroFreightEvents group");
        for (String name : new String[]{"registerRewardPresets", "registerRewardPools", "registerCargoSpecifications",
                "registerModifiers", "registerStationStructures", "registerOrderIntroductionVariables", "registerOrderEconomies", "registerOrderPricing", "customizeReward",
                "orderAccepted", "orderCompleted", "orderCancelled", "cargoGenerated",
                "cargoDamaged", "cargoSubmitted", "cargoDeleted"}) {
            require(catalog.contains("\"" + name + "\""),
                    "KubeJS event catalog is missing " + name);
        }
        require(plugin.contains("registerRewardStackCustomizer(new KubeJSRewardStackCustomizer())")
                        && plugin.contains("private static final AtomicBoolean INITIALIZED")
                        && plugin.contains("private static final AtomicBoolean REGISTRATIONS_POSTED")
                        && plugin.contains("afterScriptsLoaded(ScriptManager manager)")
                        && plugin.contains("manager.scriptType.isStartup()"),
                "bridge registration must be singleton-safe across script reloads");
        for (String event : new String[]{"OrderAcceptedEvent", "OrderCompletedEvent",
                "OrderCancelledEvent", "CargoGeneratedEvent", "CargoDamagedEvent",
                "CargoSubmittedEvent", "CargoDeletedEvent"}) {
            require(plugin.contains("on" + event.substring(0, event.length() - "Event".length())),
                    "lifecycle bridge is missing " + event);
        }

        System.out.println("KubeJS 桥接回归通过：可选加载、注册入口和生命周期事件均已覆盖。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
