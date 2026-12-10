// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.infrastructure.persistence.GuardedSavedData;

import cn.blockforge.generated.createareofreight.bootstrap.CargoServices;

import cn.blockforge.generated.createareofreight.bootstrap.OrderServices;
import cn.blockforge.generated.createareofreight.application.station.StationSpatialIndex;
import cn.blockforge.generated.createareofreight.application.station.StationOrderSchedule;
import cn.blockforge.generated.createareofreight.application.station.PlatformIntegritySchedule;
import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import cn.blockforge.generated.createareofreight.application.order.OrderPoolService;
import cn.blockforge.generated.createareofreight.application.order.CargoTemplateResolver;
import cn.blockforge.generated.createareofreight.application.order.OrderDestinationGeometry;
import cn.blockforge.generated.createareofreight.block.CargoAssembly;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationBlock;
import cn.blockforge.generated.createareofreight.modifier.ModifierOrderSnapshot;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.FreightDataVersions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** 玩家配送站的所有权、平台登记、订单和提交记录。 */
public final class PlayerStationData extends SavedData {
    private static final String DATA_ID = "generated_mod_player_stations";
    public static final int MAX_PLATFORMS = 64;
    public static final int MAX_REGISTERED_PLATFORMS = 8;
    public static final int MAX_FRIEND_STATIONS = 64;
    /** 玩家配送站订单目的地必须与来源站保持至少 100 格水平距离。 */
    /** Compatibility constant; live rules use OrderDestinationDistanceConfig. */
    @Deprecated
    public static final int MIN_DESTINATION_DISTANCE = 100;
    @Deprecated
    public static final int FRIEND_MIN_DISTANCE = 100;
    public static final int FRIEND_DESTINATION_WEIGHT_PERCENT = 60;
    private static final int DESTINATION_GRID_SIZE = 32;
    /** 玩家配送站未接取订单生成上限；不限制玩家承接中的订单数量。 */
    public static final int MAX_GENERATED_ORDERS = 8;
    public static final int MAX_CONSECUTIVE_DESTINATIONS = StationWorldData.MAX_CONSECUTIVE_DESTINATIONS;
    @Deprecated
    public static final int MAX_ORDERS = 256;
    /** 玩家配送站新订单生成间隔：5 分钟。 */
    public static final long ORDER_INTERVAL = 20L * 60L * 5L;
    private static final long ORDER_RETRY_INTERVAL = 20L * 30L;
    private final List<StationRecord> stations = new ArrayList<>();
    public static final int DISPLAY_DELIVERIES = 1;
    public static final int DISPLAY_LIKES = 2;
    public static final int DISPLAY_ANNOUNCEMENT = 4;
    // Runtime-only coalesced notifications; persistence has no Create dependency.
    private final Map<BlockPos, Integer> displayChanges = new java.util.LinkedHashMap<>();
    private final StationSpatialIndex<StationRecord> stationIndex =
            new StationSpatialIndex<>(DESTINATION_GRID_SIZE, station -> station.position);
    /** 每次服务端运行为词条长途/专线范围各预热一次，解析仍受全局后台预算约束。 */
    private final Set<RouteDiscoveryRequest> modifierRouteDiscoveryRequests = new HashSet<>();
    private static final int ORDER_MAINTENANCE_BUDGET = 8;
    private final Set<StationRecord> loadedOrderStations = new HashSet<>();
    private final StationOrderSchedule<StationRecord> orderMaintenance = new StationOrderSchedule<>();
    private static final int PLATFORM_CHECK_BUDGET = 16;
    private final PlatformIntegritySchedule<StationRecord, PlatformRecord> platformChecks =
            new PlatformIntegritySchedule<>();
    /** 合并同一 tick 的收货条件变更；只在变更时清理内存中的待接订单，不读取远端区块。 */
    private long routeStationRevision;
    private final Set<BlockPos> receivingPlatformChanges = new HashSet<>();

    public static PlayerStationData get(ServerLevel level) {
        return GuardedSavedData.get(level.getDataStorage(), DATA_ID, PlayerStationData::new, PlayerStationData::load);
    }

