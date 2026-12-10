// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import com.simibubi.create.AllItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Uses the real Create wrench and Minecraft tool rules; never packaged in the release JAR. */
@GameTestHolder("create_aerofreight")
@PrefixGameTestTemplate(false)
public final class MachineDismantlingGameTests {
    private MachineDismantlingGameTests() {}

    @GameTest(template = "empty", batch = "machine_placement_rotation", timeoutTicks = 20)
    public static void machinesFacePlacerAndRetainInventoryWhenRotated(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        player.setGameMode(GameType.SURVIVAL);
        float originalYaw = player.getYRot();
        var previousHand = player.getMainHandItem().copy();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        try {
            for (Block block : new Block[]{GeneratedMod.PACKING_MACHINE.get(), GeneratedMod.ORDER_MACHINE.get()}) {
                helper.assertTrue(block.defaultBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING)
                        == Direction.NORTH, "old machine model default orientation changed");
                for (float yaw : new float[]{0, 90, 180, 270}) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                    player.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + 2.5);
                    player.setYRot(yaw);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block));
                    var hit = new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, .5, 0),
                            Direction.UP, pos.below(), false);
                    var result = block.asItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
                    var state = level.getBlockState(pos);
                    helper.assertTrue(result.consumesAction() && state.is(block), "machine item placement failed: " + block + ", yaw=" + yaw
                            + ", result=" + result + ", state=" + state);
                    Direction facing = player.getDirection().getOpposite();
                    helper.assertTrue(state.getValue(BlockStateProperties.HORIZONTAL_FACING) == facing,
                            "machine front does not face the player: " + block + ", yaw=" + yaw);
                    var entity = level.getBlockEntity(pos);
                    Container inventory = (Container) entity;
                    inventory.setItem(0, new ItemStack(Items.GOLD_INGOT, 3));
                    level.setBlock(pos, state.rotate(Rotation.CLOCKWISE_90), Block.UPDATE_ALL);
                    helper.assertTrue(level.getBlockEntity(pos) == entity && inventory.getItem(0).getCount() == 3,
                            "rotation replaced machine entity or lost inventory");
                    helper.assertTrue(level.getBlockState(pos).getValue(BlockStateProperties.HORIZONTAL_FACING)
                            == facing.getClockWise(), "machine rotation ignored facing");
                    inventory.clearContent();
                }
            }
        } finally {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            player.setYRot(originalYaw);
            player.setItemInHand(InteractionHand.MAIN_HAND, previousHand);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void cargoPartsRequireIronPickaxeWithoutDrops(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        for (Block block : new Block[]{GeneratedMod.CARGO_SHELL_SMALL.get(), GeneratedMod.CARGO_SHELL_MEDIUM.get(),
                GeneratedMod.CARGO_SHELL_LARGE.get(), GeneratedMod.CARGO_SHELL_YELLOW.get(),
                GeneratedMod.MODIFIER_CARGO_SHELL.get(), GeneratedMod.CARGO_FRAME.get(),
                GeneratedMod.FREIGHT_DOCKING_INTERFACE.get()}) {
            var state = block.defaultBlockState();
            level.setBlock(pos, state, Block.UPDATE_ALL);
            helper.assertTrue(state.getDestroySpeed(level, pos) >= 0, "cargo part cannot be mined: " + block);
            for (Item tool : new Item[]{Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.GOLDEN_PICKAXE,
                    Items.IRON_AXE}) {
                helper.assertTrue(!new ItemStack(tool).isCorrectToolForDrops(state),
                        "cargo part accepts insufficient or wrong tool: " + block + ": " + tool);
            }
            for (Item tool : new Item[]{Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE}) {
                ItemStack stack = new ItemStack(tool);
                helper.assertTrue(stack.isCorrectToolForDrops(state), "cargo part rejects valid pickaxe: " + block);
                helper.assertTrue(Block.getDrops(state, level, pos, level.getBlockEntity(pos), null, stack).isEmpty(),
                        "cargo part unexpectedly drops loot: " + block + ": " + tool);
            }
            level.destroyBlock(pos, true);
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).stream()
                    .noneMatch(entity -> entity.getItem().is(block.asItem())),
                    "destroyed cargo part spawned its item: " + block);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void machinesRequireIronPickaxe(GameTestHelper helper) {
        for (Block block : new Block[]{GeneratedMod.PACKING_MACHINE.get(), GeneratedMod.ORDER_MACHINE.get()}) {
            var state = block.defaultBlockState();
            for (Item tool : new Item[]{Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.GOLDEN_PICKAXE,
                    Items.IRON_AXE, Items.IRON_SHOVEL}) {
                helper.assertTrue(!new ItemStack(tool).isCorrectToolForDrops(state),
                        "insufficient or wrong tool can harvest " + block + ": " + tool);
            }
            for (Item tool : new Item[]{Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE}) {
                helper.assertTrue(new ItemStack(tool).isCorrectToolForDrops(state),
                        "valid pickaxe cannot harvest " + block + ": " + tool);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void createWrenchRecoversMachinesAndContents(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        player.setGameMode(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        try {
            for (int scenario = 0; scenario < 4; scenario++) {
                boolean orderMachine = scenario % 2 == 1;
                boolean fullInventory = scenario >= 2;
                Block block = orderMachine ? GeneratedMod.ORDER_MACHINE.get() : GeneratedMod.PACKING_MACHINE.get();
                Item input = orderMachine ? GeneratedMod.PACKED_CARGO.get() : Items.GOLD_INGOT;
                Item output = orderMachine ? GeneratedMod.NORMAL_ORDER_TICKET.get() : GeneratedMod.PACKED_CARGO.get();
                // Keep drops in the GameTest's loaded area so newly spawned entities are queryable.
                BlockPos pos = helper.absolutePos(new BlockPos(2 + scenario * 2, 2, 2));
                AABB area = new AABB(pos).inflate(3);
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                Container machine = (Container) level.getBlockEntity(pos);
                helper.assertTrue(machine != null, "machine block entity missing");
                machine.setItem(0, new ItemStack(input, 3));
                machine.setItem(1, new ItemStack(output, 2));
                player.getInventory().clearContent();
                if (fullInventory) {
                    for (int slot = 0; slot < 36; slot++) {
                        player.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
                    }
                }
                ItemStack wrench = AllItems.WRENCH.asStack();
                player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
                player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1);
                var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
                var result = wrench.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
                helper.assertTrue(result.consumesAction() && level.getBlockState(pos).isAir(),
                        "Create shift-wrench failed: " + block + ", full=" + fullInventory);
                helper.assertValueEqual(total(player.getInventory(), level.getEntitiesOfClass(ItemEntity.class, area),
                        block.asItem()), 1, "machine must be recovered exactly once");
                helper.assertValueEqual(total(player.getInventory(), level.getEntitiesOfClass(ItemEntity.class, area),
                        input), 3, "input must not be lost or duplicated");
                helper.assertValueEqual(total(player.getInventory(), level.getEntitiesOfClass(ItemEntity.class, area),
                        output), 2, "output must not be lost or duplicated");
                if (fullInventory) {
                    int droppedMachines = level.getEntitiesOfClass(ItemEntity.class, area).stream()
                            .map(ItemEntity::getItem).filter(stack -> stack.is(block.asItem()))
                            .mapToInt(ItemStack::getCount).sum();
                    helper.assertValueEqual(droppedMachines, 1, "full inventory must drop recovered machine");
                }
                level.getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
            }
        } finally {
            player.getInventory().clearContent();
            player.setShiftKeyDown(false);
        }
        helper.succeed();
    }

    private static int total(Container inventory, java.util.List<ItemEntity> drops, Item item) {
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) count += stack.getCount();
        }
        return count + drops.stream().map(ItemEntity::getItem).filter(stack -> stack.is(item))
                .mapToInt(ItemStack::getCount).sum();
    }
}
