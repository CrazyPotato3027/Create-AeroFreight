// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.api.event.CargoDeletionReason;
import cn.blockforge.generated.createareofreight.api.event.OrderCancellationReason;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightLifecycleEvents;
import com.mojang.serialization.Codec;
import com.mojang.logging.LogUtils;
import dev.ryanhcode.sable.SableConfig;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.lang.reflect.Method;
import java.io.IOException;
import cn.blockforge.generated.createareofreight.compat.sable.BetterTpsHoldingStorage;
import cn.blockforge.generated.createareofreight.compat.sable.CargoHoldingStorage;
import cn.blockforge.generated.createareofreight.compat.sable.HoldingDeletionAccess;

/** 货物 UUID 索引和待删除隔离的统一入口。 */
public final class CargoIndexService {
    public static final String CARGO_MARKER = "CreateAeroFreightCargo";
    public static final String ORDER_ID = "GeneratedModOrderId";
    public static final String CARGO_TYPE = "GeneratedModCargoType";
    public static final String ORDER_OWNER = "GeneratedModOrderOwner";
    public static final String ACCEPTED_AT = "GeneratedModAcceptedAt";
    private static final int EXPIRATION_BUDGET = 64;
    /** 玩家停留在死亡界面时，每十秒为已加载货物续签一次保护票据。 */
    public static final long DEATH_PROTECTION_RECHECK_TICKS = 200L;
    /** 重生或退出死亡界面后再保留两秒，让 Sable 完成玩家实体与跟踪关系切换。 */
    public static final long RESPAWN_TRACKING_SETTLE_TICKS = 40L;
    private static final SubLevelLoadingTicketType<Long> RESPAWN_GRACE_TICKET =
            SubLevelLoadingTicketType.create(ResourceLocation.fromNamespaceAndPath(
                    GeneratedMod.MOD_ID, "cargo_respawn_grace"), Codec.LONG);
    private static final SubLevelLoadingTicketType<Long> LEGACY_RESPAWN_GRACE_TICKET =
            SubLevelLoadingTicketType.create(ResourceLocation.fromNamespaceAndPath("create_areofreight", "cargo_respawn_grace"), Codec.LONG);
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<ServerLevel, CargoEventQueue> CARGO_EVENTS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Set<ServerSubLevelContainer> OBSERVED_CONTAINERS =
            Collections.newSetFromMap(new WeakHashMap<>());
    private static final SubLevelObserver CARGO_OBSERVER = new SubLevelObserver() {
        @Override
        public void onSubLevelRemoved(SubLevel subLevel, SubLevelRemovalReason reason) {
            if (subLevel instanceof ServerSubLevel cargo) onSubLevelRemoving(cargo, reason);
        }
    };
    private static final Map<MinecraftServer, Map<UUID, ReconcileStamp>> RECONCILE_STAMPS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private CargoIndexService() {
    }

    /** 新货物组装完成后立即登记；这是所有后续清理操作的许可边界。 */
    public static void initializeTicketCompatibility() { /* Force both ticket codecs to register before Sable loads storage. */ }

    public static void register(ServerSubLevel cargo) {
        if (cargo == null || cargo.isRemoved()) return;
        CompoundTag userData = ensureMarker(cargo);
        registerIndexSnapshot(cargo, userData);
    }

    private static void registerIndexSnapshot(ServerSubLevel cargo, CompoundTag userData) {
        UUID owner = userData.hasUUID(ORDER_OWNER) ? userData.getUUID(ORDER_OWNER) : null;
        CargoIndexSavedData.get(cargo.getLevel()).register(cargo.getUniqueId(), userData.getString(ORDER_ID),
                userData.getString(CARGO_TYPE), owner, userData.getLong(ACCEPTED_AT));
        invalidateReconcileStamp(cargo.getLevel().getServer(), owner);
    }

