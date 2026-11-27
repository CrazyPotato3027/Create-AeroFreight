// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationData;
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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Dedicated route station core. Shares the player station's physical platforms and delivery entry points. */
public final class RouteDispatchStationBlock extends Block {
    private static final VoxelShape BASE = box(0, 0, 0, 16, 4, 16);
    private static final VoxelShape CABINET = Shapes.or(BASE, box(2, 4, 2, 14, 14, 14), box(1, 14, 1, 15, 16, 15));
    private static final VoxelShape NORTH = Shapes.or(CABINET, box(3, 5, 1, 13, 13, 2), box(4, 6, 14, 12, 12, 15));
    private static final VoxelShape SOUTH = Shapes.or(CABINET, box(3, 5, 14, 13, 13, 15), box(4, 6, 1, 12, 12, 2));
    private static final VoxelShape EAST = Shapes.or(CABINET, box(14, 5, 3, 15, 13, 13), box(1, 6, 4, 2, 12, 12));
    private static final VoxelShape WEST = Shapes.or(CABINET, box(1, 5, 3, 2, 13, 13), box(14, 6, 4, 15, 12, 12));
    private final boolean playerOwned;

    public RouteDispatchStationBlock(Properties properties, boolean playerOwned) {
        super(properties);
        this.playerOwned = playerOwned;
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    public static boolean isPlayerStation(BlockState state) {
        return state.is(GeneratedMod.PLAYER_DISPATCH_STATION.get()) || isDedicatedLineStation(state);
    }

    public static boolean isPlayerOwnedStation(BlockState state) {
        return state.is(GeneratedMod.PLAYER_DISPATCH_STATION.get()) || isPlayerDedicatedLineStation(state);
    }

    public static boolean isDedicatedLineStation(BlockState state) {
        return state.getBlock() instanceof RouteDispatchStationBlock;
    }

    public static boolean isPlayerDedicatedLineStation(BlockState state) {
        return state.getBlock() instanceof RouteDispatchStationBlock core && core.playerOwned;
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        Player player = context.getPlayer();
        if (playerOwned && player instanceof ServerPlayer owner
                && !PlayerStationData.canRegisterStation(owner.serverLevel().getServer(), owner.getUUID())) {
            owner.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "message.create_aerofreight.player_station_limit_reached"), false);
            return null;
        }
        if (player != null) {
            BlockPos pos = context.getClickedPos();
            var feet = dev.ryanhcode.sable.Sable.HELPER.getFeetPos(player, 0.0F);
            double dx = feet.x - (pos.getX() + 0.5D);
            double dz = feet.z - (pos.getZ() + 0.5D);
            // Standing directly over the placement position leaves no clear horizontal side.
            if (Math.max(Math.abs(dx), Math.abs(dz)) > 0.5D) {
                facing = Direction.getNearest(dx, 0.0D, dz);
            }
        }
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(BlockStateProperties.HORIZONTAL_FACING)) {
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
            default -> CABINET;
        };
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level instanceof ServerLevel server && placer instanceof ServerPlayer owner
                && !PlayerDispatchStationBlock.isOnPhysicalStructure(server, pos)) {
            var stations = PlayerStationData.get(server);
            if (playerOwned) {
                stations.registerPlayerRouteStation(server, pos, owner.getUUID());
                if (stations.isOwner(pos, owner.getUUID())) {
                    cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightAdvancements.trigger(owner,
                            cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightAdvancements.Action.REGISTER_STATION);
                }
            } else {
                stations.registerRouteStation(server, pos);
                cn.blockforge.generated.createareofreight.bootstrap.StationServices.registrations()
                        .queueRouteStation(server, pos);
            }
        }
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        super.onRemove(state, level, pos, replacement, moving);
        if (!moving && !replacement.is(this) && level instanceof ServerLevel server)
            PlayerStationData.get(server).removeStation(server, pos);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer visitor) {
            if (PlayerDispatchStationBlock.isOnPhysicalStructure(server, pos)) {
                PlayerDispatchStationBlock.denyPhysicalStructure(player);
                return InteractionResult.CONSUME;
            }
            if (PlayerStationData.get(server).routeStationId(pos) == null) {
                if (!playerOwned) {
                    cn.blockforge.generated.createareofreight.bootstrap.StationServices.registrations()
                            .queueRouteStation(server, pos);
                }
                visitor.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        "message.create_aerofreight.route.station_pending"), true);
                return InteractionResult.CONSUME;
            }
            boolean rear = hit.getDirection() == state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite();
            if (rear && playerOwned) {
                if (!PlayerStationData.get(server).isOwner(pos, player.getUUID()) && !visitor.hasPermissions(2)) {
                    visitor.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                            "message.create_aerofreight.player_station_owner_only"), false);
                    return InteractionResult.CONSUME;
                }
                PlayerDispatchStationBlock.openPlatformMenu(visitor, pos);
            } else {
                RouteDispatchStationMenu.open(visitor, pos, false, rear);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
