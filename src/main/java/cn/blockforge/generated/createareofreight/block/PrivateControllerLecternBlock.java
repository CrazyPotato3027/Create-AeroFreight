// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

public final class PrivateControllerLecternBlock extends LecternBlock implements SpecialBlockItemRequirement {
    private static final MapCodec<LecternBlock> CODEC = simpleCodec(PrivateControllerLecternBlock::new);

    public PrivateControllerLecternBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HAS_BOOK, true));
    }

    @Override public MapCodec<LecternBlock> codec() { return CODEC; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PrivateControllerLecternEntity(pos, state);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        return interact(level, pos, player) ? ItemInteractionResult.CONSUME
                : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                         Player player, BlockHitResult hit) {
        return interact(level, pos, player) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    private boolean interact(Level level, BlockPos pos, Player player) {
        if (player.isSpectator() || !(level.getBlockEntity(pos) instanceof PrivateControllerLecternEntity lectern)) return false;
        if (player.isShiftKeyDown()) {
            if (!player.mayBuild()) return false;
            if (!level.isClientSide) dismount(level, pos);
            return true;
        }
        if (player instanceof ServerPlayer server) lectern.toggleUse(server);
        return true;
    }

    public void dismount(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(this) && level.setBlockAndUpdate(pos,
                Blocks.LECTERN.defaultBlockState().setValue(FACING, state.getValue(FACING))
                        .setValue(POWERED, state.getValue(POWERED)))) {
            AllSoundEvents.CONTROLLER_TAKE.playOnServer(level, pos);
        }
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (replacement.is(this)) return;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PrivateControllerLecternEntity lectern) {
            lectern.stopUse();
            // Sable assembly moves the controller together with the block entity's saved data.
            if (!moving) popResource(level, pos.above(), lectern.takeController());
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) { return 15; }

    @Override public ItemStack getCloneItemStack(BlockState state, net.minecraft.world.phys.HitResult hit,
                                                 net.minecraft.world.level.LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(Blocks.LECTERN);
    }

    @Override public ItemRequirement getRequiredItems(BlockState state, BlockEntity entity) {
        return new ItemRequirement(ItemRequirement.ItemUseType.CONSUME,
                List.of(new ItemStack(Blocks.LECTERN), new ItemStack(PrivateRedstone.CONTROLLER.get())));
    }
}
