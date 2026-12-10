// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.application.cargo.DeletionRetryQueue;
import cn.blockforge.generated.createareofreight.CargoIndexSavedData;
import cn.blockforge.generated.createareofreight.CargoIndexService;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelData;
import dev.ryanhcode.sable.sublevel.storage.holding.GlobalSavedSubLevelPointer;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import net.minecraft.world.level.ChunkPos;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.FreightDataVersions;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.GuardedSavedData;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.OrderProvenanceCodec;
import cn.blockforge.generated.createareofreight.compat.sable.CargoHoldingStorage;
import cn.blockforge.generated.createareofreight.compat.sable.BetterTpsHoldingStorage;
import dev.ryanhcode.sable.sublevel.storage.region.SubLevelStorageFile;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelStorage;
import dev.ryanhcode.sable.sublevel.storage.holding.SavedSubLevelPointer;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

import java.io.IOException;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Uses actual vanilla SavedData fallback and real Sable temporary storage files, never live saves. */
public final class PersistenceDeletionSafetyRegression {
    public static void main(String[] args) throws Exception {
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Path root = Path.of(args[0]);
        Path temp = Files.createTempDirectory(root.resolve(".tmp"), "persistence-deletion-test-");
        try {
            testRetries();
            testExpirationIndex();
            testPersistentDeletionLimit();
            testDeletionEntryPoint();
            testVersions();
            testGuardedStorage(temp);
            testCheckedErase(temp);
            testTransactionalErase();
            testIntegration(root);
            System.out.println("Persistence/deletion safety passed: bounded retries, failed I/O, UUID isolation, future-version rejection and unchanged saved files.");
        } finally {
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            try (var paths = Files.walk(temp)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
            net.minecraft.Util.shutdownExecutors();
        }
    }

    private static void testExpirationIndex() {
        var index = new CargoIndexSavedData();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID removed = UUID.randomUUID();
        UUID pending = UUID.randomUUID();
        UUID legacy = UUID.randomUUID();
        index.register(second, "second", "", null, 30L);
        index.register(first, "first", "", null, 10L);
        index.register(first, "first", "", null, 80L);
        index.register(removed, "removed", "", null, 1L);
        index.remove(removed);
        index.register(pending, "pending", "", null, 2L);
        index.markPendingDeletion(pending);
        index.register(legacy, "legacy", "", null, 0L);
        index = CargoIndexSavedData.load(index.save(new CompoundTag(), null), null);
        require(index.pollExpired(9L) == null, "future cargo or legacy cargo without a timestamp must not expire");
        require(index.pollExpired(10L).uuid().equals(first) && index.isPendingDeletion(first),
                "oldest cargo must be marked for deletion at the exact cutoff, even after reloading");
        require(index.pollExpired(10L) == null, "expired cargo must leave the due queue immediately");
        index.register(legacy, "legacy", "", null, 20L);
        require(index.pollExpired(30L).uuid().equals(legacy) && index.pollExpired(30L).uuid().equals(second)
                        && index.pollExpired(Long.MAX_VALUE) == null,
                "backfilled timestamps must enter the queue and removed or pending cargo must stay out");
    }

    private static void testRetries() {
        DeletionRetryQueue<Integer> queue = new DeletionRetryQueue<>(200, 16);
        for (int i = 0; i < 40; i++) queue.schedule(i, 0);
        queue.schedule(0, 1);
        require(queue.size() == 40, "repeated load attempts must deduplicate");
        List<Integer> visited = new ArrayList<>();
        queue.retryDue(199, id -> { throw new AssertionError("retry before cooldown"); });
        queue.retryDue(200, id -> { visited.add(id); return false; });
        require(visited.size() == 16 && queue.size() == 40, "failed attempts must remain queued within budget");
        queue.retryDue(200, id -> { throw new AssertionError("same-tick duplicate retry"); });
        queue.retryDue(400, id -> { visited.add(id); return false; });
        require(visited.get(16) == 16, "persistent failures must rotate instead of starving later cargo");
        queue.retryDue(600, id -> true);
        queue.retryDue(800, id -> true);
        queue.retryDue(1000, id -> true);
        require(queue.size() == 0, "successful retries must release their UUIDs");
    }

    private static void testVersions() throws Exception {
        CompoundTag legacy = new CompoundTag();
        require(FreightDataVersions.requireSupportedSavedData(legacy, "legacy") == 0, "unversioned worlds remain supported");
        require(OrderProvenanceCodec.read(legacy, "").dataVersion() == 0, "unversioned orders remain supported");
        for (Tag version : List.of(IntTag.valueOf(3), IntTag.valueOf(-1), StringTag.valueOf("3"))) {
            CompoundTag tag = new CompoundTag();
            tag.put("DataVersion", version);
            CompoundTag saved = tag;
            expectFailure(() -> FreightDataVersions.requireSupportedSavedData(saved, "future"), IllegalStateException.class);
            tag = new CompoundTag();
            tag.put("OrderDataVersion", version);
            CompoundTag order = tag;
            expectFailure(() -> OrderProvenanceCodec.read(order, ""), IllegalStateException.class);
        }
        CompoundTag future = new CompoundTag();
        future.putInt("DataVersion", 3);
        for (String name : List.of("StationWorldData", "PlayerStationData", "CargoIndexSavedData", "FreightCompassBindingSavedData")) {
            Class<?> type = Class.forName("cn.blockforge.generated.createareofreight." + name);
            Method load = type.getMethod("load", CompoundTag.class, HolderLookup.Provider.class);
            expectFailure(() -> load.invoke(null, future, null), IllegalStateException.class);
        }
    }

    private static void testDeletionEntryPoint() throws Exception {
        Method erase = CargoIndexService.class.getDeclaredMethod("eraseStoredHolding", CargoIndexSavedData.class,
                SubLevelHoldingChunkMap.class, HoldingSubLevel.class);
        erase.setAccessible(true);
        CargoIndexSavedData index = new CargoIndexSavedData();
        UUID uuid = UUID.randomUUID();
        index.markPendingDeletion(uuid);
        HoldingSubLevel holding = new HoldingSubLevel(new SubLevelData(uuid, null, null, List.of(), cargo(uuid, true)), null);
        for (int i = 0; i < 10; i++) {
            require(!(boolean) erase.invoke(null, index, null, holding), "a missing storage pointer must wait");
        }
        require(index.deletionFailureCount(uuid) == 0, "waiting for a pointer must not consume retries");
        holding.setPointer(new GlobalSavedSubLevelPointer(new ChunkPos(0, 0), (short) 0, (short) 0));
        for (int i = 1; i <= 4; i++) {
            // No live storage/container is used. A null storage bridge simulates a caught runtime I/O failure.
            require(!(boolean) erase.invoke(null, index, null, holding), "failed storage access must remain quarantined");
            require(index.deletionFailureCount(uuid) == i, "real deletion failures must consume the persisted budget");
            index = CargoIndexSavedData.load(index.save(new CompoundTag(), null), null);
        }
        for (int i = 0; i < 20; i++) {
            require(!(boolean) erase.invoke(null, index, null, holding), "exhausted deletion must stay paused");
        }
        require(index.isDeletionRetryPaused(uuid) && index.deletionFailureCount(uuid) == 4
                        && index.pendingDeletionRecords().isEmpty(),
                "all later calls must preserve the exhausted limit and exclude paused cargo from scheduled work");
        Method state = CargoIndexService.class.getDeclaredMethod("state",
                dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer.class,
                CargoIndexSavedData.CargoRecord.class, CargoIndexSavedData.class);
        state.setAccessible(true);
        require(state.invoke(null, null, index.record(uuid), index) == CargoIndexService.CargoRuntimeState.DELETION_PAUSED,
                "administrator queries must identify paused cargo even without a loaded container");
    }

    private static void testPersistentDeletionLimit() {
        CargoIndexSavedData index = new CargoIndexSavedData();
        UUID uuid = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        index.markPendingDeletion(uuid);
        index.markPendingDeletion(other);
        index.recordDeletionFailure(uuid); // Initial deletion failed; three retries remain.
        for (int retry = 1; retry <= 3; retry++) {
            index = CargoIndexSavedData.load(index.save(new CompoundTag(), null), null);
            require(!index.isDeletionRetryPaused(uuid), "restart must preserve the remaining retry budget");
            require(index.deletionFailureCount(uuid) == retry, "the initial failure and subsequent failures must persist");
            index.recordDeletionFailure(uuid);
        }
        require(index.isDeletionRetryPaused(uuid) && index.isPendingDeletion(uuid),
                "three failed retries must pause attempts without releasing isolation");
        require(index.pendingDeletionRecords().size() == 1
                        && index.pendingDeletionRecords().getFirst().uuid().equals(other),
                "paused cargo must leave scheduled work without blocking unrelated cargo");
        index = CargoIndexSavedData.load(index.save(new CompoundTag(), null), null);
        require(index.isDeletionRetryPaused(uuid) && index.deletionFailureCount(uuid) == 4,
                "server restarts must not restart exhausted retries");
        index.register(uuid, "order", "cargo", UUID.randomUUID(), 123L);
        index.markPendingDeletion(uuid);
        require(index.isDeletionRetryPaused(uuid) && index.pendingDeletionRecords().size() == 1,
                "metadata refresh and repeated deletion requests must not reset the failure cap");
        for (int i = 0; i < 100; i++) index.recordDeletionFailure(uuid);
        require(index.deletionFailureCount(uuid) == 4, "exhausted counts must saturate");

        DeletionRetryQueue<UUID> queue = new DeletionRetryQueue<>(200, 16);
        queue.schedule(uuid, 0);
        CargoIndexSavedData paused = index;
        java.util.concurrent.atomic.AtomicInteger attempts = new java.util.concurrent.atomic.AtomicInteger();
        queue.retryDue(200, id -> {
            if (paused.isDeletionRetryPaused(id)) return true;
            attempts.incrementAndGet();
            return false;
        });
        queue.retryDue(400, id -> { throw new AssertionError("paused work must not run again"); });
        require(queue.size() == 0 && attempts.get() == 0,
                "paused UUIDs must leave the runtime queue without attempting storage");
        queue.schedule(uuid, 400);
        queue.remove(uuid);
        require(queue.size() == 0, "load interception must be able to discard an exhausted queue entry");

        index.markDeletionTombstone(uuid);
        index.remove(uuid);
        index = CargoIndexSavedData.load(index.save(new CompoundTag(), null), null);
        require(!index.contains(uuid) && index.isDeletionTombstone(uuid) && index.isDeletionRetryPaused(uuid),
                "deleting a visible index entry must preserve the hidden tombstone retry limit");
        index.clearDeletionTombstone(uuid);
        require(index.deletionFailureCount(uuid) == 0, "confirmed final removal must release retry state");
        index.recordDeletionFailure(other);
        index.clearDeletionFailures(other);
        require(index.deletionFailureCount(other) == 0, "successful storage deletion must release failure state");
        index.recordDeletionFailure(other);
        index.remove(other);
        require(index.deletionFailureCount(other) == 0, "record removal without a tombstone must release counts");

        CompoundTag legacy = new CompoundTag();
        CompoundTag record = new CompoundTag(); record.putUUID("Uuid", uuid); record.putBoolean("PendingDeletion", true);
        ListTag cargos = new ListTag(); cargos.add(record); legacy.put("Cargos", cargos);
        index = CargoIndexSavedData.load(legacy, null);
        require(index.deletionFailureCount(uuid) == 0 && index.pendingDeletionRecords().size() == 1,
                "legacy saves without retry metadata must retain pending cargo and start with a fresh budget");
    }

    private static void testGuardedStorage(Path temp) throws Exception {
        for (boolean nestedOrder : List.of(false, true)) {
            Path folder = Files.createDirectory(temp.resolve(nestedOrder ? "future-order" : "future-world"));
            CompoundTag data = new CompoundTag();
            if (nestedOrder) {
                CompoundTag order = new CompoundTag(); order.putInt("OrderDataVersion", 3);
                ListTag orders = new ListTag(); orders.add(order);
                CompoundTag station = new CompoundTag(); station.put("Orders", orders);
                ListTag stations = new ListTag(); stations.add(station);
                data.put("Stations", stations);
            } else data.putInt("DataVersion", 3);
            data.putString("UnknownFutureField", "must survive");
            CompoundTag document = new CompoundTag(); document.put("data", data);
            Path file = folder.resolve("guarded.dat");
            NbtIo.writeCompressed(document, file);
            byte[] before = Files.readAllBytes(file);
            var storage = new DimensionDataStorage(folder.toFile(), null, RegistryAccess.EMPTY);
            AtomicInteger constructors = new AtomicInteger();
            for (int attempt = 0; attempt < 2; attempt++) {
                expectFailure(() -> GuardedSavedData.get(storage, "guarded", () -> {
                    constructors.incrementAndGet(); return new Fixture();
                }, (tag, registries) -> {
                    FreightDataVersions.requireSupportedSavedData(tag, "guarded");
                    return new Fixture();
                }), IllegalStateException.class);
            }
            storage.save();
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            require(constructors.get() == 0 && Arrays.equals(before, Files.readAllBytes(file)),
                    "caught loader error and cached null must never create or save empty replacement data");
        }
        Path missing = Files.createDirectory(temp.resolve("new-world"));
        var storage = new DimensionDataStorage(missing.toFile(), null, RegistryAccess.EMPTY);
        Fixture created = GuardedSavedData.get(storage, "fresh", Fixture::new, (tag, registries) -> new Fixture());
        created.setDirty(); storage.save();
        net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
        require(Files.isRegularFile(missing.resolve("fresh.dat")), "genuinely new data must still be creatable");
        CompoundTag legacy = new CompoundTag();
        legacy.putInt("Value", 42);
        CompoundTag document = new CompoundTag();
        document.put("data", legacy);
        Path legacyFile = missing.resolve("legacy.dat");
        NbtIo.writeCompressed(document, legacyFile);
        Fixture loaded = GuardedSavedData.get(storage, "legacy", Fixture::new, (tag, registries) -> {
            FreightDataVersions.requireSupportedSavedData(tag, "legacy");
            return new Fixture(tag.getInt("Value"));
        });
        require(loaded.value == 42, "an existing unversioned file must not be replaced by an empty record");
        loaded.setDirty(); storage.save();
        net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
        CompoundTag migrated = NbtIo.readCompressed(legacyFile, NbtAccounter.unlimitedHeap()).getCompound("data");
        require(migrated.getInt("Value") == 42 && migrated.getInt("DataVersion") == 2,
                "legacy migration must retain values and write the supported version");
    }

    private static void testCheckedErase(Path temp) throws Exception {
        Method erase = CargoHoldingStorage.class.getDeclaredMethod("eraseSlot", SubLevelStorageFile.class, int.class, UUID.class);
        erase.setAccessible(true);
        Field accessField = CargoHoldingStorage.class.getDeclaredField("FILE_ACCESS"); accessField.setAccessible(true);
        ClassValue<?> access = (ClassValue<?>) accessField.get(null);
        require(((Optional<?>) access.get(SubLevelStorage.class)).isPresent(), "the bundled Sable version must have compatible checked storage access");
        require(((Optional<?>) access.get(Object.class)).isEmpty(), "unknown storage types must fail closed without startup injection");
        UUID expected = UUID.randomUUID();
        try (var file = new SubLevelStorageFile(temp.resolve("valid.slvls"), temp)) {
            file.write(0, cargo(expected, true));
            erase.invoke(null, file, 0, expected);
            require(file.read(0) == null, "matching marked cargo must be removed");
            UUID other = UUID.randomUUID();
            file.write(0, cargo(other, true));
            expectFailure(() -> erase.invoke(null, file, 0, expected), IOException.class);
            require(file.read(0).getUUID("uuid").equals(other), "a reused pointer must never erase another UUID");
            file.write(0, cargo(expected, false));
            expectFailure(() -> erase.invoke(null, file, 0, expected), IOException.class);
            require(file.read(0) != null, "unmarked structures must remain intact");
        }
        try (var file = new SubLevelStorageFile(temp.resolve("failed.slvls"), temp) {
            @Override public void write(int index, CompoundTag value) throws IOException {
                if (value == null) throw new IOException("intentional disk write failure");
                super.write(index, value);
            }
        }) {
            file.write(0, cargo(expected, true));
            expectFailure(() -> erase.invoke(null, file, 0, expected), IOException.class);
            require(file.read(0).getUUID("uuid").equals(expected), "failed deletion must leave data available for retry");
        }
        var failFlush = new java.util.concurrent.atomic.AtomicBoolean(true);
        AtomicInteger flushes = new AtomicInteger();
        try (var file = new SubLevelStorageFile(temp.resolve("partial.slvls"), temp) {
            @Override public void flush() throws IOException {
                flushes.incrementAndGet();
                if (failFlush.get()) throw new IOException("intentional header flush failure");
                super.flush();
            }
        }) {
            file.write(0, cargo(expected, true));
            expectFailure(() -> erase.invoke(null, file, 0, expected), IOException.class);
            require(file.read(0) == null, "a failed persistence attempt may already have cleared the cached header");
            expectFailure(() -> erase.invoke(null, file, 0, expected), IOException.class);
            failFlush.set(false);
            erase.invoke(null, file, 0, expected);
            require(flushes.get() == 3, "an empty cached slot must still retry checked persistence before reporting success");
        }
    }

    private static CompoundTag cargo(UUID uuid, boolean marked) {
        CompoundTag tag = new CompoundTag(); tag.putUUID("uuid", uuid);
        CompoundTag user = new CompoundTag(); user.putBoolean("CreateAeroFreightCargo", marked);
        tag.put("user_data", user); return tag;
    }

    private static final class Fixture extends SavedData {
        private final int value;
        Fixture() { this(0); }
        Fixture(int value) { this.value = value; }
        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            FreightDataVersions.writeSavedData(tag); tag.putInt("Value", value); return tag;
        }
    }
    private static void testTransactionalErase() throws Exception {
        var retire = BetterTpsHoldingStorage.class.getDeclaredMethod("retireVerified",
                Object.class, Object.class, GlobalSavedSubLevelPointer.class, UUID.class);
        retire.setAccessible(true);
        UUID cargo = UUID.randomUUID();
        var pointer = new GlobalSavedSubLevelPointer(new ChunkPos(2, -3), (short) 1, (short) 9);
        var engine = new TransactionEngine();
        var storage = new TransactionStorage();
        Action erase = () -> retire.invoke(null, engine, storage, pointer, cargo);

        storage.read = new CheckedRead(ReadStatus.PRESENT, savedCargo(UUID.randomUUID(), true));
        expectFailure(erase, IOException.class);
        storage.read = new CheckedRead(ReadStatus.PRESENT, savedCargo(cargo, false));
        expectFailure(erase, IOException.class);
        storage.read = new CheckedRead(ReadStatus.IO_ERROR, null);
        expectFailure(erase, IOException.class);
        storage.read = new CheckedRead(ReadStatus.ABSENT, null);
        expectFailure(erase, IOException.class);
        require(engine.operations.isEmpty(), "unverified data must not enter the deletion transaction");

        storage.read = new CheckedRead(ReadStatus.PRESENT, savedCargo(cargo, true));
        engine.retireFails = true;
        expectFailure(erase, IOException.class);
        require(engine.operations.isEmpty(), "a failed journal write must keep the holding attached");
        engine.retireFails = false;
        erase.run();
        require(engine.operations.equals(List.of("retire", "forget"))
                        && cargo.equals(engine.retiredId) && pointer.equals(engine.retiredPointer)
                        && pointer.chunkPos().equals(storage.chunk) && pointer.local().equals(storage.slot),
                "the checked slot must be journaled before forgetting the holding");

        storage.read = new CheckedRead(ReadStatus.ABSENT, null);
        engine.knownAbsent = true;
        engine.operations.clear();
        erase.run();
        require(engine.operations.equals(List.of("forget")), "an already absent UUID only needs unlinking");
    }

