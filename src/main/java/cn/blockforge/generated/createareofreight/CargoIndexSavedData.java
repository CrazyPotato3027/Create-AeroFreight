// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.infrastructure.persistence.GuardedSavedData;

import cn.blockforge.generated.createareofreight.infrastructure.persistence.FreightDataVersions;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import cn.blockforge.generated.createareofreight.application.station.StationOrderSchedule;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 独立保存 Create: AeroFreight 物理货物的 UUID。
 *
 * <p>索引只登记 {@code CargoAssembly} 创建并带有本模组标记的 Sable 子世界，
 * 因此清理操作不会遍历或删除飞船等其它物理结构。</p>
 */
public final class CargoIndexSavedData extends SavedData {
    private static final String DATA_ID = "create_aerofreight_cargo_index";
    /** The initial failed deletion may be followed by at most three actual retries. */
    public static final int MAX_DELETION_RETRIES = 3;
    // Index by acceptance time so changing the configured lifetime needs no rebuild.
    private final StationOrderSchedule<UUID> expirationOrder = new StationOrderSchedule<>();
    private final Map<UUID, CargoRecord> records = new LinkedHashMap<>();
    // Derived indexes: rebuilt during NBT load, never persisted separately.
    private final Map<UUID, Set<UUID>> cargosByOwner = new LinkedHashMap<>();
    private final Set<UUID> respawnProtectedUuids = new LinkedHashSet<>();
    /** 仅包含仍允许自动处理的待删除 UUID，暂停项保留隔离但不再参与定时扫描。 */
    private final Set<UUID> pendingDeletionUuids = new LinkedHashSet<>();
    /** Includes the initial failed attempt; persisted independently for hidden deletion tombstones too. */
    private final Map<UUID, Integer> deletionFailures = new LinkedHashMap<>();
    /** 已删除物理货物、仍需在离线玩家下次登录时移除的订单引用。不会出现在活动货物列表中。 */
    private final Set<UUID> invalidatedOrderReferences = new LinkedHashSet<>();
    /** 因掉入虚空而删除的离线订单引用；保留原因以便玩家下次登录时收到提示。 */
    private final Set<UUID> voidLostOrderReferences = new LinkedHashSet<>();
    /** GUI 强制移除索引后保留的隐藏隔离标记，防止磁盘中的同 UUID 货物稍后失去管理地加载。 */
    private final Set<UUID> deletedCargoTombstones = new LinkedHashSet<>();
    /** 已确认仍被玩家订单引用的货物；与玩家 NBT 同步，供孤立货物清理使用。 */
    private final Set<UUID> linkedOrderCargos = new LinkedHashSet<>();
    /** 已完成订单对账的玩家。未对账的离线玩家不会被孤立清理误判。 */
    private final Set<UUID> reconciledOrderOwners = new LinkedHashSet<>();
    public static CargoIndexSavedData get(ServerLevel level) {
        return GuardedSavedData.get(level.getDataStorage(), DATA_ID, CargoIndexSavedData::new, CargoIndexSavedData::load);
    }

