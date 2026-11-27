// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.CargoPlacementConfig;

import cn.blockforge.generated.createareofreight.infrastructure.network.StationDeliveryOrder;

import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightAdvancements;

import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.modifier.ModifierOrderSnapshot;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.api.event.CargoDeletionReason;
import cn.blockforge.generated.createareofreight.api.event.CargoGenerationReason;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightLifecycleEvents;
import dev.ryanhcode.sable.Sable;
import cn.blockforge.generated.createareofreight.application.order.OrderEconomyService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;

/** 玩家可管理的配送站核心。正面管理订单，背面管理货运平台。 */
public final class PlayerDispatchStationBlock extends Block {
    public PlayerDispatchStationBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context.getLevel() instanceof ServerLevel serverLevel && context.getPlayer() != null
                && !PlayerStationData.canRegisterStation(serverLevel.getServer(), context.getPlayer().getUUID())) {
            context.getPlayer().displayClientMessage(
                    Component.translatable("message.create_aerofreight.player_station_limit_reached"), false);
            return null;
        }
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        if (isOnPhysicalStructure(serverLevel, pos)) {
            denyPhysicalStructure(player);
            return InteractionResult.CONSUME;
        }
        PlayerStationData data = PlayerStationData.get(serverLevel);
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (hit.getDirection() == facing) {
            openMenu(serverPlayer, pos, PlayerDispatchStationMenu.MODE_ORDERS);
            return InteractionResult.SUCCESS;
        }
        if (hit.getDirection() == facing.getOpposite()) {
            if (!canManagePlatform(data, pos, serverPlayer)) {
                player.displayClientMessage(Component.translatable("message.create_aerofreight.player_station_owner_only"), false);
                return InteractionResult.CONSUME;
            }
            openPlatformMenu(serverPlayer, pos);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer,
                            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel serverLevel && placer instanceof ServerPlayer player) {
            PlayerStationData data = PlayerStationData.get(serverLevel);
            data.registerStation(serverLevel, pos, player.getUUID());
            if (data.isOwner(pos, player.getUUID())) {
                FreightAdvancements.trigger(player, FreightAdvancements.Action.REGISTER_STATION);
            }
        }
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        if (level instanceof ServerLevel serverLevel) {
            PlayerStationData.get(serverLevel).removeStation(serverLevel, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean isMoving) {
        super.onRemove(state, level, pos, replacement, isMoving);
        if (!isMoving && !state.is(replacement.getBlock()) && level instanceof ServerLevel serverLevel)
            PlayerStationData.get(serverLevel).removeStation(serverLevel, pos);
    }

    public static void openMenu(ServerPlayer player, BlockPos pos, int mode) {
        openMenu(player, pos, mode, false);
    }

    public static void openMenu(ServerPlayer player, BlockPos pos, int mode, boolean remoteAccess) {
        if (!(player.level() instanceof ServerLevel level) || isOnPhysicalStructure(level, pos)) {
            if (player.level() instanceof ServerLevel level && isOnPhysicalStructure(level, pos)) denyPhysicalStructure(player);
            return;
        }
        PlayerStationData data = PlayerStationData.get(level);
        if (data.routeStationId(pos) != null) {
            if (mode == PlayerDispatchStationMenu.MODE_ORDERS) {
                RouteDispatchStationMenu.open(player, pos, remoteAccess);
                return;
            }
            if (mode != PlayerDispatchStationMenu.MODE_SUBMISSIONS) return;
        }
        if (data.stationAt(pos) == null || (mode != PlayerDispatchStationMenu.MODE_ORDERS
                && !data.isOwner(pos, player.getUUID()))) return;
        boolean refresh = player.containerMenu instanceof PlayerDispatchStationMenu current && pos.equals(current.stationPos());
        var provider = new net.minecraft.world.MenuProvider() {
            @Override public boolean shouldTriggerClientSideContainerClosingOnOpen() { return !refresh; }

            @Override public Component getDisplayName() {
                return Component.translatable("screen.create_aerofreight.player_orders_title");
            }

            @Override public PlayerDispatchStationMenu createMenu(int containerId, net.minecraft.world.entity.player.Inventory inventory,
                                                                 Player menuPlayer) {
                return PlayerDispatchStationMenu.server(containerId, inventory, level, pos, mode, remoteAccess);
            }

            @Override public void writeClientSideData(net.minecraft.world.inventory.AbstractContainerMenu menu,
                                                      net.minecraft.network.RegistryFriendlyByteBuf buffer) {
                ((PlayerDispatchStationMenu) menu).writeExtraData(buffer);
            }
        };
        var opened = player.openMenu(provider);
        if (mode == PlayerDispatchStationMenu.MODE_ORDERS && opened.isPresent()) {
            FreightAdvancements.trigger(player, FreightAdvancements.Action.BROWSE_STATION);
        }
    }

    public static void openPlatformMenu(ServerPlayer player, BlockPos pos) {
        if (!(player.level() instanceof ServerLevel level)
                || isOnPhysicalStructure(level, pos)
                || !canManagePlatform(PlayerStationData.get(level), pos, player)) {
            if (player.level() instanceof ServerLevel level && isOnPhysicalStructure(level, pos)) denyPhysicalStructure(player);
            return;
        }
        var provider = new net.minecraft.world.SimpleMenuProvider(
                (containerId, inventory, menuPlayer) -> PlayerPlatformMenu.server(containerId, inventory, level, pos),
                Component.translatable("screen.create_aerofreight.player_platform_title"));
        player.openMenu(provider, buffer -> PlayerPlatformMenu.writeExtraData(buffer, level, pos, player));
    }

    private static boolean canManagePlatform(PlayerStationData data, BlockPos pos, ServerPlayer player) {
        return data.isOwner(pos, player.getUUID()) || player.hasPermissions(2);
    }

    /** 站点核心位于 Sable 物理子世界时，整个站点暂停订单功能。 */
    public static boolean isOnPhysicalStructure(Level level, BlockPos pos) {
        return level instanceof ServerLevel serverLevel && isOnPhysicalStructure(serverLevel, pos);
    }

    public static boolean isOnPhysicalStructure(ServerLevel level, BlockPos pos) {
        return Sable.HELPER.getContaining(level, pos) != null;
    }

    public static void denyPhysicalStructure(Player player) {
        player.displayClientMessage(Component.translatable("message.create_aerofreight.station_on_physical_structure")
                .withStyle(ChatFormatting.YELLOW), false);
    }

    public static boolean acceptOrder(ServerPlayer player, BlockPos stationPos, int orderIndex) {
        ServerLevel level = (ServerLevel) player.level();
        PlayerStationData data = PlayerStationData.get(level);
        PlayerStationData.StationOrderView selected = data.orderAt(stationPos, orderIndex, level.getGameTime());
        return selected != null && acceptOrder(player, stationPos, selected.order(),
                () -> data.removeOrder(stationPos, selected.id()));
    }

    public static boolean acceptOrder(ServerPlayer player, BlockPos stationPos, StationWorldData.FreightOrder offer,
                                      java.util.function.BooleanSupplier consumeOffer) {
        ServerLevel level = (ServerLevel) player.level();
        if (isOnPhysicalStructure(level, stationPos)) {
            denyPhysicalStructure(player);
            return false;
        }
        PlayerStationData data = PlayerStationData.get(level);
        if (data.stationAt(stationPos) == null) return false;
        List<ActiveFreightOrder> playerOrders = DispatchStationBlock.activeOrders(level, player);
        if (playerOrders.size() >= StationWorldData.maxActiveOrders()) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.order_capacity",
                    StationWorldData.maxActiveOrders()), false);
            return false;
        }
        if ((offer.animalOrder() || offer.routePath() != null)
                && DispatchStationBlock.alreadyCarryingOrderNumber(player, playerOrders, offer.id())) return false;
        var selected = new PlayerStationData.StationOrderView(offer);
        if (!selected.order().friendOrder() && data.stationAt(selected.order().destination()) == null
                && !DispatchStationBlock.canAcceptWildDestination(player, level, selected.order().destination())) return false;
        if (!data.isOrderDestinationAvailable(level, selected.order())) {
            consumeOffer.getAsBoolean();
            player.displayClientMessage(Component.translatable(
                    "message.create_aerofreight.destination_receiving_platform_unavailable")
                    .withStyle(ChatFormatting.RED), false);
            return false;
        }
        if (selected.order().animalOrder()) {
            if (selected.order().animalRequirement() == null) return false;
            try (var payment = OrderEconomyService.beginAcceptance(player, stationPos, selected.order())) {
                if (payment == null || !consumeOffer.getAsBoolean()) return false;
                DispatchStationBlock.acceptAnimalOrder(player, level, playerOrders, stationPos, selected.order(), payment);
                return true;
            }
        }
        ModifierOrderSnapshot modifierSnapshot = ModifierOrderSnapshot.decode(selected.order().modifierData());
        boolean modifierOrder = selected.order().modifierOrder();
        if (!modifierOrder) {
            var order = selected.order();
            String cargoFile = CargoPlacementConfig.normalFile(order.cargoTemplate(), order.width(), order.height(), order.length());
            if (!CargoPlacementConfig.atStation(level, stationPos).test(cargoFile)) {
                consumeOffer.getAsBoolean();
                DispatchStationBlock.showCargoStationMismatch(player, cargoFile);
                return false;
            }
        }
        boolean validTemplate = modifierOrder
                ? CargoAssembly.hasValidModifierTemplate(level, modifierSnapshot)
                : CargoAssembly.hasValidTemplate(level, selected.order().width(), selected.order().height(),
                selected.order().length(), selected.order().cargoTemplate());
        if (!validTemplate) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_template_invalid")
                    .withStyle(ChatFormatting.RED), false);
            return false;
        }
        int assignedPlatform = selected.order().assignedPlatformNumber();
        if (!data.hasPlatformForCargo(stationPos, assignedPlatform, selected.order().width(), selected.order().length())) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_platform_too_small",
                    selected.order().width(), selected.order().length()), false);
            return false;
        }
        PlayerStationData.GenerationPlacement placement = modifierOrder
                ? data.generationPlacementModifier(level, stationPos, assignedPlatform, modifierSnapshot)
                : data.generationPlacement(level, stationPos, assignedPlatform,
                selected.order().width(), selected.order().height(), selected.order().length(),
                selected.order().cargoTemplate());
        if (placement == null) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.player_station_platform_busy"), false);
            return false;
        }
        if (assignedPlatform > 0 && placement.platformNumber() != assignedPlatform) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.player_station_platform_redirected",
                    placement.platformNumber(), data.platformNameComponent(stationPos, placement.platformNumber())), false);
        }
        // generationPlacement 已返回平台中心对应的货物原点，不能再额外上移一格。
        BlockPos cargoOrigin = placement.cargoOrigin();
        if (!DispatchStationBlock.isCargoPhysicalSpaceClear(level, cargoOrigin,
                selected.order().width(), selected.order().height(), selected.order().length())) {
            player.displayClientMessage(Component.translatable(
                    "message.create_aerofreight.cargo_physical_space_occupied")
                    .withStyle(ChatFormatting.RED), false);
            return false;
        }
        try (var payment = OrderEconomyService.beginAcceptance(player, stationPos, selected.order())) {
            if (payment == null) return false;
            var cargo = modifierOrder
                    ? CargoAssembly.placePreparedModifier(level, cargoOrigin, player, modifierSnapshot, selected.id())
                    : CargoAssembly.placePrepared(level, cargoOrigin, player, selected.order().width(), selected.order().height(),
                    selected.order().length(), GeneratedMod.cargoCore(selected.order().width(), selected.order().height(), selected.order().length()).defaultBlockState(),
                    GeneratedMod.CARGO_FRAME.get().defaultBlockState(), GeneratedMod.cargoShell(selected.order().width(), selected.order().height(), selected.order().length()).defaultBlockState(),
                    selected.id(), selected.order().cargoTemplate());
            if (cargo == null) {
                return false;
            }
            long acceptedAt = level.getGameTime();
            CargoAssembly.tagOrderIdentity(cargo, selected.id(), player.getUUID(),
                    selected.order().cargoType(), acceptedAt);
            if (!consumeOffer.getAsBoolean()) {
                cn.blockforge.generated.createareofreight.application.cargo.PhysicalCargoService.INSTANCE.remove(level, cargo);
                return false;
            }
            ActiveFreightOrder activeOrder = ActiveFreightOrder.accept(selected.order(), stationPos, cargoOrigin,
                    cargo.getUniqueId().toString(), acceptedAt, level);
            playerOrders.add(activeOrder);
            DispatchStationBlock.saveActiveOrders(level, player, playerOrders);
            payment.commit();
            FreightLifecycleEvents.postCargoGenerated(level, cargo, player,
                    selected.order().width(), selected.order().height(), selected.order().length(),
                    CargoGenerationReason.ORDER_ACCEPTED);
            FreightLifecycleEvents.postOrderAccepted(level, player, activeOrder);
            // 目的地可能位于尚未生成的区块；订单坐标本身就是稳定的目标锚点，避免读取远端方块。
            BlockPos destination = selected.order().destination();
            player.displayClientMessage(Component.translatable("message.create_aerofreight.player_order_accepted",
                    cn.blockforge.generated.createareofreight.BuiltinFreightNames.orderTypeComponent(selected.order().orderType()),
                    selected.id(), cn.blockforge.generated.createareofreight.BuiltinFreightNames.cargoComponent(selected.order().cargoType()),
                    selected.order().width(), selected.order().height(), selected.order().length(),
                    destination.getX(), destination.getY(), destination.getZ(), selected.order().distanceBlocks()), false);
            return true;
        }
    }

    public record CargoMatch(ActiveFreightOrder order, ServerPlayer carrier) {}

    static List<StationDeliveryOrder> deliverySnapshot(
            ServerLevel level, BlockPos stationPos, java.util.UUID requester) {
        var result = new ArrayList<StationDeliveryOrder>();
        for (ServerPlayer carrier : level.getServer().getPlayerList().getPlayers()) {
            for (ActiveFreightOrder order : DispatchStationBlock.activeOrders(level, carrier)) {
                if (DispatchStationBlock.isDestination(level, order, stationPos)
                        && (!order.animalOrder() || requester.equals(carrier.getUUID()))) {
                    // 菜单只列出目标订单；货柜检测必须在点击交付时执行，支持远处发起交付。
                    result.add(StationDeliveryOrder.of(carrier.getUUID(), order));
                    if (result.size() == PlayerDispatchStationMenu.MAX_DELIVERY_ORDERS) return List.copyOf(result);
                }
            }
        }
        return List.copyOf(result);
    }

    public static CargoMatch findCargoMatch(ServerLevel level, BlockPos stationPos, String orderId,
                                             PlayerStationData data) {
        return findCargoMatch(level, stationPos, orderId, data, null);
    }

    private static CargoMatch findCargoMatch(ServerLevel level, BlockPos stationPos, String orderId,
            PlayerStationData data, StationDeliveryOrder expected) {
        var players = level.getServer().getPlayerList();
        ServerPlayer expectedCarrier = expected == null ? null : players.getPlayer(expected.carrier());
        if (expected != null && expectedCarrier == null) return null;
        for (ServerPlayer carrier : expectedCarrier == null ? players.getPlayers() : List.of(expectedCarrier)) {
            for (ActiveFreightOrder order : DispatchStationBlock.activeOrders(level, carrier)) {
                if ((expected == null ? order.id().equals(orderId) : expected.matches(order))
                        && !order.animalOrder()
                        && DispatchStationBlock.isDestination(level, order, stationPos)
                        && hasCargoForPlayerStation(level, stationPos, order, data)) {
                    return new CargoMatch(order, carrier);
                }
            }
        }
        return null;
    }

    private static boolean submitPlatformChunksLoaded(ServerLevel level, BlockPos stationPos, PlayerStationData data) {
        for (PlayerStationData.PlatformView platform : data.platformsAt(stationPos)) {
            if (platform.groupId() <= 0 || !platform.submit()) continue;
            for (BlockPos platformPos : platform.positions()) {
                if (!level.hasChunkAt(platformPos)) return false;
            }
        }
        return true;
    }

    public static boolean hasCargoForPlayerStation(ServerLevel level, BlockPos stationPos, ActiveFreightOrder order,
                                                    PlayerStationData data) {
        for (PlayerStationData.PlatformView platform : data.platformsAt(stationPos)) {
            if (platform.groupId() <= 0 || !platform.submit()) continue;
            for (BlockPos platformPos : platform.positions()) {
                if (!level.getBlockState(platformPos).is(GeneratedMod.FREIGHT_PLATFORM.get())) continue;
                if (DispatchStationBlock.hasCargoAtPlatform(level, platformPos, order)) return true;
            }
        }
        return false;
    }

    static boolean submitOrderFromMenu(ServerPlayer player, BlockPos stationPos,
            StationDeliveryOrder expected) {
        return submitOrderAtDestination(player, stationPos, expected.id(), expected);
    }

    /** 清单按钮可从任意位置调用；只要目标区块已加载，就检测目标登记平台并交付货柜。 */
    public static boolean submitOrderAtDestination(ServerPlayer requester, BlockPos stationPos, String orderId) {
        return submitOrderAtDestination(requester, stationPos, orderId, null);
    }

    private static boolean submitOrderAtDestination(ServerPlayer requester, BlockPos stationPos, String orderId,
            StationDeliveryOrder expected) {
        ServerLevel level = (ServerLevel) requester.level();
        PlayerStationData data = PlayerStationData.get(level);
        var active = DispatchStationBlock.activeOrders(level, requester);
        var animal = active.stream().filter(order -> order.animalOrder() && order.id().equals(orderId)
                && (expected == null || expected.carrier().equals(requester.getUUID()) && expected.matches(order))
                && DispatchStationBlock.isDestination(level, order, stationPos)).findFirst().orElse(null);
        if (animal != null) return DispatchStationBlock.deliverAnimalOrder(requester, level, active, animal, stationPos);
        BlockPos stationCore = DispatchStationBlock.stationCorePosition(level, stationPos);
        if (!level.hasChunkAt(stationCore) || !submitPlatformChunksLoaded(level, stationPos, data)) {
            requester.displayClientMessage(Component.translatable("message.create_aerofreight.delivery_chunk_unloaded"), false);
            return false;
        }
        CargoMatch match = findCargoMatch(level, stationPos, orderId, data, expected);
        if (match == null) {
            requester.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_not_found"), false);
            return false;
        }
        DispatchStationBlock.PreparedDelivery prepared = DispatchStationBlock.tryPrepareDelivery(level, match.order(), requester);
        if (prepared == null) return false;
        try (var settlement = DispatchStationBlock.beginEconomyDelivery(match.carrier(), match.order(), prepared)) {
            if (settlement == null) return false;
            if (!DispatchStationBlock.removeCargoForDelivery(level, match.order())) {
                requester.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_not_found"), false);
                return false;
            }
            FreightLifecycleEvents.postCargoSubmitted(level, match.carrier(), requester, stationPos, match.order());
            List<ActiveFreightOrder> orders = DispatchStationBlock.activeOrders(level, match.carrier());
            var deliveredOrder = StationDeliveryOrder.of(match.carrier().getUUID(), match.order());
            orders.removeIf(deliveredOrder::matches);
            DispatchStationBlock.saveActiveOrders(level, match.carrier(), orders);
            settlement.complete();
            FreightLifecycleEvents.postCargoDeleted(level, match.order(), match.carrier().getUUID(),
                    requester, CargoDeletionReason.SUBMITTED);
            cn.blockforge.generated.createareofreight.CargoIndexService.completeConfirmedDeletion(
                    level.getServer(), match.order().cargoSublevelUuid());
            DispatchStationBlock.removeWaypoint(match.carrier(), match.order());
            DispatchStationBlock.finishDelivery(level, stationPos, match.carrier(), match.order(), prepared);
            FreightLifecycleEvents.postOrderCompleted(level, match.carrier(), requester, stationPos, match.order());
            data.addSubmission(level, stationPos, requester.getUUID(), requester.getGameProfile().getName());
            requester.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_submitted", match.order().id()), false);
            return true;
        }
    }

    /** 其他玩家把货物送到已登记的提交平台时，记录提交人和提交时间。 */
    public static boolean submitAtPlatform(ServerLevel level, BlockPos platformPos, ServerPlayer submitter) {
        for (PlayerStationData.StationView station : stationsNear(level, platformPos)) {
            PlayerStationData data = PlayerStationData.get(level);
            if (!data.isSubmitPlatform(station.position(), platformPos)) continue;
            ActiveFreightOrder order = DispatchStationBlock.findCargoOrder(level, platformPos);
            if (order == null || !DispatchStationBlock.isDestination(level, order, station.position())
                    || !hasCargoForPlayerStation(level, station.position(), order, data)) continue;
            CargoMatch match = findCargoMatch(level, station.position(), order.id(), data);
            if (match == null) continue;
            DispatchStationBlock.PreparedDelivery prepared = DispatchStationBlock.tryPrepareDelivery(level, match.order(), submitter);
            if (prepared == null) return false;
            try (var settlement = DispatchStationBlock.beginEconomyDelivery(match.carrier(), match.order(), prepared)) {
                if (settlement == null) return false;
                if (!DispatchStationBlock.removeCargoForDelivery(level, match.order())) continue;
                FreightLifecycleEvents.postCargoSubmitted(
                        level, match.carrier(), submitter, station.position(), match.order());
                List<ActiveFreightOrder> orders = DispatchStationBlock.activeOrders(level, match.carrier());
                orders.removeIf(candidate -> candidate.id().equals(match.order().id()));
                DispatchStationBlock.saveActiveOrders(level, match.carrier(), orders);
                settlement.complete();
                FreightLifecycleEvents.postCargoDeleted(level, match.order(), match.carrier().getUUID(),
                        submitter, CargoDeletionReason.SUBMITTED);
                cn.blockforge.generated.createareofreight.CargoIndexService.completeConfirmedDeletion(
                        level.getServer(), match.order().cargoSublevelUuid());
                DispatchStationBlock.removeWaypoint(match.carrier(), match.order());
                DispatchStationBlock.finishDelivery(level, station.position(), match.carrier(), match.order(), prepared);
                FreightLifecycleEvents.postOrderCompleted(
                        level, match.carrier(), submitter, station.position(), match.order());
                data.addSubmission(level, station.position(), submitter.getUUID(), submitter.getGameProfile().getName());
                submitter.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_submitted", match.order().id()), false);
                return true;
            }
        }
        return false;
    }

    private static List<PlayerStationData.StationView> stationsNear(ServerLevel level, BlockPos pos) {
        return PlayerStationData.get(level).stationsNear(pos, 64);
    }
}
