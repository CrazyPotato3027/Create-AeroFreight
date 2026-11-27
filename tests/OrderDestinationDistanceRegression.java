// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/OrderDestinationDistanceRegression.java .
/** 验证订单距离配置覆盖普通与友谊目的地，同时保留特殊和词条订单的独立规则。 */
public final class OrderDestinationDistanceRegression {
    private static final String ROOT = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String config = read(root, "OrderDestinationDistanceConfig.java");
        String registration = read(root, "infrastructure/config/ModConfigs.java");
        String wild = read(root, "StationWorldData.java");
        String player = read(root, "PlayerStationData.java");
        String discovery = read(root, "GeneratedMod.java");
        String orders = read(root, "FreightOrdersConfig.java");
        String parser = read(root, "application/order/OrderTemplateParser.java");

        require(config.contains("normalMinDistance") && config.contains("normalMaxDistance")
                        && config.contains("friendMinDistance") && config.contains("friendMaxDistance")
                        && config.contains("Math.max(normalMinDistance() + 1")
                        && config.contains("Math.max(friendMinDistance() + 1"),
                "distance config must expose safe lower and upper bounds for normal and friend orders");
        require(registration.contains("OrderDestinationDistanceConfig.SPEC")
                        && registration.contains("configPath(\"orders\", \"create_aerofreight-order-destination-distance-common.toml\")"),
                "distance config must be generated in the unified CreateAeroFreight orders directory");
        require(wild.contains("OrderDestinationDistanceConfig.normalMaxDistance()")
                        && discovery.contains("new DestinationRange(source.immutable(), minimum, maximum)")
                        && wild.contains("minimumDistance, maximumDistance"),
                "wild station filtering and discovery cache keys must follow live normal-order bounds");
        require(player.contains("OrderDestinationDistanceConfig.normalMinDistance()")
                        && player.contains("OrderDestinationDistanceConfig.normalMaxDistance()")
                        && player.contains("OrderDestinationDistanceConfig.friendMinDistance()")
                        && player.contains("OrderDestinationDistanceConfig.friendMaxDistance()"),
                "player station normal and friend destinations must use their configured bounds");
        require(discovery.contains("OrderDestinationDistanceConfig.normalMinDistance()")
                        && discovery.contains("OrderDestinationDistanceConfig.normalMaxDistance()"),
                "background theoretical-station discovery must use the same configured normal range");
        require(config.contains("固定") || player.contains("fixedDestination"),
                "fixed-destination special orders must retain an explicit independent rule");
        require(parser.contains("case \"mindistance\", \"minimumdistance\"")
                        && parser.contains("case \"maxdistance\", \"maximumdistance\"")
                        && orders.contains("resolveMinimumDestinationDistance")
                        && orders.contains("resolveMaximumDestinationDistance")
                        && orders.contains("acceptsDestinationDistance"),
                "order templates must parse optional per-template distance bounds and resolve auto values from globals");
        require(player.contains("chooseTemplateDestination")
                        && player.contains("template.resolveMinimumDestinationDistance()")
                        && player.contains("template.resolveMaximumDestinationDistance()")
                        && wild.contains("chooseDestination(level, station, generation.template())")
                        && wild.contains("int minimum = template.resolveMinimumDestinationDistance();")
                        && wild.contains("int maximum = template.resolveMaximumDestinationDistance();")
                        && wild.contains("destinationCandidates(source, minimum, maximum)"),
                "player and wild stations must apply per-template distance bounds during destination selection");

        System.out.println("订单目的地距离配置回归通过：普通、友谊与独立特殊范围边界均已锁定。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(ROOT + relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
