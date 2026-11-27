// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.StationWorldData;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Checks the real chunk recovery path of an externally declared structure. */
final class ExternalDedicatedStationServerTest {
    private static final ResourceLocation FIXTURE = ResourceLocation.parse("aero_dedicated_fixture:depot");
    private BlockPos core;
    private int ticks;

    static void register() { NeoForge.EVENT_BUS.addListener(new ExternalDedicatedStationServerTest()::tick); }

    private void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        try {
            if (++ticks == 1) core = generate(level);
            var stations = PlayerStationData.get(level);
            var id = stations.routeStationId(core);
            if (id != null && stations.hasPlatformForCargo(core, -1, 1, 1)
                    && stations.hasReceivingPlatformForCargo(core, 1, 1)) {
                var copy = PlayerStationData.load(stations.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
                if (!id.equals(copy.routeStationId(core)) || StationWorldData.get(level).isOrderDestination(core))
                    throw new IllegalStateException("Dedicated core failed persistence or entered the wilderness destination registry");
                LogUtils.getLogger().info("EXTERNAL_DEDICATED_STATION_TEST_PASS core={} ticks={}", core, ticks);
                event.getServer().halt(false);
            } else if (ticks > 400) {
                throw new IllegalStateException("Declared dedicated core did not acquire its platform: " + core);
            }
        } catch (RuntimeException failure) {
            LogUtils.getLogger().error("EXTERNAL_DEDICATED_STATION_TEST_FAIL", failure);
            event.getServer().halt(false);
        }
    }

    private static BlockPos generate(ServerLevel level) {
        var registry = level.registryAccess();
        var structure = registry.registryOrThrow(Registries.STRUCTURE).get(FIXTURE);
        var set = registry.registryOrThrow(Registries.STRUCTURE_SET).get(FIXTURE);
        if (structure == null || set == null) throw new IllegalStateException("Missing dedicated station fixture");
        var placement = (RandomSpreadStructurePlacement) set.placement();
        var candidate = placement.getPotentialStructureChunk(level.getSeed(), 80, 80);
        level.setChunkForced(candidate.x, candidate.z, true);
        var start = level.getChunk(candidate.x, candidate.z).getStartForStructure(structure);
        if (start == null || !start.isValid()) throw new IllegalStateException("Fixture structure did not generate");
        var box = start.getBoundingBox();
        for (int x = (box.minX() - 1) >> 4; x <= (box.maxX() + 1) >> 4; x++)
            for (int z = (box.minZ() - 1) >> 4; z <= (box.maxZ() + 1) >> 4; z++)
                level.setChunkForced(x, z, true);
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockState(pos).is(GeneratedMod.ROUTE_DISPATCH_STATION.get())) return pos.immutable();
        }
        throw new IllegalStateException("Fixture has no generated dedicated station core");
    }
}
