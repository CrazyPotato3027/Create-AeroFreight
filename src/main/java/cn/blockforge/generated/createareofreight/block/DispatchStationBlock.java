// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.CargoPlacementConfig;

import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.OrderRewardOptions;
import cn.blockforge.generated.createareofreight.item.FreightCompassItem;
import cn.blockforge.generated.createareofreight.AcceptedOrderLifetimeConfig;
import cn.blockforge.generated.createareofreight.CargoIndexService;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.application.cargo.PhysicalCargoService;
import cn.blockforge.generated.createareofreight.application.order.FreightOrderRules;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.OrderMenuProvider;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.StationWorldData;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import cn.blockforge.generated.createareofreight.application.order.OrderEconomyService;
import cn.blockforge.generated.createareofreight.application.order.OrderEconomyQuote;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import cn.blockforge.generated.createareofreight.FreightRewards;
import cn.blockforge.generated.createareofreight.bootstrap.RewardServices;
import cn.blockforge.generated.createareofreight.modifier.ModifierOrderSnapshot;
import cn.blockforge.generated.createareofreight.api.event.CargoDeletionReason;
import cn.blockforge.generated.createareofreight.api.event.CargoGenerationReason;
import cn.blockforge.generated.createareofreight.api.event.OrderCancellationReason;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightAdvancements;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightLifecycleEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;

/** 野外物流站：右键打开订单面板，货柜以 Sable 物理子世界形式运输。 */
public class DispatchStationBlock extends Block {
    private static final PhysicalCargoService PHYSICAL_CARGO = PhysicalCargoService.INSTANCE;
    public static final String ACTIVE_ORDERS = "generated_mod_active_orders";

    // 保留旧字段名仅用于把旧存档中的单订单数据迁移到订单列表。
    public static final String ACTIVE_ORDER = "generated_mod_active_order";
    public static final String ORDER_ID = "OrderId";
    public static final String CARGO_TYPE = "CargoType";
    public static final String WEIGHT = "Weight";
    public static final String PAYOUT = "Payout";
    public static final String DEADLINE = "Deadline";
    public static final String DESTINATION_X = "DestinationX";
    public static final String DESTINATION_Y = "DestinationY";
    public static final String DESTINATION_Z = "DestinationZ";
    public static final String WIDTH = "Width";
    public static final String HEIGHT = "Height";
    public static final String LENGTH = "Length";
    public static final String CARGO_SUBLEVEL_UUID = "CargoSubLevelUuid";

