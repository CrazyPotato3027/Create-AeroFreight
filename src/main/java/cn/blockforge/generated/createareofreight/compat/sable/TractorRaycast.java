// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.sable;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import java.util.function.Function;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.Vec3;

/** Voxel-shape ray cast over only spatially intersecting, already-loaded structures. */
public final class TractorRaycast {
    public record Hit(ServerSubLevel body, Vec3 localPoint, Vec3 worldPoint, BlockPos blockPos) {}
    /** Point is body-local on a structure, otherwise world-space. No visual marker state. */
    public record Trace(SubLevel body, Vec3 point, BlockPos blockPos) {}
    private TractorRaycast() {}

    public static Hit cast(ServerLevel level, ServerSubLevel ownBody, Vec3 start, Vec3 end) {
        Trace trace = trace(level, ownBody, start, end);
        return !(trace.body() instanceof ServerSubLevel body) ? null : new Hit(body, trace.point(),
                body.logicalPose().transformPosition(trace.point()), trace.blockPos());
    }

    /** Includes static surfaces, empty range and unloaded boundaries, without claiming a body. */
    public static Trace trace(Level level, SubLevel ownBody, Vec3 start, Vec3 end) {
        return trace(level, ownBody, start, end, SubLevel::logicalPose);
    }

    /** Clients supply the same interpolated poses used to render their structures. */
    public static Trace trace(Level level, SubLevel ownBody, Vec3 start, Vec3 end,
                              Function<SubLevel, Pose3dc> poses) {
        BlockHitResult ground = clip(level, start, end);
        double nearest = ground == null ? Double.POSITIVE_INFINITY : start.distanceToSqr(ground.getLocation());
        Trace selected = ground == null ? new Trace(null, end, null)
                : new Trace(null, ground.getLocation(), loadedChunk(level, ground.getBlockPos()) == null
                ? null : ground.getBlockPos().immutable());
        var container = SubLevelContainer.getContainer(level);
        if (container == null) return selected;
        var bounds = new BoundingBox3d(new AABB(start, end).inflate(level.isClientSide() ? 1 : .05));
        for (var candidate : container.queryIntersecting(bounds)) {
            if (!(candidate instanceof SubLevel body) || body == ownBody || body.isRemoved()) continue;
            var pose = poses.apply(body);
            Vec3 localStart = pose.transformPositionInverse(start);
            Vec3 localEnd = pose.transformPositionInverse(end);
            BlockHitResult hit = clip(level, localStart, localEnd, body);
            if (hit == null) continue;
            Vec3 point = pose.transformPosition(hit.getLocation());
            double distance = point.distanceToSqr(start);
            if (distance < nearest) {
                nearest = distance;
                selected = new Trace(body, hit.getLocation(), hit.getBlockPos().immutable());
            }
        }
        return selected;
    }

    public static boolean unobstructed(ServerLevel level, ServerSubLevel ownBody, ServerSubLevel target,
                                      Vec3 from, Vec3 to) {
        // A persistent grab is not a fresh acquisition. Ignore the entire held body;
        // a rotated/moving surface or a centre inside its collision shape is not an obstacle.
        if (clip(level, from, to) != null) return false;
        var container = SubLevelContainer.getContainer(level);
        if (container == null) return false;
        for (var other : container.queryIntersecting(new BoundingBox3d(new AABB(from, to).inflate(.05)))) {
            if (other == ownBody || other == target || other.isRemoved()) continue;
            if (other instanceof ServerSubLevel body && clip(level, other.logicalPose().transformPositionInverse(from),
                    other.logicalPose().transformPositionInverse(to), body) != null) return false;
        }
        return true;
    }

    private static BlockHitResult clip(Level level, Vec3 start, Vec3 end) {
        return clip(level, start, end, null);
    }

    private static ChunkAccess loadedChunk(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server)
            return server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return level.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false);
    }

    private static BlockHitResult clip(Level level, Vec3 start, Vec3 end, SubLevel body) {
        return BlockGetter.traverseBlocks(start, end, Boolean.TRUE, (context, pos) -> {
            if (body != null && !body.getPlot().contains(pos.getX(), pos.getZ())) return null;
            // Do not use Level.clip/getChunk: scanning a beam must never generate or load chunks.
            var chunk = loadedChunk(level, pos);
            if (chunk == null) return body != null ? null : Shapes.block().clip(start, end, pos);
            var state = chunk.getBlockState(pos);
            if (state.isAir()) return null;
            var shape = state.getCollisionShape(level, pos);
            return shape.isEmpty() ? null : shape.clip(start, end, pos);
        }, context -> null);
    }
}
