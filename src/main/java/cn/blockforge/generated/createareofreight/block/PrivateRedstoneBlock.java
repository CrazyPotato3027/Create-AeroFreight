// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.item.PrivateControllerItem;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone.Device;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.AllShapes;
import dev.simulated_team.simulated.index.SimBlockShapes;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Locale;
import java.util.List;

public final class PrivateRedstoneBlock extends BaseEntityBlock implements IWrenchable {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final BooleanProperty RECEIVER = BooleanProperty.create("receiver");
    private static final MapCodec<PrivateRedstoneBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            com.mojang.serialization.Codec.STRING.xmap(id -> Device.valueOf(id.toUpperCase(Locale.ROOT)),
                    device -> device.name().toLowerCase(Locale.ROOT)).fieldOf("device").forGetter(PrivateRedstoneBlock::device),
            propertiesCodec()).apply(instance, PrivateRedstoneBlock::new));
    private final Device device;

    public PrivateRedstoneBlock(Device device, Properties properties) {
        super(properties);
        this.device = device;
        registerDefaultState(stateDefinition.any().setValue(FACING, device == Device.TYPEWRITER ? Direction.NORTH : Direction.UP)
                .setValue(POWERED, false).setValue(RECEIVER, false));
    }

    public Device device() { return device; }

    public static int modelYRotation(Direction facing) {
        return switch (facing) { case EAST -> 90; case SOUTH -> 180; case WEST -> 270; default -> 0; };
    }

    public Quaternionf modelRotation(BlockState state) {
        Direction facing = state.getValue(FACING);
        int yaw = modelYRotation(facing);
        int pitch = 0;
        if (device != Device.TYPEWRITER) {
            if (facing == Direction.DOWN) pitch = 180;
            if (facing.getAxis().isHorizontal()) {
                pitch = device == Device.TERMINAL ? 270 : 90;
                if (device == Device.TERMINAL) yaw = (yaw + 180) % 360;
            }
        }
        return new Quaternionf().rotationY((float) Math.toRadians(-yaw)).rotateX((float) Math.toRadians(-pitch));
    }

    public Vec3 frequencyCenter(BlockState state, int index) {
        if (device == Device.TERMINAL) {
            boolean wall = state.getValue(FACING).getAxis().isHorizontal();
            double first = wall ? 5.5 : 10.5;
            return new Vec3(.5, 3.27 / 16, (index == 0 ? first : 16 - first) / 16);
        }
        return new Vec3(13.0 / 16, 3.02 / 16, (index == 0 ? 13.0 : 3.0) / 16);
    }

    @Override protected MapCodec<PrivateRedstoneBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, RECEIVER);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, device == Device.TYPEWRITER
                ? context.getHorizontalDirection().getOpposite() : context.getClickedFace());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return device == Device.TYPEWRITER
                || !level.getBlockState(pos.relative(state.getValue(FACING).getOpposite())).canBeReplaced();
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (device == Device.TYPEWRITER) return box(0.5, 0, 0.5, 15.5, 8, 15.5);
        if (device == Device.TERMINAL) return AllShapes.REDSTONE_BRIDGE.get(state.getValue(FACING));
        return SimBlockShapes.MODULATING_DIRECTIONAL_LINK.get(state.getValue(FACING));
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PrivateRedstoneEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, PrivateRedstone.ENTITY.get(),
                (world, pos, current, device) -> device.tick());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player && level.getBlockEntity(pos) instanceof PrivateRedstoneEntity entity) {
            entity.setOwner(player);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        if (level.isClientSide) return;
        if (device != Device.TYPEWRITER && from.equals(pos.relative(state.getValue(FACING).getOpposite()))
                && !canSurvive(state, level, pos)) {
            level.destroyBlock(pos, true);
            return;
        }
        if (device == Device.TERMINAL && !state.getValue(RECEIVER)
                && level.getBlockEntity(pos) instanceof PrivateRedstoneEntity entity) entity.refresh();
    }

    @Override public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction side) {
        return device != Device.TYPEWRITER;
    }

    @Override protected boolean isSignalSource(BlockState state) {
        return device != Device.TYPEWRITER && (device != Device.TERMINAL || state.getValue(RECEIVER));
    }

    @Override protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return isSignalSource(state) && level.getBlockEntity(pos) instanceof PrivateRedstoneEntity entity ? entity.output() : 0;
    }

    @Override protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return direction == state.getValue(FACING) ? getSignal(state, level, pos, direction) : 0;
    }

    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return device == Device.TYPEWRITER; }

    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PrivateRedstoneEntity entity && entity.inUse() ? 15 : 0;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                             InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof PrivateRedstoneEntity entity)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (stack.getItem() instanceof PrivateControllerItem && player.isShiftKeyDown() && device != Device.TYPEWRITER) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (device == Device.TERMINAL && player.isShiftKeyDown()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        int slot = device == Device.TYPEWRITER ? -1 : frequencySlot(state, pos, hit);
        if (slot < 0 && !(device == Device.TYPEWRITER && stack.is(PrivateRedstone.CONTROLLER.get()))) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (player instanceof ServerPlayer server && authorized(server, entity) && slot >= 0) entity.setFrequency(slot, stack);
        if (level.isClientSide && slot < 0) PrivateControllerItem.copyToTypewriter(pos, hand);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof PrivateRedstoneEntity entity)) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        if (!authorized(server, entity)) return InteractionResult.CONSUME;
        if (device == Device.TERMINAL && player.isShiftKeyDown()) {
            toggle(level, pos, state);
            entity.refresh();
            return InteractionResult.CONSUME;
        }
        int slot = device == Device.TYPEWRITER ? -1 : frequencySlot(state, pos, hit);
        if (slot >= 0) entity.setFrequency(slot, ItemStack.EMPTY);
        else if (device == Device.MODULATING || device == Device.TYPEWRITER && player.isShiftKeyDown()) {
            PrivateRedstoneMenu.openBlock(server, entity);
        } else if (device == Device.TYPEWRITER) entity.toggleUse(server);
        else return InteractionResult.PASS;
        return InteractionResult.CONSUME;
    }

    @Override public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof PrivateRedstoneEntity entity)
                || context.getPlayer() == null) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player && authorized(player, entity)) {
            if (device == Device.TERMINAL) {
                toggle(context.getLevel(), context.getClickedPos(), state);
                entity.refresh();
            }
            else if (device == Device.TYPEWRITER) context.getLevel().setBlockAndUpdate(context.getClickedPos(), rotate(state, Rotation.CLOCKWISE_90));
            else {
                BlockState rotated = state.setValue(FACING, context.getClickedFace());
                if (canSurvive(rotated, context.getLevel(), context.getClickedPos())) {
                    context.getLevel().setBlockAndUpdate(context.getClickedPos(), rotated);
                }
            }
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder loot) {
        List<ItemStack> drops = super.getDrops(state, loot);
        if (device == Device.TYPEWRITER && loot.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof PrivateRedstoneEntity writer) {
            for (ItemStack drop : drops) {
                if (drop.is(asItem())) retainTypewriterSettings(writer, drop);
            }
        }
        return drops;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        ItemStack stack = super.getCloneItemStack(level, pos, state);
        if (device == Device.TYPEWRITER && level.getBlockEntity(pos) instanceof PrivateRedstoneEntity writer) {
            retainTypewriterSettings(writer, stack);
        }
        return stack;
    }

    private static void retainTypewriterSettings(PrivateRedstoneEntity writer, ItemStack stack) {
        var tag = writer.saveCustomOnly(writer.getLevel().registryAccess());
        tag.remove("Owner");
        tag.remove("OwnerName");
        if (tag.contains("Bindings")) BlockItem.setBlockEntityData(stack, writer.getType(), tag);
    }

    private static void toggle(Level level, BlockPos pos, BlockState state) {
        level.setBlockAndUpdate(pos, state.cycle(RECEIVER).setValue(POWERED, false));
    }

    private static boolean authorized(ServerPlayer player, PrivateRedstoneEntity entity) {
        if (entity.owns(player)) return true;
        player.displayClientMessage(Component.translatable("message.create_aerofreight.private_redstone.owner_only"), true);
        return false;
    }

    public static int frequencySlot(BlockState state, BlockPos pos, BlockHitResult hit) {
        var block = (PrivateRedstoneBlock) state.getBlock();
        if (block.device == Device.TYPEWRITER || hit.getDirection() != state.getValue(FACING)) return -1;
        Vec3 point = hit.getLocation().subtract(Vec3.atCenterOf(pos));
        var local = block.modelRotation(state).invert().transform(new Vector3f((float) point.x, (float) point.y, (float) point.z));
        for (int index = 0; index < 2; index++) {
            Vec3 center = block.frequencyCenter(state, index);
            if (Math.abs(local.x + .5 - center.x) <= 2.25 / 16
                    && Math.abs(local.z + .5 - center.z) <= 2.25 / 16) return index;
        }
        return -1;
    }
}
