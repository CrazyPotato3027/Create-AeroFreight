// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.sable;

import cn.blockforge.generated.createareofreight.CargoIndexService;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.storage.holding.GlobalSavedSubLevelPointer;
import dev.ryanhcode.sable.sublevel.storage.holding.SavedSubLevelPointer;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

/** Optional bridge to SableBetterTPS's transactional holding engine. */
public final class BetterTpsHoldingStorage {
    private static final ClassValue<Optional<Method>> ENGINE_ACCESS = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            try {
                return Optional.of(type.getMethod("sablebettertps$engine"));
            } catch (NoSuchMethodException exception) {
                return Optional.empty();
            }
        }
    };

    private BetterTpsHoldingStorage() {}

    /** The accessor is installed only when the other mod enables its storage mixins. */
    public static boolean isActive(SubLevelHoldingChunkMap map) {
        return ENGINE_ACCESS.get(map.getClass()).isPresent();
    }

    static void retire(SubLevelHoldingChunkMap map, HoldingSubLevel holding) throws IOException {
        UUID uuid = holding.data().uuid();
        if (!holding.data().fullTag().getCompound("user_data").getBoolean(CargoIndexService.CARGO_MARKER)) {
            throw new IOException("SableBetterTPS holding entry is not marked cargo: " + uuid);
        }
        retireVerified(engine(map), map.getStorage(), holding.pointer(), uuid);
    }

    static void retireVerified(Object engine, Object storage, GlobalSavedSubLevelPointer pointer, UUID uuid)
            throws IOException {
        try {
            Method load = storage.getClass().getMethod("sablebettertps$loadSubLevelChecked",
                    ChunkPos.class, SavedSubLevelPointer.class);
            Object result = invoke(load, storage, pointer.chunkPos(), pointer.local());
            var status = (Enum<?>) invoke(result.getClass().getMethod("status"), result);
            if ("PRESENT".equals(status.name())) {
                var stored = (SubLevelData) invoke(result.getClass().getMethod("value"), result);
                if (stored == null || !uuid.equals(stored.uuid())
                        || !stored.fullTag().getCompound("user_data").getBoolean(CargoIndexService.CARGO_MARKER)) {
                    throw new IOException("SableBetterTPS cargo storage identity mismatch: " + uuid);
                }
                // The engine persists its deletion journal before unlinking the holding pointer.
                invoke(engine.getClass().getDeclaredMethod("retire", UUID.class, GlobalSavedSubLevelPointer.class),
                        engine, uuid, pointer);
            } else if (!"ABSENT".equals(status.name())
                    || !Boolean.TRUE.equals(invoke(engine.getClass().getDeclaredMethod("isKnownAbsent", UUID.class),
                    engine, uuid))) {
                throw new IOException("SableBetterTPS cargo storage could not be verified: " + uuid);
            }
            invoke(engine.getClass().getDeclaredMethod("forget", UUID.class), engine, uuid);
        } catch (NoSuchMethodException exception) {
            throw new IOException("Unsupported SableBetterTPS holding storage interface", exception);
        }
    }

    public static void restoreQuarantined(SubLevelHoldingChunkMap map, HoldingSubLevel holding) {
        Object engine;
        try {
            engine = engine(map);
            ChunkPos origin = holding.data().getOriginLoadedChunk();
            if (origin == null) {
                var position = holding.data().pose().position();
                origin = new ChunkPos(BlockPos.containing(position.x, position.y, position.z));
            }
            invoke(engine.getClass().getDeclaredMethod("restoreQuarantined", ChunkPos.class, HoldingSubLevel.class),
                    engine, origin, holding);
        } catch (IOException | NoSuchMethodException exception) {
            throw new IllegalStateException("Cannot preserve quarantined SableBetterTPS cargo " + holding.data().uuid(),
                    exception);
        }
    }

    private static Object engine(SubLevelHoldingChunkMap map) throws IOException {
        Method getter = ENGINE_ACCESS.get(map.getClass()).orElseThrow(() ->
                new IOException("SableBetterTPS holding storage is unavailable"));
        return invoke(getter, map);
    }

    private static Object invoke(Method method, Object target, Object... arguments) throws IOException {
        try {
            if (!method.trySetAccessible()) throw new IllegalAccessException(method.getName());
            return method.invoke(target, arguments);
        } catch (IllegalAccessException exception) {
            throw new IOException("Cannot access SableBetterTPS holding storage", exception);
        } catch (InvocationTargetException exception) {
            if (exception.getCause() instanceof Error error) throw error;
            throw new IOException("SableBetterTPS holding storage operation failed", exception.getCause());
        }
    }
}