    private static SubLevelData savedCargo(UUID uuid, boolean marked) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("uuid", uuid);
        CompoundTag userData = new CompoundTag();
        userData.putBoolean(CargoIndexService.CARGO_MARKER, marked);
        tag.put("user_data", userData);
        return new SubLevelData(uuid, null, null, List.of(), tag);
    }

    private enum ReadStatus { PRESENT, ABSENT, IO_ERROR }

    private record CheckedRead(ReadStatus status, SubLevelData value) {}

    private static final class TransactionStorage {
        private CheckedRead read;
        private ChunkPos chunk;
        private SavedSubLevelPointer slot;

        public CheckedRead sablebettertps$loadSubLevelChecked(ChunkPos chunk, SavedSubLevelPointer slot) {
            this.chunk = chunk;
            this.slot = slot;
            return read;
        }
    }

    private static final class TransactionEngine {
        private final List<String> operations = new ArrayList<>();
        private boolean retireFails;
        private boolean knownAbsent;
        private UUID retiredId;
        private GlobalSavedSubLevelPointer retiredPointer;

        void retire(UUID uuid, GlobalSavedSubLevelPointer pointer) throws IOException {
            if (retireFails) throw new IOException("simulated journal write failure");
            retiredId = uuid;
            retiredPointer = pointer;
            operations.add("retire");
        }

        boolean isKnownAbsent(UUID uuid) { return knownAbsent; }

        void forget(UUID uuid) { operations.add("forget"); }
    }

    private static void testIntegration(Path root) throws Exception {
        Path pkg = root.resolve("src/main/java/cn/blockforge/generated/createareofreight");
        String mixin = Files.readString(pkg.resolve("mixin/sable/SubLevelHoldingChunkMapMixin.java"));
        String service = Files.readString(pkg.resolve("CargoIndexService.java"));
        require(mixin.contains("tryFinishBlockedHoldingDeletion")
                        && mixin.contains("allHoldingSubLevels.remove(uuid, holding)")
                        && mixin.contains("deletionRetries.schedule(uuid, level.getGameTime())")
                        && mixin.contains("new DeletionRetryQueue<>(200L, 16)"),
                "holding release must be conditional and failed attempts must enter the tested bounded scheduler");
        require(service.contains("CargoHoldingStorage.erase(holdingMap, holding)")
                        && service.contains("catch (IOException | RuntimeException exception)")
                        && service.contains("if (!finishBlockedHoldingStorage(index, holdingMap, holding)) return false;")
                        && service.contains("createAeroFreight$isDeletionQueued(uuid)"),
                "the live deletion path must preserve isolation on I/O failure and avoid duplicate retry loops");
        require(mixin.contains("if (index.isDeletionRetryPaused(uuid))")
                        && mixin.contains("return index.isDeletionRetryPaused(uuid)")
                        && service.contains("if (index.isDeletionRetryPaused(uuid)) return false;")
                        && service.contains("index.recordDeletionFailure(uuid)")
                        && !service.contains("eraseStoredHolding(container.getHoldingChunkMap()")
                        && service.contains("index, container.getHoldingChunkMap(), holding"),
                "load interception, retry callbacks and all disk-delete callers must share the persisted retry cap");
    }
    private interface Action { void run() throws Exception; }
    private static void expectFailure(Action action, Class<? extends Throwable> type) throws Exception {
        try { action.run(); } catch (Exception exception) {
            Throwable cause = exception instanceof InvocationTargetException wrapper ? wrapper.getCause() : exception;
            if (type.isInstance(cause)) return;
            throw new AssertionError("unexpected failure", cause);
        }
        throw new AssertionError("operation should have failed: " + type.getSimpleName());
    }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