    public static PlayerStationData load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        FreightDataVersions.requireSupportedSavedData(tag, DATA_ID);
        PlayerStationData data = new PlayerStationData();
        ListTag entries = tag.getList("Stations", Tag.TAG_COMPOUND);
        Set<BlockPos> loadedPositions = new HashSet<>();
        for (int i = 0; i < entries.size(); i++) {
            StationRecord station = StationRecord.load(entries.getCompound(i));
            // 兼容旧版重复写入的站点记录，保留首次登记的状态，避免平台列表整体重复。
            if (loadedPositions.add(station.position)) {
                data.addStationRecord(station);
                if (!entries.getCompound(i).hasUUID("StationId")
                        || !entries.getCompound(i).contains("DeliveredCargoCount", Tag.TAG_LONG)) data.setDirty();
            }
        }
        return data;
    }

    /** 跨全部维度统计所有者已绑定的玩家配送站；只在玩家尝试放置核心时调用。 */
    public static int stationCount(MinecraftServer server, UUID owner) {
        int count = 0;
        for (ServerLevel level : server.getAllLevels()) {
            count += get(level).stationCount(owner);
        }
        return count;
    }

    public static boolean canRegisterStation(MinecraftServer server, UUID owner) {
        int limit = PlayerStationLimitConfig.maxPlayerDispatchStations();
        if (limit <= 0) return true;
        return PlayerStationLimitPolicy.canRegister(stationCount(server, owner), limit);
    }

    private int stationCount(UUID owner) {
        int count = 0;
        for (StationRecord station : stations) {
            if (station.owner.equals(owner)) count++;
        }
        return count;
    }

    public void registerStation(ServerLevel level, BlockPos pos, UUID owner) {
        registerStation(level, pos, owner, false);
    }

    private static final UUID PUBLIC_STATION_OWNER = new UUID(0L, 0L);

    public void registerRouteStation(ServerLevel level, BlockPos pos) {
        registerStation(level, pos, PUBLIC_STATION_OWNER, true);
    }

    public void registerPlayerRouteStation(ServerLevel level, BlockPos pos, UUID owner) {
        registerStation(level, pos, owner, true);
    }

    private void registerStation(ServerLevel level, BlockPos pos, UUID owner, boolean routeStation) {
        BlockPos immutable = pos.immutable();
        StationRecord existing = recordAt(immutable);
        if (existing != null) {
            // 右键已登记核心或方块重复触发放置回调时只复用原记录，绝不新增平台列表。
            boolean duplicateRemoved = stations.removeIf(candidate -> candidate != existing
                    && candidate.position.equals(immutable));
            if (duplicateRemoved) setDirty();
            return;
        }
        StationRecord record = new StationRecord(immutable, owner);
        record.routeStation = routeStation;
        record.routePlatformsPending = routeStation && PUBLIC_STATION_OWNER.equals(owner);
        record.nextOrderTick = level.getGameTime() + ORDER_INTERVAL;
        addStationRecord(record);
        if (routeStation) routeStationRevision++;
        if (!routeStation && level.hasChunkAt(immutable)) {
            loadedOrderStations.add(record);
            orderMaintenance.schedule(record, level.getGameTime());
        }
        setDirty();
    }

    public long routeStationRevision() { return routeStationRevision; }

    public UUID routeStationId(BlockPos pos) {
        StationRecord record = recordAt(pos);
        return record != null && record.routeStation ? record.stationId : null;
    }

    public boolean routeStationNeedsPlatformScan(BlockPos pos) {
        StationRecord record = recordAt(pos);
        return record == null || record.routeStation && record.routePlatformsPending;
    }

    public void routePlatformChanged(ServerLevel level, BlockPos platform) {
        platformBlockChanged(platform);
        for (StationRecord record : nearbyStations(platform, PLATFORM_SCAN_RADIUS)) {
            if (!record.routeStation || !PUBLIC_STATION_OWNER.equals(record.owner) || !inPlatformScanRange(record.position, platform)) continue;
            if (!record.routePlatformsPending) {
                record.routePlatformsPending = true;
                setDirty();
            }
            cn.blockforge.generated.createareofreight.bootstrap.StationServices.registrations()
                    .queueRouteStation(level, record.position);
        }
    }

    public boolean isPublicRouteStation(BlockPos pos) {
        return isPublicRouteStation(recordAt(pos));
    }

    private static boolean isPublicRouteStation(StationRecord record) {
        return record != null && record.routeStation && (record.channelOpen || PUBLIC_STATION_OWNER.equals(record.owner));
    }

    public boolean canUseRouteStation(BlockPos pos, UUID lineOwner) {
        return canUseRouteStation(recordAt(pos), lineOwner);
    }

    private static boolean canUseRouteStation(StationRecord record, UUID lineOwner) {
        return isPublicRouteStation(record) || record != null && record.routeStation && record.owner.equals(lineOwner);
    }

    public List<BlockPos> routeStationsIn(int minX, int minZ, int maxX, int maxZ, int limit) {
        return routeStationsIn(minX, minZ, maxX, maxZ, limit, null);
    }

    public List<BlockPos> routeStationsIn(int minX, int minZ, int maxX, int maxZ, int limit, UUID lineOwner) {
        return findRouteStations(minX, minZ, maxX, maxZ, limit, station -> canUseRouteStation(station, lineOwner));
    }

    public List<BlockPos> publicPlayerRouteStationsIn(int minX, int minZ, int maxX, int maxZ, int limit) {
        return findRouteStations(minX, minZ, maxX, maxZ, limit, station -> isPublicRouteStation(station)
                && !PUBLIC_STATION_OWNER.equals(station.owner));
    }

    private List<BlockPos> findRouteStations(int minX, int minZ, int maxX, int maxZ, int limit, Predicate<StationRecord> eligible) {
        BlockPos center = new BlockPos((minX + maxX) / 2, 0, (minZ + maxZ) / 2);
        int radius = (Math.max(maxX - minX, maxZ - minZ) + 1) / 2;
        return nearbyStations(center, radius).stream()
                .filter(station -> station.position.getX() >= minX
                        && station.position.getX() <= maxX && station.position.getZ() >= minZ && station.position.getZ() <= maxZ)
                .filter(eligible)
                .limit(limit).map(station -> station.position).toList();
    }

    public StationView stationAt(BlockPos pos) {
        StationRecord station = recordAt(pos);
        return station == null ? null : station.view();
    }

    public boolean registerFriend(BlockPos targetStation, UUID owner, String ownerName, BlockPos friendPosition) {
        StationRecord record = recordAt(targetStation);
        StationRecord friend = recordAt(friendPosition);
        if (record == null || friend == null || friend.position.equals(targetStation) || owner == null
                || !friend.owner.equals(owner)) return false;
        if (record.friends.stream().anyMatch(entry -> entry.position.equals(friendPosition))) return false;
        if (record.friends.size() >= MAX_FRIEND_STATIONS) return false;
        record.friends.add(new FriendRecord(friend.position, owner, ownerName, false));
        setDirty();
        return true;
    }

    public List<FriendView> friendsAt(BlockPos stationPos) {
        StationRecord record = recordAt(stationPos);
        if (record == null) return List.of();
        return record.friends.stream().map(friend -> friend.view(stationPos)).toList();
    }

    public boolean toggleFriend(BlockPos stationPos, int index) {
        StationRecord record = recordAt(stationPos);
        if (record == null || index < 0 || index >= record.friends.size()) return false;
        FriendRecord friend = record.friends.get(index);
        friend.active = !friend.active;
        setDirty();
        return true;
    }

    public boolean removeFriend(BlockPos stationPos, int index) {
        StationRecord record = recordAt(stationPos);
        if (record == null || index < 0 || index >= record.friends.size()) return false;
        record.friends.remove(index);
        setDirty();
        return true;
    }

    public ItemStack createFriendshipCard(ServerLevel level, BlockPos stationPos) {
        return cn.blockforge.generated.createareofreight.item.FriendshipCardItem.create(level, stationPos);
    }

    public List<StationView> stationsNear(BlockPos pos, int radius) {
        long maxDistance = (long) radius * radius;
        return nearbyStations(pos, radius).stream()
                .filter(station -> station.position.distSqr(pos) <= maxDistance)
                .map(StationRecord::view)
                .toList();
    }

    /** 通过空间桶返回水平半径内的玩家站点；高度差不影响远程访问判定。 */
    public List<StationView> stationsNearHorizontal(BlockPos pos, int radius) {
        long maxDistance = (long) radius * radius;
        return nearbyStations(pos, radius).stream()
                .filter(station -> {
                    long dx = (long) station.position.getX() - pos.getX();
                    long dz = (long) station.position.getZ() - pos.getZ();
                    return dx * dx + dz * dz <= maxDistance;
                })
                .map(StationRecord::view)
                .toList();
    }

    private StationRecord recordAt(BlockPos pos) {
        return stationIndex.at(pos);
    }

    private void addStationRecord(StationRecord station) {
        stationIndex.add(station);
        stations.add(station);
        indexPlatformChunks(station);
        receivingPlatformChanges.add(station.position);
    }

    private boolean removeStationRecord(ServerLevel level, BlockPos pos) {
        StationRecord station = recordAt(pos);
        if (station == null) return false;
        stationIndex.remove(station);
        if (station.routeStation) routeStationRevision++;
        displayChanged(pos, DISPLAY_DELIVERIES | DISPLAY_LIKES | DISPLAY_ANNOUNCEMENT);
        stations.removeIf(candidate -> candidate.position.equals(pos));
        platformChecks.remove(station);
        loadedOrderStations.remove(station);
        orderMaintenance.cancel(station);
        modifierRouteDiscoveryRequests.removeIf(request -> request.source().equals(pos));
        StationWorldData.get(level).forgetDiscoverySource(level, pos);
        receivingPlatformChanges.add(pos.immutable());
        return true;
    }

    public boolean isOwner(BlockPos pos, UUID owner) {
        StationRecord record = recordAt(pos);
        return record != null && !PUBLIC_STATION_OWNER.equals(record.owner) && record.owner.equals(owner);
    }

    public String announcementAt(BlockPos pos) {
        StationRecord record = recordAt(pos);
        return record == null ? "" : record.announcement;
    }

    public boolean setAnnouncement(BlockPos pos, String announcement) {
        StationRecord record = recordAt(pos);
        if (record == null) return false;
        String normalized = announcement == null ? "" : announcement;
        if (record.announcement.equals(normalized)) return true;
        record.announcement = normalized;
        displayChanged(pos, DISPLAY_ANNOUNCEMENT);
        setDirty();
        return true;
    }

    public boolean setAnnouncement(BlockPos pos, String announcement, boolean showLikes, boolean showDeliveries) {
        if (!setAnnouncement(pos, announcement)) return false;
        StationRecord record = recordAt(pos);
        if (record.showLikes != showLikes || record.showDeliveries != showDeliveries) {
            record.showLikes = showLikes;
            record.showDeliveries = showDeliveries;
            setDirty();
        }
        return true;
    }

    public boolean showAnnouncementLikes(BlockPos pos) {
        StationRecord record = recordAt(pos);
        return record != null && record.showLikes;
    }

    public boolean showAnnouncementDeliveries(BlockPos pos) {
        StationRecord record = recordAt(pos);
        return record != null && record.showDeliveries;
    }

    public long deliveredCargoCount(BlockPos pos) {
        StationRecord record = recordAt(pos);
        return record == null ? 0 : record.deliveredCargoCount;
    }

    public long likeCount(BlockPos pos) {
        StationRecord record = recordAt(pos);
        return record == null ? 0 : record.likeCount;
    }

    public record DisplayCounters(UUID stationId, long deliveries, long likes) {}

    public DisplayCounters displayCountersAt(BlockPos pos) {
        StationRecord record = recordAt(pos);
        return record == null ? null : new DisplayCounters(record.stationId, record.deliveredCargoCount, record.likeCount);
    }

    public Map<BlockPos, Integer> takeDisplayChanges(int limit) {
        if (displayChanges.isEmpty()) return Map.of();
        Map<BlockPos, Integer> result = new java.util.LinkedHashMap<>();
        var iterator = displayChanges.entrySet().iterator();
        while (iterator.hasNext() && result.size() < limit) {
            var entry = iterator.next();
            result.put(entry.getKey(), entry.getValue());
            iterator.remove();
        }
        return result;
    }

    private void displayChanged(BlockPos pos, int mask) {
        // Overflow falls back to the link's periodic comparison; counters are never discarded.
        if (displayChanges.size() >= 4096 && !displayChanges.containsKey(pos)) return;
        displayChanges.merge(pos.immutable(), mask, (previous, added) -> previous | added);
    }

    public StationStatistics statisticsAt(ServerLevel level, BlockPos pos) {
        StationRecord record = recordAt(pos);
        return record == null ? null : new StationStatistics(record.position, record.stationId, record.owner,
                stationOwnerName(level, pos), record.deliveredCargoCount, record.likeCount,
                record.showLikes, record.showDeliveries,
                record.announcement.isBlank() ? "" : PlayerStationAnnouncementConfig.publishableText(record.announcement));
    }

    /** Must be called on the server thread after the shared player cooldown has been checked. */
    public boolean addLike(BlockPos pos, UUID expectedStationId, UUID liker) {
        StationRecord record = recordAt(pos);
        if (record == null || !record.stationId.equals(expectedStationId) || record.owner.equals(liker)
                || record.likeCount == Long.MAX_VALUE) return false;
        record.likeCount++;
        displayChanged(pos, DISPLAY_LIKES);
        setDirty();
        return true;
    }

    /** 玩家配送站被拆除后解除登记，避免旧位置永久绑定原所有者。 */
    public void removeStation(ServerLevel level, BlockPos pos) {
        if (removeStationRecord(level, pos)) {
            setDirty();
        }
    }

    public void removeUnclaimedOrdersTo(BlockPos destination) {
        boolean changed = false;
        for (StationRecord station : stations) {
            changed |= station.orders.removeIf(order -> !order.friendOrder() && order.destination().equals(destination));
        }
        if (changed) setDirty();
    }

    public List<StationOrderView> ordersAt(BlockPos pos, long gameTime) {
        StationRecord record = recordAt(pos);
        if (record == null) {
            return List.of();
        }
        OrderPoolService.expire(record.orders, gameTime);
        return record.orders.stream().map(StationOrderView::new).toList();
    }

    public StationOrderView orderAt(BlockPos pos, int index, long gameTime) {
        StationRecord record = recordAt(pos);
        if (record == null) {
            return null;
        }
        OrderPoolService.expire(record.orders, gameTime);
        return index >= 0 && index < record.orders.size() ? new StationOrderView(record.orders.get(index)) : null;
    }

    public boolean removeOrder(BlockPos pos, String id) {
        StationRecord record = recordAt(pos);
        if (record == null) {
            return false;
        }
        boolean removed = OrderPoolService.removeById(record.orders, id);
        if (removed) {
            setDirty();
        }
        return removed;
    }

    public int generationRemainingSeconds(BlockPos pos, long gameTime) {
        StationRecord record = recordAt(pos);
        if (record == null || !record.generate || record.orders.size() >= MAX_GENERATED_ORDERS) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, (record.nextOrderTick - gameTime + 19L) / 20L));
    }

    /** 订单券刷新：普通券使用任意已登记玩家配送站，特殊券仅生成自定义模板订单。 */
    public boolean refreshWithTicket(ServerLevel level, BlockPos stationPos, boolean special) {
        return refreshWithTicketTemplate(level, stationPos, null, special);
    }

    /** 绑定后的自定义订单券只生成指定的特殊模板，不再进行随机抽取。 */
    public boolean refreshWithCustomTicket(ServerLevel level, BlockPos stationPos, String templateId) {
        if (templateId == null || templateId.isBlank()) return false;
        FreightOrdersConfig.OrderTemplate template = SpecialFreightOrdersConfig.templates().stream()
                .filter(candidate -> templateId.equals(candidate.id()))
                .findFirst().orElse(null);
        if (template == null || template.fixedDestination() != null
                && !isConfiguredStationDestination(level, template.fixedDestination())) return false;
        return refreshWithTicketTemplate(level, stationPos, template, true);
    }

    /** 词条券生成独立订单；票券中的词条已确认，订单保存完整快照。 */
    public boolean refreshWithModifierTicket(ServerLevel level, BlockPos stationPos,
                                             ModifierOrderSnapshot snapshot) {
        if (snapshot == null || !snapshot.confirmed() || !snapshot.isValidCombination()
                || PlayerDispatchStationBlock.isOnPhysicalStructure(level, stationPos)) return false;
        StationRecord record = recordAt(stationPos);
        if (record == null || record.routeStation) return false;
        OrderPoolService.expire(record.orders, level.getGameTime());
        if (record.orders.size() >= MAX_GENERATED_ORDERS) return false;
        ModifierOrderSnapshot.Attributes attributes = snapshot.attributes();
        if (!hasPlatformForCargo(stationPos, -1, attributes.width(), attributes.length())) return false;
        BlockPos destination = attributes.longHaul()
                ? chooseLongHaulDestination(level, record, attributes.width(), attributes.length())
                : attributes.dedicatedLine()
                ? chooseDedicatedLineDestination(level, record, attributes.width(), attributes.length())
                : chooseOrderDestination(level, record, attributes.width(), attributes.length());
        if (destination == null || destination.equals(stationPos)) return false;
        if (!CargoAssembly.hasValidModifierTemplate(level, snapshot)) return false;
        StationWorldData.FreightOrder order = StationWorldData.FreightOrder.createModifier(
                level, stationPos, destination, snapshot);
        record.orders.add(isActiveFriendDestination(record, destination) ? order.withFriend(true) : order);
        recordDestination(record, destination);
        noteOrderPoolChanged(level, record);
        setDirty();
        return true;
    }

    private boolean refreshWithTicketTemplate(ServerLevel level, BlockPos stationPos,
                                              FreightOrdersConfig.OrderTemplate selected,
                                              boolean special) {
        if (PlayerDispatchStationBlock.isOnPhysicalStructure(level, stationPos)) return false;
        StationRecord record = recordAt(stationPos);
        if (record == null || record.routeStation) return false;
        OrderPoolService.expire(record.orders, level.getGameTime());
        if (record.orders.size() >= MAX_GENERATED_ORDERS) return false;
        var allowed = CargoPlacementConfig.atStation(level, stationPos);
        int[] fallback = playerCargoDimensions(level, stationPos, allowed);
        FreightOrdersConfig.OrderTemplate template = selected;
        if (template == null) {
            template = special ? chooseSpecialTicketTemplate(level, allowed, fallback)
                    : chooseOrderTemplate(level, record, allowed, fallback);
        }
        if (template == null) return false;
        FreightOrdersConfig.ResolvedCargoTemplate cargo = template.resolveCargoTemplate(level.random, fallback, allowed);
        if (cargo == null) return false;
        int[] cargoSize = cargo.dimensions();
        if (cargoSize == null || !hasPlatformForCargo(stationPos, -1, cargoSize[0], cargoSize[2])) return false;
        BlockPos destination = chooseTemplateDestination(level, record, template,
                cargoSize[0], cargoSize[2], special);
        if (destination == null || destination.equals(stationPos)
                || !special && !isValidTemplateDestination(level, record, template, destination,
                cargoSize[0], cargoSize[2])) return false;
        StationWorldData.FreightOrder generatedOrder = StationWorldData.FreightOrder.createPlayer(level, stationPos, destination,
                cargoSize[0], cargoSize[1], cargoSize[2], template,
                special ? OrderTemplateSource.SPECIAL : OrderTemplateSource.NORMAL, cargo.file());
        record.orders.add(isActiveFriendDestination(record, destination)
                ? generatedOrder.withFriend(true) : generatedOrder);
        recordDestination(record, destination);
        noteOrderPoolChanged(level, record);
        setDirty();
        return true;
    }

    private FreightOrdersConfig.OrderTemplate chooseSpecialTicketTemplate(ServerLevel level, Predicate<String> allowed,
                                                                          int[] fallback) {
        var candidates = SpecialFreightOrdersConfig.templates().stream()
                .filter(template -> !template.ticketRefreshDisabled())
                .filter(template -> CargoTemplateResolver.canResolve(template, allowed, fallback))
                .filter(template -> template.fixedDestination() == null
                        || isConfiguredStationDestination(level, template.fixedDestination()))
                .toList();
        return FreightOrdersConfig.select(level.random, candidates);
    }

    /** 创造模式调试工具使用：立即生成一单，但不突破配送站自身的订单池上限。 */
    public boolean forceGenerateOrder(ServerLevel level, BlockPos stationPos) {
        if (PlayerDispatchStationBlock.isOnPhysicalStructure(level, stationPos)) return false;
        StationRecord record = recordAt(stationPos);
        if (record == null || record.routeStation) return false;
        OrderPoolService.expire(record.orders, level.getGameTime());
        // 调试刷新只处理当前玩家站点，不触发其他站点的维护。
        // 满栏时只在确认目的地和货柜规格后替换最旧订单。
        StationWorldData.FreightOrder generatedOrder = createNaturalOrder(level, record);
        if (generatedOrder == null) return false;
        OrderPoolService.makeRoomForOne(record.orders, MAX_GENERATED_ORDERS);
        record.orders.add(generatedOrder);
        recordDestination(record, generatedOrder.destination());
        record.nextOrderTick = level.getGameTime() + ORDER_INTERVAL;
        record.refill.reset(record.nextOrderTick);
        noteOrderPoolChanged(level, record);
        setDirty();
        return true;
    }

    public boolean toggleChannel(BlockPos pos) {
        StationRecord record = recordAt(pos);
        if (record == null) return false;
        record.channelOpen = !record.channelOpen;
        if (record.routeStation) routeStationRevision++;
        receivingPlatformChanges.add(record.position);
        setDirty();
        return record.channelOpen;
    }

    /** 玩家配送站平台扫描固定为核心下方地板的水平 65×65 方形区域。 */
    public static final int PLATFORM_SCAN_RADIUS = 32;

    public int radius(BlockPos pos) {
        return PLATFORM_SCAN_RADIUS;
    }

    private static boolean inPlatformScanRange(BlockPos stationPos, BlockPos platformPos) {
        BlockPos center = stationPos.below();
        return platformPos.getY() == center.getY()
                && Math.abs(platformPos.getX() - center.getX()) <= PLATFORM_SCAN_RADIUS
                && Math.abs(platformPos.getZ() - center.getZ()) <= PLATFORM_SCAN_RADIUS;
    }

    private static ComponentScan scanComponent(ServerLevel level, BlockPos start, java.util.function.Predicate<BlockPos> inRange) {
        Set<BlockPos> component = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        component.add(start.immutable());
        queue.add(start.immutable());
        boolean reachesOutsideRange = false;
        while (!queue.isEmpty()) {
            BlockPos current = queue.removeFirst();
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos next = current.relative(direction);
                if (!level.getBlockState(next).is(GeneratedMod.FREIGHT_PLATFORM.get())) continue;
                if (!inRange.test(next)) {
                    reachesOutsideRange = true;
                    continue;
                }
                if (component.add(next.immutable())) queue.addLast(next.immutable());
            }
        }
        List<BlockPos> positions = new ArrayList<>(component);
        positions.sort(Comparator.comparingInt((BlockPos position) -> position.getX())
                .thenComparingInt(position -> position.getZ()));
        return new ComponentScan(positions, reachesOutsideRange);
    }

    /** 扫描水平范围，并把每一片四向相连的货运平台地板登记为一个完整平台。 */
    public int scanPlatforms(ServerLevel level, BlockPos stationPos) {
        return scanPlatforms(level, stationPos, List.of());
    }

    public int scanRoutePlatforms(ServerLevel level, BlockPos stationPos,
                                  List<net.minecraft.world.level.levelgen.structure.BoundingBox> pieces) {
        int count = scanPlatforms(level, stationPos, pieces);
        StationRecord record = recordAt(stationPos);
        if (count >= 0 && record != null && record.routePlatformsPending) {
            for (int i = 0; i < record.platforms.size(); i++) {
                if (record.platforms.get(i).groupId == 0) claimPlatformAtIndex(level, stationPos, i);
            }
            record.routePlatformsPending = false;
            setDirty();
        }
        return count;
    }

    private int scanPlatforms(ServerLevel level, BlockPos stationPos,
                              List<net.minecraft.world.level.levelgen.structure.BoundingBox> pieces) {
        StationRecord record = recordAt(stationPos);
        if (record == null) return 0;
        // 连通性检查会查看扫描边界外一格，以识别越界平台，因此预检范围额外保留一格。
        // 返回 -1 表示保持现有登记不变，由菜单向玩家提示先自然加载周围区块。
        if (!isPlatformScanAreaLoaded(level, stationPos, pieces)) return -1;
        java.util.function.Predicate<BlockPos> inRange = pos -> inPlatformScanRange(stationPos, pos)
                && (pieces.isEmpty() || pieces.stream().anyMatch(piece -> piece.isInside(pos)));
        Set<BlockPos> visited = new HashSet<>();
        List<PlatformRecord> discovered = new ArrayList<>();
        List<Set<BlockPos>> previousShapes = new ArrayList<>();
        for (PlatformRecord platform : record.platforms) {
            previousShapes.add(new HashSet<>(platform.positions));
        }
        BlockPos center = stationPos.below();
        for (int x = -PLATFORM_SCAN_RADIUS; x <= PLATFORM_SCAN_RADIUS; x++) {
            for (int z = -PLATFORM_SCAN_RADIUS; z <= PLATFORM_SCAN_RADIUS; z++) {
                BlockPos start = center.offset(x, 0, z);
                if (!inRange.test(start) || !level.getBlockState(start).is(GeneratedMod.FREIGHT_PLATFORM.get())
                        || !visited.add(start)) continue;
                ComponentScan component = scanComponent(level, start, inRange);
                visited.addAll(component.positions());
                if (component.reachesOutsideRange() || discovered.size() >= MAX_PLATFORMS) continue;
                PlatformRecord old = record.platforms.stream()
                        .filter(candidate -> candidate.positions.stream().anyMatch(component.positions()::contains))
                        .findFirst().orElse(null);
                PlatformRecord replacement = new PlatformRecord(component.positions(), old == null ? 0 : old.number,
                        old == null || old.generate, old == null || old.submit);
                if (old != null) {
                    replacement.groupId = old.groupId;
                    replacement.claimSequence = old.claimSequence;
                }
                discovered.add(replacement);
            }
        }

        // 保留原平台记录的顺序；新扫描到的平台只追加到末尾，编号不再由坐标扫描顺序决定。
        List<PlatformRecord> ordered = new ArrayList<>();
        for (PlatformRecord old : record.platforms) {
            for (PlatformRecord candidate : discovered) {
                if ((candidate.positions.containsAll(old.positions)
                        || old.positions.stream().anyMatch(candidate.positions::contains))
                        && !ordered.contains(candidate)) {
                    ordered.add(candidate);
                    break;
                }
            }
        }
        for (PlatformRecord candidate : discovered) if (!ordered.contains(candidate)) ordered.add(candidate);
        if (ordered.size() > MAX_PLATFORMS) ordered = new ArrayList<>(ordered.subList(0, MAX_PLATFORMS));
        boolean existingOrderChanged = previousShapes.size() > ordered.size();
        for (int i = 0; !existingOrderChanged && i < previousShapes.size(); i++) {
            existingOrderChanged = !previousShapes.get(i).equals(new HashSet<>(ordered.get(i).positions));
        }
        record.platforms.clear();
        record.platforms.addAll(ordered);
        record.groups.removeIf(group -> record.platforms.stream().noneMatch(platform -> platform.groupId == group.id));
        normalizePlatformNumbers(record);
        indexPlatformChunks(record);
        if (existingOrderChanged) clearFixedOrderAssignments(record);
        receivingPlatformChanges.add(record.position);
        setDirty();
        return record.platforms.size();
    }

    public static boolean isPlatformScanAreaLoaded(ServerLevel level, BlockPos stationPos) {
        return isPlatformScanAreaLoaded(level, stationPos, List.of());
    }

    private static boolean isPlatformScanAreaLoaded(ServerLevel level, BlockPos stationPos,
            List<net.minecraft.world.level.levelgen.structure.BoundingBox> pieces) {
        BlockPos center = stationPos.below();
        int radius = PLATFORM_SCAN_RADIUS + 1;
        int minChunkX = Math.floorDiv(center.getX() - radius, 16);
        int maxChunkX = Math.floorDiv(center.getX() + radius, 16);
        int minChunkZ = Math.floorDiv(center.getZ() - radius, 16);
        int maxChunkZ = Math.floorDiv(center.getZ() + radius, 16);
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                int x = chunkX * 16, z = chunkZ * 16;
                if (!pieces.isEmpty() && pieces.stream().noneMatch(piece ->
                        center.getY() >= piece.minY() && center.getY() <= piece.maxY()
                        && piece.maxX() >= x - 1 && piece.minX() <= x + 16
                        && piece.maxZ() >= z - 1 && piece.minZ() <= z + 16)) continue;
                if (!level.hasChunk(chunkX, chunkZ)) return false;
            }
        }
        return true;
    }

    private record ComponentScan(List<BlockPos> positions, boolean reachesOutsideRange) {}

    /** 双击地图中的一个已登记平台，将该完整平台单独加入新编组。 */
    public int registeredPlatformCount(BlockPos stationPos) {
        StationRecord record = recordAt(stationPos);
        return record == null ? 0 : (int) record.platforms.stream().filter(platform -> platform.groupId > 0).count();
    }

    /** 返回平台当前状态：0 可登记，1 已被本站登记，2 已被其他配送站登记。 */
    public int platformClaimStatus(ServerLevel level, BlockPos stationPos, int platformNumber) {
        StationRecord record = recordAt(stationPos);
        if (record == null) return 0;
        PlatformRecord selected = record.platforms.stream()
                .filter(platform -> platform.number == platformNumber)
                .findFirst().orElse(null);
        if (selected == null || selected.positions.isEmpty()) return 0;
        if (selected.groupId > 0) return 1;
        return registeredPlatformCount(stationPos) >= MAX_REGISTERED_PLATFORMS
                || isPlatformRegisteredElsewhere(level, stationPos, selected.positions) ? 2 : 0;
    }

    private boolean isPlatformRegisteredElsewhere(ServerLevel level, BlockPos stationPos, List<BlockPos> positions) {
        Set<BlockPos> shape = new HashSet<>(positions);
        return stations.stream()
                .filter(station -> !station.position.equals(stationPos))
                .flatMap(station -> station.platforms.stream())
                .anyMatch(platform -> platform.groupId > 0 && !platform.positions.isEmpty()
                        && (platform.positions.stream().anyMatch(shape::contains)
                        || shape.stream().anyMatch(platform.positions::contains)));
    }

    public String stationOwnerName(ServerLevel level, BlockPos stationPos) {
        StationRecord record = recordAt(stationPos);
        if (record == null) return "未知玩家";
        ServerPlayer online = level.getServer().getPlayerList().getPlayer(record.owner);
        if (online != null) return online.getGameProfile().getName();
        var profiles = level.getServer().getProfileCache();
        return profiles == null ? record.owner.toString()
                : profiles.get(record.owner).map(profile -> profile.getName()).orElse(record.owner.toString());
    }

    public boolean claimPlatformAtIndex(ServerLevel level, BlockPos stationPos, int platformIndex) {
        StationRecord record = recordAt(stationPos);
        if (record == null || platformIndex < 0 || platformIndex >= record.platforms.size()
                || registeredPlatformCount(stationPos) >= MAX_REGISTERED_PLATFORMS) return false;
        PlatformRecord selected = record.platforms.get(platformIndex);
        if (selected.groupId > 0 || selected.positions.isEmpty()
                || isPlatformRegisteredElsewhere(level, stationPos, selected.positions)) return false;
        int minX = selected.positions.stream().mapToInt(BlockPos::getX).min().orElse(stationPos.getX());
        int minZ = selected.positions.stream().mapToInt(BlockPos::getZ).min().orElse(stationPos.getZ());
        int maxX = selected.positions.stream().mapToInt(BlockPos::getX).max().orElse(minX);
        int maxZ = selected.positions.stream().mapToInt(BlockPos::getZ).max().orElse(minZ);
        int group = record.nextGroupId++;
        int platformNumber = registeredPlatformCount(stationPos) + 1;
        record.groups.add(new PlatformGroup(group, "平台" + platformNumber, minX, minZ, maxX, maxZ));
        selected.groupId = group;
        selected.claimSequence = record.nextClaimSequence++;
        normalizePlatformNumbers(record);
        record.groups.stream().filter(candidate -> candidate.id == group).findFirst()
                .ifPresent(candidate -> candidate.name = "平台" + selected.number);
        receivingPlatformChanges.add(record.position);
        setDirty();
        return true;
    }

    public List<GroupView> groupsAt(BlockPos stationPos) {
        StationRecord record = recordAt(stationPos);
        if (record == null) return List.of();
        return record.groups.stream().map(group -> group.view((int) record.platforms.stream()
                .filter(platform -> platform.groupId == group.id).count())).toList();
    }

    public boolean renameGroup(BlockPos stationPos, int groupId, String name) {
        StationRecord record = recordAt(stationPos);
        if (record == null) return false;
        PlatformGroup group = record.groups.stream().filter(candidate -> candidate.id == groupId).findFirst().orElse(null);
        if (group == null) return false;
        String clean = name == null ? "" : name.trim();
        if (clean.isEmpty()) clean = "编组 " + groupId;
        group.name = clean.substring(0, Math.min(24, clean.length()));
        group.defaultName = name == null || name.trim().isEmpty();
        setDirty();
        return true;
    }

    public boolean toggleGroupGeneration(BlockPos stationPos, int groupId) {
        StationRecord record = recordAt(stationPos);
        PlatformGroup group = groupAt(stationPos, groupId);
        if (record == null || group == null) return false;
        group.generate = !group.generate;
        for (PlatformRecord platform : record.platforms) {
            if (platform.groupId == groupId) platform.generate = group.generate;
        }
        setDirty();
        return true;
    }

    public boolean toggleGroupSubmission(BlockPos stationPos, int groupId) {
        StationRecord record = recordAt(stationPos);
        PlatformGroup group = groupAt(stationPos, groupId);
        if (record == null || group == null) return false;
        group.submit = !group.submit;
        for (PlatformRecord platform : record.platforms) {
            if (platform.groupId == groupId) platform.submit = group.submit;
        }
        receivingPlatformChanges.add(record.position);
        setDirty();
        return true;
    }

    /** 解除一个平台编组的认领；保留扫描结果和实体平台，以便玩家稍后重新认领。 */
    public boolean unclaimPlatformGroup(BlockPos stationPos, int groupId) {
        StationRecord record = recordAt(stationPos);
        if (record == null || groupId <= 0) return false;
        boolean changed = false;
        for (PlatformRecord platform : record.platforms) {
            if (platform.groupId != groupId) continue;
            platform.groupId = 0;
            platform.claimSequence = 0;
            platform.generate = true;
            platform.submit = true;
            changed = true;
        }
        if (!changed) return false;
        record.groups.removeIf(group -> group.id == groupId);
        normalizePlatformNumbers(record);
        clearFixedOrderAssignments(record);
        receivingPlatformChanges.add(record.position);
        setDirty();
        return true;
    }

    private PlatformGroup groupAt(BlockPos stationPos, int groupId) {
        StationRecord record = recordAt(stationPos);
        return record == null ? null : record.groups.stream().filter(group -> group.id == groupId).findFirst().orElse(null);
    }

    /** 编号只反映绑定顺序；未绑定平台使用临时负数，避免占用绑定编号。 */
    private static void normalizePlatformNumbers(StationRecord record) {
        Set<Set<BlockPos>> seen = new HashSet<>();
        record.platforms.removeIf(platform -> !seen.add(new HashSet<>(platform.positions)));
        List<PlatformRecord> claimed = record.platforms.stream()
                .filter(platform -> platform.groupId > 0)
                .sorted(Comparator.comparingInt((PlatformRecord platform) -> platform.claimSequence)
                        .thenComparingInt(platform -> platform.groupId)
                        .thenComparingInt(platform -> platform.number))
                .toList();
        int nextNumber = 1;
        for (PlatformRecord platform : claimed) {
            platform.number = nextNumber++;
            PlatformGroup group = record.groups.stream().filter(candidate -> candidate.id == platform.groupId).findFirst().orElse(null);
            if (group != null && group.defaultName) {
                group.name = "平台" + platform.number;
            }
        }
        int temporaryNumber = -1;
        for (PlatformRecord platform : record.platforms) {
            if (platform.groupId <= 0) platform.number = temporaryNumber--;
        }
        record.nextClaimSequence = Math.max(record.nextClaimSequence, claimed.stream()
                .mapToInt(platform -> platform.claimSequence).max().orElse(0) + 1);
    }

    /** 平台编号发生变化后，清除旧编号选择，避免固定订单指向另一块平台。 */
    private static void clearFixedOrderAssignments(StationRecord record) {
        for (int i = 0; i < record.orders.size(); i++) {
            StationWorldData.FreightOrder order = record.orders.get(i);
            if (order.assignedPlatformNumber() > 0) {
                record.orders.set(i, order.withAssignedPlatformNumber(-1));
            }
        }
    }

    public boolean unregisterPlatform(BlockPos stationPos, int number) {
        StationRecord record = recordAt(stationPos);
        if (record == null) return false;
        PlatformRecord removed = record.platforms.stream().filter(platform -> platform.number == number).findFirst().orElse(null);
        if (removed == null) return false;
        int groupId = removed.groupId;
        record.platforms.remove(removed);
        if (groupId != 0 && record.platforms.stream().noneMatch(platform -> platform.groupId == groupId)) {
            record.groups.removeIf(group -> group.id == groupId);
        }
        normalizePlatformNumbers(record);
        clearFixedOrderAssignments(record);
        indexPlatformChunks(record);
        receivingPlatformChanges.add(record.position);
        setDirty();
        return true;
    }

    private void indexPlatformChunks(StationRecord station) {
        Set<Long> chunks = new HashSet<>();
        chunks.add(new ChunkPos(station.position).toLong());
        for (PlatformRecord platform : station.platforms) {
            for (ChunkPos chunk : platform.chunks) chunks.add(chunk.toLong());
        }
        platformChecks.reindex(station, chunks);
    }

    public void stationChunkLoaded(ServerLevel level, long chunkKey) {
        platformChunkLoaded(chunkKey);
        ChunkPos chunk = new ChunkPos(chunkKey);
        for (StationRecord station : platformChecks.inChunk(chunkKey)) {
            if (!station.routeStation && new ChunkPos(station.position).equals(chunk)) {
                loadedOrderStations.add(station);
                orderMaintenance.schedule(station, level.getGameTime());
            }
        }
    }

    public void stationChunkUnloaded(long chunkKey) {
        ChunkPos chunk = new ChunkPos(chunkKey);
        for (StationRecord station : platformChecks.inChunk(chunkKey)) {
            if (new ChunkPos(station.position).equals(chunk)) {
                loadedOrderStations.remove(station);
                orderMaintenance.cancel(station);
            }
        }
    }

    public void platformChunkLoaded(long chunkKey) {
        ChunkPos chunk = new ChunkPos(chunkKey);
        for (StationRecord station : platformChecks.inChunk(chunkKey)) {
            boolean coreLoaded = new ChunkPos(station.position).equals(chunk);
            if (coreLoaded) platformChecks.enqueue(station, null);
            for (PlatformRecord platform : station.platforms) {
                if (coreLoaded || platform.chunks.contains(chunk)) platformChecks.enqueue(station, platform);
            }
        }
    }

    private void platformBlockChanged(BlockPos position) {
        ChunkPos chunk = new ChunkPos(position);
        for (StationRecord station : platformChecks.inChunk(chunk.toLong())) {
            for (PlatformRecord platform : station.platforms) {
                if (platform.chunks.contains(chunk) && platform.positions.contains(position)) {
                    platformChecks.enqueue(station, platform);
                }
            }
        }
    }

    /** Reuse a platform block read made during cargo operations to invalidate stale snapshots. */
    public boolean isLivePlatformBlock(ServerLevel level, BlockPos position) {
        var chunk = level.getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4);
        if (chunk == null) return false;
        if (chunk.getBlockState(position).is(GeneratedMod.FREIGHT_PLATFORM.get())) return true;
        platformBlockChanged(position);
        return false;
    }

    private static boolean platformChunksLoaded(ServerLevel level, PlatformRecord platform) {
        return platform.chunks.stream().allMatch(chunk -> level.hasChunk(chunk.x, chunk.z));
    }

    private static boolean isPlatformIntact(ServerLevel level, PlatformRecord platform, BlockPos stationPos) {
        if (!platform.connected || platform.positions.stream().anyMatch(position ->
                !inPlatformScanRange(stationPos, position)
                        || !level.getBlockState(position).is(GeneratedMod.FREIGHT_PLATFORM.get()))) return false;
        return true;
    }

    public CompoundTag platformSnapshot(ServerLevel level, BlockPos stationPos) {
        CompoundTag snapshot = new CompoundTag();
        snapshot.putInt("Radius", PLATFORM_SCAN_RADIUS);
        snapshot.putInt("RegisteredCount", registeredPlatformCount(stationPos));
        StationRecord record = recordAt(stationPos);
        ListTag platformTags = new ListTag();
        if (record != null) for (PlatformView platform : platformsAt(level, stationPos)) platformTags.add(platform.save());
        snapshot.put("Platforms", platformTags);
        ListTag groupTags = new ListTag();
        if (record != null) for (PlatformGroup group : record.groups) groupTags.add(group.save());
        snapshot.put("Groups", groupTags);
        snapshot.putString("Announcement", record == null ? "" : record.announcement);
        snapshot.putInt("AnnouncementMaxLength", PlayerStationAnnouncementConfig.maxLength());
        snapshot.putBoolean("ShowLikes", record != null && record.showLikes);
        snapshot.putBoolean("ShowDeliveries", record != null && record.showDeliveries);
        return snapshot;
    }

    public List<PlatformView> platformsAt(BlockPos pos) {
        StationRecord record = recordAt(pos);
        if (record == null) return List.of();
        return record.platforms.stream().map(PlatformRecord::view).toList();
    }

    public List<PlatformView> platformsAt(ServerLevel level, BlockPos pos) {
        StationRecord record = recordAt(pos);
        if (record == null) return List.of();
        return record.platforms.stream()
                .map(platform -> new PlatformView(platform.anchor(), platform.number, platform.generate,
                        platform.submit, platform.groupId, platformClaimStatus(level, pos, platform.number), platform.positions))
                .toList();
    }

    /** 判断指定或自动候选平台是否能完整容纳货物底面，不考虑当前占用情况。 */
    public boolean hasPlatformForCargo(BlockPos stationPos, int assignedNumber, int cargoWidth, int cargoLength) {
        StationRecord record = recordAt(stationPos);
        if (record == null) return false;
        return generationCandidates(record, assignedNumber)
                .anyMatch(platform -> !platformOrigins(platform, cargoWidth, cargoLength).isEmpty());
    }

    /** 收货使用已认领且开启交货的平台；不要求开启生成，也不因暂时占用而暂停订单。 */
    public boolean hasReceivingPlatformForCargo(BlockPos stationPos, int cargoWidth, int cargoLength) {
        StationRecord record = recordAt(stationPos);
        return record != null && record.submit && record.platforms.stream()
                .filter(platform -> platform.groupId > 0 && platform.submit)
                .anyMatch(platform -> !platformOrigins(platform, cargoWidth, cargoLength).isEmpty());
    }

    /** 接取前重新校验玩家目的地；野外理论站保留原有规则，不能因区块未加载而失效。 */
    public boolean isOrderDestinationAvailable(ServerLevel level, StationWorldData.FreightOrder order) {
        StationRecord target = recordAt(order.destination());
        if (target == null) return order.orderTemplateSource() != OrderTemplateSource.STATION_ROUTE
                && !receivingPlatformChanges.contains(order.destination());
        var path = order.routePath();
        var line = path == null ? null : RouteStationData.get(level).definition(path.routeId());
        boolean available = target.routeStation
                ? line != null && canUseRouteStation(target, line.owner())
                : order.orderTemplateSource() != OrderTemplateSource.STATION_ROUTE && target.channelOpen;
        return available && !isLoadedPhysicalStation(level, target.position)
                && hasReceivingPlatformForCargo(target.position, order.width(), order.length());
    }

    /** 仅删除受变更影响的待接订单，包括友谊订单；已接取订单和货物由其他存储管理。 */
    private boolean pruneUnreceivableOrders() {
        if (receivingPlatformChanges.isEmpty()) return false;
        boolean changed = false;
        for (StationRecord source : stations) {
            changed |= source.orders.removeIf(order -> {
                if (!receivingPlatformChanges.contains(order.destination())) return false;
                StationRecord target = recordAt(order.destination());
                return target == null || !target.channelOpen
                        || !hasReceivingPlatformForCargo(target.position, order.width(), order.length());
            });
        }
        receivingPlatformChanges.clear();
        if (changed) setDirty();
        return changed;
    }

    /** 从已登记平台的几何容量中随机选择规格；平台占用只在真正接单时检查。 */
    private int[] playerCargoDimensions(ServerLevel level, BlockPos stationPos, Predicate<String> allowed) {
        StationRecord record = recordAt(stationPos);
        if (record == null) return null;
        List<int[]> availableSizes = new ArrayList<>();
        for (var specification : CargoServices.specifications().specifications()) {
            int[] size = specification.dimensions();
            if (!allowed.test(CargoPlacementConfig.normalFile("", size[0], size[1], size[2]))) continue;
            boolean fits = generationCandidates(record, -1)
                    .anyMatch(platform -> !platformOrigins(platform, size[0], size[2]).isEmpty());
            if (fits) availableSizes.add(size);
        }
        return availableSizes.isEmpty() ? null : availableSizes.get(level.random.nextInt(availableSizes.size()));
    }

    /** 返回指定平台编号对应的显示名。 */
    @Deprecated
    public String platformName(BlockPos stationPos, int platformNumber) {
        StationRecord record = recordAt(stationPos);
        if (record == null) {
            return Component.translatable("screen.create_aerofreight.platform_missing", platformNumber).getString();
        }
        return platformDisplayName(record, platformNumber);
    }

    public Component platformNameComponent(BlockPos stationPos, int platformNumber) {
        StationRecord record = recordAt(stationPos);
        if (record == null) return Component.translatable("screen.create_aerofreight.platform_missing", platformNumber);
        PlatformRecord platform = record.platforms.stream().filter(candidate -> candidate.number == platformNumber)
                .findFirst().orElse(null);
        if (platform == null) return Component.translatable("screen.create_aerofreight.platform_missing", platformNumber);
        return record.groups.stream().filter(group -> group.id == platform.groupId)
                .findFirst().map(group -> BuiltinFreightNames.platformComponent(group.name, group.defaultName))
                .orElse(Component.translatable("screen.create_aerofreight.platform_ungrouped"));
    }

    /** 为订单选择可用的平台，并在当前选择被占用时自动改用其他可生成平台。 */
    @Deprecated
    public GenerationPlacement generationPlacement(ServerLevel level, BlockPos stationPos, int assignedNumber,
                                                   int cargoWidth, int cargoHeight, int cargoLength) {
        return generationPlacement(level, stationPos, assignedNumber, cargoWidth, cargoHeight, cargoLength, "");
    }

    public GenerationPlacement generationPlacementModifier(ServerLevel level, BlockPos stationPos,
                                                            int assignedNumber,
                                                            ModifierOrderSnapshot snapshot) {
        StationRecord record = recordAt(stationPos);
        if (record == null) return null;
        List<BlockPos> platformPositions = record.platforms.stream()
                .filter(platform -> platform.groupId > 0 && platform.generate)
                .flatMap(platform -> platform.positions.stream()).toList();
        Set<BlockPos> occupied = DispatchStationBlock.occupiedCargoPlatforms(level, platformPositions);
        GenerationCandidate candidate = findModifierGenerationCandidate(level, record, assignedNumber,
                snapshot, occupied);
        if (candidate == null && assignedNumber > 0) {
            candidate = findModifierGenerationCandidate(level, record, -1, snapshot, occupied);
        }
        if (candidate == null) return null;
        return new GenerationPlacement(candidate.origin(), candidate.platform().number,
                platformDisplayName(record, candidate.platform()));
    }

    private GenerationCandidate findModifierGenerationCandidate(ServerLevel level, StationRecord record,
                                                                        int assignedNumber,
                                                                        ModifierOrderSnapshot snapshot,
                                                                        Set<BlockPos> occupied) {
        ModifierOrderSnapshot.Attributes attributes = snapshot.attributes();
        return generationCandidates(record, assignedNumber)
                .map(platform -> new GenerationCandidate(platform,
                        centeredModifierPlatformOrigin(level, platform, snapshot, occupied,
                                attributes.width(), attributes.height(), attributes.length())))
                .filter(candidate -> candidate.origin() != null).findFirst().orElse(null);
    }

    public GenerationPlacement generationPlacement(ServerLevel level, BlockPos stationPos, int assignedNumber,
                                                   int cargoWidth, int cargoHeight, int cargoLength,
                                                   String cargoTemplate) {
        StationRecord record = recordAt(stationPos);
        if (record == null) return null;
        List<BlockPos> platformPositions = record.platforms.stream()
                .filter(platform -> platform.groupId > 0 && platform.generate)
                .flatMap(platform -> platform.positions.stream())
                .toList();
        Set<BlockPos> occupied = DispatchStationBlock.occupiedCargoPlatforms(level, platformPositions);
        GenerationCandidate candidate = findGenerationCandidate(level, record, assignedNumber, cargoWidth, cargoHeight,
                cargoLength, cargoTemplate, occupied);
        if (candidate == null && assignedNumber > 0) {
            candidate = findGenerationCandidate(level, record, -1, cargoWidth, cargoHeight, cargoLength,
                    cargoTemplate, occupied);
        }
        if (candidate == null) return null;
        return new GenerationPlacement(candidate.origin(), candidate.platform().number,
                platformDisplayName(record, candidate.platform()));
    }

    private GenerationCandidate findGenerationCandidate(ServerLevel level, StationRecord record, int assignedNumber,
                                                               int cargoWidth, int cargoHeight, int cargoLength,
                                                               String cargoTemplate,
                                                               Set<BlockPos> occupied) {
        return generationCandidates(record, assignedNumber)
                .map(platform -> new GenerationCandidate(platform,
                        centeredPlatformOrigin(level, platform, cargoWidth, cargoHeight, cargoLength,
                                cargoTemplate, occupied)))
                .filter(candidate -> candidate.origin() != null)
                .findFirst().orElse(null);
    }

    private static String platformDisplayName(StationRecord record, int platformNumber) {
        PlatformRecord platform = record.platforms.stream().filter(candidate -> candidate.number == platformNumber)
                .findFirst().orElse(null);
        if (platform == null) {
            return Component.translatable("screen.create_aerofreight.platform_missing", platformNumber).getString();
        }
        return platformDisplayName(record, platform);
    }

    private static String platformDisplayName(StationRecord record, PlatformRecord platform) {
        if (platform.groupId <= 0) {
            return Component.translatable("screen.create_aerofreight.platform_ungrouped").getString();
        }
        return record.groups.stream().filter(group -> group.id == platform.groupId).map(group -> group.name)
                .findFirst().orElse(Component.translatable("screen.create_aerofreight.platform_ungrouped").getString());
    }

    private static java.util.stream.Stream<PlatformRecord> generationCandidates(StationRecord record, int assignedNumber) {
        return record.platforms.stream().sorted(Comparator.comparingInt(platform -> platform.number))
                .filter(platform -> platform.groupId > 0)
                .filter(platform -> assignedNumber <= 0 || platform.number == assignedNumber)
                .filter(platform -> platform.generate);
    }

    private static List<BlockPos> platformOrigins(PlatformRecord platform, int cargoWidth, int cargoLength) {
        if (cargoWidth < 1 || cargoLength < 1 || platform.positions.isEmpty()) return List.of();
        long dimensions = ((long) cargoWidth << 32) ^ (cargoLength & 0xffffffffL);
        return platform.originCache.computeIfAbsent(dimensions,
                ignored -> computePlatformOrigins(platform.positions, cargoWidth, cargoLength));
    }

    private static List<BlockPos> computePlatformOrigins(List<BlockPos> positions, int cargoWidth, int cargoLength) {
        Set<BlockPos> platformPositions = new HashSet<>(positions);
        double targetX = positions.stream().mapToInt(BlockPos::getX).average().orElse(0.0)
                - (cargoWidth - 1) / 2.0;
        double targetZ = positions.stream().mapToInt(BlockPos::getZ).average().orElse(0.0)
                - (cargoLength - 1) / 2.0;
        List<BlockPos> origins = new ArrayList<>();
        for (BlockPos position : positions) {
            boolean fits = true;
            for (int x = 0; x < cargoWidth && fits; x++) {
                for (int z = 0; z < cargoLength; z++) {
                    if (!platformPositions.contains(position.offset(x, 0, z))) {
                        fits = false;
                        break;
                    }
                }
            }
            if (fits) origins.add(position.above());
        }
        origins.sort(Comparator.<BlockPos>comparingDouble(origin -> {
            double dx = origin.getX() - targetX;
            double dz = origin.getZ() - targetZ;
            return dx * dx + dz * dz;
        }).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        return List.copyOf(origins);
    }

    private BlockPos centeredPlatformOrigin(ServerLevel level, PlatformRecord platform,
                                                   int cargoWidth, int cargoHeight, int cargoLength,
                                                   String cargoTemplate,
                                                   Set<BlockPos> occupied) {
        // 一个已登记平台是独占生成单元；只要其任意方块下方已有货柜，就跳过整个平台。
        if (cargoHeight < 1 || platform.positions.stream().anyMatch(occupied::contains)) return null;
        for (BlockPos origin : platformOrigins(platform, cargoWidth, cargoLength)) {
            boolean free = true;
            for (int x = 0; x < cargoWidth && free; x++) {
                for (int z = 0; z < cargoLength; z++) {
                    if (!isLivePlatformBlock(level, origin.offset(x, -1, z))
                            || !level.getBlockState(origin.offset(x, -1, z).above()).canBeReplaced()) {
                        free = false;
                        break;
                    }
                }
            }
            if (free && CargoAssembly.canPlace(level, origin, cargoWidth, cargoHeight, cargoLength,
                    GeneratedMod.cargoCore(cargoWidth, cargoHeight, cargoLength), cargoTemplate)) return origin;
        }
        return null;
    }

    /** 修改订单的平台选择；-1 清除选择并恢复按编号顺序分配。 */
    public boolean assignOrderPlatform(BlockPos stationPos, int orderIndex, int platformNumber, long gameTime) {
        StationRecord record = recordAt(stationPos);
        if (record == null) return false;
        OrderPoolService.expire(record.orders, gameTime);
        if (orderIndex < 0 || orderIndex >= record.orders.size()) return false;
        if (platformNumber > 0 && record.platforms.stream().noneMatch(platform -> platform.number == platformNumber
                && platform.groupId > 0 && platform.generate)) {
            return false;
        }
        StationWorldData.FreightOrder current = record.orders.get(orderIndex);
        record.orders.set(orderIndex, current.withAssignedPlatformNumber(platformNumber));
        setDirty();
        return true;
    }

    public boolean isSubmitPlatform(BlockPos stationPos, BlockPos platformPos) {
        StationRecord record = recordAt(stationPos);
        return record != null && record.submit && record.platforms.stream()
                .anyMatch(platform -> platform.groupId > 0 && platform.submit && platform.positions.contains(platformPos));
    }

    public void addSubmission(ServerLevel level, BlockPos stationPos, UUID submitter, String name) {
        StationRecord record = recordAt(stationPos);
        if (record == null || !record.submit) return;
        record.submissions.add(new SubmissionRecord(submitter, name, System.currentTimeMillis()));
        if (record.deliveredCargoCount < Long.MAX_VALUE) {
            record.deliveredCargoCount++;
            displayChanged(stationPos, DISPLAY_DELIVERIES);
        }
        while (record.submissions.size() > 128) record.submissions.remove(0);
        setDirty();
    }

    public List<SubmissionView> submissionsAt(BlockPos pos) {
        StationRecord record = recordAt(pos);
        if (record == null) return List.of();
        return record.submissions.stream().map(SubmissionRecord::view).toList();
    }

    private List<StationRecord> nearbyStations(BlockPos origin, int radius) {
        return stationIndex.nearby(stations, origin, radius);
    }

    private static boolean isFriendDistanceValid(BlockPos source, BlockPos destination) {
        long dx = (long) destination.getX() - source.getX();
        long dz = (long) destination.getZ() - source.getZ();
        long distanceSqr = dx * dx + dz * dz;
        int minimumDistance = OrderDestinationDistanceConfig.friendMinDistance();
        int maximumDistance = OrderDestinationDistanceConfig.friendMaxDistance();
        return distanceSqr >= (long) minimumDistance * minimumDistance
                && distanceSqr < (long) maximumDistance * maximumDistance;
    }

    private static boolean isActiveFriendDestination(StationRecord source, BlockPos destination) {
        return source.friends.stream().anyMatch(friend -> friend.active && friend.position.equals(destination));
    }

    private FriendRecord chooseActiveFriend(ServerLevel level, StationRecord source,
                                            int cargoWidth, int cargoLength) {
        List<FriendRecord> active = source.friends.stream().filter(friend -> {
            StationRecord target = recordAt(friend.position);
            return friend.active && playerDestinationCanReceive(level, source, target, cargoWidth, cargoLength)
                    && isFriendDistanceValid(source.position, friend.position);
        }).toList();
        return active.isEmpty() ? null : active.get(level.random.nextInt(active.size()));
    }

    private static void recordDestination(StationRecord record, BlockPos destination) {
        BlockPos immutable = destination.immutable();
        var progress = OrderServices.destinations().advance(
                record.lastDestination, record.consecutiveDestinationCount, immutable);
        record.lastDestination = progress.lastDestination();
        record.consecutiveDestinationCount = progress.consecutiveCount();
        OrderServices.destinations().remember(record.destinationHistory, immutable,
                StationWorldData.MAX_DESTINATIONS_PER_STATION);
    }

    private FreightOrdersConfig.OrderTemplate chooseOrderTemplate(ServerLevel level, StationRecord source,
                                                                  Predicate<String> allowed, int[] fallback) {
        List<FreightOrdersConfig.OrderTemplate> eligible = FreightOrdersConfig.templates().stream()
                .filter(template -> canUseTemplate(level, source, template))
                .filter(template -> CargoTemplateResolver.canResolve(template, allowed, fallback))
                .toList();
        return FreightOrdersConfig.select(level.random, eligible);
    }

    private boolean canUseTemplate(ServerLevel level, StationRecord source, FreightOrdersConfig.OrderTemplate template) {
        return template.fixedDestination() == null || (!template.fixedDestination().equals(source.position)
                && isConfiguredStationDestination(level, template.fixedDestination())
                && template.acceptsDestinationDistance(source.position, template.fixedDestination()));
    }

    private StationWorldData.FreightOrder createNaturalOrder(ServerLevel level, StationRecord source) {
        var allowed = CargoPlacementConfig.atStation(level, source.position);
        boolean hasPlatform = hasPlatformForCargo(source.position, -1, 1, 1);
        int[] fallback = hasPlatform ? playerCargoDimensions(level, source.position, allowed) : null;
        var cargoTemplates = hasPlatform ? FreightOrdersConfig.templates().stream().filter(template ->
                CargoTemplateResolver.canResolve(template, allowed, fallback)).toList()
                : List.<FreightOrdersConfig.OrderTemplate>of();
        var generation = AnimalOrderConfig.choose(level, cargoTemplates,
                template -> canUseTemplate(level, source, template));
        if (generation == null) return null;
        var template = generation.template();
        var animal = generation.animal();
        var cargo = animal == null ? template.resolveCargoTemplate(level.random, fallback, allowed)
                : new FreightOrdersConfig.ResolvedCargoTemplate("", animal.cageWidth(), animal.cageHeight(), animal.cageWidth());
        if (cargo == null) return null;
        if (animal == null && !hasPlatformForCargo(source.position, -1, cargo.width(), cargo.length())) return null;
        BlockPos destination = chooseTemplateDestination(level, source, template, cargo.width(), cargo.length(), false);
        if (destination == null || destination.equals(source.position)
                || !isValidTemplateDestination(level, source, template, destination, cargo.width(), cargo.length())) return null;
        var order = animal == null ? StationWorldData.FreightOrder.createPlayer(level, source.position, destination,
                cargo.width(), cargo.height(), cargo.length(), template, OrderTemplateSource.NORMAL, cargo.file())
                : FreightOrderFactory.createAnimal(level, source.position, destination, template, animal,
                        id -> source.orders.stream().anyMatch(offer -> offer.id().equals(id)));
        return isActiveFriendDestination(source, destination) ? order.withFriend(true) : order;
    }

    private boolean isValidTemplateDestination(ServerLevel level, StationRecord source,
                                               FreightOrdersConfig.OrderTemplate template,
                                               BlockPos destination, int cargoWidth, int cargoLength) {
        StationRecord playerTarget = recordAt(destination);
        if (playerTarget != null
                && !playerDestinationCanReceive(level, source, playerTarget, cargoWidth, cargoLength)) return false;
        if (!template.acceptsDestinationDistance(source.position, destination)) return false;
        if (template.hasCustomDestinationDistance()) {
            return playerTarget != null || isConfiguredStationDestination(level, destination);
        }
        return isValidOrderDestination(level, source, destination, cargoWidth, cargoLength);
    }

    /** 收集玩家站点可用的订单目的地，包括已登记的野外站、理论野外站和已开放频道的其他玩家站。 */
    private boolean isValidOrderDestination(ServerLevel level, StationRecord source, BlockPos destination,
                                             int cargoWidth, int cargoLength) {
        StationRecord target = recordAt(destination);
        if (target != null && !playerDestinationCanReceive(level, source, target, cargoWidth, cargoLength)) return false;
        if (isActiveFriendDestination(source, destination)) {
            return isFriendDistanceValid(source.position, destination);
        }
        return orderDestinationCandidates(level, source, cargoWidth, cargoLength).contains(destination);
    }

    private BlockPos centeredModifierPlatformOrigin(ServerLevel level, PlatformRecord platform,
                                                            ModifierOrderSnapshot snapshot, Set<BlockPos> occupied,
                                                            int width, int height, int length) {
        if (height < 1 || platform.positions.stream().anyMatch(occupied::contains)) return null;
        for (BlockPos origin : platformOrigins(platform, width, length)) {
            boolean free = true;
            for (int x = 0; x < width && free; x++) {
                for (int z = 0; z < length; z++) {
                    if (!isLivePlatformBlock(level, origin.offset(x, -1, z))
                            || !level.getBlockState(origin.offset(x, -1, z).above()).canBeReplaced()) {
                        free = false;
                        break;
                    }
                }
            }
            if (free && CargoAssembly.canPlaceModifier(level, origin, snapshot)) return origin;
        }
        return null;
    }

    /** 固定坐标必须指向实际登记的配送站核心；校验不会为远端目的地主动加载区块。 */
    private boolean isConfiguredStationDestination(ServerLevel level, BlockPos destination) {
        if (level.hasChunkAt(destination)) {
            var state = level.getBlockState(destination);
            return state.is(GeneratedMod.DISPATCH_STATION.get())
                    || state.is(GeneratedMod.PLAYER_DISPATCH_STATION.get());
        }
        return StationWorldData.get(level).isConfirmedStation(destination)
                || stationAt(destination) != null && routeStationId(destination) == null;
    }

    private List<BlockPos> orderDestinationCandidates(ServerLevel level, StationRecord source) {
        List<BlockPos> candidates = new ArrayList<>();
        int minimumDistance = OrderDestinationDistanceConfig.normalMinDistance();
        int maximumDistance = OrderDestinationDistanceConfig.normalMaxDistance();
        for (BlockPos position : StationWorldData.get(level).orderDestinationPositions()) {
            if (OrderDestinationGeometry.within(source.position, position,
                    minimumDistance, maximumDistance, false)) candidates.add(position);
        }
        for (StationRecord station : nearbyStations(source.position, maximumDistance)) {
            if (!playerDestinationCanReceive(level, source, station, 1, 1)) continue;
            boolean activeFriend = isActiveFriendDestination(source, station.position);
            if (activeFriend ? isFriendDistanceValid(source.position, station.position)
                    : OrderDestinationGeometry.within(source.position, station.position,
                    minimumDistance, maximumDistance, false)) {
                candidates.add(station.position);
            }
        }
        return candidates.stream().distinct().toList();
    }

    /** 指定规格的订单会过滤掉平台放不下该货柜的玩家配送站；野外站仍按其结构平台处理。 */
    private List<BlockPos> orderDestinationCandidates(ServerLevel level, StationRecord source,
                                                       int cargoWidth, int cargoLength) {
        return orderDestinationCandidates(level, source).stream().filter(position -> {
            StationRecord target = recordAt(position);
            return target == null || playerDestinationCanReceive(level, source, target, cargoWidth, cargoLength);
        }).toList();
    }

    private boolean playerDestinationCanReceive(ServerLevel level, StationRecord source, StationRecord target,
                                                int cargoWidth, int cargoLength) {
        return target != null && target != source && !target.routeStation && target.channelOpen
                && !isLoadedPhysicalStation(level, target.position)
                && hasReceivingPlatformForCargo(target.position, cargoWidth, cargoLength);
    }

    /** 未加载目的地继续依据持久化站点资料参与订单候选，不为姿态检查主动加载区块。 */
    private static boolean isLoadedPhysicalStation(ServerLevel level, BlockPos position) {
        return level.hasChunkAt(position)
                && PlayerDispatchStationBlock.isOnPhysicalStructure(level, position);
    }

    /** 所有普通、特殊和友谊订单均按实际货物尺寸过滤目的地收货平台。 */
    private BlockPos chooseOrderDestination(ServerLevel level, StationRecord source,
                                            int cargoWidth, int cargoLength) {
        FriendRecord friend = chooseActiveFriend(level, source, cargoWidth, cargoLength);
        if (friend != null && level.random.nextInt(100) < FRIEND_DESTINATION_WEIGHT_PERCENT) return friend.position;
        StationWorldData.get(level).discoverDestinationsAround(level, source.position);
        List<BlockPos> candidates = orderDestinationCandidates(level, source, cargoWidth, cargoLength);
        if (candidates.isEmpty()) {
            GeneratedMod.ensureSeededDestinationStations(level, source.position, 1);
            candidates = orderDestinationCandidates(level, source, cargoWidth, cargoLength);
        }
        return chooseOrderDestinationFromCandidates(level, source, candidates);
    }

    private BlockPos chooseTemplateDestination(ServerLevel level, StationRecord source,
                                               FreightOrdersConfig.OrderTemplate template,
                                               int cargoWidth, int cargoLength, boolean special) {
        if (template.fixedDestination() != null) {
            if (special) return chooseSpecialOrderDestination(level, source,
                    template.fixedDestination(), cargoWidth, cargoLength);
            StationRecord target = recordAt(template.fixedDestination());
            if (target != null && !playerDestinationCanReceive(level, source, target, cargoWidth, cargoLength)) return null;
            return template.fixedDestination();
        }
        if (template.hasCustomDestinationDistance()) {
            return chooseRangedOrderDestination(level, source, cargoWidth, cargoLength,
                    template.resolveMinimumDestinationDistance(), template.resolveMaximumDestinationDistance());
        }
        return special
                ? chooseSpecialOrderDestination(level, source, null, cargoWidth, cargoLength)
                : chooseOrderDestination(level, source, cargoWidth, cargoLength);
    }

    /** 长途订单使用独立距离环；玩家站必须能容纳货柜，否则仅保留同距离环内的野外站。 */
    private BlockPos chooseLongHaulDestination(ServerLevel level, StationRecord source,
                                               int cargoWidth, int cargoLength) {
        return chooseRangedOrderDestination(level, source, cargoWidth, cargoLength,
                ModifierOrderConfig.longHaulMinDistance(), ModifierOrderConfig.longHaulMaxDistance());
    }

    /** 专线订单使用 7500~8500 格的独立候选环，并沿用玩家站平台容量过滤。 */
    private BlockPos chooseDedicatedLineDestination(ServerLevel level, StationRecord source,
                                                    int cargoWidth, int cargoLength) {
        return chooseRangedOrderDestination(level, source, cargoWidth, cargoLength,
                ModifierOrderConfig.dedicatedLineMinDistance(), ModifierOrderConfig.dedicatedLineMaxDistance());
    }

    private BlockPos chooseRangedOrderDestination(ServerLevel level, StationRecord source,
                                                  int cargoWidth, int cargoLength,
                                                  int minimumBlocks, int maximumBlocks) {
        queueRouteDiscovery(level, source, minimumBlocks, maximumBlocks);
        List<BlockPos> candidates = new ArrayList<>();
        for (BlockPos position : StationWorldData.get(level).orderDestinationPositions()) {
            if (OrderDestinationGeometry.within(source.position, position,
                    minimumBlocks, maximumBlocks, true)) candidates.add(position);
        }
        for (StationRecord station : nearbyStations(source.position, maximumBlocks)) {
            if (!playerDestinationCanReceive(level, source, station, cargoWidth, cargoLength)) continue;
            if (OrderDestinationGeometry.within(source.position, station.position,
                    minimumBlocks, maximumBlocks, true)) candidates.add(station.position);
        }
        return chooseOrderDestinationFromCandidates(level, source, candidates.stream().distinct().toList());
    }

    /** 固定目的地特殊订单不受普通 2000 格上限约束；不合格玩家站改用普通范围野外站。 */
    private BlockPos chooseSpecialOrderDestination(ServerLevel level, StationRecord source,
                                                   BlockPos fixedDestination,
                                                   int cargoWidth, int cargoLength) {
        if (fixedDestination == null) {
            return chooseOrderDestination(level, source, cargoWidth, cargoLength);
        }
        StationRecord playerTarget = recordAt(fixedDestination);
        if (playerTarget != null) {
            if (playerDestinationCanReceive(level, source, playerTarget, cargoWidth, cargoLength)) {
                return fixedDestination;
            }
            return chooseWildDestination(level, source, OrderDestinationDistanceConfig.normalMinDistance(),
                    OrderDestinationDistanceConfig.normalMaxDistance());
        }
        if (!fixedDestination.equals(source.position)
                && isConfiguredStationDestination(level, fixedDestination)) return fixedDestination;
        return chooseWildDestination(level, source, OrderDestinationDistanceConfig.normalMinDistance(),
                OrderDestinationDistanceConfig.normalMaxDistance());
    }

    private BlockPos chooseWildDestination(ServerLevel level, StationRecord source,
                                           int minimumDistance, int maximumDistance) {
        GeneratedMod.queueDestinationDiscovery(level, source.position, minimumDistance, maximumDistance);
        List<BlockPos> candidates = OrderDestinationGeometry.filter(source.position,
                StationWorldData.get(level).orderDestinationPositions(),
                minimumDistance, maximumDistance, false);
        return chooseOrderDestinationFromCandidates(level, source, candidates);
    }

    private void queueModifierRouteDiscovery(ServerLevel level, StationRecord source) {
        queueRouteDiscovery(level, source,
                ModifierOrderConfig.longHaulMinDistance(), ModifierOrderConfig.longHaulMaxDistance());
        queueRouteDiscovery(level, source,
                ModifierOrderConfig.dedicatedLineMinDistance(), ModifierOrderConfig.dedicatedLineMaxDistance());
    }

    private void queueRouteDiscovery(ServerLevel level, StationRecord source,
                                     int minimumDistance, int maximumDistance) {
        RouteDiscoveryRequest request = new RouteDiscoveryRequest(
                source.position, minimumDistance, maximumDistance);
        if (!modifierRouteDiscoveryRequests.add(request)) return;
        GeneratedMod.queueDestinationDiscovery(level, source.position,
                minimumDistance, maximumDistance);
    }

    void invalidateModifierRouteDiscovery(Set<OrderDestinationDistanceConfig.SearchRange> ranges) {
        modifierRouteDiscoveryRequests.removeIf(request -> ranges.contains(new OrderDestinationDistanceConfig.SearchRange(
                request.minimumDistance(), request.maximumDistance())));
        for (StationRecord record : loadedOrderStations) orderMaintenance.schedule(record, 0L);
    }

    private record RouteDiscoveryRequest(BlockPos source, int minimumDistance, int maximumDistance) {}

    private BlockPos chooseOrderDestinationFromCandidates(ServerLevel level, StationRecord source,
                                                          List<BlockPos> candidates) {
        boolean repeatAllowed = source.lastDestination == null
                || !isActiveFriendDestination(source, source.lastDestination);
        return OrderServices.destinations().choose(candidates, position -> position,
                source.destinationHistory, source.lastDestination, source.consecutiveDestinationCount,
                StationWorldData.MAX_DESTINATIONS_PER_STATION, MAX_CONSECUTIVE_DESTINATIONS,
                FreightGameplayConfig.repeatDestinationChancePercent(), repeatAllowed, level.random::nextInt);
    }

    private void noteOrderPoolChanged(ServerLevel level, StationRecord record) {
        if (loadedOrderStations.contains(record)) orderMaintenance.schedule(record, level.getGameTime());
    }

    private void scheduleNextOrderMaintenance(StationRecord record, long now) {
        long next = record.generate ? record.nextOrderTick : Long.MAX_VALUE;
        for (var order : record.orders) {
            next = Math.min(next, order.createdAt() + StationWorldData.ORDER_LIFETIME_TICKS);
        }
        if (next != Long.MAX_VALUE) orderMaintenance.schedule(record, Math.max(now + 1L, next));
    }

    /** Maintain up to eight due, loaded player stations without polling persisted records. */
    public boolean tick(ServerLevel level) {
        boolean changed = false;
        long gameTime = level.getGameTime();
        for (int processed = 0; processed < ORDER_MAINTENANCE_BUDGET; processed++) {
            StationRecord record = orderMaintenance.poll(gameTime);
            if (record == null) break;
            if (!level.hasChunkAt(record.position)) {
                loadedOrderStations.remove(record);
                continue;
            }
            if (!cn.blockforge.generated.createareofreight.block.RouteDispatchStationBlock.isPlayerStation(
                    level.getBlockState(record.position))) {
                changed |= removeStationRecord(level, record.position);
                continue;
            }
            if (PlayerDispatchStationBlock.isOnPhysicalStructure(level, record.position)) {
                orderMaintenance.schedule(record, gameTime + ORDER_RETRY_INTERVAL);
                continue;
            }
            queueModifierRouteDiscovery(level, record);
            if (expireOrders(record, gameTime) > 0) changed = true;
            // 关闭货运通道只让本站退出其他站点的目的地候选，不影响本站继续自然刷新订单。
            if (record.generate) {
                changed |= record.refill.accrue(gameTime, ORDER_INTERVAL, record.nextOrderTick,
                        Math.max(0, MAX_GENERATED_ORDERS - record.orders.size()));
                record.nextOrderTick = record.refill.displayDue();
                if (record.refill.canAttempt(gameTime)) {
                    var order = createNaturalOrder(level, record);
                    if (order != null) {
                        record.orders.add(order);
                        recordDestination(record, order.destination());
                    }
                    record.refill.attempted(gameTime, order != null, ORDER_RETRY_INTERVAL);
                    record.nextOrderTick = record.refill.displayDue();
                    changed = true;
                }
            }
            if (loadedOrderStations.contains(record)) scheduleNextOrderMaintenance(record, gameTime);
        }
        if (changed) setDirty();
        return changed;
    }

    /** Drain event-driven checks without loading chunks or walking the station list. */
    public void tickPlatformIntegrity(ServerLevel level) {
        if (!platformChecks.hasPending() && receivingPlatformChanges.isEmpty()) return;
        boolean changed = false;
        Map<StationRecord, Integer> removals = new LinkedHashMap<>();
        for (int i = 0; i < PLATFORM_CHECK_BUDGET; i++) {
            var check = platformChecks.poll();
            if (check == null) break;
            StationRecord record = check.station();
            if (!level.hasChunkAt(record.position)) continue;
            if (!cn.blockforge.generated.createareofreight.block.RouteDispatchStationBlock.isPlayerStation(
                    level.getBlockState(record.position))) {
                changed |= removeStationRecord(level, record.position);
                continue;
            }
            PlatformRecord platform = check.platform();
            if (platform == null || !record.platforms.contains(platform)
                    || PlayerDispatchStationBlock.isOnPhysicalStructure(level, record.position)
                    || !platformChunksLoaded(level, platform) || isPlatformIntact(level, platform, record.position)) {
                continue;
            }
            record.platforms.remove(platform);
            removals.merge(record, 1, Integer::sum);
        }
        for (var removal : removals.entrySet()) {
            StationRecord record = removal.getKey();
            record.groups.removeIf(group -> record.platforms.stream().noneMatch(platform -> platform.groupId == group.id));
            normalizePlatformNumbers(record);
            clearFixedOrderAssignments(record);
            indexPlatformChunks(record);
            receivingPlatformChanges.add(record.position);
            changed = true;
            for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
                if (player.getUUID().equals(record.owner)) player.displayClientMessage(Component.translatable(
                        "message.create_aerofreight.platforms_unregistered", removal.getValue()), false);
                if (player.level() == level)
                    cn.blockforge.generated.createareofreight.block.PlayerPlatformMenu.syncOpenMenu(player, record.position);
            }
        }
        changed |= pruneUnreceivableOrders();
        if (changed) setDirty();
    }

    private static int expireOrders(StationRecord record, long gameTime) {
        return OrderPoolService.expire(record.orders, gameTime);
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        FreightDataVersions.writeSavedData(tag);
        ListTag entries = new ListTag();
        for (StationRecord station : stations) entries.add(station.save());
        tag.put("Stations", entries);
        return tag;
    }

    public record StationView(BlockPos position, UUID owner, boolean generate, boolean submit, boolean channelOpen, int radius) {}
    public record FriendView(BlockPos position, UUID owner, String ownerName, int distance, boolean active) {}
    public record PlatformView(BlockPos position, int number, boolean generate, boolean submit, int groupId,
                               int claimStatus, List<BlockPos> positions) {
        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Number", number);
            tag.putInt("ClaimStatus", claimStatus);
            tag.putBoolean("Generate", generate);
            tag.putBoolean("Submit", submit);
            tag.putInt("GroupId", groupId);
            ListTag positionTags = new ListTag();
            for (BlockPos position : positions) {
                CompoundTag positionTag = new CompoundTag();
                positionTag.putInt("X", position.getX());
                positionTag.putInt("Y", position.getY());
                positionTag.putInt("Z", position.getZ());
                positionTags.add(positionTag);
            }
            tag.put("Positions", positionTags);
            return tag;
        }
    }
    public record GroupView(int id, String name, int minX, int minZ, int maxX, int maxZ,
                            boolean generate, boolean submit, int size, boolean defaultName) {
        public GroupView(int id, String name, int minX, int minZ, int maxX, int maxZ,
                         boolean generate, boolean submit, int size) {
            this(id, name, minX, minZ, maxX, maxZ, generate, submit, size, false);
        }
    }
    public record SubmissionView(UUID submitter, String name, long realTimeMillis, boolean hasRealTime) {
    }
    public static final class StationOrderView {
        private final StationWorldData.FreightOrder order;
        public StationOrderView(StationWorldData.FreightOrder order) { this.order = order; }
        public String id() { return order.id(); }
        public StationWorldData.FreightOrder order() { return order; }
    }

    public record GenerationPlacement(BlockPos cargoOrigin, int platformNumber, String platformName) {}
    private record GenerationCandidate(PlatformRecord platform, BlockPos origin) {}

    private static final class StationRecord {
        private final BlockPos position;
        private final UUID owner;
        private final List<StationWorldData.FreightOrder> orders = new ArrayList<>();
        private final List<BlockPos> destinationHistory = new ArrayList<>();
        private BlockPos lastDestination;
        private int consecutiveDestinationCount;
        private final List<PlatformRecord> platforms = new ArrayList<>();
        private final List<SubmissionRecord> submissions = new ArrayList<>();
        private final List<PlatformGroup> groups = new ArrayList<>();
        private final List<FriendRecord> friends = new ArrayList<>();
        private int nextGroupId = 1;
        private int nextClaimSequence = 1;
        private boolean generate = true;
        private boolean submit = true;
        private boolean channelOpen = true;
        private int radius = PLATFORM_SCAN_RADIUS;
        private long nextOrderTick;
        private final cn.blockforge.generated.createareofreight.application.order.OrderRefillClock refill =
                new cn.blockforge.generated.createareofreight.application.order.OrderRefillClock();
        private boolean routeStation;
        private boolean routePlatformsPending;
        private String announcement = "";
        private UUID stationId = UUID.randomUUID();
        private long deliveredCargoCount;
        private long likeCount;
        private boolean showLikes;
        private boolean showDeliveries;

        private StationRecord(BlockPos position, UUID owner) { this.position = position.immutable(); this.owner = owner; }
        private StationView view() { return new StationView(position, owner, generate, submit, channelOpen, radius); }
        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("X", position.getX()); tag.putInt("Y", position.getY()); tag.putInt("Z", position.getZ());
            if (!PUBLIC_STATION_OWNER.equals(owner)) tag.putUUID("Owner", owner);
            tag.putBoolean("Generate", generate); tag.putBoolean("Submit", submit);
            tag.putBoolean("ChannelOpen", channelOpen);
            if (lastDestination != null) {
                tag.putInt("LastDestinationX", lastDestination.getX());
                tag.putInt("LastDestinationY", lastDestination.getY());
                tag.putInt("LastDestinationZ", lastDestination.getZ());
            }
            tag.putInt("ConsecutiveDestinationCount", consecutiveDestinationCount);
            tag.putInt("Radius", radius); tag.putLong("NextOrderTick", nextOrderTick);
            refill.save(tag);
            if (routeStation) tag.putBoolean("RouteStation", true);
            if (routeStation) tag.putBoolean("RoutePlatformsPending", routePlatformsPending);
            tag.putString("Announcement", announcement);
            tag.putUUID("StationId", stationId);
            tag.putLong("DeliveredCargoCount", deliveredCargoCount);
            tag.putLong("LikeCount", likeCount);
            tag.putBoolean("ShowLikes", showLikes);
            tag.putBoolean("ShowDeliveries", showDeliveries);
            ListTag orderTags = new ListTag(); for (var order : orders) orderTags.add(order.saveForData()); tag.put("Orders", orderTags);
            ListTag destinationTags = new ListTag();
            for (BlockPos destination : destinationHistory) {
                CompoundTag destinationTag = new CompoundTag();
                destinationTag.putInt("X", destination.getX());
                destinationTag.putInt("Y", destination.getY());
                destinationTag.putInt("Z", destination.getZ());
                destinationTags.add(destinationTag);
            }
            tag.put("DestinationHistory", destinationTags);
            tag.putInt("NextGroupId", nextGroupId);
            tag.putInt("NextClaimSequence", nextClaimSequence);
            ListTag groupTags = new ListTag(); for (var group : groups) groupTags.add(group.save()); tag.put("Groups", groupTags);
            ListTag platformTags = new ListTag(); for (var platform : platforms) platformTags.add(platform.save()); tag.put("Platforms", platformTags);
            ListTag submissionTags = new ListTag(); for (var submission : submissions) submissionTags.add(submission.save()); tag.put("Submissions", submissionTags);
            ListTag friendTags = new ListTag(); for (var friend : friends) friendTags.add(friend.save()); tag.put("Friends", friendTags);
            return tag;
        }
        private static StationRecord load(CompoundTag tag) {
            UUID owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : PUBLIC_STATION_OWNER;
            StationRecord record = new StationRecord(new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z")), owner);
            if (tag.hasUUID("StationId")) record.stationId = tag.getUUID("StationId");
            record.likeCount = Math.max(0, tag.getLong("LikeCount"));
            record.showLikes = tag.getBoolean("ShowLikes");
            record.showDeliveries = tag.getBoolean("ShowDeliveries");
            record.generate = tag.getBoolean("Generate"); record.submit = tag.getBoolean("Submit");
            record.channelOpen = !tag.contains("ChannelOpen") || tag.getBoolean("ChannelOpen");
            if (tag.contains("LastDestinationX", Tag.TAG_INT)) {
                record.lastDestination = new BlockPos(tag.getInt("LastDestinationX"), tag.getInt("LastDestinationY"),
                        tag.getInt("LastDestinationZ"));
                record.consecutiveDestinationCount = Math.max(0, tag.getInt("ConsecutiveDestinationCount"));
            }
            record.radius = PLATFORM_SCAN_RADIUS; record.nextOrderTick = tag.getLong("NextOrderTick");
            record.refill.load(tag);
            record.routeStation = tag.getBoolean("RouteStation");
            record.routePlatformsPending = record.routeStation && PUBLIC_STATION_OWNER.equals(owner) && (!tag.contains("RoutePlatformsPending")
                    || tag.getBoolean("RoutePlatformsPending"));
            record.announcement = tag.contains("Announcement", Tag.TAG_STRING)
                    ? tag.getString("Announcement") : "";
            if (record.announcement.codePointCount(0, record.announcement.length())
                    > PlayerStationAnnouncementConfig.ABSOLUTE_MAX_LENGTH) {
                record.announcement = record.announcement.substring(0,
                        record.announcement.offsetByCodePoints(0, PlayerStationAnnouncementConfig.ABSOLUTE_MAX_LENGTH));
            }
            record.nextGroupId = Math.max(1, tag.getInt("NextGroupId"));
            record.nextClaimSequence = Math.max(1, tag.getInt("NextClaimSequence"));
            ListTag groups = tag.getList("Groups", Tag.TAG_COMPOUND);
            for (int i = 0; i < groups.size() && i < 32; i++) record.groups.add(PlatformGroup.load(groups.getCompound(i)));
            ListTag orders = tag.getList("Orders", Tag.TAG_COMPOUND); for (int i = 0; i < orders.size() && i < MAX_GENERATED_ORDERS; i++) {
                StationWorldData.FreightOrder order = StationWorldData.FreightOrder.loadFromData(orders.getCompound(i));
                record.orders.add(order);
                if (record.destinationHistory.size() < StationWorldData.MAX_DESTINATIONS_PER_STATION
                        && !record.destinationHistory.contains(order.destination())) record.destinationHistory.add(order.destination());
            }
            ListTag destinationTags = tag.getList("DestinationHistory", Tag.TAG_COMPOUND);
            for (int i = 0; i < destinationTags.size() && record.destinationHistory.size() < StationWorldData.MAX_DESTINATIONS_PER_STATION; i++) {
                CompoundTag destinationTag = destinationTags.getCompound(i);
                BlockPos destination = new BlockPos(destinationTag.getInt("X"), destinationTag.getInt("Y"), destinationTag.getInt("Z"));
                if (!record.destinationHistory.contains(destination)) record.destinationHistory.add(destination);
            }
            if (record.lastDestination == null && !record.orders.isEmpty()) {
                record.lastDestination = record.orders.get(record.orders.size() - 1).destination().immutable();
                record.consecutiveDestinationCount = 0;
                for (int i = record.orders.size() - 1; i >= 0
                        && record.orders.get(i).destination().equals(record.lastDestination); i--) {
                    record.consecutiveDestinationCount++;
                }
            }
            ListTag platforms = tag.getList("Platforms", Tag.TAG_COMPOUND); for (int i = 0; i < platforms.size() && i < MAX_PLATFORMS; i++) record.platforms.add(PlatformRecord.load(platforms.getCompound(i)));
            // 旧存档按历史列表顺序恢复；新版本的 ClaimSequence 决定绑定编号。
            normalizePlatformNumbers(record);
            ListTag submissions = tag.getList("Submissions", Tag.TAG_COMPOUND); for (int i = 0; i < submissions.size() && i < 128; i++) record.submissions.add(SubmissionRecord.load(submissions.getCompound(i)));
            // Only the retained history can be recovered; older pruned entries are unknowable.
            record.deliveredCargoCount = tag.contains("DeliveredCargoCount", Tag.TAG_LONG)
                    ? Math.max(0, tag.getLong("DeliveredCargoCount")) : record.submissions.size();
            ListTag friends = tag.getList("Friends", Tag.TAG_COMPOUND);
            for (int i = 0; i < friends.size() && i < MAX_FRIEND_STATIONS; i++) record.friends.add(FriendRecord.load(friends.getCompound(i)));
            return record;
        }
    }

    private static final class PlatformRecord {
        private final List<BlockPos> positions;
        // Derived from the immutable member list, rebuilt on load/claim/rescan, never persisted.
        private final List<ChunkPos> chunks;
        private final boolean connected;
        /** 运行时几何缓存；平台重新扫描时会替换整个记录，因此无需写入存档。 */
        private final Map<Long, List<BlockPos>> originCache = new HashMap<>();
        private int number;
        private boolean generate;
        private boolean submit;
        private int groupId;
        private int claimSequence;

        private PlatformRecord(List<BlockPos> positions, int number, boolean generate, boolean submit) {
            this.positions = positions.stream().map(BlockPos::immutable).toList();
            this.chunks = this.positions.stream()
                    .mapToLong(pos -> ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4))
                    .distinct().mapToObj(ChunkPos::new).toList();
            this.connected = connected(this.positions);
            this.number = number;
            this.generate = generate;
            this.submit = submit;
        }

        private static boolean connected(List<BlockPos> positions) {
            if (positions.isEmpty()) return false;
            Set<BlockPos> remaining = new HashSet<>(positions);
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            BlockPos start = positions.getFirst();
            remaining.remove(start); queue.add(start);
            while (!queue.isEmpty()) {
                BlockPos current = queue.removeFirst();
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    BlockPos next = current.relative(direction);
                    if (remaining.remove(next)) queue.addLast(next);
                }
            }
            return remaining.isEmpty();
        }

        private BlockPos anchor() {
            return positions.get(0);
        }

        private PlatformView view() {
            return new PlatformView(anchor(), number, generate, submit, groupId, groupId > 0 ? 1 : 0, positions);
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Number", number);
            tag.putInt("ClaimStatus", groupId > 0 ? 1 : 0);
            tag.putBoolean("Generate", generate);
            tag.putBoolean("Submit", submit);
            tag.putInt("GroupId", groupId);
            tag.putInt("ClaimSequence", claimSequence);
            ListTag positionTags = new ListTag();
            for (BlockPos position : positions) {
                CompoundTag positionTag = new CompoundTag();
                positionTag.putInt("X", position.getX());
                positionTag.putInt("Y", position.getY());
                positionTag.putInt("Z", position.getZ());
                positionTags.add(positionTag);
            }
            tag.put("Positions", positionTags);
            return tag;
        }

        private static PlatformRecord load(CompoundTag tag) {
            List<BlockPos> positions = new ArrayList<>();
            ListTag positionTags = tag.getList("Positions", Tag.TAG_COMPOUND);
            for (int i = 0; i < positionTags.size() && i < 4096; i++) {
                CompoundTag positionTag = positionTags.getCompound(i);
                positions.add(new BlockPos(positionTag.getInt("X"), positionTag.getInt("Y"), positionTag.getInt("Z")));
            }
            if (positions.isEmpty() && tag.contains("X")) {
                positions.add(new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z")));
            }
            PlatformRecord platform = new PlatformRecord(positions, tag.getInt("Number"),
                    tag.getBoolean("Generate"), tag.getBoolean("Submit"));
            platform.groupId = tag.getInt("GroupId");
            platform.claimSequence = tag.contains("ClaimSequence", Tag.TAG_INT)
                    ? tag.getInt("ClaimSequence") : platform.groupId;
            return platform;
        }
    }

    private static final class PlatformGroup {
        private final int id;
        private String name;
        private boolean defaultName;
        private final int minX;
        private final int minZ;
        private final int maxX;
        private final int maxZ;
        private boolean generate = true;
        private boolean submit = true;

        private PlatformGroup(int id, String name, int minX, int minZ, int maxX, int maxZ) {
            this.id = id;
            this.name = name;
            this.defaultName = name.matches("平台[1-9][0-9]*|编组 [1-9][0-9]*");
            this.minX = minX;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxZ = maxZ;
        }

        private GroupView view(int size) {
            return new GroupView(id, name, minX, minZ, maxX, maxZ, generate, submit, size, defaultName);
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Id", id); tag.putString("Name", name);
            tag.putBoolean("DefaultName", defaultName);
            tag.putInt("MinX", minX); tag.putInt("MinZ", minZ);
            tag.putInt("MaxX", maxX); tag.putInt("MaxZ", maxZ);
            tag.putBoolean("Generate", generate); tag.putBoolean("Submit", submit);
            return tag;
        }

        private static PlatformGroup load(CompoundTag tag) {
            PlatformGroup group = new PlatformGroup(tag.getInt("Id"), tag.getString("Name"), tag.getInt("MinX"),
                    tag.getInt("MinZ"), tag.getInt("MaxX"), tag.getInt("MaxZ"));
            if (tag.contains("DefaultName", Tag.TAG_BYTE)) group.defaultName = tag.getBoolean("DefaultName");
            group.generate = tag.getBoolean("Generate"); group.submit = tag.getBoolean("Submit");
            return group;
        }
    }

    private static final class FriendRecord {
        private final BlockPos position;
        private final UUID owner;
        private String ownerName;
        private boolean active;

        private FriendRecord(BlockPos position, UUID owner, String ownerName, boolean active) {
            this.position = position.immutable();
            this.owner = owner;
            this.ownerName = ownerName == null || ownerName.isBlank() ? "未知玩家" : ownerName;
            this.active = active;
        }

        private FriendView view(BlockPos source) {
            long dx = (long) position.getX() - source.getX();
            long dz = (long) position.getZ() - source.getZ();
            return new FriendView(position, owner, ownerName, (int) Math.sqrt(dx * dx + dz * dz), active);
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("X", position.getX()); tag.putInt("Y", position.getY()); tag.putInt("Z", position.getZ());
            tag.putUUID("Owner", owner); tag.putString("OwnerName", ownerName); tag.putBoolean("Active", active);
            return tag;
        }

        private static FriendRecord load(CompoundTag tag) {
            return new FriendRecord(new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z")),
                    tag.hasUUID("Owner") ? tag.getUUID("Owner") : new UUID(0L, 0L),
                    tag.getString("OwnerName"), tag.getBoolean("Active"));
        }
    }

    private static final class SubmissionRecord {
        private final UUID submitter;
        private final String name;
        private final long realTimeMillis;
        private final long legacyGameTime;

        private SubmissionRecord(UUID submitter, String name, long realTimeMillis) {
            this(submitter, name, realTimeMillis, 0L);
        }

        private SubmissionRecord(UUID submitter, String name, long realTimeMillis, long legacyGameTime) {
            this.submitter = submitter;
            this.name = name;
            this.realTimeMillis = realTimeMillis;
            this.legacyGameTime = legacyGameTime;
        }

        private SubmissionView view() {
            return new SubmissionView(submitter, name, realTimeMillis, realTimeMillis > 0L);
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Submitter", submitter);
            tag.putString("Name", name);
            if (realTimeMillis > 0L) tag.putLong("RealTimeMillis", realTimeMillis);
            else tag.putLong("GameTime", legacyGameTime);
            return tag;
        }

        private static SubmissionRecord load(CompoundTag tag) {
            UUID submitter = tag.hasUUID("Submitter") ? tag.getUUID("Submitter") : new UUID(0L, 0L);
            if (tag.contains("RealTimeMillis", Tag.TAG_LONG)) {
                return new SubmissionRecord(submitter, tag.getString("Name"), tag.getLong("RealTimeMillis"));
            }
            return new SubmissionRecord(submitter, tag.getString("Name"), 0L,
                    tag.contains("GameTime", Tag.TAG_LONG) ? tag.getLong("GameTime") : 0L);
        }
    }
}
