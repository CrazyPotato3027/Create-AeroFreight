// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.OrderDestinationColors;
import cn.blockforge.generated.createareofreight.BuiltinFreightNames;
import cn.blockforge.generated.createareofreight.RouteStationData;
import cn.blockforge.generated.createareofreight.StationStatistics;
import cn.blockforge.generated.createareofreight.StationWorldData.FreightOrder;
import cn.blockforge.generated.createareofreight.api.client.StationGuiSprites;
import cn.blockforge.generated.createareofreight.api.client.StationGuiType;
import cn.blockforge.generated.createareofreight.infrastructure.network.AcceptedOrderMapPoints;
import cn.blockforge.generated.createareofreight.application.order.RouteOrderPath;
import cn.blockforge.generated.createareofreight.block.RouteDispatchStationMenu;
import cn.blockforge.generated.createareofreight.block.RouteDispatchStationMenu.PlayerEntry;
import cn.blockforge.generated.createareofreight.infrastructure.network.RoutePackets;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Map;
import java.util.UUID;

public final class RouteDispatchStationScreen extends StationOrderScreen<RouteDispatchStationMenu> {
    private static final String TEXT = "screen.create_aerofreight.route_station.";
    private static final int MAP_GAP = 4, MIN_MAP_WIDTH = 180, MAX_MAP_WIDTH = 320;
        private static final int CARD_WIDTH = 181, CARD_HEIGHT = 121, CARD_STEP = 126, ROWS = 2;
    private static final int SELECTOR_WIDTH = 184;
    private static final int CARD_TOP = 60, COLUMN_STEP = 194;
    private static final int LINE_ROWS = 12, STOP_ROWS = 7, STOP_ROW_HEIGHT = 22;
    private static final int PERMISSION_ROWS = 8, PICKER_ROWS = 7, FORM_MARGIN = 14;
    private static final int OUTBOUND = 0xFF476C43, INBOUND = 0xFF8C4740, INK = 0xFF423427;
    private final StationOrderMap editorMap = new StationOrderMap();
    private final SidePageTab mapTab = new SidePageTab("route_map", "screen.create_aerofreight.route_map.",
            button -> toggleMap());
    private final List<Control> controls = new ArrayList<>();
    private record Control(int x, int y, int w, int h, Runnable click) {
        boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private boolean mapNeedsFit = true;
    private boolean editorMapOpen;
    private int mapWidth;
    private boolean choosing;
    private boolean editing;
    private boolean enabled = true;
    private int choiceScroll;
    private final int[] scroll = new int[2];
    private UUID previousLine;
    private RouteDispatchStationMenu.View displayedView;
    private List<FreightOrder> displayedOrders = List.of();
    private Map<BlockPos, Integer> destinationColors = Map.of();
    private final List<RewardDisplay.RewardIcon> rewardIcons = new ArrayList<>();
    private boolean choosingDelivery;
    private int deliveryScroll;
    private String platformOrder = "";
    private int platformScroll;
    private int platformX, platformY;
    private final Map<String, Integer> orderPlatforms = new java.util.HashMap<>();
    private String selectedOrder = "";
    private RouteDispatchStationMenu.RouteView draftRoute;
    private EditBox routeName;
    private EditBox playerSearch;
    private BlockPos start, end, picked;
    private final List<BlockPos> waypoints = new ArrayList<>();
    private final Map<BlockPos, UUID> stationIds = new LinkedHashMap<>();
    private final Map<BlockPos, UUID> viewportStations = new LinkedHashMap<>();
    private final Map<UUID, PlayerEntry> editors = new LinkedHashMap<>();
    private final java.util.Set<UUID> checkedPlayers = new HashSet<>();
    private List<PlayerEntry> onlinePlayers = List.of();
    private boolean permissions, pickingPlayers, fitDraft;
    private int editScroll, requestId;
    private long requestAfter;
    private StationOrderMap.Viewport requestedViewport;
    private Component editorError, hoverHint;

    public RouteDispatchStationScreen(RouteDispatchStationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 400;
        imageHeight = menu.editorMode() ? 320 : menu.playerOwned() ? 367 : 347;
    }

    private static Component text(String key, Object... args) { return Component.translatable(TEXT + key, args); }

    @Override protected boolean showOrderMap() { return !menu.editorMode(); }
    @Override protected boolean allowsRoutePlanning() { return false; }
    @Override protected BlockPos mapStation() { return menu.core(); }
    @Override protected StationGuiType mapStationType() {
        return menu.playerOwned() ? StationGuiType.PLAYER_STATION : StationGuiType.WILD_STATION;
    }
    @Override protected List<FreightOrder> mapOrders() { return displayedOrders; }
    @Override protected List<AcceptedOrderMapPoints> acceptedMapPoints() { return menu.acceptedPoints(); }
    @Override protected String selectedMapOrderId() { return selectedOrder; }
    @Override protected FreightOrder selectedFreightOrder() {
        return displayedOrders.stream().filter(order -> order.id().equals(selectedOrder)).findFirst().orElse(null);
    }
    @Override protected void selectMapOrder(String id) {
        selectOrder(id);
        for (int column = 0; column < scroll.length; column++) {
            var orders = column == 0 ? menu.view().outbound() : menu.view().inbound();
            for (int i = 0; i < orders.size(); i++) {
                if (!orders.get(i).id().equals(id)) continue;
                scroll[column] = Math.clamp(scroll[column], Math.max(0, i - ROWS + 1), i);
                return;
            }
        }
    }

    private void toggleMap() {
        editorMapOpen = !editorMapOpen;
        editorMap.cancelGesture();
        rebuildWidgets();
    }

    @Override protected int minimumLayoutWidth() {
        return !editing ? super.minimumLayoutWidth() : imageWidth + SidePageTab.PROTRUSION
                + (editorMapOpen ? MAP_GAP + MIN_MAP_WIDTH : 0);
    }

    @Override protected int leftExtension(int width) {
        if (!editing) return super.leftExtension(width);
        mapWidth = editorMapOpen
                ? Math.clamp(width - imageWidth - SidePageTab.PROTRUSION - MAP_GAP - 8, MIN_MAP_WIDTH, MAX_MAP_WIDTH) : 0;
        return guiLeftExtension();
    }

    @Override protected int guiLeftExtension() {
        return editing ? SidePageTab.PROTRUSION + (mapWidth > 0 ? MAP_GAP + mapWidth : 0) : super.guiLeftExtension();
    }

