// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.item.FreightManifestMenu;
import cn.blockforge.generated.createareofreight.infrastructure.network.AcceptedOrderMapPoints;
import cn.blockforge.generated.createareofreight.infrastructure.network.ReturnOrderOrigins;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/** 配送站订单面板的服务端菜单状态。 */
public final class DispatchStationMenu extends AbstractContainerMenu {
    public static final int MY_ORDERS_BUTTON = 900;
    public static final int CLEAR_PLATFORM_CARGO_BUTTON = 901;
    public static final int DELETE_ORDER_BUTTON_BASE = 5000;
    private final ContainerLevelAccess access;
    private final cn.blockforge.generated.createareofreight.application.station.StationStatisticsSync statisticsSync =
            new cn.blockforge.generated.createareofreight.application.station.StationStatisticsSync();
    private final BlockPos stationPos;
    private final Level level;
    private final Player menuPlayer;
    private final List<StationWorldData.FreightOrder> orders;
    private final List<ActiveFreightOrder> deliverableOrders;
    private final boolean remoteAccess;
    private final int[] generationSeconds = new int[1];
    private boolean platformClearHandled;
    private long orderDisplayRevision;
    private ReturnOrderOrigins returnOrderOrigins = ReturnOrderOrigins.EMPTY;
    private List<AcceptedOrderMapPoints> acceptedMapPoints = List.of();
    private long lastReturnOriginSyncTick = Long.MIN_VALUE;

