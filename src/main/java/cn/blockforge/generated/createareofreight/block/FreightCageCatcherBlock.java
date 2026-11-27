// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import com.mojang.serialization.MapCodec;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

public final class FreightCageCatcherBlock extends Block {
    private static final MapCodec<FreightCageCatcherBlock> CODEC = simpleCodec(FreightCageCatcherBlock::new);
    private static final Map<Direction, BooleanProperty> CONNECTIONS = Map.of(
            Direction.NORTH, BooleanProperty.create("north"), Direction.EAST, BooleanProperty.create("east"),
            Direction.SOUTH, BooleanProperty.create("south"), Direction.WEST, BooleanProperty.create("west"));
    private static final int APPEARANCE_UPDATE = UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE;
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    public static final EnumProperty<Cover> COVER = EnumProperty.create("cover", Cover.class);
    public static final EnumProperty<Lamp> X_LAMP = EnumProperty.create("x_lamp", Lamp.class);
    public static final EnumProperty<Lamp> Z_LAMP = EnumProperty.create("z_lamp", Lamp.class);

    public FreightCageCatcherBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any().setValue(OPEN, false).setValue(COVER, Cover.HAY)
                .setValue(X_LAMP, Lamp.UNSET).setValue(Z_LAMP, Lamp.UNSET);
        for (var property : CONNECTIONS.values()) state = state.setValue(property, false);
        registerDefaultState(state);
    }

    @Override protected MapCodec<FreightCageCatcherBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN, COVER, X_LAMP, Z_LAMP);
        CONNECTIONS.values().forEach(builder::add);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connect(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        var property = CONNECTIONS.get(side);
        return property == null ? state : state.setValue(property, neighbor.is(this));
    }

    private BlockState connect(BlockState state, Level level, BlockPos pos) {
        for (var side : CONNECTIONS.entrySet()) {
            BlockPos neighbor = pos.relative(side.getKey());
            if (level.hasChunkAt(neighbor)) state = state.setValue(side.getValue(), level.getBlockState(neighbor).is(this));
        }
        return state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return transform(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return transform(state, mirror::mirror);
    }

    private static BlockState transform(BlockState state, Function<Direction, Direction> convert) {
        BlockState result = state;
        for (var side : CONNECTIONS.entrySet()) {
            result = result.setValue(CONNECTIONS.get(convert.apply(side.getKey())), state.getValue(side.getValue()));
        }
        Direction x = convert.apply(Direction.EAST);
        Direction z = convert.apply(Direction.SOUTH);
        return result.setValue(lampProperty(x), state.getValue(X_LAMP).along(x))
                .setValue(lampProperty(z), state.getValue(Z_LAMP).along(z));
    }

    private static EnumProperty<Lamp> lampProperty(Direction direction) {
        return direction.getAxis() == Direction.Axis.X ? X_LAMP : Z_LAMP;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (hit.getDirection() != Direction.UP) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        Cover cover = Cover.forItem(stack);
        if (cover == null || cover == state.getValue(COVER)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.mayInteract(player, pos) && player.getAbilities().mayBuild
                && level.setBlock(pos, state.setValue(COVER, cover), APPEARANCE_UPDATE)) stack.consume(1, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moved) {
        if (!previous.is(this) && level instanceof ServerLevel server) roofChanged(server, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!next.is(this) && level instanceof ServerLevel server) {
            var box = cageBelow(server, pos);
            if (box != null) {
                BlockPos controller = controller(box);
                if (controller.equals(pos)) {
                    // No controller remains to close an already opened roof.
                    for (BlockPos cell : roofCells(box)) roofChanged(server, cell);
                } else {
                    roofChanged(server, controller);
                }
            }
        }
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos source,
                                   boolean moved) {
        if (level instanceof ServerLevel server) roofChanged(server, pos);
    }

    static void roofChanged(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos) || !(level.getBlockState(pos).getBlock() instanceof FreightCageCatcherBlock catcher)) return;
        level.scheduleTick(pos, catcher, 1);
        var box = cageBelow(level, pos);
        if (box == null) return;
        BlockPos controller = controller(box);
        if (!controller.equals(pos) && level.hasChunkAt(controller) && level.getBlockState(controller).is(catcher)) {
            level.scheduleTick(controller, catcher, 1);
        }
    }

    static void refreshSavedLamps(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        var sections = chunk.getSections();
        var chunkPos = chunk.getPos();
        for (int section = 0; section < sections.length; section++) {
            var data = sections[section];
            if (!data.maybeHas(FreightCageCatcherBlock::oldLampState)) continue;
            int bottom = chunk.getSectionYFromSectionIndex(section) << 4;
            var positions = new java.util.ArrayList<BlockPos>();
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        if (oldLampState(data.getBlockState(x, y, z))) {
                            positions.add(new BlockPos(chunkPos.getBlockX(x), bottom + y, chunkPos.getBlockZ(z)));
                        }
                    }
                }
            }
            var server = level.getServer();
            server.tell(new TickTask(server.getTickCount(), () -> positions.forEach(pos -> roofChanged(level, pos))));
        }
    }

    private static boolean oldLampState(BlockState state) {
        return state.getBlock() instanceof FreightCageCatcherBlock && state.getValue(X_LAMP) == Lamp.UNSET;
    }

    @Nullable
    static FreightCageLayout cageBelow(ServerLevel level, BlockPos pos) {
        var member = FreightCageLayout.cageAt(level, pos.below());
        if (member == null || Sable.HELPER.getContaining(level, pos) != Sable.HELPER.getContaining(level, pos.below())) return null;
        var box = member.layout();
        return pos.getY() == box.anchor().getY() + box.height() ? box : null;
    }

    private static BlockPos controller(FreightCageLayout box) {
        return box.anchor().above(box.height());
    }

    static Iterable<BlockPos> roofCells(FreightCageLayout box) {
        return BlockPos.betweenClosed(controller(box), box.at(box.width() - 1, box.height(), box.width() - 1));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        var box = cageBelow(level, pos);
        BlockState updated = connect(state, level, pos);
        if (box == null) {
            updated = updated.setValue(X_LAMP, Lamp.CENTER).setValue(Z_LAMP, Lamp.CENTER);
        } else {
            BlockPos far = box.at(box.width() - 1, box.height(), box.width() - 1);
            updated = updated.setValue(X_LAMP, Lamp.at(pos.getX() - Math.min(box.anchor().getX(), far.getX()), box.width()))
                    .setValue(Z_LAMP, Lamp.at(pos.getZ() - Math.min(box.anchor().getZ(), far.getZ()), box.width()));
        }
        if (updated != state) level.setBlock(pos, updated, APPEARANCE_UPDATE);
        if (box == null) {
            setOpen(level, pos, false);
            return;
        }
        BlockPos controller = controller(box);
        if (!level.hasChunkAt(controller)) return;
        if (!level.getBlockState(controller).is(this)) {
            setOpen(level, pos, false);
            return;
        }
        if (!pos.equals(controller)) return;

        boolean powered = false;
        boolean complete = true;
        var body = Sable.HELPER.getContaining(level, pos);
        for (BlockPos cell : roofCells(box)) {
            if (!level.hasChunkAt(cell)) return;
            if (!level.getBlockState(cell).is(this) || Sable.HELPER.getContaining(level, cell) != body) {
                complete = false;
                break;
            }
            powered |= level.hasNeighborSignal(cell);
        }
        boolean open = complete && powered && box.complete(level);
        for (BlockPos cell : roofCells(box)) {
            if (box.equals(cageBelow(level, cell))) setOpen(level, cell, open);
        }
        if (open && !state.getValue(OPEN)) {
            var root = box.root(level);
            if (root != null && FreightCageAnimals.captureFromRoof(level, root)) {
                var bounds = box.bounds();
                var center = bounds.getCenter();
                var local = new Vec3(center.x, bounds.maxY + 1.05, center.z);
                var point = body == null ? local : body.logicalPose().transformPosition(local);
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, point.x, point.y, point.z, 5,
                        0.18, 0.06, 0.18, 0.012);
                level.playSound(null, point.x, point.y, point.z, SoundEvents.GENERIC_SMALL_FALL,
                        SoundSource.BLOCKS, 0.8f, 0.9f);
            }
        }
    }

    private void setOpen(ServerLevel level, BlockPos pos, boolean open) {
        if (!level.hasChunkAt(pos)) return;
        BlockState state = level.getBlockState(pos);
        if (state.is(this) && state.getValue(OPEN) != open) {
            level.setBlock(pos, state.setValue(OPEN, open), APPEARANCE_UPDATE);
        }
    }

    public enum Cover implements StringRepresentable {
        HAY, MOSS, SAND, SNOW;

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

        @Nullable
        private static Cover forItem(ItemStack stack) {
            if (stack.is(Items.HAY_BLOCK)) return HAY;
            if (stack.is(Items.MOSS_BLOCK)) return MOSS;
            if (stack.is(Items.SAND)) return SAND;
            if (stack.is(Items.SNOW_BLOCK)) return SNOW;
            return null;
        }
    }

    public enum Lamp implements StringRepresentable {
        UNSET, NONE, CENTER, LOW, HIGH;

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

        private static Lamp at(int index, int width) {
            int doubledOffset = 2 * index - (width - 1);
            return switch (doubledOffset) {
                case -1 -> LOW;
                case 0 -> CENTER;
                case 1 -> HIGH;
                default -> NONE;
            };
        }

        private Lamp along(Direction direction) {
            if (direction.getAxisDirection() == Direction.AxisDirection.POSITIVE) return this;
            return switch (this) {
                case LOW -> HIGH;
                case HIGH -> LOW;
                default -> this;
            };
        }
    }
}
