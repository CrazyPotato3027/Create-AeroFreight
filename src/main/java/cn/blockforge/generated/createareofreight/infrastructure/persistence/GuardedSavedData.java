// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.persistence;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiFunction;
import java.util.function.Supplier;

/** Prevents vanilla's caught-deserializer-error -> empty SavedData fallback from overwriting protected files. */
public final class GuardedSavedData {
    private static final Map<DimensionDataStorage, Map<String, String>> BLOCKED = new WeakHashMap<>();
    private GuardedSavedData() {}

    public static <T extends SavedData> T get(DimensionDataStorage storage, String name, Supplier<T> empty,
                                             BiFunction<CompoundTag, HolderLookup.Provider, T> reader) {
        requireUnblocked(storage, name);
        return storage.computeIfAbsent(new SavedData.Factory<>(() -> {
            // readSavedData catches deserialization exceptions. The constructor runs OUTSIDE that catch.
            requireUnblocked(storage, name);
            return empty.get();
        }, (tag, registries) -> {
            try {
                return reader.apply(tag, registries);
            } catch (RuntimeException exception) {
                synchronized (BLOCKED) {
                    BLOCKED.computeIfAbsent(storage, ignored -> new HashMap<>())
                            .put(name, exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage());
                }
                throw exception;
            }
        }), name);
    }

    private static void requireUnblocked(DimensionDataStorage storage, String name) {
        String reason;
        synchronized (BLOCKED) {
            reason = BLOCKED.getOrDefault(storage, Map.of()).get(name);
        }
        if (reason != null) throw new IllegalStateException(
                "Create: AeroFreight refused to replace protected saved data " + name + ".dat: " + reason);
    }
}
