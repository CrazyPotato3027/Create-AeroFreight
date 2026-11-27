// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.CargoIndexSavedData;
import cn.blockforge.generated.createareofreight.CargoIndexService;
import cn.blockforge.generated.createareofreight.api.event.CargoDamageCause;
import cn.blockforge.generated.createareofreight.api.event.CargoDamagedEvent;
import cn.blockforge.generated.createareofreight.api.event.CargoDeletedEvent;
import cn.blockforge.generated.createareofreight.api.event.CargoDeletionReason;
import cn.blockforge.generated.createareofreight.api.event.CargoGeneratedEvent;
import cn.blockforge.generated.createareofreight.api.event.CargoGenerationReason;
import cn.blockforge.generated.createareofreight.api.event.CargoSubmittedEvent;
import cn.blockforge.generated.createareofreight.api.event.FreightCargoSnapshot;
import cn.blockforge.generated.createareofreight.api.event.FreightOrderSnapshot;
import cn.blockforge.generated.createareofreight.api.event.OrderAcceptedEvent;
import cn.blockforge.generated.createareofreight.api.event.OrderCancellationReason;
import cn.blockforge.generated.createareofreight.api.event.OrderCancelledEvent;
import cn.blockforge.generated.createareofreight.api.event.OrderCompletedEvent;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** 把内部订单和 Sable 货物状态转换为稳定公共快照，并统一向 NeoForge 总线发布。 */
public final class FreightLifecycleEvents {
    private static final Map<MinecraftServer, Set<UUID>> DELETION_NOTIFICATIONS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    /** Notification listeners cannot abort cargo removal, order persistence or reward settlement. */
    private static void notifySafely(Runnable notification) {
        try {
            notification.run();
        } catch (RuntimeException exception) {
            LOGGER.error("Freight lifecycle notification failed; the operation will continue", exception);
        }
    }

    private FreightLifecycleEvents() {}

    public static FreightOrderSnapshot snapshot(ActiveFreightOrder order) {
        UUID cargoId = null;
        try {
            if (order.cargoSublevelUuid() != null && !order.cargoSublevelUuid().isBlank()) {
                cargoId = UUID.fromString(order.cargoSublevelUuid());
            }
        } catch (IllegalArgumentException ignored) {
        }
        return new FreightOrderSnapshot(order.id(), order.orderTemplateId(), order.orderTemplateSource(),
                order.cargoType(), order.rewardPool(), order.orderType(),
                order.express(), order.distanceBlocks(), order.weight(), order.width(), order.height(), order.length(),
                order.payout(), order.timeLimitTicks(), order.rewardScalePercent(), order.rewardSeed(),
                order.acceptedAt(), order.deadline(), order.sourceStation(), order.destination(),
                order.destinationName(), order.cargoOrigin(), cargoId, order.modifierData(),
                order.deliveryIntegrity(), order.rewardOptions().generalEnabled(), order.rewardOptions().specialEnabled(),
                order.rewardOptions().experienceEnabled(), order.animalRequirement(), order.economy().apiPrice());
    }

    public static void postOrderAccepted(ServerLevel level, ServerPlayer owner, ActiveFreightOrder order) {
        notifySafely(() -> NeoForge.EVENT_BUS.post(new OrderAcceptedEvent(level, owner, snapshot(order))));
    }

    public static void postOrderCompleted(ServerLevel level, ServerPlayer owner, ServerPlayer submitter,
                                          BlockPos station, ActiveFreightOrder order) {
        notifySafely(() -> NeoForge.EVENT_BUS.post(new OrderCompletedEvent(level, owner, submitter, station, snapshot(order))));
    }

    public static void postOrderCancelled(ServerLevel level, ServerPlayer owner, ActiveFreightOrder order,
                                          OrderCancellationReason reason) {
        if (level == null || owner == null || order == null) return;
        notifySafely(() -> NeoForge.EVENT_BUS.post(new OrderCancelledEvent(
                level, owner.getUUID(), owner, snapshot(order), reason)));
    }

    public static void postCargoGenerated(ServerLevel level, ServerSubLevel cargo, ServerPlayer actor,
                                          int width, int height, int length,
                                          CargoGenerationReason reason) {
        if (level == null || cargo == null || cargo.isRemoved()) return;
        clearDeletionNotification(level.getServer(), cargo.getUniqueId());
        notifySafely(() -> NeoForge.EVENT_BUS.post(new CargoGeneratedEvent(level,
                snapshot(level, cargo, width, height, length), actor, reason)));
    }

    public static void postCargoDamaged(ServerSubLevel cargo, BlockPos blockPosition, BlockState state,
                                        ServerPlayer actor, CargoDamageCause cause) {
        if (cargo == null || cargo.isRemoved()) return;
        ServerLevel level = cargo.getLevel();
        if (!CargoIndexService.isIndexed(level, cargo.getUniqueId())) return;
        notifySafely(() -> NeoForge.EVENT_BUS.post(new CargoDamagedEvent(level, snapshot(level, cargo, 0, 0, 0),
                blockPosition, state, actor, cause)));
    }

