// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import dev.simulated_team.simulated.util.extra_kinetics.ExtraKinetics.ExtraKineticsBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class PhysicsTractorBlock extends KineticBlock
        implements IBE<PhysicsTractorBlockEntity>, ExtraKineticsBlock {
    public static final MapCodec<PhysicsTractorBlock> CODEC = simpleCodec(PhysicsTractorBlock::new);
    // Full local top/bottom support, but no centre/full support on the lens or shaft faces.
    // Kept separate from collision and occlusion so this cannot hide neighbouring faces.
    private static final VoxelShape HORIZONTAL_SUPPORT = Shapes.or(
            Block.box(0, 0, 0, 16, 1, 16), Block.box(0, 15, 0, 16, 16, 16));
    private static final VoxelShape VERTICAL_SUPPORT = Shapes.or(
            Block.box(0, 0, 0, 16, 16, 1), Block.box(0, 0, 15, 16, 16, 16));
    public static final IRotate CONTROL = new IRotate() {
        @Override public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
            return face.getAxis() == getRotationAxis(state);
        }
        @Override public Direction.Axis getRotationAxis(BlockState state) {
            return TractorFacing.right(state.getValue(BlockStateProperties.FACING)).getAxis();
        }
    };

    public PhysicsTractorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.FACING, Direction.NORTH)
                .setValue(BlockStateProperties.POWERED, false));
    }
    @Override protected MapCodec<? extends Block> codec() { return CODEC; }
    @Override protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(BlockStateProperties.FACING).getAxis() == Direction.Axis.Y
                ? VERTICAL_SUPPORT : HORIZONTAL_SUPPORT;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.FACING, context.getNearestLookingDirection().getOpposite())
                .setValue(BlockStateProperties.POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.FACING, BlockStateProperties.POWERED);
    }
    @Override public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(BlockStateProperties.FACING).getAxis();
    }
    @Override public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(BlockStateProperties.FACING).getOpposite();
    }
    @Override public IRotate getExtraKineticsRotationConfiguration() { return CONTROL; }
    @Override public Class<PhysicsTractorBlockEntity> getBlockEntityClass() { return PhysicsTractorBlockEntity.class; }
    @Override public BlockEntityType<? extends PhysicsTractorBlockEntity> getBlockEntityType() {
        return GeneratedMod.PHYSICS_TRACTOR_BE.get();
    }
    @Override protected boolean areStatesKineticallyEquivalent(BlockState a, BlockState b) {
        return super.areStatesKineticallyEquivalent(a, b)
                && a.getValue(BlockStateProperties.FACING) == b.getValue(BlockStateProperties.FACING);
    }
    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        if (!level.isClientSide()) {
            boolean signal = level.hasNeighborSignal(pos);
            if (signal != state.getValue(BlockStateProperties.POWERED)) {
                level.setBlock(pos, state.setValue(BlockStateProperties.POWERED, signal), Block.UPDATE_ALL);
                if (!signal) withBlockEntityDo(level, pos, PhysicsTractorBlockEntity::onRedstoneOff);
            }
        }
    }
    @Override public BlockState getRotatedBlockState(BlockState state, Direction face) { return TractorFacing.turn(state, face); }
    @Override public BlockState updateAfterWrenched(BlockState state, UseOnContext context) {
        withBlockEntityDo(context.getLevel(), context.getClickedPos(), PhysicsTractorBlockEntity::release);
        return state;
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.FACING, rotation.rotate(state.getValue(BlockStateProperties.FACING)));
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(BlockStateProperties.FACING)));
    }
}
