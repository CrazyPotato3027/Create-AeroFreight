// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public final class NavigationChamberBlock extends BaseEntityBlock implements IWrenchable {
    private static final MapCodec<NavigationChamberBlock> CODEC = simpleCodec(NavigationChamberBlock::new);
    static final IntegerProperty LAMPS = IntegerProperty.create("lamps", 0, 15);
    static final double OUTPUT_HEIGHT = 6.5 / 16;
    public static final double STOP_DISTANCE_PANEL_CENTER_Y = 11.0 / 16;
    private static final double PANEL_OUTSET_PIXELS = 0.1;
    public static final double STOP_DISTANCE_PANEL_OUTSET = PANEL_OUTSET_PIXELS / 16;
    private static final double PANEL_HALF_SIZE = 2.0 / 16;
    private static final VoxelShape BODY_SHAPE = Shapes.or(box(0, 0, 0, 16, 2, 16), box(1, 2, 1, 15, 10, 15),
            box(0, 10, 0, 16, 13, 16), box(4, 13, 4, 12, 15, 12));
    private static final VoxelShape SELECTION_SHAPE = Shapes.or(BODY_SHAPE,
            box(6, 9, -PANEL_OUTSET_PIXELS, 10, 13, 2 - PANEL_OUTSET_PIXELS),
            box(6, 9, 14 + PANEL_OUTSET_PIXELS, 10, 13, 16 + PANEL_OUTSET_PIXELS),
            box(-PANEL_OUTSET_PIXELS, 9, 6, 2 - PANEL_OUTSET_PIXELS, 13, 10),
            box(14 + PANEL_OUTSET_PIXELS, 9, 6, 16 + PANEL_OUTSET_PIXELS, 13, 10));

    public NavigationChamberBlock(Properties properties) {
        super(properties);
        // Simulated target implementations read the original navigation table's FACING property.
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.FACING, Direction.UP).setValue(LAMPS, 0));
    }

    @Override protected MapCodec<NavigationChamberBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected boolean isSignalSource(BlockState state) { return true; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.FACING, LAMPS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SELECTION_SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BODY_SHAPE;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction queryDirection) {
        return queryDirection.getAxis().isHorizontal() && level.getBlockEntity(pos) instanceof NavigationChamberBlockEntity chamber
                ? chamber.signalThrough(queryDirection.getOpposite()) : 0;
    }

    @Override
    public boolean shouldCheckWeakPower(BlockState state, SignalGetter level, BlockPos pos, Direction side) {
        return false;
    }

    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction side) {
        return side != null && side.getAxis().isHorizontal();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || isStopDistancePanel(hit)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!isTabletop(hit) || !NavigationChamberBlockEntity.accepts(stack)
                || !(level.getBlockEntity(pos) instanceof NavigationChamberBlockEntity chamber)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide && chamber.insertInput(stack, false, player) && !player.hasInfiniteMaterials()) stack.shrink(1);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof NavigationChamberBlockEntity chamber)) return InteractionResult.PASS;
        if (isTabletop(hit)) {
            if (chamber.getHeldItem().isEmpty()) return InteractionResult.PASS;
            if (!level.isClientSide) player.getInventory().placeItemBackInInventory(chamber.removeInput(player));
        } else if (isStopDistancePanel(hit)) {
            if (player instanceof ServerPlayer serverPlayer
                    && !(serverPlayer.containerMenu instanceof NavigationChamberMenu open && open.chamber() == chamber)) {
                serverPlayer.openMenu(new SimpleMenuProvider((id, inventory, user) -> new NavigationChamberMenu(id, chamber),
                        getName()), buffer -> buffer.writeVarInt(chamber.stopDistance()));
            }
        } else if (isOutputOpening(hit)) {
            if (chamber.output().isEmpty()) return InteractionResult.PASS;
            if (!level.isClientSide) player.getInventory().placeItemBackInInventory(chamber.takeOutput(false));
        } else {
            return InteractionResult.PASS;
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean isTabletop(BlockHitResult hit) {
        return hit.getDirection() == Direction.UP && hit.getLocation().y - hit.getBlockPos().getY() >= 10.0 / 16;
    }

    private static boolean isStopDistancePanel(BlockHitResult hit) {
        Direction face = hit.getDirection();
        if (!face.getAxis().isHorizontal()) return false;
        BlockPos pos = hit.getBlockPos();
        var local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        boolean xFace = face.getAxis() == Direction.Axis.X;
        double across = xFace ? local.z : local.x;
        double depth = xFace ? local.x : local.z;
        double outerFace = face.getAxisDirection() == Direction.AxisDirection.POSITIVE
                ? 1 + STOP_DISTANCE_PANEL_OUTSET : -STOP_DISTANCE_PANEL_OUTSET;
        return Math.abs(depth - outerFace) <= 1e-5
                && Math.abs(across - 0.5) <= PANEL_HALF_SIZE
                && Math.abs(local.y - STOP_DISTANCE_PANEL_CENTER_Y) <= PANEL_HALF_SIZE;
    }

    private static boolean isOutputOpening(BlockHitResult hit) {
        double y = hit.getLocation().y - hit.getBlockPos().getY();
        return hit.getDirection().getAxis().isHorizontal() && y >= 3.0 / 16 && y < 10.0 / 16;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!moved && !state.is(replacement.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof NavigationChamberBlockEntity chamber) {
            chamber.dropContents();
        }
        super.onRemove(state, level, pos, replacement, moved);
    }

    @Override
    public NavigationChamberBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NavigationChamberBlockEntity(pos, state);
    }

    @Override
    public <T extends net.minecraft.world.level.block.entity.BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, GeneratedMod.NAVIGATION_CHAMBER_BE.get(),
                (world, pos, current, chamber) -> chamber.tickChamber());
    }
}
