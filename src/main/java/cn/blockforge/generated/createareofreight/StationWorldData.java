// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.infrastructure.minecraft.ExternalStationStructures;
import cn.blockforge.generated.createareofreight.application.order.OrderEconomyQuote;
import cn.blockforge.generated.createareofreight.application.order.OrderEconomyRegistry;
import cn.blockforge.generated.createareofreight.api.economy.OrderEconomy.PricingContext;
import net.minecraft.resources.ResourceLocation;

import cn.blockforge.generated.createareofreight.infrastructure.persistence.GuardedSavedData;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.ResourceIdReader;

import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import cn.blockforge.generated.createareofreight.api.event.AnimalOrderRequirement;
import cn.blockforge.generated.createareofreight.api.order.OrderIntroductionVariableContext;
import cn.blockforge.generated.createareofreight.bootstrap.CargoServices;

import cn.blockforge.generated.createareofreight.bootstrap.OrderServices;
import cn.blockforge.generated.createareofreight.modifier.ModifierOrderSnapshot;
import cn.blockforge.generated.createareofreight.application.order.FreightOrderRules;
import cn.blockforge.generated.createareofreight.application.order.CargoTemplateResolver;
import cn.blockforge.generated.createareofreight.application.order.OrderDestinationGeometry;
import cn.blockforge.generated.createareofreight.application.order.OrderPoolService;
import cn.blockforge.generated.createareofreight.application.station.StationSpatialIndex;
import cn.blockforge.generated.createareofreight.application.station.StationOrderSchedule;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.infrastructure.config.OrderIntroductionConfig;
import cn.blockforge.generated.createareofreight.infrastructure.network.OrderNetworkProtocol;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.FreightDataVersions;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.OrderProvenanceCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** 保存已生成的配送站和每个站点的未接取订单池。 */
public final class StationWorldData extends SavedData {
    private static final String DATA_ID = "generated_mod_station_network";
    /** 未接取订单的固定有效期：60 分钟。 */
    public static final long ORDER_LIFETIME_TICKS = 20L * 60L * 60L;
    /** 订单池每次尝试补充的间隔：5 分钟。 */
    public static final long ORDER_GENERATION_INTERVAL_TICKS = 20L * 60L * 5L;
    /** 单个配送站未接取订单生成上限；不限制玩家已接取订单数量。 */
    public static final int MAX_GENERATED_ORDERS = 8;
    /** 玩家可同时承接的订单上限；实际值由 common 配置读取。 */
    public static int maxActiveOrders() {
        return FreightGameplayConfig.maxActiveOrders();
    }
    /** 网络同步和货运清单的硬上限，略高于配置范围以防止异常存档撑爆数据包。 */
    public static final int MAX_SYNC_ORDERS = 512;
    /** 兼容旧版界面代码；该值代表同步硬上限，不代表当前配置值。 */
    @Deprecated
    public static final int MAX_ORDERS = MAX_SYNC_ORDERS;
    /** 来源站用于避免短期重复的目的地历史窗口。 */
    public static final int MAX_DESTINATIONS_PER_STATION = 8;
    /** 同一目的地连续出现的保护阈值；它限制连续重复，不限制目的地总数。 */
    public static final int MAX_CONSECUTIVE_DESTINATIONS = 3;
    public static final long EXPRESS_TIME_BASE_TICKS = 600L * 20L;
    public static final long EXPRESS_TIME_PER_CHUNK_TICKS = 3L * 20L;
    /** 野外站点水平间距下限（严格大于此边界）。 */
    public static final int MIN_STATION_DISTANCE = 500;
    /** 野外站点水平间距上限（严格小于此边界）。 */
    public static final int MAX_STATION_DISTANCE = 2000;

    public static final int REFRESH_BUDGET_PER_TICK = 8;
    private static final int DESTINATION_GRID_SIZE = 32;
    private final List<StationRecord> stations = new ArrayList<>();
    private boolean hasExternalPredictions;
    private ExternalStationStructures.WorldPlan externalPlan;
    private final StationSpatialIndex<StationRecord> stationIndex =
            new StationSpatialIndex<>(DESTINATION_GRID_SIZE, StationRecord::position);
    private final StationOrderSchedule<StationRecord> orderMaintenance = new StationOrderSchedule<>();
    private final StationOrderSchedule<StationRecord> predictionValidation = new StationOrderSchedule<>();
    private final Map<Long, Set<StationRecord>> stationCoreChunks = new HashMap<>();
    private final Map<StationRecord, Long> loadedStationCores = new HashMap<>();
    // 不写入存档，旧世界重启后也会重新发现此前漏掉的候选目的地。
    private final Set<BlockPos> rejectedGeneratedStations = new HashSet<>();
    private final Set<BlockPos> excludedByStationConfig = new HashSet<>();
    private long checkedStationConfiguration = Long.MIN_VALUE;
    private final ArrayDeque<BlockPos> legacyRetargetQueue = new ArrayDeque<>();

    public static StationWorldData get(ServerLevel level) {
        StationWorldData data = GuardedSavedData.get(level.getDataStorage(), DATA_ID, StationWorldData::new, StationWorldData::load);
        if (data.hasExternalPredictions) data.externalPlan = ExternalStationStructures.world(level);
        return data;
    }