    @Override protected boolean hasClickedOutside(double x, double y, int left, int top, int button) {
        if (!editing) return super.hasClickedOutside(x, y, left, top, button);
        return x < left - guiLeftExtension() || x >= left + imageWidth || y < top || y >= top + imageHeight;
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override protected void init() {
        super.init();
        if (!menu.editorMode()) orderMap().hideDedicatedOrdinals();
        if (editing) {
            initFields();
            int mapLeft = mapWidth > 0 ? leftPos - MAP_GAP - mapWidth : leftPos;
            mapTab.place(mapLeft - SidePageTab.PROTRUSION, topPos + 5, mapWidth > 0, true);
            addRenderableWidget(mapTab);
            if (mapWidth > 0) editorMap.setBounds(mapLeft, topPos, mapWidth, imageHeight, menu.core());
        }
    }

    private void initFields() {
        String name = routeName != null ? routeName.getValue() : draftRoute == null ? "" : draftRoute.name();
        routeName = new EditBox(font, leftPos + FORM_MARGIN + 5, topPos + 27, formWidth() - 10, 12, text("name"));
        styleEditBox(routeName);
        routeName.setMaxLength(RouteStationData.MAX_NAME_LENGTH);
        routeName.setEditable(draftRoute == null || draftRoute.manageable());
        routeName.setValue(name);
        addRenderableWidget(routeName);
        String query = playerSearch == null ? "" : playerSearch.getValue();
        playerSearch = new EditBox(font, leftPos + FORM_MARGIN + 5, topPos + 77, formWidth() - 10, 12, text("search_players"));
        styleEditBox(playerSearch);
        playerSearch.setMaxLength(32);
        playerSearch.setHint(text("search_players"));
        playerSearch.setValue(query);
        playerSearch.setResponder(value -> editScroll = 0);
        playerSearch.visible = pickingPlayers;
        addRenderableWidget(playerSearch);
    }

    private static void styleEditBox(EditBox box) {
        box.setBordered(false);
        box.setTextShadow(false);
        box.setTextColor(0xFF423427);
        box.setTextColorUneditable(0xFF807268);
    }

    private static void drawEditBoxBackground(GuiGraphics g, int x, int y, int width, int height) {
        g.fill(x, y, x + width, y + height, 0xFF957C54);
        g.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xFFF9F1DF);
    }

    private void edit(RouteDispatchStationMenu.RouteView route) {
        editing = true;
        editorMapOpen = true;
        draftRoute = route;
        routeName = null;
        playerSearch = null;
        permissions = pickingPlayers = false;
        editScroll = 0;
        editorError = null;
        stationIds.clear();
        viewportStations.clear();
        editors.clear();
        checkedPlayers.clear();
        onlinePlayers = List.of();
        waypoints.clear();
        picked = start = route == null ? menu.core() : route.stops().getFirst();
        end = route == null ? null : route.stops().getLast();
        if (route == null) stationIds.put(start, menu.coreId());
        else {
            waypoints.addAll(route.stops().subList(1, route.stops().size() - 1));
            for (int i = 0; i < route.stops().size(); i++) stationIds.put(route.stops().get(i), route.stopIds().get(i));
            for (UUID id : route.editors()) editors.put(id, route.profiles().get(id));
        }
        fitDraft = true;
        requestedViewport = null;
        requestAfter = 0;
        enabled = route == null || route.enabled();
        rebuildWidgets();
    }

    void saved() {
        editing = false;
        choosing = false;
        editorMap.cancelGesture();
        editorError = null;
        setFocused(null);
        rebuildWidgets();
    }

    void editorError(String suffix, Object... args) {
        if (editing) editorError = Component.translatable("message.create_aerofreight.route." + suffix, args);
    }

