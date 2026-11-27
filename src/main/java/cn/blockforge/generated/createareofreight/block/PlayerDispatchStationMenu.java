// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerOrderSyncPayload;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.item.FreightManifestMenu;
import cn.blockforge.generated.createareofreight.infrastructure.network.AcceptedOrderMapPoints;
import cn.blockforge.generated.createareofreight.infrastructure.network.ReturnOrderOrigins;
import cn.blockforge.generated.createareofreight.infrastructure.network.StationDeliveryOrder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 玩家配送站正面菜单；访客可使用订单页，站点管理页仅向绑定者开放。 */
public final class PlayerDispatchStationMenu extends AbstractContainerMenu {
    public static final int MODE_ORDERS = 0;
    public static final int MODE_SUBMISSIONS = 1;
    public static final int MODE_FRIENDS = 2;
    public static final int FRIENDS_BUTTON = 904;
    public static final int FRIEND_CARD_BUTTON = 950;
    public static final int FRIEND_TOGGLE_BASE = 951;
    public static final int FRIEND_DELETE_BASE = 3000;
    public static final int MY_ORDERS_BUTTON = 905;
    public static final int CLEAR_PLATFORM_CARGO_BUTTON = 906;
    public static final int DELETE_ORDER_BUTTON_BASE = 5000;
    static final int MAX_DELIVERY_ORDERS = StationWorldData.MAX_SYNC_ORDERS;

    private final ContainerLevelAccess access;
    private final cn.blockforge.generated.createareofreight.application.station.StationStatisticsSync statisticsSync =
            new cn.blockforge.generated.createareofreight.application.station.StationStatisticsSync();
    private final BlockPos stationPos;
    private final UUID stationOwner;
    private final String stationOwnerName;
    private final Level level;
    private final Player menuPlayer;
    private final boolean remoteAccess;
    private long lastOrderSyncTick = Long.MIN_VALUE;
    private long lastOrderSyncSignature = Long.MIN_VALUE;
    private ReturnOrderOrigins returnOrderOrigins = ReturnOrderOrigins.EMPTY;
    private List<AcceptedOrderMapPoints> acceptedMapPoints = List.of();
    private final int mode;
    private List<PlayerStationData.StationOrderView> orders;
    private final List<StationDeliveryOrder> deliverableOrders;
    private List<PlayerStationData.SubmissionView> submissions;
    private List<PlayerStationData.FriendView> friends;
    private final List<PlayerStationData.PlatformView> platforms;
    private final List<PlayerStationData.GroupView> groups;
    private boolean generate;
    private boolean channelOpen;
    private boolean platformClearHandled;
    private final int[] generationSeconds = new int[1];
    private final int[] assignedPlatformNumbers = new int[StationWorldData.MAX_GENERATED_ORDERS];