    public static StationWorldData load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        FreightDataVersions.requireSupportedSavedData(tag, DATA_ID);
        StationWorldData data = new StationWorldData();
        for (long position : tag.getLongArray("ExcludedByStationConfig"))
            data.excludedByStationConfig.add(BlockPos.of(position));
        ListTag rejectedTags = tag.getList("RejectedGeneratedStations", Tag.TAG_COMPOUND);
        for (int i = 0; i < rejectedTags.size(); i++) {
            CompoundTag rejected = rejectedTags.getCompound(i);
            data.rejectedGeneratedStations.add(new BlockPos(rejected.getInt("X"), rejected.getInt("Y"), rejected.getInt("Z")));
        }
        ListTag stationTags = tag.getList("Stations", Tag.TAG_COMPOUND);
        for (int i = 0; i < stationTags.size(); i++) {
            CompoundTag savedStation = stationTags.getCompound(i);
            StationRecord station = StationRecord.load(savedStation);
            if (station.externalBinding == null
                    && (savedStation.contains("ExternalBinding") || savedStation.contains("ExternalStructure"))) {
                data.setDirty();
            }
            if (station.state == StationState.INVALID_EXISTING_CHUNK) {
                data.rejectedGeneratedStations.add(station.position);
                continue;
            }
            // 旧存档可能包含重复坐标；保留首次记录，避免派生索引阻止世界载入。
            if (data.find(station.position) == null) {
                data.addStationRecord(station);
                if (station.state == StationState.CONFIRMED && station.orders.stream().anyMatch(order -> order.destination.equals(station.position)))
                    data.legacyRetargetQueue.add(station.position);
            }
        }
        return data;
    }

    public List<BlockPos> positions() {
        return stations.stream().map(StationRecord::position).toList();
    }

    public boolean excludedByStationConfig(BlockPos position) {
        return excludedByStationConfig.contains(position);
    }

    /** 通过空间桶返回水平半径内的站点锚点；不会加载站点所在区块。 */
    public List<BlockPos> positionsNearHorizontal(BlockPos origin, int radius) {
        long maximumDistance = (long) radius * radius;
        return nearbyGridCandidates(origin, radius).stream()
                .map(StationRecord::position)
                .filter(position -> horizontalDistanceSqr(position, origin) <= maximumDistance)
                .toList();
    }

    public boolean hasStation(BlockPos position) {
        return find(position) != null;
    }

    public enum StationState {
        CONFIRMED,
        PENDING_GENERATION,
        INVALID_EXISTING_CHUNK,
        EXCLUDED_BY_CONFIGURATION
    }

    /** 已由结构生成或方块登记确认的站点；排除等待自然生成的理论目的地。 */
    public boolean isConfirmedStation(BlockPos position) {
        StationRecord station = find(position);
        return station != null && station.state == StationState.CONFIRMED;
    }

    /** 订单只能引用真实站点，或已经确认其起始区块仍可自然生成结构的理论站点。 */
    public List<BlockPos> orderDestinationPositions() {
        return stations.stream().filter(this::isEligibleDestination)
                .map(StationRecord::position).toList();
    }

    public boolean isOrderDestination(BlockPos position) {
        StationRecord station = find(position);
        return station != null && isEligibleDestination(station);
    }

    private boolean isEligibleDestination(StationRecord station) {
        if (station.state == StationState.CONFIRMED) return true;
        if (station.state != StationState.PENDING_GENERATION || !station.destinationValidationComplete) return false;
        if (station.externalBinding == null)
            return FreightGameplayConfig.generateWildDispatchStations() && internalValidationCurrent(station);
        return externalPlan != null && station.externalValidationRevision == externalPlan.revision();
    }

    /** 只删除预测站及未接取订单，绝不拆除真实站点或改写玩家已接订单。 */
    public void rejectGeneratedStation(ServerLevel level, BlockPos position) {
        StationRecord existing = find(position);
        if (existing != null && existing.state == StationState.CONFIRMED) return;
        boolean changed = rejectedGeneratedStations.add(position.immutable());
        StationRecord removed = find(position);
        if (removed != null && removed.state == StationState.PENDING_GENERATION) {
            removeStationRecord(level, removed);
            changed = true;
        }
        if (!changed) return;
        for (StationRecord station : stations) {
            station.orders.removeIf(order -> order.destination.equals(position));
        }
        PlayerStationData.get(level).removeUnclaimedOrdersTo(position);
        setDirty();
    }

    /** 请求按当前候选数量启动、暂停或继续，具体进度由发现队列维护。 */
    public void discoverDestinationsAround(ServerLevel level, BlockPos source) {
        if (isDiscoverySourceRemoved(source)) return;
        int minimumDistance = OrderDestinationDistanceConfig.normalMinDistance();
        int maximumDistance = OrderDestinationDistanceConfig.normalMaxDistance();
        GeneratedMod.queueDestinationDiscovery(level, source, minimumDistance, maximumDistance);
    }

    /** 释放全部来源距离范围的运行时去重状态，不删除共享目的地或已接订单。 */
    public void forgetDiscoverySource(ServerLevel level, BlockPos source) {
        GeneratedMod.cancelDestinationDiscovery(level, source);
    }

    public boolean isDiscoverySourceRemoved(BlockPos source) {
        StationRecord station = find(source);
        return station != null && station.discoverySourceRemoved;
    }

    public void deactivateDiscoverySource(ServerLevel level, BlockPos source) {
        forgetDiscoverySource(level, source);
        StationRecord station = find(source);
        if (station != null && !station.discoverySourceRemoved) {
            station.discoverySourceRemoved = true;
            loadedStationCores.remove(station);
            scheduleNextOrderMaintenance(station, level.getGameTime());
            setDirty();
        }
    }

    public boolean canRegisterStation(BlockPos position) {
        BlockPos immutable = position.immutable();
        return find(immutable) != null || !hasNearbyStation(immutable);
    }

    /** 防止新区块候选点与已有站点重叠；自动网格把相邻站点控制在 1000～2000 格。 */
    private boolean hasNearbyStation(BlockPos position) {
        long minimum = (long) MIN_STATION_DISTANCE * MIN_STATION_DISTANCE;
        return nearbyGridCandidates(position, MIN_STATION_DISTANCE).stream()
                .anyMatch(station -> distanceSqr(station.position, position) <= minimum);
    }

    /** 登记手动放置的核心，并立即建立可用订单池。 */
    public void registerStation(ServerLevel level, BlockPos position) {
        BlockPos immutable = position.immutable();
        rejectedGeneratedStations.remove(immutable);
        excludedByStationConfig.remove(immutable);
        StationRecord station = find(immutable);
        if (station != null) station.discoverySourceRemoved = false;
        boolean newStation = station == null;
        if (newStation) {
            station = new StationRecord(immutable);
            addStationRecord(station);
        } else if (station.state == StationState.PENDING_GENERATION) {
            station.state = StationState.CONFIRMED;
            station.discoverySourceRemoved = false;
            station.destinationValidationComplete = true;
        }
        predictionValidation.cancel(station);
        updateLoadedCore(level, station);
        // Physical registration never activates outgoing orders. GUI access does that separately.
        setDirty();
    }

    /**
     * 登记经过区块状态验证的理论站点。记录不生成方块，只允许真实来源站把它作为目的地；
     * 结构必须在玩家首次探索新区块时通过正常世界生成落地。
     */
    public void registerPredictedStation(ServerLevel level, BlockPos position, ChunkPos candidateChunk) {
        BlockPos immutable = position.immutable();
        // 这是由 StructureSet 确定性推导出的目的地，不应套用手动站点的
        // 500 格物理防重规则；否则合法的未生成站点不会进入订单目的地库。
        if (rejectedGeneratedStations.contains(immutable) || find(immutable) != null) {
            return;
        }
        StationRecord station = new StationRecord(immutable);
        station.state = StationState.PENDING_GENERATION;
        station.destinationValidationComplete = true;
        station.candidateChunkX = candidateChunk.x;
        station.candidateChunkZ = candidateChunk.z;
        station.terrainValidated = true;
        recordInternalValidation(station);
        excludedByStationConfig.remove(immutable);
        // 理论站点只作为已确认可自然生成的目的地；结构真正生成前不维护来源订单池。
        station.nextOrderAttemptTick = level.getGameTime() + ORDER_GENERATION_INTERVAL_TICKS;
        addStationRecord(station);
        setDirty();
    }

    public void registerExternalPrediction(ServerLevel level, ExternalStationStructures.Prediction prediction,
                                           ChunkPos start, ExternalStationStructures.WorldPlan plan) {
        BlockPos core = prediction.core();
        StationRecord station = find(core);
        if (station != null && (station.state != StationState.PENDING_GENERATION || station.externalBinding == null)) return;
        excludedByStationConfig.remove(core);
        if (station == null) {
            station = new StationRecord(core.immutable());
            station.state = StationState.PENDING_GENERATION;
            station.nextOrderAttemptTick = level.getGameTime() + ORDER_GENERATION_INTERVAL_TICKS;
            addStationRecord(station);
        }
        station.externalBinding = prediction.bindingId();
        station.externalStructure = prediction.structureId();
        station.externalValidationRevision = plan.revision();
        station.destinationValidationComplete = true;
        station.candidateChunkX = start.x;
        station.candidateChunkZ = start.z;
        externalPlan = plan;
        hasExternalPredictions = true;
        if (level.hasChunkAt(core)) predictionValidation.schedule(station, level.getGameTime());
        setDirty();
    }

    public void rejectExternalPrediction(ServerLevel level, ExternalStationStructures.Prediction prediction) {
        StationRecord station = find(prediction.core());
        if (station != null && station.state == StationState.PENDING_GENERATION
                && prediction.bindingId().equals(station.externalBinding)
                && prediction.structureId().equals(station.externalStructure)) {
            discardExternalPrediction(level, station);
        }
    }

    public enum ExternalDestinationStatus { AVAILABLE, VERIFYING, INVALID }

    /** Gate acceptance of previously issued orders without loading the destination chunk. */
    public ExternalDestinationStatus checkExternalDestination(ServerLevel level, BlockPos destination) {
        StationRecord station = find(destination);
        if (excludedByStationConfig(destination)) return ExternalDestinationStatus.INVALID;
        if (station != null && station.state == StationState.PENDING_GENERATION && station.externalBinding == null) {
            if (!FreightGameplayConfig.generateWildDispatchStations()) return ExternalDestinationStatus.INVALID;
            if (!internalValidationCurrent(station)) {
                predictionValidation.schedule(station, level.getGameTime());
                return ExternalDestinationStatus.VERIFYING;
            }
        }
        if (station == null || station.state != StationState.PENDING_GENERATION || station.externalBinding == null) {
            return ExternalDestinationStatus.AVAILABLE;
        }
        StationState loaded = loadedExternalState(level, destination);
        if (loaded == StationState.CONFIRMED) {
            registerStation(level, destination);
            return ExternalDestinationStatus.AVAILABLE;
        }
        if (loaded == StationState.INVALID_EXISTING_CHUNK) {
            discardExternalPrediction(level, station);
            return ExternalDestinationStatus.INVALID;
        }

        var plan = ExternalStationStructures.world(level);
        if (station.destinationValidationComplete && station.externalValidationRevision == plan.revision()) {
            return ExternalDestinationStatus.AVAILABLE;
        }
        if (station.externalRevalidation == null && level.getGameTime() >= station.nextExternalRevalidationTick) {
            var check = new ExternalStationStructures.Revalidation(
                    new ExternalStationStructures.Prediction(station.externalBinding, station.externalStructure, station.position),
                    new ChunkPos(station.candidateChunkX, station.candidateChunkZ), plan);
            GeneratedMod.queueExternalDestinationRevalidation(level, check);
            station.externalRevalidation = check;
        }
        return ExternalDestinationStatus.VERIFYING;
    }

    void completeExternalRevalidation(ServerLevel level, ExternalStationStructures.Revalidation check, StationState result) {
        BlockPos destination = check.prediction().core();
        StationRecord station = find(destination);
        if (station == null || station.externalRevalidation != check) return;
        station.externalRevalidation = null;
        if (station.state != StationState.PENDING_GENERATION || check.plan() != ExternalStationStructures.world(level)
                || station.externalValidationRevision == check.plan().revision()) return;

        StationState loaded = loadedExternalState(level, destination);
        if (loaded != null) result = loaded;
        if (result == StationState.CONFIRMED) {
            registerStation(level, destination);
        } else if (result == StationState.INVALID_EXISTING_CHUNK) {
            discardExternalPrediction(level, station);
        } else if (result == StationState.PENDING_GENERATION) {
            registerExternalPrediction(level, check.prediction(), check.start(), check.plan());
        } else {
            station.nextExternalRevalidationTick = level.getGameTime() + 40L;
        }
    }

    private static StationState loadedExternalState(ServerLevel level, BlockPos destination) {
        var chunk = level.getChunkSource().getChunkNow(destination.getX() >> 4, destination.getZ() >> 4);
        if (chunk == null) return null;
        return chunk.getBlockState(destination).is(GeneratedMod.DISPATCH_STATION.get())
                ? StationState.CONFIRMED : StationState.INVALID_EXISTING_CHUNK;
    }

    private void discardExternalPrediction(ServerLevel level, StationRecord station) {
        removeStationRecord(level, station);
        for (StationRecord source : stations) source.orders.removeIf(order -> order.destination.equals(station.position));
        PlayerStationData.get(level).removeUnclaimedOrdersTo(station.position);
        setDirty();
    }

    /** 完成旧版 predicted 记录的无加载迁移；I/O 失败时清除排队标记，稍后重试。 */
    public void completePredictedValidation(ServerLevel level, BlockPos position, ChunkPos candidateChunk,
                                            StationState result) {
        StationRecord station = find(position);
        if (station == null || station.state != StationState.PENDING_GENERATION || station.externalBinding != null) return;
        station.destinationValidationQueued = false;
        if (result == null) {
            predictionValidation.schedule(station, level.getGameTime() + 40L);
            return;
        }
        if (result == StationState.EXCLUDED_BY_CONFIGURATION) {
            StationState loaded = loadedExternalState(level, position);
            if (loaded == StationState.CONFIRMED) {
                registerStation(level, position);
                return;
            }
            excludedByStationConfig.add(station.position);
            removeStationRecord(level, station);
            for (StationRecord source : stations) source.orders.removeIf(order -> order.destination.equals(position));
            PlayerStationData.get(level).removeUnclaimedOrdersTo(position);
            setDirty();
            return;
        }
        if (result == StationState.INVALID_EXISTING_CHUNK) {
            rejectGeneratedStation(level, position);
            return;
        }
        station.destinationValidationComplete = true;
        station.candidateChunkX = candidateChunk.x;
        station.candidateChunkZ = candidateChunk.z;
        recordInternalValidation(station);
        setDirty();
    }

    private static boolean internalValidationCurrent(StationRecord station) {
        String policy = WildStationStructureConfig.placementRules();
        return station.destinationValidationComplete && policy.equals(station.placementRules)
                && (policy.isEmpty() || station.internalValidationRevision == GeneratedMod.stationConfigurationRevision());
    }

    private static void recordInternalValidation(StationRecord station) {
        station.placementRules = WildStationStructureConfig.placementRules();
        station.internalValidationRevision = GeneratedMod.stationConfigurationRevision();
    }

    /** 登记默认 StructureSet 实际放置的站点，不再次触发远端站点生成。 */
    public boolean registerGeneratedStation(ServerLevel level, BlockPos position) {
        return registerGeneratedStation(level, position, true);
    }

    /** 登记数据包兼容结构实际放置的站点；兼容路径不受默认 StructureSet 网格限制。 */
    public boolean registerCompatGeneratedStation(ServerLevel level, BlockPos position) {
        return registerGeneratedStation(level, position, false);
    }

    /** Registration pump only: its worker has already applied the unchanged internal terrain rule. */
    public boolean registerValidatedGeneratedStation(ServerLevel level, BlockPos position) {
        return registerGeneratedStation(level, position, false);
    }

    private boolean registerGeneratedStation(ServerLevel level, BlockPos position, boolean requireInternalCandidate) {
        BlockPos immutable = position.immutable();
        if (requireInternalCandidate && !GeneratedMod.isInternalStationCandidate(level, immutable)) {
            return false;
        }
        boolean wasExcluded = excludedByStationConfig.remove(immutable);
        boolean wasRejected = rejectedGeneratedStations.remove(immutable) || wasExcluded;
        StationRecord station = find(immutable);
        if (station != null) {
            // 理论记录在结构真正生成后转为普通来源站，并首次建立订单池。
            boolean wasPredicted = station.state == StationState.PENDING_GENERATION;
            boolean wasRemoved = station.discoverySourceRemoved;
            station.state = StationState.CONFIRMED;
            station.discoverySourceRemoved = false;
            station.destinationValidationComplete = true;
            station.destinationValidationQueued = false;
            if (wasPredicted || wasRemoved || wasRejected) {
                predictionValidation.cancel(station);
                updateLoadedCore(level, station);
                setDirty();
            }
            // 返回值只表示该结构是否首次登记/从理论站点转为真实站点，用于播放一次生成音效。
            return wasPredicted || wasRemoved;
        }
        if (!wasRejected && hasNearbyStation(immutable)) {
            return false;
        }
        station = new StationRecord(immutable);
        addStationRecord(station);
        setDirty();
        return true;
    }

    public int stationCount() {
        return stations.size();
    }

    public List<FreightOrder> ordersAt(BlockPos position, long gameTime) {
        StationRecord station = find(position);
        if (station == null) {
            return List.of();
        }
        if (expireOrders(station, gameTime) > 0) {
            setDirty();
        }
        return Collections.unmodifiableList(new ArrayList<>(station.orders));
    }

    public FreightOrder orderAt(BlockPos position, int index, long gameTime) {
        StationRecord station = find(position);
        if (station == null) {
            return null;
        }
        if (expireOrders(station, gameTime) > 0) {
            setDirty();
        }
        return index >= 0 && index < station.orders.size() ? station.orders.get(index) : null;
    }

    public boolean removeOrder(BlockPos position, String orderId) {
        StationRecord station = find(position);
        if (station == null) {
            return false;
        }
        boolean removed = OrderPoolService.removeById(station.orders, orderId);
        if (removed) {
            setDirty();
        }
        return removed;
    }

    /** 每秒维护订单池：清理过期订单，并按每站点的五分钟计时器尝试补充一单。 */
    public void tick(ServerLevel level) {
        processRefreshBudget(level);
    }

    /** 菜单查询不再额外触发刷新，避免绕过每 tick 的全局预算。 */
    public boolean maintainOrders(ServerLevel level) {
        return false;
    }

    public void stationChunkChanged(ServerLevel level, long chunkKey, boolean loaded) {
        for (StationRecord station : stationCoreChunks.getOrDefault(chunkKey, Set.of())) {
            if (station.state == StationState.PENDING_GENERATION) {
                if (loaded && station.externalBinding != null && new ChunkPos(station.position).toLong() == chunkKey) {
                    predictionValidation.schedule(station, level.getGameTime());
                }
                continue;
            }
            if (loaded) updateLoadedCore(level, station);
            else if (java.util.Objects.equals(loadedStationCores.get(station), chunkKey)) {
                loadedStationCores.remove(station);
                orderMaintenance.cancel(station);
            }
        }
    }

    private void updateLoadedCore(ServerLevel level, StationRecord station) {
        if (level == null || station.state != StationState.CONFIRMED || station.discoverySourceRemoved) return;
        BlockPos core = DispatchStationBlock.stationCorePosition(level, station.position);
        if (!level.hasChunkAt(core) || !level.getBlockState(core).is(GeneratedMod.DISPATCH_STATION.get())) return;
        Long previous = loadedStationCores.put(station, new ChunkPos(core).toLong());
        if (previous == null && station.orderPoolActivated) orderMaintenance.schedule(station, level.getGameTime());
    }

    public boolean processRefreshBudget(ServerLevel level) {
        if (level == null) return false;
        long now = level.getGameTime();
        long configurationRevision = GeneratedMod.stationConfigurationRevision();
        if (checkedStationConfiguration != configurationRevision) {
            for (StationRecord station : stations) {
                if (station.state == StationState.PENDING_GENERATION && station.externalBinding == null
                        && (!internalValidationCurrent(station) || !station.orders.isEmpty())) {
                    predictionValidation.schedule(station, now);
                } else if (station.discoverySourceRemoved) {
                    scheduleNextOrderMaintenance(station, now);
                }
            }
            checkedStationConfiguration = configurationRevision;
        }
        boolean changed = false;
        if (!legacyRetargetQueue.isEmpty()) {
            StationRecord legacy = find(legacyRetargetQueue.removeFirst());
            if (legacy != null) changed = retargetProvisionalOrders(level, legacy);
        }
        for (int processed = 0; processed < REFRESH_BUDGET_PER_TICK; processed++) {
            StationRecord prediction = (processed % 2 == 0) ? predictionValidation.poll(now) : null;
            if (prediction != null) {
                changed |= maintainPrediction(level, prediction);
                continue;
            }
            StationRecord station = orderMaintenance.poll(now);
            if (station != null) {
                changed |= maintainStation(level, station);
                scheduleNextOrderMaintenance(station, now);
                continue;
            }
            prediction = predictionValidation.poll(now);
            if (prediction == null) break;
            changed |= maintainPrediction(level, prediction);
        }
        if (changed) setDirty();
        return changed;
    }

    private boolean maintainPrediction(ServerLevel level, StationRecord station) {
        if (station.state != StationState.PENDING_GENERATION) return false;
        if (station.externalBinding != null) {
            StationState loaded = loadedExternalState(level, station.position);
            if (loaded == null) return false;
            if (loaded == StationState.CONFIRMED) registerStation(level, station.position);
            else discardExternalPrediction(level, station);
            return true;
        }
        if (FreightGameplayConfig.generateWildDispatchStations()
                && !internalValidationCurrent(station) && !station.destinationValidationQueued) {
            station.destinationValidationQueued = GeneratedMod.queuePredictedDestinationValidation(level, station.position);
        }
        if (station.orders.isEmpty()) return false;
        station.orders.clear();
        return true;
    }

    private void scheduleNextOrderMaintenance(StationRecord station, long now) {
        if (find(station.position) != station) return;
        long next = Long.MAX_VALUE;
        if (station.discoverySourceRemoved || station.initialOrdersComplete && loadedStationCores.containsKey(station)) {
            for (FreightOrder order : station.orders) next = Math.min(next, order.createdAt() + ORDER_LIFETIME_TICKS);
        }
        if (!station.discoverySourceRemoved && loadedStationCores.containsKey(station) && station.orderPoolActivated) {
            next = Math.min(next, station.nextOrderAttemptTick);
        }
        if (next != Long.MAX_VALUE) orderMaintenance.schedule(station, Math.max(now + 1L, next));
        else orderMaintenance.cancel(station);
    }

    private boolean maintainStation(ServerLevel level, StationRecord station) {
        if (station.discoverySourceRemoved) return expireOrders(station, level.getGameTime()) > 0;
        if (!station.orderPoolActivated || !loadedStationCores.containsKey(station)) return false;
        BlockPos core = DispatchStationBlock.stationCorePosition(level, station.position);
        if (!level.hasChunkAt(core) || !level.getBlockState(core).is(GeneratedMod.DISPATCH_STATION.get())) {
            loadedStationCores.remove(station);
            return false;
        }
        boolean refilled = false;
        if (station.discoveryRefillPending) {
            station.discoveryRefillPending = false;
            int before = station.orders.size();
            fillOrders(level, station, 5);
            refilled = before != station.orders.size();
        }
        if (!station.initialOrdersComplete) {
            long now = level.getGameTime();
            if (now < station.nextOrderAttemptTick) return refilled;
            station.nextOrderAttemptTick = now + 20L;
            if (station.initialOrdersCreated < station.initialOrderTarget && addRandomGeneratedOrder(level, station))
                station.initialOrdersCreated++;
            if (station.initialOrdersCreated >= station.initialOrderTarget) {
                station.initialOrdersComplete = true;
                station.nextOrderAttemptTick = now + ORDER_GENERATION_INTERVAL_TICKS;
                station.refill.reset(station.nextOrderAttemptTick);
            }
            return true;
        }
        long gameTime = level.getGameTime();
        boolean changed = expireOrders(station, gameTime) > 0 || refilled;
        changed |= station.refill.accrue(gameTime, ORDER_GENERATION_INTERVAL_TICKS, station.nextOrderAttemptTick,
                Math.max(0, MAX_GENERATED_ORDERS - station.orders.size()));
        if (station.refill.canAttempt(gameTime)) {
            station.refill.attempted(gameTime, addRandomGeneratedOrder(level, station), 600L);
            changed = true;
        }
        long next = station.refill.displayDue();
        changed |= station.nextOrderAttemptTick != next;
        station.nextOrderAttemptTick = next;
        return changed;
    }

    private List<StationRecord> nearbyGridCandidates(BlockPos origin, int radiusBlocks) {
        return stationIndex.nearby(stations, origin, radiusBlocks);
    }

    private static long distanceSqr(BlockPos first, BlockPos second) {
        return OrderDestinationGeometry.horizontalDistanceSquared(first, second);
    }

    private static long horizontalDistanceSqr(BlockPos first, BlockPos second) {
        return distanceSqr(first, second);
    }

    public int generationRemainingSeconds(BlockPos position, long gameTime) {
        StationRecord station = find(position);
        if (station == null || station.orders.size() >= MAX_GENERATED_ORDERS) {
            return 0;
        }
        long remainingTicks = Math.max(0L, station.nextOrderAttemptTick - gameTime);
        return (int) Math.min(Integer.MAX_VALUE, (remainingTicks + 19L) / 20L);
    }

    /** 普通订单券使用：追加一单，订单栏已满时不消耗订单券。 */
    public boolean refreshWithTicket(ServerLevel level, BlockPos position, boolean special) {
        if (special) return false;
        StationRecord station = find(position);
        if (station == null || station.state != StationState.CONFIRMED) return false;
        expireOrders(station, level.getGameTime());
        if (station.orders.size() >= MAX_GENERATED_ORDERS) return false;
        if (!addRandomGeneratedOrder(level, station, false)) return false;
        activateExplicitOrderAction(level, station);
        setDirty();
        return true;
    }

    /** 创造模式调试工具使用：立即生成一单，但不突破配送站自身的订单池上限。 */
    public boolean forceGenerateOrder(ServerLevel level, BlockPos position) {
        StationRecord station = find(position);
        if (station == null) return false;
        expireOrders(station, level.getGameTime());
        // 调试刷新是显式的“生成一单”操作；满栏时只在确认有新目的地后替换最旧订单。
        FreightOrder order = createRandomOrder(level, station, true, cargoAllowedAt(level, station));
        if (order == null) return false;
        activateExplicitOrderAction(level, station);
        OrderPoolService.makeRoomForOne(station.orders, MAX_GENERATED_ORDERS);
        addGeneratedOrder(station, order);
        station.nextOrderAttemptTick = level.getGameTime() + ORDER_GENERATION_INTERVAL_TICKS;
        station.refill.reset(station.nextOrderAttemptTick);
        scheduleNextOrderMaintenance(station, level.getGameTime());
        setDirty();
        return true;
    }

    /** Called by the validated server GUI factory; repeat/multiplayer opens are idempotent. */
    public void onOrdersGuiOpened(ServerLevel level, BlockPos position) {
        BlockPos core = cn.blockforge.generated.createareofreight.block.DispatchStationBlock.stationCorePosition(level, position);
        var blocks = new cn.blockforge.generated.createareofreight.infrastructure.minecraft.LoadedStationBlocks(level);
        var state = blocks.read(core);
        if (state == null || !state.is(GeneratedMod.DISPATCH_STATION.get())) return;
        StationRecord station = find(position);
        if (station == null || station.state != StationState.CONFIRMED || station.discoverySourceRemoved) {
            registerStation(level, position);
            station = find(position);
        }
        if (station.orderPoolActivated) return;
        station.orderPoolActivated = true;
        station.initialOrderTarget = 3 + level.random.nextInt(3);
        station.initialOrdersComplete = false;
        station.nextOrderAttemptTick = level.getGameTime();
        updateLoadedCore(level, station);
        if (loadedStationCores.containsKey(station)) orderMaintenance.schedule(station, level.getGameTime());
        setDirty();
    }

    public boolean ordersActivated(BlockPos position) {
        StationRecord station = find(position);
        return station != null && station.orderPoolActivated;
    }

    public boolean initialOrdersPending(BlockPos position) {
        StationRecord station = find(position);
        return station != null && station.orderPoolActivated && !station.initialOrdersComplete;
    }

    public List<BlockPos> platformEdgeChecks(BlockPos position) {
        StationRecord station = find(position);
        return station == null ? null : station.platformEdgeChecks;
    }

    public void rememberPlatformEdgeChecks(BlockPos position, List<BlockPos> positions) {
        StationRecord station = find(position);
        if (station != null && !java.util.Objects.equals(station.platformEdgeChecks, positions)) {
            station.platformEdgeChecks = List.copyOf(positions);
            setDirty();
        }
    }

    /** Explicit ticket/debug actions retain their one-order behaviour without granting a fresh batch. */
    private void activateExplicitOrderAction(ServerLevel level, StationRecord station) {
        if (!station.orderPoolActivated) {
            station.orderPoolActivated = true;
            station.initialOrdersComplete = true;
            updateLoadedCore(level, station);
            scheduleNextOrderMaintenance(station, level.getGameTime());
            setDirty();
        }
    }

    private static int expireOrders(StationRecord station, long gameTime) {
        return OrderPoolService.expire(station.orders, gameTime);
    }

    /** 第二座站出现后，把单站阶段的临时订单切换为真实目的地。 */
    private boolean retargetProvisionalOrders(ServerLevel level, StationRecord source) {
        boolean changed = false;
        for (int i = source.orders.size() - 1; i >= 0; i--) {
            FreightOrder order = source.orders.get(i);
            if (!order.destination.equals(source.position)) continue;
            StationRecord destination = chooseDestination(level, source);
            if (destination == null) source.orders.remove(i);
            else {
                source.orders.set(i, order.withDestination(level, source.position, destination.position));
                recordDestination(source, destination.position);
            }
            changed = true;
        }
        return changed;
    }

    private void fillOrders(ServerLevel level, StationRecord station, int targetCount) {
        var allowed = cargoAllowedAt(level, station);
        while (station.orders.size() < Math.min(MAX_GENERATED_ORDERS, targetCount)
                && addRandomGeneratedOrder(level, station, true, allowed)) { }
    }

    private boolean addRandomGeneratedOrder(ServerLevel level, StationRecord station) {
        return addRandomGeneratedOrder(level, station, true);
    }

    private boolean addRandomGeneratedOrder(ServerLevel level, StationRecord station, boolean includeAnimals) {
        return addRandomGeneratedOrder(level, station, includeAnimals, cargoAllowedAt(level, station));
    }

    private static Predicate<String> cargoAllowedAt(ServerLevel level, StationRecord station) {
        return CargoPlacementConfig.atWildStation(level, station.position);
    }

    private boolean addRandomGeneratedOrder(ServerLevel level, StationRecord station, boolean includeAnimals,
                                            Predicate<String> allowed) {
        FreightOrder order = createRandomOrder(level, station, includeAnimals, allowed);
        if (order == null) return false;
        addGeneratedOrder(station, order);
        return true;
    }

    private FreightOrder createRandomOrder(ServerLevel level, StationRecord station, boolean includeAnimals,
                                           Predicate<String> allowed) {
        var templates = FreightOrdersConfig.templates().stream().filter(template ->
                CargoTemplateResolver.canResolve(template, allowed, null)).toList();
        var generation = includeAnimals ? AnimalOrderConfig.choose(level, templates, ignored -> true)
                : new AnimalOrderConfig.Generation(FreightOrdersConfig.select(level.random, templates), null);
        if (generation == null || generation.template() == null) return null;
        var cargo = generation.animal() == null ? generation.template().resolveCargoTemplate(level.random, null, allowed) : null;
        if (cargo == null && generation.animal() == null) return null;
        StationRecord destination = chooseDestination(level, station, generation.template());
        if (destination == null || destination.position.equals(station.position)) return null;
        return generation.animal() == null
                ? FreightOrderFactory.createWild(level, station.position, destination.position, generation.template(), cargo)
                : FreightOrderFactory.createAnimal(level, station.position, destination.position, generation.template(),
                        generation.animal(), id -> station.orders.stream().anyMatch(order -> order.id().equals(id)));
    }

    private StationRecord chooseDestinationFromKnownCandidates(ServerLevel level, StationRecord source,
                                                                FreightOrdersConfig.OrderTemplate template) {
        if (template.fixedDestination() != null) {
            StationRecord fixed = find(template.fixedDestination());
            return fixed != null && isEligibleDestination(fixed)
                    && template.acceptsDestinationDistance(source.position, fixed.position) ? fixed : null;
        }
        return chooseDestinationFromCandidates(level, source, destinationCandidates(source,
                template.resolveMinimumDestinationDistance(), template.resolveMaximumDestinationDistance()));
    }

    private StationRecord chooseDestination(ServerLevel level, StationRecord source,
                                             FreightOrdersConfig.OrderTemplate template) {
        if (template.fixedDestination() != null) return chooseDestinationFromKnownCandidates(level, source, template);
        if (!template.hasCustomDestinationDistance()) return chooseDestination(level, source);
        int minimum = template.resolveMinimumDestinationDistance();
        int maximum = template.resolveMaximumDestinationDistance();
        GeneratedMod.queueDestinationDiscovery(level, source.position, minimum, maximum);
        return chooseDestinationFromCandidates(level, source, destinationCandidates(source, minimum, maximum));
    }

    /** 来源站优先轮换历史窗口之外的目的地；候选池范围由订单距离配置决定。 */
    private StationRecord chooseDestination(ServerLevel level, StationRecord source) {
        discoverDestinationsAround(level, source.position);
        List<StationRecord> candidates = destinationCandidates(source);
        if (candidates.isEmpty()) {
            // 新世界首批刷新：候选池还没被后台队列填充时，花短时间预算直接解析出
            // 至少一个目的地，保证本次刷新能立即拿到目的地，剩余区域仍走后台。
            GeneratedMod.ensureSeededDestinationStations(level, source.position, 1);
            candidates = destinationCandidates(source);
        }
        return chooseDestinationFromCandidates(level, source, candidates);
    }

    private List<StationRecord> destinationCandidates(StationRecord source) {
        return destinationCandidates(source, OrderDestinationDistanceConfig.normalMinDistance(),
                OrderDestinationDistanceConfig.normalMaxDistance());
    }

    private List<StationRecord> destinationCandidates(StationRecord source, int minimumDistance, int maximumDistance) {
        return nearbyGridCandidates(source.position, maximumDistance).stream()
                .filter(station -> station != source)
                .filter(this::isEligibleDestination)
                .filter(station -> OrderDestinationGeometry.within(source.position, station.position,
                        minimumDistance, maximumDistance, false))
                .toList();
    }

    /** Only the discovery scheduler needs the threshold, with the same eligibility and distance rules. */
    boolean hasEnoughDestinationCandidates(BlockPos sourcePosition, int minimumDistance, int maximumDistance, int limit) {
        return maximumDistance > minimumDistance && stationIndex.hasAtLeastNearby(stations, sourcePosition, maximumDistance,
                limit, station -> !station.position.equals(sourcePosition) && isEligibleDestination(station)
                        && OrderDestinationGeometry.within(sourcePosition, station.position,
                                minimumDistance, maximumDistance, false, false));
    }

    /**
     * 后台首次找到目的地时立即补足来源站的初始订单池，不再等待下一次五分钟维护周期。
     * 只处理真实来源站，避免理论站点在登记过程中递归扩张目的地网络。
     */
    void refillAfterDestinationDiscovery(ServerLevel level, BlockPos sourcePosition) {
        StationRecord source = find(sourcePosition);
        if (source == null || source.state != StationState.CONFIRMED || !source.orderPoolActivated || source.orders.size() >= 5) return;
        if (!source.initialOrdersComplete) {
            source.nextOrderAttemptTick = Math.min(source.nextOrderAttemptTick, level.getGameTime());
            if (loadedStationCores.containsKey(source)) orderMaintenance.schedule(source, level.getGameTime());
            return;
        }
        // A new station's initial grant is a lifetime count, not an always-full pool.
        if (source.initialOrderTarget > 0) return;
        source.discoveryRefillPending = true;
        if (loadedStationCores.containsKey(source)) orderMaintenance.schedule(source, level.getGameTime());
    }

    private StationRecord chooseDestinationFromCandidates(ServerLevel level, StationRecord source,
                                                           List<StationRecord> candidates) {
        return OrderServices.destinations().choose(candidates, station -> station.position,
                source.destinationHistory, source.lastDestination, source.consecutiveDestinationCount,
                MAX_DESTINATIONS_PER_STATION, MAX_CONSECUTIVE_DESTINATIONS,
                FreightGameplayConfig.repeatDestinationChancePercent(), true, level.random::nextInt);
    }


    private StationRecord find(BlockPos position) {
        return stationIndex.at(position);
    }

    private void addStationRecord(StationRecord station) {
        if (station.externalBinding != null) hasExternalPredictions = true;
        stationIndex.add(station);
        stations.add(station);
        for (BlockPos core : DispatchStationBlock.stationCoreCandidates(station.position)) {
            stationCoreChunks.computeIfAbsent(new ChunkPos(core).toLong(), key -> new HashSet<>()).add(station);
        }
        if (checkedStationConfiguration != Long.MIN_VALUE && station.state == StationState.PENDING_GENERATION
                && station.externalBinding == null && !internalValidationCurrent(station)) {
            predictionValidation.schedule(station, 0L);
        }
    }

    private void removeStationRecord(ServerLevel level, StationRecord station) {
        forgetDiscoverySource(level, station.position);
        stationIndex.remove(station);
        stations.remove(station);
        loadedStationCores.remove(station);
        orderMaintenance.cancel(station);
        predictionValidation.cancel(station);
        for (BlockPos core : DispatchStationBlock.stationCoreCandidates(station.position)) {
            long key = new ChunkPos(core).toLong();
            Set<StationRecord> records = stationCoreChunks.get(key);
            if (records != null && records.remove(station) && records.isEmpty()) stationCoreChunks.remove(key);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        FreightDataVersions.writeSavedData(tag);
        ListTag stationTags = new ListTag();
        for (StationRecord station : stations) {
            stationTags.add(station.save());
        }
        tag.put("Stations", stationTags);
        ListTag rejectedTags = new ListTag();
        for (BlockPos position : rejectedGeneratedStations) {
            CompoundTag rejected = new CompoundTag();
            rejected.putInt("X", position.getX());
            rejected.putInt("Y", position.getY());
            rejected.putInt("Z", position.getZ());
            rejectedTags.add(rejected);
        }
        tag.put("RejectedGeneratedStations", rejectedTags);
        tag.putLongArray("ExcludedByStationConfig", excludedByStationConfig.stream().mapToLong(BlockPos::asLong).toArray());
        return tag;
    }

    private static void recordDestination(StationRecord station, BlockPos destination) {
        BlockPos immutable = destination.immutable();
        var progress = OrderServices.destinations().advance(
                station.lastDestination, station.consecutiveDestinationCount, immutable);
        station.lastDestination = progress.lastDestination();
        station.consecutiveDestinationCount = progress.consecutiveCount();
        OrderServices.destinations().remember(
                station.destinationHistory, immutable, MAX_DESTINATIONS_PER_STATION);
    }

    private static void addGeneratedOrder(StationRecord station, FreightOrder order) {
        station.orders.add(order);
        recordDestination(station, order.destination());
    }

    private static final class StationRecord {
        private final BlockPos position;
        private final List<FreightOrder> orders = new ArrayList<>();
        private final List<BlockPos> destinationHistory = new ArrayList<>();
        private BlockPos lastDestination;
        private int consecutiveDestinationCount;
        private long nextOrderAttemptTick;
        private final cn.blockforge.generated.createareofreight.application.order.OrderRefillClock refill =
                new cn.blockforge.generated.createareofreight.application.order.OrderRefillClock();
        private StationState state = StationState.CONFIRMED;
        private boolean orderPoolActivated;
        private boolean initialOrdersComplete;
        private int initialOrderTarget;
        private int initialOrdersCreated;
        private List<BlockPos> platformEdgeChecks;
        /** 仅停止已拆除野外站的来源查询，保留网络记录及原有订单，重建后恢复。 */
        private boolean discoverySourceRemoved;
        /** 旧版 predicted 记录必须完成一次候选起始区块检查后才能进入订单池。 */
        private boolean destinationValidationComplete = true;
        private transient boolean discoveryRefillPending;
        private transient boolean destinationValidationQueued;
        private int candidateChunkX;
        private String placementRules = "";
        private long internalValidationRevision = Long.MIN_VALUE;
        private int candidateChunkZ;
        private ResourceLocation externalBinding;
        private ResourceLocation externalStructure;
        private transient long externalValidationRevision;
        private transient ExternalStationStructures.Revalidation externalRevalidation;
        private transient long nextExternalRevalidationTick;
        private boolean terrainValidated;

        private StationRecord(BlockPos position) {
            this.position = position.immutable();
        }

        private BlockPos position() {
            return position;
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("X", position.getX());
            tag.putInt("Y", position.getY());
            tag.putInt("Z", position.getZ());
            tag.putLong("NextOrderAttemptTick", nextOrderAttemptTick);
            refill.save(tag);
            if (lastDestination != null) {
                tag.putInt("LastDestinationX", lastDestination.getX());
                tag.putInt("LastDestinationY", lastDestination.getY());
                tag.putInt("LastDestinationZ", lastDestination.getZ());
            }
            tag.putInt("ConsecutiveDestinationCount", consecutiveDestinationCount);
            tag.putString("StationState", state.name());
            tag.putBoolean("OrderPoolActivated", orderPoolActivated);
            tag.putBoolean("InitialOrdersComplete", initialOrdersComplete);
            tag.putInt("InitialOrderTarget", initialOrderTarget);
            tag.putInt("InitialOrdersCreated", initialOrdersCreated);
            if (platformEdgeChecks != null) {
                ListTag checks = new ListTag();
                for (BlockPos position : platformEdgeChecks) {
                    CompoundTag entry = new CompoundTag();
                    entry.putInt("X", position.getX()); entry.putInt("Y", position.getY()); entry.putInt("Z", position.getZ());
                    checks.add(entry);
                }
                tag.put("PlatformEdgeChecks", checks);
            }
            tag.putBoolean("DiscoverySourceRemoved", discoverySourceRemoved);
            // 保留旧字段，方便旧工具读取；新版本以 StationState 为准。
            tag.putBoolean("Predicted", state == StationState.PENDING_GENERATION);
            tag.putBoolean("DestinationValidationComplete", destinationValidationComplete);
            if (state == StationState.PENDING_GENERATION && destinationValidationComplete) {
                tag.putInt("CandidateChunkX", candidateChunkX);
                tag.putInt("CandidateChunkZ", candidateChunkZ);
                if (!placementRules.isEmpty()) tag.putString("StationPlacementRules", placementRules);
            }
            if (state == StationState.PENDING_GENERATION && externalBinding != null && externalStructure != null) {
                tag.putString("ExternalBinding", externalBinding.toString());
                tag.putString("ExternalStructure", externalStructure.toString());
            }
            // 地形校验结论按世界种子持久化：噪声筛选结果确定性不变，
            // 重启后不再对每个理论站点重跑完整高度校验，避免载入后首几分钟的主线程卡顿。
            tag.putBoolean("TerrainValidated", terrainValidated);
            ListTag orderTags = new ListTag();
            for (FreightOrder order : orders) {
                orderTags.add(order.save());
            }
            tag.put("Orders", orderTags);
            ListTag destinationTags = new ListTag();
            for (BlockPos destination : destinationHistory) {
                CompoundTag destinationTag = new CompoundTag();
                destinationTag.putInt("X", destination.getX());
                destinationTag.putInt("Y", destination.getY());
                destinationTag.putInt("Z", destination.getZ());
                destinationTags.add(destinationTag);
            }
            tag.put("DestinationHistory", destinationTags);
            return tag;
        }

        private static StationRecord load(CompoundTag tag) {
            StationRecord station = new StationRecord(new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z")));
            if (tag.contains("StationState", Tag.TAG_STRING)) {
                try {
                    station.state = StationState.valueOf(tag.getString("StationState"));
                } catch (IllegalArgumentException ignored) {
                    station.state = tag.getBoolean("Predicted")
                            ? StationState.PENDING_GENERATION : StationState.CONFIRMED;
                }
            } else {
                station.state = tag.getBoolean("Predicted")
                        ? StationState.PENDING_GENERATION : StationState.CONFIRMED;
            }
            // Legacy confirmed stations keep their existing pools and timers, including empty pools.
            station.orderPoolActivated = tag.contains("OrderPoolActivated", Tag.TAG_BYTE)
                    ? tag.getBoolean("OrderPoolActivated") : station.state == StationState.CONFIRMED;
            station.initialOrdersComplete = tag.contains("InitialOrdersComplete", Tag.TAG_BYTE)
                    ? tag.getBoolean("InitialOrdersComplete") : station.orderPoolActivated;
            station.initialOrderTarget = Math.max(0, Math.min(5, tag.getInt("InitialOrderTarget")));
            if (!station.initialOrdersComplete && station.orderPoolActivated && station.initialOrderTarget < 3)
                station.initialOrderTarget = 3;
            station.initialOrdersCreated = Math.max(0, Math.min(station.initialOrderTarget, tag.getInt("InitialOrdersCreated")));
            if (tag.contains("PlatformEdgeChecks", Tag.TAG_LIST)) {
                ListTag checks = tag.getList("PlatformEdgeChecks", Tag.TAG_COMPOUND);
                List<BlockPos> positions = new ArrayList<>();
                for (int i = 0; i < Math.min(checks.size(), 20000); i++) {
                    CompoundTag entry = checks.getCompound(i);
                    BlockPos position = new BlockPos(entry.getInt("X"), entry.getInt("Y"), entry.getInt("Z"));
                    if (Math.abs((long) position.getX() - station.position.getX()) <= 33
                            && Math.abs((long) position.getZ() - station.position.getZ()) <= 33
                            && position.getY() == station.position.getY() - 1) positions.add(position);
                }
                station.platformEdgeChecks = List.copyOf(positions);
            }
            station.destinationValidationComplete = station.state == StationState.CONFIRMED
                    || tag.getBoolean("DestinationValidationComplete");
            station.candidateChunkX = tag.getInt("CandidateChunkX");
            station.candidateChunkZ = tag.getInt("CandidateChunkZ");
            station.placementRules = tag.getString("StationPlacementRules");
            if (station.state == StationState.PENDING_GENERATION) {
                String savedBinding = tag.getString("ExternalBinding");
                String savedStructure = tag.getString("ExternalStructure");
                ResourceLocation binding = ResourceIdReader.parse(savedBinding);
                ResourceLocation structure = ResourceIdReader.parse(savedStructure);
                if (binding != null && structure != null) {
                    station.externalBinding = binding;
                    station.externalStructure = structure;
                } else if (claimsExternalStation(savedBinding) || claimsExternalStation(savedStructure)) {
                    // Only built-in predictions with no external identity can keep their old validation.
                    station.destinationValidationComplete = false;
                }
            }
            station.terrainValidated = tag.getBoolean("TerrainValidated");
            // 旧存档没有此字段时视为正常来源站。
            station.discoverySourceRemoved = tag.getBoolean("DiscoverySourceRemoved");
            station.nextOrderAttemptTick = tag.getLong("NextOrderAttemptTick");
            station.refill.load(tag);
            if (tag.contains("LastDestinationX", Tag.TAG_INT)) {
                station.lastDestination = new BlockPos(tag.getInt("LastDestinationX"), tag.getInt("LastDestinationY"),
                        tag.getInt("LastDestinationZ"));
                station.consecutiveDestinationCount = Math.max(0, tag.getInt("ConsecutiveDestinationCount"));
            }
            ListTag orderTags = tag.getList("Orders", Tag.TAG_COMPOUND);
            for (int i = 0; i < orderTags.size() && i < MAX_GENERATED_ORDERS; i++) {
                FreightOrder order = FreightOrder.load(orderTags.getCompound(i));
                station.orders.add(order);
                if (station.destinationHistory.size() < MAX_DESTINATIONS_PER_STATION
                        && !station.destinationHistory.contains(order.destination)) {
                    station.destinationHistory.add(order.destination);
                }
            }
            ListTag destinationTags = tag.getList("DestinationHistory", Tag.TAG_COMPOUND);
            for (int i = 0; i < destinationTags.size() && station.destinationHistory.size() < MAX_DESTINATIONS_PER_STATION; i++) {
                CompoundTag destinationTag = destinationTags.getCompound(i);
                BlockPos destination = new BlockPos(destinationTag.getInt("X"), destinationTag.getInt("Y"), destinationTag.getInt("Z"));
                if (!station.destinationHistory.contains(destination)) {
                    station.destinationHistory.add(destination);
                }
            }
            if (station.lastDestination == null && !station.orders.isEmpty()) {
                station.lastDestination = station.orders.get(station.orders.size() - 1).destination.immutable();
                station.consecutiveDestinationCount = 0;
                for (int i = station.orders.size() - 1; i >= 0
                        && station.orders.get(i).destination.equals(station.lastDestination); i--) {
                    station.consecutiveDestinationCount++;
                }
            }
            return station;
        }

        private static boolean claimsExternalStation(String savedId) {
            // A previous reader created this ID from an absent field and could write it back.
            return !savedId.isBlank() && !savedId.equals("minecraft:");
        }
    }

    public static final class FreightOrder {
        private final String id;
        private final String cargoType;
        /** 订单生成时锁定的奖励池 ID；旧存档缺失时等同货物类型。 */
        private final String rewardPool;
        /** 订单配置中的模板 ID 与来源；用于接取、提交和取消事件稳定识别订单定义。 */
        private final String orderTemplateId;
        private final OrderTemplateSource orderTemplateSource;
        private final boolean express;
        private final int distanceBlocks;
        private final int weight;
        private final int width;
        private final int height;
        private final int length;
        /** 接单时使用的 cargos 目录 NBT；空字符串按规格使用内置默认文件。 */
        private final String cargoTemplate;
        private final int payout;
        private final long timeLimitTicks;
        private final long createdAt;
        private final BlockPos destination;
        /** 生成订单时计算并持久化的距离奖励规模百分比，不在界面中展示。 */
        private final int rewardScalePercent;
        private final long rewardSeed;
        /** 玩家订单指定的平台编号；-1 表示按平台编号顺序自动选择。 */
        private final int assignedPlatformNumber;
        private final boolean friendOrder;
        private final String destinationName;
        /** 订单生成时锁定的结构化介绍快照。 */
        private final OrderIntroduction introduction;
        /** 非空时表示词条订单；保存的是确认后的稳定词条 ID 快照。 */
        private AnimalOrderRequirement animalRequirement;
        private cn.blockforge.generated.createareofreight.application.order.RouteOrderPath routePath;
        private String modifierData = "";
        private OrderEconomyQuote economy = OrderEconomyQuote.NONE;
        private OrderRewardOptions rewardOptions = OrderRewardOptions.ALL;
        /** 仅用于客户端显示；由服务端序列化订单时生成，不写入世界存档。 */
        private List<ItemStack> rewardPreview = List.of();
        private int rewardPreviewTotal;
        /** 词条订单的服务端解析结果，避免客户端使用自己的词条配置重新解释。 */
        private String displayOrderType = "";

        FreightOrder(String id, String cargoType, boolean express, int distanceBlocks, int weight, int width,
                     int height, int length, int payout, long timeLimitTicks, long createdAt,
                     BlockPos destination, int assignedPlatformNumber, String destinationName,
                     int rewardScalePercent, long rewardSeed, boolean friendOrder, String cargoTemplate,
                     String rewardPool, OrderIntroduction introduction, String orderTemplateId,
                     OrderTemplateSource orderTemplateSource) {
            this.id = id;
            this.friendOrder = friendOrder;
            this.cargoType = cargoType;
            this.rewardPool = rewardPool == null || rewardPool.isBlank() ? cargoType : rewardPool;
            this.orderTemplateId = orderTemplateId == null ? "" : orderTemplateId;
            this.orderTemplateSource = orderTemplateSource == null
                    ? OrderTemplateSource.UNKNOWN : orderTemplateSource;
            this.express = express;
            this.distanceBlocks = Math.max(1, distanceBlocks);
            this.weight = weight;
            this.width = width;
            this.height = height;
            this.length = length;
            this.cargoTemplate = cargoTemplate == null ? "" : cargoTemplate;
            this.payout = payout;
            this.timeLimitTicks = timeLimitTicks;
            this.createdAt = createdAt;
            this.destination = destination.immutable();
            this.destinationName = destinationName == null || destinationName.isBlank() ? "野外配送站" : destinationName;
            this.introduction = introduction == null ? OrderIntroduction.EMPTY : introduction;
            this.rewardScalePercent = Math.max(1, rewardScalePercent);
            this.rewardSeed = rewardSeed;
            this.assignedPlatformNumber = assignedPlatformNumber > 0 ? assignedPlatformNumber : -1;
        }

        private FreightOrder withDestination(ServerLevel level, BlockPos origin, BlockPos destination) {
            int dx = destination.getX() - origin.getX();
            int dz = destination.getZ() - origin.getZ();
            int newDistanceBlocks = FreightOrderRules.horizontalDistanceBlocks(dx, dz);
            long newTimeLimitTicks = express ? FreightOrderRules.timeLimitTicks(newDistanceBlocks) : 0L;
            int newScale = FreightOrderRules.rewardScalePercent(dx, dz);
            int newPayout = FreightOrderRules.scaledPayout(
                    18L + newDistanceBlocks / 2L + (long) weight * 12L, newScale);
            String newDestinationName = FreightOrderRules.destinationName(level, destination);
            // Only provisional wilderness orders are reassigned here.
            FreightOrdersConfig.OrderTemplate template = FreightOrdersConfig.templates().stream()
                    .filter(candidate -> candidate.id().equals(orderTemplateId)).findFirst().orElse(null);
            OrderIntroduction newIntroduction = FreightOrderFactory.resolveIntroduction(level,
                    new OrderIntroductionVariableContext(id, orderTemplateId, orderTemplateSource,
                            express ? "express" : "normal", express, cargoType, cargoTemplate,
                            width, height, length, weight, newDistanceBlocks, rewardPool, newScale, newPayout,
                            newTimeLimitTicks, rewardOptions.generalEnabled(), rewardOptions.specialEnabled(),
                            rewardOptions.experienceEnabled(), level.dimension().location(), origin, destination,
                            newDestinationName), rewardSeed, template);
            return copyOrderOptionsTo(new FreightOrder(id, cargoType, express, newDistanceBlocks, weight, width, height, length,
                    newPayout, newTimeLimitTicks, createdAt, destination, assignedPlatformNumber,
                    newDestinationName, newScale, rewardSeed, friendOrder, cargoTemplate, rewardPool,
                    newIntroduction, orderTemplateId, orderTemplateSource)).quoteEconomy(level, origin);
        }

        public static FreightOrder createPlayer(ServerLevel level, BlockPos source, BlockPos destination) {
            var specifications = CargoServices.specifications().randomOrderSpecifications();
            int[] size = specifications.isEmpty() ? new int[]{1, 1, 1}
                    : specifications.get(level.random.nextInt(specifications.size())).dimensions();
            return createPlayer(level, source, destination, size[0], size[1], size[2]);
        }

        public static FreightOrder createPlayer(ServerLevel level, BlockPos source, BlockPos destination,
                                                int width, int height, int length) {
            FreightOrdersConfig.OrderTemplate template = FreightOrdersConfig.select(level.random);
            FreightOrdersConfig.ResolvedCargoTemplate cargo = template.resolveCargoTemplate(
                    level.random, new int[]{width, height, length});
            return createPlayer(level, source, destination, cargo.width(), cargo.height(), cargo.length(), template,
                    OrderTemplateSource.NORMAL, cargo.file());
        }

        public static FreightOrder createPlayer(ServerLevel level, BlockPos source, BlockPos destination,
                                                int width, int height, int length,
                                                FreightOrdersConfig.OrderTemplate template) {
            FreightOrdersConfig.ResolvedCargoTemplate cargo = template.resolveCargoTemplate(
                    level.random, new int[]{width, height, length});
            return createPlayer(level, source, destination, cargo.width(), cargo.height(), cargo.length(), template,
                    OrderTemplateSource.NORMAL, cargo.file());
        }

        public static FreightOrder createPlayer(ServerLevel level, BlockPos source, BlockPos destination,
                                                int width, int height, int length,
                                                FreightOrdersConfig.OrderTemplate template,
                                                OrderTemplateSource templateSource) {
            FreightOrdersConfig.ResolvedCargoTemplate cargo = template.resolveCargoTemplate(
                    level.random, new int[]{width, height, length});
            return createPlayer(level, source, destination, cargo.width(), cargo.height(), cargo.length(), template,
                    templateSource, cargo.file());
        }

        public static FreightOrder createPlayer(ServerLevel level, BlockPos source, BlockPos destination,
                                                int width, int height, int length,
                                                FreightOrdersConfig.OrderTemplate template,
                                                OrderTemplateSource templateSource, String selectedCargoTemplate) {
            return FreightOrderFactory.createPlayer(level, source, destination, width, height, length,
                    template, templateSource, selectedCargoTemplate);
        }

        public String id() {
            return id;
        }

        public cn.blockforge.generated.createareofreight.application.order.RouteOrderPath routePath() { return routePath; }

        FreightOrder withRoutePath(cn.blockforge.generated.createareofreight.application.order.RouteOrderPath path) {
            routePath = path;
            return this;
        }

        public String cargoType() {
            return cargoType;
        }

        public String rewardPool() {
            return rewardPool;
        }

        public String destinationName() {
            return destinationName;
        }

        public OrderIntroduction introduction() {
            return introduction;
        }

        public boolean express() {
            return express;
        }

        public String orderType() {
            if (!displayOrderType.isBlank()) return displayOrderType;
            return modifierData.isBlank() ? (express ? "快递" : "普通")
                    : ModifierOrderSnapshot.decode(modifierData).attributes().displayOrderType();
        }

        public List<ItemStack> rewardPreview() {
            return rewardPreview;
        }

        public int rewardPreviewTotal() { return Math.max(rewardPreviewTotal, rewardPreview.size()); }

        /** 返回实际水平货运距离，单位为方块。 */
        public int distanceBlocks() {
            return distanceBlocks;
        }

        /** 兼容旧调用名；返回实际水平货运距离（方块）。 */
        public int distanceChunks() {
            return distanceBlocks;
        }

        public int weight() {
            return weight;
        }

        public int width() {
            return width;
        }

        public int height() {
            return height;
        }

        public int length() {
            return length;
        }

        public static FreightOrder createModifier(ServerLevel level, BlockPos source, BlockPos destination,
                                                  ModifierOrderSnapshot snapshot) {
            return FreightOrderFactory.createModifier(level, source, destination, snapshot);
        }

        public String cargoTemplate() {
            return cargoTemplate;
        }

        public String orderTemplateId() { return orderTemplateId; }

        public OrderTemplateSource orderTemplateSource() { return orderTemplateSource; }

        public String modifierData() { return modifierData; }

        public boolean modifierOrder() { return !modifierData.isBlank(); }

        public int payout() {
            return payout;
        }

        public int rewardScalePercent() {
            return rewardScalePercent;
        }

        public long rewardSeed() {
            return rewardSeed;
        }

        public long timeLimitTicks() {
            return timeLimitTicks;
        }

        public long createdAt() {
            return createdAt;
        }

        public long remainingTicks(long gameTime) {
            return Math.max(0L, ORDER_LIFETIME_TICKS - Math.max(0L, gameTime - createdAt));
        }

        public int assignedPlatformNumber() {
            return assignedPlatformNumber;
        }

        public boolean friendOrder() {
            return friendOrder;
        }

        public FreightOrder withFriend(boolean friend) {
            return copyOrderOptionsTo(new FreightOrder(id, cargoType, express, distanceBlocks, weight, width, height, length,
                    payout, timeLimitTicks, createdAt, destination, assignedPlatformNumber, destinationName,
                    rewardScalePercent, rewardSeed, friend, cargoTemplate, rewardPool, introduction,
                    orderTemplateId, orderTemplateSource));
        }

        public FreightOrder withAssignedPlatformNumber(int platformNumber) {
            return copyOrderOptionsTo(new FreightOrder(id, cargoType, express, distanceBlocks, weight, width, height, length,
                    payout, timeLimitTicks, createdAt, destination, platformNumber, destinationName,
                    rewardScalePercent, rewardSeed, friendOrder, cargoTemplate, rewardPool, introduction,
                    orderTemplateId, orderTemplateSource));
        }

        private FreightOrder copyOrderOptionsTo(FreightOrder target) {
            target.modifierData = modifierData;
            target.animalRequirement = animalRequirement;
            target.routePath = routePath;
            target.economy = economy;
            return target.withRewardOptions(rewardOptions);
        }

        FreightOrder withRewardOptions(OrderRewardOptions options) {
            rewardOptions = options;
            return this;
        }

        FreightOrder quoteEconomy(ServerLevel level, BlockPos origin) {
            economy = OrderEconomyRegistry.quote(new PricingContext(id, orderTemplateId, orderTemplateSource,
                    distanceBlocks, express, cargoType, width, height, length, weight,
                    level.dimension().location(), origin.immutable(), destination.immutable()));
            return this;
        }

        public OrderEconomyQuote economy() { return economy; }

        public AnimalOrderRequirement animalRequirement() { return animalRequirement; }
        public boolean animalOrder() { return orderTemplateSource == OrderTemplateSource.ANIMAL; }
        FreightOrder withAnimalRequirement(AnimalOrderRequirement requirement) {
            animalRequirement = requirement;
            return this;
        }
        public OrderRewardOptions rewardOptions() { return rewardOptions; }

        FreightOrder withModifierData(String data) {
            modifierData = data == null ? "" : data;
            return this;
        }

        public boolean isExpired(long gameTime) {
            return gameTime - createdAt >= ORDER_LIFETIME_TICKS;
        }

        public BlockPos destination() {
            return destination;
        }

        public void write(RegistryFriendlyByteBuf buffer) {
            OrderNetworkProtocol.writeHeader(buffer);
            buffer.writeUtf(id, 32);
            buffer.writeUtf(cargoType, 32);
            buffer.writeUtf(rewardPool, 128);
            buffer.writeBoolean(express);
            buffer.writeVarInt(distanceBlocks);
            buffer.writeVarInt(weight);
            buffer.writeVarInt(width);
            buffer.writeVarInt(height);
            buffer.writeVarInt(length);
            buffer.writeUtf(cargoTemplate, 128);
            buffer.writeVarInt(payout);
            buffer.writeVarLong(timeLimitTicks);
            buffer.writeVarLong(createdAt);
            buffer.writeBlockPos(destination);
            buffer.writeVarInt(assignedPlatformNumber);
            buffer.writeBoolean(friendOrder);
            buffer.writeUtf(destinationName, 32);
            OrderIntroductionConfig.withCurrentTemplateDisplayName(introduction).write(buffer);
            buffer.writeVarInt(rewardScalePercent);
            buffer.writeVarLong(rewardSeed);
            buffer.writeUtf(modifierData, ModifierOrderSnapshot.MAX_ENCODED_LENGTH);
            buffer.writeUtf(orderTemplateId, 128);
            buffer.writeUtf(orderTemplateSource.serializedName(), 16);
            buffer.writeUtf(orderType(), 32);
            if (animalOrder()) AnimalOrderRequirement.writeOptional(buffer, animalRequirement);
            if (orderTemplateSource == OrderTemplateSource.STATION_ROUTE)
                cn.blockforge.generated.createareofreight.application.order.RouteOrderPath.write(buffer, routePath);
            OrderRewardSnapshot.write(buffer, OrderRewardSnapshot.calculate(rewardPool, weight,
                    width, height, length, rewardScalePercent, rewardSeed, modifierData,
                    rewardOptions, buffer.registryAccess(), animalRequirement));
            economy.write(buffer);
        }

        public static FreightOrder read(RegistryFriendlyByteBuf buffer) {
            OrderNetworkProtocol.readHeader(buffer);
            String id = buffer.readUtf(32);
            String cargoType = buffer.readUtf(32);
            String rewardPool = buffer.readUtf(128);
            boolean express = buffer.readBoolean();
            int distanceBlocks = buffer.readVarInt();
            int weight = buffer.readVarInt();
            int width = buffer.readVarInt();
            int height = buffer.readVarInt();
            int length = buffer.readVarInt();
            String cargoTemplate = buffer.readUtf(128);
            int payout = buffer.readVarInt();
            long timeLimitTicks = buffer.readVarLong();
            long createdAt = buffer.readVarLong();
            BlockPos destination = buffer.readBlockPos();
            int assignedPlatformNumber = buffer.readVarInt();
            boolean friendOrder = buffer.readBoolean();
            String destinationName = buffer.readUtf(32);
            OrderIntroduction introduction = OrderIntroduction.read(buffer);
            int rewardScalePercent = buffer.readVarInt();
            long rewardSeed = buffer.readVarLong();
            String modifierData = buffer.readUtf(ModifierOrderSnapshot.MAX_ENCODED_LENGTH);
            String orderTemplateId = buffer.readUtf(128);
            OrderTemplateSource orderTemplateSource = OrderTemplateSource.fromSerializedName(buffer.readUtf(16));
            String displayOrderType = buffer.readUtf(32);
            AnimalOrderRequirement animal = orderTemplateSource == OrderTemplateSource.ANIMAL
                    ? AnimalOrderRequirement.readOptional(buffer) : null;
            var route = orderTemplateSource == OrderTemplateSource.STATION_ROUTE
                    ? cn.blockforge.generated.createareofreight.application.order.RouteOrderPath.read(buffer) : null;
            OrderRewardSnapshot.Summary summary = OrderRewardSnapshot.readSummary(buffer);
            FreightOrder order = new FreightOrder(id, cargoType, express, distanceBlocks, weight, width, height, length,
                    payout, timeLimitTicks, createdAt, destination, assignedPlatformNumber, destinationName,
                    rewardScalePercent, rewardSeed, friendOrder, cargoTemplate, rewardPool, introduction,
                    orderTemplateId, orderTemplateSource);
            order.modifierData = modifierData;
            order.displayOrderType = displayOrderType;
            order.animalRequirement = animal;
            order.routePath = route;
            order.rewardPreview = summary.stacks();
            order.rewardPreviewTotal = summary.total();
            order.economy = OrderEconomyQuote.read(buffer);
            return order;
        }

        public CompoundTag saveForData() {
            return save();
        }

        public CompoundTag saveForNetwork(net.minecraft.core.RegistryAccess registries) {
            CompoundTag tag = save();
            tag.putString("DisplayOrderType", orderType());
            OrderRewardSnapshot.save(tag, OrderRewardSnapshot.calculate(rewardPool, weight,
                    width, height, length, rewardScalePercent, rewardSeed, modifierData,
                    rewardOptions, registries, animalRequirement), registries);
            return tag;
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            rewardOptions.save(tag);
            economy.save(tag);
            if (animalOrder() && animalRequirement != null) animalRequirement.save(tag);
            if (routePath != null) routePath.save(tag);
            tag.putString("Id", id);
            tag.putString("CargoType", cargoType);
            tag.putString("RewardPool", rewardPool);
            tag.putBoolean("Express", express);
            tag.putInt("DistanceBlocks", distanceBlocks);
            tag.putInt("Weight", weight);
            tag.putInt("Width", width);
            tag.putInt("Height", height);
            tag.putInt("Length", length);
            if (!cargoTemplate.isBlank()) tag.putString("CargoTemplate", cargoTemplate);
            tag.putInt("Payout", payout);
            tag.putInt("RewardScalePercent", rewardScalePercent);
            tag.putLong("RewardSeed", rewardSeed);
            if (!modifierData.isBlank()) tag.putString("ModifierData", modifierData);
            OrderProvenanceCodec.write(tag, orderTemplateId, orderTemplateSource);
            tag.putLong("TimeLimitTicks", timeLimitTicks);
            tag.putLong("CreatedAt", createdAt);
            tag.putInt("AssignedPlatformNumber", assignedPlatformNumber);
             tag.putBoolean("FriendOrder", friendOrder);
            tag.putString("DestinationName", destinationName);
            tag.put("Introduction", OrderIntroductionConfig.withCurrentTemplateDisplayName(introduction).save());
            tag.putInt("DestinationX", destination.getX());
            tag.putInt("DestinationY", destination.getY());
            tag.putInt("DestinationZ", destination.getZ());
            return tag;
        }

        public static FreightOrder loadFromData(CompoundTag tag) {
            return load(tag);
        }

        public static FreightOrder loadFromNetwork(CompoundTag tag,
                                                    net.minecraft.core.RegistryAccess registries) {
            FreightOrder order = load(tag);
            order.displayOrderType = tag.getString("DisplayOrderType");
            order.rewardPreview = OrderRewardSnapshot.load(tag, registries);
            order.rewardPreviewTotal = tag.getInt(OrderRewardSnapshot.TOTAL_KEY);
            return order;
        }

        private static FreightOrder load(CompoundTag tag) {
            boolean express = tag.getBoolean("Express");
            int distanceBlocks = tag.contains("DistanceBlocks", Tag.TAG_INT)
                    ? tag.getInt("DistanceBlocks")
                    : tag.contains("DistanceChunks", Tag.TAG_INT) ? Math.max(1, tag.getInt("DistanceChunks") * 16)
                    : Math.max(1, (int) Math.ceil(Math.max(1L, tag.getLong("TimeLimitTicks") - EXPRESS_TIME_BASE_TICKS)
                            / (double) EXPRESS_TIME_PER_CHUNK_TICKS));
            OrderProvenanceCodec.Provenance provenance = OrderProvenanceCodec.read(
                    tag, tag.getString("ModifierData"));
            long configuredTimeLimit = provenance.source() == OrderTemplateSource.STATION_ROUTE ? tag.getLong("TimeLimitTicks") : 0L;
            long timeLimitTicks = express ? configuredTimeLimit > 0 ? configuredTimeLimit : FreightOrderRules.timeLimitTicks(distanceBlocks) : 0L;
            FreightOrder order = new FreightOrder(tag.getString("Id"), tag.getString("CargoType"), express, distanceBlocks,
                    tag.getInt("Weight"), tag.getInt("Width"), tag.getInt("Height"), tag.getInt("Length"),
                    tag.getInt("Payout"), timeLimitTicks, tag.getLong("CreatedAt"),
                    new BlockPos(tag.getInt("DestinationX"), tag.getInt("DestinationY"), tag.getInt("DestinationZ")),
                    tag.contains("AssignedPlatformNumber", Tag.TAG_INT) ? tag.getInt("AssignedPlatformNumber") : -1,
                    tag.contains("DestinationName", Tag.TAG_STRING) ? tag.getString("DestinationName") : "野外配送站",
                    tag.contains("RewardScalePercent", Tag.TAG_INT) ? tag.getInt("RewardScalePercent") : 100,
                    tag.contains("RewardSeed", Tag.TAG_LONG) ? tag.getLong("RewardSeed") : tag.getString("Id").hashCode(),
                    tag.getBoolean("FriendOrder"), tag.getString("CargoTemplate"),
                    tag.contains("RewardPool", Tag.TAG_STRING) ? tag.getString("RewardPool") : tag.getString("CargoType"),
                    tag.contains("Introduction", Tag.TAG_COMPOUND)
                            ? OrderIntroduction.load(tag.getCompound("Introduction")) : OrderIntroduction.EMPTY,
                    provenance.templateId(), provenance.source());
            order.modifierData = tag.getString("ModifierData");
            order.routePath = cn.blockforge.generated.createareofreight.application.order.RouteOrderPath.load(tag);
            if (order.animalOrder()) order.animalRequirement = AnimalOrderRequirement.load(tag);
            order.economy = OrderEconomyQuote.load(tag);
            return order.withRewardOptions(OrderRewardOptions.load(tag));
        }
    }
}