    public static CargoIndexSavedData load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        FreightDataVersions.requireSupportedSavedData(tag, DATA_ID);
        CargoIndexSavedData data = new CargoIndexSavedData();
        ListTag entries = tag.getList("Cargos", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CargoRecord record = CargoRecord.load(entries.getCompound(i));
            if (record != null) {
                data.records.put(record.uuid(), record);
                data.trackProtection(record);
                if (record.pendingDeletion()) data.pendingDeletionUuids.add(record.uuid());
            }
        }
        ListTag invalidated = tag.getList("InvalidatedOrderReferences", Tag.TAG_COMPOUND);
        for (int i = 0; i < invalidated.size(); i++) {
            CompoundTag entry = invalidated.getCompound(i);
            if (entry.hasUUID("Uuid")) data.invalidatedOrderReferences.add(entry.getUUID("Uuid"));
        }
        ListTag voidLost = tag.getList("VoidLostOrderReferences", Tag.TAG_COMPOUND);
        for (int i = 0; i < voidLost.size(); i++) {
            CompoundTag entry = voidLost.getCompound(i);
            if (entry.hasUUID("Uuid")) data.voidLostOrderReferences.add(entry.getUUID("Uuid"));
        }
        loadUuidSet(tag, "LinkedOrderCargos", data.linkedOrderCargos);
        loadUuidSet(tag, "ReconciledOrderOwners", data.reconciledOrderOwners);
        loadUuidSet(tag, "DeletedCargoTombstones", data.deletedCargoTombstones);
        ListTag failures = tag.getList("DeletionFailures", Tag.TAG_COMPOUND);
        for (int i = 0; i < failures.size(); i++) {
            CompoundTag entry = failures.getCompound(i);
            if (!entry.hasUUID("Uuid")) continue;
            UUID uuid = entry.getUUID("Uuid");
            if (!data.contains(uuid) && !data.isDeletionTombstone(uuid)) continue;
            int count = Math.clamp(entry.getInt("Failures"), 0, MAX_DELETION_RETRIES + 1);
            if (count > 0) data.deletionFailures.put(uuid, count);
            if (data.isDeletionRetryPaused(uuid)) data.pendingDeletionUuids.remove(uuid);
        }
        for (CargoRecord record : data.records.values()) data.trackExpiration(record);
        return data;
    }

    public boolean contains(UUID uuid) {
        return records.containsKey(uuid);
    }

    public CargoRecord record(UUID uuid) {
        return records.get(uuid);
    }

    public boolean isPendingDeletion(UUID uuid) {
        CargoRecord record = records.get(uuid);
        return record != null && record.pendingDeletion();
    }

    public boolean isOrderReferenceInvalidated(UUID uuid) {
        return invalidatedOrderReferences.contains(uuid);
    }

    public boolean isVoidLostOrderReference(UUID uuid) {
        return voidLostOrderReferences.contains(uuid);
    }

    public boolean isDeletionTombstone(UUID uuid) {
        return deletedCargoTombstones.contains(uuid);
    }

    public int deletionFailureCount(UUID uuid) {
        return deletionFailures.getOrDefault(uuid, 0);
    }

    public boolean isDeletionRetryPaused(UUID uuid) {
        return deletionFailureCount(uuid) > MAX_DELETION_RETRIES;
    }

    /** Only a failed storage operation consumes an attempt; unloaded/missing holding data does not. */
    public int recordDeletionFailure(UUID uuid) {
        if (uuid == null || (!contains(uuid) && !isDeletionTombstone(uuid))) return 0;
        int previous = deletionFailureCount(uuid);
        int count = Math.min(previous + 1, MAX_DELETION_RETRIES + 1);
        if (count != previous) {
            deletionFailures.put(uuid, count);
            if (isDeletionRetryPaused(uuid)) pendingDeletionUuids.remove(uuid);
            setDirty();
        }
        return count;
    }

    public void clearDeletionFailures(UUID uuid) {
        if (deletionFailures.remove(uuid) != null) {
            if (isPendingDeletion(uuid)) pendingDeletionUuids.add(uuid);
            setDirty();
        }
    }

    public void invalidateOrderReference(UUID uuid) {
        if (uuid != null && invalidatedOrderReferences.add(uuid)) setDirty();
    }

    public void clearInvalidatedOrderReference(UUID uuid) {
        if (invalidatedOrderReferences.remove(uuid)) setDirty();
    }

    public void markVoidLostOrderReference(UUID uuid) {
        if (uuid != null && voidLostOrderReferences.add(uuid)) setDirty();
    }

    public void clearVoidLostOrderReference(UUID uuid) {
        if (voidLostOrderReferences.remove(uuid)) setDirty();
    }

    public void markDeletionTombstone(UUID uuid) {
        if (uuid != null && deletedCargoTombstones.add(uuid)) setDirty();
    }

    public void clearDeletionTombstone(UUID uuid) {
        if (deletedCargoTombstones.remove(uuid)) {
            if (!contains(uuid)) deletionFailures.remove(uuid);
            setDirty();
        }
    }

    /** 用玩家当前完整订单快照对账；只改变该玩家自己的货物关联。 */
    public void reconcileOrderLinks(UUID owner, Collection<UUID> activeCargoUuids) {
        if (owner == null || activeCargoUuids == null) return;
        Set<UUID> active = new LinkedHashSet<>(activeCargoUuids);
        boolean changed = reconciledOrderOwners.add(owner);
        for (CargoRecord record : records.values()) {
            if (!owner.equals(record.owner())) continue;
            if (active.contains(record.uuid())) {
                changed |= linkedOrderCargos.add(record.uuid());
            } else {
                changed |= linkedOrderCargos.remove(record.uuid());
            }
        }
        if (changed) setDirty();
    }

    /** 缺少订单元数据，或经玩家完整订单快照确认已失去引用时，才属于孤立货物。 */
    public boolean isOrphan(CargoRecord record) {
        if (record == null) return false;
        if (record.owner() == null || record.orderId().isBlank()) return true;
        return reconciledOrderOwners.contains(record.owner()) && !linkedOrderCargos.contains(record.uuid());
    }

    public void register(UUID uuid, String orderId, String cargoType, UUID owner, long acceptedAt) {
        if (uuid == null) return;
        if (deletedCargoTombstones.remove(uuid)) setDirty();
        CargoRecord current = records.get(uuid);
        if (current == null || !current.pendingDeletion()) clearDeletionFailures(uuid);
        // 物理体加载、卸载和分步写入都可能再次触发注册。身份字段只允许从空值补全，
        // 绝不允许后续缺失或冲突的元数据覆盖首次确认的订单身份。
        String retainedOrderId = retainText(current == null ? "" : current.orderId(), orderId);
        String retainedCargoType = retainText(current == null ? "" : current.cargoType(), cargoType);
        UUID retainedOwner = current != null && current.owner() != null ? current.owner() : owner;
        long retainedAcceptedAt = current != null && current.acceptedAt() > 0L
                ? current.acceptedAt() : Math.max(0L, acceptedAt);
        CargoRecord next = new CargoRecord(uuid, retainedOrderId, retainedCargoType, retainedOwner,
                retainedAcceptedAt, current != null && current.pendingDeletion(),
                current != null && current.storageErased(), current == null ? null : current.unloadPosition(),
                current == null ? 0L : current.respawnGraceUntil());
        if (!next.equals(current)) {
            records.put(uuid, next);
            trackProtection(next);
            trackExpiration(next);
            if (next.pendingDeletion() && !isDeletionRetryPaused(uuid)) pendingDeletionUuids.add(uuid);
            else pendingDeletionUuids.remove(uuid);
            setDirty();
        }
    }

    private void trackExpiration(CargoRecord record) {
        if (!record.pendingDeletion() && record.acceptedAt() > 0L) {
            expirationOrder.schedule(record.uuid(), record.acceptedAt());
        }
    }

    public CargoRecord pollExpired(long acceptedBeforeOrAt) {
        UUID uuid = expirationOrder.poll(acceptedBeforeOrAt);
        if (uuid == null) return null;
        CargoRecord record = records.get(uuid);
        markPendingDeletion(uuid);
        return record;
    }

    public void markPendingDeletion(UUID uuid) {
        expirationOrder.cancel(uuid);
        CargoRecord current = records.get(uuid);
        if (current == null) {
            records.put(uuid, new CargoRecord(uuid, "", "", null, 0L, true, false, null, 0L));
            if (!isDeletionRetryPaused(uuid)) pendingDeletionUuids.add(uuid);
            setDirty();
        } else if (!current.pendingDeletion()) {
            records.put(uuid, current.withPendingDeletion());
            if (!isDeletionRetryPaused(uuid)) pendingDeletionUuids.add(uuid);
            setDirty();
        }
    }

    public void markStorageErased(UUID uuid) {
        CargoRecord current = records.get(uuid);
        if (current != null && !current.storageErased()) {
            records.put(uuid, current.withStorageErased());
            setDirty();
        }
    }

    /** 只由 Sable 的 UNLOADED 移除边界写入，不随物理 tick 持续更新。 */
    public void recordUnloadPosition(UUID uuid, BlockPos position) {
        CargoRecord current = records.get(uuid);
        if (current == null || position == null || position.equals(current.unloadPosition())) return;
        records.put(uuid, current.withUnloadPosition(position.immutable()));
        setDirty();
    }

    /** 记录死亡重生保护票据的键，避免依赖不同 Sable 版本变更过的票据访问器。 */
    public void markRespawnGrace(UUID uuid, long expiresAt) {
        CargoRecord current = records.get(uuid);
        if (current == null || current.respawnGraceUntil() == expiresAt) return;
        CargoRecord updated = current.withRespawnGraceUntil(Math.max(0L, expiresAt));
        records.put(uuid, updated);
        trackProtection(updated);
        setDirty();
    }

    public void clearRespawnGrace(UUID uuid) {
        markRespawnGrace(uuid, 0L);
    }

    /** 订单引用已解除时只更新关联集合；索引身份保留到物理货物和索引真正删除。 */
    public void unlinkOrderReference(UUID uuid) {
        if (uuid != null && linkedOrderCargos.remove(uuid)) setDirty();
    }
    public void remove(UUID uuid) {
        expirationOrder.cancel(uuid);
        CargoRecord removed = records.remove(uuid);
        boolean changed = removed != null;
        respawnProtectedUuids.remove(uuid);
        if (removed != null && removed.owner() != null) {
            Set<UUID> owned = cargosByOwner.get(removed.owner());
            if (owned != null) {
                owned.remove(uuid);
                if (owned.isEmpty()) cargosByOwner.remove(removed.owner());
            }
        }
        pendingDeletionUuids.remove(uuid);
        changed |= linkedOrderCargos.remove(uuid);
        if (!isDeletionTombstone(uuid)) changed |= deletionFailures.remove(uuid) != null;
        if (changed) setDirty();
    }

    private void trackProtection(CargoRecord record) {
        if (record.owner() != null) {
            cargosByOwner.computeIfAbsent(record.owner(), key -> new LinkedHashSet<>()).add(record.uuid());
        }
        if (record.respawnGraceUntil() > 0L) respawnProtectedUuids.add(record.uuid());
        else respawnProtectedUuids.remove(record.uuid());
    }

    public List<UUID> ownedCargoUuids(UUID owner) {
        Set<UUID> owned = cargosByOwner.get(owner);
        return owned == null ? List.of() : List.copyOf(owned);
    }

    public List<UUID> protectedCargoUuids() {
        return List.copyOf(respawnProtectedUuids);
    }

    public List<CargoRecord> records() {
        return List.copyOf(records.values());
    }

    public List<CargoRecord> pendingDeletionRecords() {
        List<CargoRecord> pending = new ArrayList<>(pendingDeletionUuids.size());
        for (UUID uuid : pendingDeletionUuids) {
            CargoRecord record = records.get(uuid);
            if (record != null && record.pendingDeletion()) pending.add(record);
        }
        return List.copyOf(pending);
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        FreightDataVersions.writeSavedData(tag);
        ListTag entries = new ListTag();
        for (CargoRecord record : records.values()) entries.add(record.save());
        tag.put("Cargos", entries);
        ListTag invalidated = new ListTag();
        for (UUID uuid : invalidatedOrderReferences) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Uuid", uuid);
            invalidated.add(entry);
        }
        tag.put("InvalidatedOrderReferences", invalidated);
        ListTag voidLost = new ListTag();
        for (UUID uuid : voidLostOrderReferences) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Uuid", uuid);
            voidLost.add(entry);
        }
        tag.put("VoidLostOrderReferences", voidLost);
        tag.put("LinkedOrderCargos", saveUuidSet(linkedOrderCargos));
        tag.put("ReconciledOrderOwners", saveUuidSet(reconciledOrderOwners));
        tag.put("DeletedCargoTombstones", saveUuidSet(deletedCargoTombstones));
        ListTag failures = new ListTag();
        deletionFailures.forEach((uuid, count) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Uuid", uuid);
            entry.putInt("Failures", count);
            failures.add(entry);
        });
        tag.put("DeletionFailures", failures);
        return tag;
    }

    private static void loadUuidSet(CompoundTag tag, String key, Set<UUID> target) {
        ListTag entries = tag.getList(key, Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            if (entry.hasUUID("Uuid")) target.add(entry.getUUID("Uuid"));
        }
    }

    private static ListTag saveUuidSet(Set<UUID> values) {
        ListTag entries = new ListTag();
        for (UUID uuid : values) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Uuid", uuid);
            entries.add(entry);
        }
        return entries;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static String retainText(String current, String incoming) {
        String retained = safe(current);
        return retained.isBlank() ? safe(incoming) : retained;
    }

    public record CargoRecord(UUID uuid, String orderId, String cargoType, UUID owner, long acceptedAt,
                              boolean pendingDeletion, boolean storageErased, BlockPos unloadPosition,
                              long respawnGraceUntil) {
        private CargoRecord withPendingDeletion() {
            return withPendingDeletion(true);
        }

        private CargoRecord withPendingDeletion(boolean pending) {
            return new CargoRecord(uuid, orderId, cargoType, owner, acceptedAt, pending, storageErased,
                    unloadPosition, respawnGraceUntil);
        }

        private CargoRecord withStorageErased() {
            return new CargoRecord(uuid, orderId, cargoType, owner, acceptedAt, pendingDeletion, true,
                    unloadPosition, respawnGraceUntil);
        }

        private CargoRecord withUnloadPosition(BlockPos position) {
            return new CargoRecord(uuid, orderId, cargoType, owner, acceptedAt, pendingDeletion, storageErased,
                    position, respawnGraceUntil);
        }

        private CargoRecord withRespawnGraceUntil(long expiresAt) {
            return new CargoRecord(uuid, orderId, cargoType, owner, acceptedAt, pendingDeletion, storageErased,
                    unloadPosition, expiresAt);
        }


        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Uuid", uuid);
            if (!orderId.isBlank()) tag.putString("OrderId", orderId);
            if (!cargoType.isBlank()) tag.putString("CargoType", cargoType);
            if (owner != null) tag.putUUID("Owner", owner);
            if (acceptedAt > 0L) tag.putLong("AcceptedAt", acceptedAt);
            tag.putBoolean("PendingDeletion", pendingDeletion);
            tag.putBoolean("StorageErased", storageErased);
            if (unloadPosition != null) {
                tag.putLong("UnloadPosition", unloadPosition.asLong());
                // 保留旧键一段时间，便于旧版本回退读取；新版本以 UnloadPosition 为准。
                tag.putLong("LastKnownPosition", unloadPosition.asLong());
            }
            if (respawnGraceUntil > 0L) tag.putLong("RespawnGraceUntil", respawnGraceUntil);
            return tag;
        }

        private static CargoRecord load(CompoundTag tag) {
            if (!tag.hasUUID("Uuid")) return null;
            return new CargoRecord(tag.getUUID("Uuid"), tag.getString("OrderId"), tag.getString("CargoType"),
                    tag.hasUUID("Owner") ? tag.getUUID("Owner") : null, tag.getLong("AcceptedAt"),
                    tag.getBoolean("PendingDeletion"), tag.getBoolean("StorageErased"),
                    tag.contains("UnloadPosition", Tag.TAG_LONG)
                            ? BlockPos.of(tag.getLong("UnloadPosition"))
                            : tag.contains("LastKnownPosition", Tag.TAG_LONG)
                            ? BlockPos.of(tag.getLong("LastKnownPosition")) : null,
                    Math.max(0L, tag.getLong("RespawnGraceUntil")));
        }
    }
}
