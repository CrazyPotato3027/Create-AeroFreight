// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.item;

import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.CargoIndexService;
import cn.blockforge.generated.createareofreight.CargoLocateHighlightPayload;
import cn.blockforge.generated.createareofreight.FreightGameplayConfig;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.OrderDestinationColors;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.application.cargo.PhysicalCargoService;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.block.NearbyDispatchStationAccess;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.OrderMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** One stable compass slot per order; scrolling is exclusively a client view operation. */
public final class FreightManifestMenu extends AbstractContainerMenu {
    public static final int DELETE_BUTTON_BASE = 1000;
    public static final int DELIVER_BUTTON_BASE = 2000;
    public static final int WAYPOINT_BUTTON_BASE = 3000;
    public static final int LOCATE_BUTTON_BASE = 4000;
    public static final int NEARBY_STATION_BUTTON = 700;
    public static final int IMAGE_WIDTH = 410;
    public static final int IMAGE_HEIGHT = 371;
    public static final int CARD_LEFT = 6;
    public static final int CARD_TOP = 37;
    public static final int ORDER_VIEW_TOP = CARD_TOP - 2;
    public static final int ORDER_VIEW_BOTTOM = 261;
    public static final int CARD_WIDTH = 190;
    public static final int CARD_HEIGHT = 108;
    public static final int CARD_GAP = 4;
    public static final int CARD_ROW_HEIGHT = CARD_HEIGHT + 6;
    public static final int CARD_COLUMNS = 2;
    public static final int COMPASS_SLOT_X = 14;
    public static final int COMPASS_SLOT_Y = 17;
    public static final int INVENTORY_TOP = 279;
    public static final int HOTBAR_TOP = 337;
    public static final int INVENTORY_PANEL_LEFT = 6;
    public static final int INVENTORY_PANEL_TOP = INVENTORY_TOP - 12;
    public static final int INVENTORY_PANEL_WIDTH = 180;
    public static final int INVENTORY_PANEL_HEIGHT = IMAGE_HEIGHT - 6 - INVENTORY_PANEL_TOP;
    // Nine 18-pixel frames, centred in the panel; Slot.x starts one pixel inside a frame.
    public static final int INVENTORY_X = INVENTORY_PANEL_LEFT + (INVENTORY_PANEL_WIDTH - 9 * 18) / 2 + 1;

    private final SimpleContainer compassSlots;
    private final cn.blockforge.generated.createareofreight.application.station.StationStatisticsSync statisticsSync =
            new cn.blockforge.generated.createareofreight.application.station.StationStatisticsSync();
    private final List<ActiveFreightOrder> orders;
    private final Player player;
    private final int maxActiveOrders;
    private int viewScroll;
    private boolean bindingCompass;
    private long orderDisplayRevision;

