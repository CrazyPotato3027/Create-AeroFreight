// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.FreightCageBlock;
import cn.blockforge.generated.createareofreight.block.FreightCageBlockEntity;
import cn.blockforge.generated.createareofreight.block.FreightCageCatcherBlock;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.simulated_team.simulated.index.SimBlockMovementChecks;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.function.Consumer;

@GameTestHolder("create_aerofreight_cage")
@PrefixGameTestTemplate(false)
public final class FreightCageGameTests {
    private FreightCageGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 35)
    public static void freightCageCapturesAndRestoresOnlyThroughDoor(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 3, 4));
        level.setBlock(pos, GeneratedMod.FREIGHT_CAGE.get().defaultBlockState(), Block.UPDATE_ALL);
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
                java.util.UUID.randomUUID(), "CageCaptureTest"));
        var original = player.getMainHandItem();
        try {
            player.setPos(Vec3.atBottomCenterOf(pos.south(2)));
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Sheep sheep = helper.spawn(EntityType.SHEEP, new BlockPos(5, 3, 4));
            sheep.setColor(DyeColor.BLUE);
            var uuid = sheep.getUUID();
            sheep.setLeashedTo(player, true);
            var state = level.getBlockState(pos);
            var cage = (FreightCageBlockEntity) level.getBlockEntity(pos);
            state.useWithoutItem(level, player, hit(pos, Direction.EAST));
            helper.assertTrue(!cage.occupied() && sheep.getLeashHolder() == player,
                    "an adult sheep should not fit the single-block cage");
            sheep.setAge(-200);
            state.useWithoutItem(level, player, hit(pos, Direction.EAST));
            helper.assertTrue(cage.occupied() && level.getEntity(uuid) == null, "leashed sheep was not captured");
            helper.assertTrue(!cage.getUpdateTag(level.registryAccess()).contains("Captive"), "private animal data reached the client");

            var saved = cage.saveWithFullMetadata(level.registryAccess());
            helper.assertTrue(!saved.contains("Appearance"), "server should save only the authoritative captive");
            var updateTag = cage.getUpdateTag(level.registryAccess());
            level.removeBlockEntity(pos);
            var replica = new FreightCageBlockEntity(pos, state);
            replica.handleUpdateTag(updateTag, level.registryAccess());
            level.setBlockEntity(replica);
            var snapshot = BlockSnapshot.create(level.dimension(), level, pos);
            level.removeBlockEntity(pos);
            var rebuiltReplica = new FreightCageBlockEntity(pos, state);
            level.setBlockEntity(rebuiltReplica);
            helper.assertTrue(snapshot.restoreBlockEntity(level, pos) && !rebuiltReplica.occupied()
                            && rebuiltReplica.appearance().equals(updateTag.getCompound("Appearance")),
                    "the NeoForge break rollback snapshot should restore the preview without granting a captive");
            level.removeBlockEntity(pos);
            level.setBlockEntity(BlockEntity.loadStatic(pos, state, saved, level.registryAccess()));
            cage = (FreightCageBlockEntity) level.getBlockEntity(pos);
            state.useWithoutItem(level, player, hit(pos, Direction.EAST));
            helper.assertTrue(cage.occupied(), "an unmarked side opened the cage");

            for (int offset = 1; offset <= 4; offset++) {
                level.setBlock(pos.north(offset), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(pos.north(offset).above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            }
            state.useWithoutItem(level, player, hit(pos, Direction.NORTH));
            helper.assertTrue(cage.occupied() && level.getEntity(uuid) == null, "a blocked door lost the sheep");
            for (int offset = 1; offset <= 4; offset++) {
                level.removeBlock(pos.north(offset), false);
                level.removeBlock(pos.north(offset).above(), false);
            }
            state.useWithoutItem(level, player, hit(pos, Direction.NORTH));
            helper.assertTrue(!cage.occupied(), "the cage did not clear after successful release");
            var cleared = cage.getUpdateTag(level.registryAccess());
            helper.assertTrue(cleared.contains("Appearance") && cleared.getCompound("Appearance").isEmpty(),
                    "releasing an animal must send an explicit clear to the client");
            helper.assertTrue(level.getEntity(uuid) instanceof Sheep restored && restored.getColor() == DyeColor.BLUE
                    && restored.isBaby() && !restored.isLeashed(), "UUID, dye, age, or leash state was not restored");
            helper.succeed();
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, original);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void freightCageBulkPlacementAndRotatedSableTransfer(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
                java.util.UUID.randomUUID(), "CageLayerTest"));
        player.setGameMode(GameType.SURVIVAL);
        BlockPos base = helper.absolutePos(new BlockPos(3, 4, 3));
        player.setPos(Vec3.atBottomCenterOf(base.south(4)));
        player.setYRot(180);
        var cageItem = GeneratedMod.FREIGHT_CAGE_ITEM.get();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(cageItem, 4));
        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            BlockPos support = base.offset(x,-1,z);
            level.setBlock(support, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            place(helper, player, support);
        }
        helper.runAfterDelay(3, () -> {
            var lower = (FreightCageBlockEntity) level.getBlockEntity(base);
            helper.assertTrue(lower.layout().width() == 2 && lower.layout().height() == 1, "footprint did not assemble");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(cageItem));
            player.getInventory().setItem(9, new ItemStack(cageItem));
            player.getInventory().setItem(17, new ItemStack(cageItem, 2));
            place(helper, player, base);
        });
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(player.getMainHandItem().isEmpty() && player.getInventory().getItem(9).isEmpty()
                    && player.getInventory().getItem(17).isEmpty(), "squared layer did not consume four blocks from the inventory");
            var layout = ((FreightCageBlockEntity) level.getBlockEntity(base)).layout();
            helper.assertTrue(layout.width() == 2 && layout.height() == 2, "the full new layer did not assemble");
            var cow = helper.spawn(EntityType.COW, new BlockPos(4, 4, 6));
            cow.setLeashedTo(player, true);
            var uuid = cow.getUUID();
            level.getBlockState(base).useWithoutItem(level, player, hit(base, Direction.SOUTH));
            helper.assertTrue(level.getEntity(uuid) == null, "the two-block tall cage failed to capture the cow");
            var queue = new ArrayDeque<BlockPos>();
            var visited = new HashSet<BlockPos>();
            visited.add(base);
            SimBlockMovementChecks.addAdditionalBlocks(level.getBlockState(base), level, base, queue, visited);
            helper.assertTrue(queue.size() == 7, "Sable assembler did not gather every cage cell");

            var blocks = new java.util.ArrayList<BlockPos>();
            blocks.add(base);
            blocks.addAll(queue);
            var bounds = new BoundingBox3i(base, base.offset(1,1,1));
            var body = SubLevelAssemblyHelper.assembleBlocks(level, base, blocks, bounds);
            boolean disassembled = false;
            try {
                var plot = body.getPlot().getBoundingBox();
                BlockPos movedBase = new BlockPos(plot.minX(), plot.minY(), plot.minZ());
                var moved = (FreightCageBlockEntity) level.getBlockEntity(movedBase);
                helper.assertTrue(moved != null && moved.layout().height() == 2, "cage membership was lost when physicalized");
                var root = (FreightCageBlockEntity) level.getBlockEntity(moved.layout().anchor());
                helper.assertTrue(root != null && root.occupied(), "captive NBT was lost when physicalized");
                var destination = base.offset(8,0,8);
                var transform = new SubLevelAssemblyHelper.AssemblyTransform(
                        movedBase, destination, -1, Rotation.CLOCKWISE_90, level);
                BlockPos rotatedAnchor = transform.apply(root.getBlockPos());
                SimAssemblyHelper.disassembleSubLevel(level, body, movedBase, destination, Rotation.CLOCKWISE_90, false);
                disassembled = true;
                var rotated = (FreightCageBlockEntity) level.getBlockEntity(rotatedAnchor);
                helper.assertTrue(rotated != null && rotated.occupied() && rotated.layout().width() == 2,
                        "rotated restore lost the occupant or the original geometry");
                for (BlockPos cell : rotated.layout().positions()) {
                    helper.assertTrue(level.getBlockEntity(cell) instanceof FreightCageBlockEntity member
                            && member.layout().equals(rotated.layout()), "rotated restore broke the coordinate-relative layout");
                }
                var door = rotated.layout().door();
                level.getBlockState(door).useWithoutItem(level, player, hit(door, rotated.layout().front()));
                helper.assertTrue(!rotated.occupied() && level.getEntity(uuid) instanceof net.minecraft.world.entity.animal.Cow,
                        "a rotated cage could not release its original cow");
                // Let Sable finish processing the emptied plot before the game test server shuts down.
                helper.runAfterDelay(8, helper::succeed);
            } finally {
                if (!disassembled && !body.isRemoved()) {
                    SubLevelContainer.getContainer(level).removeSubLevel(body, SubLevelRemovalReason.REMOVED);
                }
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 45)
    public static void freightCageCatcherRequiresCompleteRoofAndNewRedstonePulse(GameTestHelper helper) {
        var level = helper.getLevel();
        var catcher = GeneratedMod.FREIGHT_CAGE_CATCHER.get();
        var base = helper.absolutePos(new BlockPos(3, 4, 3));
        var roof = base.above();
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
                java.util.UUID.randomUUID(), "CatcherPulseTest"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(base.south(5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GeneratedMod.FREIGHT_CAGE_ITEM.get(), 4));
        for (BlockPos cell : BlockPos.betweenClosed(base, base.offset(1, 0, 1))) {
            level.setBlock(cell.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            place(helper, player, cell.below());
        }
        var sheep = helper.spawn(EntityType.SHEEP, new BlockPos(3, 6, 3));
        sheep.setAge(-1000);
        sheep.setNoAi(true);
        sheep.setNoGravity(true);
        sheep.setPos(Vec3.atBottomCenterOf(roof.above()).add(0, 0.125, 0));
        sheep.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
        sheep.setHealth(3.5f);
        sheep.setColor(DyeColor.BLACK);
        var uuid = sheep.getUUID();
        BlockPos trigger = roof.east(2);
        var roofCenter = Vec3.atLowerCornerOf(roof).add(1, 1.05, 1);
        int[] fallSounds = {0};
        Consumer<PlayLevelSoundEvent.AtPosition> fallListener = event -> {
            if (event.getLevel() == level && event.getSound() != null
                    && event.getSound().value() == SoundEvents.GENERIC_SMALL_FALL
                    && event.getPosition().distanceToSqr(roofCenter) < 0.01) fallSounds[0]++;
        };
        NeoForge.EVENT_BUS.addListener(fallListener);
        helper.runAfterDelay(4, () -> {
            level.setBlock(roof, catcher.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(roof.east(), catcher.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(trigger, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        });
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(!level.getBlockState(roof).getValue(FreightCageCatcherBlock.OPEN)
                    && level.getEntity(uuid) == sheep, "a partial roof activated");
            sheep.setHealth(4.5f);
            level.setBlock(roof.south(), catcher.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(roof.south().east(), catcher.defaultBlockState(), Block.UPDATE_ALL);
        });
        helper.runAfterDelay(12, () -> {
            for (BlockPos tile : BlockPos.betweenClosed(roof, roof.south().east())) {
                var state = level.getBlockState(tile);
                helper.assertTrue(state.getValue(FreightCageCatcherBlock.OPEN)
                        && state.getCollisionShape(level, tile) == net.minecraft.world.phys.shapes.Shapes.block(),
                        "full roof did not open together or lost its full-block collision");
                helper.assertTrue(state.getValue(FreightCageCatcherBlock.X_LAMP) == (tile.getX() == roof.getX()
                                ? FreightCageCatcherBlock.Lamp.LOW : FreightCageCatcherBlock.Lamp.HIGH)
                                && state.getValue(FreightCageCatcherBlock.Z_LAMP) == (tile.getZ() == roof.getZ()
                                ? FreightCageCatcherBlock.Lamp.LOW : FreightCageCatcherBlock.Lamp.HIGH),
                        "even edges did not reserve one half of the center lamp on either tile");
            }
            helper.assertTrue(level.getEntity(uuid) == sheep, "mob above the health limit was captured");
            sheep.setHealth(4);
        });
        helper.runAfterDelay(16, () -> {
            helper.assertTrue(level.getEntity(uuid) == sheep, "steady redstone repeated the capture attempt");
            level.removeBlock(trigger, false);
        });
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(!level.getBlockState(roof).getValue(FreightCageCatcherBlock.OPEN), "roof stayed open without input");
            level.setBlock(trigger, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        });
        helper.runAfterDelay(24, () -> {
            NeoForge.EVENT_BUS.unregister(fallListener);
            helper.assertTrue(fallSounds[0] == 1, "only successful capture should play one fall sound at the roof center");
            var member = (FreightCageBlockEntity) level.getBlockEntity(base);
            var root = (FreightCageBlockEntity) level.getBlockEntity(member.layout().anchor());
            var saved = root.saveWithFullMetadata(level.registryAccess());
            helper.assertTrue(root.occupied() && level.getEntity(uuid) == null
                    && saved.getCompound("Captive").getUUID("UUID").equals(uuid), "mob at exactly 20% health was not captured and saved");
            level.removeBlock(roof.east(), false);
        });
        helper.runAfterDelay(28, () -> {
            helper.assertTrue(!level.getBlockState(roof).getValue(FreightCageCatcherBlock.OPEN)
                    && !level.getBlockState(roof.south().east()).getValue(FreightCageCatcherBlock.OPEN),
                    "removing a tile did not close the other catchers");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 45)
    public static void freightCageCatcherUsesInventoryAndKeepsCamouflage(GameTestHelper helper) {
        var level = helper.getLevel();
        var catcher = GeneratedMod.FREIGHT_CAGE_CATCHER.get();
        var item = GeneratedMod.FREIGHT_CAGE_CATCHER_ITEM.get();
        var base = helper.absolutePos(new BlockPos(3, 4, 3));
        var roof = base.above();
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
                java.util.UUID.randomUUID(), "CatcherStockTest"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(base.south(5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GeneratedMod.FREIGHT_CAGE_ITEM.get(), 4));
        for (BlockPos cell : BlockPos.betweenClosed(base, base.offset(1, 0, 1))) {
            level.setBlock(cell.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            place(helper, player, cell.below());
        }
        helper.runAfterDelay(4, () -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            player.getInventory().setItem(9, new ItemStack(item, 2));
            place(helper, player, base);
        });
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(level.getBlockState(roof).is(catcher) && !level.getBlockState(roof.east()).is(catcher)
                    && player.getInventory().getItem(9).getCount() == 2, "insufficient stock should place only the clicked tile");
            var moss = new ItemStack(Items.MOSS_BLOCK, 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, moss);
            level.getBlockState(roof).useItemOn(moss, level, player, InteractionHand.MAIN_HAND, hit(roof, Direction.UP));
            helper.assertTrue(moss.getCount() == 1 && level.getBlockState(roof).getValue(FreightCageCatcherBlock.COVER)
                    == FreightCageCatcherBlock.Cover.MOSS, "moss did not change the camouflage");
            var snow = new ItemStack(Items.SNOW_BLOCK, 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, snow);
            level.getBlockState(roof).useItemOn(snow, level, player, InteractionHand.MAIN_HAND, hit(roof, Direction.UP));
            helper.assertTrue(snow.getCount() == 1 && level.getBlockState(roof).getValue(FreightCageCatcherBlock.COVER)
                    == FreightCageCatcherBlock.Cover.SNOW, "a snow block did not change the camouflage");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            player.setShiftKeyDown(true);
            place(helper, player, base.east());
            player.setShiftKeyDown(false);
        });
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(level.getBlockState(roof.east()).is(catcher) && !level.getBlockState(roof.south()).is(catcher)
                    && player.getInventory().getItem(9).getCount() == 2, "sneaking should bypass automated roof placement");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            place(helper, player, base.south());
        });
        helper.runAfterDelay(16, () -> {
            for (BlockPos cell : BlockPos.betweenClosed(roof, roof.south().east())) {
                helper.assertTrue(level.getBlockState(cell).is(catcher), "inventory did not fill the missing roof tiles");
            }
            helper.assertTrue(player.getMainHandItem().isEmpty() && player.getInventory().getItem(9).getCount() == 1,
                    "roof fill did not spend exactly the missing tiles");
            helper.assertTrue(level.getBlockState(roof).getValue(FreightCageCatcherBlock.COVER)
                    == FreightCageCatcherBlock.Cover.SNOW, "filling the roof changed the snow camouflage");
            level.setBlock(roof.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        });
        helper.runAfterDelay(20, () -> {
            var state = level.getBlockState(roof);
            helper.assertTrue(state.getValue(FreightCageCatcherBlock.OPEN)
                    && state.getValue(FreightCageCatcherBlock.COVER) == FreightCageCatcherBlock.Cover.SNOW,
                    "opening the roof did not preserve the snow camouflage");
            level.removeBlock(roof.west(), false);
        });
        helper.runAfterDelay(24, () -> {
            var state = level.getBlockState(roof);
            helper.assertTrue(!state.getValue(FreightCageCatcherBlock.OPEN)
                    && state.getValue(FreightCageCatcherBlock.COVER) == FreightCageCatcherBlock.Cover.SNOW,
                    "closing the roof did not preserve the snow camouflage");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 45, batch = "freight_cage_catcher_sable")
    public static void freightCageCatcherFindsTargetsInWorldSpaceOnSable(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = helper.absolutePos(new BlockPos(3, 4, 3));
        var roof = base.above();
        level.setBlock(base, GeneratedMod.FREIGHT_CAGE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(roof, GeneratedMod.FREIGHT_CAGE_CATCHER.get().defaultBlockState(), Block.UPDATE_ALL);
        var body = SubLevelAssemblyHelper.assembleBlocks(level, base, java.util.List.of(base, roof), new BoundingBox3i(base, roof));
        var plot = body.getPlot().getBoundingBox();
        BlockPos movedBase = new BlockPos(plot.minX(), plot.minY(), plot.minZ());
        RigidBodyHandle.of(body).teleport(new org.joml.Vector3d(body.logicalPose().position()).add(4, 6, 0),
                body.logicalPose().orientation());
        helper.runAfterDelay(3, () -> {
            var sheep = helper.spawn(EntityType.SHEEP, new BlockPos(3, 7, 3));
            sheep.setAge(-1000);
            sheep.setNoAi(true);
            sheep.setNoGravity(true);
            sheep.getAttribute(Attributes.MAX_HEALTH).setBaseValue(8);
            sheep.setHealth(2);
            var target = body.logicalPose().transformPosition(Vec3.atBottomCenterOf(movedBase.above(2)).add(0, 0.5, 0));
            sheep.setPos(target);
            var uuid = sheep.getUUID();
            level.setBlock(movedBase.above().east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            helper.runAfterDelay(3, () -> {
                try {
                    var cage = (FreightCageBlockEntity) level.getBlockEntity(movedBase);
                    helper.assertTrue(cage.occupied() && level.getEntity(uuid) == null,
                            "physicalized catcher did not find the target above its world-space position");
                } finally {
                    if (!body.isRemoved()) SubLevelContainer.getContainer(level).removeSubLevel(body, SubLevelRemovalReason.REMOVED);
                }
                helper.runAfterDelay(8, helper::succeed);
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 45)
    public static void freightCageRebuildsLargestRemainingVolumeAfterBreakingACell(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
                java.util.UUID.randomUUID(), "CageRebuildTest"));
        player.setGameMode(GameType.SURVIVAL);
        BlockPos base = helper.absolutePos(new BlockPos(3, 4, 3));
        player.setPos(Vec3.atBottomCenterOf(base.south(6)));
        player.setYRot(180);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GeneratedMod.FREIGHT_CAGE_ITEM.get(), 27));
        for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) {
            BlockPos support = base.offset(x, -1, z);
            level.setBlock(support, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            place(helper, player, support);
        }
        helper.runAfterDelay(3, () -> place(helper, player, base));
        helper.runAfterDelay(6, () -> place(helper, player, base.above()));
        helper.runAfterDelay(9, () -> {
            var original = ((FreightCageBlockEntity) level.getBlockEntity(base)).layout();
            helper.assertTrue(original.width() == 3 && original.height() == 3, "test cage did not form");
            BlockPos internal = base.offset(1, 1, 1);
            var state = level.getBlockState(internal);
            helper.assertTrue(state.getCollisionShape(level, internal) == net.minecraft.world.phys.shapes.Shapes.block()
                    && state.getShape(level, internal) == net.minecraft.world.phys.shapes.Shapes.block(),
                    "every cell, including inner cells, should have one full-block shape");

            level.destroyBlock(base, false, player);
            var upper = ((FreightCageBlockEntity) level.getBlockEntity(base.above())).layout();
            helper.assertTrue(upper.width() == 3 && upper.height() == 2 && upper.front() == original.front(),
                    "removing one corner should retain the full 3×3×2 upper cage");
            for (BlockPos pos : upper.positions()) {
                helper.assertTrue(level.getBlockEntity(pos) instanceof FreightCageBlockEntity member
                        && member.layout().equals(upper), "upper cells disagree on the rebuilt cage");
            }
            var lower = ((FreightCageBlockEntity) level.getBlockEntity(base.offset(2, 0, 2))).layout();
            helper.assertTrue(lower.width() == 2 && lower.height() == 1, "the lower survivors should form a 2×2×1 cage");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 35)
    public static void narrowFreightCageCanStackTwoBlocksButNotThree(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
                java.util.UUID.randomUUID(), "NarrowCageTest"));
        player.setGameMode(GameType.SURVIVAL);
        var base = helper.absolutePos(new BlockPos(3, 4, 3));
        player.setPos(Vec3.atBottomCenterOf(base.south(3)));
        player.setYRot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GeneratedMod.FREIGHT_CAGE_ITEM.get(), 3));
        level.setBlock(base.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        place(helper, player, base.below());
        helper.runAfterDelay(2, () -> {
            player.setYRot(180);
            place(helper, player, base);
        });
        helper.runAfterDelay(4, () -> {
            var lower = (FreightCageBlockEntity) level.getBlockEntity(base);
            var upper = (FreightCageBlockEntity) level.getBlockEntity(base.above());
            var layout = lower.layout();
            helper.assertTrue(layout.width() == 1 && layout.height() == 2 && layout.front() == Direction.NORTH
                    && upper.layout().equals(layout), "the two cells should form one tall cage facing the original direction");
            helper.assertTrue(lower.getBlockState().getValue(FreightCageBlock.DOOR)
                    && !upper.getBlockState().getValue(FreightCageBlock.DOOR), "the only door should be at the bottom");
            var upperNbt = upper.saveWithFullMetadata(level.registryAccess());
            var restoredUpper = (FreightCageBlockEntity) BlockEntity.loadStatic(base.above(), upper.getBlockState(),
                    upperNbt, level.registryAccess());
            helper.assertTrue(restoredUpper.layout().equals(layout), "saving the upper cell should preserve its offset");
            place(helper, player, base.above());
        });
        helper.runAfterDelay(6, () -> {
            var lower = (FreightCageBlockEntity) level.getBlockEntity(base);
            var extra = (FreightCageBlockEntity) level.getBlockEntity(base.above(2));
            helper.assertTrue(lower.layout().height() == 2 && extra.layout().height() == 1,
                    "the third cell must remain a separate cage");
            var sheep = helper.spawn(EntityType.SHEEP, new BlockPos(5, 4, 4));
            var uuid = sheep.getUUID();
            sheep.setLeashedTo(player, true);
            level.getBlockState(base.above()).useWithoutItem(level, player, hit(base.above(), Direction.EAST));
            helper.assertTrue(lower.occupied(), "the narrow tall cage failed to accept an adult sheep");
            level.getBlockState(base).useWithoutItem(level, player, hit(base, Direction.NORTH));
            helper.assertTrue(!lower.occupied() && level.getEntity(uuid) instanceof Sheep,
                    "the tall cage's bottom door did not restore its sheep");
            level.destroyBlock(base.above(), false, player);
            helper.assertTrue(lower.layout().height() == 1 && extra.layout().height() == 1,
                    "breaking the upper member should leave two separate single-block cages");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "freight_cage_audio", timeoutTicks = 760)
    public static void occupiedCagePlaysItsMobSoundAtTheMovedCageAndStopsOnRelease(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(4, 5, 4));
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
                java.util.UUID.randomUUID(), "CageSoundListener"));
        // Participate in the proximity query without an actual modded network handshake.
        level.players().add(player);
        player.setPos(Vec3.atBottomCenterOf(origin.offset(6, -2, 3)));
        level.setBlock(origin, GeneratedMod.FREIGHT_CAGE.get().defaultBlockState(), Block.UPDATE_ALL);
        for (BlockPos p : BlockPos.betweenClosed(origin.offset(4,-2,-2), origin.offset(8,-2,2))) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        }
        var sheep = helper.spawn(EntityType.SHEEP, new BlockPos(5, 5, 4));
        var uuid = sheep.getUUID();
        sheep.setAge(-200);
        sheep.setLeashedTo(player, true);
        level.getBlockState(origin).useWithoutItem(level, player, hit(origin, Direction.NORTH));
        helper.assertTrue(level.getEntity(uuid) == null, "the sheep was not captured");
        var body = SubLevelAssemblyHelper.assembleBlocks(level, origin, java.util.List.of(origin), new BoundingBox3i(origin, origin));
        var plot = body.getPlot().getBoundingBox();
        var movedPos = new BlockPos(plot.minX(), plot.minY(), plot.minZ());
        var cage = (FreightCageBlockEntity) level.getBlockEntity(movedPos);
        helper.assertTrue(cage != null && cage.occupied(), "the moving plot has no captive");
        RigidBodyHandle.of(body).teleport(new org.joml.Vector3d(body.logicalPose().position()).add(6, 0, 0),
                body.logicalPose().orientation());

        int[] sounds = {0};
        int[] soundsAtRelease = {0};
        Consumer<PlayLevelSoundEvent.AtPosition> soundListener = event -> {
            if (event.getLevel() != level || event.getSound() == null || event.getSound().value() != SoundEvents.SHEEP_AMBIENT) return;
            Vec3 expected = body.logicalPose().transformPosition(cage.layout().bounds().getCenter());
            if (event.getPosition().distanceToSqr(expected) < 0.01 && Math.abs(expected.x - (origin.getX()+0.5)) > 3) {
                sounds[0]++;
            }
        };
        NeoForge.EVENT_BUS.addListener(soundListener);
        helper.runAfterDelay(350, () -> {
            helper.assertTrue(sounds[0] == 1 || sounds[0] == 2, "the displaced cage did not play one of its sheep sounds");
            soundsAtRelease[0] = sounds[0];
            level.getBlockState(movedPos).useWithoutItem(level, player, hit(movedPos, Direction.NORTH));
            helper.assertTrue(!cage.occupied() && level.getEntity(uuid) instanceof Sheep, "the moving cage did not release its sheep");
            level.getEntity(uuid).setSilent(true);
        });
        helper.runAfterDelay(700, () -> {
            NeoForge.EVENT_BUS.unregister(soundListener);
            helper.assertTrue(sounds[0] == soundsAtRelease[0], "cage sounds continued after release");
            level.players().remove(player);
            if (!body.isRemoved()) SubLevelContainer.getContainer(level).removeSubLevel(body, SubLevelRemovalReason.REMOVED);
            helper.runAfterDelay(8, helper::succeed);
        });
    }

    private static void place(GameTestHelper helper, net.minecraft.world.entity.player.Player player, BlockPos support) {
        var result = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(support, Direction.UP)));
        helper.assertTrue(result.consumesAction(), "cage block placement failed at " + support);
    }

    private static BlockHitResult hit(BlockPos pos, Direction side) {
        return new BlockHitResult(Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(side.getNormal()).scale(0.5)), side, pos, false);
    }
}
