// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.sable;

import cn.blockforge.generated.createareofreight.CargoIndexService;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import dev.ryanhcode.sable.sublevel.storage.region.SubLevelStorageFile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

/** Checked deletion through Sable's own cached file. Unsupported access keeps the cargo quarantined. */
public final class CargoHoldingStorage {
    private CargoHoldingStorage() {}

    private static final ClassValue<Optional<Method>> FILE_ACCESS = new ClassValue<>() {
        @Override protected Optional<Method> computeValue(Class<?> type) {
            try {
                Method method = type.getDeclaredMethod("getRegionStorageFile", ChunkPos.class, int.class);
                if (!SubLevelStorageFile.class.isAssignableFrom(method.getReturnType()) || !method.trySetAccessible())
                    return Optional.empty();
                return Optional.of(method);
            } catch (NoSuchMethodException | RuntimeException exception) {
                return Optional.empty();
            }
        }
    };

    private static final ClassValue<Optional<Method>> HEADER_ACCESS = new ClassValue<>() {
        @Override protected Optional<Method> computeValue(Class<?> type) {
            for (Class<?> owner = type; owner != null; owner = owner.getSuperclass()) {
                try {
                    Method method = owner.getDeclaredMethod("writeHeader");
                    return method.trySetAccessible() ? Optional.of(method) : Optional.empty();
                } catch (NoSuchMethodException ignored) {
                    // Test wrappers and storage subclasses share the base file's cached header.
                } catch (RuntimeException exception) {
                    return Optional.empty();
                }
            }
            return Optional.empty();
        }
    };

    public static void erase(SubLevelHoldingChunkMap holdingMap, HoldingSubLevel holding) throws IOException {
        if (BetterTpsHoldingStorage.isActive(holdingMap)) {
            BetterTpsHoldingStorage.retire(holdingMap, holding);
            return;
        }
        var pointer = holding.pointer();
        Object storage = holdingMap.getStorage();
        Method access = FILE_ACCESS.get(storage.getClass()).orElseThrow(() ->
                new IOException("This Sable storage version does not expose compatible checked cargo deletion"));
        try {
            SubLevelStorageFile file = (SubLevelStorageFile) access.invoke(storage, pointer.chunkPos(), (int) pointer.storageIndex());
            eraseSlot(file, pointer.subLevelIndex(), holding.data().uuid());
        } catch (IllegalAccessException exception) {
            throw new IOException("Cannot access Sable cargo storage", exception);
        } catch (InvocationTargetException exception) {
            throw new IOException("Cannot open Sable cargo storage", exception.getCause());
        }
    }

    static void eraseSlot(SubLevelStorageFile file, int slot, UUID expected) throws IOException {
        Method header = HEADER_ACCESS.get(file.getClass()).orElseThrow(() ->
                new IOException("This Sable storage file does not expose compatible checked header persistence"));
        CompoundTag stored = file.read(slot);
        if (stored != null) {
            if (!stored.hasUUID("uuid")) throw new IOException("Cargo storage slot has no UUID: " + expected);
            // A reused or stale pointer is unconfirmed. Preserve both the occupant and the isolation marker.
            if (!expected.equals(stored.getUUID("uuid")))
                throw new IOException("Cargo storage UUID mismatch; expected " + expected + " but found " + stored.getUUID("uuid"));
            if (!stored.getCompound("user_data").getBoolean(CargoIndexService.CARGO_MARKER))
                throw new IOException("Cargo storage marker is missing: " + expected);
            file.write(slot, (CompoundTag) null);
        }
        // A failed clear can leave the cached header empty while its disk write failed.
        // Even an apparently empty slot must successfully persist that header before isolation is released.
        try {
            header.invoke(file);
            file.flush();
        } catch (IllegalAccessException | InvocationTargetException exception) {
            throw new IOException("Cannot persist the cleared cargo storage header", exception);
        }
    }
}