    public static void postCargoSubmitted(ServerLevel level, ServerPlayer carrier, ServerPlayer submitter,
                                          BlockPos station, ActiveFreightOrder order) {
        FreightOrderSnapshot orderSnapshot = snapshot(order);
        FreightCargoSnapshot cargoSnapshot = snapshot(level, orderSnapshot, carrier.getUUID());
        notifySafely(() -> NeoForge.EVENT_BUS.post(new CargoSubmittedEvent(level, cargoSnapshot, orderSnapshot,
                carrier, submitter, station)));
    }

    public static void postCargoDeleted(ServerLevel level, ActiveFreightOrder order, UUID ownerId,
                                        ServerPlayer actor, CargoDeletionReason reason) {
        if (level == null || order == null) return;
        FreightOrderSnapshot orderSnapshot = snapshot(order);
        UUID cargoId = orderSnapshot.cargoId();
        if (cargoId == null || !markDeletionNotified(level.getServer(), cargoId)) return;
        notifySafely(() -> NeoForge.EVENT_BUS.post(new CargoDeletedEvent(
                level, snapshot(level, orderSnapshot, ownerId), actor, reason)));
    }

    public static void postCargoDeleted(ServerLevel level, ServerSubLevel cargo, ServerPlayer actor,
                                        CargoDeletionReason reason) {
        if (level == null || cargo == null || !markDeletionNotified(level.getServer(), cargo.getUniqueId())) return;
        notifySafely(() -> NeoForge.EVENT_BUS.post(new CargoDeletedEvent(level, snapshot(level, cargo, 0, 0, 0), actor, reason)));
    }

    public static void postCargoDeleted(ServerLevel level, CargoIndexSavedData.CargoRecord record,
                                        ServerPlayer actor, CargoDeletionReason reason) {
        if (level == null || record == null || !markDeletionNotified(level.getServer(), record.uuid())) return;
        notifySafely(() -> NeoForge.EVENT_BUS.post(new CargoDeletedEvent(level, snapshot(level, record), actor, reason)));
    }

    private static FreightCargoSnapshot snapshot(ServerLevel level, ServerSubLevel cargo,
                                                 int width, int height, int length) {
        CompoundTag data = cargo.getUserDataTag();
        String orderId = data == null ? "" : data.getString(CargoIndexService.ORDER_ID);
        String cargoType = data == null ? "" : data.getString(CargoIndexService.CARGO_TYPE);
        UUID owner = data != null && data.hasUUID(CargoIndexService.ORDER_OWNER)
                ? data.getUUID(CargoIndexService.ORDER_OWNER) : null;
        long acceptedAt = data == null ? 0L : data.getLong(CargoIndexService.ACCEPTED_AT);
        return new FreightCargoSnapshot(cargo.getUniqueId(), orderId, cargoType, owner,
                level.dimension().location(), cargoCenter(cargo), width, height, length, acceptedAt);
    }

    private static FreightCargoSnapshot snapshot(ServerLevel level, FreightOrderSnapshot order, UUID ownerId) {
        UUID cargoId = order.cargoId();
        if (cargoId == null) cargoId = UUID.nameUUIDFromBytes((order.id() + ":legacy").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return new FreightCargoSnapshot(cargoId, order.id(), order.cargoType(), ownerId,
                level.dimension().location(), order.cargoOrigin(), order.width(), order.height(), order.length(),
                order.acceptedAt());
    }

    private static FreightCargoSnapshot snapshot(ServerLevel level, CargoIndexSavedData.CargoRecord record) {
        return new FreightCargoSnapshot(record.uuid(), record.orderId(), record.cargoType(), record.owner(),
                level.dimension().location(), record.unloadPosition(), 0, 0, 0, record.acceptedAt());
    }

    private static BlockPos cargoCenter(ServerSubLevel cargo) {
        cargo.forceUpdateGlobalBounds();
        BoundingBox3dc bounds = cargo.boundingBox();
        if (bounds == null) return null;
        return BlockPos.containing((bounds.minX() + bounds.maxX()) * 0.5D,
                (bounds.minY() + bounds.maxY()) * 0.5D,
                (bounds.minZ() + bounds.maxZ()) * 0.5D);
    }

    private static boolean markDeletionNotified(MinecraftServer server, UUID cargoId) {
        synchronized (DELETION_NOTIFICATIONS) {
            return DELETION_NOTIFICATIONS.computeIfAbsent(server, ignored -> new HashSet<>()).add(cargoId);
        }
    }

    /** 货物索引结束其生命周期后释放去重凭据，避免服务器运行期间无限保留已删除 UUID。 */
    public static void clearDeletionNotification(MinecraftServer server, UUID cargoId) {
        if (server == null || cargoId == null) return;
        synchronized (DELETION_NOTIFICATIONS) {
            Set<UUID> notified = DELETION_NOTIFICATIONS.get(server);
            if (notified == null) return;
            notified.remove(cargoId);
            if (notified.isEmpty()) DELETION_NOTIFICATIONS.remove(server);
        }
    }
}
