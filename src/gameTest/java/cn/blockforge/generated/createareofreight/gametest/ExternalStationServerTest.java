// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.FreightGameplayConfig;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.ExternalStationStructures;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Runs against a normal test world, with real natural structure generation enabled. */
final class ExternalStationServerTest {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean INTERNAL_DISABLED = Boolean.getBoolean("aerofreight.testExternalStationsInternalDisabled");
    private static final BlockPos SOURCE = Boolean.getBoolean("aerofreight.testExternalStationsRings")
            ? new BlockPos(0, 110, 0) : new BlockPos(4096, 110, 4096);
    private int ticks;
    private BlockPos core;
    private ChunkPos start;
    private BlockPos invalidCore;
    private boolean destinationGenerated;

    static void register() { NeoForge.EVENT_BUS.addListener(new ExternalStationServerTest()::tick); }

    private void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        try {
            ticks++;
            if (ticks == 1) {
                simulateUnpreparedResourceManager(level);
                require(!ExternalStationStructures.world(level).isEmpty(), "Fixture binding was not present in the current world");
                require(FreightGameplayConfig.generateWildDispatchStations() != INTERNAL_DISABLED, "Unexpected internal station switch in fixture");
                level.getChunk(SOURCE);
                level.setBlockAndUpdate(SOURCE, GeneratedMod.DISPATCH_STATION.get().defaultBlockState());
                var data = StationWorldData.get(level);
                data.registerStation(level, SOURCE);
                require(data.isOrderDestination(SOURCE), "Confirmed core is no longer eligible");
                data.onOrdersGuiOpened(level, SOURCE);
                data.discoverDestinationsAround(level, SOURCE);
            }
            if (core == null) findPrediction(level);
            if (core != null && !destinationGenerated) verifyRevalidation(level);
            if (core != null && StationWorldData.get(level).isConfirmedStation(core)) {
                require(level.getBlockState(core).is(GeneratedMod.DISPATCH_STATION.get()), "Confirmed coordinate has no core");
                var coreChunk = new ChunkPos(core);
                level.setChunkForced(coreChunk.x, coreChunk.z, false);
                LOGGER.info("EXTERNAL_STATION_TEST_PASS internalDisabled={} start={} core={} ticks={}",
                        INTERNAL_DISABLED, start, core.toShortString(), ticks);
                event.getServer().halt(false);
            } else if (ticks > 700) {
                throw new IllegalStateException("No confirmed external station within the test budget, predicted core=" + core);
            }
        } catch (Exception failure) {
            LOGGER.error("EXTERNAL_STATION_TEST_FAIL", failure);
            event.getServer().halt(false);
        }
    }

    private static void simulateUnpreparedResourceManager(ServerLevel level) throws ReflectiveOperationException {
        // Create World prepares listeners with another manager. Reproduce the missing snapshot
        // while still using the running server's real packs and world generation registries.
        var field = ExternalStationStructures.class.getDeclaredField("DATA_BINDINGS");
        field.setAccessible(true);
        var cache = (Map<?, ?>) field.get(null);
        synchronized (cache) { cache.remove(level.getServer().getResourceManager()); }
        ExternalStationStructures.unload(level);
    }

    private void findPrediction(ServerLevel level) {
        var data = StationWorldData.get(level);
        var stations = data.save(new CompoundTag(), level.registryAccess()).getList("Stations", Tag.TAG_COMPOUND);
        Set<BlockPos> issuedDestinations = new HashSet<>();
        for (int i = 0; i < stations.size(); i++) {
            var record = stations.getCompound(i);
            if (!SOURCE.equals(new BlockPos(record.getInt("X"), record.getInt("Y"), record.getInt("Z")))) continue;
            var orders = record.getList("Orders", Tag.TAG_COMPOUND);
            for (int j = 0; j < orders.size(); j++) {
                var order = orders.getCompound(j);
                issuedDestinations.add(new BlockPos(order.getInt("DestinationX"), order.getInt("DestinationY"),
                        order.getInt("DestinationZ")));
            }
            break;
        }
        for (int i = 0; i < stations.size(); i++) {
            var record = stations.getCompound(i);
            if (INTERNAL_DISABLED && record.getBoolean("Predicted")) {
                require(record.contains("ExternalBinding"), "Discovery predicted a disabled internal station");
            }
            if (!"aero_station_fixture:port".equals(record.getString("ExternalBinding"))) continue;
            var destination = new BlockPos(record.getInt("X"), record.getInt("Y"), record.getInt("Z"));
            if (!issuedDestinations.contains(destination)) continue;
            core = destination;
            start = new ChunkPos(record.getInt("CandidateChunkX"), record.getInt("CandidateChunkZ"));
            var coreChunk = new ChunkPos(core);
            require(data.isOrderDestination(core) && !data.isConfirmedStation(core), "Unexplored core is not eligible as a destination");
            require(!coreChunk.equals(start), "Fixture did not exercise a cross-chunk core");
            require(level.getChunkSource().getChunkNow(coreChunk.x, coreChunk.z) == null, "Prediction generated the core chunk");
            require(level.getChunkSource().getChunkNow(start.x, start.z) == null, "Prediction generated the start chunk");
            invalidCore = SOURCE.offset(6000, 0, 0);
            var removedBinding = ResourceLocation.parse("aero_station_fixture:removed_binding");
            data.registerExternalPrediction(level, new ExternalStationStructures.Prediction(removedBinding,
                    ResourceLocation.parse("aero_station_fixture:port"), invalidCore), new ChunkPos(invalidCore),
                    ExternalStationStructures.world(level));
            ExternalStationStructures.unload(level);
            require(data.checkExternalDestination(level, core) == StationWorldData.ExternalDestinationStatus.VERIFYING,
                    "Order to a stale prediction should wait for revalidation");
            require(data.checkExternalDestination(level, invalidCore) == StationWorldData.ExternalDestinationStatus.VERIFYING,
                    "Prediction from a removed binding should wait for saved core inspection");
            return;
        }
    }

    private void verifyRevalidation(ServerLevel level) {
        var data = StationWorldData.get(level);
        if (data.hasStation(invalidCore) || !data.isOrderDestination(core)) return;
        require(data.hasStation(core) && !data.isConfirmedStation(core), "Revalidation should retain a valid ungenerated station");
        var coreChunk = new ChunkPos(core);
        require(level.getChunkSource().getChunkNow(coreChunk.x, coreChunk.z) == null, "Revalidation loaded the destination chunk");
        level.setChunkForced(coreChunk.x, coreChunk.z, true);
        require(level.getChunk(coreChunk.x, coreChunk.z).getBlockState(core).is(GeneratedMod.DISPATCH_STATION.get()),
                "Natural generation did not place the core at " + core.toShortString());
        if (INTERNAL_DISABLED) {
            var internal = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                    .get(GeneratedMod.id("freight_station_network"));
            require(internal != null, "Disabled structure was missing from the test registry");
            var structureStart = level.getChunk(start.x, start.z).getStartForStructure(internal);
            require(structureStart == null || !structureStart.isValid(), "Disabled built-in structure generated in mixed set");
        }
        destinationGenerated = true;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
