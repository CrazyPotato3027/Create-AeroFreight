// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.NavigationChamberBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.simulated_team.simulated.index.SimDataComponents;
import dev.simulated_team.simulated.index.SimNavigationTargets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

@GameTestHolder("create_aerofreight_navigation")
@PrefixGameTestTemplate(false)
public final class NavigationChamberGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void horizontalArrivalWaitsForAnOutputSlotAndArmExtractsOnce(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var chamber = place(level, pos);
        var inlet = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        var outlet = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN);
        helper.assertTrue(inlet != null && outlet != null, "NeoForge did not expose both ports");
        var armPoint = ArmInteractionPoint.create(level, pos, chamber.getBlockState());
        helper.assertTrue(armPoint != null && armPoint.getMode() == ArmInteractionPoint.Mode.TAKE, "arm did not recognize source");
        armPoint.cycleMode();
        helper.assertTrue(armPoint.getMode() == ArmInteractionPoint.Mode.TAKE, "output became a deposit point");
        helper.assertTrue(inlet.insertItem(0, new ItemStack(Items.STICK), false).is(Items.STICK), "accepted non-target");

        ItemStack first = compass(level.dimension(), pos.east(4).above(30));
        ItemStack second = compass(level.dimension(), pos.north(4).below(30));
        helper.assertTrue(inlet.insertItem(0, first, true).isEmpty() && chamber.getHeldItem().isEmpty(),
                "simulated insertion changed inventory");
        helper.assertTrue(inlet.insertItem(0, first, false).isEmpty(), "input was rejected");
        helper.assertTrue(outlet.insertItem(0, second, false).getCount() == 1 && inlet.extractItem(0, 1, false).isEmpty(),
                "slot sidedness was bypassed");

        helper.runAfterDelay(3, () -> {
            helper.assertTrue(ItemStack.matches(chamber.output(), first), "inclusive horizontal arrival ignored the first target");
            helper.assertTrue(chamber.getUpdateTag(level.registryAccess()).getFloat("PointerAngle") == -90,
                    "the idle pointer did not face east");
            helper.assertTrue(inlet.insertItem(0, second, false).isEmpty(), "second target was rejected");
        });
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(ItemStack.matches(chamber.getHeldItem(), second) && ItemStack.matches(chamber.output(), first),
                    "second target overwrote a full output slot");
            var snapshot = chamber.saveWithoutMetadata(level.registryAccess());
            helper.assertTrue(snapshot.getBoolean("Arrived"), "waiting arrival was not saved");
            chamber.loadWithComponents(snapshot, level.registryAccess());
            helper.assertTrue(ItemStack.matches(armPoint.extract(null, 0, 1, true), first)
                    && ItemStack.matches(chamber.output(), first), "arm simulation changed the slot");
            helper.assertTrue(ItemStack.matches(armPoint.extract(null, 0, 1, false), first), "arm missed the first stack");
            helper.assertTrue(ItemStack.matches(outlet.extractItem(0, 1, false), second), "second stack was not transferred immediately");
            helper.assertTrue(armPoint.extract(null, 0, 1, false).isEmpty(), "arm extracted a stack twice");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeDirectionalSignalAndForeignDimension(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos source = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos invalidPos = source.south(2);
        var valid = place(level, source);
        var invalid = place(level, invalidPos);
        valid.itemHandler(Direction.UP).insertItem(0, compass(level.dimension(), source.east(12).south(5)), false);
        invalid.itemHandler(Direction.UP).insertItem(0, compass(Level.NETHER, invalidPos), false);

        helper.runAfterDelay(4, () -> {
            helper.assertTrue(level.getSignal(source, Direction.WEST) == 11
                            && level.getSignal(source, Direction.NORTH) == 4 && level.getSignal(source, Direction.EAST) == 0,
                    "native heading did not produce distinct east and south signal strengths");
            int levels = (11 << (Direction.EAST.get2DDataValue() * 4)) | (4 << (Direction.SOUTH.get2DDataValue() * 4));
            helper.assertTrue(valid.getUpdateTag(level.registryAccess()).getInt("Signals") == levels,
                    "the client did not receive the intermediate strengths for both indicators");
            helper.assertTrue(valid.output().isEmpty() && !valid.getHeldItem().isEmpty(), "distant target arrived early");
            for (Direction side : Direction.values()) {
                helper.assertTrue(level.getSignal(invalidPos, side) == 0, "foreign dimension produced a signal");
            }
            helper.assertTrue(invalid.output().isEmpty() && !invalid.getHeldItem().isEmpty(), "foreign target was consumed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 55)
    public static void assembledChamberUsesWorldCoordinatesAndRemainsAnArmSource(GameTestHelper helper) {
        var level = helper.getLevel();
        // Keep the plot well above the bottom of the world and away from far-coordinate precision loss.
        BlockPos pos = new BlockPos(920, 228, 8);
        level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        var fixed = place(level, pos);
        var stack = compass(level.dimension(), pos.above(20));
        fixed.itemHandler(Direction.UP).insertItem(0, stack, false);
        var body = SubLevelAssemblyHelper.assembleBlocks(level, pos, List.of(pos), new BoundingBox3i(pos, pos));
        var bounds = body.getPlot().getBoundingBox();
        var plotPos = new BlockPos(bounds.minX(), bounds.minY(), bounds.minZ());
        var center = body.logicalPose().transformPosition(net.minecraft.world.phys.Vec3.atCenterOf(plotPos));
        var delta = net.minecraft.world.phys.Vec3.atCenterOf(pos).subtract(center);
        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(body).teleport(
                new org.joml.Vector3d(body.logicalPose().position()).add(delta.x, delta.y, delta.z),
                new org.joml.Quaterniond().rotateY(Math.PI / 2));

        helper.runAfterDelay(5, () -> {
            try {
                var chamber = (NavigationChamberBlockEntity) level.getBlockEntity(plotPos);
                helper.assertTrue(chamber != null && ItemStack.matches(chamber.output(), stack),
                        "assembled chamber did not deliver at the world-space target");
                var reloadedPoint = ArmInteractionPoint.create(level, plotPos, chamber.getBlockState());
                helper.assertTrue(reloadedPoint != null && ItemStack.matches(reloadedPoint.extract(null, 0, 1, false), stack),
                        "arm could not take output in the Sable plot");
                helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).isEmpty(),
                        "assembly also dropped a copy of the input");
                helper.succeed();
            } finally {
                if (!body.isRemoved()) {
                    SubLevelContainer.getContainer(level).removeSubLevel(body, SubLevelRemovalReason.REMOVED);
                }
                level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
            }
        });
    }

    private static NavigationChamberBlockEntity place(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, GeneratedMod.NAVIGATION_CHAMBER.get().defaultBlockState(), Block.UPDATE_ALL);
        return (NavigationChamberBlockEntity) level.getBlockEntity(pos);
    }

    private static ItemStack compass(net.minecraft.resources.ResourceKey<Level> dimension, BlockPos pos) {
        ItemStack item = new ItemStack(Items.COMPASS);
        item.set(SimDataComponents.TARGET, SimNavigationTargets.COMPASS.get());
        item.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(GlobalPos.of(dimension, pos)), false));
        return item;
    }
}