    public DispatchStationMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, buffer.readBlockPos(), readOrders(buffer), readActiveOrders(buffer),
                buffer.readVarInt(), buffer.readBoolean(), inventory.player);
        this.returnOrderOrigins = ReturnOrderOrigins.read(buffer);
        this.acceptedMapPoints = AcceptedOrderMapPoints.read(buffer);
    }

    private DispatchStationMenu(int containerId, Inventory inventory, BlockPos stationPos,
                                List<StationWorldData.FreightOrder> orders,
                                List<ActiveFreightOrder> deliverableOrders, int generationSeconds,
                                boolean remoteAccess, Player menuPlayer) {
        super(GeneratedMod.DISPATCH_STATION_MENU.get(), containerId);
        this.stationPos = stationPos.immutable();
        this.menuPlayer = menuPlayer;
        this.level = menuPlayer.level();
        if (!level.isClientSide) {
            this.returnOrderOrigins = ReturnOrderOrigins.fromPersistentData(menuPlayer.getPersistentData(), menuPlayer.level().dimension().location());
        }
        this.access = ContainerLevelAccess.create(this.level,
                DispatchStationBlock.stationCorePosition(this.level, this.stationPos));
        this.orders = List.copyOf(orders);
        this.deliverableOrders = List.copyOf(deliverableOrders);
        this.remoteAccess = remoteAccess;
        this.orderDisplayRevision = cn.blockforge.generated.createareofreight.infrastructure.config.ModConfigs
                .orderDisplayRevision();
        this.generationSeconds[0] = generationSeconds;
        addDataSlot(DataSlot.shared(this.generationSeconds, 0));
    }

    public static DispatchStationMenu server(int containerId, Inventory inventory, Level level, BlockPos stationPos) {
        return server(containerId, inventory, level, stationPos, false);
    }

    public static DispatchStationMenu server(int containerId, Inventory inventory, Level level,
                                             BlockPos stationPos, boolean remoteAccess) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
            throw new IllegalStateException("Dispatch station menu requires a server level");
        }
        Player player = inventory.player;
        StationWorldData data = StationWorldData.get(serverLevel);
        data.onOrdersGuiOpened(serverLevel, stationPos);
        data.maintainOrders(serverLevel);
        List<StationWorldData.FreightOrder> orders = data.ordersAt(stationPos, level.getGameTime());
        List<ActiveFreightOrder> deliverable = DispatchStationBlock.activeOrders(serverLevel, player).stream()
                .filter(order -> DispatchStationBlock.isDestination(level, order, stationPos))
                .filter(order -> order.animalOrder() || DispatchStationBlock.hasCargoAt(level, stationPos, order))
                .toList();
        int generationSeconds = data.generationRemainingSeconds(stationPos, level.getGameTime());
        DispatchStationMenu menu = new DispatchStationMenu(containerId, inventory, stationPos, orders, deliverable,
                generationSeconds, remoteAccess, inventory.player);
        menu.awaitingInitialOrders = data.initialOrdersPending(stationPos);
        return menu;
    }

    public static void writeExtraData(RegistryFriendlyByteBuf buffer, Level level, BlockPos stationPos, Player player) {
        writeExtraData(buffer, level, stationPos, player, false);
    }

    public static void writeExtraData(RegistryFriendlyByteBuf buffer, Level level, BlockPos stationPos,
                                      Player player, boolean remoteAccess) {
        buffer.writeBlockPos(stationPos);
        net.minecraft.server.level.ServerLevel serverLevel = (net.minecraft.server.level.ServerLevel) level;
        StationWorldData data = StationWorldData.get(serverLevel);
        data.onOrdersGuiOpened(serverLevel, stationPos);
        data.maintainOrders(serverLevel);
        List<StationWorldData.FreightOrder> orders = data.ordersAt(stationPos, level.getGameTime());
        buffer.writeVarInt(orders.size());
        for (StationWorldData.FreightOrder order : orders) {
            order.write(buffer);
        }
        List<ActiveFreightOrder> deliverable = DispatchStationBlock.activeOrders((net.minecraft.server.level.ServerLevel) level, player).stream()
                .filter(order -> DispatchStationBlock.isDestination(level, order, stationPos)
                        && (order.animalOrder() || DispatchStationBlock.hasCargoAt(level, stationPos, order)))
                .toList();
        buffer.writeVarInt(deliverable.size());
        for (ActiveFreightOrder order : deliverable) {
            order.write(buffer);
        }
        buffer.writeVarInt(data.generationRemainingSeconds(stationPos, level.getGameTime()));
        buffer.writeBoolean(remoteAccess);
        ReturnOrderOrigins.fromPersistentData(player.getPersistentData(), player.level().dimension().location()).write(buffer);
        AcceptedOrderMapPoints.write(buffer, player.getPersistentData(), level.dimension().location());
    }

    private static List<StationWorldData.FreightOrder> readOrders(RegistryFriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        List<StationWorldData.FreightOrder> orders = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            orders.add(StationWorldData.FreightOrder.read(buffer));
        }
        return orders;
    }

    private static List<ActiveFreightOrder> readActiveOrders(RegistryFriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        List<ActiveFreightOrder> orders = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            orders.add(ActiveFreightOrder.read(buffer));
        }
        return orders;
    }

    public List<StationWorldData.FreightOrder> orders() { return orders; }
    public List<ActiveFreightOrder> deliverableOrders() { return deliverableOrders; }
    public List<AcceptedOrderMapPoints> acceptedMapPoints() { return acceptedMapPoints; }
    public BlockPos stationPos() { return stationPos; }
    public int generationSeconds() { return generationSeconds[0]; }
    public boolean isReturnOrder(BlockPos destination) { return returnOrderOrigins.matches(destination); }
    public void updateReturnOrderOrigins(ReturnOrderOrigins origins) { this.returnOrderOrigins = origins; }

    private boolean awaitingInitialOrders;

    @Override
    public void broadcastChanges() {
        if (menuPlayer instanceof net.minecraft.server.level.ServerPlayer viewer) statisticsSync.sync(viewer, false);
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            long gameTime = serverLevel.getGameTime();
            if (gameTime % 20L == 0L && gameTime != lastReturnOriginSyncTick
                    && menuPlayer instanceof net.minecraft.server.level.ServerPlayer viewer) {
                lastReturnOriginSyncTick = gameTime;
                returnOrderOrigins = returnOrderOrigins.sync(viewer, containerId, stationPos);
            }
            StationWorldData data = StationWorldData.get(serverLevel);
            data.maintainOrders(serverLevel);
            generationSeconds[0] = data.generationRemainingSeconds(stationPos, serverLevel.getGameTime());
            if (awaitingInitialOrders && gameTime % 20L == 0L
                    && menuPlayer instanceof net.minecraft.server.level.ServerPlayer viewer
                    && viewer.containerMenu == this) {
                var current = data.ordersAt(stationPos, gameTime);
                if (!current.stream().map(StationWorldData.FreightOrder::id).toList()
                        .equals(orders.stream().map(StationWorldData.FreightOrder::id).toList())) {
                    reopen(viewer);
                    return;
                }
                awaitingInitialOrders = data.initialOrdersPending(stationPos);
            }
            long currentRevision = cn.blockforge.generated.createareofreight.infrastructure.config.ModConfigs
                    .orderDisplayRevision();
            if (currentRevision != orderDisplayRevision
                    && menuPlayer instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                orderDisplayRevision = currentRevision;
                reopen(serverPlayer);
                return;
            }
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == MY_ORDERS_BUTTON && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            FreightManifestMenu.openFor(serverPlayer);
            return true;
        }
        if (id == CLEAR_PLATFORM_CARGO_BUTTON
                && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            if (platformClearHandled) return true;
            platformClearHandled = true;
            DispatchStationBlock.ClearPlatformResult result =
                    DispatchStationBlock.clearWildStationPlatform(serverLevel, stationPos);
            player.displayClientMessage(result.cargos() == 0
                    ? net.minecraft.network.chat.Component.translatable(
                    "message.create_aerofreight.clear_platform_cargo.empty")
                    : net.minecraft.network.chat.Component.translatable(
                    "message.create_aerofreight.clear_platform_cargo.success",
                    result.cargos(), result.orders()), false);
            reopen(serverPlayer);
            return true;
        }
        int deleteIndex = id - DELETE_ORDER_BUTTON_BASE;
        if (deleteIndex >= 0 && deleteIndex < orders.size()
                && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            StationWorldData data = StationWorldData.get(serverLevel);
            data.maintainOrders(serverLevel);
            StationWorldData.FreightOrder snapshot = orders.get(deleteIndex);
            StationWorldData.FreightOrder current = data.orderAt(stationPos, deleteIndex, serverLevel.getGameTime());
            if (current != null && current.id().equals(snapshot.id())
                    && current.createdAt() == snapshot.createdAt()
                    && data.removeOrder(stationPos, snapshot.id())) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        "message.create_aerofreight.station_order_deleted", snapshot.id()), false);
            }
            reopen(serverPlayer);
            return true;
        }
        if (id >= 0 && id < orders.size()) {
            if (!(player.level() instanceof net.minecraft.server.level.ServerLevel level)) {
                return false;
            }
            StationWorldData data = StationWorldData.get(level);
            data.maintainOrders(level);
            StationWorldData.FreightOrder current = data.orderAt(stationPos, id, level.getGameTime());
            StationWorldData.FreightOrder snapshot = orders.get(id);
            if (current == null || !current.id().equals(snapshot.id())
                    || current.createdAt() != snapshot.createdAt()
                    || !current.economy().equals(snapshot.economy()) || !current.destination().equals(snapshot.destination())) {
                if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                    reopen(serverPlayer);
                }
                return true;
            }
            boolean accepted = DispatchStationBlock.acceptOrder(player, stationPos, id);
            if (accepted && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                reopen(serverPlayer);
            }
            return accepted;
        }
        int deliveryIndex = id - 100;
        if (deliveryIndex >= 0 && deliveryIndex < deliverableOrders.size()) {
            boolean delivered = DispatchStationBlock.deliverActiveOrder(player, deliverableOrders.get(deliveryIndex).id(), stationPos);
            if (delivered && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                reopen(serverPlayer);
            }
            return delivered;
        }
        return false;
    }

    private void reopen(net.minecraft.server.level.ServerPlayer player) {
        DispatchStationBlock.openMenu(player, stationPos, remoteAccess);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override public void removed(Player player) {
        cn.blockforge.generated.createareofreight.application.reward.RewardDetailsService.close(this, player);
        super.removed(player);
    }

    @Override
    public boolean stillValid(Player player) {
        if (remoteAccess) {
            BlockPos corePos = DispatchStationBlock.stationCorePosition(player.level(), stationPos);
            return player.level().hasChunkAt(corePos)
                    && player.level().getBlockState(corePos).is(GeneratedMod.DISPATCH_STATION.get())
                    && NearbyDispatchStationAccess.isWithinHorizontalRange(player, corePos);
        }
        if (!stillValid(access, player, GeneratedMod.DISPATCH_STATION.get())) {
            return false;
        }
        BlockPos corePos = DispatchStationBlock.stationCorePosition(player.level(), stationPos);
        return player.level().getBlockState(corePos).is(GeneratedMod.DISPATCH_STATION.get())
                && player.distanceToSqr(corePos.getX() + 0.5, corePos.getY() + 0.5, corePos.getZ() + 0.5) <= 64.0;
    }
}