    void editorData(CompoundTag data) {
        if (!editing || data.getInt("Request") != requestId) return;
        viewportStations.clear();
        for (Tag raw : data.getList("Stations", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) raw;
            viewportStations.put(BlockPos.of(row.getLong("Pos")), row.getUUID("Id"));
        }
        if (data.contains("Players"))
            onlinePlayers = data.getList("Players", Tag.TAG_COMPOUND).stream()
                    .map(raw -> RouteDispatchStationMenu.readProfile((CompoundTag) raw))
                    .sorted(Comparator.comparing(PlayerEntry::name, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    @Override protected void rebuildWidgets() {
        clearWidgets();
        init();
    }

    private void send(int action, CompoundTag tag) {
        PacketDistributor.sendToServer(new RoutePackets.Request(menu.containerId, action, tag));
    }

    private void saveDraft() {
        var positions = draftStops();
        if (start == null || end == null || draftRoute == null && !positions.contains(menu.core())) {
            editorError("invalid_stops");
            return;
        }
        if (!validDistances(positions)) {
            editorError("invalid_distance");
            return;
        }
        var data = identity(draftRoute);
        data.putLongArray("Stops", positions.stream().mapToLong(BlockPos::asLong).toArray());
        var stationRows = new ListTag();
        for (BlockPos pos : positions) {
            var row = new CompoundTag();
            row.putUUID("Id", stationIds.get(pos));
            stationRows.add(row);
        }
        data.put("StationIds", stationRows);
        var authors = new ListTag();
        for (UUID id : editors.keySet()) {
            var row = new CompoundTag();
            row.putUUID("Id", id);
            authors.add(row);
        }
        data.put("Editors", authors);
        data.putString("Name", routeName.getValue());
        data.putBoolean("Enabled", enabled);
        send(RoutePackets.SAVE, data);
    }

    private List<BlockPos> draftStops() {
        var stops = new ArrayList<BlockPos>(RouteOrderPath.MAX_STOPS);
        if (start != null) stops.add(start);
        stops.addAll(waypoints);
        if (end != null) stops.add(end);
        return stops;
    }

    private List<BlockPos> editorPoints(List<BlockPos> draft) {
        var points = new java.util.LinkedHashSet<>(draft);
        points.addAll(viewportStations.keySet());
        return List.copyOf(points);
    }

    private static double leg(BlockPos a, BlockPos b) {
        return Math.hypot(b.getX() - (double) a.getX(), b.getZ() - (double) a.getZ());
    }

    private static double length(List<BlockPos> stops) {
        double length = 0;
        for (int i = 1; i < stops.size(); i++) length += leg(stops.get(i - 1), stops.get(i));
        return length;
    }

    private boolean validLeg(double distance) { return distance >= menu.minLeg() && distance <= menu.maxLeg(); }

    private boolean validDistances(List<BlockPos> stops) {
        for (int i = 1; i < stops.size(); i++) if (!validLeg(leg(stops.get(i - 1), stops.get(i)))) return false;
        return menu.maxTotal() == 0 || length(stops) <= menu.maxTotal();
    }

    private static CompoundTag identity(RouteDispatchStationMenu.RouteView route) {
        var data = new CompoundTag();
        if (route != null) { data.putUUID("Id", route.id()); data.putInt("Revision", route.revision()); }
        return data;
    }

    private static String coordinates(BlockPos pos) { return pos.getX() + ", " + pos.getY() + ", " + pos.getZ(); }

    private void drawLabel(GuiGraphics g, Component value, int x, int y, int max, int color) {
        g.drawString(font, font.plainSubstrByWidth(value.getString(), Math.max(0, max)), x, y, color, false);
    }

    private void button(GuiGraphics g, Component label, int x, int y, int w, int h, int mx, int my, Runnable action) {
        var control = new Control(x, y, w, h, action);
        if (action != null) controls.add(control);
        g.blitSprite(StationGuiSprites.button(mapStationType(), action != null, control.hit(mx, my)), x, y, w, h);
        int labelWidth = Math.min(w - 8, font.width(label));
        drawLabel(g, label, x + (w - labelWidth) / 2, y + (h - font.lineHeight) / 2 + 1, labelWidth, INK);
    }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (showOrderMap()) {
            var view = menu.view();
            var current = view.current();
            boolean changedLine = !Objects.equals(view.selected(), previousLine);
            if (changedLine) {
                previousLine = view.selected();
                mapNeedsFit = true;
                if (displayedView != null && displayedView.selected() != null) selectOrder("");
                scroll[0] = scroll[1] = 0;
                platformOrder = "";
                orderPlatforms.clear();
            }
            if (view != displayedView) {
                displayedView = view;
                var combined = new ArrayList<>(view.outbound());
                combined.addAll(view.inbound());
                displayedOrders = List.copyOf(combined);
                destinationColors = OrderDestinationColors.forDestinations(displayedOrders.stream().map(FreightOrder::destination).toList());
                orderPlatforms.keySet().removeIf(id -> displayedOrders.stream().noneMatch(order -> order.id().equals(id)));
                if (displayedOrders.stream().noneMatch(order -> order.id().equals(platformOrder))) platformOrder = "";
                orderMap().setOrders(displayedOrders);
                orderMap().setAcceptedOrders(menu.acceptedPoints());
                if (selectedFreightOrder() == null) selectOrder(combined.isEmpty() ? "" : combined.getFirst().id());
                orderMap().setSelection(selectedOrder, false);
                orderMap().setDedicatedLine(current == null ? null
                        : new RouteMapClient.Line(current.id(), current.owner(), current.ownerName(), current.name(), current.stops()));
            }
            if (current != null && mapNeedsFit && orderMap().viewport().width() > 0) {
                orderMap().fitRoute(current.stops());
                mapNeedsFit = false;
            }
        }
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override protected void renderBg(GuiGraphics g, float partialTick, int mx, int my) {
        controls.clear();
        rewardIcons.clear();
        hoverHint = null;
        var theme = guiTheme();
        theme.panel(g, StationGuiSprites.background(mapStationType()), leftPos, topPos, imageWidth, imageHeight, 0xFFF4EAD5, 0xFF5D4733);
        if (editing) {
            drawEditor(g, mx, my, partialTick);
            return;
        }
        if (menu.editorMode()) {
            drawEditorList(g, mx, my);
            return;
        }
        var view = menu.view();
        var current = view.current();
        button(g, current == null ? text("select") : Component.literal(current.name() + "  ▾"), leftPos + 12, topPos + 8,
                SELECTOR_WIDTH, 20, mx, my, () -> { choosing = !choosing; choosingDelivery = false; platformOrder = ""; choiceScroll = 0; });
        if (!menu.playerOwned()) {
            clearCargoButton(g, leftPos + 201, topPos + 8, 92, 20, mx, my);
        }
        button(g, text("my_orders"), leftPos + imageWidth - 102, topPos + 8, 90, 20, mx, my,
                () -> send(RoutePackets.MANIFEST, new CompoundTag()));

        boolean working = current != null && current.working() && current.stops().contains(menu.core());
        String status = current == null ? "idle" : !working ? "line_unavailable"
                : !menu.canGenerate() && !menu.canReceive() ? "no_platforms"
                : !menu.canGenerate() ? "no_generation_platform" : !menu.canReceive() ? "no_receiving_platform" : "working";
        drawLabel(g, text(status), leftPos + 13, topPos + 33, imageWidth - 26, INK);
        boolean showRefill = working && menu.canGenerate();
        drawColumn(g, view.outbound(), 0, showRefill ? menu.nextRefillTick(true) : -1L, mx, my);
        drawColumn(g, view.inbound(), 1, showRefill ? menu.nextRefillTick(false) : -1L, mx, my);

        if (menu.playerOwned()) {
            var stats = StationStatisticsClient.at(menu, menu.core());
            button(g, StationStatisticsClient.likeLabel(menu, false), leftPos + 102, topPos + 317, 95, 17, mx, my,
                    StationStatisticsClient.canLike(menu, stats) ? () -> StationStatisticsClient.like(menu, stats) : null);
            if (menu.ownsCore()) button(g, Component.translatable("screen.create_aerofreight.submission_tab"),
                    leftPos + 201, topPos + 317, 92, 17, mx, my, () -> send(RoutePackets.HISTORY, new CompoundTag()));
            clearCargoButton(g, leftPos + imageWidth - 103, topPos + 317, 91, 17, mx, my);
            renderOwnerStatistics(g, stats);
        }
        var deliveries = deliveries();
        button(g, Component.translatable("screen.create_aerofreight.submit"), leftPos + 12, topPos + 317, 86, 17, mx, my,
                !menu.canSubmit() || deliveries.isEmpty() ? null : () -> {
                    choosing = false;
                    platformOrder = "";
                    if (deliveries.size() == 1) submit(deliveries.getFirst());
                    else { choosingDelivery = !choosingDelivery; deliveryScroll = 0; }
                });
        if (choosing) drawChoices(g, mx, my);
        if (choosingDelivery) drawDeliveryChoices(g, mx, my, deliveries);
        if (!platformOrder.isEmpty()) drawPlatformChoices(g, mx, my);
    }

    private void clearCargoButton(GuiGraphics g, int x, int y, int width, int height, int mx, int my) {
        button(g, Component.translatable("screen.create_aerofreight.clear_platform_cargo"),
                x, y, width, height, mx, my, menu.canClearCargo() ? this::confirmCargoClear : null);
    }

    private void renderOwnerStatistics(GuiGraphics g, StationStatistics stats) {
        int y = topPos + 344;
        var theme = guiTheme();
        drawLabel(g, Component.translatable("screen.create_aerofreight.station_total_deliveries", stats == null ? "—" : stats.deliveries()),
                leftPos + 12, y, 100, theme.color(FreightGuiTheme.DELIVERIES_TEXT));
        String owner = font.plainSubstrByWidth(
                Component.translatable("screen.create_aerofreight.bound_player", menu.stationOwner()).getString(), 176);
        g.drawString(font, owner, leftPos + (imageWidth - font.width(owner)) / 2, y, theme.color(INK), false);
        var likes = Component.translatable("screen.create_aerofreight.station_total_likes", stats == null ? "—" : stats.likes());
        int likesWidth = Math.min(100, font.width(likes));
        drawLabel(g, likes, leftPos + imageWidth - 12 - likesWidth, y, likesWidth, theme.color(FreightGuiTheme.LIKES_TEXT));
    }

    private List<String> deliveries() {
        return menu.acceptedPoints().stream().filter(point -> point.routePath() != null && point.destination().equals(menu.core())
                && point.routePath().destinationStationId().equals(menu.coreId())).map(AcceptedOrderMapPoints::id).toList();
    }

    private void submit(String order) {
        choosingDelivery = false;
        var payload = new CompoundTag();
        payload.putString("Order", order);
        send(RoutePackets.SUBMIT, payload);
    }

    private void drawDeliveryChoices(GuiGraphics g, int mx, int my, List<String> deliveries) {
        int rows = Math.min(deliveries.size(), 8);
        deliveryScroll = Math.clamp(deliveryScroll, 0, deliveries.size() - rows);
        g.pose().pushPose();
        g.pose().translate(0, 0, 250);
        for (int i = 0; i < rows; i++) {
            String id = deliveries.get(deliveryScroll + i);
            button(g, Component.literal(id), leftPos + 12, topPos + 315 - (rows - i) * 18, 86, 18, mx, my, () -> submit(id));
        }
        g.pose().popPose();
    }

    private void drawPlatformChoices(GuiGraphics g, int mx, int my) {
        int[] platforms = menu.generationPlatforms();
        int count = platforms.length + 1;
        int rows = Math.min(count, 6);
        int y = Math.min(platformY, topPos + imageHeight - 9 - rows * 17);
        platformScroll = Math.clamp(platformScroll, 0, count - rows);
        g.pose().pushPose();
        g.pose().translate(0, 0, 250);
        for (int i = 0; i < rows; i++) {
            int index = platformScroll + i;
            int number = index == 0 ? -1 : platforms[index - 1];
            Component label = number < 0 ? Component.translatable("screen.create_aerofreight.platform_auto")
                    : Component.literal("#" + number);
            button(g, label, platformX, y + i * 17, 100, 17, mx, my, () -> {
                orderPlatforms.put(platformOrder, number);
                platformOrder = "";
            });
        }
        g.pose().popPose();
    }

    private void confirmCargoClear() {
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            minecraft.setScreen(this);
            if (confirmed) send(RoutePackets.CLEAR_CARGO, new CompoundTag());
        }, Component.translatable("screen.create_aerofreight.clear_platform_cargo_confirm_title"),
                text("clear_confirm"), Component.translatable("screen.create_aerofreight.clear_platform_cargo_confirm_yes"),
                Component.translatable("gui.cancel")));
    }

