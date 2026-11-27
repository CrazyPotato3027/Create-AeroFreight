// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import com.mojang.serialization.MapCodec;
import dev.ryanhcode.sable.Sable;
import dev.simulated_team.simulated.index.SimBlockMovementChecks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.List;
import java.util.Locale;

public final class FreightCageBlock extends BaseEntityBlock {
    public static final MapCodec<FreightCageBlock> CODEC = simpleCodec(FreightCageBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Section> SECTION = EnumProperty.create("section", Section.class);
    public static final EnumProperty<Layer> LAYER = EnumProperty.create("layer", Layer.class);
    public static final BooleanProperty DOOR = BooleanProperty.create("door");

    public FreightCageBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SECTION, Section.INTERIOR)
                .setValue(LAYER, Layer.SINGLE).setValue(DOOR, true));
    }

    public static void registerHooks(IEventBus modBus, IEventBus gameBus) {
        FreightCageSounds.register(gameBus);
        gameBus.addListener(FreightCageCatcherBlock::refreshSavedLamps);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() ->
                SimBlockMovementChecks.registerAdditionalBlocks((state, level, pos, visited) ->
                        state.getBlock() instanceof FreightCageBlock ? FreightCageLayout.additionalBlocks(level, pos, visited) : List.of())));
        gameBus.addListener((BlockEvent.BreakEvent event) -> {
            if (!(event.getLevel() instanceof ServerLevel level) || !(event.getState().getBlock() instanceof FreightCageBlock)) return;
            var member = FreightCageLayout.cageAt(level, event.getPos());
            if (member == null) return;
            var box = member.layout();
            var root = box.root(level);
            if (root == null || root.occupied()) {
                tell(event.getPlayer(), root == null ? "not_ready" : "release_first");
                event.setCanceled(true);
            }
        });
    }

    static void tell(Player player, String message) {
        player.displayClientMessage(Component.translatable("message.create_aerofreight.freight_cage." + message), true);
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new FreightCageBlockEntity(pos, state); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SECTION, LAYER, DOOR);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level instanceof ServerLevel server) server.scheduleTick(pos, this, 1);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        FreightCageLayout.assembleAround(level, pos);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        // Mirrored worldgen only mirrors the outside direction. Live cages are translated or rotated by Sable.
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    static BlockState memberState(BlockState state, FreightCageLayout box, int x, int y, int z) {
        int last = box.width() - 1;
        boolean single = box.width() == 1 && box.height() == 1;
        Section section = single ? Section.INTERIOR : box.width() == 1 ? Section.NARROW
                : Section.of(x == 0, x == last, z == 0, z == last);
        Layer layer = single ? Layer.SINGLE : box.height() == 1 ? Layer.CAP
                : y == 0 ? Layer.BOTTOM : y == box.height()-1 ? Layer.TOP : Layer.MIDDLE;
        return state.setValue(SECTION, section).setValue(LAYER, layer).setValue(FACING, box.front())
                .setValue(DOOR, y == 0 && z == 0 && x == box.width()/2);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(GeneratedMod.FREIGHT_CAGE_ITEM.get()) || stack.is(GeneratedMod.FREIGHT_CAGE_CATCHER_ITEM.get())) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.isEmpty() && hand == InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel server && hand == InteractionHand.MAIN_HAND
                && interact(server, pos, player, hit, false)) return ItemInteractionResult.CONSUME;
        return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && interact(server, pos, player, hit, true)) return InteractionResult.CONSUME;
        return InteractionResult.SUCCESS;
    }

    static boolean interact(ServerLevel level, BlockPos pos, Player player, BlockHitResult hit, boolean emptyHand) {
        var member = FreightCageLayout.cageAt(level, pos);
        if (member == null) return false;
        var layout = member.layout();
        var root = layout.root(level);
        if (root == null || !layout.complete(level)) {
            var bounds = layout.bounds();
            if (level.hasChunksAt(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ),
                    BlockPos.containing(bounds.maxX-1, bounds.maxY-1, bounds.maxZ-1))) {
                layout.rebuildAfterRemoval(level, null);
            }
            tell(player, "not_ready");
            return true;
        }
        if (!root.occupied()) return FreightCageAnimals.capture(level, player, root, pos);
        Direction face = layout.front();
        if (!emptyHand || hit.getDirection() != face
                || pos.get(face.getAxis()) != layout.anchor().get(face.getAxis())) return false;
        if (!FreightCageAnimals.release(level, root)) tell(player, "no_release_space");
        return true;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!moved && !state.is(next.getBlock()) && level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof FreightCageBlockEntity cage) {
            if (cage.occupied() && !FreightCageAnimals.release(server, cage)) recoverAsItem(server, pos, cage);
            cage.layout().rebuildAfterRemoval(server, pos);
        }
        super.onRemove(state, level, pos, next, moved);
    }

    private static void recoverAsItem(ServerLevel server, BlockPos pos, FreightCageBlockEntity cage) {
        var item = new ItemStack(GeneratedMod.FREIGHT_CAGE_ITEM.get());
        var tag = new CompoundTag();
        tag.put("Captive", cage.captive().copy());
        BlockItem.setBlockEntityData(item, GeneratedMod.FREIGHT_CAGE_BE.get(), tag);
        var body = Sable.HELPER.getContaining(server, pos);
        Vec3 local = Vec3.atCenterOf(pos);
        Vec3 point = body == null ? local : body.logicalPose().transformPosition(local);
        var drop = new ItemEntity(server, point.x, point.y, point.z, item);
        drop.setDefaultPickUpDelay();
        if (server.addFreshEntity(drop)) cage.setCaptive(new CompoundTag());
    }

    public enum Layer implements StringRepresentable {
        SINGLE, CAP, BOTTOM, MIDDLE, TOP;

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public enum Section implements StringRepresentable {
        INTERIOR, FRONT, BACK, LEFT, RIGHT, FRONT_LEFT, FRONT_RIGHT, BACK_LEFT, BACK_RIGHT, NARROW;
        static Section of(boolean left, boolean right, boolean front, boolean back) {
            if (front) return left ? FRONT_LEFT : right ? FRONT_RIGHT : FRONT;
            if (back) return left ? BACK_LEFT : right ? BACK_RIGHT : BACK;
            return left ? LEFT : right ? RIGHT : INTERIOR;
        }
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }
}