    public FreightManifestMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, readOrders(buffer), inventory.player, readCompasses(buffer),
                buffer.readVarInt());
    }

    private FreightManifestMenu(int containerId, Inventory inventory, List<ActiveFreightOrder> orders,
                                Player player, List<ItemStack> compasses, int maxActiveOrders) {
        super(GeneratedMod.FREIGHT_MANIFEST_MENU.get(), containerId);
        this.orders = List.copyOf(orders);
        this.player = player;
        this.maxActiveOrders = maxActiveOrders;
        this.orderDisplayRevision = cn.blockforge.generated.createareofreight.infrastructure.config.ModConfigs
                .orderDisplayRevision();
        this.compassSlots = new SimpleContainer(orders.size());
        for (int i = 0; i < compasses.size() && i < orders.size(); i++) {
            this.compassSlots.setItem(i, compasses.get(i));
        }
        this.compassSlots.addListener(this::onCompassSlotsChanged);
        for (int i = 0; i < orders.size(); i++) {
            final int slotIndex = i;
            int column = i % CARD_COLUMNS;
            int row = i / CARD_COLUMNS;
            addSlot(new Slot(compassSlots, i,
                    CARD_LEFT + column * (CARD_WIDTH + CARD_GAP) + COMPASS_SLOT_X,
                    CARD_TOP + row * CARD_ROW_HEIGHT + COMPASS_SLOT_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return FreightCompassItem.isFreightCompass(stack) && liveOrder(slotIndex);
                }

                @Override public boolean mayPickup(Player player) { return liveOrder(slotIndex); }
                @Override public boolean isHighlightable() { return false; }
                @Override public boolean isActive() {
                    return !player.level().isClientSide || compassVisible(slotIndex);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        addPlayerInventory(inventory);
        if (player.level() instanceof ServerLevel) {
            bindCompasses();
        }
    }

    public static FreightManifestMenu server(int containerId, Inventory inventory, Player player) {
        if (!(player.level() instanceof ServerLevel level)) {
            throw new IllegalStateException("Freight manifest requires a server level");
        }
        List<ActiveFreightOrder> orders = DispatchStationBlock.activeOrders(level, player);
        List<ItemStack> compasses = new ArrayList<>();
        for (ActiveFreightOrder order : orders) compasses.add(order.compass());
        return new FreightManifestMenu(containerId, inventory, orders, player, compasses,
                FreightGameplayConfig.maxActiveOrders());
    }

    public static void openFor(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        for (var order : DispatchStationBlock.activeOrders(level, player)) {
            ServerLevel destinationLevel = order.isInDimension(level) ? level : level.getServer().getLevel(
                    ResourceKey.create(Registries.DIMENSION, order.orderDimension()));
            if (destinationLevel != null && StationWorldData.get(destinationLevel).excludedByStationConfig(order.destination())) {
                player.sendSystemMessage(Component.translatable("message.create_aerofreight.order_destination_config_excluded", order.id()));
            }
        }
        player.openMenu(new OrderMenuProvider(
                (containerId, inventory, menuPlayer) -> FreightManifestMenu.server(containerId, inventory, menuPlayer),
                Component.translatable("item.create_aerofreight.freight_manifest"), player.containerMenu instanceof FreightManifestMenu),
                buffer -> writeExtraData(buffer, player));
    }

    private static List<ActiveFreightOrder> readOrders(RegistryFriendlyByteBuf buffer) {
        int count = Math.max(0, buffer.readVarInt());
        List<ActiveFreightOrder> orders = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            orders.add(ActiveFreightOrder.read(buffer));
        }
        return orders;
    }

    private static List<ItemStack> readCompasses(RegistryFriendlyByteBuf buffer) {
        int count = Math.max(0, buffer.readVarInt());
        List<ItemStack> compasses = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            compasses.add(buffer.readBoolean() ? ItemStack.STREAM_CODEC.decode(buffer) : ItemStack.EMPTY);
        }
        return compasses;
    }

    public static void writeExtraData(RegistryFriendlyByteBuf buffer, Player player) {
        ServerLevel level = (ServerLevel) player.level();
        List<ActiveFreightOrder> orders = DispatchStationBlock.activeOrders(level, player);
        buffer.writeVarInt(orders.size());
        for (ActiveFreightOrder order : orders) order.write(buffer);
        buffer.writeVarInt(orders.size());
        for (ActiveFreightOrder order : orders) {
            ItemStack compass = order.compass();
            buffer.writeBoolean(!compass.isEmpty());
            if (!compass.isEmpty()) ItemStack.STREAM_CODEC.encode(buffer, compass);
        }
        buffer.writeVarInt(FreightGameplayConfig.maxActiveOrders());
    }

    private void addPlayerInventory(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9,
                        INVENTORY_X + column * 18, INVENTORY_TOP + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, INVENTORY_X + column * 18, HOTBAR_TOP));
        }
    }

    public List<ActiveFreightOrder> orders() { return orders; }
    public net.minecraft.world.Container compassContainer() { return compassSlots; }
    public List<ActiveFreightOrder> visibleOrders() { return orders; }
    public void setViewScroll(int scroll) { viewScroll = Math.max(0, scroll); }
    public boolean compassVisible(int index) {
        int y = CARD_TOP + index / CARD_COLUMNS * CARD_ROW_HEIGHT + COMPASS_SLOT_Y - viewScroll;
        return y >= ORDER_VIEW_TOP + 1 && y + 16 < ORDER_VIEW_BOTTOM;
    }
    private boolean liveOrder(int index) {
        if (index < 0 || index >= orders.size()) return false;
        if (!(player.level() instanceof ServerLevel level)) return true;
        ActiveFreightOrder expected = orders.get(index);
        return DispatchStationBlock.activeOrders(level, player).stream()
                .anyMatch(order -> order.id().equals(expected.id()) && order.acceptedAt() == expected.acceptedAt());
    }
    public int maxActiveOrders() { return maxActiveOrders; }

    @Override
    public void broadcastChanges() {
        if (player instanceof ServerPlayer viewer) statisticsSync.sync(viewer, false);
        if (player instanceof ServerPlayer serverPlayer) {
            long currentRevision = cn.blockforge.generated.createareofreight.infrastructure.config.ModConfigs
                    .orderDisplayRevision();
            if (currentRevision != orderDisplayRevision) {
                orderDisplayRevision = currentRevision;
                reopen(serverPlayer);
                return;
            }
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer)) return false;
        syncCompasses(player);
        int actionIndex = id >= LOCATE_BUTTON_BASE ? id - LOCATE_BUTTON_BASE
                : id >= WAYPOINT_BUTTON_BASE ? id - WAYPOINT_BUTTON_BASE
                : id >= DELIVER_BUTTON_BASE ? id - DELIVER_BUTTON_BASE : id - DELETE_BUTTON_BASE;
        if (id != NEARBY_STATION_BUTTON && !liveOrder(actionIndex)) return false;
        List<ActiveFreightOrder> visible = visibleOrders();
        if (id >= DELETE_BUTTON_BASE && id < DELETE_BUTTON_BASE + visible.size()) {
            int local = id - DELETE_BUTTON_BASE;
            ActiveFreightOrder order = visible.get(local);
            ItemStack compass = compassSlots.getItem(local).copy();
            if (DispatchStationBlock.deleteActiveOrder(player, order.id())) {
                FreightCompassItem.clearIfOrder(compass, player.getUUID(), order.id());
                if (!compass.isEmpty()) player.getInventory().placeItemBackInInventory(compass);
                reopen(serverPlayer);
                return true;
            }
        }
        if (id >= DELIVER_BUTTON_BASE && id < DELIVER_BUTTON_BASE + visible.size()) {
            int local = id - DELIVER_BUTTON_BASE;
            ActiveFreightOrder order = visible.get(local);
            ItemStack compass = compassSlots.getItem(local).copy();
            boolean delivered = DispatchStationBlock.deliverActiveOrder(player, order.id(), order.destination());
            if (delivered) {
                FreightCompassItem.clearIfOrder(compass, player.getUUID(), order.id());
                if (!compass.isEmpty()) player.getInventory().placeItemBackInInventory(compass);
                reopen(serverPlayer);
            }
            return delivered;
        }
        if (id >= WAYPOINT_BUTTON_BASE && id < WAYPOINT_BUTTON_BASE + visible.size()) {
            ActiveFreightOrder order = visible.get(id - WAYPOINT_BUTTON_BASE);
            return DispatchStationBlock.createWaypoint(serverPlayer, order.id());
        }
        if (id >= LOCATE_BUTTON_BASE && id < LOCATE_BUTTON_BASE + visible.size()) {
            ActiveFreightOrder order = visible.get(id - LOCATE_BUTTON_BASE);
            ServerLevel level = serverPlayer.serverLevel();
            CargoIndexService.CargoLocation location = DispatchStationBlock.currentCargoLocation(level, order);
            if (location == null) {
                serverPlayer.displayClientMessage(Component.translatable(
                        "message.create_aerofreight.cargo_location_unavailable", order.id()), false);
                return true;
            }
            BlockPos cargoPosition = location.position();
            String translation = location.lastKnown()
                    ? "message.create_aerofreight.cargo_last_location"
                    : "message.create_aerofreight.cargo_location";
            serverPlayer.displayClientMessage(Component.translatable(translation, order.id(),
                    location.dimension().toString(), cargoPosition.getX(), cargoPosition.getY(),
                    cargoPosition.getZ()), false);
            if (!location.lastKnown() && level.dimension().location().equals(location.dimension())
                    && serverPlayer.connection.hasChannel(CargoLocateHighlightPayload.TYPE)) {
                var cargo = PhysicalCargoService.INSTANCE.findLoaded(level, order.cargoSublevelUuid());
                if (cargo != null) {
                    var colors = OrderDestinationColors.forDestinations(orders().stream()
                            .map(ActiveFreightOrder::destination).toList());
                    int color = colors.getOrDefault(order.destination(), OrderDestinationColors.borderColor(order.destination()));
                    PacketDistributor.sendToPlayer(serverPlayer,
                            new CargoLocateHighlightPayload(location.dimension(), cargo.getUniqueId(), color));
                }
            }
            return true;
        }
        if (id == NEARBY_STATION_BUTTON) {
            return NearbyDispatchStationAccess.openNearest(serverPlayer);
        }
        return false;
    }

    private void reopen(ServerPlayer player) {
        syncCompasses(player);
        openFor(player);
    }

    private void syncCompasses(Player player) {
        if (!(player.level() instanceof ServerLevel level)) return;
        List<ActiveFreightOrder> current = DispatchStationBlock.activeOrders(level, player);
        List<ActiveFreightOrder> visible = visibleOrders();
        java.util.Map<String, Integer> slotByOrder = new java.util.HashMap<>();
        for (int i = 0; i < visible.size(); i++) slotByOrder.put(visible.get(i).id(), i);
        for (ActiveFreightOrder currentOrder : current) {
            Integer i = slotByOrder.get(currentOrder.id());
            if (i != null && visible.get(i).acceptedAt() == currentOrder.acceptedAt())
                currentOrder.setCompass(compassSlots.getItem(i));
        }
        DispatchStationBlock.saveActiveOrders(level, player, current);
    }

    private void bindCompasses() {
        if (bindingCompass || !(player.level() instanceof ServerLevel level)) return;
        bindingCompass = true;
        try {
            boolean changed = false;
            java.util.Map<String, Long> live = new java.util.HashMap<>();
            for (ActiveFreightOrder order : DispatchStationBlock.activeOrders(level, player))
                live.put(order.id(), order.acceptedAt());
            List<ActiveFreightOrder> visible = visibleOrders();
            for (int i = 0; i < visible.size(); i++) {
                if (!java.util.Objects.equals(live.get(visible.get(i).id()), visible.get(i).acceptedAt())) continue;
                ItemStack compass = compassSlots.getItem(i);
                if (!FreightCompassItem.isFreightCompass(compass)) continue;
                BlockPosTarget.bind(level, player, compass, visible.get(i));
                changed = true;
            }
            if (changed) {
                syncCompasses(player);
                broadcastChanges();
            }
        } finally {
            bindingCompass = false;
        }
    }

    private void onCompassSlotsChanged(net.minecraft.world.Container container) {
        if (container == compassSlots) bindCompasses();
    }

    @Override
    public void slotsChanged(net.minecraft.world.Container container) {
        super.slotsChanged(container);
        onCompassSlotsChanged(container);
    }

    @Override
    public void removed(Player player) {
        cn.blockforge.generated.createareofreight.application.reward.RewardDetailsService.close(this, player);
        if (player instanceof ServerPlayer) {
            bindCompasses();
            syncCompasses(player);
            compassSlots.clearContent();
        }
        super.removed(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || index < orders.size()) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            if (FreightCompassItem.isFreightCompass(stack) && moveItemStackTo(stack, 0, orders.size(), false)) {
                if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
                return stack.copy();
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) { return !player.isRemoved(); }

    private static final class BlockPosTarget {
        private static void bind(ServerLevel level, Player player, ItemStack compass, ActiveFreightOrder order) {
            ServerLevel destinationLevel = order.orderDimension() == null ? level : level.getServer().getLevel(
                    net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                            order.orderDimension()));
            if (destinationLevel == null) return;
            BlockPos target = DispatchStationBlock.stationCorePosition(destinationLevel, order.destination());
            FreightCompassItem.bind(destinationLevel, player, compass, order, target);
        }
    }
}