    private void drawColumn(GuiGraphics g, List<FreightOrder> orders, int column, long refillTick, int mx, int my) {
        int x = leftPos + 12 + column * COLUMN_STEP;
        int header = topPos + 43;
        int accent = column == 0 ? OUTBOUND : INBOUND;
        int count = orders.size();
        g.fill(x, header, x + CARD_WIDTH, header + 14, column == 0 ? 0xFFD6E2BE : 0xFFECCFC2);
        g.fill(x, header, x + CARD_WIDTH, header + 1, accent);
        int cap = menu.view().cap();
        Component refill = refillLabel(refillTick, count >= cap);
        int right = x + CARD_WIDTH - 5;
        int refillWidth = refill == null ? 0 : Math.min(CARD_WIDTH - 10, font.width(refill));
        if (refill != null) drawLabel(g, refill, right - refillWidth, header + 4, refillWidth, accent);
        int countWidth = CARD_WIDTH - 10 - (refill == null ? 0 : refillWidth + 5);
        drawLabel(g, text(column == 0 ? "outbound" : "inbound", count, cap), x + 5, header + 4, countWidth, accent);
        scroll[column] = Math.clamp(scroll[column], 0, Math.max(0, count - ROWS));
        for (int index = scroll[column]; index < Math.min(count, scroll[column] + ROWS); index++) {
            var order = orders.get(index);
            int y = topPos + CARD_TOP + (index - scroll[column]) * CARD_STEP;
            var control = new Control(x, y, CARD_WIDTH, CARD_HEIGHT, () -> selectOrder(order.id()));
            controls.add(control);
            boolean selected = selectedOrder.equals(order.id());
            int destinationColor = destinationColors.get(order.destination());
            guiTheme().orderCard(g, menu.playerOwned() ? StationGuiSprites.PLAYER_CARD : StationGuiSprites.WILD_CARD,
                    x, y, CARD_WIDTH, CARD_HEIGHT, destinationColor, selected, (index & 1) != 0, 0xFFF5E6BB, destinationColor);
            drawStationOrderTitle(g, Component.literal(order.id() + "  ")
                            .append(guiTheme().orderType(BuiltinFreightNames.orderTypeComponent(order.orderType()))),
                    order, x + 6, y + 8, CARD_WIDTH - 12, selected, false);
            cardText(g, Component.translatable("screen.create_aerofreight.cargo_type",
                    BuiltinFreightNames.cargoComponent(order.cargoType())), x + 6, y + 20, CARD_WIDTH - 12);
            boolean economy = order.economy().present();
            cardText(g, Component.translatable("screen.create_aerofreight.size", order.width(), order.height(), order.length()),
                    x + 6, y + 32, economy ? 65 : CARD_WIDTH - 12);
            cardText(g, order.express() ? Component.translatable("screen.create_aerofreight.deadline_minutes",
                            Math.ceilDiv(order.timeLimitTicks(), 1200L)) : Component.translatable("screen.create_aerofreight.permanent"),
                    x + (economy ? 72 : 6), y + (economy ? 32 : 43), CARD_WIDTH - (economy ? 78 : 12));
            drawOrderDestination(g, BuiltinFreightNames.stationComponent(order.destinationName()),
                    order.destination(), x + 6, y + (economy ? 42 : 54), CARD_WIDTH - 12, 0xFFB9D6D0);
            cardText(g, Component.translatable("screen.create_aerofreight.distance", order.distanceBlocks()), x + 6, y + (economy ? 52 : 65), 77);
            if (minecraft.level != null) {
                long seconds = Math.ceilDiv(order.remainingTicks(minecraft.level.getGameTime()), 20L);
                drawOrderCardText(g, Component.translatable("screen.create_aerofreight.order_remaining", seconds / 60,
                        String.format(Locale.ROOT, "%02d", seconds % 60)).getString(), x + 86, y + (economy ? 52 : 65), CARD_WIDTH - 92, 0xFFFFD45C, true);
            }
            if (order.rewardPreviewTotal() > 0) rewardIcons.addAll(drawOrderRewards(g, x + 6, y + (economy ? 61 : 78), order.rewardPreview(),
                    order.rewardPreviewTotal(), order.id(), order.createdAt(), CARD_WIDTH - 12, y, y + CARD_HEIGHT));
            if (economy) CurrencyOrderDisplay.draw(this, g, order.economy(), x + 6,
                    y + (order.rewardPreviewTotal() > 0 ? 78 : 66), CARD_WIDTH - 12, false);
            if (menu.playerOwned()) {
                int platform = orderPlatforms.getOrDefault(order.id(), -1);
                button(g, platform > 0 ? Component.literal("#" + platform) : text("platform"), x + 6, y + 99, 59, 16,
                        mx, my, !menu.canGenerate() ? null : () -> {
                            selectOrder(order.id());
                            choosing = choosingDelivery = false;
                            platformOrder = platformOrder.equals(order.id()) ? "" : order.id();
                            platformScroll = 0;
                            platformX = x + 6;
                            platformY = y + 116;
                        });
            }
            int acceptX = menu.playerOwned() ? 69 : 6;
            button(g, text("accept"), x + acceptX, y + 99, menu.playerOwned() ? 49 : 81, 16, mx, my, !menu.canGenerate() ? null
                    : () -> confirmEconomyAcceptance(order.economy(), () -> actOnOffer(RoutePackets.ACCEPT, order, column)));
            int deleteX = menu.playerOwned() ? 123 : 94;
            button(g, Component.translatable("screen.create_aerofreight.delete_order"), x + deleteX, y + 99, 175 - deleteX, 16, mx, my,
                    menu.canManageCore() ? () -> actOnOffer(RoutePackets.DISCARD_OFFER, order, column) : null);
        }
        if (count == 0) drawLabel(g, text("empty"), x + 5, header + 22, CARD_WIDTH - 10, INK);
        if (count > ROWS) {
            int y = topPos + CARD_TOP;
            int height = (ROWS - 1) * CARD_STEP + CARD_HEIGHT;
            int thumb = Math.max(10, height * ROWS / count);
            int top = y + scroll[column] * (height - thumb) / (count - ROWS);
            g.blitSprite(StationGuiSprites.scrollbarTrack(mapStationType()), x + CARD_WIDTH + 3, y, 4, height);
            g.blitSprite(StationGuiSprites.scrollbarThumb(mapStationType()), x + CARD_WIDTH + 3, top, 4, thumb);
            registerScrollbar(x + CARD_WIDTH + 2, y, 6, height, thumb, scroll[column], count - ROWS, value -> scroll[column] = value);
        }
    }

