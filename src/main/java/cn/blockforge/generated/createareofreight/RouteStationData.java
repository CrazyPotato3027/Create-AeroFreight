// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.application.order.CargoTemplateResolver;
import cn.blockforge.generated.createareofreight.application.order.OrderPoolService;
import cn.blockforge.generated.createareofreight.application.order.OrderRefillClock;
import cn.blockforge.generated.createareofreight.application.order.RouteOrderPath;
import cn.blockforge.generated.createareofreight.application.order.WeightedSelector;
import cn.blockforge.generated.createareofreight.application.station.StationOrderSchedule;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationBlock;
import cn.blockforge.generated.createareofreight.block.RouteDispatchStationBlock;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.GuardedSavedData;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.FreightDataVersions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Route definitions and direction-specific pending pools. Active orders carry their own frozen path. */
public final class RouteStationData extends SavedData {
    private static final String DATA_ID = "create_aerofreight_routes";
    private static final int REFRESH_PERIOD = 6000;
    private static final int REFRESH_BUDGET = 8;
    public static final int MAX_NAME_LENGTH = 40;
    public static final int MAX_EDITORS = 32;
    public static final int MAX_MAP_ROUTES = 24;
    private final Map<UUID, Route> routes = new LinkedHashMap<>();
    private final Map<Long, Set<Pool>> poolsByCoreChunk = new HashMap<>();
    private final Set<Pool> loadedPools = new HashSet<>();
    private final StationOrderSchedule<Pool> orderMaintenance = new StationOrderSchedule<>();
    private long stationRevision = Long.MIN_VALUE;
    private int minLeg, maxLeg, maxDistance, orderLimit;
    private int revision;
    private static volatile TemplateCatalog templateCatalog = new TemplateCatalog(List.of(), Map.of());

    public record RouteTemplate(FreightOrdersConfig.OrderTemplate order, long timeLimitTicks) {}
    private record TemplateCatalog(List<? extends String> rows, Map<String, RouteTemplate> templates) {}

    public record Stop(BlockPos position, UUID stationId) {}

    public record Definition(UUID id, UUID owner, String ownerName, String name, List<Stop> stops,
                             Set<UUID> editors, boolean enabled, int revision) {
        public Definition {
            stops = List.copyOf(stops);
            editors = Set.copyOf(editors);
        }

        public int indexOf(BlockPos station) {
            for (int index = 0; index < stops.size(); index++) {
                if (stops.get(index).position().equals(station)) return index;
            }
            return -1;
        }

        public boolean canManage(ServerPlayer player) { return owner.equals(player.getUUID()) || player.hasPermissions(2); }
        public boolean canEdit(ServerPlayer player) { return canManage(player) || editors.contains(player.getUUID()); }
    }

    private static final class Route {
        private Definition definition;
        private Boolean working;
        private final List<Pool> pools = new ArrayList<>();
        private Route(Definition definition, long due) {
            this.definition = definition;
            for (int index = 0; index < definition.stops().size(); index++) {
                if (index + 1 < definition.stops().size()) pools.add(new Pool(this, index, 1, due));
                if (index > 0) pools.add(new Pool(this, index, -1, due));
            }
        }
    }

    private static final class Pool {
        private final Route route;
        private final int index;
        private final int direction;
        private final OrderRefillClock refill = new OrderRefillClock();
        private final List<StationWorldData.FreightOrder> offers = new ArrayList<>();
        private final List<StationWorldData.FreightOrder> refillBatch = new ArrayList<>();
        private boolean initialRefill = true;
        private Pool(Route route, int index, int direction, long due) {
            this.route = route;
            this.index = index;
            this.direction = direction;
            refill.reset(due);
        }
    }

    public static RouteStationData get(ServerLevel level) {
        return GuardedSavedData.get(level.getDataStorage(), DATA_ID, RouteStationData::new, RouteStationData::load);
    }

    public static int limit() {
        return FreightGameplayConfig.routeSetting(FreightGameplayConfig.MAX_ROUTE_ORDERS_PER_DIRECTION);
    }

