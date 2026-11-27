// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** 可组合的货运平台：只在平台组合的外轮廓显示红色镶边。 */
public class FreightPlatformBlock extends Block {
    public static final BooleanProperty NORTH = BooleanProperty.create("north");
    public static final BooleanProperty SOUTH = BooleanProperty.create("south");
    public static final BooleanProperty EAST = BooleanProperty.create("east");
    public static final BooleanProperty WEST = BooleanProperty.create("west");

    public FreightPlatformBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(NORTH, true)
                .setValue(SOUTH, true)
                .setValue(EAST, true)
                .setValue(WEST, true));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withEdgeState(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        refreshNeighbors(level, pos);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (level instanceof ServerLevel server && !previous.is(this) && !moving)
            cn.blockforge.generated.createareofreight.PlayerStationData.get(server).routePlatformChanged(server, pos);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        super.onRemove(state, level, pos, replacement, moving);
        if (level instanceof ServerLevel server && !replacement.is(this) && !moving)
            cn.blockforge.generated.createareofreight.PlayerStationData.get(server).routePlatformChanged(server, pos);
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        refreshNeighbors(level, pos);
    }

    /** 结构生成和拆除可能跳过原版邻居通知，主动重算相邻平台的外轮廓。 */
    public static void refreshNeighbors(LevelAccessor level, BlockPos pos) {
        refreshArea(level, pos, 1);
    }

    /**
     * 重算指定范围内所有平台方块的四向边框。
     * 结构模板可能跨区块分段写入，单独刷新相邻方块会留下旧状态；这里在整块区域内
     * 统一读取最终邻接关系，确保边框只出现在平台组件的真实外轮廓上。
     */
    public static void refreshArea(LevelAccessor level, BlockPos center, int radius) {
        int diameter = Math.max(0, radius);
        java.util.List<BlockPos> platforms = new java.util.ArrayList<>();
        for (int x = -diameter; x <= diameter; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -diameter; z <= diameter; z++) {
                    BlockPos candidate = center.offset(x, y, z);
                    if (isPlatform(level.getBlockState(candidate))) platforms.add(candidate.immutable());
                }
            }
        }
        for (BlockPos platformPos : platforms) {
            BlockState current = level.getBlockState(platformPos);
            BlockState refreshed = withEdgeState(current, level, platformPos);
            if (!refreshed.equals(current)) {
                level.setBlock(platformPos, refreshed, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    /** 刷新核心下方模板平台层；范围与野外站连续平台识别保持一致。 */
    public static void refreshStation(LevelAccessor level, BlockPos anchor) {
        if (level instanceof ServerLevel serverLevel) {
            cn.blockforge.generated.createareofreight.bootstrap.StationServices.registrations()
                    .queueRefresh(serverLevel, anchor);
            return;
        }
        java.util.List<BlockPos> platforms = new java.util.ArrayList<>();
        BlockPos core = anchor;
        for (int z = -32; z <= 32; z++) {
            for (int x = -32; x <= 32; x++) {
                BlockPos candidate = core.offset(x, -1, z);
                if (isPlatform(level.getBlockState(candidate))) platforms.add(candidate.immutable());
            }
        }
        for (BlockPos platformPos : platforms) {
            BlockState current = level.getBlockState(platformPos);
            BlockState refreshed = withEdgeState(current, level, platformPos);
            if (!refreshed.equals(current)) {
                level.setBlock(platformPos, refreshed, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer
                && PlayerDispatchStationBlock.submitAtPlatform(serverLevel, pos, serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction.getAxis().isHorizontal()) {
            return state.setValue(property(direction), isPlatform(neighborState) ? false : true);
        }
        return state;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, SOUTH, EAST, WEST);
    }

    public static BlockState withEdgeState(BlockState state, LevelAccessor level, BlockPos pos) {
        return state.setValue(NORTH, !isPlatform(level.getBlockState(pos.relative(Direction.NORTH))))
                .setValue(SOUTH, !isPlatform(level.getBlockState(pos.relative(Direction.SOUTH))))
                .setValue(EAST, !isPlatform(level.getBlockState(pos.relative(Direction.EAST))))
                .setValue(WEST, !isPlatform(level.getBlockState(pos.relative(Direction.WEST))));
    }

    private static BooleanProperty property(Direction direction) {
        return switch (direction) {
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
            default -> throw new IllegalArgumentException("Platform edge requires a horizontal direction");
        };
    }

    private static boolean isPlatform(BlockState state) {
        return state.getBlock() instanceof FreightPlatformBlock;
    }
}
