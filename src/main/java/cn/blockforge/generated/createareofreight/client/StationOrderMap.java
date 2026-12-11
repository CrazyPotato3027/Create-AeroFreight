// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.OrderDestinationColors;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.StationWorldData.FreightOrder;
import cn.blockforge.generated.createareofreight.application.order.RouteOrderPath;
import cn.blockforge.generated.createareofreight.client.ui.AdaptiveButtons;
import cn.blockforge.generated.createareofreight.infrastructure.network.AcceptedOrderMapPoints;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

final class StationOrderMap {
    private static final ResourceLocation MAP_GRID =
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "route_map/grid");
    private static final ResourceLocation BADGE_DIGITS =
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "textures/gui/route_map/badge_digits.png");
    private static final String TEXT = "screen.create_aerofreight.route_map.";
    private static final int FRAME = 0xFF81989B;
    private static final int DARK = 0xFF242B32;
    private static final int ROUTE = 0xFFFFDC83;
    private static final int ROUTE_FLOW = 0xFF75E689;
    private static final int ROUTE_FLOW_EDGE = 0xFF245439;
    private static final int ROUTE_STOP = 0xFFB8C1B5;
    private static final double ROUTE_FLOW_SPACING = 23.0;
    private static final double ROUTE_FLOW_SPEED = 26.0;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int BADGE_BORDER = 0xFF3A2F23;
    private static final int BADGE_FILL = 0xFFFFE7AE;
    private static final int BADGE_HIGHLIGHT = 0xFFFFF3CC;
    private static final int BADGE_SHADE = 0xFFDAB677;
    private static final int DIGIT_WIDTH = 5;
    private static final int DIGIT_HEIGHT = 7;
    private static final int DIGIT_STEP = DIGIT_WIDTH + 1;
    private static final int PIN_LEFT = -4;
    private static final int PIN_TOP = -8;
    private static final int PIN_RIGHT = 5;
    private static final int PIN_BOTTOM = 1;
    private static final int BADGE_LEFT = PIN_RIGHT + 1;
    private static final int BADGE_TOP = PIN_TOP - 3;
    private static final int BADGE_BOTTOM = BADGE_TOP + 12;
    private static final int SIGN_START = 0xFF6AAA73;
    private static final int SIGN_END = 0xFFCE675D;
    private static final int SIGN_STOP = 0xFFABC0C8;
    private static final int SIGN_INK = 0xFF282520;
    private static final int LANE_OFFSET = -4;
    private static final int LANE_BORDER = 0xFF382C25;
    private static final int DIM_LANE_BORDER = 0x38251B17;
    private static final int DIM_OUTBOUND_LANE = 0x70254B33;
    private static final int DIM_RETURN_LANE = 0x7060332F;
    private static final double LINE_HIT_RADIUS_SQUARED = 16.0;
    // Outline, highlight, destination color, and dark center. The tip sits at the route point.
    private static final String[] ORDER_PIN = {
            "..OOOOO..",
            ".OLLLBBO.",
            "OLBBDBBBO",
            "OLBDDDBBO",
            "OBBBDBBBO",
            ".OBBBBBO.",
            "..OBBBO..",
            "...OBO...",
            "....O...."
    };
    private static final double MIN_ZOOM = 1.0 / 1_048_576;
    private static final double MAX_ZOOM = 4;
    private static final double WORLD_LIMIT = 30_000_000;
    private static final long ANIMATION_MS = 200;
    private static final int GROUP_ROWS = 5;
    private static final int GROUP_ROW_HEIGHT = 15;
    private static final int ACCEPTED_DOT_RADIUS = 4;
    private static final int ACCEPTED_DOT_HIT_RADIUS = 5;
    private static final int ACCEPTED_RED = 0xFFDB4745;
    private static final int[] ACCEPTED_DOT_HALF_WIDTHS = {1, 2, 3, 4, 4, 4, 3, 2, 1};
    private static final int[] SPREAD_X = {1, -1, 0, 0, 1, -1, 1, -1};
    private static final int[] SPREAD_Y = {0, 0, 1, -1, 1, -1, -1, 1};

    private final boolean editableAcceptedOrders;
    private final Map<BlockPos, List<FreightOrder>> destinations = new LinkedHashMap<>();
    private final Map<BlockPos, List<String>> acceptedDestinations = new LinkedHashMap<>();
    private final LinkedHashSet<BlockPos> route = new LinkedHashSet<>();
    private Consumer<List<BlockPos>> saveRoute;
    private Map<BlockPos, Integer> colors = Map.of();
    private List<FreightOrder> snapshot = List.of();
    private List<AcceptedOrderMapPoints> acceptedSnapshot = List.of();
    private BlockPos station = BlockPos.ZERO;
    private BlockPos selectedMarker;
    private boolean originSelected;
    private BlockPos group;
    private boolean acceptedGroup;
    private String selectedOrder = "";
    private String selectedAcceptedOrder = "";
    private int groupScroll;
    private int x;
    private int y;
    private int width;
    private int height;
    private boolean fitted;
    private int frameInset = 1;
    private double centerX;
    private double centerZ;
    private double zoom = 1;
    private RouteMapProjection projection = RouteMapProjection.FLAT;
    private long animationStart;
    private boolean pressed;
    private boolean dragging;
    private boolean pressedMap;
    private double downX;
    private double downY;
    private double lastX;
    private double lastY;
    private RouteMapClient.Line dedicatedLine;
    private boolean showDedicatedOrdinals = true;
    private List<RouteMapClient.Line> renderedDedicatedLines = List.of();
    private DedicatedStop selectedDedicated;
    private BlockPos selectedEditorSign;
    private long dedicatedAnimationStart;
    private static final int PUBLIC_ROUTE_TOGGLE_WIDTH = 29;

    private record DedicatedStop(UUID line, BlockPos position) {}
    private record LineHover(RouteMapClient.Line line, double distance, boolean highlighted) {}

    void setDedicatedLine(RouteMapClient.Line line) { dedicatedLine = line; }
    void hideDedicatedOrdinals() { showDedicatedOrdinals = false; }

    StationOrderMap() {
        this(false);
    }

    StationOrderMap(boolean editableAcceptedOrders) {
        this.editableAcceptedOrders = editableAcceptedOrders;
    }

    void setOrders(List<FreightOrder> orders) {
        if (snapshot.equals(orders)) return;
        snapshot = List.copyOf(orders);
        destinations.clear();
        for (FreightOrder order : snapshot) {
            destinations.computeIfAbsent(order.destination(), position -> new ArrayList<>()).add(order);
        }
        colors = OrderDestinationColors.forDestinations(destinations.keySet());
        if (group != null && !acceptedGroup && groupOrders().size() < 2) closeGroup();
        else groupScroll = Math.min(groupScroll, Math.max(0, groupOrderCount() - GROUP_ROWS));
    }

    void setRoute(List<BlockPos> stops, Consumer<List<BlockPos>> saveRoute) {
        route.clear();
        route.addAll(stops);
        this.saveRoute = saveRoute;
    }

    void setAcceptedOrders(List<AcceptedOrderMapPoints> orders) {
        if (acceptedSnapshot.equals(orders)) return;
        acceptedSnapshot = List.copyOf(orders);
        acceptedDestinations.clear();
        for (var order : acceptedSnapshot) {
            acceptedDestinations.computeIfAbsent(order.destination(), position -> new ArrayList<>()).add(order.id());
        }
        if (acceptedGroup) {
            if (acceptedGroupOrders().isEmpty()) closeGroup();
            else {
                groupScroll = Math.min(groupScroll, Math.max(0, groupOrderCount() - GROUP_ROWS));
                if (!acceptedGroupOrders().contains(selectedAcceptedOrder)) {
                    selectedAcceptedOrder = acceptedGroupOrders().getFirst();
                }
            }
        }
    }

    void setBounds(int x, int y, int width, int height, BlockPos station) {
        if (this.x != x || this.y != y || this.width != width || this.height != height) cancelGesture();
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        setOrigin(station);
        if (width > 0 && !fitted) {
            fitInitialView();
            fitted = true;
        }
    }

    void setOrigin(BlockPos position) {
        station = position;
    }

    void setSelection(String orderId, boolean reveal) {
        BlockPos destination = orderDestination(orderId);
        if (selectedOrder.equals(orderId) && !reveal && originSelected) return;
        if (reveal || !selectedOrder.equals(orderId)) {
            var shipment = dedicatedShipment(orderId);
            selectDedicated(shipment == null ? null : new DedicatedStop(shipment.routeId(), shipment.stops().getLast()));
        }
        selectedOrder = orderId;
        if (editableAcceptedOrders && acceptedGroup) {
            if (group.equals(destination)) selectedAcceptedOrder = orderId;
            else closeGroup();
        }
        focus(destination, reveal);
        if (reveal && fitted && width > 0 && destination != null) {
            Viewport view = viewport();
            Point marker = point(view, destination);
            if (!view.contains(marker.x(), marker.y(), 12)) {
                centerX = destination.getX() + .5;
                centerZ = destination.getZ() + .5;
            }
        }
    }

    private void selectDedicated(DedicatedStop stop) {
        if (Objects.equals(selectedDedicated, stop)) return;
        selectedDedicated = stop;
        dedicatedAnimationStart = Util.getMillis();
    }

    private BlockPos orderDestination(String orderId) {
        if (editableAcceptedOrders) {
            for (AcceptedOrderMapPoints order : acceptedSnapshot) {
                if (order.id().equals(orderId)) return order.destination();
            }
        }
        for (FreightOrder order : snapshot) {
            if (order.id().equals(orderId)) return order.destination();
        }
        return null;
    }

    private void focus(BlockPos marker, boolean animate) {
        if (!originSelected && java.util.Objects.equals(selectedMarker, marker)) return;
        originSelected = false;
        selectedMarker = marker;
        animationStart = animate ? Util.getMillis() : 0;
    }

    private void fitInitialView() {
        BlockPos other = route.isEmpty() ? orderDestination(selectedOrder) : route.getFirst();
        if (other == null && dedicatedLine != null && !dedicatedLine.stops().isEmpty()) {
            fitRoute(dedicatedLine.stops());
            return;
        }
        if (other == null) other = acceptedDestinations.keySet().stream().findFirst().orElse(station);
        centerX = (station.getX() + (double) other.getX()) * .5 + .5;
        centerZ = (station.getZ() + (double) other.getZ()) * .5 + .5;
        zoom = Math.clamp(Math.min((width - 44) / Math.max(48.0, Math.abs(other.getX() - (double) station.getX())),
                (height - 64) / Math.max(48.0, Math.abs(other.getZ() - (double) station.getZ()))), MIN_ZOOM, 1.0);
    }

    void fitRoute(List<BlockPos> stops) {
        if (width <= 0 || stops.isEmpty()) return;
        int minX = stops.stream().mapToInt(BlockPos::getX).min().orElse(0), maxX = stops.stream().mapToInt(BlockPos::getX).max().orElse(0);
        int minZ = stops.stream().mapToInt(BlockPos::getZ).min().orElse(0), maxZ = stops.stream().mapToInt(BlockPos::getZ).max().orElse(0);
        centerX = (minX + (double) maxX) * .5 + .5;
        centerZ = (minZ + (double) maxZ) * .5 + .5;
        zoom = Math.clamp(Math.min((width - 44) / Math.max(48.0, maxX - (double) minX),
                (height - 64) / Math.max(48.0, maxZ - (double) minZ)), MIN_ZOOM, 1.0);
    }

    void focusEditorStation(BlockPos station) {
        centerX = station.getX() + .5;
        centerZ = station.getZ() + .5;
    }

    void renderEditor(GuiGraphics graphics, Font font, Minecraft minecraft, int mouseX, int mouseY,
                      float interfaceScale, float partialTick, FreightGuiTheme theme, List<BlockPos> candidates,
                      RouteMapClient.Line line, BlockPos start, BlockPos end, BlockPos selected, int minLeg, int maxLeg) {
        if (!Objects.equals(selectedEditorSign, selected)) {
            selectedEditorSign = selected;
            dedicatedAnimationStart = Util.getMillis();
        }
        var draft = line.stops();
        frameInset = theme.paper ? 5 : 1;
        theme.panel(graphics, FreightGuiTheme.ROUTE_BACKGROUND, x, y, width, height, 0xFF1D282D, FRAME);
        theme.draw(graphics, font, Component.translatable(TEXT + "title"), x + 9, y + 10, 0xFFF6E2B7, false);
        Viewport view = viewport();
        double lineDistance;
        graphics.flush();
        graphics.enableScissor((int) Math.floor(view.left() * interfaceScale), (int) Math.floor(view.top() * interfaceScale),
                (int) Math.ceil(view.right() * interfaceScale), (int) Math.ceil(view.bottom() * interfaceScale));
        try {
            graphics.blitSprite(MAP_GRID, view.left(), view.top(), view.width(), view.height());
            projection = ClientMapIntegrations.renderTerrain(graphics, minecraft, view, interfaceScale, partialTick);
            view = viewport();
            lineDistance = drawDedicatedLanes(graphics, view, line, true, null, mouseX, mouseY, (from, to) -> {
                double distance = Math.hypot(from.getX() - (double) to.getX(), from.getZ() - (double) to.getZ());
                return distance >= minLeg && distance <= maxLeg;
            });
            for (BlockPos candidate : candidates) {
                Point marker = point(view, candidate);
                if (view.contains(marker.x(), marker.y(), 0) && !draft.contains(candidate))
                    drawSign(graphics, view, marker, 0xFF848473, 0, candidate.equals(selected), false);
            }
            for (int i = 0; i < draft.size(); i++) {
                BlockPos stop = draft.get(i);
                Point marker = point(view, stop);
                if (!view.contains(marker.x(), marker.y(), 0)) continue;
                int color = stop.equals(start) ? SIGN_START : stop.equals(end) ? SIGN_END : SIGN_STOP;
                drawSign(graphics, view, marker, color, i + 1, stop.equals(selected), false);
            }
            graphics.flush();
        } finally {
            graphics.disableScissor();
        }
        var matches = editorStationsAt(mouseX, mouseY, candidates, draft);
        if (!matches.isEmpty()) {
            BlockPos hovered = selected != null && matches.contains(selected) ? selected : matches.getFirst();
            graphics.renderTooltip(font, Component.literal(hovered.toShortString()), mouseX, mouseY);
        }
        else if (!line.name().isBlank() && lineDistance <= LINE_HIT_RADIUS_SQUARED && !dragging
                && view.contains(mouseX, mouseY, 0)) drawLineCard(graphics, font, minecraft, theme, view, line, mouseX, mouseY);
    }

    boolean pressEditor(double mouseX, double mouseY) {
        if (!viewport().contains(mouseX, mouseY, 0)) return false;
        pressed = pressedMap = true;
        dragging = false;
        downX = lastX = mouseX;
        downY = lastY = mouseY;
        return true;
    }

    BlockPos releaseEditor(double mouseX, double mouseY, List<BlockPos> candidates, List<BlockPos> draft, BlockPos selected) {
        boolean click = pressed && !dragging && Math.hypot(mouseX - downX, mouseY - downY) < 3;
        cancelGesture();
        if (!click) return selected;
        var matches = editorStationsAt(mouseX, mouseY, candidates, draft);
        int index = selected == null ? -1 : matches.indexOf(selected);
        return matches.isEmpty() ? null : matches.get((index + 1) % matches.size());
    }

    private List<BlockPos> editorStationsAt(double mouseX, double mouseY, List<BlockPos> candidates, List<BlockPos> draft) {
        Viewport view = viewport();
        if (!view.contains(mouseX, mouseY, 0)) return List.of();
        return candidates.stream().filter(candidate ->
                signHit(view, point(view, candidate), draft.indexOf(candidate) + 1, mouseX, mouseY)).toList();
    }

    void render(GuiGraphics graphics, Font font, Minecraft minecraft,
                int mouseX, int mouseY, float interfaceScale, float partialTick, FreightGuiTheme theme) {
        frameInset = theme.paper ? 5 : 1;
        theme.panel(graphics, FreightGuiTheme.ROUTE_BACKGROUND, x, y, width, height, 0xFF1D282D, FRAME);
        Component title = Component.translatable(TEXT + "title");
        int titleX = x + 9;
        int titleY = y + 10;
        theme.draw(graphics, font, title, titleX, titleY, 0xFFF6E2B7, false);
        int hintX = titleX + font.width(title) + 5;
        int hintWidth = x + width - PUBLIC_ROUTE_TOGGLE_WIDTH - 11 - hintX;
        if (saveRoute != null && hintWidth > 0) {
            AdaptiveButtons.renderFieldLabel(graphics, font, Component.translatable(TEXT + "unlink_hint"),
                    hintX, titleY, hintWidth, font.lineHeight, theme.color(0xFFB9C7C8));
        }
        int toggleX = x + width - PUBLIC_ROUTE_TOGGLE_WIDTH - 6;
        graphics.blitSprite(FreightGuiTheme.button(FreightGuiTheme.Surface.PLAYER, true, overPublicToggle(mouseX, mouseY)),
                toggleX, y + 5, PUBLIC_ROUTE_TOGGLE_WIDTH, 17);
        theme.draw(graphics, font, Component.translatable(TEXT + (ClientRouteStore.showOtherRoutes() ? "public_on" : "public_off")),
                toggleX + 4, y + 10, 0xFFB9C7C8, false);
        Viewport view = viewport();
        LineHover hoveredLine = null;
        graphics.flush();
        graphics.enableScissor((int) Math.floor(view.left() * interfaceScale), (int) Math.floor(view.top() * interfaceScale),
                (int) Math.ceil(view.right() * interfaceScale), (int) Math.ceil(view.bottom() * interfaceScale));
        try {
            graphics.blitSprite(MAP_GRID, view.left(), view.top(), view.width(), view.height());
            projection = ClientMapIntegrations.renderTerrain(graphics, minecraft, view, interfaceScale, partialTick);
            view = viewport();
            Point origin = point(view, station);
            var lines = new ArrayList<RouteMapClient.Line>();
            var mapView = RouteMapClient.visible(minecraft, view);
            for (var line : mapView.lines()) {
                if (dedicatedLine == null || !dedicatedLine.id().equals(line.id())) lines.add(line);
            }
            if (dedicatedLine != null) lines.add(dedicatedLine);
            renderedDedicatedLines = lines;
            Point avatar = originAvatar(view, origin);
            Map<BlockPos, Point> points = mapPoints(view, avatar);
            var shipment = dedicatedShipment(selectedOrder);
            lines.sort(java.util.Comparator.comparing(line -> line == dedicatedLine
                    || selectedDedicated != null && line.id().equals(selectedDedicated.line())
                    || shipment != null && line.id().equals(shipment.routeId())));
            boolean liveShipment = false;
            for (var line : lines) {
                boolean highlighted = line == dedicatedLine || selectedDedicated != null && line.id().equals(selectedDedicated.line());
                boolean coversShipment = shipment != null && containsShipment(line, shipment);
                liveShipment |= coversShipment;
                double distance = drawDedicatedLanes(graphics, view, line, highlighted,
                        coversShipment ? shipment : null, mouseX, mouseY, (from, to) -> true);
                if (distance <= LINE_HIT_RADIUS_SQUARED && (hoveredLine == null || distance < hoveredLine.distance()
                        || distance == hoveredLine.distance() && highlighted && !hoveredLine.highlighted())) {
                    hoveredLine = new LineHover(line, distance, highlighted);
                }
            }
            if (shipment != null && !liveShipment) drawFrozenShipment(graphics, view, shipment);
            if (saveRoute != null) drawRoute(graphics, view, origin, points, interfaceScale);
            if (!mapView.publicStations().isEmpty()) {
                var signedStops = new java.util.HashSet<BlockPos>();
                for (var line : lines) signedStops.addAll(line.stops());
                for (BlockPos publicStation : mapView.publicStations()) {
                    if (signedStops.contains(publicStation) || publicStation.equals(station)) continue;
                    Point marker = point(view, publicStation);
                    if (view.contains(marker.x(), marker.y(), -8)) drawSign(graphics, view, marker, SIGN_STOP,
                            0, false, signHit(view, marker, 0, mouseX, mouseY));
                }
            }
            for (var line : lines) drawDedicatedSigns(graphics, view, line, mouseX, mouseY, false);
            if (shipment != null && !liveShipment) drawFrozenDestination(graphics, view, shipment);
            for (var line : lines) drawDedicatedSigns(graphics, view, line, mouseX, mouseY, true);
            for (var entry : points.entrySet()) {
                if (!entry.getKey().equals(selectedMarker)) drawMapPoint(graphics, entry.getKey(), entry.getValue(), false);
            }
            if (selectedMarker != null && points.containsKey(selectedMarker)) {
                drawMapPoint(graphics, selectedMarker, points.get(selectedMarker), true);
            }
            if (minecraft.player != null && view.contains(avatar.x(), avatar.y(), -12)) {
                drawStation(graphics, minecraft.player.getSkin(), avatar);
            }
            if (!editableAcceptedOrders) {
                for (var entry : acceptedPoints(view, avatar, points).entrySet()) {
                    drawAcceptedDot(graphics, entry.getValue(), acceptedGroup && entry.getKey().equals(group));
                }
            }
            graphics.flush();
        } finally {
            graphics.disableScissor();
        }
        drawGroup(graphics, font, mouseX, mouseY, theme);
        if (overPublicToggle(mouseX, mouseY)) graphics.renderTooltip(font,
                Component.translatable(TEXT + "show_other_routes"), mouseX, mouseY);
        else if (hoveredLine != null && !dragging && !inGroup(mouseX, mouseY) && view.contains(mouseX, mouseY, 0)) {
            drawLineCard(graphics, font, minecraft, theme, view, hoveredLine.line(), mouseX, mouseY);
        }
    }

    private static void drawLineCard(GuiGraphics graphics, Font font, Minecraft minecraft, FreightGuiTheme theme,
                                     Viewport view, RouteMapClient.Line line, int mouseX, int mouseY) {
        int widthLimit = Math.min(180, view.width() - 6);
        if (widthLimit < 34 || view.height() < 42) return;
        var connection = minecraft.getConnection();
        var playerInfo = connection == null ? null : connection.getPlayerInfo(line.owner());
        String owner = playerInfo == null ? line.ownerName() : playerInfo.getProfile().getName();
        if (owner.isBlank()) {
            owner = Component.translatable("screen.create_aerofreight.route_station.unknown_player").getString();
        }
        PlayerSkin skin;
        if (minecraft.player != null && minecraft.player.getUUID().equals(line.owner())) {
            skin = minecraft.player.getSkin();
        } else {
            skin = playerInfo != null ? playerInfo.getSkin() : OrderIntroductionPanel.playerSkin(line.owner());
        }
        int width = Math.min(widthLimit, Math.max(font.width(line.name()) + 14, font.width(owner) + 32));
        int height = 36;
        int left = Math.clamp(mouseX + 9, view.left() + 3, view.right() - width - 3);
        int top = mouseY + 10;
        if (top + height > view.bottom() - 3) top = mouseY - height - 8;
        top = Math.clamp(top, view.top() + 3, view.bottom() - height - 3);
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(0, 0, 350);
        theme.panel(graphics, FreightGuiTheme.PANEL, left, top, width, height, 0xFFF8EED6, 0xFF6A5033);
        graphics.drawString(font, FreightGuiTheme.ellipsize(font, line.name(), width - 14), left + 7, top + 5, 0xFF35261B, false);
        PlayerFaceRenderer.draw(graphics, skin, left + 7, top + 17, 14);
        graphics.drawString(font, FreightGuiTheme.ellipsize(font, owner, width - 32), left + 25, top + 20, 0xFF534334, false);
        pose.popPose();
    }

    private boolean overPublicToggle(double mouseX, double mouseY) {
        return mouseX >= x + width - PUBLIC_ROUTE_TOGGLE_WIDTH - 6 && mouseX < x + width - 6
                && mouseY >= y + 5 && mouseY < y + 22;
    }

    private static double drawDedicatedLanes(GuiGraphics graphics, Viewport view, RouteMapClient.Line line,
            boolean highlighted, RouteOrderPath shipment, int mouseX, int mouseY, BiPredicate<BlockPos, BlockPos> valid) {
        List<BlockPos> stops = line.stops();
        double spacing = dedicatedSpacing(view);
        double phase = dedicatedPhase(spacing);
        double travelled = 0;
        double hoverDistance = Double.POSITIVE_INFINITY;
        for (int i = 1; i < stops.size(); i++) {
            BlockPos previous = stops.get(i - 1), next = stops.get(i);
            Point from = point(view, previous), to = point(view, next);
            double length = Math.hypot((double) to.x() - from.x(), (double) to.y() - from.y());
            if (valid.test(previous, next)) {
                boolean activeOutbound = shipment != null && shipment.outbound() && containsLeg(shipment, previous, next);
                boolean activeReturn = shipment != null && !shipment.outbound() && containsLeg(shipment, next, previous);
                drawDedicatedSegment(graphics, view, from, to, length, LANE_OFFSET, laneColor(true, highlighted, activeOutbound),
                        phase - travelled, spacing);
                drawDedicatedSegment(graphics, view, to, from, length, LANE_OFFSET, laneColor(false, highlighted, activeReturn),
                        phase + travelled + length, spacing);
                hoverDistance = Math.min(hoverDistance, Math.min(laneDistance(from, to, length, LANE_OFFSET, mouseX, mouseY),
                        laneDistance(to, from, length, LANE_OFFSET, mouseX, mouseY)));
            } else {
                drawDedicatedSegment(graphics, view, from, to, length, -1, 0xFFE77567, 0, 0);
                hoverDistance = Math.min(hoverDistance, laneDistance(from, to, length, -1, mouseX, mouseY));
            }
            travelled += length;
        }
        return hoverDistance;
    }

    private void drawDedicatedSigns(GuiGraphics graphics, Viewport view, RouteMapClient.Line line, int mouseX, int mouseY,
            boolean selectedOnly) {
        var stops = line.stops();
        for (int i = 0; i < stops.size(); i++) {
            BlockPos stop = stops.get(i);
            boolean selected = selectedDedicated != null && selectedDedicated.line().equals(line.id())
                    && selectedDedicated.position().equals(stop);
            if (selected != selectedOnly) continue;
            Point pos = point(view, stop);
            if (!view.contains(pos.x(), pos.y(), -8)) continue;
            int color = i == 0 ? SIGN_START : i + 1 == stops.size() ? SIGN_END : SIGN_STOP;
            int ordinal = showDedicatedOrdinals ? i + 1 : 0;
            drawSign(graphics, view, pos, color, ordinal, selected, signHit(view, pos, ordinal, mouseX, mouseY));
        }
    }

    private void drawSign(GuiGraphics graphics, Viewport view, Point pos, int color, int ordinal,
                          boolean selected, boolean hovered) {
        startMarker(graphics, pos, selected, dedicatedAnimationStart);
        if (selected || hovered) {
            graphics.fill(-6, -9, 6, 0, 0xFFF6F0E3);
            graphics.fill(-2, -1, 2, 6, 0xFFF6F0E3);
        }
        graphics.fill(-1, -2, 1, 5, SIGN_INK);
        graphics.fill(-5, -8, 5, -1, BADGE_BORDER);
        graphics.fill(-4, -7, 4, -2, color);
        graphics.fill(-4, -7, 4, -6, FastColor.ARGB32.lerp(.19F, color, WHITE));
        graphics.fill(-3, -6, 0, -5, SIGN_INK);
        graphics.fill(1, -6, 3, -5, SIGN_INK);
        graphics.fill(-3, -4, -1, -3, SIGN_INK);
        graphics.fill(0, -4, 2, -3, SIGN_INK);
        if (ordinal > 0) {
            int width = digitsBadgeWidth(ordinal);
            drawBadge(graphics, ordinal, width, signBadgeLeft(view, pos, width));
        }
        graphics.pose().popPose();
    }

    private static int signBadgeLeft(Viewport view, Point pos, int width) {
        return pos.x() + 6 + width <= view.right() ? 6 : -6 - width;
    }

    private static boolean signHit(Viewport view, Point pos, int ordinal, double mouseX, double mouseY) {
        double x = mouseX - pos.x(), y = mouseY - pos.y();
        if (x >= -6 && x < 6 && y >= -9 && y < 0 || x >= -2 && x < 2 && y >= 0 && y < 6) return true;
        if (ordinal <= 0) return false;
        int width = digitsBadgeWidth(ordinal);
        int badgeLeft = signBadgeLeft(view, pos, width);
        return x >= badgeLeft && x < badgeLeft + width && y >= BADGE_TOP && y < BADGE_BOTTOM;
    }

    private RouteOrderPath dedicatedShipment(String orderId) {
        if (orderId.isEmpty()) return null;
        for (var order : snapshot) if (order.id().equals(orderId)) return order.routePath();
        for (var order : acceptedSnapshot) if (order.id().equals(orderId)) return order.routePath();
        return null;
    }

    private static boolean containsShipment(RouteMapClient.Line line, RouteOrderPath route) {
        if (!line.id().equals(route.routeId())) return false;
        int index = line.stops().indexOf(route.stops().getFirst());
        for (BlockPos stop : route.stops()) {
            if (index < 0 || index >= line.stops().size() || !stop.equals(line.stops().get(index))) return false;
            index += route.outbound() ? 1 : -1;
        }
        return true;
    }

    private static boolean containsLeg(RouteOrderPath route, BlockPos from, BlockPos to) {
        int index = route.stops().indexOf(from);
        return index >= 0 && index + 1 < route.stops().size() && route.stops().get(index + 1).equals(to);
    }

    private static void drawFrozenShipment(GuiGraphics graphics, Viewport view, RouteOrderPath route) {
        double spacing = dedicatedSpacing(view);
        double phase = dedicatedPhase(spacing);
        double travelled = 0;
        for (int i = 1; i < route.stops().size(); i++) {
            Point from = point(view, route.stops().get(i - 1)), to = point(view, route.stops().get(i));
            double length = Math.hypot((double) to.x() - from.x(), (double) to.y() - from.y());
            drawDedicatedSegment(graphics, view, from, to, length, LANE_OFFSET,
                    laneColor(route.outbound(), true, true), phase - travelled, spacing);
            travelled += length;
        }
    }

    private void drawFrozenDestination(GuiGraphics graphics, Viewport view, RouteOrderPath route) {
        Point target = point(view, route.stops().getLast());
        int markerColor = switch (route.destinationRole()) {
            case START -> SIGN_START;
            case END -> SIGN_END;
            case INTERMEDIATE -> SIGN_STOP;
        };
        if (view.contains(target.x(), target.y(), -8))
            drawSign(graphics, view, target, markerColor, 0, true, false);
    }

    private static int laneColor(boolean outbound, boolean highlighted, boolean active) {
        if (outbound) return active ? 0xFF62C784 : highlighted ? 0xFF4B9D67 : DIM_OUTBOUND_LANE;
        return active ? 0xFFE77567 : highlighted ? 0xFFBF5C51 : DIM_RETURN_LANE;
    }

    private static double dedicatedSpacing(Viewport view) {
        return Math.clamp(24.0 / Math.sqrt(view.zoom() * 4), 24.0, 56.0);
    }

    private static double dedicatedPhase(double spacing) {
        return (Util.getMillis() * .025) % spacing;
    }

    private static double laneDistance(Point from, Point to, double length, int offset, double mouseX, double mouseY) {
        if (length < 1) return Double.POSITIVE_INFINITY;
        double ux = (to.x() - (double) from.x()) / length, uy = (to.y() - (double) from.y()) / length;
        double x = mouseX - from.x(), y = mouseY - from.y();
        double along = Math.clamp(x * ux + y * uy, 0, length);
        double dx = x - along * ux + (offset + 1) * uy, dy = y - along * uy - (offset + 1) * ux;
        return dx * dx + dy * dy;
    }

    private static void drawDedicatedSegment(GuiGraphics graphics, Viewport view, Point from, Point to,
                                             double length, int offset, int color, double phase, double spacing) {
        double dx = to.x() - (double) from.x(), dy = to.y() - (double) from.y();
        if (length < 1) return;
        var u = visibleRange(from.x(), dx / length, view.left() - 6, view.right() + 6);
        var v = visibleRange(from.y(), dy / length, view.top() - 6, view.bottom() + 6);
        double start = Math.max(0, Math.max(u.start(), v.start()));
        double end = Math.min(length, Math.min(u.end(), v.end()));
        if (end <= start) return;
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(from.x(), from.y(), 0);
        pose.mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        int left = (int) Math.floor(start), right = (int) Math.ceil(end);
        int border = color >>> 24 == 0xFF ? LANE_BORDER : DIM_LANE_BORDER;
        graphics.fill(left, offset - 1, right, offset + 3, border);
        if (spacing > 0 && length >= 16) {
            double first = phase + Math.ceil((Math.max(3, start - 4) - phase) / spacing) * spacing;
            double last = Math.min(length - 3, end + 4);
            // Paint the chevron border before filling the center so the same-color arrow joins the lane.
            for (double at = first; at <= last; at += spacing) drawChevron(graphics, (int) at, offset, border, true);
            graphics.fill(left, offset, right, offset + 2, color);
            for (double at = first; at <= last; at += spacing) drawChevron(graphics, (int) at, offset, color, false);
        } else {
            graphics.fill(left, offset, right, offset + 2, color);
        }
        pose.popPose();
    }

    private static void drawChevron(GuiGraphics graphics, int x, int offset, int color, boolean border) {
        int radius = border ? 1 : 0;
        for (int row = 0; row < 6; row++) {
            int step = row < 3 ? row : 5 - row;
            int y = offset - 2 + row;
            graphics.fill(x + step - radius, y - radius, x + step + 2 + radius, y + 1 + radius, color);
        }
    }

    private void drawRoute(GuiGraphics graphics, Viewport view, Point origin, Map<BlockPos, Point> points,
                           float interfaceScale) {
        Point previous = origin;
        double spacing = ROUTE_FLOW_SPACING / interfaceScale;
        double phase = Util.getMillis() / 1000.0 * ROUTE_FLOW_SPEED / interfaceScale % spacing;
        for (BlockPos destination : route) {
            Point next = points.get(destination);
            double length = Math.hypot(next.x() - previous.x(), next.y() - previous.y());
            if (length > 0) drawSegment(graphics, view, previous, next, length, phase, spacing);
            phase = ((phase - length) % spacing + spacing) % spacing;
            previous = next;
        }
    }

    private static void drawSegment(GuiGraphics graphics, Viewport view, Point from, Point to, double length,
                                    double phase, double spacing) {
        int dx = to.x() - from.x();
        int dy = to.y() - from.y();
        var xRange = visibleRange(from.x(), dx / length, view.left() - 8, view.right() + 8);
        var yRange = visibleRange(from.y(), dy / length, view.top() - 8, view.bottom() + 8);
        double start = Math.max(0, Math.max(xRange.start(), yRange.start()));
        double end = Math.min(length, Math.min(xRange.end(), yRange.end()));
        if (start >= end) return;

        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(from.x(), from.y(), 0);
        pose.mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        graphics.fill((int) Math.floor(start), -1, (int) Math.ceil(end), 2, DARK);
        graphics.fill((int) Math.floor(start), 0, (int) Math.ceil(end), 1, ROUTE);
        double first = phase + Math.max(0, Math.ceil((start - phase) / spacing)) * spacing;
        for (double offset = first; offset < end; offset += spacing) {
            pose.pushPose();
            pose.translate(offset, 0, 0);
            drawChevron(graphics, -3);
            drawChevron(graphics, 1);
            pose.popPose();
        }
        pose.popPose();
    }

    private static SegmentRange visibleRange(int origin, double direction, int minimum, int maximum) {
        if (direction == 0) {
            return origin >= minimum && origin <= maximum
                    ? new SegmentRange(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY) : new SegmentRange(1, 0);
        }
        double a = (minimum - origin) / direction;
        double b = (maximum - origin) / direction;
        return new SegmentRange(Math.min(a, b), Math.max(a, b));
    }

    private static void drawChevron(GuiGraphics graphics, int x) {
        for (int row = -3; row <= 3; row++) {
            int edge = x + 3 - Math.abs(row);
            graphics.fill(edge - 1, row, edge + 2, row + 1, ROUTE_FLOW_EDGE);
            graphics.fill(edge, row, edge + 1, row + 1, ROUTE_FLOW);
        }
    }

    private record SegmentRange(double start, double end) {}

    private void drawMapPoint(GuiGraphics graphics, BlockPos destination, Point point, boolean selected) {
        if (editableAcceptedOrders && acceptedDestinations.containsKey(destination)) {
            if (acceptedDotBounds(point).overlaps(viewport().bounds())) {
                startMarker(graphics, point, selected);
                drawAcceptedDot(graphics, new Point(0, 0), selected);
                graphics.pose().popPose();
            }
            return;
        }
        if (destinations.containsKey(destination)) {
            drawMarker(graphics, destination, point, selected);
            return;
        }
        if (!savedStopBounds(point).overlaps(viewport().bounds())) return;
        for (int row = -3; row <= 3; row++) {
            int span = 3 - Math.abs(row);
            graphics.fill(point.x() - span, point.y() + row, point.x() + span + 1, point.y() + row + 1,
                    selected ? WHITE : DARK);
            if (span > 0) graphics.fill(point.x() - span + 1, point.y() + row,
                    point.x() + span, point.y() + row + 1, ROUTE_STOP);
        }
    }

    private void drawMarker(GuiGraphics graphics, BlockPos destination, Point point, boolean selected) {
        int count = destinations.get(destination).size();
        int badgeWidth = badgeWidth(count);
        if (!markerBounds(point, badgeWidth).overlaps(viewport().bounds())) return;
        startMarker(graphics, point, selected);
        int fill = colors.get(destination);
        drawPin(graphics, selected ? WHITE : DARK, fill, FastColor.ARGB32.lerp(.45F, fill, WHITE));
        if (badgeWidth > 0) drawBadge(graphics, count, badgeWidth);
        graphics.pose().popPose();
    }

    private static void drawBadge(GuiGraphics graphics, int count, int width) {
        drawBadge(graphics, count, width, BADGE_LEFT);
    }

    private static void drawBadge(GuiGraphics graphics, int count, int width, int left) {
        int right = left + width;
        graphics.fill(left + 1, BADGE_TOP, right - 1, BADGE_BOTTOM, BADGE_BORDER);
        graphics.fill(left, BADGE_TOP + 1, right, BADGE_BOTTOM - 1, BADGE_BORDER);
        graphics.fill(left + 1, BADGE_TOP + 1, right - 1, BADGE_BOTTOM - 1, BADGE_FILL);
        graphics.fill(left + 2, BADGE_TOP + 1, right - 2, BADGE_TOP + 2, BADGE_HIGHLIGHT);
        graphics.fill(left + 2, BADGE_BOTTOM - 2, right - 2, BADGE_BOTTOM - 1, BADGE_SHADE);

        String digits = Integer.toString(count);
        for (int index = 0; index < digits.length(); index++) {
            int u = (digits.charAt(index) - '0') * DIGIT_WIDTH;
            int x = left + 3 + index * DIGIT_STEP;
            graphics.blit(BADGE_DIGITS, x, BADGE_TOP + 2, u, 0.0F,
                    DIGIT_WIDTH, DIGIT_HEIGHT, DIGIT_WIDTH * 10, DIGIT_HEIGHT);
        }
    }

    private static void drawPin(GuiGraphics graphics, int outline, int fill, int highlight) {
        for (int row = 0; row < ORDER_PIN.length; row++) {
            String pixels = ORDER_PIN[row];
            for (int start = 0; start < pixels.length();) {
                char pixel = pixels.charAt(start);
                int end = start + 1;
                while (end < pixels.length() && pixels.charAt(end) == pixel) end++;
                int color = switch (pixel) {
                    case 'O' -> outline;
                    case 'B' -> fill;
                    case 'L' -> highlight;
                    case 'D' -> DARK;
                    default -> 0;
                };
                if (color != 0) graphics.fill(PIN_LEFT + start, PIN_TOP + row, PIN_LEFT + end, PIN_TOP + row + 1, color);
                start = end;
            }
        }
    }

    private void drawStation(GuiGraphics graphics, PlayerSkin skin, Point point) {
        startMarker(graphics, point, originSelected);
        graphics.fill(-9, -9, 9, 9, originSelected ? WHITE : DARK);
        PlayerFaceRenderer.draw(graphics, skin, -8, -8, 16);
        graphics.pose().popPose();
    }

    private static void drawAcceptedDot(GuiGraphics graphics, Point point, boolean selected) {
        for (int offset = -ACCEPTED_DOT_RADIUS; offset <= ACCEPTED_DOT_RADIUS; offset++) {
            int span = ACCEPTED_DOT_HALF_WIDTHS[offset + ACCEPTED_DOT_RADIUS];
            int row = point.y() + offset;
            graphics.fill(point.x() - span, row, point.x() + span + 1, row + 1, selected ? WHITE : DARK);
            if (Math.abs(offset) < ACCEPTED_DOT_RADIUS) {
                graphics.fill(point.x() - span + 1, row, point.x() + span, row + 1, ACCEPTED_RED);
            }
        }
    }

    private void startMarker(GuiGraphics graphics, Point point, boolean selected) {
        startMarker(graphics, point, selected, animationStart);
    }

    private static void startMarker(GuiGraphics graphics, Point point, boolean selected, long startedAt) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(point.x(), point.y(), 0);
        double elapsed = (Util.getMillis() - startedAt) / (double) ANIMATION_MS;
        if (selected && elapsed >= 0 && elapsed < 1) {
            double pulse = Math.sin(elapsed * Math.PI);
            float scale = (float) (1 + .08 * pulse);
            pose.mulPose(Axis.ZP.rotationDegrees((float) (3 * pulse * Math.sin(elapsed * Math.PI * 3))));
            pose.scale(scale, scale, 1);
        }
    }

    private void drawGroup(GuiGraphics graphics, Font font, int mouseX, int mouseY, FreightGuiTheme theme) {
        int count = groupOrderCount();
        if (count == 0) return;
        int left = x + 4;
        int right = x + width - 4;
        int top = groupTop();
        int bottom = top + groupHeight();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 220);
        theme.panel(graphics, FreightGuiTheme.PANEL, left, top, right - left, bottom - top, 0xFF28363C, FRAME);
        AdaptiveButtons.renderFieldLabel(graphics, font, Component.translatable(TEXT + "orders", count),
                left + 6, top + 5, right - left - 24, font.lineHeight, theme.color(WHITE));
        theme.draw(graphics, font, "×", right - 13, top + 5, WHITE, false);
        String suffix = acceptedGroup ? Component.translatable(TEXT + "accepted").getString() : "";
        int idWidth = Math.max(0, right - left - 14 - font.width(suffix));
        for (int index = groupScroll; index < Math.min(count, groupScroll + GROUP_ROWS); index++) {
            String orderId = groupOrderId(index);
            int row = top + 17 + (index - groupScroll) * GROUP_ROW_HEIGHT;
            boolean hover = mouseX >= left + 3 && mouseX < right - 3 && mouseY >= row && mouseY < row + GROUP_ROW_HEIGHT;
            if (hover || orderId.equals(acceptedGroup ? selectedAcceptedOrder : selectedOrder)) {
                if (!theme.blit(graphics, FreightGuiTheme.SELECTED, left + 3, row, right - left - 6, GROUP_ROW_HEIGHT)) {
                    graphics.fill(left + 3, row, right - 3, row + GROUP_ROW_HEIGHT, 0xFF41595E);
                }
            }
            theme.draw(graphics, font, font.plainSubstrByWidth(orderId, idWidth) + suffix, left + 7, row + 3, WHITE, false);
        }
        graphics.pose().popPose();
    }

    private Map<BlockPos, Point> mapPoints(Viewport view, Point origin) {
        var points = new LinkedHashMap<BlockPos, Point>();
        var occupied = new ArrayList<MarkerBounds>();
        MarkerBounds viewportBounds = view.bounds();
        occupied.add(new MarkerBounds(origin.x() - 11, origin.y() - 11, origin.x() + 11, origin.y() + 11));
        var locations = new LinkedHashSet<>(editableAcceptedOrders ? acceptedDestinations.keySet() : destinations.keySet());
        locations.addAll(route);
        for (BlockPos destination : locations) {
            Point target = point(view, destination);
            Point resolved = target;
            MarkerBounds bounds = pointBounds(destination, target);
            if (bounds.overlaps(viewportBounds) && overlaps(bounds, occupied)) {
                for (int step = 0; step < 32; step++) {
                    int direction = step % SPREAD_X.length;
                    int offset = (step / SPREAD_X.length + 1) * 18;
                    var candidate = new Point(target.x() + SPREAD_X[direction] * offset, target.y() + SPREAD_Y[direction] * offset);
                    MarkerBounds candidateBounds = pointBounds(destination, candidate);
                    if (viewportBounds.encloses(candidateBounds) && !overlaps(candidateBounds, occupied)) {
                        resolved = candidate;
                        bounds = candidateBounds;
                        break;
                    }
                }
            }
            if (bounds.overlaps(viewportBounds)) occupied.add(bounds);
            points.put(destination, resolved);
        }
        return points;
    }

    private Map<BlockPos, Point> acceptedPoints(Viewport view, Point origin, Map<BlockPos, Point> pendingPoints) {
        if (acceptedDestinations.isEmpty()) return Map.of();
        var points = new LinkedHashMap<BlockPos, Point>();
        var occupied = new ArrayList<MarkerBounds>();
        MarkerBounds viewport = view.bounds();
        occupied.add(new MarkerBounds(origin.x() - 9, origin.y() - 9, origin.x() + 9, origin.y() + 9));
        pendingPoints.forEach((position, point) -> {
            MarkerBounds bounds = pointBounds(position, point);
            if (bounds.overlaps(viewport)) occupied.add(bounds);
        });
        for (BlockPos destination : acceptedDestinations.keySet()) {
            Point target = pendingPoints.get(destination);
            if (target == null) target = point(view, destination);
            MarkerBounds bounds = acceptedDotBounds(target);
            while (bounds.overlaps(viewport)) {
                int y = target.y();
                for (MarkerBounds other : occupied) {
                    if (bounds.overlaps(other)) y = Math.min(y, other.top() - ACCEPTED_DOT_HIT_RADIUS);
                }
                if (y == target.y()) {
                    occupied.add(bounds);
                    points.put(destination, target);
                    break;
                }
                target = new Point(target.x(), y);
                bounds = acceptedDotBounds(target);
            }
        }
        return points;
    }

    private static MarkerBounds acceptedDotBounds(Point point) {
        return new MarkerBounds(point.x() - ACCEPTED_DOT_HIT_RADIUS, point.y() - ACCEPTED_DOT_HIT_RADIUS,
                point.x() + ACCEPTED_DOT_HIT_RADIUS + 1, point.y() + ACCEPTED_DOT_HIT_RADIUS);
    }

    private static boolean overlaps(MarkerBounds bounds, List<MarkerBounds> occupied) {
        for (MarkerBounds other : occupied) {
            if (bounds.overlaps(other)) return true;
        }
        return false;
    }

    private static Point point(Viewport view, BlockPos position) {
        return new Point((int) Math.round(view.projectX(position.getX() + .5, position.getY() + .5, position.getZ() + .5)),
                (int) Math.round(view.projectY(position.getX() + .5, position.getY() + .5, position.getZ() + .5)));
    }

    boolean press(double mouseX, double mouseY) {
        if (overPublicToggle(mouseX, mouseY)) {
            RouteMapClient.toggle();
            return true;
        }
        if (!viewport().contains(mouseX, mouseY, 0)) return false;
        pressed = true;
        pressedMap = !inGroup(mouseX, mouseY);
        dragging = false;
        downX = lastX = mouseX;
        downY = lastY = mouseY;
        return true;
    }

    boolean drag(double mouseX, double mouseY) {
        if (!pressed) return false;
        if (pressedMap && (dragging || Math.hypot(mouseX - downX, mouseY - downY) >= 3)) {
            Viewport view = viewport();
            centerX = Math.clamp(centerX + view.worldX(lastX, lastY) - view.worldX(mouseX, mouseY), -WORLD_LIMIT, WORLD_LIMIT);
            centerZ = Math.clamp(centerZ + view.worldZ(lastX, lastY) - view.worldZ(mouseX, mouseY), -WORLD_LIMIT, WORLD_LIMIT);
            lastX = mouseX;
            lastY = mouseY;
            dragging = true;
        }
        return true;
    }

    boolean isPressed() { return pressed; }

    void cancelGesture() {
        pressed = false;
        dragging = false;
    }

    String release(double mouseX, double mouseY) {
        boolean click = pressed && !dragging && Math.hypot(mouseX - downX, mouseY - downY) < 3;
        cancelGesture();
        if (!click) return null;
        Viewport view = viewport();
        if (!pressedMap) return inGroup(mouseX, mouseY) ? chooseGroupOrder(mouseX, mouseY) : null;
        if (!view.contains(mouseX, mouseY, 0)) return null;
        Point avatar = originAvatar(view, point(view, station));
        if (isOrigin(avatar, mouseX, mouseY)) {
            closeGroup();
            selectDedicated(null);
            centerX = station.getX() + .5;
            centerZ = station.getZ() + .5;
            selectedMarker = null;
            originSelected = true;
            animationStart = Util.getMillis();
            return null;
        }
        var pendingPoints = mapPoints(view, avatar);
        var accepted = editableAcceptedOrders ? pendingPoints : acceptedPoints(view, avatar, pendingPoints);
        for (var entry : accepted.entrySet()) {
            if (!acceptedDestinations.containsKey(entry.getKey())) continue;
            if (!acceptedDotBounds(entry.getValue()).contains(mouseX, mouseY)) continue;
            if (!acceptedGroup || !entry.getKey().equals(group)) {
                groupScroll = 0;
                var orders = acceptedDestinations.get(entry.getKey());
                selectedAcceptedOrder = editableAcceptedOrders && orders.contains(selectedOrder)
                        ? selectedOrder : orders.getFirst();
            }
            group = entry.getKey();
            acceptedGroup = true;
            keepGroupPointVisible(entry.getValue(), ACCEPTED_DOT_RADIUS);
            if (!editableAcceptedOrders) return null;
            addRoutePoint(group);
            focus(group, true);
            return selectedAcceptedOrder;
        }
        for (var entry : pendingPoints.entrySet()) {
            BlockPos destination = entry.getKey();
            List<FreightOrder> orders = destinations.get(destination);
            Point point = entry.getValue();
            if (!pointBounds(destination, point).contains(mouseX, mouseY)) continue;
            if (orders == null) {
                closeGroup();
                focus(destination, true);
                return null;
            }
            if (!station.equals(destination)) addRoutePoint(destination);
            if (orders.size() > 1) {
                if (acceptedGroup || !destination.equals(group)) groupScroll = 0;
                group = destination;
                acceptedGroup = false;
                keepGroupPointVisible(point, -BADGE_TOP);
            } else closeGroup();
            focus(destination, true);
            for (FreightOrder order : orders) {
                if (order.id().equals(selectedOrder)) return selectedOrder;
            }
            selectedOrder = orders.getFirst().id();
            return selectedOrder;
        }
        closeGroup();
        selectDedicated(findDedicatedStop(view, mouseX, mouseY));
        return null;
    }

    private DedicatedStop findDedicatedStop(Viewport view, double mouseX, double mouseY) {
        for (var line : renderedDedicatedLines.reversed()) {
            for (int i = line.stops().size() - 1; i >= 0; i--) {
                BlockPos stop = line.stops().get(i);
                Point marker = point(view, stop);
                int ordinal = showDedicatedOrdinals ? i + 1 : 0;
                if (view.contains(marker.x(), marker.y(), -8) && signHit(view, marker, ordinal, mouseX, mouseY)) {
                    return new DedicatedStop(line.id(), stop);
                }
            }
        }
        return null;
    }

    private void keepGroupPointVisible(Point point, int topPadding) {
        int clearY = groupTop() + groupHeight() + topPadding + 3;
        if (point.y() < clearY) {
            Viewport view = viewport();
            centerX = Math.clamp(centerX + view.worldX(point.x(), point.y()) - view.worldX(point.x(), clearY), -WORLD_LIMIT, WORLD_LIMIT);
            centerZ = Math.clamp(centerZ + view.worldZ(point.x(), point.y()) - view.worldZ(point.x(), clearY), -WORLD_LIMIT, WORLD_LIMIT);
        }
    }

    private void addRoutePoint(BlockPos destination) {
        if (saveRoute != null && route.add(destination))
            saveRoute.accept(List.copyOf(route));
    }

    boolean removeRoutePoint(double mouseX, double mouseY) {
        if (saveRoute == null) return false;
        Viewport view = viewport();
        if (!view.contains(mouseX, mouseY, 0)) return false;
        if (inGroup(mouseX, mouseY)) return true;
        Point avatar = originAvatar(view, point(view, station));
        if (isOrigin(avatar, mouseX, mouseY)) return true;
        for (var entry : mapPoints(view, avatar).entrySet()) {
            BlockPos destination = entry.getKey();
            if (pointBounds(destination, entry.getValue()).contains(mouseX, mouseY)) {
                if (route.remove(destination)) saveRoute.accept(List.copyOf(route));
                break;
            }
        }
        return true;
    }

    private static boolean isOrigin(Point origin, double mouseX, double mouseY) {
        return Math.abs(origin.x() - mouseX) <= 9 && Math.abs(origin.y() - mouseY) <= 9;
    }

    private Point originAvatar(Viewport view, Point origin) {
        if (!view.contains(origin.x(), origin.y(), 0)) return origin;
        for (var line : renderedDedicatedLines) {
            if (line.stops().contains(station)) {
                int offsetY = origin.y() - view.top() >= 29 ? -20 : 17;
                return new Point(origin.x(), origin.y() + offsetY);
            }
        }
        return origin;
    }

    private static int badgeWidth(int count) {
        return count > 1 ? digitsBadgeWidth(count) : 0;
    }

    private static int digitsBadgeWidth(int count) {
        return Integer.toString(count).length() * DIGIT_STEP + 5;
    }

    private static MarkerBounds markerBounds(Point point, int badgeWidth) {
        int top = badgeWidth > 0 ? BADGE_TOP : PIN_TOP;
        int right = badgeWidth > 0 ? BADGE_LEFT + badgeWidth : PIN_RIGHT;
        return new MarkerBounds(point.x() + PIN_LEFT - 2, point.y() + top - 2,
                point.x() + right + 2, point.y() + PIN_BOTTOM + 2);
    }

    private MarkerBounds pointBounds(BlockPos destination, Point point) {
        if (editableAcceptedOrders && acceptedDestinations.containsKey(destination)) return acceptedDotBounds(point);
        List<FreightOrder> orders = destinations.get(destination);
        return orders == null ? savedStopBounds(point) : markerBounds(point, badgeWidth(orders.size()));
    }

    private static MarkerBounds savedStopBounds(Point point) {
        return new MarkerBounds(point.x() - 5, point.y() - 5, point.x() + 6, point.y() + 6);
    }

    private String chooseGroupOrder(double mouseX, double mouseY) {
        int top = groupTop();
        if (mouseY < top + 17) {
            if (mouseX >= x + width - 22) closeGroup();
            return null;
        }
        int row = (int) (mouseY - top - 17) / GROUP_ROW_HEIGHT;
        int index = row + groupScroll;
        if (row >= GROUP_ROWS || index >= groupOrderCount()) return null;
        if (acceptedGroup) {
            selectedAcceptedOrder = groupOrderId(index);
            if (!editableAcceptedOrders) return null;
            selectedOrder = selectedAcceptedOrder;
            return selectedOrder;
        }
        focus(group, true);
        selectedOrder = groupOrderId(index);
        return selectedOrder;
    }

    boolean scroll(double mouseX, double mouseY, double amount) {
        if (amount == 0) return false;
        if (inGroup(mouseX, mouseY)) {
            groupScroll = Math.clamp(groupScroll - (int) Math.signum(amount), 0, Math.max(0, groupOrderCount() - GROUP_ROWS));
            return true;
        }
        Viewport view = viewport();
        if (view.contains(mouseX, mouseY, 0)) {
            double worldX = view.worldX(mouseX, mouseY);
            double worldZ = view.worldZ(mouseX, mouseY);
            zoom = Math.clamp(zoom * Math.pow(1.24, amount), MIN_ZOOM, MAX_ZOOM);
            Viewport next = viewport();
            centerX = Math.clamp(centerX + worldX - next.worldX(mouseX, mouseY), -WORLD_LIMIT, WORLD_LIMIT);
            centerZ = Math.clamp(centerZ + worldZ - next.worldZ(mouseX, mouseY), -WORLD_LIMIT, WORLD_LIMIT);
            return true;
        }
        return false;
    }

    private boolean inGroup(double mouseX, double mouseY) {
        if (group == null) return false;
        int top = groupTop();
        return mouseX >= x + 4 && mouseX < x + width - 4 && mouseY >= top && mouseY < top + groupHeight();
    }

    private int groupHeight() {
        return 20 + Math.min(GROUP_ROWS, groupOrderCount()) * GROUP_ROW_HEIGHT;
    }

    private int groupTop() {
        return y + 29;
    }

    private List<FreightOrder> groupOrders() {
        return destinations.getOrDefault(group, List.of());
    }

    private List<String> acceptedGroupOrders() {
        return acceptedDestinations.getOrDefault(group, List.of());
    }

    private int groupOrderCount() {
        return acceptedGroup ? acceptedGroupOrders().size() : groupOrders().size();
    }

    private String groupOrderId(int index) {
        return acceptedGroup ? acceptedGroupOrders().get(index) : groupOrders().get(index).id();
    }

    private void closeGroup() {
        group = null;
        acceptedGroup = false;
        groupScroll = 0;
    }

    Viewport viewport() {
        return new Viewport(x + frameInset, y + 27, width - frameInset * 2, height - 27 - frameInset,
                centerX, station.getY() + .5, centerZ, zoom, projection);
    }

    private record Point(int x, int y) {}

    private record MarkerBounds(int left, int top, int right, int bottom) {
        boolean contains(double x, double y) {
            return x >= left && x < right && y >= top && y < bottom;
        }

        boolean overlaps(MarkerBounds other) {
            return left < other.right && other.left < right && top < other.bottom && other.top < bottom;
        }

        boolean encloses(MarkerBounds other) {
            return left <= other.left && top <= other.top && right >= other.right && bottom >= other.bottom;
        }
    }

    record WorldBounds(double minX, double minZ, double maxX, double maxZ) {}
    record Viewport(int left, int top, int width, int height, double centerX, double centerY,
                    double centerZ, double zoom, RouteMapProjection projection) {
        int right() { return left + width; }
        int bottom() { return top + height; }
        MarkerBounds bounds() { return new MarkerBounds(left, top, right(), bottom()); }
        double middleX() { return left + width * .5; }
        double middleY() { return top + height * .5; }
        double xAt(double x) { return middleX() + (x - centerX) * zoom; }
        double yAt(double z) { return middleY() + (z - centerZ) * zoom; }
        double worldX(double x) { return centerX + (x - middleX()) / zoom; }
        double worldZ(double y) { return centerZ + (y - middleY()) / zoom; }
        double projectX(double x, double y, double z) {
            return middleX() + projection.screenX(x - centerX, y - centerY, z - centerZ) * zoom;
        }
        double projectY(double x, double y, double z) {
            return middleY() + projection.screenY(x - centerX, y - centerY, z - centerZ) * zoom;
        }
        double worldX(double screenX, double screenY) { return worldX(screenX, screenY, centerY); }
        double worldZ(double screenX, double screenY) { return worldZ(screenX, screenY, centerY); }
        private double worldX(double screenX, double screenY, double y) {
            return centerX + projection.worldX((screenX - middleX()) / zoom, (screenY - middleY()) / zoom, y - centerY);
        }
        private double worldZ(double screenX, double screenY, double y) {
            return centerZ + projection.worldZ((screenX - middleX()) / zoom, (screenY - middleY()) / zoom, y - centerY);
        }
        WorldBounds worldBounds(int minY, int maxY) {
            double minX = Double.POSITIVE_INFINITY, minZ = minX, maxX = Double.NEGATIVE_INFINITY, maxZ = maxX;
            for (double sx : new double[]{left, right()}) for (double sy : new double[]{top, bottom()})
                for (double y : new double[]{minY, maxY}) {
                    double wx = worldX(sx, sy, y), wz = worldZ(sx, sy, y);
                    minX = Math.min(minX, wx); minZ = Math.min(minZ, wz);
                    maxX = Math.max(maxX, wx); maxZ = Math.max(maxZ, wz);
                }
            return new WorldBounds(minX, minZ, maxX, maxZ);
        }

        boolean contains(double x, double y, int margin) {
            return x >= left + margin && x < right() - margin && y >= top + margin && y < bottom() - margin;
        }
    }
}