    public static Map<String, RouteTemplate> templates() {
        var setting = FreightGameplayConfig.ROUTE_ORDERS;
        var rows = FreightGameplayConfig.SPEC.isLoaded() ? setting.get() : setting.getDefault();
        TemplateCatalog current = templateCatalog;
        if (current.rows().equals(rows)) return current.templates();
        Map<String, RouteTemplate> templates = new LinkedHashMap<>();
        for (String row : rows) {
            var template = FreightOrdersConfig.parseEntry(row);
            long time = timeLimitTicks(row);
            if (template != null && template.chance() > 0 && template.fixedDestination() == null && time >= 0)
                templates.putIfAbsent(template.id(), new RouteTemplate(template, time));
        }
        var immutable = java.util.Collections.unmodifiableMap(templates);
        templateCatalog = new TemplateCatalog(List.copyOf(rows), immutable);
        return immutable;
    }

    public static long timeLimitTicks(String row) {
        for (String part : row.split("\\|")) {
            int separator = part.indexOf('=');
            if (separator < 0 || !part.substring(0, separator).strip().equalsIgnoreCase("routeTimeSeconds")) continue;
            try {
                int seconds = Integer.parseInt(part.substring(separator + 1).strip());
                return seconds >= 0 && seconds <= 604800 ? seconds * 20L : -1;
            } catch (NumberFormatException exception) {
                return -1;
            }
        }
        return 0;
    }

    public int revision() { return revision; }

    public List<Definition> visibleAt(ServerPlayer player, BlockPos core) {
        return visibleAt(player, core, false);
    }

    public List<Definition> visibleAt(ServerPlayer player, BlockPos core, boolean editing) {
        var stations = PlayerStationData.get(player.serverLevel());
        return routes.values().stream().map(route -> route.definition)
                .filter(route -> route.indexOf(core) >= 0)
                .filter(route -> editing ? route.canEdit(player) : canViewRoute(stations, route, player.getUUID()))
                .toList();
    }

    private static boolean canViewRoute(PlayerStationData stations, Definition route, UUID viewer) {
        return route.stops().stream().allMatch(stop -> stations.canUseRouteStation(stop.position(), viewer));
    }

    public Definition definition(UUID id) {
        Route route = routes.get(id);
        return route == null ? null : route.definition;
    }

    public static boolean canCreate(ServerPlayer player) {
        int limit = FreightGameplayConfig.routeSetting(FreightGameplayConfig.MAX_ROUTES_PER_PLAYER);
        int count = 0;
        for (ServerLevel world : player.serverLevel().getServer().getAllLevels()) {
            for (Route route : get(world).routes.values()) {
                if (route.definition.owner().equals(player.getUUID()) && ++count >= limit) return false;
            }
        }
        return true;
    }

    public boolean isWorking(ServerLevel level, Definition route) {
        if (!route.enabled() || !validDistances(route.stops())) return false;
        var stations = PlayerStationData.get(level);
        return route.stops().stream().allMatch(stop -> stop.stationId().equals(stations.routeStationId(stop.position()))
                && stations.canUseRouteStation(stop.position(), route.owner()));
    }