    /** Register at world startup, before Sable's ordinary sub-level tick; safe to call again. */
    public static void observeCargoRemovals(ServerLevel level) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) return;
        synchronized (OBSERVED_CONTAINERS) {
            if (OBSERVED_CONTAINERS.add(container)) container.addObserver(CARGO_OBSERVER);
        }
    }

    /** 元数据在接单流程中分步写入，每次写入后同步索引快照。 */
    public static void refresh(ServerSubLevel cargo) {
        register(cargo);
    }

    /**
     * Sable 从磁盘 holding 恢复子世界后重建可能被旧版本误删的索引。
     * 只有自身用户数据已经带货物标记的子世界会进入恢复流程，绝不登记飞船等其它结构。
     */
    public static void restoreIndexAfterHoldingLoad(ServerSubLevel cargo) {
        if (cargo == null || cargo.isRemoved() || !isMarkedCargo(cargo)) return;
        CargoIndexSavedData index = CargoIndexSavedData.get(cargo.getLevel());
        UUID uuid = cargo.getUniqueId();
        if (!index.isPendingDeletion(uuid) && !index.isDeletionTombstone(uuid)) register(cargo);
    }

    /** Both Sable decoders apply user data after allocation. Defer until any group rollback has completed. */
    public static void queueIndexRestore(ServerSubLevel cargo) {
        if (!cargo.isRemoved() && isMarkedCargo(cargo)) eventState(cargo.getLevel()).pendingRestores.add(cargo.getUniqueId());
    }

    public static void markForDeletion(ServerLevel level, UUID uuid) {
        if (level == null || uuid == null) return;
        CargoIndexSavedData.get(level).markPendingDeletion(uuid);
    }

    /** 平台清理只接触当前维度中确实由本模组登记的货物。 */
    public static boolean isIndexed(ServerLevel level, UUID uuid) {
        return level != null && uuid != null && CargoIndexSavedData.get(level).contains(uuid);
    }

    /** 全量清理后，离线玩家再次载入时据此丢弃已经失效的订单引用。 */
    public static boolean shouldDiscardOrderReference(ServerLevel level, String rawUuid) {
        if (level == null || rawUuid == null || rawUuid.isBlank()) return false;
        try {
            UUID uuid = UUID.fromString(rawUuid);
            for (ServerLevel candidate : level.getServer().getAllLevels()) {
                CargoIndexSavedData index = CargoIndexSavedData.get(candidate);
                if (index.isPendingDeletion(uuid) || index.isOrderReferenceInvalidated(uuid)
                        || index.isVoidLostOrderReference(uuid)) return true;
            }
            return false;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    /** 判断订单是否因货物掉入虚空而失效，用于在线或下次登录时显示明确原因。 */
    public static boolean isVoidLostOrderReference(MinecraftServer server, String rawUuid) {
        if (server == null || rawUuid == null || rawUuid.isBlank()) return false;
        try {
            UUID uuid = UUID.fromString(rawUuid);
            for (ServerLevel level : server.getAllLevels()) {
                if (CargoIndexSavedData.get(level).isVoidLostOrderReference(uuid)) return true;
            }
        } catch (IllegalArgumentException ignored) {
        }
        return false;
    }

    /**
     * 订单已经移除、但物理货物是否仍在磁盘中尚未确认时，只解除订单关联。
     * 待删除索引继续承担加载前隔离职责，不能因为 holding 区块当前不在内存中而误删。
     */
    public static void completeDeletion(MinecraftServer server, String rawUuid) {
        if (server == null || rawUuid == null || rawUuid.isBlank()) return;
        try {
            UUID uuid = UUID.fromString(rawUuid);
            for (ServerLevel level : server.getAllLevels()) {
                CargoIndexSavedData index = CargoIndexSavedData.get(level);
                index.clearInvalidatedOrderReference(uuid);
                index.clearVoidLostOrderReference(uuid);
                index.unlinkOrderReference(uuid);
            }
        } catch (IllegalArgumentException ignored) {
        }
    }

    /**
     * 调用方已经确认物理货物删除成功时结束索引生命周期。
     * 若已擦除的 holding 对象仍留在 Sable 内存映射中，则留下隐藏墓碑拦截其再次载入。
     * 删除事件必须在调用本方法之前发布，确保索引收尾能够同时释放事件去重 UUID。
     */
    public static void completeConfirmedDeletion(MinecraftServer server, String rawUuid) {
        if (server == null || rawUuid == null || rawUuid.isBlank()) return;
        try {
            UUID uuid = UUID.fromString(rawUuid);
            boolean removed = false;
            for (ServerLevel level : server.getAllLevels()) {
                CargoIndexSavedData index = CargoIndexSavedData.get(level);
                index.clearInvalidatedOrderReference(uuid);
                index.clearVoidLostOrderReference(uuid);
                index.unlinkOrderReference(uuid);
                CargoIndexSavedData.CargoRecord record = index.record(uuid);
                if (record == null) continue;
                ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
                if (container != null
                        && container.getHoldingChunkMap().getHoldingSubLevel(uuid) != null) {
                    index.markDeletionTombstone(uuid);
                }
                removeIndexRecord(level, index, uuid);
                removed = true;
            }
            if (!removed) FreightLifecycleEvents.clearDeletionNotification(server, uuid);
        } catch (IllegalArgumentException ignored) {
        }
    }

    /** 每十秒仅按货物 UUID 索引推进待删除项，不遍历 Sable 的物理子世界列表。 */
    public static void tick(ServerLevel level) {
        boolean expirationDue = level.getGameTime() % 200L == 0L;
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            if (expirationDue) DispatchStationBlock.cleanupExpiredAcceptedOrders(level);
            return;
        }
        CargoIndexSavedData index = CargoIndexSavedData.get(level);
        CargoEventQueue events = eventState(level);
        var pendingRestores = events.pendingRestores;
        for (UUID uuid : pendingRestores) {
            if (container.getSubLevel(uuid) instanceof ServerSubLevel cargo) restoreIndexAfterHoldingLoad(cargo);
        }
        pendingRestores.clear();
        finishObservedVoidRemovals(level, container, index, events);
        if (!events.respawnTicketsRecovered) {
            recoverRespawnTickets(container, index);
            events.respawnTicketsRecovered = true;
        }
        // 死亡保护票据每秒维护一次；待删除隔离仍保持每十秒处理，避免扩大常规清理开销。
        if (level.getGameTime() % 20L == 0L) {
            releaseExpiredRespawnTickets(level, container, index);
        }
        if (!expirationDue) return;
        // Honor a confirmed native void loss before the regular expiration pass.
        DispatchStationBlock.cleanupExpiredAcceptedOrders(level);
        var holdingMap = container.getHoldingChunkMap();
        if (holdingMap instanceof HoldingDeletionAccess retries) retries.createAeroFreight$retryDeletions(level.getGameTime());
        for (CargoIndexSavedData.CargoRecord record : index.pendingDeletionRecords()) {
            UUID uuid = record.uuid();
            if (holdingMap instanceof HoldingDeletionAccess retries && retries.createAeroFreight$isDeletionQueued(uuid)) continue;
            var subLevel = container.getSubLevel(uuid);
            HoldingSubLevel holding = container.getHoldingChunkMap().getHoldingSubLevel(uuid);
            if (subLevel instanceof ServerSubLevel cargo) {
                if (!cargo.isRemoved()) container.removeSubLevel(cargo, SubLevelRemovalReason.REMOVED);
                finishLoadedDeletion(level, record, shouldKeepOrderInvalidation(level.getServer(), record));
                continue;
            }
            if (holding != null && !record.storageErased()) {
                if (eraseStoredHolding(index, container.getHoldingChunkMap(), holding)) {
                    index.markStorageErased(uuid);
                    finishStoredDeletion(level, record,
                            shouldKeepOrderInvalidation(level.getServer(), record));
                }
            }
        }
    }

    /** 玩家订单快照是关联关系的权威来源；离线且从未对账的玩家保持未知状态，不参与孤立清理。 */
    public static void reconcileOwnerOrders(MinecraftServer server, UUID owner, List<ActiveFreightOrder> orders) {
        if (server == null || owner == null || orders == null) return;
        List<UUID> activeCargoUuids = new ArrayList<>();
        for (ActiveFreightOrder order : orders) {
            try {
                if (order.cargoSublevelUuid() != null && !order.cargoSublevelUuid().isBlank()) {
                    activeCargoUuids.add(UUID.fromString(order.cargoSublevelUuid()));
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        List<UUID> snapshot = List.copyOf(activeCargoUuids);
        long tick = server.overworld().getGameTime();
        synchronized (RECONCILE_STAMPS) {
            Map<UUID, ReconcileStamp> stamps = RECONCILE_STAMPS.computeIfAbsent(server,
                    ignored -> new java.util.HashMap<>());
            ReconcileStamp previous = stamps.get(owner);
            if (previous != null && previous.tick() == tick && previous.cargoUuids().equals(snapshot)) return;
            stamps.put(owner, new ReconcileStamp(tick, snapshot));
        }
        for (ServerLevel level : server.getAllLevels()) {
            CargoIndexSavedData.get(level).reconcileOrderLinks(owner, snapshot);
        }
    }

    /**
     * 玩家死亡传送前保留其当前已加载货物，避免 Sable 在死亡界面和实体替换期间卸载物理体。
     * 未加载货物保持原有 holding 状态，不会为了重生保护而重新加载。
     */
    public static void retainOwnerCargosDuringRespawn(MinecraftServer server, UUID owner) {
        if (server == null || owner == null) return;
        for (ServerLevel level : server.getAllLevels()) {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) continue;
            long expiresAt = level.getGameTime() + DEATH_PROTECTION_RECHECK_TICKS;
            CargoIndexSavedData index = CargoIndexSavedData.get(level);
            for (UUID uuid : index.ownedCargoUuids(owner)) {
                CargoIndexSavedData.CargoRecord record = index.record(uuid);
                if (record == null || record.pendingDeletion()) continue;
                var subLevel = container.getSubLevel(record.uuid());
                if (subLevel instanceof ServerSubLevel cargo && !cargo.isRemoved()) {
                    replaceRespawnTicket(container, index, cargo, expiresAt);
                }
            }
        }
    }

    /**
     * 玩家完成重生或从死亡界面退出服务器后，将保护票据改为短延迟到期。
     * 这里只处理仍在内存中的货物，不会把 holding 中的货物重新加载。
     */
    public static void scheduleOwnerCargoRelease(MinecraftServer server, UUID owner, long delayTicks) {
        if (server == null || owner == null) return;
        long safeDelay = Math.max(1L, delayTicks);
        for (ServerLevel level : server.getAllLevels()) {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) continue;
            long releaseAt = level.getGameTime() + safeDelay;
            CargoIndexSavedData index = CargoIndexSavedData.get(level);
            for (UUID uuid : index.ownedCargoUuids(owner)) {
                CargoIndexSavedData.CargoRecord record = index.record(uuid);
                if (record == null || record.respawnGraceUntil() <= 0L) continue;
                var subLevel = container.getSubLevel(record.uuid());
                if (!(subLevel instanceof ServerSubLevel cargo) || cargo.isRemoved()) continue;
                replaceRespawnTicket(container, index, cargo, releaseAt);
            }
        }
    }

    /** Only indexed protected cargos are checked; ordinary cargos never enter the maintenance loop. */
    private static void releaseExpiredRespawnTickets(ServerLevel level, ServerSubLevelContainer container,
                                                      CargoIndexSavedData index) {
        long gameTime = level.getGameTime();
        for (UUID uuid : index.protectedCargoUuids()) {
            CargoIndexSavedData.CargoRecord record = index.record(uuid);
            if (record == null || gameTime < record.respawnGraceUntil()) continue;
            var subLevel = container.getSubLevel(uuid);
            if (!(subLevel instanceof ServerSubLevel cargo) || cargo.isRemoved()) continue;
            ServerPlayer owner = record.owner() == null ? null
                    : level.getServer().getPlayerList().getPlayer(record.owner());
            if (!record.pendingDeletion() && owner != null && owner.isDeadOrDying()) {
                replaceRespawnTicket(container, index, cargo, gameTime + DEATH_PROTECTION_RECHECK_TICKS);
            } else {
                releaseRespawnTickets(container, index, cargo);
            }
        }
    }

    /** Reconcile older saved tickets once per level, including pre-index legacy keys. */
    private static void recoverRespawnTickets(ServerSubLevelContainer container, CargoIndexSavedData index) {
        // Snapshot keys because the public removal API mutates this map.
        for (UUID uuid : List.copyOf(container.getAllTickets().keySet())) {
            var subLevel = container.getSubLevel(uuid);
            if (!(subLevel instanceof ServerSubLevel cargo)) continue;
            List<Long> keys = respawnTicketKeys(container, cargo);
            if (keys.isEmpty()) continue;
            CargoIndexSavedData.CargoRecord record = index.record(uuid);
            if (record == null || record.pendingDeletion() || cargo.isRemoved()) {
                releaseRespawnTickets(container, index, cargo);
            } else {
                long expiry = record.respawnGraceUntil();
                if (expiry <= 0L) expiry = Collections.min(keys);
                replaceRespawnTicket(container, index, cargo, expiry);
            }
        }
        // Saved metadata without a matching native ticket must not create new force loads after restart.
        for (UUID uuid : index.protectedCargoUuids()) {
            if (container.getSubLevel(uuid) instanceof ServerSubLevel cargo
                    && respawnTicketKeys(container, cargo).isEmpty()) index.clearRespawnGrace(uuid);
            else if (!container.getAllTickets().containsKey(uuid)) index.clearRespawnGrace(uuid);
        }
    }

    private static List<Long> respawnTicketKeys(ServerSubLevelContainer container, ServerSubLevel cargo) {
        var ticketInfo = container.getAllTickets().get(cargo.getUniqueId());
        if (ticketInfo == null) return List.of();
        Set<Long> keys = new LinkedHashSet<>();
        for (Object ticket : ticketInfo.tickets()) {
            Object type = invokeTicketAccessor(ticket, "type", "getType");
            if (!RESPAWN_GRACE_TICKET.equals(type) && !LEGACY_RESPAWN_GRACE_TICKET.equals(type)) continue;
            Object key = invokeTicketAccessor(ticket, "key", "getKey");
            if (key instanceof Long expiry) keys.add(expiry);
        }
        return List.copyOf(keys);
    }

    private static void releaseRespawnTickets(ServerSubLevelContainer container, CargoIndexSavedData index,
                                              ServerSubLevel cargo) {
        // Use the body provided by the removal observer even if Sable has marked it removed.
        for (long key : respawnTicketKeys(container, cargo)) {
            container.removeForceLoadTicket(cargo, RESPAWN_GRACE_TICKET, key);
            container.removeForceLoadTicket(cargo, LEGACY_RESPAWN_GRACE_TICKET, key);
        }
        index.clearRespawnGrace(cargo.getUniqueId());
    }

    private static void replaceRespawnTicket(ServerSubLevelContainer container, CargoIndexSavedData index,
                                             ServerSubLevel cargo, long expiresAt) {
        releaseRespawnTickets(container, index, cargo);
        container.addForceLoadTicket(cargo, RESPAWN_GRACE_TICKET, expiresAt);
        index.markRespawnGrace(cargo.getUniqueId(), expiresAt);
    }

    private static Object invokeTicketAccessor(Object ticket, String recordAccessor, String legacyAccessor) {
        if (ticket == null) return null;
        for (String methodName : List.of(recordAccessor, legacyAccessor)) {
            try {
                Method method = ticket.getClass().getMethod(methodName);
                return method.invoke(ticket);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    /**
     * 每个服务器 tick 只按本模组 UUID 索引检查已加载货物，不遍历其它 Sable 结构。
     * 删除发生在服务器 tick 收尾阶段，避免在 Sable 自己的物理迭代中修改容器。
     */
    /** The observer runs before Sable detaches the body. Finish only confirmed removals on the server tick. */
    private static void finishObservedVoidRemovals(ServerLevel level, ServerSubLevelContainer container,
                                                   CargoIndexSavedData index, CargoEventQueue events) {
        if (events.pendingVoidRemovals.isEmpty()) return;
        var removals = List.copyOf(events.pendingVoidRemovals);
        events.pendingVoidRemovals.clear();
        for (UUID uuid : removals) {
            if (container.getSubLevel(uuid) != null) continue;
            CargoIndexSavedData.CargoRecord record = index.record(uuid);
            if (record == null || record.pendingDeletion()) continue;

            if (record.owner() != null) index.markVoidLostOrderReference(uuid);
            FreightLifecycleEvents.postCargoDeleted(level, record, null, CargoDeletionReason.FELL_OUT_OF_WORLD);
            removeIndexRecord(level, index, uuid);

            if (record.owner() == null) continue;
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(record.owner());
            if (owner != null && owner.level() instanceof ServerLevel ownerLevel) {
                DispatchStationBlock.activeOrders(ownerLevel, owner);
                index.clearVoidLostOrderReference(uuid);
            }
        }
    }

    /** 仅由 Sable 的 UNLOADED 移除回调调用一次，保存物理体卸载前的位置。 */
    public static void recordUnloadPosition(ServerSubLevel cargo) {
        if (cargo == null || cargo.isRemoved()) return;
        ServerLevel level = cargo.getLevel();
        CargoIndexSavedData index = CargoIndexSavedData.get(level);
        CargoIndexSavedData.CargoRecord record = index.record(cargo.getUniqueId());
        if (record == null || record.pendingDeletion()) return;
        BlockPos position = cargoCenter(cargo);
        if (position != null) index.recordUnloadPosition(cargo.getUniqueId(), position);
    }

    /** Sable 移除回调的统一边界：卸载时记位置，任何移除原因都同步运行时已加载索引。 */
    public static void onSubLevelRemoving(ServerSubLevel cargo, SubLevelRemovalReason reason) {
        if (cargo == null) return;
        ServerLevel level = cargo.getLevel();
        UUID uuid = cargo.getUniqueId();
        CargoIndexSavedData index = CargoIndexSavedData.get(level);
        if (reason == SubLevelRemovalReason.REMOVED) {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container != null) releaseRespawnTickets(container, index, cargo);
        }
        boolean marked = isMarkedCargo(cargo);
        if (!index.contains(uuid) && !marked) return;

        CargoEventQueue events = eventState(level);
        events.pendingRestores.remove(uuid);
        if (reason == SubLevelRemovalReason.UNLOADED) {
            recordUnloadPosition(cargo);
            return;
        }
        // Sable exposes only REMOVED/UNLOADED. Its height-limit path marks the body before removal.
        if (reason != SubLevelRemovalReason.REMOVED || !cargo.isRemoved() || !marked
                || index.isPendingDeletion(uuid) || index.isDeletionTombstone(uuid)) return;
        BoundingBox3dc bounds = cargo.boundingBox();
        if (bounds == null || !(bounds.minY() < SableConfig.SUB_LEVEL_REMOVE_MIN.getAsDouble())) return;
        // A decoder can mark the body before the deferred index restoration runs.
        if (!index.contains(uuid)) registerIndexSnapshot(cargo, cargo.getUserDataTag());
        events.pendingVoidRemovals.add(uuid);
    }

    private static CargoEventQueue eventState(ServerLevel level) {
        synchronized (CARGO_EVENTS) {
            return CARGO_EVENTS.computeIfAbsent(level, ignored -> new CargoEventQueue());
        }
    }

    private static void invalidateReconcileStamp(MinecraftServer server, UUID owner) {
        if (server == null || owner == null) return;
        synchronized (RECONCILE_STAMPS) {
            Map<UUID, ReconcileStamp> stamps = RECONCILE_STAMPS.get(server);
            if (stamps != null) stamps.remove(owner);
        }
    }

    private static final class CargoEventQueue {
        boolean respawnTicketsRecovered;
        private final Set<UUID> pendingRestores = new LinkedHashSet<>();
        private final Set<UUID> pendingVoidRemovals = new LinkedHashSet<>();
    }

    private record ReconcileStamp(long tick, List<UUID> cargoUuids) {}

    /** 优先返回已加载货物的当前位置，否则返回 Sable 卸载前保存的最后位置。 */
    public static CargoLocation locate(MinecraftServer server, String rawUuid) {
        if (server == null || rawUuid == null || rawUuid.isBlank()) return null;
        final UUID uuid;
        try {
            uuid = UUID.fromString(rawUuid);
        } catch (IllegalArgumentException exception) {
            return null;
        }
        CargoLocation unloaded = null;
        for (ServerLevel level : server.getAllLevels()) {
            CargoIndexSavedData.CargoRecord record = CargoIndexSavedData.get(level).record(uuid);
            if (record == null || record.pendingDeletion()) continue;
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container != null) {
                var subLevel = container.getSubLevel(uuid);
                if (subLevel instanceof ServerSubLevel cargo && !cargo.isRemoved()) {
                    BlockPos position = cargoCenter(cargo);
                    if (position != null) {
                        return new CargoLocation(level.dimension().location(), position, false);
                    }
                }
            }
            if (record.unloadPosition() != null) {
                unloaded = new CargoLocation(level.dimension().location(), record.unloadPosition(), true);
            }
        }
        return unloaded;
    }

    private static BlockPos cargoCenter(ServerSubLevel cargo) {
        cargo.forceUpdateGlobalBounds();
        BoundingBox3dc bounds = cargo.boundingBox();
        if (bounds == null) return null;
        return BlockPos.containing((bounds.minX() + bounds.maxX()) * 0.5D,
                (bounds.minY() + bounds.maxY()) * 0.5D,
                (bounds.minZ() + bounds.maxZ()) * 0.5D);
    }

    /** 按索引中的接单时间清理离线玩家留下的超时货物。 */
    public static void cleanupExpiredCargo(ServerLevel level, long gameTime, long maximumLifetime) {
        if (maximumLifetime <= 0L) return;
        CargoIndexSavedData index = CargoIndexSavedData.get(level);
        if (gameTime < maximumLifetime) return;
        long cutoff = gameTime - maximumLifetime;
        for (int i = 0; i < EXPIRATION_BUDGET; i++) {
            CargoIndexSavedData.CargoRecord record = index.pollExpired(cutoff);
            if (record == null) break;
            FreightLifecycleEvents.postCargoDeleted(level, record, null, CargoDeletionReason.EXPIRED);
        }
    }

    /**
     * 在 Sable 把 holding 数据完整还原为物理子世界前执行。
     * 返回 true 表示该数据是本模组待删除货物，调用方必须取消加载。
     */
    public static boolean shouldBlockHoldingLoad(ServerLevel level, HoldingSubLevel holding) {
        if (level == null || holding == null) return false;
        UUID uuid = holding.data().uuid();
        CargoIndexSavedData index = CargoIndexSavedData.get(level);
        boolean tombstoned = index.isDeletionTombstone(uuid);
        if (!index.isPendingDeletion(uuid) && !tombstoned) return false;
        if (isMarkedCargo(holding)) return true;
        // 极端情况下索引 UUID 与其它结构冲突时，优先放行物理结构并丢弃错误索引。
        if (tombstoned) index.clearDeletionTombstone(uuid);
        else removeIndexRecord(level, index, uuid);
        return false;
    }

    /** Compatibility entry point; callers that release a holding reference must check the boolean result. */
    public static void finishBlockedHoldingDeletion(ServerLevel level, SubLevelHoldingChunkMap holdingMap,
                                                    HoldingSubLevel holding) {
        tryFinishBlockedHoldingDeletion(level, holdingMap, holding);
    }

    /** Only a confirmed storage operation permits releasing the holding object and its isolation marker. */
    public static boolean tryFinishBlockedHoldingDeletion(ServerLevel level, SubLevelHoldingChunkMap holdingMap,
                                                          HoldingSubLevel holding) {
        CargoIndexSavedData index = CargoIndexSavedData.get(level);
        UUID uuid = holding.data().uuid();
        CargoIndexSavedData.CargoRecord record = index.record(uuid);
        if (record == null && !index.isDeletionTombstone(uuid)) return false;
        if (index.isDeletionRetryPaused(uuid)) return false;
        // Recheck the actual slot even if an older version recorded StorageErased prematurely.
        if (!finishBlockedHoldingStorage(index, holdingMap, holding)) return false;
        if (record != null) {
            finishLoadedDeletion(level, record, shouldKeepOrderInvalidation(level.getServer(), record));
        }
        index.clearDeletionTombstone(uuid);
        return true;
    }

    /** 管理员全量清理：先建立持久化隔离，再删除已加载或已暂存的货物。 */
    public static ClearResult clearAll(MinecraftServer server) {
        int orders = clearOnlinePlayerOrders(server, OrderCancellationReason.ADMINISTRATOR);
        return clearIndexed(server, (index, record) -> true, orders, true,
                CargoDeletionReason.ADMINISTRATOR);
    }

    /** 管理员按接单玩家清理；只匹配索引中所有者 UUID 相同的货物。 */
    public static ClearResult clearOwner(MinecraftServer server, UUID owner) {
        if (owner == null) return new ClearResult(0, 0, 0, 0);
        int orders = clearOnlinePlayerOrders(server, owner, OrderCancellationReason.ADMINISTRATOR);
        return clearIndexed(server, (index, record) -> owner.equals(record.owner()), orders, true,
                CargoDeletionReason.ADMINISTRATOR);
    }

    /** 只清理已经确认不再被订单引用的本模组货物。 */
    public static ClearResult clearOrphaned(MinecraftServer server) {
        if (server == null) return new ClearResult(0, 0, 0, 0);
        // 在线玩家先用完整订单 NBT 对账；旧存档中的离线玩家保持未知，避免误删。
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() instanceof ServerLevel level) DispatchStationBlock.activeOrders(level, player);
        }
        return clearIndexed(server, CargoIndexSavedData::isOrphan, 0, false,
                CargoDeletionReason.ORPHAN_CLEANUP);
    }

    private static ClearResult clearIndexed(MinecraftServer server,
                                            BiPredicate<CargoIndexSavedData, CargoIndexSavedData.CargoRecord> filter,
                                            int orders, boolean preserveOfflineOrderReference,
                                            CargoDeletionReason deletionReason) {
        int indexed = 0;
        int loaded = 0;
        int holding = 0;
        for (ServerLevel level : server.getAllLevels()) {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            CargoIndexSavedData index = CargoIndexSavedData.get(level);
            for (CargoIndexSavedData.CargoRecord record : index.records()) {
                if (!filter.test(index, record)) continue;
                indexed++;
                UUID uuid = record.uuid();
                index.markPendingDeletion(uuid);
                FreightLifecycleEvents.postCargoDeleted(level, record, null, deletionReason);
                if (!preserveOfflineOrderReference) index.unlinkOrderReference(uuid);
                if (container == null) {
                    index.markPendingDeletion(uuid);
                    continue;
                }
                var subLevel = container.getSubLevel(uuid);
                if (subLevel instanceof ServerSubLevel cargo && !cargo.isRemoved()) {
                    if (!isMarkedCargo(cargo)) {
                        removeIndexRecord(level, index, uuid);
                        indexed--;
                        continue;
                    }
                    index.markPendingDeletion(uuid);
                    container.removeSubLevel(cargo, SubLevelRemovalReason.REMOVED);
                    finishLoadedDeletion(level, record,
                            preserveOfflineOrderReference && shouldKeepOrderInvalidation(server, record));
                    loaded++;
                    continue;
                }
                HoldingSubLevel stored = container.getHoldingChunkMap().getHoldingSubLevel(uuid);
                if (stored != null) {
                    if (!isMarkedCargo(stored)) {
                        removeIndexRecord(level, index, uuid);
                        indexed--;
                        continue;
                    }
                    index.markPendingDeletion(uuid);
                    if (eraseStoredHolding(index, container.getHoldingChunkMap(), stored)) {
                        index.markStorageErased(uuid);
                        finishStoredDeletion(level, record,
                                preserveOfflineOrderReference && shouldKeepOrderInvalidation(server, record));
                    }
                    holding++;
                    continue;
                }
                // holding 区块可能只存在于磁盘；保持隔离索引，等其出现时在完整加载前擦除。
                index.markPendingDeletion(uuid);
            }
        }
        return new ClearResult(indexed, loaded, holding, orders);
    }

    /** 返回全部维度的货物索引快照；状态查询只按 UUID 调用容器，不遍历物理子世界。 */
    public static List<CargoView> list(MinecraftServer server) {
        return list(server, record -> true);
    }

    /** 返回指定承接玩家的全部货物；未填写所有者的调试货物不会混入结果。 */
    public static List<CargoView> list(MinecraftServer server, UUID owner) {
        if (owner == null) return List.of();
        return list(server, record -> owner.equals(record.owner()));
    }

    private static List<CargoView> list(MinecraftServer server,
                                        Predicate<CargoIndexSavedData.CargoRecord> filter) {
        List<CargoView> result = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            CargoIndexSavedData index = CargoIndexSavedData.get(level);
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            for (CargoIndexSavedData.CargoRecord record : index.records()) {
                if (!filter.test(record)) continue;
                result.add(new CargoView(level.dimension().location(), record, state(container, record, index)));
            }
        }
        result.sort(Comparator.comparing((CargoView view) -> view.dimension().toString())
                .thenComparing(view -> view.record().uuid().toString()));
        return List.copyOf(result);
    }

    /** 按玩家视线查询最近的已加载货物，只检查独立货物索引中的 UUID。 */
    public static CargoView findLookedAt(ServerPlayer player, double maximumDistance) {
        if (player == null || maximumDistance <= 0.0D || !(player.level() instanceof ServerLevel level)) return null;
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) return null;
        Vec3 start = player.getEyePosition();
        Vec3 direction = player.getViewVector(1.0F).normalize();
        CargoIndexSavedData index = CargoIndexSavedData.get(level);
        CargoIndexSavedData.CargoRecord closest = null;
        double closestDistance = maximumDistance;
        for (CargoIndexSavedData.CargoRecord record : index.records()) {
            var subLevel = container.getSubLevel(record.uuid());
            if (!(subLevel instanceof ServerSubLevel cargo) || cargo.isRemoved()) continue;
            cargo.forceUpdateGlobalBounds();
            double distance = rayDistance(start, direction, cargo.boundingBox(), closestDistance);
            if (distance < 0.0D || distance > closestDistance) continue;
            closest = record;
            closestDistance = distance;
        }
        return closest == null ? null : new CargoView(level.dimension().location(), closest,
                state(container, closest, index));
    }

    /** 射线与轴对齐包围盒的 slab 求交；返回命中距离，未命中返回 -1。 */
    private static double rayDistance(Vec3 start, Vec3 direction, BoundingBox3dc bounds, double maximumDistance) {
        if (bounds == null) return -1.0D;
        double near = 0.0D;
        double far = maximumDistance;
        double[] origins = {start.x, start.y, start.z};
        double[] directions = {direction.x, direction.y, direction.z};
        double[] minimums = {bounds.minX(), bounds.minY(), bounds.minZ()};
        double[] maximums = {bounds.maxX(), bounds.maxY(), bounds.maxZ()};
        for (int axis = 0; axis < 3; axis++) {
            double component = directions[axis];
            if (Math.abs(component) < 1.0E-7D) {
                if (origins[axis] < minimums[axis] || origins[axis] > maximums[axis]) return -1.0D;
                continue;
            }
            double first = (minimums[axis] - origins[axis]) / component;
            double second = (maximums[axis] - origins[axis]) / component;
            if (first > second) {
                double swap = first;
                first = second;
                second = swap;
            }
            near = Math.max(near, first);
            far = Math.min(far, second);
            if (near > far) return -1.0D;
        }
        return near;
    }

    public static CargoView find(MinecraftServer server, UUID uuid) {
        if (uuid == null) return null;
        for (ServerLevel level : server.getAllLevels()) {
            CargoIndexSavedData index = CargoIndexSavedData.get(level);
            CargoIndexSavedData.CargoRecord record = index.record(uuid);
            if (record == null) continue;
            return new CargoView(level.dimension().location(), record,
                    state(SubLevelContainer.getContainer(level), record, index));
        }
        return null;
    }

    /**
     * 管理员从索引 GUI 删除一条记录。当前可见的本模组货物会同步删除；无法确认是否仍在磁盘时，
     * 只留下不参与列表展示的 UUID 墓碑，并在其未来加载前完成精确隔离。
     */
    public static boolean deleteIndexEntry(MinecraftServer server, UUID uuid) {
        if (server == null || uuid == null) return false;
        for (ServerLevel level : server.getAllLevels()) {
            CargoIndexSavedData index = CargoIndexSavedData.get(level);
            CargoIndexSavedData.CargoRecord record = index.record(uuid);
            if (record == null) continue;

            boolean keepTombstone = true;
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container != null) {
                var subLevel = container.getSubLevel(uuid);
                if (subLevel instanceof ServerSubLevel cargo && !cargo.isRemoved()) {
                    if (isMarkedCargo(cargo)) container.removeSubLevel(cargo, SubLevelRemovalReason.REMOVED);
                    keepTombstone = false;
                } else {
                    HoldingSubLevel holding = container.getHoldingChunkMap().getHoldingSubLevel(uuid);
                    if (holding != null) {
                        if (isMarkedCargo(holding)) keepTombstone = !eraseStoredHolding(
                                index, container.getHoldingChunkMap(), holding);
                        else keepTombstone = false;
                    }
                }
            }

            int removedOrders = clearOnlinePlayerOrder(
                    server, uuid, OrderCancellationReason.ADMINISTRATOR);
            FreightLifecycleEvents.postCargoDeleted(
                    level, record, null, CargoDeletionReason.ADMINISTRATOR);
            if (keepTombstone) index.markDeletionTombstone(uuid);
            else index.clearDeletionTombstone(uuid);
            removeIndexRecord(level, index, uuid);
            if (record.owner() != null && removedOrders == 0
                    && server.getPlayerList().getPlayer(record.owner()) == null) {
                index.invalidateOrderReference(uuid);
            } else {
                index.clearInvalidatedOrderReference(uuid);
            }
            return true;
        }
        return false;
    }

    /**
     * 玩家删除订单时按 UUID、所有者和订单号三重校验对应货物。
     * 未加载货物直接擦除 holding 存储，不加载远端区块或 Sable 子世界。
     */
    public static PlayerDeleteOutcome deleteOwnedOrderCargo(MinecraftServer server, UUID uuid,
                                                             UUID owner, String orderId) {
        if (server == null || uuid == null || owner == null || orderId == null) {
            return PlayerDeleteOutcome.DENIED;
        }
        for (ServerLevel level : server.getAllLevels()) {
            CargoIndexSavedData index = CargoIndexSavedData.get(level);
            CargoIndexSavedData.CargoRecord record = index.record(uuid);
            if (record == null) continue;
            if (!owner.equals(record.owner()) || !orderId.equals(record.orderId())) {
                return PlayerDeleteOutcome.DENIED;
            }
            // 已经被其它安全清理流程隔离时，玩家可以先删除自己的订单；物理数据仍会继续收尾。
            if (record.pendingDeletion()) return PlayerDeleteOutcome.PENDING;

            // UUID 索引、所有者和订单号已经共同确认了删除边界。必须先持久化隔离，
            // 即使 Sable 的容器或 holding 区块当前没有载入内存，也允许玩家立即删除订单；
            // 货物之后若尝试载入，会由加载前拦截器按同一 UUID 擦除。
            index.markPendingDeletion(uuid);
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) return PlayerDeleteOutcome.PENDING;
            var subLevel = container.getSubLevel(uuid);
            if (subLevel instanceof ServerSubLevel cargo && !cargo.isRemoved()) {
                // 活动索引本身就是本模组货物的许可边界；不再依赖可能被其它模组改写的运行时标签。
                container.removeSubLevel(cargo, SubLevelRemovalReason.REMOVED);
                return PlayerDeleteOutcome.LOADED_REMOVED;
            }
            HoldingSubLevel holding = container.getHoldingChunkMap().getHoldingSubLevel(uuid);
            if (holding != null) {
                if (eraseStoredHolding(index, container.getHoldingChunkMap(), holding)) {
                    index.markStorageErased(uuid);
                    return PlayerDeleteOutcome.UNLOADED_ERASED;
                }
                // 保存失败时保留隔离；tick 与加载前拦截器会继续收尾，不阻止玩家删除订单。
                return PlayerDeleteOutcome.PENDING;
            }
            return PlayerDeleteOutcome.PENDING;
        }
        // 索引已经消失代表物理货物也不再由本模组管理，允许清除残留订单。
        return PlayerDeleteOutcome.ABSENT;
    }

    /** 只允许删除已存在于货物索引中的 UUID。 */
    public static ClearOneResult clearOne(MinecraftServer server, UUID uuid) {
        if (uuid == null) return ClearOneResult.notFound();
        for (ServerLevel level : server.getAllLevels()) {
            CargoIndexSavedData index = CargoIndexSavedData.get(level);
            CargoIndexSavedData.CargoRecord record = index.record(uuid);
            if (record == null) continue;
            int orders = clearOnlinePlayerOrder(server, uuid, OrderCancellationReason.ADMINISTRATOR);
            index.markPendingDeletion(uuid);
            FreightLifecycleEvents.postCargoDeleted(
                    level, record, null, CargoDeletionReason.ADMINISTRATOR);
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) {
                return new ClearOneResult(true, level.dimension().location(), ClearOutcome.PENDING, orders);
            }
            var subLevel = container.getSubLevel(uuid);
            if (subLevel instanceof ServerSubLevel cargo && !cargo.isRemoved()) {
                if (!isMarkedCargo(cargo)) {
                    removeIndexRecord(level, index, uuid);
                    return ClearOneResult.notFound();
                }
                container.removeSubLevel(cargo, SubLevelRemovalReason.REMOVED);
                finishLoadedDeletion(level, record, shouldKeepOrderInvalidation(server, record));
                return new ClearOneResult(true, level.dimension().location(), ClearOutcome.LOADED_REMOVED, orders);
            }
            HoldingSubLevel holding = container.getHoldingChunkMap().getHoldingSubLevel(uuid);
            if (holding != null) {
                if (!isMarkedCargo(holding)) {
                    removeIndexRecord(level, index, uuid);
                    return ClearOneResult.notFound();
                }
                if (eraseStoredHolding(index, container.getHoldingChunkMap(), holding)) {
                    index.markStorageErased(uuid);
                    finishStoredDeletion(level, record, shouldKeepOrderInvalidation(server, record));
                    return new ClearOneResult(true, level.dimension().location(), ClearOutcome.UNLOADED_ERASED, orders);
                }
                return new ClearOneResult(true, level.dimension().location(), ClearOutcome.PENDING, orders);
            }
            // 不确定是不存在还是 holding 区块尚未载入时，安全地保持待删除隔离。
            return new ClearOneResult(true, level.dimension().location(), ClearOutcome.PENDING, orders);
        }
        return ClearOneResult.notFound();
    }

    private static CargoRuntimeState state(ServerSubLevelContainer container,
                                           CargoIndexSavedData.CargoRecord record, CargoIndexSavedData index) {
        if (record.pendingDeletion()) {
            if (index.isDeletionRetryPaused(record.uuid())) return CargoRuntimeState.DELETION_PAUSED;
            if (record.storageErased()) return CargoRuntimeState.STORAGE_ERASED;
            if (container == null) return CargoRuntimeState.PENDING;
            var subLevel = container.getSubLevel(record.uuid());
            if (subLevel instanceof ServerSubLevel cargo && !cargo.isRemoved()) {
                return CargoRuntimeState.PENDING_LOADED;
            }
            if (container.getHoldingChunkMap().getHoldingSubLevel(record.uuid()) != null) {
                return CargoRuntimeState.PENDING_UNLOADED;
            }
            return CargoRuntimeState.PENDING;
        }
        if (container == null) {
            return record.unloadPosition() == null ? CargoRuntimeState.INDEXED : CargoRuntimeState.UNLOADED;
        }
        var subLevel = container.getSubLevel(record.uuid());
        if (subLevel instanceof ServerSubLevel cargo && !cargo.isRemoved()) return CargoRuntimeState.LOADED;
        if (container.getHoldingChunkMap().getHoldingSubLevel(record.uuid()) != null) {
            return CargoRuntimeState.UNLOADED;
        }
        // holding 区块本身不在内存时，明确记录的卸载位置证明该货物已经完成过持久化卸载。
        return record.unloadPosition() == null ? CargoRuntimeState.INDEXED : CargoRuntimeState.UNLOADED;
    }

    private static int clearOnlinePlayerOrders(MinecraftServer server, OrderCancellationReason reason) {
        int removed = 0;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player.level() instanceof ServerLevel level)) continue;
            List<ActiveFreightOrder> orders = DispatchStationBlock.activeOrders(level, player);
            removed += orders.size();
            for (ActiveFreightOrder order : orders) DispatchStationBlock.removeWaypoint(player, order);
            if (!orders.isEmpty()) DispatchStationBlock.saveActiveOrders(level, player, List.of());
            for (ActiveFreightOrder order : orders) {
                FreightLifecycleEvents.postOrderCancelled(level, player, order, reason);
            }
        }
        return removed;
    }

    private static int clearOnlinePlayerOrders(MinecraftServer server, UUID owner,
                                               OrderCancellationReason reason) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.getUUID().equals(owner) || !(player.level() instanceof ServerLevel level)) continue;
            List<ActiveFreightOrder> orders = DispatchStationBlock.activeOrders(level, player);
            for (ActiveFreightOrder order : orders) DispatchStationBlock.removeWaypoint(player, order);
            if (!orders.isEmpty()) DispatchStationBlock.saveActiveOrders(level, player, List.of());
            for (ActiveFreightOrder order : orders) {
                FreightLifecycleEvents.postOrderCancelled(level, player, order, reason);
            }
            return orders.size();
        }
        return 0;
    }

    private static int clearOnlinePlayerOrder(MinecraftServer server, UUID cargoUuid,
                                              OrderCancellationReason reason) {
        int removed = 0;
        String rawUuid = cargoUuid.toString();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player.level() instanceof ServerLevel level)) continue;
            List<ActiveFreightOrder> orders = DispatchStationBlock.activeOrders(level, player);
            List<ActiveFreightOrder> matched = orders.stream()
                    .filter(order -> rawUuid.equals(order.cargoSublevelUuid())).toList();
            if (matched.isEmpty()) continue;
            for (ActiveFreightOrder order : matched) DispatchStationBlock.removeWaypoint(player, order);
            orders.removeAll(matched);
            DispatchStationBlock.saveActiveOrders(level, player, orders);
            for (ActiveFreightOrder order : matched) {
                FreightLifecycleEvents.postOrderCancelled(level, player, order, reason);
            }
            removed += matched.size();
        }
        return removed;
    }

    private static boolean shouldKeepOrderInvalidation(MinecraftServer server,
                                                       CargoIndexSavedData.CargoRecord record) {
        return record.owner() != null && server.getPlayerList().getPlayer(record.owner()) == null;
    }

    /** 物理货物已消失时立即结束活动索引；离线订单用隐藏凭据延迟清理。 */
    public static void finishLoadedDeletion(ServerLevel level, UUID uuid, boolean keepOrderReferenceInvalidation) {
        if (level == null || uuid == null) return;
        CargoIndexSavedData index = CargoIndexSavedData.get(level);
        CargoIndexSavedData.CargoRecord record = index.record(uuid);
        if (record == null) return;
        finishLoadedDeletion(level, record, keepOrderReferenceInvalidation);
    }

    private static void finishLoadedDeletion(ServerLevel level, CargoIndexSavedData.CargoRecord record,
                                             boolean keepOrderReferenceInvalidation) {
        CargoIndexSavedData index = CargoIndexSavedData.get(level);
        removeIndexRecord(level, index, record.uuid());
        if (keepOrderReferenceInvalidation && record.owner() != null) {
            index.invalidateOrderReference(record.uuid());
        } else {
            index.clearInvalidatedOrderReference(record.uuid());
        }
    }

    /** 磁盘内容已经擦除，但 holding 对象仍在内存中时用墓碑阻止它被重新装载。 */
    private static void finishStoredDeletion(ServerLevel level, CargoIndexSavedData.CargoRecord record,
                                             boolean keepOrderReferenceInvalidation) {
        CargoIndexSavedData index = CargoIndexSavedData.get(level);
        var container = SubLevelContainer.getContainer(level);
        if (container != null && container.getHoldingChunkMap().getHoldingSubLevel(record.uuid()) != null) {
            index.markDeletionTombstone(record.uuid());
        }
        finishLoadedDeletion(level, record, keepOrderReferenceInvalidation);
    }

    /** 删除活动索引与货物删除事件的去重凭据必须发生在同一个生命周期边界。 */
    private static void removeIndexRecord(ServerLevel level, CargoIndexSavedData index, UUID uuid) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null && container.getSubLevel(uuid) instanceof ServerSubLevel cargo) {
            releaseRespawnTickets(container, index, cargo);
        }
        index.remove(uuid);
        FreightLifecycleEvents.clearDeletionNotification(level.getServer(), uuid);
    }

    private static CompoundTag ensureMarker(ServerSubLevel cargo) {
        CompoundTag userData = cargo.getUserDataTag();
        if (userData == null) {
            userData = new CompoundTag();
            cargo.setUserDataTag(userData);
        }
        userData.putBoolean(CARGO_MARKER, true);
        return userData;
    }

    private static boolean isMarkedCargo(ServerSubLevel cargo) {
        CompoundTag userData = cargo == null ? null : cargo.getUserDataTag();
        return userData != null && userData.getBoolean(CARGO_MARKER);
    }

    /** 兼容层按 Sable 通用类型判断，只有服务端子世界才携带 user_data 标记。 */
    public static boolean isMarkedCargo(SubLevel cargo) {
        return cargo instanceof ServerSubLevel serverCargo && isMarkedCargo(serverCargo);
    }

    private static boolean isMarkedCargo(HoldingSubLevel holding) {
        if (holding == null || holding.data() == null || holding.data().fullTag() == null) return false;
        CompoundTag userData = holding.data().fullTag().getCompound("user_data");
        return userData.getBoolean(CARGO_MARKER);
    }

    private static boolean eraseStoredHolding(CargoIndexSavedData index, SubLevelHoldingChunkMap holdingMap,
                                               HoldingSubLevel holding) {
        // Sable 的过渡态 Holding 可能只携带完整 NBT、尚未绑定全局磁盘指针。
        // attemptSaveSubLevel 不接受空指针；此时保留待删除隔离，等待加载前拦截器收尾。
        if (holding == null || holding.pointer() == null) return false;
        UUID uuid = holding.data().uuid();
        if (index.isDeletionRetryPaused(uuid)) return false;
        try {
            CargoHoldingStorage.erase(holdingMap, holding);
            index.clearDeletionFailures(uuid);
            return true;
        } catch (IOException | RuntimeException exception) {
            // 保留待删除索引；下次加载仍会被拦截，不会因为一次磁盘写入失败而放行货物。
            int failures = index.recordDeletionFailure(uuid);
            LOGGER.error("Failed to erase indexed cargo {} from Sable storage (failed attempt {})",
                    uuid, failures, exception);
            if (index.isDeletionRetryPaused(uuid)) {
                LOGGER.error("Automatic cargo deletion paused for {} after {} retries; "
                                + "the persisted deletion marker remains in place and prevents reloading",
                        uuid, CargoIndexSavedData.MAX_DELETION_RETRIES);
            }
            return false;
        }
    }

    /**
     * Stock Sable can discard an in-memory holding with no pointer. The transactional engine may
     * still have an unpublished slot, so preserve that holding until it can retire a verified pointer.
     */
    private static boolean finishBlockedHoldingStorage(CargoIndexSavedData index, SubLevelHoldingChunkMap holdingMap,
                                                        HoldingSubLevel holding) {
        if (holding == null) return false;
        if (holding.pointer() == null) return !BetterTpsHoldingStorage.isActive(holdingMap);
        return eraseStoredHolding(index, holdingMap, holding);
    }

    public record ClearResult(int indexed, int loaded, int holding, int activeOrders) {
    }

    public record CargoView(ResourceLocation dimension, CargoIndexSavedData.CargoRecord record,
                            CargoRuntimeState state) {
    }

    public record CargoLocation(ResourceLocation dimension, BlockPos position, boolean lastKnown) {
    }

    public enum PlayerDeleteOutcome {
        LOADED_REMOVED(true),
        UNLOADED_ERASED(true),
        PENDING(true),
        ABSENT(true),
        RETRY(false),
        DENIED(false);

        private final boolean successful;

        PlayerDeleteOutcome(boolean successful) {
            this.successful = successful;
        }

        public boolean successful() {
            return successful;
        }
    }

    public enum CargoRuntimeState {
        LOADED("loaded"),
        UNLOADED("unloaded"),
        INDEXED("indexed"),
        PENDING_LOADED("pending_loaded"),
        PENDING_UNLOADED("pending_unloaded"),
        PENDING("pending"),
        STORAGE_ERASED("storage_erased"),
        DELETION_PAUSED("deletion_paused");

        private final String translationSuffix;

        CargoRuntimeState(String translationSuffix) {
            this.translationSuffix = translationSuffix;
        }

        public String translationKey() {
            return "command.create_aerofreight.cargo_status." + translationSuffix;
        }
    }

    public enum ClearOutcome {
        LOADED_REMOVED("loaded_removed"),
        UNLOADED_ERASED("unloaded_erased"),
        ABSENT_INDEX_REMOVED("absent_index_removed"),
        PENDING("pending");

        private final String translationSuffix;

        ClearOutcome(String translationSuffix) {
            this.translationSuffix = translationSuffix;
        }

        public String translationKey() {
            return "command.create_aerofreight.clear_cargo.outcome." + translationSuffix;
        }
    }

    public record ClearOneResult(boolean found, ResourceLocation dimension, ClearOutcome outcome, int activeOrders) {
        private static ClearOneResult notFound() {
            return new ClearOneResult(false, null, null, 0);
        }
    }
}
