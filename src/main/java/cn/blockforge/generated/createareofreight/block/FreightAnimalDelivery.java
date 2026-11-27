// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.api.event.AnimalOrderRequirement;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Finds cargo cages in already loaded receiving areas. Cage coordinates are local to their ship, if any. */
final class FreightAnimalDelivery {
    static final int SHIP_CLEARANCE = 4;
    private static final double EDGE_INSET = 0.05;

    private FreightAnimalDelivery() {}

    static List<FreightCageBlockEntity> candidates(ServerLevel level, List<BlockPos> platforms, AnimalOrderRequirement order) {
        if (platforms.isEmpty() || order == null) return List.of();
        Set<BlockPos> usable = new HashSet<>();
        AABB area = null;
        for (BlockPos pos : platforms) {
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null || !chunk.getBlockState(pos).is(GeneratedMod.FREIGHT_PLATFORM.get())) continue;
            usable.add(pos);
            var cell = new AABB(pos);
            area = area == null ? cell : area.minmax(cell);
        }
        if (area == null) return List.of();
        area = area.expandTowards(0, SHIP_CLEARANCE + 1, 0);
        List<FreightCageBlockEntity> result = new ArrayList<>();
        collect(level, null, area, order, usable, result);
        var container = SubLevelContainer.getContainer(level);
        if (container != null) for (var candidate : container.queryIntersecting(new BoundingBox3d(area))) {
            if (!(candidate instanceof ServerSubLevel body) || body.isRemoved()) continue;
            var plot = body.getPlot().getBoundingBox();
            if (plot == null) continue;
            AABB local = new BoundingBox3d(area).transformInverse(body.logicalPose()).toMojang();
            AABB bodyArea = new AABB(plot.minX(), plot.minY(), plot.minZ(), plot.maxX() + 1, plot.maxY() + 1, plot.maxZ() + 1);
            if (local.intersects(bodyArea)) collect(level, body, local.intersect(bodyArea), order, usable, result);
        }
        return result;
    }

    private static void collect(ServerLevel level, @Nullable ServerSubLevel body, AABB bounds,
                                AnimalOrderRequirement order, Set<BlockPos> platforms, List<FreightCageBlockEntity> result) {
        for (int x = ((int) Math.floor(bounds.minX)) >> 4; x <= ((int) Math.floor(bounds.maxX)) >> 4; x++) {
            for (int z = ((int) Math.floor(bounds.minZ)) >> 4; z <= ((int) Math.floor(bounds.maxZ)) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var blockEntity : chunk.getBlockEntities().values()) {
                    if (!(blockEntity instanceof FreightCageBlockEntity cage) || !cage.occupied() || cage.isRemoved()
                            || !order.species().toString().equals(cage.captive().getString("id"))) continue;
                    var box = cage.layout();
                    if (!box.anchor().equals(cage.getBlockPos()) || !bounds.intersects(box.bounds())
                            || Sable.HELPER.getContaining(level, box.anchor()) != body) continue;
                    if (onPlatform(box.bounds(), body == null ? null : body.logicalPose(), platforms) && box.complete(level)
                            && (!order.adultOnly() || isAdult(level, cage.captive()))) {
                        result.add(cage);
                    }
                }
            }
        }
    }

    private static boolean isAdult(ServerLevel level, CompoundTag captive) {
        try {
            return EntityType.create(captive.copy(), level).orElse(null) instanceof LivingEntity animal && !animal.isBaby();
        } catch (RuntimeException | LinkageError exception) {
            return false;
        }
    }

    private static boolean onPlatform(AABB box, @Nullable Pose3dc pose, Set<BlockPos> platforms) {
        int clearance = pose == null ? 0 : SHIP_CLEARANCE;
        for (double x = box.minX + EDGE_INSET; x <= box.maxX; x += 0.5) {
            for (double z = box.minZ + EDGE_INSET; z <= box.maxZ; z += 0.5) {
                if (!overPlatform(new Vec3(x, box.minY, z), pose, platforms, clearance)) return false;
            }
        }
        return overPlatform(new Vec3(box.maxX - EDGE_INSET, box.minY, box.maxZ - EDGE_INSET), pose, platforms, clearance)
                && overPlatform(new Vec3(box.minX + EDGE_INSET, box.minY, box.maxZ - EDGE_INSET), pose, platforms, clearance)
                && overPlatform(new Vec3(box.maxX - EDGE_INSET, box.minY, box.minZ + EDGE_INSET), pose, platforms, clearance);
    }

    private static boolean overPlatform(Vec3 local, @Nullable Pose3dc pose, Set<BlockPos> platforms, int clearance) {
        Vec3 world = pose == null ? local : pose.transformPosition(local);
        BlockPos top = BlockPos.containing(world.x, world.y + 0.15, world.z);
        for (int offset = 1; offset <= clearance + 1; offset++) {
            if (platforms.contains(top.below(offset))) return true;
        }
        return false;
    }
}