    /** Returns a localization key suffix on rejection. The complete edit is committed together. */
    public String saveRoute(ServerPlayer player, BlockPos core, UUID id, int expectedRevision,
                            String name, List<BlockPos> positions, Set<UUID> editors, boolean enabled) {
        ServerLevel level = player.serverLevel();
        Route previous = id == null ? null : routes.get(id);
        if (id != null && (previous == null || !previous.definition.canEdit(player))) return "denied";
        if (previous != null && previous.definition.revision() != expectedRevision) return "changed";
        name = name.strip();
        if (name.isEmpty() || name.length() > MAX_NAME_LENGTH || name.codePoints().anyMatch(Character::isISOControl))
            return "invalid_settings";
        if (positions.size() < 2 || positions.size() > RouteOrderPath.MAX_STOPS
                || new HashSet<>(positions).size() != positions.size() || previous == null && !positions.contains(core))
            return "invalid_stops";
        var stations = PlayerStationData.get(level);
        UUID owner = previous == null ? player.getUUID() : previous.definition.owner();
        List<Stop> stops = new ArrayList<>();
        for (BlockPos position : positions) {
            UUID stationId = stations.routeStationId(position);
            if (stationId == null) return "invalid_stops";
            if (!stations.canUseRouteStation(position, owner)) return "invalid_stops";
            if (level.hasChunkAt(position) && (!RouteDispatchStationBlock.isDedicatedLineStation(level.getBlockState(position))
                    || PlayerDispatchStationBlock.isOnPhysicalStructure(level, position))) return "invalid_stops";
            stops.add(new Stop(position.immutable(), stationId));
        }
        if (!validDistances(stops)) return "invalid_distance";
        if (previous == null) {
            if (!canCreate(player)) return "limit";
        } else if (!previous.definition.canManage(player)
                && (!previous.definition.name().equals(name) || !previous.definition.editors().equals(editors))) {
            return "denied";
        }
        if (editors.size() > MAX_EDITORS) return "invalid_settings";
        if (editors.contains(owner)) return "invalid_settings";
        for (UUID editor : editors) {
            if ((previous == null || !previous.definition.editors().contains(editor))
                    && level.getServer().getPlayerList().getPlayer(editor) == null) return "editor_offline";
        }
        String ownerName = owner.equals(player.getUUID()) ? player.getGameProfile().getName() : previous.definition.ownerName();
        var replacement = new Definition(previous == null ? UUID.randomUUID() : id, owner, ownerName, name,
                stops, editors, enabled, previous == null ? 1 : previous.definition.revision() + 1);
        if (previous != null && previous.definition.stops().equals(stops) && previous.definition.enabled() == enabled) {
            previous.definition = replacement;
        } else {
            if (previous != null) unindexRoute(previous);
            Route route = new Route(replacement, level.getGameTime());
            routes.put(replacement.id(), route);
            indexRoute(route);
            for (Pool pool : route.pools) {
                if (level.hasChunkAt(source(pool))) activatePool(pool, level.getGameTime());
            }
        }
        changed();
        return null;
    }

    public boolean delete(ServerPlayer player, UUID id, int expectedRevision) {
        Route route = routes.get(id);
        if (route == null || !route.definition.canManage(player) || route.definition.revision() != expectedRevision) return false;
        routes.remove(id);
        unindexRoute(route);
        changed();
        return true;
    }

    private static BlockPos source(Pool pool) {
        return pool.route.definition.stops().get(pool.index).position();
    }

    private void indexRoute(Route route) {
        for (Pool pool : route.pools) {
            long chunk = new ChunkPos(source(pool)).toLong();
            poolsByCoreChunk.computeIfAbsent(chunk, key -> new HashSet<>()).add(pool);
        }
    }

    private void unindexRoute(Route route) {
        for (Pool pool : route.pools) {
            long chunk = new ChunkPos(source(pool)).toLong();
            Set<Pool> pools = poolsByCoreChunk.get(chunk);
            pools.remove(pool);
            if (pools.isEmpty()) poolsByCoreChunk.remove(chunk);
            deactivatePool(pool);
        }
    }

    public void stationChunkChanged(long chunk, boolean loaded, long now) {
        for (Pool pool : poolsByCoreChunk.getOrDefault(chunk, Set.of())) {
            if (loaded) activatePool(pool, now);
            else deactivatePool(pool);
        }
    }

    private void activatePool(Pool pool, long now) {
        loadedPools.add(pool);
        orderMaintenance.schedule(pool, now);
    }

    private void deactivatePool(Pool pool) {
        loadedPools.remove(pool);
        orderMaintenance.cancel(pool);
    }

    private void updateWorkingState(ServerLevel level, long now) {
        long stationVersion = PlayerStationData.get(level).routeStationRevision();
        int min = FreightGameplayConfig.routeSetting(FreightGameplayConfig.ROUTE_MIN_LEG_DISTANCE);
        int max = FreightGameplayConfig.routeSetting(FreightGameplayConfig.ROUTE_MAX_LEG_DISTANCE);
        int distance = FreightGameplayConfig.routeSetting(FreightGameplayConfig.ROUTE_MAX_TOTAL_DISTANCE);
        int cap = limit();
        if (stationRevision == stationVersion && minLeg == min && maxLeg == max
                && maxDistance == distance && orderLimit == cap) return;
        stationRevision = stationVersion;
        minLeg = min;
        maxLeg = max;
        maxDistance = distance;
        orderLimit = cap;
        for (Route route : routes.values()) route.working = null;
        for (Pool pool : loadedPools) orderMaintenance.schedule(pool, now);
    }