    public PlayerDispatchStationMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, buffer.readBlockPos(), buffer.readUUID(), buffer.readUtf(32), buffer.readVarInt(),
                readOrders(buffer), readDeliveryOrders(buffer), readSubmissions(buffer), readFriends(buffer),
                readPlatforms(buffer), readGroups(buffer), buffer.readBoolean(), buffer.readBoolean(),
                buffer.readVarInt(), buffer.readBoolean(), inventory.player.level());
        this.returnOrderOrigins = ReturnOrderOrigins.read(buffer);
        if (mode == MODE_ORDERS) this.acceptedMapPoints = AcceptedOrderMapPoints.read(buffer);
    }

    private PlayerDispatchStationMenu(int containerId, Inventory inventory, BlockPos stationPos, UUID stationOwner,
                                      String stationOwnerName, int mode,
                                      List<PlayerStationData.StationOrderView> orders,
                                      List<StationDeliveryOrder> deliverableOrders,
                                      List<PlayerStationData.SubmissionView> submissions,
                                      List<PlayerStationData.FriendView> friends,
                                      List<PlayerStationData.PlatformView> platforms,
                                      List<PlayerStationData.GroupView> groups,
                                      boolean generate, boolean channelOpen, int generationSeconds,
                                      boolean remoteAccess, Level level) {
        super(GeneratedMod.PLAYER_DISPATCH_STATION_MENU.get(), containerId);
        this.stationPos = stationPos.immutable();
        this.stationOwner = stationOwner;
        this.stationOwnerName = stationOwnerName;
        this.level = level;
        this.mode = mode;
        this.menuPlayer = inventory.player;
        if (!level.isClientSide) {
            this.returnOrderOrigins = ReturnOrderOrigins.fromPersistentData(menuPlayer.getPersistentData(), menuPlayer.level().dimension().location());
        }
        this.remoteAccess = remoteAccess;
        this.access = ContainerLevelAccess.create(level, stationPos);
        this.orders = List.copyOf(orders);
        this.deliverableOrders = List.copyOf(deliverableOrders);
        this.submissions = List.copyOf(submissions);
        this.friends = List.copyOf(friends);
        this.platforms = List.copyOf(platforms);
        this.groups = List.copyOf(groups);
        this.generate = generate;
        this.channelOpen = channelOpen;
        this.generationSeconds[0] = generationSeconds;
        for (int i = 0; i < this.orders.size() && i < assignedPlatformNumbers.length; i++) {
            assignedPlatformNumbers[i] = this.orders.get(i).order().assignedPlatformNumber();
        }
        addDataSlot(DataSlot.shared(this.generationSeconds, 0));
        for (int i = 0; i < assignedPlatformNumbers.length; i++) addDataSlot(DataSlot.shared(assignedPlatformNumbers, i));
    }

    public static PlayerDispatchStationMenu server(int containerId, Inventory inventory, Level level, BlockPos pos, int mode) {
        return server(containerId, inventory, level, pos, mode, false);
    }

    public static PlayerDispatchStationMenu server(int containerId, Inventory inventory, Level level,
                                                   BlockPos pos, int mode, boolean remoteAccess) {
        if (!(level instanceof ServerLevel serverLevel)) throw new IllegalStateException("Server level required");
        if (mode != MODE_ORDERS && mode != MODE_SUBMISSIONS && mode != MODE_FRIENDS) {
            throw new IllegalArgumentException("Invalid player station menu mode");
        }
        PlayerStationData data = PlayerStationData.get(serverLevel);
        if (data.stationAt(pos) == null || (mode != MODE_ORDERS && !data.isOwner(pos, inventory.player.getUUID()))) {
            throw new IllegalStateException("Owner required");
        }
        return create(containerId, inventory, serverLevel, pos, mode, remoteAccess);
    }

    private static PlayerDispatchStationMenu create(int id, Inventory inventory, ServerLevel level,
                                                    BlockPos pos, int mode, boolean remoteAccess) {
        PlayerStationData data = PlayerStationData.get(level);
        PlayerStationData.StationView station = data.stationAt(pos);
        return new PlayerDispatchStationMenu(id, inventory, pos,
                station == null ? new UUID(0L, 0L) : station.owner(),
                station == null ? "未知玩家" : data.stationOwnerName(level, pos), mode,
                data.ordersAt(pos, level.getGameTime()), mode == MODE_ORDERS
                        ? PlayerDispatchStationBlock.deliverySnapshot(level, pos, inventory.player.getUUID()) : List.of(),
                data.submissionsAt(pos), data.friendsAt(pos), data.platformsAt(level, pos), data.groupsAt(pos),
                station != null && station.generate(), station != null && station.channelOpen(),
                data.generationRemainingSeconds(pos, level.getGameTime()), remoteAccess, level);
    }

    void writeExtraData(RegistryFriendlyByteBuf buffer) {
        ServerLevel serverLevel = (ServerLevel) level;
        BlockPos pos = stationPos;
        Player player = menuPlayer;
        PlayerStationData data = PlayerStationData.get(serverLevel);
        buffer.writeBlockPos(pos);
        PlayerStationData.StationView station = data.stationAt(pos);
        buffer.writeUUID(station == null ? new UUID(0L, 0L) : station.owner());
        buffer.writeUtf(station == null ? "未知玩家" : data.stationOwnerName(serverLevel, pos), 32);
        buffer.writeVarInt(mode);
        List<PlayerStationData.StationOrderView> orders = data.ordersAt(pos, level.getGameTime());
        buffer.writeVarInt(orders.size());
        for (var order : orders) order.order().write(buffer);
        writeDeliveryOrders(buffer, deliverableOrders);
        boolean ownerView = station != null && station.owner().equals(player.getUUID());
        List<PlayerStationData.SubmissionView> submissions = ownerView ? data.submissionsAt(pos) : List.of();
        buffer.writeVarInt(submissions.size());
        for (var submission : submissions) {
            buffer.writeUUID(submission.submitter());
            buffer.writeUtf(submission.name(), 32);
            buffer.writeVarLong(submission.realTimeMillis());
            buffer.writeBoolean(submission.hasRealTime());
        }
        List<PlayerStationData.FriendView> friends = ownerView ? data.friendsAt(pos) : List.of();
        buffer.writeVarInt(friends.size());
        for (var friend : friends) {
            buffer.writeBlockPos(friend.position());
            buffer.writeUUID(friend.owner());
            buffer.writeUtf(friend.ownerName(), 32);
            buffer.writeVarInt(friend.distance());
            buffer.writeBoolean(friend.active());
        }
        List<PlayerStationData.PlatformView> platforms = data.platformsAt(serverLevel, pos);
        buffer.writeVarInt(platforms.size());
        for (var platform : platforms) {
            buffer.writeBlockPos(platform.position());
            buffer.writeVarInt(platform.number());
            buffer.writeVarInt(platform.claimStatus());
            buffer.writeBoolean(platform.generate());
            buffer.writeBoolean(platform.submit());
            buffer.writeVarInt(platform.groupId());
            buffer.writeVarInt(platform.positions().size());
            for (BlockPos platformPos : platform.positions()) buffer.writeBlockPos(platformPos);
        }
        List<PlayerStationData.GroupView> groups = data.groupsAt(pos);
        buffer.writeVarInt(groups.size());
        for (var group : groups) {
            buffer.writeVarInt(group.id());
            buffer.writeUtf(group.name(), 24);
            buffer.writeVarInt(group.size());
            buffer.writeBoolean(group.defaultName());
        }
        buffer.writeBoolean(station != null && station.generate());
        buffer.writeBoolean(station == null || station.channelOpen());
        buffer.writeVarInt(data.generationRemainingSeconds(pos, level.getGameTime()));
        buffer.writeBoolean(remoteAccess);
        ReturnOrderOrigins.fromPersistentData(player.getPersistentData(), player.level().dimension().location()).write(buffer);
        if (mode == MODE_ORDERS) AcceptedOrderMapPoints.write(buffer, player.getPersistentData(), level.dimension().location());
    }

    private static List<PlayerStationData.StationOrderView> readOrders(RegistryFriendlyByteBuf b) {
        int n = Math.min(b.readVarInt(), StationWorldData.MAX_GENERATED_ORDERS);
        List<PlayerStationData.StationOrderView> result = new ArrayList<>();
        for (int i = 0; i < n; i++) result.add(new PlayerStationData.StationOrderView(StationWorldData.FreightOrder.read(b)));
        return result;
    }

    private static void writeDeliveryOrders(RegistryFriendlyByteBuf buffer, List<StationDeliveryOrder> orders) {
        int count = Math.min(orders.size(), MAX_DELIVERY_ORDERS);
        buffer.writeVarInt(count);
        for (int i = 0; i < count; i++) orders.get(i).write(buffer);
    }

    private static List<StationDeliveryOrder> readDeliveryOrders(RegistryFriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_DELIVERY_ORDERS) {
            throw new io.netty.handler.codec.DecoderException("Invalid station delivery list size: " + count);
        }
        List<StationDeliveryOrder> orders = new ArrayList<>(count);
        for (int i = 0; i < count; i++) orders.add(StationDeliveryOrder.read(buffer));
        return List.copyOf(orders);
    }

    private static List<PlayerStationData.SubmissionView> readSubmissions(RegistryFriendlyByteBuf b) {
        int n = Math.min(b.readVarInt(), 128);
        List<PlayerStationData.SubmissionView> result = new ArrayList<>();
        for (int i = 0; i < n; i++) result.add(new PlayerStationData.SubmissionView(
                b.readUUID(), b.readUtf(32), b.readVarLong(), b.readBoolean()));
        return result;
    }

    private static List<PlayerStationData.FriendView> readFriends(RegistryFriendlyByteBuf b) {
        int n = Math.min(b.readVarInt(), PlayerStationData.MAX_FRIEND_STATIONS);
        List<PlayerStationData.FriendView> result = new ArrayList<>();
        for (int i = 0; i < n; i++) result.add(new PlayerStationData.FriendView(
                b.readBlockPos(), b.readUUID(), b.readUtf(32), b.readVarInt(), b.readBoolean()));
        return result;
    }

    private static List<PlayerStationData.PlatformView> readPlatforms(RegistryFriendlyByteBuf b) {
        int n = Math.min(b.readVarInt(), PlayerStationData.MAX_PLATFORMS);
        List<PlayerStationData.PlatformView> result = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            BlockPos anchor = b.readBlockPos();
            int number = b.readVarInt();
            int claimStatus = b.readVarInt();
            boolean generate = b.readBoolean();
            boolean submit = b.readBoolean();
            int groupId = b.readVarInt();
            int positionCount = Math.min(b.readVarInt(), 10000);
            List<BlockPos> positions = new ArrayList<>();
            for (int j = 0; j < positionCount; j++) positions.add(b.readBlockPos());
            result.add(new PlayerStationData.PlatformView(anchor, number, generate, submit, groupId, claimStatus, positions));
        }
        return result;
    }

    private static List<PlayerStationData.GroupView> readGroups(RegistryFriendlyByteBuf b) {
        int n = Math.min(b.readVarInt(), 32);
        List<PlayerStationData.GroupView> result = new ArrayList<>();
        for (int i = 0; i < n; i++) result.add(new PlayerStationData.GroupView(
                b.readVarInt(), b.readUtf(24), 0, 0, 0, 0, true, true, b.readVarInt(), b.readBoolean()));
        return result;
    }

    public int mode() { return mode; }
    public BlockPos stationPos() { return stationPos; }
    public String stationOwnerName() { return stationOwnerName; }
    public boolean canManageStation() { return stationOwner.equals(menuPlayer.getUUID()); }
    public List<PlayerStationData.StationOrderView> orders() { return orders; }
    public List<StationDeliveryOrder> deliverableOrders() { return deliverableOrders; }
    public List<AcceptedOrderMapPoints> acceptedMapPoints() { return acceptedMapPoints; }
    public boolean isReturnOrder(BlockPos destination) { return returnOrderOrigins.matches(destination); }
    public void updateReturnOrderOrigins(ReturnOrderOrigins origins) { this.returnOrderOrigins = origins; }
    public List<PlayerStationData.SubmissionView> submissions() { return submissions; }
    public List<PlayerStationData.FriendView> friends() { return friends; }
    public List<PlayerStationData.PlatformView> platforms() { return platforms; }
    public List<PlayerStationData.GroupView> groups() { return groups; }
    public boolean generate() { return generate; }
    public boolean channelOpen() { return channelOpen; }
    public int generationSeconds() { return generationSeconds[0]; }
    public int assignedPlatformNumber(int index) {
        return index >= 0 && index < assignedPlatformNumbers.length ? assignedPlatformNumbers[index] : -1;
    }
    public int platformButtonId(int orderIndex, int platformNumber) { return 1000 + orderIndex * 128 + platformNumber + 1; }

    public void updateOrdersSnapshot(net.minecraft.nbt.CompoundTag snapshot) {
        List<PlayerStationData.StationOrderView> updated = new ArrayList<>();
        net.minecraft.nbt.ListTag tags = snapshot.getList("Orders", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < tags.size() && i < StationWorldData.MAX_GENERATED_ORDERS; i++) {
            updated.add(new PlayerStationData.StationOrderView(StationWorldData.FreightOrder.loadFromNetwork(
                    tags.getCompound(i), level.registryAccess())));
        }
        this.orders = List.copyOf(updated);
        this.generate = snapshot.getBoolean("Generate");
        this.channelOpen = snapshot.getBoolean("ChannelOpen");
        this.generationSeconds[0] = snapshot.getInt("GenerationSeconds");
        for (int i = 0; i < assignedPlatformNumbers.length; i++) {
            assignedPlatformNumbers[i] = i < orders.size() ? orders.get(i).order().assignedPlatformNumber() : -1;
        }
    }

    private net.minecraft.nbt.CompoundTag orderSnapshot(PlayerStationData data, ServerLevel level,
                                                        List<PlayerStationData.StationOrderView> currentOrders) {
        net.minecraft.nbt.CompoundTag snapshot = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.ListTag tags = new net.minecraft.nbt.ListTag();
        for (var order : currentOrders) tags.add(order.order().saveForNetwork(level.registryAccess()));
        snapshot.put("Orders", tags);
        var station = data.stationAt(stationPos);
        snapshot.putBoolean("Generate", station != null && station.generate());
        snapshot.putBoolean("ChannelOpen", station == null || station.channelOpen());
        snapshot.putInt("GenerationSeconds", data.generationRemainingSeconds(stationPos, level.getGameTime()));
        return snapshot;
    }

    /** 订单数量很少，用不可变业务字段计算签名，避免未变化时重复构建整份 NBT。 */
    private long orderSyncSignature(PlayerStationData data,
                                    List<PlayerStationData.StationOrderView> currentOrders) {
        long signature = cn.blockforge.generated.createareofreight.infrastructure.config.ModConfigs
                .orderDisplayRevision();
        for (var view : currentOrders) {
            StationWorldData.FreightOrder order = view.order();
            signature = 31L * signature + order.id().hashCode();
            signature = 31L * signature + Long.hashCode(order.createdAt());
            signature = 31L * signature + order.assignedPlatformNumber();
            signature = 31L * signature + order.destination().hashCode();
            signature = 31L * signature + order.modifierData().hashCode();
        }
        var station = data.stationAt(stationPos);
        signature = 31L * signature + (station != null && station.generate() ? 1L : 0L);
        signature = 31L * signature + (station == null || station.channelOpen() ? 1L : 0L);
        return signature;
    }

    @Override public void broadcastChanges() {
        long gameTime = level == null ? Long.MIN_VALUE : level.getGameTime();
        if (level instanceof ServerLevel serverLevel && gameTime % 20L == 0L && gameTime != lastOrderSyncTick) {
            lastOrderSyncTick = gameTime;
            if (mode == MODE_ORDERS && menuPlayer instanceof ServerPlayer viewer) {
                returnOrderOrigins = returnOrderOrigins.sync(viewer, containerId, stationPos);
            }
            PlayerStationData data = PlayerStationData.get(serverLevel);
            this.generationSeconds[0] = data.generationRemainingSeconds(stationPos, gameTime);
            List<PlayerStationData.StationOrderView> currentOrders = data.ordersAt(stationPos, gameTime);
            long signature = orderSyncSignature(data, currentOrders);
            if (signature != lastOrderSyncSignature) {
                lastOrderSyncSignature = signature;
                net.minecraft.nbt.CompoundTag snapshot = orderSnapshot(data, serverLevel, currentOrders);
                this.updateOrdersSnapshot(snapshot);
                if (menuPlayer instanceof ServerPlayer serverPlayer) {
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(serverPlayer,
                            new PlayerOrderSyncPayload(stationPos, generationSeconds[0], generate, snapshot));
                }
            }
        }
        if (menuPlayer instanceof ServerPlayer viewer) statisticsSync.sync(viewer, false);
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(player.level() instanceof ServerLevel level)) return false;
        PlayerStationData data = PlayerStationData.get(level);
        if (PlayerDispatchStationBlock.isOnPhysicalStructure(level, stationPos)) {
            PlayerDispatchStationBlock.denyPhysicalStructure(player);
            return false;
        }
        boolean ownerView = data.isOwner(stationPos, player.getUUID());
        if (data.stationAt(stationPos) == null || (mode != MODE_ORDERS && !ownerView)) return false;
        if (id == MY_ORDERS_BUTTON && mode == MODE_ORDERS) {
            FreightManifestMenu.openFor(serverPlayer);
            return true;
        }
        if (id == 900) { PlayerDispatchStationBlock.openMenu(serverPlayer, stationPos, MODE_ORDERS, remoteAccess); return true; }
        if (ownerView && id == 902) { PlayerDispatchStationBlock.openMenu(serverPlayer, stationPos, MODE_SUBMISSIONS, remoteAccess); return true; }
        if (ownerView && id == FRIENDS_BUTTON) { PlayerDispatchStationBlock.openMenu(serverPlayer, stationPos, MODE_FRIENDS, remoteAccess); return true; }
        if (ownerView && id == 903 && mode == MODE_ORDERS) { data.toggleChannel(stationPos); return true; }
        if (ownerView && id == CLEAR_PLATFORM_CARGO_BUTTON && mode == MODE_ORDERS) {
            if (platformClearHandled) return true;
            platformClearHandled = true;
            if (!DispatchStationBlock.arePlayerStationPlatformChunksLoaded(level, stationPos)) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        "message.create_aerofreight.clear_player_platform_cargo.unloaded"), false);
                reopen(serverPlayer, MODE_ORDERS);
                return true;
            }
            DispatchStationBlock.ClearPlatformResult result =
                    DispatchStationBlock.clearPlayerStationPlatforms(level, stationPos);
            player.displayClientMessage(result.cargos() == 0
                    ? net.minecraft.network.chat.Component.translatable(
                    "message.create_aerofreight.clear_player_platform_cargo.empty")
                    : net.minecraft.network.chat.Component.translatable(
                    "message.create_aerofreight.clear_player_platform_cargo.success",
                    result.cargos(), result.orders()), false);
            reopen(serverPlayer, MODE_ORDERS);
            return true;
        }
        if (ownerView && mode == MODE_FRIENDS && id == FRIEND_CARD_BUTTON) {
            ItemStack card = data.createFriendshipCard(level, stationPos);
            if (!serverPlayer.getInventory().add(card)) serverPlayer.drop(card, false);
            // 本菜单不含玩家背包槽，背包变更不会随容器广播同步；主动广播背包容器，
            // 让友谊卡在点击的瞬间就出现在玩家物品栏里，而不是等关闭界面后才显示。
            serverPlayer.inventoryMenu.broadcastChanges();
            serverPlayer.playSound(net.minecraft.sounds.SoundEvents.ITEM_PICKUP, 0.4f, 1.0f);
            return true;
        }
        if (ownerView && mode == MODE_FRIENDS && id >= FRIEND_TOGGLE_BASE
                && id < FRIEND_TOGGLE_BASE + PlayerStationData.MAX_FRIEND_STATIONS) {
            data.toggleFriend(stationPos, id - FRIEND_TOGGLE_BASE);
            reopen(serverPlayer, MODE_FRIENDS);
            return true;
        }
        if (ownerView && mode == MODE_FRIENDS && id >= FRIEND_DELETE_BASE
                && id < FRIEND_DELETE_BASE + PlayerStationData.MAX_FRIEND_STATIONS) {
            data.removeFriend(stationPos, id - FRIEND_DELETE_BASE);
            reopen(serverPlayer, MODE_FRIENDS);
            return true;
        }
        int deleteIndex = id - DELETE_ORDER_BUTTON_BASE;
        if (ownerView && mode == MODE_ORDERS && deleteIndex >= 0 && deleteIndex < orders.size()) {
            PlayerStationData.StationOrderView snapshot = orders.get(deleteIndex);
            PlayerStationData.StationOrderView current = data.orderAt(stationPos, deleteIndex, level.getGameTime());
            if (current != null && current.order().id().equals(snapshot.order().id())
                    && current.order().createdAt() == snapshot.order().createdAt()
                    && data.removeOrder(stationPos, snapshot.order().id())) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        "message.create_aerofreight.station_order_deleted", snapshot.order().id()), false);
            }
            reopen(serverPlayer, MODE_ORDERS);
            return true;
        }
        if (mode == MODE_ORDERS && id >= 0 && id < orders.size()) {
            // 待接订单可能因远端平台失效而被清理，旧界面的下标不能指向另一张订单。
            PlayerStationData.StationOrderView snapshot = orders.get(id);
            PlayerStationData.StationOrderView current = data.orderAt(stationPos, id, level.getGameTime());
            if (current == null || !current.id().equals(snapshot.id())
                    || current.order().createdAt() != snapshot.order().createdAt()
                    || !current.order().economy().equals(snapshot.order().economy())
                    || !current.order().destination().equals(snapshot.order().destination())) {
                reopen(serverPlayer, MODE_ORDERS);
                return true;
            }
            boolean accepted = PlayerDispatchStationBlock.acceptOrder(serverPlayer, stationPos, id);
            if (accepted) reopen(serverPlayer, MODE_ORDERS);
            return true;
        }
        if (mode == MODE_ORDERS && id >= 100 && id < 100 + deliverableOrders.size()) {
            if (!stillValid(serverPlayer)) return false;
            PlayerDispatchStationBlock.submitOrderFromMenu(serverPlayer, stationPos, deliverableOrders.get(id - 100));
            reopen(serverPlayer, MODE_ORDERS);
            return true;
        }
        if (mode == MODE_ORDERS && id >= 1000 && id < 1000 + StationWorldData.MAX_GENERATED_ORDERS * 128) {
            int packed = id - 1000;
            int orderIndex = packed / 128;
            int platformNumber = packed % 128 - 1;
            if (orderIndex < orders.size() && data.assignOrderPlatform(stationPos, orderIndex, platformNumber, level.getGameTime())) {
                assignedPlatformNumbers[orderIndex] = platformNumber;
                return true;
            }
        }
        return false;
    }

    private void reopen(ServerPlayer player, int targetMode) {
        PlayerDispatchStationBlock.openMenu(player, stationPos, targetMode, remoteAccess);
    }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
    @Override public void removed(Player player) {
        cn.blockforge.generated.createareofreight.application.reward.RewardDetailsService.close(this, player);
        super.removed(player);
    }
    @Override public boolean stillValid(Player player) {
        return player.level().hasChunkAt(stationPos)
                && (player.level().getBlockState(stationPos).is(GeneratedMod.PLAYER_DISPATCH_STATION.get())
                    || mode == MODE_SUBMISSIONS && RouteDispatchStationBlock.isPlayerDedicatedLineStation(
                            player.level().getBlockState(stationPos)))
                && (remoteAccess ? NearbyDispatchStationAccess.isWithinHorizontalRange(player, stationPos)
                : player.distanceToSqr(stationPos.getX() + .5, stationPos.getY() + .5, stationPos.getZ() + .5) <= 64.0)
                && (!(player.level() instanceof ServerLevel level)
                || (!PlayerDispatchStationBlock.isOnPhysicalStructure(level, stationPos)
                && PlayerStationData.get(level).stationAt(stationPos) != null
                && (mode == MODE_ORDERS || PlayerStationData.get(level).isOwner(stationPos, player.getUUID()))));
    }
}