    public DispatchStationBlock(BlockBehaviour.Properties properties) {
        super(properties);
        // The original model faces south; retain that default for old saves and structure palettes.
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING,
                rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean isMoving) {
        if (!isMoving && !state.is(replacement.getBlock()) && level instanceof ServerLevel serverLevel)
            StationWorldData.get(serverLevel).deactivateDiscoverySource(serverLevel, stationAnchor(serverLevel, pos));
        super.onRemove(state, level, pos, replacement, isMoving);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer,
                             ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel serverLevel) {
            StationWorldData.get(serverLevel).registerStation(serverLevel, pos);
        }
    }

    /** 自动站点的订单锚点在平台几何中心，蓝图核心位于锚点西一格、北九格。 */
    public static BlockPos stationAnchor(ServerLevel level, BlockPos clicked) {
        StationWorldData data = StationWorldData.get(level);
        if (data.hasStation(clicked)) {
            return clicked;
        }
        // 兼容旧版手写结构核心，以及提取布局中的核心坐标。
        for (BlockPos generatedAnchor : new BlockPos[]{
                clicked.offset(0, 0, -2),
                clicked.offset(0, 0, -7),
                clicked.offset(1, 0, 9)
        }) {
            if (data.hasStation(generatedAnchor)) {
                return generatedAnchor;
            }
        }
        return clicked;
    }

    /** 返回锚点对应的真实核心方块，兼容手动核心、旧版结构和蓝图结构。 */
    public static BlockPos stationCorePosition(Level level, BlockPos stationAnchor) {
        for (BlockPos candidate : new BlockPos[]{
                stationAnchor,
                stationAnchor.offset(0, 0, 2),
                stationAnchor.offset(0, 0, 7),
                stationAnchor.offset(-1, 0, -9)
        }) {
            // 未生成目的地只允许返回坐标，不能用 getBlockState 触发远端区块加载。
            if (level.hasChunkAt(candidate) && level.getBlockState(candidate).is(GeneratedMod.DISPATCH_STATION.get())) {
                return candidate;
            }
        }
        return stationAnchor;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos stationPos = stationAnchor(serverLevel, pos);
        StationWorldData stationData = StationWorldData.get(serverLevel);
        if (!stationData.hasStation(stationPos)) {
            stationData.registerStation(serverLevel, stationPos);
        }
        openMenu(serverPlayer, stationPos, false);
        return InteractionResult.SUCCESS;
    }

    public static void openMenu(ServerPlayer player, BlockPos stationPos, boolean remoteAccess) {
        if (!(player.level() instanceof ServerLevel level)) return;
        BlockPos corePos = stationCorePosition(level, stationPos);
        if (!level.hasChunkAt(corePos) || !level.getBlockState(corePos).is(GeneratedMod.DISPATCH_STATION.get())) return;
        boolean refresh = player.containerMenu instanceof DispatchStationMenu current && stationPos.equals(current.stationPos());
        var provider = new OrderMenuProvider(
                (containerId, inventory, menuPlayer) -> DispatchStationMenu.server(
                        containerId, inventory, level, stationPos, remoteAccess),
                Component.translatable("block.create_aerofreight.dispatch_station"), refresh);
        player.openMenu(provider, buffer -> DispatchStationMenu.writeExtraData(
                buffer, level, stationPos, player, remoteAccess))
                .ifPresent(id -> FreightAdvancements.trigger(player, FreightAdvancements.Action.BROWSE_STATION));
    }

    public static ActiveFreightOrder findCargoOrder(ServerLevel level, BlockPos globalPos) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return null;
        }
        for (dev.ryanhcode.sable.sublevel.SubLevel subLevel : container.getAllSubLevels()) {
            if (!(subLevel instanceof ServerSubLevel cargo) || cargo.isRemoved()) {
                continue;
            }
            CompoundTag userData = cargo.getUserDataTag();
            String orderId = userData == null ? "" : userData.getString("GeneratedModOrderId");
            if (orderId.isEmpty()) {
                continue;
            }
            cargo.updateBoundingBox();
            BoundingBox3dc bounds = cargo.boundingBox();
            // 平台地板在货柜底面下方一格；同时保留点击货柜方块查看订单的兼容路径。
            boolean clickedCargo = bounds != null && globalPos.getX() >= bounds.minX()
                    && globalPos.getX() < bounds.maxX() && globalPos.getY() >= bounds.minY()
                    && globalPos.getY() < bounds.maxY() && globalPos.getZ() >= bounds.minZ()
                    && globalPos.getZ() < bounds.maxZ();
            boolean clickedPlatform = bounds != null && PHYSICAL_CARGO.coversPlatform(bounds, globalPos);
            if (bounds == null || (!clickedCargo && !clickedPlatform)
                    || !PHYSICAL_CARGO.isSupported(level, bounds)) {
                continue;
            }
            if (userData != null && userData.hasUUID("GeneratedModOrderOwner")) {
                Player ownerPlayer = level.getPlayerByUUID(userData.getUUID("GeneratedModOrderOwner"));
                if (ownerPlayer instanceof ServerPlayer owner) {
                    ActiveFreightOrder order = activeOrders(level, owner).stream()
                            .filter(candidate -> candidate.id().equals(orderId)).findFirst().orElse(null);
                    if (order != null) return order;
                }
            }
            for (ServerPlayer player : level.players()) {
                ActiveFreightOrder order = activeOrders(level, player).stream()
                        .filter(candidate -> candidate.id().equals(orderId)).findFirst().orElse(null);
                if (order != null) return order;
            }
        }
        return null;
    }

    /** 按活动订单记录精确检查货柜是否覆盖指定货运平台。 */
    public static boolean hasCargoAtPlatform(ServerLevel level, BlockPos platformPos, ActiveFreightOrder order) {
        return PHYSICAL_CARGO.matchesOrderAtPlatform(level, platformPos, order);
    }

    public static List<ActiveFreightOrder> activeOrders(ServerLevel level, Player player) {
        CompoundTag persistent = player.getPersistentData();
        validatePlayerOrderData(player);
        ListTag tags = persistent.getList(ACTIVE_ORDERS, Tag.TAG_COMPOUND);
        List<ActiveFreightOrder> orders = new ArrayList<>();
        List<ActiveFreightOrder> discardedClearedCargo = new ArrayList<>();
        List<ActiveFreightOrder> voidLostCargo = new ArrayList<>();
        for (int i = 0; i < tags.size() && i < StationWorldData.MAX_SYNC_ORDERS; i++) {
            CompoundTag saved = tags.getCompound(i);
            ActiveFreightOrder order = ActiveFreightOrder.load(saved, level);
            if (order.orderDimension() == null) {
                saved.remove("OrderDimension");
            } else if (!order.orderDimension().toString().equals(saved.getString("OrderDimension"))) {
                saved.putString("OrderDimension", order.orderDimension().toString());
            }
            if (!order.animalOrder() && CargoIndexService.shouldDiscardOrderReference(level, order.cargoSublevelUuid())) {
                discardedClearedCargo.add(order);
                if (CargoIndexService.isVoidLostOrderReference(level.getServer(), order.cargoSublevelUuid())) {
                    voidLostCargo.add(order);
                }
            } else {
                orders.add(order);
            }
        }
        if (orders.isEmpty() && persistent.getBoolean(ACTIVE_ORDER)) {
            orders.add(ActiveFreightOrder.fromLegacy(persistent));
            saveActiveOrders(level, player, orders);
        } else if (!discardedClearedCargo.isEmpty()) {
            saveActiveOrders(level, player, orders);
            if (player instanceof ServerPlayer serverPlayer) {
                for (ActiveFreightOrder discarded : discardedClearedCargo) {
                    removeWaypoint(serverPlayer, discarded);
                    FreightLifecycleEvents.postOrderCancelled(level, serverPlayer, discarded,
                            voidLostCargo.contains(discarded) ? OrderCancellationReason.CARGO_LOST
                                    : OrderCancellationReason.UNKNOWN);
                }
                for (ActiveFreightOrder ignored : voidLostCargo) {
                    serverPlayer.displayClientMessage(Component.translatable(
                            "message.create_aerofreight.cargo_fell_into_void").withStyle(ChatFormatting.RED), false);
                }
            }
            for (ActiveFreightOrder discarded : discardedClearedCargo) {
                cn.blockforge.generated.createareofreight.CargoIndexService.completeDeletion(
                        level.getServer(), discarded.cargoSublevelUuid());
            }
        }
        if (player instanceof ServerPlayer serverPlayer) {
            CargoIndexService.reconcileOwnerOrders(level.getServer(), serverPlayer.getUUID(), orders);
            FreightCompassItem.reconcile(level, serverPlayer, orders);
        }
        return orders;
    }

    /** Validate the entire list before any cleanup or save can rewrite it. */
    public static void validatePlayerOrderData(Player player) {
        CompoundTag persistent = player.getPersistentData();
        cn.blockforge.generated.createareofreight.infrastructure.persistence.FreightDataVersions
                .requireSupportedOrders(persistent.getList(ACTIVE_ORDERS, Tag.TAG_COMPOUND), "Player " + player.getUUID());
        if (persistent.getBoolean(ACTIVE_ORDER))
            cn.blockforge.generated.createareofreight.infrastructure.persistence.FreightDataVersions
                    .requireSupportedOrder(persistent, "Legacy player order " + player.getUUID());
    }

    public static void saveActiveOrders(ServerLevel level, Player player, List<ActiveFreightOrder> orders) {
        CompoundTag persistent = player.getPersistentData();
        validatePlayerOrderData(player);
        ListTag tags = new ListTag();
        for (ActiveFreightOrder order : orders) {
            tags.add(order.save(level));
        }
        persistent.put(ACTIVE_ORDERS, tags);
        clearLegacyFields(persistent);
        if (player instanceof ServerPlayer serverPlayer) {
            CargoIndexService.reconcileOwnerOrders(level.getServer(), serverPlayer.getUUID(), orders);
            FreightCompassItem.reconcile(level, serverPlayer, orders);
        }
    }

    /**
     * 死亡重生或其它玩家实体复制时，把完整订单 NBT 深拷贝到新实体。
     * 订单内的指南针、货物 UUID、截止时间和奖励种子都会原样保留。
     */
    public static void copyActiveOrders(Player original, Player replacement) {
        CompoundTag source = original.getPersistentData();
        CompoundTag target = replacement.getPersistentData();
        if (source.contains(ACTIVE_ORDERS, Tag.TAG_LIST)) {
            target.put(ACTIVE_ORDERS, source.getList(ACTIVE_ORDERS, Tag.TAG_COMPOUND).copy());
        } else {
            target.remove(ACTIVE_ORDERS);
        }
    }

    /** 由货运清单按钮显式创建指定订单的 Xaero 路径点。 */
    public static boolean createWaypoint(ServerPlayer player, String orderId) {
        if (!(player.level() instanceof ServerLevel level)) return false;
        ActiveFreightOrder order = activeOrders(level, player).stream()
                .filter(candidate -> candidate.id().equals(orderId)).findFirst().orElse(null);
        if (order == null) return false;
        if (!order.isInDimension(level)) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.order_wrong_dimension")
                    .withStyle(ChatFormatting.RED), false);
            return false;
        }
        CompoundTag waypoint = new CompoundTag();
        waypoint.putString("Action", "add");
        waypoint.putString("OrderId", order.id());
        waypoint.putString("Type", order.orderType());
        waypoint.putInt("X", order.destination().getX());
        waypoint.putInt("Y", order.destination().getY());
        waypoint.putInt("Z", order.destination().getZ());
        waypoint.putString("Name", order.destinationName());
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new cn.blockforge.generated.createareofreight.WaypointSyncPayload(waypoint));
        player.displayClientMessage(Component.translatable("message.create_aerofreight.waypoint_created"), false);
        return true;
    }

    /** 订单删除或交付时清理该订单对应的 Xaero 路径点。 */
    public static void removeWaypoint(ServerPlayer player, ActiveFreightOrder order) {
        CompoundTag waypoint = new CompoundTag();
        waypoint.putString("Action", "remove");
        waypoint.putString("OrderId", order.id());
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new cn.blockforge.generated.createareofreight.WaypointSyncPayload(waypoint));
    }

    public static boolean acceptOrder(Player player, BlockPos stationPos, int orderIndex) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        List<ActiveFreightOrder> active = activeOrders(level, player);
        if (active.size() >= StationWorldData.maxActiveOrders()) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.order_capacity",
                    StationWorldData.maxActiveOrders()), false);
            return false;
        }
        StationWorldData worldData = StationWorldData.get(level);
        // 菜单打开和按钮校验已经维护过订单；接单时只读取当前站点，避免同步扫描整个网络，
        // 尤其避免在目的地位于未生成区块时重复计算 StructureSet 候选。
        StationWorldData.FreightOrder order = worldData.orderAt(stationPos, orderIndex, level.getGameTime());
        if (order == null) {
            return false;
        }
        if (!canAcceptWildDestination(serverPlayer, level, order.destination())) return false;
        if (order.animalOrder()) {
            if (alreadyCarryingOrderNumber(player, active, order.id())) return false;
            if (order.animalRequirement() == null) return false;
            try (var payment = OrderEconomyService.beginAcceptance(serverPlayer, stationPos, order)) {
                if (payment == null || !worldData.removeOrder(stationPos, order.id())) return false;
                acceptAnimalOrder(serverPlayer, level, active, stationPos, order, payment);
                return true;
            }
        }
        BlockPos stationCore = stationCorePosition(level, stationPos);
        String cargoFile = CargoPlacementConfig.normalFile(order.cargoTemplate(), order.width(), order.height(), order.length());
        if (!CargoPlacementConfig.atStation(level, stationCore).test(cargoFile)) {
            worldData.removeOrder(stationPos, order.id());
            showCargoStationMismatch(player, cargoFile);
            return false;
        }
        if (!CargoAssembly.hasValidTemplate(level, order.width(), order.height(), order.length(),
                order.cargoTemplate())) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_template_invalid")
                    .withStyle(ChatFormatting.RED), false);
            return false;
        }
        if (!WildStationPlatformCache.isScanAreaLoaded(level, stationCore)) {
            player.displayClientMessage(Component.translatable(
                    "message.create_aerofreight.platform_scan_chunks_unloaded").withStyle(ChatFormatting.RED), false);
            return false;
        }
        if (!hasCargoPlatformArea(level, stationPos, order.width(), order.length())) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_platform_too_small",
                    order.width(), order.length()), false);
            return false;
        }
        CargoOriginSelection originSelection = chooseCargoOrigin(level, stationPos, order);
        BlockPos cargoOrigin = originSelection.origin();
        if (cargoOrigin == null) {
            if (originSelection.physicalSpaceBlocked()) {
                player.displayClientMessage(Component.translatable(
                        "message.create_aerofreight.cargo_physical_space_occupied")
                        .withStyle(ChatFormatting.RED), false);
                return false;
            }
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_space_blocked"), false);
            return false;
        }
        try (var payment = OrderEconomyService.beginAcceptance(serverPlayer, stationPos, order)) {
            if (payment == null) return false;
            ServerSubLevel cargo = CargoAssembly.placePrepared(level, cargoOrigin, player, order.width(), order.height(), order.length(),
                    GeneratedMod.cargoCore(order.width(), order.height(), order.length()).defaultBlockState(), GeneratedMod.CARGO_FRAME.get().defaultBlockState(),
                    GeneratedMod.cargoShell(order.width(), order.height(), order.length()).defaultBlockState(), order.id(),
                    order.cargoTemplate());
            if (cargo == null) {
                return false;
            }
            // 在移除站点订单前一次性写入完整身份；即使随后发生卸载，索引也不会只剩 UUID。
            long acceptedAt = level.getGameTime();
            CargoAssembly.tagOrderIdentity(cargo, order.id(), serverPlayer.getUUID(), order.cargoType(), acceptedAt);
            if (!worldData.removeOrder(stationPos, order.id())) {
                PHYSICAL_CARGO.remove(level, cargo);
                cn.blockforge.generated.createareofreight.CargoIndexService.completeConfirmedDeletion(
                        level.getServer(), cargo.getUniqueId().toString());
                return false;
            }
            // 通过 Sable 的 assembleBlocks 原生装配路径创建物理货柜，并把接单玩家写入
            // 子世界用户数据，航空学的物理结构逻辑会沿用这个装配上下文。
            ActiveFreightOrder activeOrder = ActiveFreightOrder.accept(
                    order, stationPos, cargoOrigin, cargo.getUniqueId().toString(), acceptedAt, level);
            active.add(activeOrder);
            saveActiveOrders(level, player, active);
            payment.commit();
            FreightLifecycleEvents.postCargoGenerated(level, cargo, serverPlayer,
                    order.width(), order.height(), order.length(), CargoGenerationReason.ORDER_ACCEPTED);
            FreightLifecycleEvents.postOrderAccepted(level, serverPlayer, activeOrder);
            GeneratedMod.celebrate(level, stationPos);
            player.displayClientMessage(Component.translatable("message.create_aerofreight.order_accepted",
                    cn.blockforge.generated.createareofreight.BuiltinFreightNames.orderTypeComponent(order.orderType()), order.id(),
                    cn.blockforge.generated.createareofreight.BuiltinFreightNames.cargoComponent(order.cargoType()),
                    order.width(), order.height(), order.length(), order.distanceBlocks()), false);
            return true;
        }
    }

    static boolean canAcceptWildDestination(ServerPlayer player, ServerLevel level, BlockPos destination) {
        var status = StationWorldData.get(level).checkExternalDestination(level, destination);
        if (status == StationWorldData.ExternalDestinationStatus.AVAILABLE) return true;
        String message = status == StationWorldData.ExternalDestinationStatus.VERIFYING
                ? "message.create_aerofreight.external_destination_verifying"
                : "message.create_aerofreight.external_destination_invalid";
        player.displayClientMessage(Component.translatable(message).withStyle(ChatFormatting.RED), false);
        return false;
    }

    static void showCargoStationMismatch(Player player, String file) {
        player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_station_mismatch", file)
                .withStyle(ChatFormatting.RED), false);
    }

    static boolean alreadyCarryingOrderNumber(Player player, List<ActiveFreightOrder> active, String id) {
        if (active.stream().noneMatch(order -> order.id().equals(id))) return false;
        player.displayClientMessage(Component.translatable("message.create_aerofreight.order_number_in_use", id), false);
        return true;
    }

    static void acceptAnimalOrder(ServerPlayer player, ServerLevel level, List<ActiveFreightOrder> active,
                                  BlockPos station, StationWorldData.FreightOrder order,
                                  OrderEconomyService.Acceptance payment) {
        var accepted = ActiveFreightOrder.accept(order, station, station, "", level.getGameTime(), level);
        active.add(accepted);
        saveActiveOrders(level, player, active);
        payment.commit();
        FreightLifecycleEvents.postOrderAccepted(level, player, accepted);
        GeneratedMod.celebrate(level, station);
        player.displayClientMessage(Component.translatable("message.create_aerofreight.animal_order_accepted", order.id()), false);
    }

    /** 检查野外配送站平台是否存在一块能完整承载货物底面的连续矩形。 */
    private static boolean hasCargoPlatformArea(ServerLevel level, BlockPos station, int width, int length) {
        if (width < 1 || length < 1) return false;
        return stationPlatformGroups(level, station).stream()
                .anyMatch(group -> !cargoOriginsOnPlatform(group, width, length).isEmpty());
    }

    /**
     * 返回野外配送站实际铺设的货运平台方块，不假设存档里的站点坐标就是平台中心。
     * 旧版站点曾把亭内核心坐标登记为站点坐标；该核心位于平台南侧 7 格，窄范围扫描
     * 会只看到平台南端，导致货柜中心向南偏移约 3 格。这里在结构 footprint 周边寻找
     * 最大的连续平台组件，兼容两种登记坐标并且仍以真实平台几何中心选原点。
     */
    private static List<List<BlockPos>> stationPlatformGroups(ServerLevel level, BlockPos station) {
        BlockPos core = stationCorePosition(level, station);
        return WildStationPlatformCache.groups(level, core);
    }

    /** 按自动编号顺序展平前八个连续平台整体。 */
    private static List<BlockPos> stationPlatformPositions(ServerLevel level, BlockPos station) {
        return stationPlatformGroups(level, station).stream().flatMap(List::stream).toList();
    }

    /**
     * 清除野外配送站实际货运平台上的已索引货物及其订单引用。
     * 只接受本模组写入的货物标记，飞船和其它 Sable 物理结构不会进入候选集合。
     */
    public static ClearPlatformResult clearWildStationPlatform(ServerLevel level, BlockPos station) {
        if (PlayerStationData.get(level).stationAt(station) != null) return new ClearPlatformResult(0, 0);
        Set<BlockPos> platforms = new HashSet<>(stationPlatformPositions(level, station));
        return clearCargoOnPlatforms(level, platforms);
    }

    /**
     * 清除玩家配送站已经绑定的平台上的已索引货物。
     * 未编组的平台不属于该站点；没有本模组货物标记的飞船和其它物理结构不会被删除。
     */
    public static ClearPlatformResult clearPlayerStationPlatforms(ServerLevel level, BlockPos station) {
        PlayerStationData data = PlayerStationData.get(level);
        if (data.stationAt(station) == null) return new ClearPlatformResult(0, 0);
        Set<BlockPos> platforms = playerStationPlatformPositions(data, station);
        return clearCargoOnPlatforms(level, platforms);
    }

    /** 清理前只检查自然加载状态，不请求或持有新的区块票。 */
    public static boolean arePlayerStationPlatformChunksLoaded(ServerLevel level, BlockPos station) {
        PlayerStationData data = PlayerStationData.get(level);
        return data.stationAt(station) != null
                && playerStationPlatformPositions(data, station).stream().allMatch(level::hasChunkAt);
    }

    private static Set<BlockPos> playerStationPlatformPositions(PlayerStationData data, BlockPos station) {
        return data.platformsAt(station).stream()
                .filter(platform -> platform.groupId() > 0)
                .flatMap(platform -> platform.positions().stream())
                .map(BlockPos::immutable)
                .collect(java.util.stream.Collectors.toSet());
    }

    private static ClearPlatformResult clearCargoOnPlatforms(ServerLevel level, Set<BlockPos> platforms) {
        if (platforms.isEmpty()) return new ClearPlatformResult(0, 0);
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) return new ClearPlatformResult(0, 0);

        List<ServerSubLevel> matched = new ArrayList<>();
        for (dev.ryanhcode.sable.sublevel.SubLevel subLevel : container.getAllSubLevels()) {
            if (!(subLevel instanceof ServerSubLevel cargo) || cargo.isRemoved()) continue;
            CompoundTag userData = cargo.getUserDataTag();
            if (userData == null || !userData.getBoolean(cn.blockforge.generated.createareofreight.CargoIndexService.CARGO_MARKER)
                    || userData.getString(cn.blockforge.generated.createareofreight.CargoIndexService.ORDER_ID).isBlank()
                    || !cn.blockforge.generated.createareofreight.CargoIndexService.isIndexed(
                    level, cargo.getUniqueId())) {
                continue;
            }
            cargo.updateBoundingBox();
            BoundingBox3dc bounds = cargo.boundingBox();
            if (bounds != null && PHYSICAL_CARGO.touchesPlatform(bounds, platforms)) matched.add(cargo);
        }

        int orders = 0;
        for (ServerSubLevel cargo : matched) {
            CompoundTag userData = cargo.getUserDataTag();
            String orderId = userData == null ? "" : userData.getString(
                    cn.blockforge.generated.createareofreight.CargoIndexService.ORDER_ID);
            int removedOnline = removeOnlineOrderReferences(level, cargo.getUniqueId(), orderId);
            boolean offlineOwner = userData != null
                    && userData.hasUUID(cn.blockforge.generated.createareofreight.CargoIndexService.ORDER_OWNER)
                    && level.getServer().getPlayerList().getPlayer(
                    userData.getUUID(cn.blockforge.generated.createareofreight.CargoIndexService.ORDER_OWNER)) == null;
            orders += removedOnline + (offlineOwner ? 1 : 0);
            cn.blockforge.generated.createareofreight.CargoIndexService.markForDeletion(
                    level, cargo.getUniqueId());
            FreightLifecycleEvents.postCargoDeleted(level, cargo, null, CargoDeletionReason.PLATFORM_CLEARED);
            PHYSICAL_CARGO.remove(level, cargo);
            cn.blockforge.generated.createareofreight.CargoIndexService.finishLoadedDeletion(
                    level, cargo.getUniqueId(), offlineOwner);
        }
        return new ClearPlatformResult(matched.size(), orders);
    }

    private static int removeOnlineOrderReferences(ServerLevel level, UUID cargoUuid, String orderId) {
        int removed = 0;
        String rawUuid = cargoUuid.toString();
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (!(player.level() instanceof ServerLevel playerLevel)) continue;
            List<ActiveFreightOrder> active = activeOrders(playerLevel, player);
            List<ActiveFreightOrder> matched = active.stream()
                    .filter(order -> rawUuid.equals(order.cargoSublevelUuid())
                            || (!orderId.isBlank() && orderId.equals(order.id())))
                    .toList();
            if (matched.isEmpty()) continue;
            for (ActiveFreightOrder order : matched) removeWaypoint(player, order);
            active.removeAll(matched);
            saveActiveOrders(playerLevel, player, active);
            for (ActiveFreightOrder order : matched) {
                FreightLifecycleEvents.postOrderCancelled(playerLevel, player, order,
                        OrderCancellationReason.PLATFORM_CLEARED);
            }
            removed += matched.size();
        }
        return removed;
    }

    public record ClearPlatformResult(int cargos, int orders) {
    }

    /** 返回一组平台中被当前 Sable 物理货柜占用的平台。 */
    public static Set<BlockPos> occupiedCargoPlatforms(ServerLevel level, Iterable<BlockPos> platforms) {
        return PHYSICAL_CARGO.occupiedPlatforms(level, platforms);
    }

    /**
     * 按真实平台方块的几何中心排列货柜原点候选。
     * 平台方块使用体积中心（坐标加 0.5），货柜使用完整底面体积中心，
     * 因而偶数规格也不会因“方块坐标中心”和“几何中心”混用而偏移半格。
     */
    private static List<BlockPos> cargoOriginsOnPlatform(List<BlockPos> platformPositions, int width, int length) {
        if (width < 1 || length < 1 || platformPositions.isEmpty()) return List.of();
        Set<BlockPos> platformSet = new HashSet<>(platformPositions);
        double platformCenterX = platformPositions.stream()
                .mapToDouble(position -> position.getX() + 0.5D).average().orElse(0.0D);
        double platformCenterZ = platformPositions.stream()
                .mapToDouble(position -> position.getZ() + 0.5D).average().orElse(0.0D);
        List<BlockPos> origins = new ArrayList<>();
        for (BlockPos platformPosition : platformPositions) {
            boolean fits = true;
            for (int x = 0; x < width && fits; x++) {
                for (int z = 0; z < length; z++) {
                    if (!platformSet.contains(platformPosition.offset(x, 0, z))) {
                        fits = false;
                        break;
                    }
                }
            }
            if (fits) origins.add(platformPosition.above());
        }
        origins.sort(java.util.Comparator.<BlockPos>comparingDouble(origin -> {
            double cargoCenterX = origin.getX() + width / 2.0D;
            double cargoCenterZ = origin.getZ() + length / 2.0D;
            double dx = cargoCenterX - platformCenterX;
            double dz = cargoCenterZ - platformCenterZ;
            return dx * dx + dz * dz;
        }).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        return origins;
    }

    private static CargoOriginSelection chooseCargoOrigin(ServerLevel level, BlockPos station,
                                                          StationWorldData.FreightOrder order) {
        List<List<BlockPos>> groups = stationPlatformGroups(level, station);
        List<BlockPos> allPlatforms = groups.stream().flatMap(List::stream).toList();
        Set<BlockPos> occupied = occupiedCargoPlatforms(level, allPlatforms);
        Block cargoCore = GeneratedMod.cargoCore(order.width(), order.height(), order.length());
        boolean physicalSpaceBlocked = false;
        for (List<BlockPos> group : groups) {
            // 每个连续整体是一个自动编号平台；低编号已有货物时继续尝试下一组。
            if (group.stream().anyMatch(occupied::contains)) continue;
            for (BlockPos origin : cargoOriginsOnPlatform(group, order.width(), order.length())) {
                if (!CargoAssembly.canPlace(level, origin, order.width(), order.height(), order.length(), cargoCore,
                        order.cargoTemplate())) continue;
                if (isCargoPhysicalSpaceClear(level, origin, order.width(), order.height(), order.length())) {
                    return new CargoOriginSelection(origin, false);
                }
                physicalSpaceBlocked = true;
            }
        }
        return new CargoOriginSelection(null, physicalSpaceBlocked);
    }

    /**
     * 只查询候选货柜占据的 Sable 空间桶。边界略微内收，避免与相邻物理体仅接触时被误判为重叠。
     */
    public static boolean isCargoPhysicalSpaceClear(ServerLevel level, BlockPos origin,
                                                     int width, int height, int length) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) return true;
        double inset = 0.01D;
        BoundingBox3d cargoBounds = new BoundingBox3d(
                origin.getX() + inset, origin.getY() + inset, origin.getZ() + inset,
                origin.getX() + width - inset, origin.getY() + height - inset,
                origin.getZ() + length - inset);
        for (SubLevel subLevel : container.queryIntersecting(cargoBounds)) {
            if (!subLevel.isRemoved()) return false;
        }
        return true;
    }

    private record CargoOriginSelection(BlockPos origin, boolean physicalSpaceBlocked) {}

    public static boolean deliverActiveOrder(Player player, String orderId, BlockPos stationPos) {
        if (!(player instanceof ServerPlayer) || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        List<ActiveFreightOrder> active = activeOrders(level, player);
        ActiveFreightOrder order = active.stream().filter(candidate -> candidate.id().equals(orderId)).findFirst().orElse(null);
        if (order == null || !isDestination(level, order, stationPos)) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_not_found"), false);
            return false;
        }
        if (order.animalOrder()) return deliverAnimalOrder((ServerPlayer) player, level, active, order, stationPos);
        if (PlayerStationData.get(level).stationAt(stationPos) != null) {
            return PlayerDispatchStationBlock.submitOrderAtDestination((ServerPlayer) player, stationPos, orderId);
        }
        // 订单站点坐标可能是平台几何锚点，而站点核心位于相邻区块。
        // 交货界面实际保证的是核心区块已加载；直接检查锚点会把正常交货误报为
        // “目标配送站所在区块未加载”，尤其容易在大型词条货物到达边界平台时出现。
        BlockPos stationCore = stationCorePosition(level, stationPos);
        if (!level.hasChunkAt(stationCore)) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.delivery_chunk_unloaded"), false);
            return false;
        }
        if (!hasCargoAt(level, stationPos, order)) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_not_found"), false);
            return false;
        }
        ServerSubLevel cargo = PHYSICAL_CARGO.findLoaded(level, order.cargoSublevelUuid());
        String removedCargoUuid = cargo == null ? "" : cargo.getUniqueId().toString();
        if (cargo == null || !isCargoAtDestination(level, cargo, stationPos, order)) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_not_found"), false);
            return false;
        }
        PreparedDelivery prepared = tryPrepareDelivery(level, order, player);
        if (prepared == null) return false;
        try (var settlement = beginEconomyDelivery((ServerPlayer) player, order, prepared)) {
            if (settlement == null) return false;
            PHYSICAL_CARGO.remove(level, cargo);
            if (!cargo.isRemoved()) return false;
            FreightLifecycleEvents.postCargoSubmitted(level, (ServerPlayer) player, (ServerPlayer) player,
                    stationPos, order);
            active.remove(order);
            saveActiveOrders(level, player, active);
            settlement.complete();
            FreightCompassItem.invalidateOrder(level, player, order.id());
            FreightLifecycleEvents.postCargoDeleted(level, order, player.getUUID(), (ServerPlayer) player,
                    CargoDeletionReason.SUBMITTED);
            cn.blockforge.generated.createareofreight.CargoIndexService.completeConfirmedDeletion(
                    level.getServer(), removedCargoUuid);
            removeWaypoint((ServerPlayer) player, order);
            finishDelivery(level, stationPos, player, order, prepared);
            FreightLifecycleEvents.postOrderCompleted(level, (ServerPlayer) player, (ServerPlayer) player,
                    stationPos, order);
            return true;
        }
    }

    private static final java.util.Set<java.util.UUID> ANIMAL_DELIVERY_IN_PROGRESS = new java.util.HashSet<>();

    static boolean deliverAnimalOrder(ServerPlayer player, ServerLevel level, List<ActiveFreightOrder> active,
                                      ActiveFreightOrder order, BlockPos station) {
        if (order.animalRequirement() == null || !isDestination(level, order, station)
                || !ANIMAL_DELIVERY_IN_PROGRESS.add(player.getUUID())) return false;
        try {
            var data = PlayerStationData.get(level);
            boolean playerStation = data.stationAt(station) != null;
            BlockPos core = playerStation ? station : stationCorePosition(level, station);
            if (!level.hasChunkAt(core)) {
                player.displayClientMessage(Component.translatable("message.create_aerofreight.delivery_chunk_unloaded"), false);
                return false;
            }
            if (!level.getBlockState(core).is(playerStation ? GeneratedMod.PLAYER_DISPATCH_STATION.get() : GeneratedMod.DISPATCH_STATION.get())
                    || playerStation && PlayerDispatchStationBlock.isOnPhysicalStructure(level, core)) return false;
            List<BlockPos> platforms = playerStation ? data.platformsAt(station).stream()
                    .filter(platform -> platform.groupId() > 0 && platform.submit())
                    .flatMap(platform -> platform.positions().stream()).distinct().toList()
                    : stationPlatformPositions(level, station);
            var eligible = FreightAnimalDelivery.candidates(level, platforms, order.animalRequirement());
            int required = order.animalRequirement().quantity();
            if (eligible.size() < required) {
                player.displayClientMessage(Component.translatable("message.create_aerofreight.animal_order_missing", required - eligible.size()), false);
                return false;
            }
            var prepared = tryPrepareDelivery(level, order, player);
            if (prepared == null) return false;
            // Reward extensions can call back into game code. Revalidate both the order and the available cages.
            active = activeOrders(level, player);
            var current = active.stream().filter(candidate -> candidate.animalOrder()
                    && candidate.id().equals(order.id()) && candidate.acceptedAt() == order.acceptedAt()
                    && candidate.sourceStation().equals(order.sourceStation())).findFirst().orElse(null);
            if (current == null) return false;
            eligible = FreightAnimalDelivery.candidates(level, platforms, order.animalRequirement());
            if (eligible.size() < required) return false;
            try (var settlement = beginEconomyDelivery(player, order, prepared)) {
                if (settlement == null) return false;
                for (int index = 0; index < required; index++) {
                    java.util.Collections.swap(eligible, index, index + level.random.nextInt(eligible.size() - index));
                }
                for (int index = 0; index < required; index++) eligible.get(index).setCaptive(new CompoundTag());
                active.remove(current);
                saveActiveOrders(level, player, active);
                settlement.complete();
                FreightCompassItem.invalidateOrder(level, player, order.id());
                removeWaypoint(player, order);
                finishDelivery(level, station, player, order, prepared);
                if (playerStation) data.addSubmission(level, station, player.getUUID(), player.getGameProfile().getName());
                FreightLifecycleEvents.postOrderCompleted(level, player, player, station, order);
                return true;
            }
        } finally {
            ANIMAL_DELIVERY_IN_PROGRESS.remove(player.getUUID());
        }
    }

    public static boolean deleteActiveOrder(Player player, String orderId) {
        if (!(player instanceof ServerPlayer) || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        List<ActiveFreightOrder> active = activeOrders(level, player);
        ActiveFreightOrder order = active.stream().filter(candidate -> candidate.id().equals(orderId)).findFirst().orElse(null);
        if (order == null) {
            return false;
        }
        if (order.animalOrder()) {
            active.remove(order);
            saveActiveOrders(level, player, active);
            FreightCompassItem.invalidateOrder(level, player, order.id());
            removeWaypoint((ServerPlayer) player, order);
            FreightLifecycleEvents.postOrderCancelled(level, (ServerPlayer) player, order, OrderCancellationReason.PLAYER_REQUEST);
            player.displayClientMessage(Component.translatable("message.create_aerofreight.order_deleted", order.id()), false);
            return true;
        }
        String rawUuid = order.cargoSublevelUuid();
        CargoIndexService.PlayerDeleteOutcome deleteOutcome = null;
        if (rawUuid != null && !rawUuid.isBlank()) {
            try {
                deleteOutcome = CargoIndexService.deleteOwnedOrderCargo(level.getServer(), UUID.fromString(rawUuid),
                        player.getUUID(), order.id());
            } catch (IllegalArgumentException exception) {
                player.displayClientMessage(Component.translatable(
                        "message.create_aerofreight.cargo_delete_retry"), false);
                return false;
            }
            if (!deleteOutcome.successful()) {
                player.displayClientMessage(Component.translatable(
                        "message.create_aerofreight.cargo_delete_retry"), false);
                return false;
            }
        } else {
            // 无物理货柜 UUID 的旧订单不再扫描和删除世界中的静态方块阵列。
            PhysicalCargoService.RemovalResult removal = PHYSICAL_CARGO.remove(level, order);
            if (removal == PhysicalCargoService.RemovalResult.UNLOADED) {
                player.displayClientMessage(Component.translatable(
                        "message.create_aerofreight.cargo_chunk_unloaded"), false);
                return false;
            }
        }
        active.remove(order);
        saveActiveOrders(level, player, active);
        FreightCompassItem.invalidateOrder(level, player, order.id());
        FreightLifecycleEvents.postCargoDeleted(level, order, player.getUUID(), (ServerPlayer) player,
                CargoDeletionReason.ORDER_CANCELLED);
        if (deleteOutcome == CargoIndexService.PlayerDeleteOutcome.LOADED_REMOVED
                || deleteOutcome == CargoIndexService.PlayerDeleteOutcome.UNLOADED_ERASED) {
            cn.blockforge.generated.createareofreight.CargoIndexService.completeConfirmedDeletion(
                    level.getServer(), order.cargoSublevelUuid());
        } else {
            cn.blockforge.generated.createareofreight.CargoIndexService.completeDeletion(
                    level.getServer(), order.cargoSublevelUuid());
        }
        removeWaypoint((ServerPlayer) player, order);
        FreightLifecycleEvents.postOrderCancelled(level, (ServerPlayer) player, order,
                OrderCancellationReason.PLAYER_REQUEST);
        player.displayClientMessage(Component.translatable("message.create_aerofreight.order_deleted", order.id()), false);
        return true;
    }

    /**
     * 定期清理超过服务器配置时限的已承接订单。删除操作沿用手动删除的区块安全规则：
     * 货物仍处于卸载状态时保留订单，等其重新加载后再重试，绝不为了清理而强制加载区块。
     */
    public static void cleanupExpiredAcceptedOrders(ServerLevel level) {
        long maximumLifetime = AcceptedOrderLifetimeConfig.maxLifetimeTicks();
        if (maximumLifetime <= 0L) return;
        long gameTime = level.getGameTime();
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            List<ActiveFreightOrder> active = activeOrders(level, player);
            List<ExpiredCargoRemoval> removed = new ArrayList<>();
            for (ActiveFreightOrder order : active) {
                // Legacy orders still expire once per period; their removal searches UUIDs across worlds.
                if (!order.maintenanceDimension(player.serverLevel().dimension().location())
                        .equals(level.dimension().location())) continue;
                if (!hasExceededLifetime(order.acceptedAt(), gameTime, maximumLifetime)) continue;
                PhysicalCargoService.RemovalResult removal = order.animalOrder() ? PhysicalCargoService.RemovalResult.NOT_FOUND
                        : PHYSICAL_CARGO.remove(level, order);
                if (removal != PhysicalCargoService.RemovalResult.UNLOADED) {
                    removed.add(new ExpiredCargoRemoval(order, removal));
                }
            }
            if (removed.isEmpty()) continue;
            active.removeAll(removed.stream().map(ExpiredCargoRemoval::order).toList());
            saveActiveOrders(level, player, active);
            for (ExpiredCargoRemoval expired : removed) {
                ActiveFreightOrder order = expired.order();
                if (!order.animalOrder()) FreightLifecycleEvents.postCargoDeleted(
                        level, order, player.getUUID(), player, CargoDeletionReason.EXPIRED);
                if (!order.animalOrder() && expired.removal() == PhysicalCargoService.RemovalResult.REMOVED) {
                    cn.blockforge.generated.createareofreight.CargoIndexService.completeConfirmedDeletion(
                            level.getServer(), order.cargoSublevelUuid());
                } else if (!order.animalOrder()) {
                    cn.blockforge.generated.createareofreight.CargoIndexService.completeDeletion(
                            level.getServer(), order.cargoSublevelUuid());
                }
                FreightLifecycleEvents.postOrderCancelled(level, player, order, OrderCancellationReason.EXPIRED);
            }
            for (ExpiredCargoRemoval expired : removed) removeWaypoint(player, expired.order());
            player.displayClientMessage(Component.translatable(
                    "message.create_aerofreight.accepted_orders_expired", removed.size()), false);
        }
        cn.blockforge.generated.createareofreight.CargoIndexService.cleanupExpiredCargo(
                level, gameTime, maximumLifetime);
    }

    private static boolean hasExceededLifetime(long acceptedAt, long gameTime, long maximumLifetime) {
        return maximumLifetime > 0L && gameTime >= acceptedAt && gameTime - acceptedAt >= maximumLifetime;
    }

    private record ExpiredCargoRemoval(ActiveFreightOrder order,
                                       PhysicalCargoService.RemovalResult removal) {
    }

    /** Coordinate-only compatibility entry point. Internal delivery also checks the world. */
    @Deprecated
    public static boolean isDestination(ActiveFreightOrder order, BlockPos pos) {
        return order.destination().equals(pos);
    }

    public static boolean isDestination(Level level, ActiveFreightOrder order, BlockPos pos) {
        if (!order.isInDimension(level) || !order.destination().equals(pos)) return false;
        return !(level instanceof ServerLevel server) || order.routePath() == null
                || order.routePath().destinationStationId().equals(PlayerStationData.get(server).routeStationId(pos));
    }


    public static boolean hasCargoAt(Level level, BlockPos station, ActiveFreightOrder order) {
        if (!(level instanceof ServerLevel serverLevel) || !order.isInDimension(level)) {
            return false;
        }
        if (PlayerStationData.get(serverLevel).stationAt(station) != null) {
            for (PlayerStationData.PlatformView platform : PlayerStationData.get(serverLevel).platformsAt(station)) {
                if (platform.groupId() > 0 && platform.submit() && platform.positions().stream()
                        .anyMatch(platformPos -> hasCargoAtPlatform(serverLevel, platformPos, order))) {
                    return true;
                }
            }
            return false;
        }
        ServerSubLevel cargo = PHYSICAL_CARGO.findLoaded(serverLevel, order.cargoSublevelUuid());
        return cargo != null && PHYSICAL_CARGO.isInsideWildStation(
                serverLevel, cargo, stationPlatformPositions(serverLevel, station), order);
    }

    /** 已加载时返回当前位置，卸载后返回由 Sable 卸载回调保存的最后位置。 */
    public static CargoIndexService.CargoLocation currentCargoLocation(ServerLevel level, ActiveFreightOrder order) {
        return PHYSICAL_CARGO.currentLocation(level, order);
    }

    private static boolean isCargoAtDestination(ServerLevel level, ServerSubLevel cargo, BlockPos station,
                                                 ActiveFreightOrder order) {
        if (PlayerStationData.get(level).stationAt(station) != null) {
            CompoundTag userData = cargo.getUserDataTag();
            if (userData == null || !order.id().equals(userData.getString("GeneratedModOrderId"))) return false;
            cargo.updateBoundingBox();
            BoundingBox3dc bounds = cargo.boundingBox();
            if (bounds == null || cargo.isRemoved()) return false;
            return PlayerStationData.get(level).platformsAt(station).stream()
                    .filter(platform -> platform.groupId() > 0 && platform.submit())
                    .flatMap(platform -> platform.positions().stream())
                    .anyMatch(platformPos -> PHYSICAL_CARGO.coversPlatform(bounds, platformPos)
                            && PHYSICAL_CARGO.isSupported(level, bounds));
        }
        return PHYSICAL_CARGO.isInsideWildStation(
                level, cargo, stationPlatformPositions(level, station), order);
    }

    /** 交货只接受当前 Sable 物理货柜，不再回退扫描旧版静态方块阵列。 */
    public static boolean removeCargoForDelivery(ServerLevel level, ActiveFreightOrder order) {
        return PHYSICAL_CARGO.removeForDelivery(level, order);
    }
    public static OrderEconomyService.Delivery beginEconomyDelivery(ServerPlayer player, ActiveFreightOrder order,
                                                                      PreparedDelivery delivery) {
        return OrderEconomyService.beginDelivery(player, order.economySettlementId(), delivery.economyRewards());
    }

    public record PreparedDelivery(List<ItemStack> stacks, int experience, boolean late,
                                   List<OrderEconomyQuote.Line> economyRewards) {
        public PreparedDelivery(List<ItemStack> stacks, int experience, boolean late) {
            this(stacks, experience, late, List.of());
        }
        public PreparedDelivery {
            stacks = stacks.stream().map(ItemStack::copy).toList();
            economyRewards = List.copyOf(economyRewards);
        }
    }

    /** Complete extension calls and component encoding before removing any cargo or order. */
    public static PreparedDelivery tryPrepareDelivery(ServerLevel level, ActiveFreightOrder order, Player player) {
        try {
            if (!order.animalOrder()) {
                ServerSubLevel cargo = PHYSICAL_CARGO.findLoaded(level, order.cargoSublevelUuid());
                if (cargo == null) return null;
                double integrity = order.modifierOrder() ? PHYSICAL_CARGO.modifierIntegrity(level, cargo)
                        : PHYSICAL_CARGO.cargoIntegrity(cargo);
                int requiredPercent = !order.modifierOrder() && PHYSICAL_CARGO.requiresIntactCargo(cargo) ? 100 : 50;
                if (integrity < requiredPercent / 100.0D) {
                    player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_too_damaged",
                            (int) Math.floor(Math.nextUp(integrity * 100.0D)), requiredPercent)
                            .withStyle(ChatFormatting.RED), false);
                    return null;
                }
                order.setDeliveryIntegrity(integrity);
            }
            return prepareDelivery(level, order);
        } catch (RuntimeException exception) {
            com.mojang.logging.LogUtils.getLogger().error(
                    "Reward preparation failed for order {} cargo {}; delivery was not started",
                    order.id(), order.cargoSublevelUuid(), exception);
            player.displayClientMessage(Component.translatable("message.create_aerofreight.reward_preparation_failed")
                    .withStyle(ChatFormatting.RED), false);
            return null;
        }
    }

    private static PreparedDelivery prepareDelivery(ServerLevel level, ActiveFreightOrder order) {
        long now = level.getGameTime();
        boolean late = order.isLate(now);
        double timeMultiplier = 1.0D;
        if (order.express() && order.timeLimitTicks() > 0L && !late) {
            double remainingRatio = Math.max(0.0D, Math.min(1.0D,
                    (double) (order.deadline() - now) / (double) order.timeLimitTicks()));
            timeMultiplier = 1.0D + Math.min(0.5D, remainingRatio);
        }
        double integrityMultiplier = FreightOrderRules.integrityRewardMultiplier(order.deliveryIntegrity());
        final double expressMultiplier = timeMultiplier;
        var economyRewards = order.economy().rewards().stream()
                .map(line -> line.settle(expressMultiplier, integrityMultiplier)).filter(line -> line.amount() > 0).toList();
        if (integrityMultiplier == 0.0D) return new PreparedDelivery(List.of(), 0, late, economyRewards);
        OrderRewardOptions options = order.rewardOptions();
        double experienceMultiplier = order.animalRequirement() == null ? timeMultiplier
                : timeMultiplier * order.animalRequirement().dangerMultiplier();
        int experience = options.experienceEnabled() ? (int) Math.round(integrityMultiplier
                * FreightOrderRules.scaledExperience(order.payout(), experienceMultiplier, late)) : 0;
        if (!options.hasItemRewards()) return new PreparedDelivery(List.of(), experience, late, economyRewards);
        List<FreightRewards.RewardAmount> calculatedRewards = order.animalRequirement() != null
                ? FreightRewards.calculateAnimal(order.rewardPool(), order.animalRequirement(), order.rewardScalePercent(),
                        order.rewardSeed(), timeMultiplier, late, options)
                : order.modifierOrder()
                ? FreightRewards.calculateModifier(ModifierOrderSnapshot.decode(order.modifierData()), order.weight(),
                order.width(), order.height(), order.length(), order.rewardScalePercent(), order.rewardSeed(),
                timeMultiplier, late, options)
                : FreightRewards.calculate(order.rewardPool(), order.weight(), order.width(), order.height(),
                order.length(), order.rewardScalePercent(), order.rewardSeed(), timeMultiplier, late, List.of(), options);
        return new PreparedDelivery(prepareRewardStacks(calculatedRewards, integrityMultiplier, order.rewardSeed(),
                level.registryAccess()), experience, late, economyRewards);
    }

    private static List<ItemStack> prepareRewardStacks(List<FreightRewards.RewardAmount> calculatedRewards,
                                                        double integrityMultiplier, long rewardSeed,
                                                        net.minecraft.core.RegistryAccess registries) {
        List<ItemStack> prepared = new ArrayList<>();
        for (FreightRewards.RewardAmount reward : calculatedRewards) {
            int count = (int) Math.round(reward.count() * integrityMultiplier);
            if (count == 0) continue;
            List<ItemStack> stacks = RewardServices.stacks().delivery(
                    reward.itemId(), reward.presetId(), count, rewardSeed, registries);
            if (stacks.isEmpty()) {
                throw new IllegalArgumentException("Cannot construct reward item " + reward.itemId());
            }
            for (ItemStack stack : stacks) {
                if (stack == null || stack.isEmpty()) {
                    throw new IllegalArgumentException("Reward extension returned an empty stack");
                }
                // Reject invalid custom components while cargo and the accepted order still exist.
                stack.save(registries);
                prepared.add(stack.copy());
            }
        }
        return List.copyOf(prepared);
    }

    /** Compatibility entry point; internal delivery paths always pass a precomputed plan. */
    public static void finishDelivery(ServerLevel level, BlockPos station, Player player, ActiveFreightOrder order) {
        finishDelivery(level, station, player, order, prepareDelivery(level, order));
    }

    public static void finishDelivery(ServerLevel level, BlockPos station, Player player, ActiveFreightOrder order,
                                      PreparedDelivery prepared) {
        int experience = prepared.experience();
        boolean late = prepared.late();
        for (ItemStack reward : prepared.stacks()) {
            ItemStack stack = reward.copy();
            player.addItem(stack);
            if (!stack.isEmpty()) player.drop(stack, false);
        }
        if (experience > 0) player.giveExperiencePoints(experience);
        GeneratedMod.celebrate(level, station);
        if (order.modifierOrder() || order.deliveryIntegrity() < 1.0D) {
            player.displayClientMessage(Component.translatable(
                    "message.create_aerofreight.modifier_integrity",
                    (int) Math.round(order.deliveryIntegrity() * 100.0D)), false);
        }
        if (order.express() && late) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.delivery_late")
                    .withStyle(net.minecraft.ChatFormatting.RED), false);
        } else if (order.express()) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.delivery_early")
                    .withStyle(net.minecraft.ChatFormatting.GREEN), false);
        }
        String messageKey = experience == 0 ? "message.create_aerofreight.order_delivered_success"
                : prepared.stacks().isEmpty() ? "message.create_aerofreight.order_delivered_experience"
                : "message.create_aerofreight.order_delivered";
        player.displayClientMessage(Component.translatable(messageKey, experience), false);
    }

    private static void clearLegacyFields(CompoundTag data) {
        data.remove(ACTIVE_ORDER);
        data.remove(ORDER_ID);
        data.remove(CARGO_TYPE);
        data.remove(WEIGHT);
        data.remove(PAYOUT);
        data.remove(DEADLINE);
        data.remove(DESTINATION_X);
        data.remove(DESTINATION_Y);
        data.remove(DESTINATION_Z);
        data.remove(WIDTH);
        data.remove(HEIGHT);
        data.remove(LENGTH);
        data.remove(CARGO_SUBLEVEL_UUID);
    }
}
