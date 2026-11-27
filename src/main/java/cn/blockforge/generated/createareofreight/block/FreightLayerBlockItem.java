// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

abstract class FreightLayerBlockItem extends BlockItem {
    FreightLayerBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return super.place(context);
        Player player = context.getPlayer();
        BlockPos placed = context.getClickedPos().immutable();
        ItemStack handStack = context.getItemInHand();
        ItemStack material = handStack.copyWithCount(1);
        List<BlockPos> layer = player != null && player.getAbilities().mayBuild && !player.isShiftKeyDown()
                && !context.replacingClickedOnBlock() && context.getClickedFace() == Direction.UP
                ? planLayer(level, context, placed) : List.of();
        boolean completeLayer = !layer.isEmpty() && canPlaceLayer(level, context, layer, material, 1);
        InteractionResult result = super.place(context);
        if (!result.consumesAction() || !completeLayer) return result;

        if (level.captureBlockSnapshots) {
            // Wait for NeoForge to accept the original placement before spending stacks from other slots.
            var server = level.getServer();
            server.tell(new TickTask(server.getTickCount(), () -> finishLayer(level, context, placed, layer, material)));
        } else {
            finishLayer(level, context, placed, layer, material);
        }
        return result;
    }

    abstract List<BlockPos> planLayer(ServerLevel level, BlockPlaceContext context, BlockPos placed);

    private void finishLayer(ServerLevel level, BlockPlaceContext context, BlockPos placed,
                             List<BlockPos> layer, ItemStack material) {
        Player player = context.getPlayer();
        if (player == null || player.isRemoved() || player.level() != level || !player.getAbilities().mayBuild
                || !level.hasChunkAt(placed) || !level.getBlockState(placed).is(getBlock())
                || !layer.equals(planLayer(level, context, placed))
                || !canPlaceLayer(level, context, layer, material, 0)) return;

        for (BlockPos target : layer) {
            ItemStack stack = player.getAbilities().instabuild ? material : matchingStack(player, context.getItemInHand(), material);
            if (stack.isEmpty() || !stack.useOn(at(context, target, stack)).consumesAction()) break;
        }
        player.getInventory().setChanged();
    }

    private boolean canPlaceLayer(ServerLevel level, BlockPlaceContext context, List<BlockPos> layer,
                                  ItemStack material, int reserve) {
        Player player = context.getPlayer();
        ItemStack hand = context.getItemInHand();
        if (player == null || (!player.getAbilities().instabuild
                && available(player, hand, material) < layer.size() + reserve)) return false;

        for (BlockPos target : layer) {
            if (!level.hasChunkAt(target) || !level.mayInteract(player, target)
                    || !player.mayUseItemAt(target, Direction.UP, material)) return false;
            var next = at(context, target, material);
            if (!next.replacingClickedOnBlock() || !target.equals(next.getClickedPos())
                    || !next.canPlace() || getPlacementState(next) == null) return false;
        }
        return true;
    }

    private static BlockPlaceContext at(BlockPlaceContext context, BlockPos target, ItemStack stack) {
        Vec3 point = Vec3.atCenterOf(target).add(0, 0.5, 0);
        return new BlockPlaceContext(context.getLevel(), context.getPlayer(), context.getHand(), stack,
                new BlockHitResult(point, Direction.UP, target, false));
    }

    private static int available(Player player, ItemStack hand, ItemStack material) {
        int count = matches(hand, material) ? hand.getCount() : 0;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack != hand && matches(stack, material)) count += stack.getCount();
        }
        return count;
    }

    private static ItemStack matchingStack(Player player, ItemStack hand, ItemStack material) {
        if (matches(hand, material)) return hand;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (matches(stack, material)) return stack;
        }
        return ItemStack.EMPTY;
    }

    private static boolean matches(ItemStack stack, ItemStack material) {
        return !stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, material);
    }
}
