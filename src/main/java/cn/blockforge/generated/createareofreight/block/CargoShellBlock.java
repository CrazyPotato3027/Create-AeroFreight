// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 货柜外壳方块：带六个"外露面"状态属性，实现类似安山机壳的无缝连接材质。
 * 面板贴图本身没有边框，边框以 1/16 宽的贴条形式只在货物整体最外侧的棱边上渲染；
 * 单独放置时六个属性默认为 true，外观与旧版带边框贴图一致。
 */
public class CargoShellBlock extends CargoStructureBlock {
    public static final BooleanProperty FRAME_DOWN = BooleanProperty.create("frame_down");
    public static final BooleanProperty FRAME_UP = BooleanProperty.create("frame_up");
    public static final BooleanProperty FRAME_NORTH = BooleanProperty.create("frame_north");
    public static final BooleanProperty FRAME_SOUTH = BooleanProperty.create("frame_south");
    public static final BooleanProperty FRAME_WEST = BooleanProperty.create("frame_west");
    public static final BooleanProperty FRAME_EAST = BooleanProperty.create("frame_east");

    public CargoShellBlock(BlockBehaviour.Properties properties) {
        super(1, 1, 1, false, properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FRAME_DOWN, true)
                .setValue(FRAME_UP, true)
                .setValue(FRAME_NORTH, true)
                .setValue(FRAME_SOUTH, true)
                .setValue(FRAME_WEST, true)
                .setValue(FRAME_EAST, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FRAME_DOWN, FRAME_UP, FRAME_NORTH, FRAME_SOUTH, FRAME_WEST, FRAME_EAST);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withFrameFlags(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    /** 货柜外壳不承担交互功能，空手右键时不显示货物结构说明。 */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        return InteractionResult.PASS;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        refreshNeighbors(level, pos);
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        refreshNeighbors(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        BooleanProperty property = propertyFor(direction);
        if (property == null || !state.hasProperty(property)) {
            return state;
        }
        return state.setValue(property, !connects(neighborState));
    }

    /** 组装货物时按货物包围盒写入六向外露面标记，边框因此只出现在货物整体的最外侧棱边。 */
    public static BlockState withAssemblyFlags(BlockState state, boolean north, boolean east, boolean south,
                                               boolean west, boolean up, boolean down) {
        if (!state.hasProperty(FRAME_NORTH)) {
            return state;
        }
        return state.setValue(FRAME_NORTH, north)
                .setValue(FRAME_EAST, east)
                .setValue(FRAME_SOUTH, south)
                .setValue(FRAME_WEST, west)
                .setValue(FRAME_UP, up)
                .setValue(FRAME_DOWN, down);
    }

    /** 玩家单独摆放外壳方块时，按真实邻接关系计算边框：相邻货柜结构的一侧不显示边框。 */
    public static BlockState withFrameFlags(BlockState state, BlockGetter level, BlockPos pos) {
        if (!state.hasProperty(FRAME_NORTH)) {
            return state;
        }
        return withAssemblyFlags(state,
                !connects(level.getBlockState(pos.relative(Direction.NORTH))),
                !connects(level.getBlockState(pos.relative(Direction.EAST))),
                !connects(level.getBlockState(pos.relative(Direction.SOUTH))),
                !connects(level.getBlockState(pos.relative(Direction.WEST))),
                !connects(level.getBlockState(pos.relative(Direction.UP))),
                !connects(level.getBlockState(pos.relative(Direction.DOWN))));
    }

    /** 放置与拆除可能绕过邻居更新，这里主动重算周围外壳的边框状态。 */
    public static void refreshNeighbors(LevelAccessor level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos candidate = pos.relative(direction);
            BlockState current = level.getBlockState(candidate);
            if (!connects(current) || !(current.getBlock() instanceof CargoShellBlock)) {
                continue;
            }
            BlockState refreshed = withFrameFlags(current, level, candidate);
            if (!refreshed.equals(current)) {
                level.setBlock(candidate, refreshed, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    private static BooleanProperty propertyFor(Direction direction) {
        return switch (direction) {
            case NORTH -> FRAME_NORTH;
            case SOUTH -> FRAME_SOUTH;
            case EAST -> FRAME_EAST;
            case WEST -> FRAME_WEST;
            case UP -> FRAME_UP;
            case DOWN -> FRAME_DOWN;
        };
    }

    private static boolean connects(BlockState state) {
        return state.getBlock() instanceof CargoStructureBlock;
    }
}