    private void actOnOffer(int action, FreightOrder order, int column) {
        selectOrder(order.id());
        var line = menu.view().current();
        if (line == null) return;
        var data = identity(line);
        data.putString("Order", order.id());
        data.putInt("Direction", column == 0 ? 1 : -1);
        if (action == RoutePackets.ACCEPT) {
            data.putInt("Platform", orderPlatforms.getOrDefault(order.id(), -1));
            data.putLong("CreatedAt", order.createdAt());
            data.putLong("Seed", order.rewardSeed());
            order.economy().save(data);
        }
        send(action, data);
    }

    private void cardText(GuiGraphics g, Component text, int x, int y, int width) {
        drawOrderCardText(g, text.getString(), x, y, width, 0xFFD5E0E0, false);
    }

    private Component refillLabel(long refillTick, boolean full) {
        if (full) return Component.translatable("screen.create_aerofreight.order_generation_full");
        if (refillTick < 0 || minecraft.level == null) return null;
        long seconds = Math.ceilDiv(Math.max(0L, refillTick - minecraft.level.getGameTime()), 20L);
        long remainder = seconds % 60L;
        return Component.translatable("screen.create_aerofreight.next_order", seconds / 60L,
                remainder < 10L ? "0" + remainder : Long.toString(remainder));
    }

    private void selectOrder(String id) {
        if (selectedOrder.equals(id)) return;
        selectedOrder = id;
        resetOrderDetailsScroll();
        highlightMapSelection();
    }

    private void drawChoices(GuiGraphics g, int mx, int my) {
        var routes = menu.view().routes().stream().sorted(Comparator
                .comparing((RouteDispatchStationMenu.RouteView row) -> !row.stops().contains(menu.core()))
                .thenComparing(RouteDispatchStationMenu.RouteView::name)).toList();
        int visible = Math.min(8, routes.size());
        choiceScroll = Math.clamp(choiceScroll, 0, routes.size() - visible);
        int x = leftPos + 12, y = topPos + 30;
        g.pose().pushPose(); g.pose().translate(0, 0, 250);
        g.fill(x, y, x + SELECTOR_WIDTH, y + 18 * Math.max(1, visible), 0xFFEBD7AE);
        controls.removeIf(control -> control.y() >= y);
        for (int index = 0; index < visible; index++) {
            var row = routes.get(choiceScroll + index);
            button(g, Component.literal((row.id().equals(menu.view().selected()) ? "✔ " : "") + row.name()),
                    x, y + 18 * index, SELECTOR_WIDTH, 18, mx, my, () -> {
                        choosing = false; send(RoutePackets.SELECT, identity(row));
                    });
        }
        if (routes.isEmpty()) drawLabel(g, text("empty"), x + 6, y + 4, 168, INK);
        g.pose().popPose();
    }

