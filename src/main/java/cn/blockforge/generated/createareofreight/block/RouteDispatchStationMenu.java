// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.FreightGameplayConfig;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.RouteStationData;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.application.order.RouteOrderPath;
import cn.blockforge.generated.createareofreight.infrastructure.network.AcceptedOrderMapPoints;
import cn.blockforge.generated.createareofreight.infrastructure.network.RoutePackets;
import cn.blockforge.generated.createareofreight.application.reward.RewardDetailsService;
import cn.blockforge.generated.createareofreight.application.station.StationStatisticsSync;
import cn.blockforge.generated.createareofreight.item.FreightManifestMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class RouteDispatchStationMenu extends AbstractContainerMenu {
    private final BlockPos core;
    private final Player viewer;
    private final boolean remote;
    private final boolean editorMode;
    private final boolean playerOwned;
    private final StationStatisticsSync statistics = new StationStatisticsSync();
    private boolean canManageCore, canClearCargo, canSubmit;
    private String stationOwner = "";
    private int[] generationPlatforms = {};
    private boolean ownCore;
    private List<AcceptedOrderMapPoints> acceptedPoints = List.of();
    private UUID selected;
    private int sentRevision = -1;
    private long nextSync;
    private long nextAction;
    private long nextEditorData;
    private View view = new View(null, List.of(), List.of(), List.of(), 8);
    private UUID coreId;
    private boolean canCreate, canGenerate, canReceive;
    private int minLeg, maxLeg, maxTotal;
    private RefillTimes refillTimes = new RefillTimes(-1L, -1L);

    private record RefillTimes(long outbound, long inbound) {}

    public record PlayerEntry(UUID id, String name, boolean online) {}

    public record RouteView(UUID id, String name, List<BlockPos> stops, List<UUID> stopIds,
                            Set<UUID> editors, Map<UUID, PlayerEntry> profiles, UUID owner, String ownerName,
                            boolean enabled, boolean working, boolean editable, boolean manageable, int revision) {}
    public record View(UUID selected, List<RouteView> routes,
                       List<StationWorldData.FreightOrder> outbound, List<StationWorldData.FreightOrder> inbound, int cap) {
        public RouteView current() {
            return routes.stream().filter(route -> route.id().equals(selected)).findFirst().orElse(null);
        }
    }

    private RouteDispatchStationMenu(int id, Inventory inventory, BlockPos core, boolean remote, boolean editorMode, boolean playerOwned) {
        super(GeneratedMod.ROUTE_DISPATCH_STATION_MENU.get(), id);
        this.core = core;
        this.viewer = inventory.player;
        this.remote = remote;
        this.editorMode = editorMode;
        this.playerOwned = playerOwned;
    }

    public static RouteDispatchStationMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        return new RouteDispatchStationMenu(id, inventory, buffer.readBlockPos(), buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean());
    }

    public static void open(ServerPlayer player, BlockPos core, boolean remote) {
        open(player, core, remote, false);
    }

    public static void open(ServerPlayer player, BlockPos core, boolean remote, boolean editorMode) {
        var level = player.serverLevel();
        if (!level.hasChunkAt(core) || !RouteDispatchStationBlock.isDedicatedLineStation(level.getBlockState(core))
                || PlayerStationData.get(level).routeStationId(core) == null
                || PlayerDispatchStationBlock.isOnPhysicalStructure(level, core)) return;
        var state = level.getBlockState(core);
        boolean playerOwned = RouteDispatchStationBlock.isPlayerDedicatedLineStation(state);
        var opened = player.openMenu(new SimpleMenuProvider((id, inventory, ignored) ->
                new RouteDispatchStationMenu(id, inventory, core, remote, editorMode, playerOwned),
                state.getBlock().getName()), buffer -> {
            buffer.writeBlockPos(core);
            buffer.writeBoolean(remote);
            buffer.writeBoolean(editorMode);
            buffer.writeBoolean(playerOwned);
        });
        if (!editorMode && opened.isPresent() && player.containerMenu instanceof RouteDispatchStationMenu menu) {
            menu.sync(player, RouteStationData.get(level));
            menu.statistics.sync(player, true);
        }
    }

    public BlockPos core() { return core; }
    public View view() { return view; }
    public boolean editorMode() { return editorMode; }
    public boolean playerOwned() { return playerOwned; }
    public boolean canManageCore() { return canManageCore; }
    public boolean canClearCargo() { return canClearCargo; }
    public boolean canSubmit() { return canSubmit; }
    public String stationOwner() { return stationOwner; }
    public boolean ownsCore() { return ownCore; }
    public int[] generationPlatforms() { return generationPlatforms; }
    public List<AcceptedOrderMapPoints> acceptedPoints() { return acceptedPoints; }

    public List<StationWorldData.FreightOrder> selectedOffers(ServerPlayer player, int direction) {
        if (editorMode || selected == null) return List.of();
        var level = player.serverLevel();
        return RouteStationData.get(level).offers(level, selected, core, direction);
    }

    public UUID coreId() { return coreId; }
    public boolean canCreate() { return canCreate; }
    public boolean canGenerate() { return canGenerate; }
    public boolean canReceive() { return canReceive; }
    public long nextRefillTick(boolean outbound) { return outbound ? refillTimes.outbound() : refillTimes.inbound(); }
    public int minLeg() { return minLeg; }
    public int maxLeg() { return maxLeg; }
    public int maxTotal() { return maxTotal; }

    @Override public boolean stillValid(Player player) {
        if (!(player instanceof ServerPlayer server)) return true;
        if (remote ? !NearbyDispatchStationAccess.isWithinHorizontalRange(player, core)
                : player.distanceToSqr(core.getX() + .5, core.getY() + .5, core.getZ() + .5) > 64.0) return false;
        return server.serverLevel().hasChunkAt(core) && RouteDispatchStationBlock.isDedicatedLineStation(server.level().getBlockState(core))
                && PlayerStationData.get(server.serverLevel()).routeStationId(core) != null
                && !PlayerDispatchStationBlock.isOnPhysicalStructure(server.serverLevel(), core);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override public void removed(Player player) {
        RewardDetailsService.close(this, player);
        super.removed(player);
    }

    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (!(viewer instanceof ServerPlayer server) || !stillValid(server)) return;
        if (!editorMode) statistics.sync(server, false);
        long now = server.level().getGameTime();
        if (now < nextSync) return;
        var data = RouteStationData.get(server.serverLevel());
        if (data.revision() != sentRevision || now >= nextSync + 90L
                || !editorMode && now % 10L == 0L && !refillTimes.equals(readRefillTimes(data))) sync(server, data);
    }

    private RefillTimes readRefillTimes(RouteStationData data) {
        return new RefillTimes(data.nextRefillTick(selected, core, 1), data.nextRefillTick(selected, core, -1));
    }

    private void sync(ServerPlayer player, RouteStationData data) {
        var level = player.serverLevel();
        var records = data.visibleAt(player, core, editorMode);
        if (records.stream().noneMatch(route -> route.id().equals(selected)))
            selected = records.stream().filter(route -> route.indexOf(core) >= 0).map(RouteStationData.Definition::id)
                    .findFirst().orElse(null);

        var tag = new CompoundTag();
        var stations = PlayerStationData.get(level);
        tag.putUUID("CoreId", stations.routeStationId(core));
        tag.putBoolean("CanGenerate", stations.hasPlatformForCargo(core, -1, 1, 1));
        tag.putBoolean("CanReceive", stations.hasReceivingPlatformForCargo(core, 1, 1));
        if (!editorMode) {
            boolean mayManage = mayManageCore(player, stations);
            tag.putBoolean("CanManageCore", mayManage);
            tag.putBoolean("CanClearCargo", mayManage && stations.platformsAt(core).stream().anyMatch(platform -> platform.groupId() > 0));
            tag.putBoolean("CanSubmit", stations.stationAt(core).submit());
            if (playerOwned) {
                tag.putString("StationOwner", stations.stationOwnerName(level, core));
                tag.putBoolean("OwnCore", stations.isOwner(core, player.getUUID()));
                tag.putIntArray("GenerationPlatforms", stations.platformsAt(core).stream()
                        .filter(platform -> platform.groupId() > 0 && platform.generate())
                        .mapToInt(PlayerStationData.PlatformView::number).sorted().toArray());
            }
            tag.put("Accepted", AcceptedOrderMapPoints.writeTag(player.getPersistentData(), level.dimension().location()));
        }
        if (editorMode) {
            tag.putBoolean("CanCreate", RouteStationData.canCreate(player));
            tag.putInt("MinLeg", FreightGameplayConfig.routeSetting(FreightGameplayConfig.ROUTE_MIN_LEG_DISTANCE));
            tag.putInt("MaxLeg", FreightGameplayConfig.routeSetting(FreightGameplayConfig.ROUTE_MAX_LEG_DISTANCE));
            tag.putInt("MaxTotal", FreightGameplayConfig.routeSetting(FreightGameplayConfig.ROUTE_MAX_TOTAL_DISTANCE));
        }
        if (selected != null) tag.putUUID("Selected", selected);
        tag.putInt("Cap", RouteStationData.limit());
        var routes = new ListTag();
        for (var definition : records) {
            var row = RoutePackets.mapEntry(level, definition);
            row.putBoolean("Enabled", definition.enabled());
            row.putBoolean("Working", data.isWorking(level, definition));
            row.putBoolean("Editable", definition.canEdit(player));
            row.putBoolean("Manageable", definition.canManage(player));
            row.putInt("Revision", definition.revision());
            var editors = new ListTag();
            if (editorMode && definition.canEdit(player)) {
                var stopIds = new ListTag();
                for (var stop : definition.stops()) {
                    var item = new CompoundTag();
                    item.putUUID("Id", stop.stationId());
                    stopIds.add(item);
                }
                row.put("StopIds", stopIds);
                row.put("OwnerProfile", profile(player, definition.owner()));
                for (UUID editor : definition.editors()) editors.add(profile(player, editor));
            }
            row.put("Editors", editors);
            routes.add(row);
        }
        tag.put("Routes", routes);
        if (!editorMode && selected != null) {
            for (int direction : new int[]{1, -1}) {
                var offers = new ListTag();
                for (var order : data.offers(level, selected, core, direction))
                    offers.add(order.saveForNetwork(level.registryAccess()));
                tag.put(direction > 0 ? "Outbound" : "Inbound", offers);
            }
        }
        if (!editorMode) {
            refillTimes = readRefillTimes(data);
            tag.putLong("OutboundRefill", refillTimes.outbound());
            tag.putLong("InboundRefill", refillTimes.inbound());
        }
        PacketDistributor.sendToPlayer(player, new RoutePackets.Update(containerId, false, tag));
        sentRevision = data.revision();
        nextSync = level.getGameTime() + 10;
    }

    public void applySnapshot(CompoundTag tag) {
        coreId = tag.getUUID("CoreId");
        canCreate = tag.getBoolean("CanCreate");
        canGenerate = tag.getBoolean("CanGenerate");
        canReceive = tag.getBoolean("CanReceive");
        canManageCore = tag.getBoolean("CanManageCore");
        canClearCargo = tag.getBoolean("CanClearCargo");
        canSubmit = tag.getBoolean("CanSubmit");
        stationOwner = tag.getString("StationOwner");
        ownCore = tag.getBoolean("OwnCore");
        generationPlatforms = tag.getIntArray("GenerationPlatforms");
        acceptedPoints = AcceptedOrderMapPoints.readTag(tag.getList("Accepted", Tag.TAG_COMPOUND));
        minLeg = tag.getInt("MinLeg");
        maxLeg = tag.getInt("MaxLeg");
        maxTotal = tag.getInt("MaxTotal");
        var routes = new ArrayList<RouteView>();
        for (Tag raw : tag.getList("Routes", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) raw;
            Set<UUID> editors = new HashSet<>();
            var profiles = new LinkedHashMap<UUID, PlayerEntry>();
            if (row.contains("OwnerProfile")) {
                var owner = readProfile(row.getCompound("OwnerProfile"));
                profiles.put(owner.id(), owner);
            }
            for (Tag item : row.getList("Editors", Tag.TAG_COMPOUND)) {
                var editor = readProfile((CompoundTag) item);
                editors.add(editor.id());
                profiles.put(editor.id(), editor);
            }
            routes.add(new RouteView(row.getUUID("Id"), row.getString("Name"),
                    Arrays.stream(row.getLongArray("Stops")).mapToObj(BlockPos::of).toList(),
                    row.getList("StopIds", Tag.TAG_COMPOUND).stream().map(rawId -> ((CompoundTag) rawId).getUUID("Id")).toList(),
                    Set.copyOf(editors), Map.copyOf(profiles), row.getUUID("Owner"), row.getString("OwnerName"),
                    row.getBoolean("Enabled"), row.getBoolean("Working"), row.getBoolean("Editable"),
                    row.getBoolean("Manageable"), row.getInt("Revision")));
        }
        view = new View(tag.hasUUID("Selected") ? tag.getUUID("Selected") : null, List.copyOf(routes),
                readOffers(tag, "Outbound"), readOffers(tag, "Inbound"), tag.getInt("Cap"));
        refillTimes = new RefillTimes(tag.contains("OutboundRefill", Tag.TAG_LONG) ? tag.getLong("OutboundRefill") : -1L,
                tag.contains("InboundRefill", Tag.TAG_LONG) ? tag.getLong("InboundRefill") : -1L);
    }

    private List<StationWorldData.FreightOrder> readOffers(CompoundTag tag, String key) {
        return tag.getList(key, Tag.TAG_COMPOUND).stream().map(raw ->
                StationWorldData.FreightOrder.loadFromNetwork((CompoundTag) raw, viewer.registryAccess())).toList();
    }

    private static CompoundTag profile(ServerPlayer viewer, UUID id) {
        var server = viewer.serverLevel().getServer();
        var online = server.getPlayerList().getPlayer(id);
        var tag = new CompoundTag();
        tag.putUUID("Id", id);
        tag.putBoolean("Online", online != null);
        if (online != null) tag.putString("Name", online.getGameProfile().getName());
        else if (server.getProfileCache() != null)
            server.getProfileCache().get(id).ifPresent(profile -> tag.putString("Name", profile.getName()));
        return tag;
    }

    public static PlayerEntry readProfile(CompoundTag tag) {
        return new PlayerEntry(tag.getUUID("Id"), tag.getString("Name"), tag.getBoolean("Online"));
    }

    private void sendEditorData(ServerPlayer player, RouteStationData routes, UUID routeId, CompoundTag request) {
        long now = player.level().getGameTime();
        if (now < nextEditorData) return;
        nextEditorData = now + 8;
        var route = routes.definition(routeId);
        if (routeId == null ? !RouteStationData.canCreate(player)
                : route == null || route.indexOf(core) < 0 || !route.canEdit(player)) return;
        int minX = request.getInt("MinX"), minZ = request.getInt("MinZ");
        int maxX = request.getInt("MaxX"), maxZ = request.getInt("MaxZ");
        if (minX > maxX || minZ > maxZ || minX < -30000000 || minZ < -30000000
                || maxX > 30000000 || maxZ > 30000000) return;
        var stations = PlayerStationData.get(player.serverLevel());
        var response = new CompoundTag();
        response.putBoolean("EditorData", true);
        response.putInt("Request", request.getInt("Request"));
        var points = new ListTag();
        UUID lineOwner = route == null ? player.getUUID() : route.owner();
        for (var pos : stations.routeStationsIn(minX, minZ, maxX, maxZ, 2048, lineOwner)) {
            var row = new CompoundTag();
            row.putLong("Pos", pos.asLong());
            row.putUUID("Id", stations.routeStationId(pos));
            points.add(row);
        }
        response.put("Stations", points);
        if (request.getBoolean("Players") && (route == null || route.canManage(player))) {
            var players = new ListTag();
            for (var online : player.serverLevel().getServer().getPlayerList().getPlayers())
                players.add(profile(player, online.getUUID()));
            response.put("Players", players);
        }
        PacketDistributor.sendToPlayer(player, new RoutePackets.Update(containerId, false, response));
    }

    private boolean mayManageCore(ServerPlayer player, PlayerStationData stations) {
        return !playerOwned || stations.isOwner(core, player.getUUID()) || player.hasPermissions(2);
    }

    private void clearCargo(ServerPlayer player) {
        var level = player.serverLevel();
        if (!mayManageCore(player, PlayerStationData.get(level))) return;
        String key = "message.create_aerofreight.clear_player_platform_cargo.";
        if (!DispatchStationBlock.arePlayerStationPlatformChunksLoaded(level, core)) {
            player.displayClientMessage(Component.translatable(key + "unloaded"), false);
            return;
        }
        var result = DispatchStationBlock.clearPlayerStationPlatforms(level, core);
        player.displayClientMessage(result.cargos() == 0 ? Component.translatable(key + "empty")
                : Component.translatable(key + "success", result.cargos(), result.orders()), false);
    }

    public void handle(ServerPlayer player, int action, CompoundTag tag) {
        if (viewer != player || !stillValid(player)) return;
        var level = player.serverLevel();
        var data = RouteStationData.get(level);
        UUID id = tag.hasUUID("Id") ? tag.getUUID("Id") : null;
        if (action == RoutePackets.EDITOR_DATA) {
            if (editorMode) sendEditorData(player, data, id, tag);
            return;
        }
        if (editorMode != (action == RoutePackets.SAVE || action == RoutePackets.DELETE)
                || player.level().getGameTime() < nextAction) return;
        nextAction = player.level().getGameTime() + 2;
        var editingRoute = editorMode && id != null ? data.definition(id) : null;
        String error = editorMode && id != null && (editingRoute == null || editingRoute.indexOf(core) < 0)
                ? "changed" : null;
        String offlineEditor = "";
        if (error == null) switch (action) {
            case RoutePackets.SELECT -> {
                if (id != null && data.visibleAt(player, core).stream().anyMatch(route -> route.id().equals(id))) selected = id;
            }
            case RoutePackets.SAVE -> {
                long[] encoded = tag.getLongArray("Stops");
                var authorizations = tag.getList("Editors", Tag.TAG_COMPOUND);
                if (encoded.length > RouteOrderPath.MAX_STOPS || authorizations.size() > RouteStationData.MAX_EDITORS) return;
                var editors = new HashSet<UUID>();
                for (Tag raw : authorizations) {
                    var entry = (CompoundTag) raw;
                    if (entry.hasUUID("Id")) editors.add(entry.getUUID("Id"));
                }
                var points = Arrays.stream(encoded).mapToObj(BlockPos::of).toList();
                var ids = tag.getList("StationIds", Tag.TAG_COMPOUND);
                var stations = PlayerStationData.get(level);
                boolean unchanged = ids.size() == points.size();
                for (int i = 0; unchanged && i < points.size(); i++) {
                    var entry = ids.getCompound(i);
                    unchanged = entry.hasUUID("Id") && entry.getUUID("Id").equals(stations.routeStationId(points.get(i)));
                }
                error = unchanged ? data.saveRoute(player, core, id, tag.getInt("Revision"), tag.getString("Name"),
                        points, editors, tag.getBoolean("Enabled")) : "invalid_stops";
                if ("editor_offline".equals(error)) {
                    offlineEditor = editors.stream()
                            .filter(editor -> editingRoute == null || !editingRoute.editors().contains(editor))
                            .filter(editor -> level.getServer().getPlayerList().getPlayer(editor) == null)
                            .findFirst().map(editor -> profile(player, editor).getString("Name")).orElse("");
                }
            }
            case RoutePackets.DELETE -> {
                if (id == null || !data.delete(player, id, tag.getInt("Revision"))) error = "denied";
            }
            case RoutePackets.ACCEPT -> {
                if (id == null || !id.equals(selected) || !data.accept(player, core, id, tag.getInt("Direction"),
                        tag.getString("Order"), playerOwned ? tag.getInt("Platform") : -1, tag)) error = "accept_failed";
            }
            case RoutePackets.MANIFEST -> { FreightManifestMenu.openFor(player); return; }
            case RoutePackets.HISTORY -> {
                if (playerOwned) PlayerDispatchStationBlock.openMenu(player, core, PlayerDispatchStationMenu.MODE_SUBMISSIONS, remote);
                return;
            }
            case RoutePackets.CLEAR_CARGO -> clearCargo(player);
            case RoutePackets.DISCARD_OFFER -> {
                if (id == null || !id.equals(selected) || !mayManageCore(player, PlayerStationData.get(level))) return;
                data.discardOffer(core, id, tag.getInt("Direction"), tag.getString("Order"));
            }
            case RoutePackets.SUBMIT -> {
                DispatchStationBlock.activeOrders(level, player).stream()
                        .filter(order -> order.routePath() != null && order.id().equals(tag.getString("Order"))
                                && DispatchStationBlock.isDestination(level, order, core))
                        .findFirst().ifPresent(order -> PlayerDispatchStationBlock.submitOrderFromMenu(player, core,
                                cn.blockforge.generated.createareofreight.infrastructure.network.StationDeliveryOrder.of(player.getUUID(), order)));
            }
            default -> { return; }
        }
        if (error != null) {
            var result = new CompoundTag(); result.putString("Error", error);
            if (!offlineEditor.isBlank()) result.putString("Player", offlineEditor);
            PacketDistributor.sendToPlayer(player, new RoutePackets.Update(containerId, false, result));
        } else if (action == RoutePackets.SAVE || action == RoutePackets.DELETE) {
            var result = new CompoundTag();
            result.putBoolean("Saved", true);
            PacketDistributor.sendToPlayer(player, new RoutePackets.Update(containerId, false, result));
        }
        sync(player, data);
    }
}
