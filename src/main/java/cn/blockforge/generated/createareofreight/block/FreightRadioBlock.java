// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public final class FreightRadioBlock extends BaseEntityBlock implements IWrenchable {
    private static final MapCodec<FreightRadioBlock> CODEC = simpleCodec(FreightRadioBlock::new);
    private static final VoxelShape BASE = box(0, 0, 0, 16, 8, 16);
    static final IntegerProperty LAMP = IntegerProperty.create("lamp", 0, 2);
    static final BooleanProperty MESSAGE_REVISION = BooleanProperty.create("message_revision");

    public FreightRadioBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(LAMP, 0).setValue(MESSAGE_REVISION, false));
    }

    @Override protected MapCodec<FreightRadioBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BASE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, LAMP, MESSAGE_REVISION);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING,
                rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction face) {
        return face.getAxis().isVertical() ? rotate(state, Rotation.CLOCKWISE_90) : state;
    }

    @Override
    public FreightRadioBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FreightRadioBlockEntity(pos, state);
    }

    @Override
    public <T extends net.minecraft.world.level.block.entity.BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GeneratedMod.FREIGHT_RADIO_BE.get(),
                (world, pos, current, radio) -> radio.tickRadio());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player
                && level.getBlockEntity(pos) instanceof FreightRadioBlockEntity radio) {
            radio.bindOnPlacement(player);
            radio.checkRedstone();
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof FreightRadioBlockEntity radio) {
            radio.checkRedstone();
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof FreightRadioBlockEntity radio)) return InteractionResult.PASS;
        radio.bind(player);
        if (!radio.canConfigure(player)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.create_aerofreight.radio.owner_only"), true);
            return InteractionResult.CONSUME;
        }
        if (!radio.isTransmitter() && serverPlayer.containerMenu instanceof FreightRadioMenu open
                && open.radio() == radio) return InteractionResult.CONSUME;
        serverPlayer.openMenu(new SimpleMenuProvider((id, inventory, user) -> new FreightRadioMenu(id, radio),
                getName()), radio::writeMenuData);
        return InteractionResult.CONSUME;
    }
}
