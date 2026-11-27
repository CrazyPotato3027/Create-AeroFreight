// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/LifecycleEventApiRegression.java .
/** 验证订单和货物生命周期事件保持在稳定 API 包并接入主要业务路径。 */
public final class LifecycleEventApiRegression {
    private static final String ROOT = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String api = read(root, "api/CreateAeroFreightApi.java");
        String hooks = read(root, "infrastructure/neoforge/FreightLifecycleEvents.java");
        String dispatch = read(root, "block/DispatchStationBlock.java");
        String playerDispatch = read(root, "block/PlayerDispatchStationBlock.java");
        String collision = read(root, "block/ModifierCargoCollision.java");

        require(api.contains("public static final int VERSION = 14"),
                "lifecycle event API must increment the public API version");
        String snapshot = read(root, "api/event/FreightOrderSnapshot.java");
        String activeOrder = read(root, "ActiveFreightOrder.java");
        String stationData = read(root, "StationWorldData.java");
        String playerStationData = read(root, "PlayerStationData.java");
        String provenance = read(root, "infrastructure/persistence/OrderProvenanceCodec.java");
        String persistenceSchema = read(root, "infrastructure/persistence/FreightPersistenceSchema.java");
        require(snapshot.contains("String templateId, OrderTemplateSource templateSource")
                        && snapshot.contains("boolean specialTemplate()")
                        && snapshot.contains("boolean normalTemplate()"),
                "order snapshots must expose stable template identity and source helpers");
        require(activeOrder.contains("OrderProvenanceCodec.write") && activeOrder.contains("OrderProvenanceCodec.read")
                        && stationData.contains("OrderProvenanceCodec.write")
                        && stationData.contains("OrderProvenanceCodec.read")
                        && provenance.contains("FreightPersistenceSchema.ORDER_TEMPLATE_ID")
                        && provenance.contains("FreightPersistenceSchema.ORDER_TEMPLATE_SOURCE")
                        && persistenceSchema.contains("ORDER_TEMPLATE_ID = \"OrderTemplateId\"")
                        && persistenceSchema.contains("ORDER_TEMPLATE_SOURCE = \"OrderTemplateSource\""),
                "template identity and source must survive pending and active order persistence");
        require(playerStationData.contains("special ? OrderTemplateSource.SPECIAL : OrderTemplateSource.NORMAL"),
                "special-ticket orders must be marked at their generation boundary");
        for (String event : new String[]{"OrderAcceptedEvent", "OrderCompletedEvent", "OrderCancelledEvent",
                "CargoGeneratedEvent", "CargoDamagedEvent", "CargoSubmittedEvent", "CargoDeletedEvent"}) {
            String source = read(root, "api/event/" + event + ".java");
            require(source.contains("public final class " + event), event + " must remain public and stable");
        }
        require(hooks.contains("NeoForge.EVENT_BUS.post(new OrderAcceptedEvent")
                        && hooks.contains("NeoForge.EVENT_BUS.post(new OrderCompletedEvent")
                        && hooks.contains("NeoForge.EVENT_BUS.post(new OrderCancelledEvent")
                        && hooks.contains("NeoForge.EVENT_BUS.post(new CargoGeneratedEvent")
                        && hooks.contains("NeoForge.EVENT_BUS.post(new CargoDamagedEvent")
                        && hooks.contains("NeoForge.EVENT_BUS.post(new CargoSubmittedEvent")
                        && hooks.contains("NeoForge.EVENT_BUS.post(new CargoDeletedEvent"),
                "all stable lifecycle events must be posted through the common bridge");
        require(dispatch.contains("postOrderAccepted") && dispatch.contains("postOrderCompleted")
                        && dispatch.contains("postOrderCancelled") && dispatch.contains("postCargoSubmitted"),
                "wild station order lifecycle must publish public events");
        require(playerDispatch.contains("postOrderAccepted") && playerDispatch.contains("postOrderCompleted")
                        && playerDispatch.contains("postCargoSubmitted"),
                "player station order lifecycle must publish public events");
        require(collision.contains("CargoDamageCause.COLLISION"),
                "modifier cargo collision damage must publish the public damage event");
        System.out.println("生命周期事件 API 回归通过：订单和货物事件已接入稳定公共边界。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(ROOT + relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