    private boolean isWorkingForMaintenance(ServerLevel level, Route route) {
        if (route.working == null) route.working = isWorking(level, route.definition);
        return route.working;
    }

    private void scheduleNextMaintenance(Pool pool, long now, boolean generating) {
        long next = generating ? pool.refill.displayDue() : Long.MAX_VALUE;
        for (var order : pool.offers) next = Math.min(next, order.createdAt() + StationWorldData.ORDER_LIFETIME_TICKS);
        for (var order : pool.refillBatch) next = Math.min(next, order.createdAt() + StationWorldData.ORDER_LIFETIME_TICKS);
        if (next != Long.MAX_VALUE) orderMaintenance.schedule(pool, Math.max(now + 1L, next));
    }

    private static double distance(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - (double) b.getX(), a.getZ() - (double) b.getZ());
    }

    private static boolean validDistances(List<Stop> stops) {
        int min = FreightGameplayConfig.routeSetting(FreightGameplayConfig.ROUTE_MIN_LEG_DISTANCE);
        int max = FreightGameplayConfig.routeSetting(FreightGameplayConfig.ROUTE_MAX_LEG_DISTANCE);
        int totalLimit = FreightGameplayConfig.routeSetting(FreightGameplayConfig.ROUTE_MAX_TOTAL_DISTANCE);
        double total = 0;
        for (int index = 1; index < stops.size(); index++) {
            double leg = distance(stops.get(index - 1).position(), stops.get(index).position());
            if (leg < min || leg > max) return false;
            total += leg;
        }
        return totalLimit == 0 || total <= totalLimit;
    }

    public void tick(ServerLevel level) {
        long now = level.getGameTime();
        if (loadedPools.isEmpty()) return;
        updateWorkingState(level, now);
        for (int checked = 0; checked < REFRESH_BUDGET; checked++) {
            Pool pool = orderMaintenance.poll(now);
            if (pool == null) break;
            BlockPos source = source(pool);
            if (!level.hasChunkAt(source)) {
                deactivatePool(pool);
                continue;
            }
            if (!RouteDispatchStationBlock.isDedicatedLineStation(level.getBlockState(source))) continue;
            if (PlayerDispatchStationBlock.isOnPhysicalStructure(level, source)) {
                orderMaintenance.schedule(pool, now + 600L);
                continue;
            }
            if (OrderPoolService.expire(pool.offers, now) > 0) changed();
            if (OrderPoolService.expire(pool.refillBatch, now) > 0) setDirty();
            int cap = limit();
            if (pool.offers.size() > cap) {
                pool.offers.subList(cap, pool.offers.size()).clear();
                changed();
            }
            int available = Math.max(0, cap - pool.offers.size());
            if (pool.refillBatch.size() > available) {
                pool.refillBatch.subList(available, pool.refillBatch.size()).clear();
                setDirty();
            }
            var station = PlayerStationData.get(level).stationAt(source);
            if (station == null || !station.generate() || !isWorkingForMaintenance(level, pool.route)) {
                scheduleNextMaintenance(pool, now, false);
                continue;
            }
            int vacancies = available - pool.refillBatch.size();
            boolean clockChanged = pool.refill.accrue(now, REFRESH_PERIOD, now, vacancies);
            if (pool.initialRefill) {
                pool.refill.fillVacancies(vacancies);
                pool.initialRefill = false;
                clockChanged = true;
            }
            if (pool.refill.canAttempt(now)) {
                var offer = generate(level, pool, source);
                if (offer != null) pool.refillBatch.add(offer);
                pool.refill.attempted(now, offer != null, 600L);
                clockChanged = true;
            }
            if (!pool.refill.canAttempt(now) && !pool.refillBatch.isEmpty()) {
                pool.offers.addAll(pool.refillBatch);
                pool.refillBatch.clear();
                changed();
            }
            if (clockChanged) setDirty();
            if (loadedPools.contains(pool)) scheduleNextMaintenance(pool, now, true);
        }
    }

    public boolean forceGenerateOrders(ServerLevel level, BlockPos source) {
        boolean refreshed = false;
        long now = level.getGameTime();
        for (Route route : routes.values()) {
            Definition definition = route.definition;
            if (definition.indexOf(source) < 0 || !isWorking(level, definition)) continue;
            for (int direction : new int[] {1, -1}) {
                Pool pool = pool(definition.id(), source, direction);
                if (pool == null) continue;
                var order = generate(level, pool, source);
                if (order == null) continue;
                OrderPoolService.expire(pool.offers, now);
                while (pool.offers.size() >= limit()) pool.offers.removeFirst();
                pool.offers.add(order);
                refreshed = true;
            }
        }
        if (refreshed) changed();
        return refreshed;
    }

    private StationWorldData.FreightOrder generate(ServerLevel level, Pool pool, BlockPos source) {
        var remaining = new ArrayList<>(templates().values());
        var placement = CargoPlacementConfig.atStation(level, source);
        while (!remaining.isEmpty()) {
            var configured = WeightedSelector.select(remaining, candidate -> candidate.order().chance(), level.random::nextDouble);
            if (configured == null) return null;
            var order = generate(level, pool, source, configured, placement);
            if (order != null) return order;
            remaining.remove(configured);
        }
        return null;
    }

    private StationWorldData.FreightOrder generate(ServerLevel level, Pool pool, BlockPos source, RouteTemplate configured,
                                                   java.util.function.Predicate<String> placement) {
        var template = configured.order();
        Map<Long, List<RouteDestination>> eligible = new HashMap<>();
        var cargo = CargoTemplateResolver.resolve(template, level.random, null, placement, candidate ->
                !eligible.computeIfAbsent(footprint(candidate), ignored -> destinations(level, pool, source, template,
                        candidate.width(), candidate.length())).isEmpty());
        if (cargo == null) return null;
        var candidates = eligible.get(footprint(cargo));
        var choice = candidates.get(level.random.nextInt(candidates.size()));
        return FreightOrderFactory.createRoute(level, choice.path(), choice.distance(), template, cargo, configured.timeLimitTicks(),
                id -> pool.route.pools.stream().filter(peer -> peer.index == pool.index)
                        .anyMatch(peer -> peer.offers.stream().anyMatch(offer -> offer.id().equals(id))
                                || peer.refillBatch.stream().anyMatch(offer -> offer.id().equals(id))));
    }

    private static long footprint(FreightOrdersConfig.ResolvedCargoTemplate cargo) {
        return ((long) cargo.width() << 32) | (cargo.length() & 0xffffffffL);
    }

    private record RouteDestination(RouteOrderPath path, double distance) {}

    private List<RouteDestination> destinations(ServerLevel level, Pool pool, BlockPos source,
                                                 FreightOrdersConfig.OrderTemplate template, int width, int length) {
        Definition route = pool.route.definition;
        var platforms = PlayerStationData.get(level);
        if (!platforms.hasPlatformForCargo(source, -1, width, length)) return List.of();
        List<BlockPos> segment = new ArrayList<>();
        segment.add(source);
        List<RouteDestination> candidates = new ArrayList<>();
        double travelled = 0;
        for (int index = pool.index + pool.direction; index >= 0 && index < route.stops().size(); index += pool.direction) {
            Stop stop = route.stops().get(index);
            BlockPos destination = stop.position();
            travelled += distance(segment.getLast(), destination);
            segment.add(destination);
            if (template.hasCustomDestinationDistance() && (travelled < template.resolveMinimumDestinationDistance()
                    || travelled > template.resolveMaximumDestinationDistance())) continue;
            var target = platforms.stationAt(destination);
            if (target == null
                    || !platforms.hasReceivingPlatformForCargo(destination, width, length)
                    || level.hasChunkAt(destination) && PlayerDispatchStationBlock.isOnPhysicalStructure(level, destination)) continue;
            var role = index == 0 ? RouteOrderPath.StopRole.START : index + 1 == route.stops().size()
                    ? RouteOrderPath.StopRole.END : RouteOrderPath.StopRole.INTERMEDIATE;
            candidates.add(new RouteDestination(
                    new RouteOrderPath(route.id(), stop.stationId(), segment, pool.direction > 0, role), travelled));
        }
        return candidates;
    }

    private Pool pool(UUID id, BlockPos station, int direction) {
        Route route = routes.get(id);
        if (route == null) return null;
        int index = route.definition.indexOf(station);
        return route.pools.stream().filter(pool -> pool.index == index && pool.direction == direction).findFirst().orElse(null);
    }

    public List<StationWorldData.FreightOrder> offers(ServerLevel level, UUID id, BlockPos station, int direction) {
        Pool pool = pool(id, station, direction);
        if (pool == null || !isWorking(level, pool.route.definition)) return List.of();
        return List.copyOf(pool.offers);
    }

    public void discardOffer(BlockPos station, UUID id, int direction, String orderId) {
        Pool pool = pool(id, station, direction);
        if (pool != null && pool.offers.removeIf(offer -> offer.id().equals(orderId))) changed();
    }

    public long nextRefillTick(UUID id, BlockPos station, int direction) {
        Pool pool = pool(id, station, direction);
        return pool == null ? -1L : pool.refill.displayDue();
    }

    public boolean accept(ServerPlayer player, BlockPos station, UUID id, int direction, String orderId) {
        return accept(player, station, id, direction, orderId, -1);
    }

    public boolean accept(ServerPlayer player, BlockPos station, UUID id, int direction, String orderId, int platformNumber) {
        return accept(player, station, id, direction, orderId, platformNumber, null);
    }

    public boolean accept(ServerPlayer player, BlockPos station, UUID id, int direction, String orderId,
                          int platformNumber, CompoundTag shown) {
        var level = player.serverLevel();
        Pool pool = pool(id, station, direction);
        if (pool == null || !isWorking(level, pool.route.definition)
                || !canViewRoute(PlayerStationData.get(level), pool.route.definition, player.getUUID())) return false;
        if (OrderPoolService.expire(pool.offers, level.getGameTime()) > 0) changed();
        var offer = pool.offers.stream().filter(candidate -> candidate.id().equals(orderId)).findFirst().orElse(null);
        if (offer == null || platformNumber > 0 && !PlayerStationData.get(level).hasPlatformForCargo(
                station, platformNumber, offer.width(), offer.length())) return false;
        if (shown != null && (offer.economy().present() || shown.contains("Economy"))
                && (offer.createdAt() != shown.getLong("CreatedAt") || offer.rewardSeed() != shown.getLong("Seed")
                    || !offer.economy().equals(cn.blockforge.generated.createareofreight.application.order.OrderEconomyQuote.load(shown)))) {
            return false;
        }
        var assigned = platformNumber > 0 ? offer.withAssignedPlatformNumber(platformNumber) : offer;
        return PlayerDispatchStationBlock.acceptOrder(player, station, assigned, () -> {
            if (!pool.offers.remove(offer)) return false;
            changed();
            return true;
        });
    }

    public List<Definition> mapRoutes(ServerLevel level, UUID viewer, boolean otherOwners, int minX, int minZ, int maxX, int maxZ) {
        var stations = PlayerStationData.get(level);
        return routes.values().stream().map(route -> route.definition)
                .filter(route -> otherOwners || route.owner().equals(viewer))
                .filter(route -> canViewRoute(stations, route, viewer))
                .filter(route -> intersects(route.stops(), minX, minZ, maxX, maxZ) && isWorking(level, route))
                .limit(MAX_MAP_ROUTES).toList();
    }

    private static boolean intersects(List<Stop> stops, int minX, int minZ, int maxX, int maxZ) {
        for (int index = 1; index < stops.size(); index++) {
            BlockPos a = stops.get(index - 1).position(), b = stops.get(index).position();
            if (Math.min(a.getX(), b.getX()) <= maxX && Math.max(a.getX(), b.getX()) >= minX
                    && Math.min(a.getZ(), b.getZ()) <= maxZ && Math.max(a.getZ(), b.getZ()) >= minZ) return true;
        }
        return false;
    }

    private void changed() { revision++; setDirty(); }

    public void stationVisibilityChanged() { revision++; }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        FreightDataVersions.writeSavedData(tag);
        ListTag list = new ListTag();
        for (Route route : routes.values()) {
            Definition definition = route.definition;
            var row = new CompoundTag();
            row.putUUID("Id", definition.id()); row.putUUID("Owner", definition.owner());
            row.putString("OwnerName", definition.ownerName());
            row.putString("Name", definition.name());
            row.putBoolean("Enabled", definition.enabled()); row.putInt("Revision", definition.revision());
            var editors = new ListTag();
            for (UUID editor : definition.editors()) {
                var item = new CompoundTag(); item.putUUID("Id", editor); editors.add(item);
            }
            row.put("Editors", editors);
            var stops = new ListTag();
            for (Stop stop : definition.stops()) {
                var item = new CompoundTag(); item.putLong("Position", stop.position().asLong());
                item.putUUID("Id", stop.stationId()); stops.add(item);
            }
            row.put("Stops", stops);
            var pools = new ListTag();
            for (Pool pool : route.pools) {
                var item = new CompoundTag(); item.putInt("Index", pool.index); item.putInt("Direction", pool.direction);
                if (pool.initialRefill) item.putBoolean("InitialRefill", true);
                pool.refill.save(item);
                var offers = new ListTag();
                for (var offer : pool.offers) offers.add(offer.saveForData());
                var refillBatch = new ListTag();
                for (var offer : pool.refillBatch) refillBatch.add(offer.saveForData());
                item.put("Offers", offers);
                item.put("RefillOffers", refillBatch);
                pools.add(item);
            }
            row.put("Pools", pools); list.add(row);
        }
        tag.put("Routes", list);
        return tag;
    }

    private static RouteStationData load(CompoundTag tag, HolderLookup.Provider registries) {
        FreightDataVersions.requireSupportedSavedData(tag, DATA_ID);
        var data = new RouteStationData();
        for (Tag raw : tag.getList("Routes", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) raw;
            if (!row.hasUUID("Id") || !row.hasUUID("Owner")) continue;
            List<Stop> stops = new ArrayList<>();
            for (Tag entry : row.getList("Stops", Tag.TAG_COMPOUND)) {
                var item = (CompoundTag) entry;
                if (item.hasUUID("Id")) stops.add(new Stop(BlockPos.of(item.getLong("Position")), item.getUUID("Id")));
            }
            if (stops.size() < 2 || stops.size() > RouteOrderPath.MAX_STOPS) continue;
            Set<UUID> editors = new HashSet<>();
            for (Tag entry : row.getList("Editors", Tag.TAG_COMPOUND)) {
                var item = (CompoundTag) entry;
                if (item.hasUUID("Id") && editors.size() < MAX_EDITORS) editors.add(item.getUUID("Id"));
            }
            var route = new Route(new Definition(row.getUUID("Id"), row.getUUID("Owner"), row.getString("OwnerName"), row.getString("Name"),
                    stops, editors, row.getBoolean("Enabled"), row.getInt("Revision")), 0);
            for (Tag entry : row.getList("Pools", Tag.TAG_COMPOUND)) {
                var item = (CompoundTag) entry;
                int index = item.getInt("Index"), direction = item.getInt("Direction");
                for (Pool pool : route.pools) {
                    if (pool.index != index || pool.direction != direction) continue;
                    pool.initialRefill = item.getBoolean("InitialRefill");
                    pool.refill.load(item);
                    loadOffers(item.getList("Offers", Tag.TAG_COMPOUND), route.definition.id(), pool.offers);
                    loadOffers(item.getList("RefillOffers", Tag.TAG_COMPOUND), route.definition.id(), pool.refillBatch);
                }
            }
            data.routes.put(route.definition.id(), route);
        }
        for (Route route : data.routes.values()) data.indexRoute(route);
        return data;
    }

    private static void loadOffers(ListTag rows, UUID route, List<StationWorldData.FreightOrder> result) {
        for (Tag raw : rows) {
            if (result.size() >= 32) break;
            var offer = StationWorldData.FreightOrder.loadFromData((CompoundTag) raw);
            if (offer.routePath() != null && route.equals(offer.routePath().routeId())) result.add(offer);
        }
    }
}
