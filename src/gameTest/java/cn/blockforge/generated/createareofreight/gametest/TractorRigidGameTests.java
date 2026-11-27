// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.compat.sable.TractorRigidConnection;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

@GameTestHolder("create_aerofreight_traction")
@PrefixGameTestTemplate(false)
public final class TractorRigidGameTests {
    @GameTest(template = "force_lab", batch = "tractor_rigid_pair", timeoutTicks = 60)
    public static void rigidPairFollowsTranslationRotationAndDistanceChange(GameTestHelper helper) {
        var level = helper.getLevel();
        var sourcePos = new BlockPos(904, 260, 8);
        var targetPos = sourcePos.south(6);
        level.setChunkForced(sourcePos.getX() >> 4, sourcePos.getZ() >> 4, true);
        var source = body(level, sourcePos);
        var target = body(level, targetPos);
        var connection = new TractorRigidConnection();
        var system = SubLevelPhysicsSystem.get(level);
        var targetAnchor = centre(target);
        var worldPoint = target.logicalPose().transformPosition(targetAnchor);
        var initialAnchor = source.logicalPose().transformPositionInverse(worldPoint);
        var movedAnchor = initialAnchor.add(0, 0, 1.5);
        var sourceOrientation = new Quaterniond(source.logicalPose().orientation());
        var orientation = new Quaterniond(sourceOrientation).invert().mul(target.logicalPose().orientation());
        int[] tick = {0};
        helper.onEachTick(() -> {
            boolean done = false;
            try {
                switch (++tick[0]) {
                    case 2 -> {
                        connection.update(system, source, target, initialAnchor, targetAnchor, orientation, level.getGameTime());
                        helper.assertTrue(connection.active(), "rigid pair did not connect");
                        // Give both bodies a shared translation and compatible angular motion.
                        var translation = new Vector3d(0, 0, 2);
                        var spin = new Vector3d(0, .8, 0);
                        var arm = target.logicalPose().position().sub(source.logicalPose().position(), new Vector3d());
                        system.getPhysicsHandle(source).addLinearAndAngularVelocity(translation, spin);
                        system.getPhysicsHandle(target).addLinearAndAngularVelocity(
                                spin.cross(arm, new Vector3d()).add(translation), spin);
                    }
                    case 12 -> {
                        assertPose(helper, source, target, initialAnchor, targetAnchor, orientation);
                        var actual = target.logicalPose().transformPosition(targetAnchor);
                        helper.assertTrue(Math.hypot(actual.x - worldPoint.x, actual.z - worldPoint.z) > .2,
                                "rigid cargo did not follow source translation");
                        helper.assertTrue(Math.abs(sourceOrientation.dot(source.logicalPose().orientation())) < .9999,
                                "fixture did not rotate the source");
                        connection.update(system, source, target, movedAnchor, targetAnchor, orientation, level.getGameTime());
                    }
                    case 28 -> {
                        assertPose(helper, source, target, movedAnchor, targetAnchor, orientation);
                        connection.clear();
                        helper.assertTrue(!connection.active(), "release retained a live rigid joint");
                        system.getPhysicsHandle(target).addLinearAndAngularVelocity(new Vector3d(3, 0, 0), new Vector3d());
                    }
                    case 40 -> {
                        var expected = source.logicalPose().transformPosition(movedAnchor);
                        helper.assertTrue(expected.distanceTo(target.logicalPose().transformPosition(targetAnchor)) > .5,
                                "released cargo could not move independently");
                        helper.succeed();
                        done = true;
                    }
                }
            } catch (Throwable failure) {
                done = true;
                throw failure;
            } finally {
                if (done) {
                    connection.clear();
                    var container = SubLevelContainer.getContainer(level);
                    for (var body : List.of(target, source))
                        if (!body.isRemoved()) container.removeSubLevel(body, SubLevelRemovalReason.REMOVED);
                    level.setChunkForced(sourcePos.getX() >> 4, sourcePos.getZ() >> 4, false);
                }
            }
        });
    }

    private static ServerSubLevel body(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        return SubLevelAssemblyHelper.assembleBlocks(level, pos, List.of(pos), new BoundingBox3i(pos, pos));
    }

    private static Vec3 centre(ServerSubLevel body) {
        var centre = body.getMassTracker().getCenterOfMass();
        return new Vec3(centre.x(), centre.y(), centre.z());
    }

    private static void assertPose(GameTestHelper helper, ServerSubLevel source, ServerSubLevel target,
                                   Vec3 sourceAnchor, Vec3 targetAnchor, Quaterniond orientation) {
        var expected = source.logicalPose().transformPosition(sourceAnchor);
        var actual = target.logicalPose().transformPosition(targetAnchor);
        helper.assertTrue(expected.distanceTo(actual) < .1, "locked anchors drifted: " + expected.distanceTo(actual));
        var expectedRotation = new Quaterniond(source.logicalPose().orientation()).mul(orientation);
        double alignment = Math.abs(expectedRotation.dot(target.logicalPose().orientation()));
        helper.assertTrue(alignment > .999, "relative orientation drifted: " + alignment);
    }
}
