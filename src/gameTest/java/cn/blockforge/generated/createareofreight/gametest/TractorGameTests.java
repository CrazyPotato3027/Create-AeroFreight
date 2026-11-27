// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.*;
import cn.blockforge.generated.createareofreight.compat.sable.TractorRaycast;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.TractorRuntime;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePostPhysicsTickEvent;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.List;
import java.util.UUID;
import org.joml.Vector3d;

@GameTestHolder("create_aerofreight_traction")
@PrefixGameTestTemplate(false)
public final class TractorGameTests {
    @GameTest(template = "empty", timeoutTicks = 30)
    public static void savedOverloadRequiresANewRedstoneEdge(GameTestHelper helper) {
        BlockPos source = new BlockPos(2, 2, 2), power = source.west();
        var level = helper.getLevel();
        helper.setBlock(power, Blocks.REDSTONE_BLOCK);
        helper.setBlock(source, GeneratedMod.PHYSICS_TRACTOR.get());
        helper.setBlock(source.south(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.NORTH));
        var motor = (CreativeMotorBlockEntity) helper.getBlockEntity(source.south());
        var tractor = (PhysicsTractorBlockEntity) helper.getBlockEntity(source);
        var saved = tractor.saveWithoutMetadata(level.registryAccess());
        saved.putBoolean("OverloadLocked", true);
        tractor.loadWithComponents(saved, level.registryAccess());
        motor.initialize();
        tractor.initialize();
        motor.generatedSpeed.setValue(128);
        motor.updateGeneratedRotation();
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(tractor.beamReady() && !tractor.tractionEnabled()
                            && tractor.saveWithoutMetadata(level.registryAccess()).getBoolean("OverloadLocked"),
                    "A powered reload cleared the overload latch");
            helper.setBlock(power, Blocks.AIR);
            helper.assertTrue(tractor.saveWithoutMetadata(level.registryAccess()).getBoolean("OverloadPowerWasOff"),
                    "Falling redstone edge was not persisted");
            helper.setBlock(power, Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(tractor.tractionEnabled()
                            && !tractor.saveWithoutMetadata(level.registryAccess()).getBoolean("OverloadLocked"),
                    "A new rising edge did not reset the overload latch");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void redstoneEnablesCaptureAndPowerLossImmediatelyReleases(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = physicalOrigin(helper, 4), source = origin.south(5), power = source.west();
        level.removeBlock(power, false);
        level.setBlock(origin, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        var body = SubLevelAssemblyHelper.assembleBlocks(level, origin, List.of(origin), new BoundingBox3i(origin, origin));
        level.setBlock(source, GeneratedMod.PHYSICS_TRACTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(source.south(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.NORTH), Block.UPDATE_ALL);
        var motor = (CreativeMotorBlockEntity) level.getBlockEntity(source.south());
        var tractor = (PhysicsTractorBlockEntity) level.getBlockEntity(source);
        motor.initialize();tractor.initialize();motor.generatedSpeed.setValue(128);motor.updateGeneratedRotation();
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(tractor.ratedForce() == 0 && tractor.targetId() == null,
                    "unpowered tractor must not capture or provide traction");
            helper.assertTrue(tractor.beamReady() && !tractor.tractionEnabled(),
                    "standby must be visually ready without claiming a target");
            var system = dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem.get(level);
            tractor.physicsStep(system, .05);
            var probe = new PhysicsTractorBlockEntity(source, tractor.getBlockState());
            helper.assertTrue(!tractor.hasRigidConnection() && TractorRuntime.claim(level, body, probe),
                    "standby applied force or reserved the target");
            // The temporary test claimant must not prevent the real acquisition below.
            TractorRuntime.release(level, body.getUniqueId(), probe);
            var snapshot = tractor.getUpdateTag(level.registryAccess());
            var clientCopy = new PhysicsTractorBlockEntity(source, tractor.getBlockState());
            clientCopy.handleUpdateTag(snapshot, level.registryAccess());
            helper.assertTrue(clientCopy.beamReady() && !clientCopy.tractionEnabled()
                    && !snapshot.contains("BeamGuide") && clientCopy.holdDistance() == tractor.holdDistance(),
                    "state snapshot contains a removed endpoint or lost its hold distance");
            var saved = tractor.saveWithoutMetadata(level.registryAccess());
            helper.assertTrue(!saved.contains("BeamGuide") && !saved.contains("BeamReady") && !saved.contains("TractorTarget"),
                    "visual state or an active grab leaked into the save format");
            level.setBlock(power, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            helper.runAfterDelay(6, () -> {
                try {
                    helper.assertTrue(body.getUniqueId().equals(tractor.targetId()) && tractor.ratedForce() == 20480,
                            "redstone did not enable capture at the rated force");
                    tractor.physicsStep(system, .05);
                    helper.assertTrue(tractor.hasRigidConnection(), "powered tractor did not create a rigid joint");
                    var handle = system.getPhysicsHandle(body);
                    var direction = new Vector3d(2, -3, 6);
                    handle.addLinearAndAngularVelocity(direction.sub(handle.getLinearVelocity(new Vector3d()), new Vector3d()),
                            new Vector3d(0, .4, 0));
                    var spin = handle.getAngularVelocity(new Vector3d());
                    NeoForge.EVENT_BUS.post(new ForgeSablePostPhysicsTickEvent(system, .05));
                    helper.assertTrue(handle.getLinearVelocity(new Vector3d()).distance(direction) < 1e-5,
                            "the experimental cap restricted ordinary cargo speed");
                    helper.assertTrue(handle.getAngularVelocity(new Vector3d()).distance(spin) < 1e-5,
                            "sampling the rigid joint must not overwrite angular velocity");
                    level.removeBlock(power, false);
                    helper.assertTrue(tractor.targetId() == null && !tractor.hasRigidConnection(),
                            "power loss must immediately release the live target and controller");
                    tractor.physicsStep(system, .05);
                    handle.addLinearAndAngularVelocity(new Vector3d(0, -4, 0), new Vector3d());
                    var releasedVelocity = handle.getLinearVelocity(new Vector3d());
                    NeoForge.EVENT_BUS.post(new ForgeSablePostPhysicsTickEvent(system, .05));
                    helper.assertTrue(handle.getLinearVelocity(new Vector3d()).distance(releasedVelocity) < 1e-5,
                            "released cargo lost its momentum");
                    helper.assertTrue(!tractor.hasRigidConnection() && tractor.usage() == 0 && !body.isRemoved(),
                            "power loss retained a force or deleted cargo");
                } finally {
                    tractor.release();
                    SubLevelContainer.getContainer(level).removeSubLevel(body, SubLevelRemovalReason.REMOVED);
                    level.removeBlock(power, false);level.removeBlock(source, false);level.removeBlock(source.south(), false);
                    closePhysicalSite(helper, origin);
                }
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void guideStopsAtStaticSurfacesAndTurnsOffWithInsufficientSpeed(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(5, 5, 5)), wall = pos.north(3);
        level.setBlock(pos, GeneratedMod.PHYSICS_TRACTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(wall, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos.south(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.NORTH), Block.UPDATE_ALL);
        var motor = (CreativeMotorBlockEntity) level.getBlockEntity(pos.south());
        var tractor = (PhysicsTractorBlockEntity) level.getBlockEntity(pos);
        motor.initialize();tractor.initialize();motor.generatedSpeed.setValue(128);motor.updateGeneratedRotation();
        helper.runAfterDelay(5, () -> {
            var from = Vec3.atCenterOf(pos).add(0, 0, -.51);
            var hit = TractorRaycast.trace(level, null, from, from.add(0, 0, -32));
            helper.assertTrue(hit.body() == null && wall.equals(hit.blockPos())
                    && Math.abs(hit.point().z - (wall.getZ() + 1)) < 1E-6, "visual ray did not stop on the near static face");
            helper.assertTrue(!tractor.getUpdateTag(level.registryAccess()).contains("BeamGuide"), "server still sends an attached visual endpoint");
            level.setBlock(pos.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            helper.runAfterDelay(1, () -> {
                helper.assertTrue(tractor.tractionEnabled() && tractor.targetId() == null,
                        "redstone search through a static obstruction must remain visual only");
                level.removeBlock(pos.west(), false);
                helper.runAfterDelay(1, () -> {
                    helper.assertTrue(tractor.beamReady() && !tractor.tractionEnabled(),
                            "power loss did not restore the aiming beam");
                    tractor.updateFromNetwork(0, 1, 1);
                    helper.runAfterDelay(1, () -> {
                        helper.assertTrue(tractor.isOverStressed() && !tractor.beamReady(),
                                "an overstressed drive left the guide beam enabled");
                        tractor.updateFromNetwork(16384, 0, 1);
                        motor.generatedSpeed.setValue(32);motor.updateGeneratedRotation();
                        helper.runAfterDelay(3, () -> {
                            helper.assertTrue(!tractor.beamReady() && !tractor.tractionEnabled()
                                    && tractor.targetId() == null, "insufficient speed left a beam or active target");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void guideUnloadedBoundaryDoesNotLoadChunksOrShowSurface(GameTestHelper helper) {
        var level = helper.getLevel();
        int x = 100_000_000, z = 100_000_000;
        helper.assertTrue(level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null, "boundary fixture unexpectedly loaded");
        int chunks = level.getChunkSource().getLoadedChunksCount();
        Vec3 start = new Vec3(x + .5, 85.5, z + .5);
        var trace = TractorRaycast.trace(level, null, start, start.add(32, 0, 0));
        helper.assertTrue(trace.body() == null && trace.blockPos() == null && start.distanceTo(trace.point()) < 1,
                "unloaded space must stop the beam without a surface reticle");
        helper.assertTrue(level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null
                && chunks == level.getChunkSource().getLoadedChunksCount(), "guide loaded or generated a chunk");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void guideEmptyRangeHasNoReticleAndNearestSurfaceWins(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = physicalOrigin(helper, 5);
        try {
            for (int i = 0; i <= 33; i++) level.setBlock(origin.east(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            Vec3 start = Vec3.atCenterOf(origin), end = start.add(32, 0, 0);
            var empty = TractorRaycast.trace(level, null, start, end);
            helper.assertTrue(empty.body() == null && empty.blockPos() == null && empty.point().equals(end),
                    "empty loaded range must end at 32 blocks without a reticle");
            level.setBlock(origin.east(6), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(origin.east(9), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            var wall = TractorRaycast.trace(level, null, start, end);
            helper.assertTrue(wall.body() == null && wall.blockPos().equals(origin.east(6)), "guide passed through the nearest opaque surface");
        } finally { closePhysicalSite(helper, origin); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void movingIdleEmitterDoesNotSynchronizeAttachedEndpoints(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = physicalOrigin(helper, 6);
        level.setBlock(origin, GeneratedMod.PHYSICS_TRACTOR.get().defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.EAST), Block.UPDATE_ALL);
        level.setBlock(origin.west(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.EAST), Block.UPDATE_ALL);
        var body = SubLevelAssemblyHelper.assembleBlocks(level, origin, List.of(origin, origin.west()),
                new BoundingBox3i(origin.west(), origin));
        helper.runAfterDelay(2, () -> {
            PhysicsTractorBlockEntity tractor = null;
            for (var actor : body.getPlot().getBlockEntityActors())
                if (actor instanceof PhysicsTractorBlockEntity t) tractor = t;
            helper.assertTrue(tractor != null, "moving emitter actor missing");
            var device = tractor;
            var motor = (CreativeMotorBlockEntity) level.getBlockEntity(device.getBlockPos().west());
            helper.assertTrue(motor != null, "moving source motor missing");
            motor.initialize();device.initialize();motor.generatedSpeed.setValue(128);motor.updateGeneratedRotation();
            helper.runAfterDelay(5, () -> {
                try {
                    helper.assertTrue(device.beamReady() && device.targetId() == null
                            && !device.getUpdateTag(level.registryAccess()).contains("BeamGuide"),
                            "idle moving source still synchronizes an attached endpoint");
                    body.logicalPose().position().add(3, 1, -2);
                    body.logicalPose().orientation().rotateY(.3);
                    Vec3 emitter = PhysicsTractorBlockEntity.global(body, Vec3.atCenterOf(device.getBlockPos()).add(.51, 0, 0));
                    Vec3 forward = body.logicalPose().transformNormal(new Vec3(1, 0, 0));
                    var ray = TractorRaycast.trace(level, body, emitter, emitter.add(forward.scale(32)));
                    helper.assertTrue(ray.body() != body && emitter.distanceTo(ray.point()) <= 32.001,
                            "visual collision ray hit its emitter or exceeded its range");
                    helper.assertTrue(!device.hasRigidConnection(), "aiming on a moving source created a force");
                } finally {
                    device.release();
                    SubLevelContainer.getContainer(level).removeSubLevel(body, SubLevelRemovalReason.REMOVED);
                    closePhysicalSite(helper, origin);
                }
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "tractor_assembly_connections", timeoutTicks = 50)
    public static void mountedTractorCannotGrabItsBearingAssembly(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos hullPos = physicalOrigin(helper, 7), tractorPos = hullPos.south(5);
        BlockPos hullBearingPos = hullPos.east(), intermediatePos = hullPos.east(8);
        var bearingState = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("simulated", "swivel_bearing"))
                .defaultBlockState();
        level.setBlock(hullPos, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(hullBearingPos, bearingState, Block.UPDATE_ALL);
        level.setBlock(intermediatePos, bearingState, Block.UPDATE_ALL);
        level.setBlock(tractorPos, GeneratedMod.PHYSICS_TRACTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(tractorPos.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(tractorPos.south(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.NORTH), Block.UPDATE_ALL);
        var hull = SubLevelAssemblyHelper.assembleBlocks(level, hullPos, List.of(hullPos, hullBearingPos),
                new BoundingBox3i(hullPos, hullBearingPos));
        var intermediate = SubLevelAssemblyHelper.assembleBlocks(level, intermediatePos, List.of(intermediatePos),
                new BoundingBox3i(intermediatePos, intermediatePos));
        var mount = SubLevelAssemblyHelper.assembleBlocks(level, tractorPos,
                List.of(tractorPos, tractorPos.west(), tractorPos.south()),
                new BoundingBox3i(tractorPos.west(), tractorPos.south()));
        var hullBearing = findActor(hull, SwivelBearingBlockEntity.class);
        var intermediateBearing = findActor(intermediate, SwivelBearingBlockEntity.class);
        var tractor = findActor(mount, PhysicsTractorBlockEntity.class);
        var motor = (CreativeMotorBlockEntity) level.getBlockEntity(tractor.getBlockPos().south());
        hullBearing.setSubLevelID(mount.getUniqueId());
        motor.initialize(); tractor.initialize(); motor.generatedSpeed.setValue(128); motor.updateGeneratedRotation();
        int[] ticks = {0};
        helper.onEachTick(() -> {
            boolean done = false;
            try {
                switch (++ticks[0]) {
                    case 4 -> {
                        helper.assertTrue(tractor.tractionEnabled(), "mounted fixture was not powered");
                        Vec3 start = PhysicsTractorBlockEntity.global(mount,
                                Vec3.atCenterOf(tractor.getBlockPos()).add(0, 0, -.51));
                        Vec3 forward = mount.logicalPose().transformNormal(new Vec3(0, 0, -1));
                        var hit = TractorRaycast.cast(level, mount, start, start.add(forward.scale(32)));
                        helper.assertTrue(hit != null && hit.body() == hull, "fixture beam did not hit its parent hull");
                        helper.assertTrue(tractor.targetId() == null && !tractor.hasRigidConnection(), "tractor grabbed its parent hull");
                        hullBearing.setSubLevelID(null);
                    }
                    case 11 -> {
                        helper.assertTrue(hull.getUniqueId().equals(tractor.targetId()) && tractor.hasRigidConnection(),
                                "tractor could not grab the hull as a separate assembly");
                        hullBearing.setSubLevelID(intermediate.getUniqueId());
                        intermediateBearing.setSubLevelID(mount.getUniqueId());
                    }
                    case 14 -> {
                        helper.assertTrue(TractorRuntime.sameAssemblyOnGameTick(level, mount, hull),
                                "multi-stage bearing links did not join both bodies");
                        helper.assertTrue(tractor.targetId() == null && !tractor.hasRigidConnection() && tractor.usage() == 0,
                                "tractor retained its grab after the hull rejoined the assembly");
                        helper.succeed();
                        done = true;
                    }
                }
            } catch (Throwable failure) {
                done = true;
                throw failure;
            } finally {
                if (done) {
                    tractor.release();
                    var container = SubLevelContainer.getContainer(level);
                    for (var body : List.of(mount, intermediate, hull))
                        if (!body.isRemoved()) container.removeSubLevel(body, SubLevelRemovalReason.REMOVED);
                    closePhysicalSite(helper, hullPos);
                }
            }
        });
    }

    private static <T> T findActor(ServerSubLevel body, Class<T> type) {
        for (var actor : body.getPlot().getBlockEntityActors())
            if (type.isInstance(actor)) return type.cast(actor);
        throw new IllegalStateException("Missing test actor " + type.getSimpleName());
    }

    private static BlockPos physicalOrigin(GameTestHelper helper, int lane) {
        int x = 160 + lane * 80;
        for (int cx = (x >> 4) - 1; cx <= (x >> 4) + 2; cx++)
            for (int cz = -1; cz <= 2; cz++) helper.getLevel().setChunkForced(cx, cz, true);
        return new BlockPos(x + 5, 85, 5);
    }
    private static void closePhysicalSite(GameTestHelper helper, BlockPos origin) {
        int x = origin.getX() - 5;
        // Temporary test tickets only; production devices never force chunks.
        for (int cx = (x >> 4) - 1; cx <= (x >> 4) + 2; cx++)
            for (int cz = -1; cz <= 2; cz++) helper.getLevel().setChunkForced(cx, cz, false);
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void lensAndShaftFacesRejectAttachmentsInEveryOrientation(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(5, 4, 5));
        for (Direction front : Direction.values()) {
            var state = GeneratedMod.PHYSICS_TRACTOR.get().defaultBlockState().setValue(BlockStateProperties.FACING, front);
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            for (Direction face : Direction.values()) {
                boolean allowed = face.getAxis() != front.getAxis() && face.getAxis() != TractorFacing.right(front).getAxis();
                for (var support : net.minecraft.world.level.block.SupportType.values())
                    helper.assertTrue(state.isFaceSturdy(level, pos, face, support) == allowed,
                            "incorrect attachment support: " + front + "/" + face + "/" + support);
                var attachFace = face == Direction.UP ? net.minecraft.world.level.block.state.properties.AttachFace.FLOOR
                        : face == Direction.DOWN ? net.minecraft.world.level.block.state.properties.AttachFace.CEILING
                        : net.minecraft.world.level.block.state.properties.AttachFace.WALL;
                for (Block attachment : List.of(Blocks.LEVER, Blocks.STONE_BUTTON)) {
                    var attached = attachment.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, attachFace)
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, face.getAxis().isHorizontal() ? face : Direction.NORTH);
                    helper.assertTrue(attached.canSurvive(level, pos.relative(face)) == allowed,
                            "attachment canSurvive mismatch: " + attachment + "/" + front + "/" + face);
                }
                if (face.getAxis().isHorizontal())
                    helper.assertTrue(Blocks.WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, face)
                            .canSurvive(level, pos.relative(face)) == allowed, "wall torch support mismatch");
                if (face == Direction.UP)
                    helper.assertTrue(Blocks.TORCH.defaultBlockState().canSurvive(level, pos.above()) == allowed, "standing torch support mismatch");
            }
            helper.assertTrue(!state.canOcclude() && state.isCollisionShapeFullBlock(level, pos), "support change altered collision/occlusion");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void displayMaximumWhileIdleAndSuppressUnchangedRefreshes(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(5, 4, 5));
        level.setBlock(pos, GeneratedMod.PHYSICS_TRACTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos.south(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.NORTH), Block.UPDATE_ALL);
        var motor = (CreativeMotorBlockEntity) level.getBlockEntity(pos.south());
        var tractor = (PhysicsTractorBlockEntity) level.getBlockEntity(pos);
        level.setBlock(pos.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        motor.initialize();tractor.initialize();motor.generatedSpeed.setValue(128);motor.updateGeneratedRotation();
        helper.runAfterDelay(5, () -> {
            tractor.tick();
            BlockPos linkPos = pos.above(), signPos = pos.east(3);
            level.setBlock(signPos, Blocks.OAK_SIGN.defaultBlockState(), Block.UPDATE_CLIENTS);
            var state = AllBlocks.DISPLAY_LINK.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP);
            level.setBlock(linkPos, state, Block.UPDATE_CLIENTS);
            var link = new CountingTractorLink(linkPos, state);level.setBlockEntity(link);
            link.activeSource = com.simibubi.create.api.behaviour.display.DisplaySource.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create_aerofreight", "tractor_maximum_force"));
            link.target(signPos);link.updateGatheredData();
            var sign = (net.minecraft.world.level.block.entity.SignBlockEntity) level.getBlockEntity(signPos);
            helper.assertTrue(sign.getFrontText().getMessage(0, false).getString().equals("20480 pN"), "idle display must show available maximum force");
            int before = link.calls;
            cn.blockforge.generated.createareofreight.infrastructure.neoforge.TractorDisplaySources.update(level, tractor);
            cn.blockforge.generated.createareofreight.infrastructure.neoforge.TractorDisplaySources.update(level, tractor);
            helper.assertTrue(link.calls == before, "unchanged force repeatedly refreshed display link");
            level.removeBlock(pos.west(), false);
            helper.runAfterDelay(1, () -> {
                tractor.tick();
                cn.blockforge.generated.createareofreight.infrastructure.neoforge.TractorDisplaySources.update(level, tractor);
                helper.assertTrue(sign.getFrontText().getMessage(0, false).getString().equals("0 pN"), "disabled display retained maximum force");
                link.activeSource = com.simibubi.create.api.behaviour.display.DisplaySource.get(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create_aerofreight", "tractor_force_usage"));
                link.updateGatheredData();
                helper.assertTrue(sign.getFrontText().getMessage(0, false).getString().equals("0%"), "no-force display utilization must be zero");
                helper.succeed();
            });
        });
    }
    private static final class CountingTractorLink extends com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity {
        int calls;
        CountingTractorLink(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
            super(com.simibubi.create.AllBlockEntityTypes.DISPLAY_LINK.get(), pos, state);
        }
        @Override public void updateGatheredData() { calls++;super.updateGatheredData(); }
    }

    @GameTest(template = "empty", timeoutTicks = 30)
    public static void placementToolsWrenchAndDrops(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "TractorTools"));
        player.setGameMode(GameType.SURVIVAL);
        int index = 0;
        for (Block block : new Block[]{GeneratedMod.PHYSICS_TRACTOR.get(), GeneratedMod.TRACTION_ANCHOR.get()}) {
            for (float yaw : new float[]{0, 90, 180, 270}) {
                BlockPos pos = helper.absolutePos(new BlockPos(2 + index++ % 4 * 3, 3, block == GeneratedMod.PHYSICS_TRACTOR.get() ? 3 : 8));
                level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                player.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + 2.5);
                player.setYRot(yaw); player.setYHeadRot(yaw); player.setXRot(0);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block));
                var hit = new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, .5, 0), Direction.UP, pos.below(), false);
                block.asItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
                var state = level.getBlockState(pos);
                helper.assertTrue(!state.canOcclude(), "partial model must not occlude neighbour faces");
                helper.assertTrue(state.is(block) && state.getValue(BlockStateProperties.FACING) == player.getDirection().getOpposite(), "front must face placer; block=" + block + ", yaw=" + yaw + ", pitch=" + player.getXRot() + ", actual=" + state + ", expected=" + player.getDirection().getOpposite());
                for (var tool : List.of(Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.GOLDEN_PICKAXE, Items.IRON_AXE))
                    helper.assertTrue(!new ItemStack(tool).isCorrectToolForDrops(state), "insufficient/wrong tool accepted");
                for (var tool : List.of(Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE))
                    helper.assertTrue(new ItemStack(tool).isCorrectToolForDrops(state), "iron+ pick rejected");
                var drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos), player, new ItemStack(Items.IRON_PICKAXE));
                helper.assertTrue(drops.size() == 1 && drops.getFirst().is(block.asItem()) && drops.getFirst().getCount() == 1, "mining loot is not exactly one block");
                // Use Create's actual wrench, not a direct replacement of the blockstate.
                player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                Direction clicked = state.getValue(BlockStateProperties.FACING).getAxis() == Direction.Axis.X ? Direction.NORTH : Direction.EAST;
                var wrenchHit = new BlockHitResult(Vec3.atCenterOf(pos), clicked, pos, false);
                var context = new UseOnContext(player, InteractionHand.MAIN_HAND, wrenchHit);
                player.setShiftKeyDown(false);
                player.getMainHandItem().getItem().useOn(context);
                helper.assertTrue(level.getBlockState(pos).getValue(BlockStateProperties.FACING)
                        == state.getValue(BlockStateProperties.FACING).getClockWise(clicked.getAxis()), "wrench did not turn around clicked side axis");
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                player.setShiftKeyDown(true);
                player.getMainHandItem().getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, wrenchHit));
                helper.assertTrue(level.getBlockState(pos).isAir(), "shift wrench failed to dismantle");
                int count = 0;
                for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
                    if (player.getInventory().getItem(slot).is(block.asItem())) count += player.getInventory().getItem(slot).getCount();
                for (var entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)))
                    if (entity.getItem().is(block.asItem())) count += entity.getItem().getCount();
                helper.assertTrue(count == 1, "wrench must return exactly one block");
                player.setShiftKeyDown(false);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void independentNetworksAndRatedForce(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(7, 4, 7));
        level.setBlock(pos, GeneratedMod.PHYSICS_TRACTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        var tractor = (PhysicsTractorBlockEntity) level.getBlockEntity(pos);
        level.setBlock(pos.south(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.NORTH), Block.UPDATE_ALL);
        level.setBlock(pos.west(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.EAST), Block.UPDATE_ALL);
        var main = (CreativeMotorBlockEntity) level.getBlockEntity(pos.south());
        var control = (CreativeMotorBlockEntity) level.getBlockEntity(pos.west());
        level.setBlock(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        main.initialize();control.initialize();tractor.initialize();
        main.generatedSpeed.setValue(128);main.updateGeneratedRotation();
        control.generatedSpeed.setValue(64);control.updateGeneratedRotation();
        helper.runAfterDelay(5, () -> {
            tractor.tick();
            helper.assertTrue(Math.abs(tractor.getSpeed()) == 128, "rear main drive has wrong speed");
            helper.assertTrue(Math.abs(tractor.controlSpeed()) == 64, "control drive has wrong speed");
            helper.assertTrue(tractor.network != null && tractor.getExtraKinetics().network != null
                    && !tractor.network.equals(tractor.getExtraKinetics().network), "rear and side networks merged");
            helper.assertTrue(tractor.calculateStressApplied() == 128, "wrong main stress coefficient");
            helper.assertTrue(tractor.ratedForce() == 20480, "128rpm must supply 20480N without a target");
            level.removeBlock(pos.above(), false);
            helper.runAfterDelay(1, () -> {
                tractor.tick();
                helper.assertTrue(tractor.ratedForce() == 0 && tractor.targetId() == null, "removing redstone must disable force");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void raycastAndStructureWideAnchorProtection(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = physicalOrigin(helper, 0);
        BlockPos anchorPos = origin.east(), power = anchorPos.east();
        level.setBlock(origin, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(power, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(anchorPos, GeneratedMod.TRACTION_ANCHOR.get().defaultBlockState()
                .setValue(BlockStateProperties.POWERED, true), Block.UPDATE_ALL);
        var body = SubLevelAssemblyHelper.assembleBlocks(level, origin, List.of(origin, anchorPos, power), new BoundingBox3i(origin, power));
        helper.assertTrue(body != null && !body.isRemoved(), "test assembly failed");
        helper.runAfterDelay(2, () -> {
            try {
                body.getPlot().updateBoundingBox();body.forceUpdateGlobalBounds();
                var worldPoint = Vec3.atCenterOf(origin);
                var hit = TractorRaycast.cast(level, null, worldPoint.add(0, 0, 5), worldPoint.add(0, 0, -1));
                helper.assertTrue(hit != null && hit.body() == body, "spatial raycast did not hit assembled stone");
                var renderPose = new dev.ryanhcode.sable.companion.math.Pose3d(body.logicalPose());
                renderPose.position().add(0, 0, .25);
                var visualHit = TractorRaycast.trace(level, null, worldPoint.add(0, 0, 5), worldPoint.add(0, 0, -1),
                        candidate -> candidate == body ? renderPose : candidate.logicalPose());
                helper.assertTrue(visualHit.body() == body
                        && renderPose.transformPosition(visualHit.point()).distanceTo(hit.worldPoint().add(0, 0, .25)) < 1E-5,
                        "visual ray ignored the supplied interpolated structure pose");
                level.getChunkAt(origin.south(24)); // Test fixture only: ensure the static world ray is loaded.
                var distant = TractorRaycast.cast(level, null, worldPoint.add(0, 0, 24), worldPoint.add(0, 0, -1));
                helper.assertTrue(distant != null && distant.body() == body
                        && !level.getBlockState(distant.blockPos()).isAir()
                        && distant.worldPoint().distanceTo(worldPoint) < 2,
                        "unloaded empty plot chunk was mistaken for a hit on the structure");
                helper.assertTrue(TractorRuntime.protectedOnGameTick(level, body), "active anchor did not protect other blocks of its structure");
                var actors = new java.util.ArrayList<TractionAnchorBlockEntity>();
                for (var actor : body.getPlot().getBlockEntityActors()) if (actor instanceof TractionAnchorBlockEntity anchor) actors.add(anchor);
                helper.assertTrue(actors.size() == 1, "anchor actor not preserved by Sable assembly");
                var anchor = actors.getFirst();
                BlockPos localPower = BlockPos.containing(body.logicalPose().transformPositionInverse(Vec3.atCenterOf(power)));
                level.removeBlock(localPower, false);
                level.setBlock(anchor.getBlockPos(), anchor.getBlockState().setValue(BlockStateProperties.POWERED, false), Block.UPDATE_ALL);
                anchor.refreshProtection();
                helper.assertTrue(!TractorRuntime.protectedOnGameTick(level, body), "deactivated anchor retained protection");
                var first = new PhysicsTractorBlockEntity(helper.absolutePos(new BlockPos(2, 5, 10)), GeneratedMod.PHYSICS_TRACTOR.get().defaultBlockState());
                var second = new PhysicsTractorBlockEntity(helper.absolutePos(new BlockPos(3, 5, 10)), GeneratedMod.PHYSICS_TRACTOR.get().defaultBlockState());
                helper.assertTrue(TractorRuntime.claim(level, body, first) && !TractorRuntime.claim(level, body, second), "multiple tractors claimed one target");
                TractorRuntime.release(level, body.getUniqueId(), first);
                helper.assertTrue(TractorRuntime.claim(level, body, second), "released UUID retained claim");
                TractorRuntime.release(level, body.getUniqueId(), second);
            } finally {
                SubLevelContainer.getContainer(level).removeSubLevel(body, SubLevelRemovalReason.REMOVED);
                            closePhysicalSite(helper, origin);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void capturedBodyReceivesForceAndPoweredAnchorStopsIt(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = physicalOrigin(helper, 1);
        level.setBlock(origin, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(origin.east(), GeneratedMod.TRACTION_ANCHOR.get().defaultBlockState(), Block.UPDATE_ALL);
        var body = SubLevelAssemblyHelper.assembleBlocks(level, origin, List.of(origin, origin.east()), new BoundingBox3i(origin, origin.east()));
        BlockPos source = origin.south(5);
        level.setBlock(source, GeneratedMod.PHYSICS_TRACTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(source.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(source.south(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.NORTH), Block.UPDATE_ALL);
        var motor = (CreativeMotorBlockEntity) level.getBlockEntity(source.south());
        var tractor = (PhysicsTractorBlockEntity) level.getBlockEntity(source);
        motor.initialize();tractor.initialize();motor.generatedSpeed.setValue(128);motor.updateGeneratedRotation();
        helper.runAfterDelay(5, () -> {
            try {
                body.getPlot().updateBoundingBox();body.forceUpdateGlobalBounds();
                tractor.tick();
                helper.assertTrue(body.getUniqueId().equals(tractor.targetId()), "powered tractor failed to capture physical target");
                var system = dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem.get(level);
                tractor.physicsStep(system, .05);
                helper.assertTrue(tractor.hasRigidConnection(), "tractor did not create a rigid joint");
                TractionAnchorBlockEntity anchor = null;
                for (var actor : body.getPlot().getBlockEntityActors()) if (actor instanceof TractionAnchorBlockEntity a) anchor = a;
                helper.assertTrue(anchor != null, "anchor missing after assembly");
                level.setBlock(anchor.getBlockPos(), anchor.getBlockState().setValue(BlockStateProperties.POWERED, true), Block.UPDATE_ALL);
                anchor.refreshProtection();
                // No intervening game tick: invalidation must prevent the next physical impulse immediately.
                tractor.physicsStep(system, .05);
                helper.assertTrue(tractor.usage() == 0, "anchor activation did not stop the next physical force step");
                helper.assertTrue(!tractor.hasRigidConnection(), "anchor left a live joint holding cargo");
                tractor.release();
                helper.assertTrue(tractor.targetId() == null && !body.isRemoved(), "release must not delete physical cargo");
            } finally {
                tractor.release();
                SubLevelContainer.getContainer(level).removeSubLevel(body, SubLevelRemovalReason.REMOVED);
                            level.removeBlock(source.west(), false);
                            closePhysicalSite(helper, origin);
                level.removeBlock(source, false);level.removeBlock(source.south(), false);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void offCentreCaptureHoldsAttitudeAndReleasesForce(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = physicalOrigin(helper, 2), source = origin.south(5);
        // The beam hits the left end, well away from the COM of this five-block cargo.
        var blocks = new java.util.ArrayList<BlockPos>();
        for (int x = 0; x < 5; x++) {
            blocks.add(origin.east(x));
            level.setBlock(origin.east(x), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        }
        var body = SubLevelAssemblyHelper.assembleBlocks(level, origin, blocks, new BoundingBox3i(origin, origin.east(4)));
        level.setBlock(source, GeneratedMod.PHYSICS_TRACTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(source.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(source.south(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.NORTH), Block.UPDATE_ALL);
        var motor = (CreativeMotorBlockEntity) level.getBlockEntity(source.south());
        var tractor = (PhysicsTractorBlockEntity) level.getBlockEntity(source);
        motor.initialize(); tractor.initialize(); motor.generatedSpeed.setValue(256); motor.updateGeneratedRotation();
        helper.runAfterDelay(5, () -> {
            body.getPlot().updateBoundingBox(); body.forceUpdateGlobalBounds(); tractor.tick();
            helper.assertTrue(body.getUniqueId().equals(tractor.targetId()), "off-centre capture failed");
            var capturedOrientation = new org.joml.Quaterniond(body.logicalPose().orientation());
            Vec3 initialPoint = PhysicsTractorBlockEntity.global(body, tractor.grabbedPoint());
            for (int tick = 10; tick <= 140; tick += 10) {
                int elapsed = tick;
                helper.runAfterDelay(tick, () -> {
                    try {
                        helper.assertTrue(body.getUniqueId().equals(tractor.targetId()), "constraint lost target at " + elapsed);
                        helper.assertTrue(tractor.hasRigidConnection(), "constraint not active at " + elapsed);
                        double angle = capturedOrientation.difference(body.logicalPose().orientation(), new org.joml.Quaterniond()).angle();
                        angle = Math.min(angle, Math.PI * 2 - angle);
                        helper.assertTrue(angle < .12, "off-centre traction rotated cargo: " + angle);
                        double displacement = PhysicsTractorBlockEntity.global(body, tractor.grabbedPoint()).distanceTo(initialPoint);
                        helper.assertTrue(displacement < .5, "cargo failed to hold position: " + displacement);
                        helper.assertTrue(tractor.usage() > 0 && Double.isFinite(tractor.usage()), "invalid applied force usage");
                        if (elapsed == 20) {
                            // Exercise native recovery, rather than only holding an undisturbed pose.
                            var handle = dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem.get(level).getPhysicsHandle(body);
                            handle.addLinearAndAngularVelocity(new org.joml.Vector3d(.8, .3, .4), new org.joml.Vector3d(.2, .15, .1));
                        }
                        if (elapsed == 140) {
                            System.out.println("TRACTOR_STABILITY mass=" + body.getMassTracker().getMass()
                                    + " angle=" + angle + " drift=" + displacement + " usage=" + tractor.usage());
                            tractor.release();
                            helper.assertTrue(!tractor.hasRigidConnection(), "release retained a rigid joint");
                            SubLevelContainer.getContainer(level).removeSubLevel(body, SubLevelRemovalReason.REMOVED);
                            level.removeBlock(source.west(), false);
                            closePhysicalSite(helper, origin);
                            helper.succeed();
                        }
                    } catch (Throwable failure) {
                        tractor.release();
                        if (!body.isRemoved()) SubLevelContainer.getContainer(level).removeSubLevel(body, SubLevelRemovalReason.REMOVED);
                            level.removeBlock(source.west(), false);
                            closePhysicalSite(helper, origin);
                        throw failure;
                    }
                });
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 70)
    public static void movingGrabKeepsSameBlockCentre(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = physicalOrigin(helper, 3), source = origin.south(5);
        level.removeBlock(source.north(2), false); // Clear the previous run's obstruction fixture.
        level.setBlock(origin, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        var body = SubLevelAssemblyHelper.assembleBlocks(level, origin, List.of(origin), new BoundingBox3i(origin, origin));
        level.setBlock(source, GeneratedMod.PHYSICS_TRACTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(source.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(source.south(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.NORTH), Block.UPDATE_ALL);
        var motor = (CreativeMotorBlockEntity) level.getBlockEntity(source.south());
        var tractor = (PhysicsTractorBlockEntity) level.getBlockEntity(source);
        motor.initialize();tractor.initialize();motor.generatedSpeed.setValue(128);motor.updateGeneratedRotation();
        helper.runAfterDelay(5, () -> {
            body.getPlot().updateBoundingBox();body.forceUpdateGlobalBounds();tractor.tick();
            helper.assertTrue(body.getUniqueId().equals(tractor.targetId()), "initial capture failed");
            Vec3 centre = tractor.grabbedPoint();
            helper.assertTrue(centre.equals(Vec3.atCenterOf(BlockPos.containing(centre))), "grab point must be block centre, not surface");
            for (int i = 1; i <= 20; i++) {
                final int tick = i;
                helper.runAfterDelay(i, () -> {
                    body.logicalPose().position().add(.025, .005, 0);
                    body.logicalPose().orientation().rotateY(.035);
                    body.forceUpdateGlobalBounds();tractor.tick();
                    helper.assertTrue(body.getUniqueId().equals(tractor.targetId()), "moving/rotating target lost persistent grab at tick " + tick);
                    helper.assertTrue(centre.equals(tractor.grabbedPoint()), "local block centre changed during grab");
                    if (tick == 20) {
                        // A real world obstruction still terminates the grab.
                        level.setBlock(source.north(2), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                        helper.runAfterDelay(1, () -> {
                            tractor.tick();helper.assertTrue(tractor.targetId() == null, "beam pulled target through world obstacle");
                            tractor.release();SubLevelContainer.getContainer(level).removeSubLevel(body, SubLevelRemovalReason.REMOVED);
                            level.removeBlock(source.west(), false);
                            closePhysicalSite(helper, origin);
                            helper.succeed();
                        });
                    }
                });
            }
        });
    }
}