    private void drawEditor(GuiGraphics g, int mx, int my, float partialTick) {
        int x = leftPos + FORM_MARGIN, y = topPos;
        int width = formWidth();
        var stops = draftStops();
        if (mapWidth > 0 && fitDraft) {
            int range = Math.clamp(menu.minLeg(), 256, 1024);
            editorMap.fitRoute(stops.size() > 1 ? stops : List.of(menu.core().offset(-range, 0, -range),
                    menu.core().offset(range, 0, range)));
            fitDraft = false;
        }
        if (mapWidth > 0 || pickingPlayers) requestEditorData();
        if (mapWidth > 0) {
            var line = new RouteMapClient.Line(draftRoute == null ? null : draftRoute.id(),
                    draftRoute == null ? minecraft.player.getUUID() : draftRoute.owner(),
                    draftRoute == null ? minecraft.player.getGameProfile().getName() : draftRoute.ownerName(),
                    routeName.getValue().strip(), stops);
            editorMap.renderEditor(g, font, minecraft, mx, my, interfaceScale(), partialTick, guiTheme(),
                    editorPoints(stops), line, start, end, picked, menu.minLeg(), menu.maxLeg());
        }
        drawLabel(g, text("name"), x, y + 12, width, INK);
        drawEditBoxBackground(g, x, y + 22, width, 20);
        int half = (width - 4) / 2;
        button(g, text("stops_tab"), x, y + 48, half, 18, mx, my, permissions ? () -> showPermissions(false) : null);
        button(g, text("editors_tab"), x + half + 4, y + 48, width - half - 4, 18, mx, my,
                !permissions ? () -> showPermissions(true) : null);
        if (permissions) drawPermissions(g, x, y, mx, my);
        else drawDraftStops(g, stops, x, y, mx, my);
        int footer = y + imageHeight - 35;
        int actionWidth = (width - 12) / 4;
        button(g, text(enabled ? "enabled" : "paused"), x, footer, actionWidth, 19, mx, my, () -> enabled = !enabled);
        button(g, text("save"), x + actionWidth + 4, footer, actionWidth, 19, mx, my, this::saveDraft);
        button(g, text("cancel"), x + 2 * (actionWidth + 4), footer, actionWidth, 19, mx, my, this::saved);
        if (draftRoute != null && draftRoute.manageable())
            button(g, text("delete"), x + 3 * (actionWidth + 4), footer, actionWidth, 19, mx, my, () ->
                    minecraft.setScreen(new ConfirmScreen(confirmed -> {
                        minecraft.setScreen(this);
                        if (confirmed) send(RoutePackets.DELETE, identity(draftRoute));
                    }, text("delete"), text("delete_confirm", draftRoute.name()))));
    }

    private int formWidth() { return imageWidth - 2 * FORM_MARGIN; }

    private void requestEditorData() {
        if (editorMap.isPressed()) return;
        var view = editorMap.viewport();
        long now = Util.getMillis();
        if (!view.equals(requestedViewport)) {
            requestedViewport = view;
            requestAfter = now + 200;
            return;
        }
        if (now < requestAfter) return;
        requestAfter = now + (pickingPlayers ? 1500 : 5000);
        var data = identity(draftRoute);
        data.putInt("Request", ++requestId);
        var bounds = view.worldBounds(minecraft.level.getMinBuildHeight(), minecraft.level.getMaxBuildHeight());
        data.putInt("MinX", worldBound(Math.floor(bounds.minX())));
        data.putInt("MinZ", worldBound(Math.floor(bounds.minZ())));
        data.putInt("MaxX", worldBound(Math.ceil(bounds.maxX())));
        data.putInt("MaxZ", worldBound(Math.ceil(bounds.maxZ())));
        data.putBoolean("Players", pickingPlayers);
        send(RoutePackets.EDITOR_DATA, data);
    }

    private static int worldBound(double value) { return Math.clamp((int) value, -30000000, 30000000); }

    private void drawEditorList(GuiGraphics g, int mx, int my) {
        var routes = menu.view().routes().stream().sorted(Comparator.comparing(RouteDispatchStationMenu.RouteView::name,
                String.CASE_INSENSITIVE_ORDER).thenComparing(RouteDispatchStationMenu.RouteView::id)).toList();
        drawLabel(g, text("station_lines"), leftPos + 12, topPos + 15, imageWidth - 160, INK);
        int newLineX = leftPos + imageWidth - 134;
        button(g, text("new_line"), newLineX, topPos + 9, 121, 19, mx, my,
                menu.canCreate() ? () -> edit(null) : null);
        if (!menu.canCreate() && new Control(newLineX, topPos + 9, 121, 19, null).hit(mx, my))
            hoverHint = Component.translatable("message.create_aerofreight.route.limit");
        int x = leftPos + 12, y = topPos + 38, rowWidth = imageWidth - 34;
        editScroll = Math.clamp(editScroll, 0, Math.max(0, routes.size() - LINE_ROWS));
        for (int i = 0; i < Math.min(LINE_ROWS, routes.size() - editScroll); i++) {
            var row = routes.get(i + editScroll);
            int top = y + i * 22;
            button(g, Component.literal(row.name()), x, top, rowWidth, 20, mx, my, row.editable() ? () -> edit(row) : null);
            if (new Control(x, top, rowWidth, 20, null).hit(mx, my)) {
                if (!row.editable()) hoverHint = text("no_edit_permission");
                else if (font.width(row.name()) > rowWidth - 8) hoverHint = Component.literal(row.name());
            }
        }
        if (routes.isEmpty()) drawLabel(g, text("idle"), x, y + 5, rowWidth, INK);
        drawListScrollbar(g, x + rowWidth + 5, y, LINE_ROWS * 22, routes.size(), LINE_ROWS);
    }

