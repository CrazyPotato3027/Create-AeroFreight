// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.application.order.WeightedSelector;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

// Run with JDK 21 after main classes are compiled.
/** Verifies weighted behavior plus parser, persistence, network and editor separation boundaries. */
public final class OrderArchitectureRegression {
    private static final String ROOT = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        Map<String, Double> weights = Map.of("small", 1.0D, "large", 3.0D);
        List<String> candidates = List.of("small", "large");
        require("small".equals(WeightedSelector.select(candidates, weights::get, () -> 0.0D)),
                "the first weighted interval must include zero");
        require("small".equals(WeightedSelector.select(candidates, weights::get, () -> 0.249999D)),
                "the first interval must preserve its relative weight");
        require("large".equals(WeightedSelector.select(candidates, weights::get, () -> 0.25D)),
                "an exact interval boundary must advance to the next candidate");
        require("large".equals(WeightedSelector.select(candidates, weights::get, () -> 1.0D)),
                "a defensive unit-value clamp must still choose the final candidate");
        require(WeightedSelector.select(List.of(), value -> 1.0D, () -> 0.5D) == null,
                "empty weighted pools must resolve to null");
        Map<String, Double> extremeWeights = Map.of("first", Double.MAX_VALUE, "second", Double.MAX_VALUE);
        require("second".equals(WeightedSelector.select(
                        List.of("first", "second"), extremeWeights::get, () -> 0.75D)),
                "finite extreme weights must be normalized instead of overflowing their sum");

        String config = read(root, "FreightOrdersConfig.java");
        String parser = read(root, "application/order/OrderTemplateParser.java");
        String resolver = read(root, "application/order/CargoTemplateResolver.java");
        String rules = read(root, "application/order/FreightOrderRules.java");
        String stationData = read(root, "StationWorldData.java");
        String playerData = read(root, "PlayerStationData.java");
        String factory = read(root, "FreightOrderFactory.java");
        String orderPool = read(root, "application/order/OrderPoolService.java");
        String geometry = read(root, "application/order/OrderDestinationGeometry.java");
        String activeOrder = read(root, "ActiveFreightOrder.java");
        String provenance = read(root, "infrastructure/persistence/OrderProvenanceCodec.java");
        String dataVersions = read(root, "infrastructure/persistence/FreightDataVersions.java");
        String persistenceSchema = read(root, "infrastructure/persistence/FreightPersistenceSchema.java");
        String network = read(root, "infrastructure/network/OrderNetworkProtocol.java");
        String editor = read(root, "client/AdminOrderEditorScreen.java");
        String optionFormatter = read(root, "client/editor/CargoTemplateOptionFormatter.java");
        String introductions = read(root, "infrastructure/config/OrderIntroductionConfig.java");

        require(config.contains("OrderTemplateParser.parse(text)")
                        && config.contains("CargoTemplateResolver.resolve(this, random, fallback)")
                        && config.contains("WeightedSelector.select(candidates, OrderTemplate::chance"),
                "the configuration facade must delegate parsing and weighted resolution");
        require(parser.contains("parseCargoTemplates") && resolver.contains("randomOrderSpecifications()"),
                "parsing and runtime cargo resolution must have separate components");
        require(stationData.contains("FreightOrderRules.timeLimitTicks")
                        && rules.contains("horizontalDistanceBlocks")
                        && rules.contains("rewardScalePercent")
                        && rules.contains("scaledPayout")
                        && rules.contains("destinationName"),
                "all pending-order types must share distance, deadline, payout and destination-name rules");
        require(stationData.contains("FreightOrderFactory.createPlayer")
                        && stationData.contains("FreightOrderFactory.createWild")
                        && stationData.contains("FreightOrderFactory.createModifier")
                        && factory.contains("new StationWorldData.FreightOrder")
                        && factory.contains("OrderIntroductionConfig.resolve"),
                "SavedData must delegate normal pending-order construction to one factory");
        require(stationData.contains("OrderPoolService.expire")
                        && playerData.contains("OrderPoolService.expire")
                        && stationData.contains("OrderPoolService.removeById")
                        && playerData.contains("OrderPoolService.removeById")
                        && orderPool.contains("makeRoomForOne"),
                "wild and player stations must share pending-order lifecycle operations");
        require(stationData.contains("OrderDestinationGeometry.within")
                        && playerData.contains("OrderDestinationGeometry.within")
                        && geometry.contains("horizontalDistanceSquared")
                        && geometry.contains("includeMinimum")
                        && geometry.contains("includeMaximum"),
                "wild and player destination adapters must share exact distance-boundary calculations");
        require(stationData.contains("OrderProvenanceCodec.write")
                        && activeOrder.contains("OrderProvenanceCodec.read")
                        && provenance.contains("FreightPersistenceSchema.ORDER_DATA_VERSION")
                        && persistenceSchema.contains("ORDER_DATA_VERSION = \"OrderDataVersion\"")
                        && provenance.contains("OrderTemplateSource.MODIFIER"),
                "available and active orders must share one provenance migration codec");
        require(stationData.contains("FreightDataVersions.writeSavedData(tag)")
                        && playerData.contains("FreightDataVersions.writeSavedData(tag)")
                        && dataVersions.contains("CURRENT_SAVED_DATA = 2"),
                "both SavedData roots must carry an explicit shared data version");
        require(stationData.contains("OrderNetworkProtocol.writeHeader(buffer)")
                        && activeOrder.contains("OrderNetworkProtocol.readHeader(buffer)")
                        && network.contains("Unsupported freight order network version"),
                "order network snapshots must reject unknown layouts explicitly");
        require(editor.contains("CargoTemplateOptionFormatter.label")
                        && optionFormatter.contains("rawFile(")
                        && optionFormatter.contains("size.replace('x', '×')"),
                "editor display labels must not leak into saved NBT file names");
        require(introductions.contains("WeightedSelector.select(values, weight, random::nextDouble)"),
                "order introductions must share the overflow-safe weighted selector");

        System.out.println("订单架构回归通过：加权选择、解析、存档迁移、网络版本与编辑器格式化边界均有效。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(ROOT + relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