    private void drawDraftStops(GuiGraphics g, List<BlockPos> stops, int x, int y, int mx, int my) {
        int width = formWidth();
        int rowWidth = width - 8;
        int controlsX = x + rowWidth - 52;
        drawLabel(g, picked == null ? text("pick_station") : Component.literal(coordinates(picked)), x, y + 72, width, INK);
        boolean canUse = picked != null && (stops.contains(picked) || viewportStations.containsKey(picked));
        int roleWidth = (width - 8) / 3;
        button(g, text("role_start"), x, y + 84, roleWidth, 18, mx, my, canUse ? () -> setRole(0) : null);
        button(g, text("role_stop"), x + roleWidth + 4, y + 84, roleWidth, 18, mx, my, canUse ? () -> setRole(1) : null);
        button(g, text("role_end"), x + 2 * (roleWidth + 4), y + 84, roleWidth, 18, mx, my, canUse ? () -> setRole(2) : null);
        editScroll = Math.clamp(editScroll, 0, Math.max(0, stops.size() - STOP_ROWS));
        for (int i = editScroll; i < Math.min(editScroll + STOP_ROWS, stops.size()); i++) {
            var stop = stops.get(i);
            int top = y + 108 + (i - editScroll) * STOP_ROW_HEIGHT;
            double distance = i == 0 ? 0 : leg(stops.get(i - 1), stop);
            int color = i > 0 && !validLeg(distance) ? INBOUND : stop.equals(start) ? OUTBOUND : INK;
            g.fill(x, top, x + rowWidth, top + STOP_ROW_HEIGHT - 1, stop.equals(picked) ? 0xFFDFC792 : 0xFFF6ECD6);
            int labelWidth = controlsX - x - 7;
            String label = FreightGuiTheme.ellipsize(font, (i + 1) + ". " + coordinates(stop), labelWidth / 2);
            drawLabel(g, Component.literal(label), x + 4, top + 6, labelWidth / 2, color);
            controls.add(new Control(x, top, controlsX - x, STOP_ROW_HEIGHT,
                    () -> { picked = stop; editorMap.focusEditorStation(stop); }));
            int waypoint = waypoints.indexOf(stop);
            button(g, Component.literal("↑"), controlsX, top + 3, 14, 15, mx, my, waypoint > 0
                    ? () -> java.util.Collections.swap(waypoints, waypoint, waypoint - 1) : null);
            button(g, Component.literal("↓"), controlsX + 16, top + 3, 14, 15, mx, my, waypoint >= 0 && waypoint + 1 < waypoints.size()
                    ? () -> java.util.Collections.swap(waypoints, waypoint, waypoint + 1) : null);
            button(g, Component.literal("×"), controlsX + 32, top + 3, 14, 15, mx, my, () -> removeStop(stop));
            if (new Control(x, top, controlsX - x, STOP_ROW_HEIGHT, null).hit(mx, my))
                hoverHint = i == 0 || validLeg(distance) ? Component.literal(coordinates(stop))
                        : text("leg_out_of_range", Math.round(distance), menu.minLeg(), menu.maxLeg());
            if (i > 0) drawLabel(g, text("leg_distance", Math.round(distance)),
                    x + 4 + labelWidth / 2, top + 6, labelWidth / 2, color);
        }
        drawListScrollbar(g, x + rowWidth + 2, y + 108, STOP_ROWS * STOP_ROW_HEIGHT, stops.size(), STOP_ROWS);
        double total = length(stops);
        drawLabel(g, text("total_distance", Math.round(total)), x, y + 270, width,
                menu.maxTotal() > 0 && total > menu.maxTotal() ? INBOUND : INK);
        if (menu.maxTotal() > 0 && total > menu.maxTotal() && new Control(x, y + 268, width, 14, null).hit(mx, my))
            hoverHint = text("total_out_of_range", menu.maxTotal());
    }

    private void setRole(int role) {
        if (!draftStops().contains(picked) && draftStops().size() >= RouteOrderPath.MAX_STOPS
                && (role == 1 || role == 0 && start == null || role == 2 && end == null)) return;
        UUID id = viewportStations.getOrDefault(picked, stationIds.get(picked));
        if (id == null) return;
        removeStop(picked);
        stationIds.put(picked, id);
        switch (role) {
            case 0 -> start = picked;
            case 1 -> waypoints.add(picked);
            case 2 -> end = picked;
            default -> throw new IllegalArgumentException("Unknown stop role");
        }
    }

    private void removeStop(BlockPos stop) {
        if (stop.equals(start)) start = null;
        else if (stop.equals(end)) end = null;
        else waypoints.remove(stop);
    }

    private boolean canManageDraft() {
        if (draftRoute == null) return menu.canCreate();
        return menu.view().routes().stream().anyMatch(route -> route.id().equals(draftRoute.id()) && route.manageable());
    }

    private void showPermissions(boolean value) {
        permissions = value;
        pickingPlayers = false;
        editScroll = 0;
        playerSearch.visible = false;
        if (getFocused() == playerSearch) setFocused(null);
    }

    private List<PlayerEntry> permissionRows() {
        UUID owner = draftRoute == null ? minecraft.player.getUUID() : draftRoute.owner();
        if (pickingPlayers) {
            String query = playerSearch.getValue().strip().toLowerCase(Locale.ROOT);
            return onlinePlayers.stream().filter(player -> !player.id().equals(owner) && !editors.containsKey(player.id())
                    && player.name().toLowerCase(Locale.ROOT).contains(query)).toList();
        }
        var rows = new ArrayList<PlayerEntry>();
        var current = draftRoute == null ? null : menu.view().routes().stream().filter(route -> route.id().equals(draftRoute.id()))
                .findFirst().orElse(draftRoute);
        rows.add(draftRoute == null ? new PlayerEntry(owner, minecraft.player.getGameProfile().getName(), true)
                : current.profiles().getOrDefault(owner, draftRoute.profiles().get(owner)));
        editors.values().stream().map(entry -> current == null ? entry : current.profiles().getOrDefault(entry.id(), entry))
                .sorted(Comparator.comparing(PlayerEntry::name, String.CASE_INSENSITIVE_ORDER)).forEach(rows::add);
        return rows;
    }

    private void drawPermissions(GuiGraphics g, int x, int y, int mx, int my) {
        var rows = permissionRows();
        int width = formWidth();
        int rowWidth = width - 8;
        if (pickingPlayers) drawEditBoxBackground(g, x, y + 72, width, 20);
        int visible = pickingPlayers ? PICKER_ROWS : PERMISSION_ROWS;
        int offset = pickingPlayers ? 96 : 73;
        editScroll = Math.clamp(editScroll, 0, Math.max(0, rows.size() - visible));
        for (int i = editScroll; i < Math.min(editScroll + visible, rows.size()); i++) {
            var row = rows.get(i);
            int top = y + offset + (i - editScroll) * 21;
            g.fill(x, top, x + rowWidth, top + 20, checkedPlayers.contains(row.id()) ? 0xFFDFC792 : 0xFFF6ECD6);
            var connection = minecraft.getConnection();
            var info = connection == null ? null : connection.getPlayerInfo(row.id());
            PlayerFaceRenderer.draw(g, info == null ? OrderIntroductionPanel.playerSkin(row.id()) : info.getSkin(),
                    x + 3, top + 3, 14);
            String name = row.name().isBlank() ? text("unknown_player").getString() : row.name();
            drawLabel(g, Component.literal(name), x + 24, top + 6, rowWidth / 2 - 25, INK);
            boolean owner = !pickingPlayers && i == 0;
            drawLabel(g, text(owner ? "owner" : row.online() ? "online" : "offline"),
                    x + rowWidth / 2, top + 6, rowWidth / 2 - 27, OUTBOUND);
            if (pickingPlayers) {
                button(g, Component.literal(checkedPlayers.contains(row.id()) ? "✔" : "+"), x + rowWidth - 21, top + 2, 17, 16,
                        mx, my, () -> { if (!checkedPlayers.add(row.id())) checkedPlayers.remove(row.id()); });
            } else if (!owner && canManageDraft()) {
                button(g, Component.literal("×"), x + rowWidth - 21, top + 2, 17, 16, mx, my, () -> editors.remove(row.id()));
            }
        }
        if (rows.isEmpty()) drawLabel(g, text("no_online_players"), x, y + offset + 5, width, INK);
        drawListScrollbar(g, x + rowWidth + 2, y + offset, visible * 21, rows.size(), visible);
        if (pickingPlayers) {
            int half = width / 2;
            button(g, text("cancel"), x, y + 250, half - 2, 18, mx, my, () -> showPermissions(true));
            button(g, text("add_selected"), x + half + 2, y + 250, half - 2, 18, mx, my,
                    !checkedPlayers.isEmpty() && canManageDraft() ? this::addSelectedPlayers : null);
        } else {
            button(g, text("add_players"), x, y + 250, width, 18, mx, my,
                    canManageDraft() && editors.size() < RouteStationData.MAX_EDITORS ? this::openPlayerPicker : null);
        }
    }

    private void openPlayerPicker() {
        pickingPlayers = true;
        checkedPlayers.clear();
        onlinePlayers = List.of();
        playerSearch.setValue("");
        playerSearch.visible = true;
        editScroll = 0;
        requestAfter = 0;
    }

    private void addSelectedPlayers() {
        for (var row : onlinePlayers) {
            if (editors.size() >= RouteStationData.MAX_EDITORS) break;
            if (checkedPlayers.contains(row.id())) editors.put(row.id(), row);
        }
        showPermissions(true);
    }

    private void drawListScrollbar(GuiGraphics g, int x, int y, int height, int size, int visible) {
        if (size <= visible) return;
        int thumb = Math.max(9, height * visible / size);
        int top = y + editScroll * (height - thumb) / (size - visible);
        g.blitSprite(StationGuiSprites.PLAYER_SCROLLBAR_TRACK, x, y, 5, height);
        g.blitSprite(StationGuiSprites.PLAYER_SCROLLBAR_THUMB, x, top, 5, thumb);
        registerScrollbar(x, y, 6, height, thumb, editScroll, size - visible, value -> editScroll = value);
    }

    @Override protected void renderCustomTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!choosing && !choosingDelivery && platformOrder.isEmpty()) {
            if (RewardDisplay.renderTooltipIfHovered(graphics, font, mouseX, mouseY, rewardIcons)) return;
        }
        if (hoverHint != null) graphics.renderTooltip(font, hoverHint, mouseX, mouseY);
        if (editing && editorError != null) {
            int errorY = topPos + imageHeight - 13;
            var area = new Control(leftPos + FORM_MARGIN, errorY, formWidth(), 10, null);
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 340);
            drawLabel(graphics, editorError, leftPos + FORM_MARGIN, errorY, formWidth(), INBOUND);
            if (area.hit(mouseX, mouseY)) graphics.renderTooltip(font, font.split(editorError, 200), mouseX, mouseY);
            graphics.pose().popPose();
        }
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        double mx = toInterface(x), my = toInterface(y);
        if ((hasRewardDetails() || !choosing && !choosingDelivery && platformOrder.isEmpty()) && handleRewardDetailsClick(x, y, button)) return true;
        if (button == 0) {
            if (editing && mapTab.isMouseOver(mx, my)) {
                choosing = false;
                return super.mouseClicked(x, y, button);
            }
            if (handleScrollbarClick(x, y, button)) return true;
            for (int index = controls.size() - 1; index >= 0; index--) {
                var control = controls.get(index);
                if (control.hit(mx, my)) { control.click().run(); return true; }
            }
            if (choosing || choosingDelivery || !platformOrder.isEmpty()) {
                choosing = choosingDelivery = false;
                platformOrder = "";
                return true;
            }
            if (mapWidth > 0 && editing && editorMap.pressEditor(mx, my)) return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return button == 0 && editing && editorMap.isPressed() && editorMap.drag(toInterface(x), toInterface(y))
                || super.mouseDragged(x, y, button, dx, dy);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0 && editing && editorMap.isPressed()) {
            var stops = draftStops();
            picked = editorMap.releaseEditor(toInterface(x), toInterface(y), editorPoints(stops), stops, picked);
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        double mx = toInterface(x), my = toInterface(y);
        if (mapWidth > 0 && editing && editorMap.scroll(mx, my, vertical)) return true;
        if (menu.editorMode() && mx >= leftPos + 11 && mx < leftPos + imageWidth - 8
                && my >= topPos + (editing ? 72 : 38) && my < topPos + imageHeight - 16) {
            int size = !editing ? menu.view().routes().size() : permissions ? permissionRows().size() : draftStops().size();
            int visible = !editing ? LINE_ROWS : !permissions ? STOP_ROWS : pickingPlayers ? PICKER_ROWS : PERMISSION_ROWS;
            editScroll = Math.clamp(editScroll - (int) Math.signum(vertical), 0, Math.max(0, size - visible));
            return true;
        }
        if (!editing && choosing) {
            choiceScroll = Math.clamp(choiceScroll - (int) Math.signum(vertical), 0, Math.max(0, menu.view().routes().size() - 8));
            return true;
        }
        if (!platformOrder.isEmpty()) {
            platformScroll = Math.clamp(platformScroll - (int) Math.signum(vertical), 0,
                    Math.max(0, menu.generationPlatforms().length - 5));
            return true;
        }
        if (choosingDelivery) {
            deliveryScroll = Math.clamp(deliveryScroll - (int) Math.signum(vertical), 0, Math.max(0, deliveries().size() - 8));
            return true;
        }
        if (!menu.editorMode() && mx >= leftPos && mx < leftPos + imageWidth
                && my >= topPos + CARD_TOP && my < topPos + CARD_TOP + (ROWS - 1) * CARD_STEP + CARD_HEIGHT) {
            int column = mx < leftPos + imageWidth / 2 ? 0 : 1;
            int size = (column == 0 ? menu.view().outbound() : menu.view().inbound()).size();
            scroll[column] = Math.clamp(scroll[column] - (int) Math.signum(vertical), 0, Math.max(0, size - ROWS));
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }
}
