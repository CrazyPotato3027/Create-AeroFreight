// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.OrderDestinationColors;
import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.client.ui.AdaptiveButtons;
import cn.blockforge.generated.createareofreight.client.ui.AnimalOrderPreview;
import cn.blockforge.generated.createareofreight.client.ui.DefaultFreightDisplay;
import cn.blockforge.generated.createareofreight.client.ui.OrderTypeDisplay;
import cn.blockforge.generated.createareofreight.client.ui.ScrollbarDrag;
import cn.blockforge.generated.createareofreight.infrastructure.network.AcceptedOrderMapPoints;
import cn.blockforge.generated.createareofreight.item.FreightManifestMenu;
import dev.ryanhcode.sable.Sable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.lwjgl.glfw.GLFW;

import static cn.blockforge.generated.createareofreight.client.FreightGuiTheme.CARD_VERTICAL_PADDING;

/** Continuous client-side order scrolling with stable server-side compass slots. */
public final class FreightManifestScreen extends CursorPreservingContainerScreen<FreightManifestMenu> {
    private static final int PANEL_COLOR = 0xF01B2226;
    private static final int CARD_COLOR = 0xFF354148;
    private static final int CARD_BORDER = 0xFF718084;
    private static final int INVENTORY_PANEL = 0xFFC6C6C6;
    private static final int INVENTORY_BORDER = 0xFF555555;
    private static final ResourceLocation SLOT_SPRITE = ResourceLocation.withDefaultNamespace("container/slot");
    private static final int TEXT_MAIN = 0xFFF2D39B;
    private static final int TEXT_MUTED = 0xFFD5E0E0;
    private static final int TEXT_ACCENT = 0xFFB9D6D0;
    private static final int BUTTON_WIDTH = 64;
    private static final int BUTTON_HEIGHT = 14;
    private static final int BUTTON_X = 122;
    private static final int ORDER_VIEW_TOP = FreightManifestMenu.ORDER_VIEW_TOP;
    private static final int ORDER_VIEW_BOTTOM = FreightManifestMenu.ORDER_VIEW_BOTTOM;
    private static final int MAP_GAP = 4;
    private static final int MAP_MARGIN = 8;
    private static final int MIN_MAP_WIDTH = 156;
    private static final int MAX_MAP_WIDTH = 336;
    private static final ResourceLocation SELECTED_ORDER_FLAG = ResourceLocation.fromNamespaceAndPath(
            GeneratedMod.MOD_ID, "station/shared/selected_order_flag");
    private StationOrderMap routeMap = new StationOrderMap(true);
    private final SidePageTab mapTab = new SidePageTab("route_map", "screen.create_aerofreight.route_map.",
            button -> toggleOrderMap());
    private boolean mapInitialized;
    private boolean mapExpanded;
    private int mapWidth;
    private String selectedOrderId = "";
    private int orderScroll;
    private int renderMouseX, renderMouseY;
    private java.util.List<RewardDisplay.RewardIcon> rewardIcons = java.util.List.of();
    private Button nearbyLikeButton;

    public FreightManifestScreen(FreightManifestMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = FreightManifestMenu.IMAGE_WIDTH;
        imageHeight = FreightManifestMenu.IMAGE_HEIGHT;
        if (Minecraft.getInstance().screen instanceof FreightManifestScreen previous && previous.mapInitialized) {
            routeMap = previous.routeMap;
            routeMap.cancelGesture();
            mapExpanded = previous.mapExpanded;
            selectedOrderId = previous.selectedOrderId;
            orderScroll = previous.orderScroll;
        }
    }

    @Override
    protected void init() {
        if (!mapInitialized && minecraft.player != null && minecraft.level != null) {
            var routeKey = ClientRouteStore.key(minecraft);
            routeMap.setRoute(ClientRouteStore.plannedStops(routeKey), stops -> ClientRouteStore.save(routeKey, stops));
            var dimension = minecraft.level.dimension().location();
            routeMap.setAcceptedOrders(menu.visibleOrders().stream()
                    .filter(order -> dimension.equals(order.orderDimension()))
                    .map(order -> new AcceptedOrderMapPoints(order.id(), order.destination(), order.routePath()))
                    .toList());
            if (menu.visibleOrders().stream().noneMatch(order -> order.id().equals(selectedOrderId))) selectedOrderId = "";
            routeMap.setSelection(selectedOrderId, false);
            mapInitialized = true;
        }
        super.init();
        int mapLeft = mapWidth > 0 ? leftPos - MAP_GAP - mapWidth : leftPos;
        routeMap.setBounds(mapLeft, topPos, mapWidth, imageHeight, playerMapPosition(1.0F));
        mapTab.place(mapLeft - SidePageTab.PROTRUSION, topPos + 5, mapExpanded, true);
        addRenderableWidget(mapTab);
        orderScroll = Math.max(0, Math.min(maxOrderScroll(), orderScroll));
        menu.setViewScroll(orderScroll);
        for (int i = 0; i < menu.visibleOrders().size(); i++) {
            final int index = i;
            int column = i % FreightManifestMenu.CARD_COLUMNS;
            int row = i / FreightManifestMenu.CARD_COLUMNS;
            int x = leftPos + FreightManifestMenu.CARD_LEFT
                    + column * (FreightManifestMenu.CARD_WIDTH + FreightManifestMenu.CARD_GAP);
            int y = topPos + FreightManifestMenu.CARD_TOP
                    + row * FreightManifestMenu.CARD_ROW_HEIGHT - orderScroll;
            if (y + FreightManifestMenu.CARD_HEIGHT <= topPos + ORDER_VIEW_TOP || y >= topPos + ORDER_VIEW_BOTTOM) continue;
            addOrderButton(new ManifestButton(x + BUTTON_X, y + 2, BUTTON_WIDTH, BUTTON_HEIGHT,
                    Component.translatable("screen.create_aerofreight.delete_order"),
                    button -> click(FreightManifestMenu.DELETE_BUTTON_BASE + index)));
            addOrderButton(new ManifestButton(x + BUTTON_X, y + 19, BUTTON_WIDTH, BUTTON_HEIGHT,
                    Component.translatable("screen.create_aerofreight.create_waypoint"),
                    button -> click(FreightManifestMenu.WAYPOINT_BUTTON_BASE + index)));
            if (!menu.visibleOrders().get(i).animalOrder()) addOrderButton(new ManifestButton(x + BUTTON_X, y + 36, BUTTON_WIDTH, BUTTON_HEIGHT,
                    Component.translatable("screen.create_aerofreight.locate_cargo"),
                    button -> click(FreightManifestMenu.LOCATE_BUTTON_BASE + index)));
            addOrderButton(new ManifestButton(x + BUTTON_X, y + 53, BUTTON_WIDTH, BUTTON_HEIGHT,
                    Component.translatable("screen.create_aerofreight.deliver_order"),
                    button -> click(FreightManifestMenu.DELIVER_BUTTON_BASE + index)));
        }
        addRenderableWidget(new ManifestButton(
                leftPos + 194, topPos + FreightManifestMenu.INVENTORY_TOP + 42, 190, 20,
                Component.translatable("screen.create_aerofreight.visit_nearby_station"),
                button -> click(FreightManifestMenu.NEARBY_STATION_BUTTON)));
        nearbyLikeButton = addRenderableWidget(new ManifestButton(
                leftPos + 194, topPos + FreightManifestMenu.INVENTORY_TOP + 66, 190, 20,
                Component.translatable("screen.create_aerofreight.like_nearby_station").withStyle(net.minecraft.ChatFormatting.YELLOW),
                button -> StationStatisticsClient.like(menu, StationStatisticsClient.nearby(menu))));
    }

    private void addOrderButton(Button button) {
        if (button.getY() >= topPos + ORDER_VIEW_TOP
                && button.getY() + button.getHeight() <= topPos + ORDER_VIEW_BOTTOM) addRenderableWidget(button);
    }

    @Override protected void rebuildWidgets() { clearWidgets(); init(); }

    private BlockPos playerMapPosition(float partialTick) {
        if (minecraft.player == null) return BlockPos.ZERO;
        var feet = Sable.HELPER.getFeetPos(minecraft.player, partialTick);
        return BlockPos.containing(feet.x(), feet.y(), feet.z());
    }

    private void toggleOrderMap() {
        routeMap.cancelGesture();
        mapExpanded = !mapExpanded;
        rebuildWidgets();
    }

    @Override
    protected int minimumLayoutWidth() {
        return imageWidth + SidePageTab.PROTRUSION + (mapExpanded ? MAP_GAP + MIN_MAP_WIDTH : 0);
    }

    @Override
    protected int leftExtension(int virtualWidth) {
        mapWidth = mapExpanded ? Math.clamp(virtualWidth - imageWidth - SidePageTab.PROTRUSION - MAP_GAP - MAP_MARGIN,
                MIN_MAP_WIDTH, MAX_MAP_WIDTH) : 0;
        return guiLeftExtension();
    }

    @Override
    protected int guiLeftExtension() {
        return SidePageTab.PROTRUSION + (mapWidth > 0 ? MAP_GAP + mapWidth : 0);
    }

    @Override
    protected boolean hasClickedOutside(double x, double y, int left, int top, int button) {
        return x < left - guiLeftExtension() || x >= left + imageWidth
                || y < top || y >= top + imageHeight;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        if (mapWidth > 0) {
            routeMap.setOrigin(playerMapPosition(partialTick));
            routeMap.render(graphics, font, minecraft, mouseX, mouseY, interfaceScale(), partialTick, guiTheme());
        }
    }

    private int contentHeight() {
        int rows = (menu.orders().size() + FreightManifestMenu.CARD_COLUMNS - 1) / FreightManifestMenu.CARD_COLUMNS;
        return rows == 0 ? 0 : (rows - 1) * FreightManifestMenu.CARD_ROW_HEIGHT
                + FreightManifestMenu.CARD_HEIGHT + 2 * CARD_VERTICAL_PADDING;
    }
    private int maxOrderScroll() { return Math.max(0, contentHeight() - (ORDER_VIEW_BOTTOM - ORDER_VIEW_TOP)); }
    private int thumbHeight() { return ScrollbarDrag.thumb(ORDER_VIEW_BOTTOM - ORDER_VIEW_TOP,
            ORDER_VIEW_BOTTOM - ORDER_VIEW_TOP, contentHeight(), 24); }
    private void setScroll(int value) {
        int next = Math.max(0, Math.min(maxOrderScroll(), value));
        if (next != orderScroll) { orderScroll = next; rebuildWidgets(); }
    }

    private void click(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (nearbyLikeButton != null) {
            var target = StationStatisticsClient.nearby(menu);
            nearbyLikeButton.active = StationStatisticsClient.canLike(menu, target);
            nearbyLikeButton.setMessage(StationStatisticsClient.likeLabel(menu, true).copy().withStyle(net.minecraft.ChatFormatting.YELLOW));
            nearbyLikeButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(StationStatisticsClient.likeTooltip(menu, target)));
        }
        renderMouseX = mouseX; renderMouseY = mouseY;
        java.util.List<RewardDisplay.RewardIcon> renderedRewardIcons = new java.util.ArrayList<>();
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, PANEL_COLOR);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, 0xFFB67B3C);
        graphics.hLine(leftPos + 8, leftPos + imageWidth - 8, topPos + 32, 0xFFB67B3C);
        guiTheme().blit(graphics, FreightGuiTheme.MANIFEST_BACKGROUND, leftPos, topPos, imageWidth, imageHeight);


        graphics.enableScissor(scissorStart(leftPos + 4), scissorStart(topPos + ORDER_VIEW_TOP),
                scissorEnd(leftPos + imageWidth - 12), scissorEnd(topPos + ORDER_VIEW_BOTTOM));
        var visible = menu.visibleOrders();
        var colors = OrderDestinationColors.forDestinations(menu.orders().stream().map(ActiveFreightOrder::destination).toList());
        for (int i = 0; i < visible.size(); i++) {
            ActiveFreightOrder order = visible.get(i);
            int column = i % FreightManifestMenu.CARD_COLUMNS;
            int row = i / FreightManifestMenu.CARD_COLUMNS;
            int x = leftPos + FreightManifestMenu.CARD_LEFT
                    + column * (FreightManifestMenu.CARD_WIDTH + FreightManifestMenu.CARD_GAP);
            int y = topPos + FreightManifestMenu.CARD_TOP
                    + row * FreightManifestMenu.CARD_ROW_HEIGHT - orderScroll;
            if (y + FreightManifestMenu.CARD_HEIGHT + CARD_VERTICAL_PADDING <= topPos + ORDER_VIEW_TOP
                    || y - CARD_VERTICAL_PADDING >= topPos + ORDER_VIEW_BOTTOM) continue;
            int tint = colors.getOrDefault(order.destination(), OrderDestinationColors.borderColor(order.destination()));
            boolean selected = mapExpanded && order.id().equals(selectedOrderId);
            guiTheme().orderCard(graphics, FreightGuiTheme.MANIFEST_CARD, x, y,
                    FreightManifestMenu.CARD_WIDTH, FreightManifestMenu.CARD_HEIGHT,
                    tint, selected, (i & 1) != 0, CARD_COLOR, CARD_BORDER);
            if (selected) graphics.blitSprite(SELECTED_ORDER_FLAG, x + 10, y + 3, 11, 12);
            int textX = x + 36;
            int textWidth = BUTTON_X - 42;
            int titleY = y + (guiTheme().paper ? 8 : 5);
            drawOrderTitle(graphics, Component.literal(order.id() + "  ")
                    .append(guiTheme().orderType(OrderTypeDisplay.component(order.orderType()))), textX, titleY, textWidth);
            drawOrderCardText(graphics, (order.animalRequirement() == null ? Component.translatable("screen.create_aerofreight.cargo_type", DefaultFreightDisplay.cargo(order.cargoType()))
                    : AnimalOrderPreview.summary(order.animalRequirement(), font, textWidth)).getString(),
                    textX, y + 17, textWidth, TEXT_MUTED, false);
            drawOrderCardText(graphics, Component.translatable("screen.create_aerofreight.distance", order.distanceBlocks()).getString(),
                    textX, y + 30, textWidth, TEXT_MUTED, false);
            if (!order.animalOrder()) drawOrderCardText(graphics, Component.translatable("screen.create_aerofreight.size",
                    order.width(), order.height(), order.length()).getString(), textX, y + 43, textWidth, TEXT_MUTED, false);
            String deliveryCountdown = deliveryCountdown(order);
            boolean overdue = order.isLate(minecraft.level.getGameTime());
            drawOrderCardText(graphics, deliveryCountdown, x + 8, y + 56, BUTTON_X - 14,
                    overdue || (order.express() && order.remainingTicks(minecraft.level.getGameTime()) <= 20L * 60L * 5L)
                            ? 0xFFFF8A72 : TEXT_MUTED, false);
            drawOrderCoordinates(graphics, Component.translatable("screen.create_aerofreight.active_destination_coordinates",
                    order.destination().getX(), order.destination().getY(), order.destination().getZ()).getString(),
                    x + 8, y + 69, FreightManifestMenu.CARD_WIDTH - 16, TEXT_ACCENT);
            if (order.rewardPreviewTotal() > 0) renderedRewardIcons.addAll(drawOrderRewards(graphics, x + 8, y + 82,
                    order.rewardPreview(), order.rewardPreviewTotal(), order.id(), order.acceptedAt(),
                    FreightManifestMenu.CARD_WIDTH - 16, topPos + ORDER_VIEW_TOP, topPos + ORDER_VIEW_BOTTOM));
            if (order.economy().present()) {
                if (order.rewardPreviewTotal() == 0) {
                    CurrencyOrderDisplay.draw(this, graphics, order.economy(), x + 8, y + 82,
                            FreightManifestMenu.CARD_WIDTH - 16, true);
                } else {
                    drawOrderCardText(graphics, CurrencyOrderDisplay.text("details").getString(), x + 8, y + 98,
                            FreightManifestMenu.CARD_WIDTH - 16, 0xFFFFD45C, false);
                    registerEconomyTooltip(x + 8, y + 98, FreightManifestMenu.CARD_WIDTH - 16,
                            CurrencyOrderDisplay.details(order.economy(), false, true));
                }
            }
            drawSlot(graphics, leftPos + FreightManifestMenu.CARD_LEFT
                    + column * (FreightManifestMenu.CARD_WIDTH + FreightManifestMenu.CARD_GAP)
                    + FreightManifestMenu.COMPASS_SLOT_X,
                    topPos + FreightManifestMenu.CARD_TOP
                    + row * FreightManifestMenu.CARD_ROW_HEIGHT - orderScroll
                    + FreightManifestMenu.COMPASS_SLOT_Y);
        }
        graphics.flush();
        graphics.disableScissor();
        rewardIcons = java.util.List.copyOf(renderedRewardIcons);

        drawOrderScrollBar(graphics);
        int inventoryLeft = leftPos + FreightManifestMenu.INVENTORY_PANEL_LEFT;
        int inventoryTop = topPos + FreightManifestMenu.INVENTORY_PANEL_TOP;
        graphics.fill(inventoryLeft, inventoryTop, inventoryLeft + FreightManifestMenu.INVENTORY_PANEL_WIDTH,
                inventoryTop + FreightManifestMenu.INVENTORY_PANEL_HEIGHT, INVENTORY_PANEL);
        graphics.renderOutline(inventoryLeft, inventoryTop, FreightManifestMenu.INVENTORY_PANEL_WIDTH,
                FreightManifestMenu.INVENTORY_PANEL_HEIGHT, INVENTORY_BORDER);
        guiTheme().blit(graphics, FreightGuiTheme.MANIFEST_INVENTORY, inventoryLeft, inventoryTop,
                FreightManifestMenu.INVENTORY_PANEL_WIDTH, FreightManifestMenu.INVENTORY_PANEL_HEIGHT);
        for (Slot slot : menu.slots) {
            if (slot.container != menu.compassContainer()) drawSlot(graphics, leftPos + slot.x, topPos + slot.y);
        }
    }

    private String deliveryCountdown(ActiveFreightOrder order) {
        if (!order.express()) {
            return Component.translatable("screen.create_aerofreight.permanent").getString();
        }
        long remainingTicks = order.remainingTicks(minecraft.level.getGameTime());
        if (order.isLate(minecraft.level.getGameTime())) {
            return Component.translatable("screen.create_aerofreight.delivery_overdue").getString();
        }
        long totalSeconds = (remainingTicks + 19L) / 20L;
        return Component.translatable("screen.create_aerofreight.delivery_remaining", totalSeconds / 60L,
                String.format(java.util.Locale.ROOT, "%02d", totalSeconds % 60L)).getString();
    }

    private void drawOrderScrollBar(GuiGraphics graphics) {
        if (maxOrderScroll() <= 0) return;
        int x = leftPos + imageWidth - 9;
        int y = topPos + ORDER_VIEW_TOP;
        int height = ORDER_VIEW_BOTTOM - ORDER_VIEW_TOP;
        graphics.fill(x, y, x + 4, y + height, 0xFF344248);
        int thumbHeight = thumbHeight();
        int thumbY = y + (height - thumbHeight) * orderScroll / maxOrderScroll();
        graphics.fill(x, thumbY, x + 4, thumbY + thumbHeight, 0xFFB9D6D0);
        guiTheme().blit(graphics, FreightGuiTheme.TRACK, x, y, 4, height);
        guiTheme().blit(graphics, FreightGuiTheme.THUMB, x, thumbY, 4, thumbHeight);
        registerScrollbar(x - 2, y, 8, height, thumbHeight, orderScroll, maxOrderScroll(), this::setScroll);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mapWidth > 0 && !hasRewardDetails()) {
            double x = toInterface(mouseX);
            double y = toInterface(mouseY);
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                if (!mapTab.isMouseOver(x, y) && routeMap.press(x, y)) return true;
                if (menu.getCarried().isEmpty() && selectOrderAt(x - leftPos, y - topPos)) return true;
            } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && routeMap.removeRoutePoint(x, y)) {
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean selectOrderAt(double x, double y) {
        if (y < ORDER_VIEW_TOP || y >= ORDER_VIEW_BOTTOM) return false;
        var orders = menu.visibleOrders();
        for (int index = 0; index < orders.size(); index++) {
            int cardX = FreightManifestMenu.CARD_LEFT + (index % FreightManifestMenu.CARD_COLUMNS)
                    * (FreightManifestMenu.CARD_WIDTH + FreightManifestMenu.CARD_GAP);
            int cardY = FreightManifestMenu.CARD_TOP + (index / FreightManifestMenu.CARD_COLUMNS)
                    * FreightManifestMenu.CARD_ROW_HEIGHT - orderScroll;
            boolean orderInfo = x >= cardX + 36 && x < cardX + BUTTON_X && y >= cardY + 5 && y < cardY + 68;
            boolean coordinates = x >= cardX + 8 && x < cardX + FreightManifestMenu.CARD_WIDTH - 8
                    && y >= cardY + 68 && y < cardY + 81;
            if (orderInfo || coordinates) {
                selectedOrderId = orders.get(index).id();
                routeMap.setSelection(selectedOrderId, true);
                return true;
            }
        }
        return false;
    }

    private void selectMapOrder(String id) {
        var orders = menu.visibleOrders();
        for (int index = 0; index < orders.size(); index++) {
            if (!orders.get(index).id().equals(id)) continue;
            selectedOrderId = id;
            int rowTop = FreightManifestMenu.CARD_TOP + (index / FreightManifestMenu.CARD_COLUMNS)
                    * FreightManifestMenu.CARD_ROW_HEIGHT;
            int firstScroll = rowTop + FreightManifestMenu.CARD_HEIGHT - ORDER_VIEW_BOTTOM;
            int lastScroll = rowTop - ORDER_VIEW_TOP;
            setScroll(Math.clamp(orderScroll, firstScroll, lastScroll));
            return;
        }
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && routeMap.drag(toInterface(mouseX), toInterface(mouseY))) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && routeMap.isPressed()) {
            String id = routeMap.release(toInterface(mouseX), toInterface(mouseY));
            if (id != null) selectMapOrder(id);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (hasRewardDetails()) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        double interfaceMouseX = toInterface(mouseX);
        double interfaceMouseY = toInterface(mouseY);
        if (mapWidth > 0 && routeMap.scroll(interfaceMouseX, interfaceMouseY, scrollY)) return true;
        if (scrollY != 0.0 && interfaceMouseX >= leftPos + 4 && interfaceMouseX < leftPos + imageWidth - 4
                && interfaceMouseY >= topPos + ORDER_VIEW_TOP && interfaceMouseY < topPos + ORDER_VIEW_BOTTOM) {
            setScroll(orderScroll - (int) Math.signum(scrollY) * 24);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    // Keep the actual Slot objects and indices unchanged: vanilla pickup, drag and number-key
    // actions still address the same order. Only drawing and hit-testing use the view offset.
    @Override protected void renderSlot(GuiGraphics graphics, Slot slot) {
        if (slot.container != menu.compassContainer()) { super.renderSlot(graphics, slot); return; }
        if (!menu.compassVisible(slot.getContainerSlot())) return;
        graphics.pose().pushPose();
        graphics.pose().translate(0, -orderScroll, 0);
        super.renderSlot(graphics, slot);
        if (isHovering(slot.x, slot.y, 16, 16, renderMouseX, renderMouseY))
            renderSlotHighlight(graphics, slot.x, slot.y, 0);
        graphics.pose().popPose();
    }
    @Override protected boolean isHovering(int x, int y, int width, int height, double mouseX, double mouseY) {
        if (width == 16 && height == 16 && y >= FreightManifestMenu.CARD_TOP
                && (x == FreightManifestMenu.CARD_LEFT + FreightManifestMenu.COMPASS_SLOT_X
                    || x == FreightManifestMenu.CARD_LEFT + FreightManifestMenu.CARD_WIDTH
                        + FreightManifestMenu.CARD_GAP + FreightManifestMenu.COMPASS_SLOT_X)) {
            int displayedY = y - orderScroll;
            if (displayedY < ORDER_VIEW_TOP + 1 || displayedY + 16 >= ORDER_VIEW_BOTTOM) return false;
            return super.isHovering(x, displayedY, width, height, mouseX, mouseY);
        }
        return super.isHovering(x, y, width, height, mouseX, mouseY);
    }

    private void drawSlot(GuiGraphics graphics, int x, int y) {
        // Slot.x/y is the 16x16 item area. The 18x18 frame surrounds it by one pixel.
        if (!guiTheme().blit(graphics, FreightGuiTheme.MANIFEST_SLOT, x - 1, y - 1, 18, 18)) {
            graphics.blitSprite(SLOT_SPRITE, x - 1, y - 1, 18, 18);
        }
    }

    /** Keep the complete colored title before the action buttons, even with longer translations. */
    private void drawOrderTitle(GuiGraphics graphics, Component text, int x, int y, int maxWidth) {
        float scale = Math.min(0.85F, (float) maxWidth / Math.max(1, font.width(text)));
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        guiTheme().draw(graphics, font, text, 0, 0, TEXT_MAIN, false);
        graphics.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        guiTheme().draw(graphics, font, title, 12, 7, 0xFFFFFFFF, false);
        guiTheme().draw(graphics, font, Component.translatable("screen.create_aerofreight.active_count",
                menu.orders().size(), menu.maxActiveOrders()), 12, 20, 0xFFB9C7C8, false);
        guiTheme().draw(graphics, font, Component.translatable("screen.create_aerofreight.inventory"),
                FreightManifestMenu.INVENTORY_X - 1, FreightManifestMenu.INVENTORY_TOP - 10, 0xFF404040, false);
        AdaptiveButtons.renderFieldLabel(graphics, font, Component.translatable("screen.create_aerofreight.manifest_compass_reset_hint"),
                194, FreightManifestMenu.INVENTORY_TOP - 8, imageWidth - 200, 46, guiTheme().color(0xFFFFD45C));
    }

    @Override
    protected boolean rewardTextShadow() { return false; }

    @Override FreightGuiTheme guiTheme() { return FreightGuiTheme.of(FreightGuiTheme.Surface.MANIFEST); }

    private static final class ManifestButton extends StationArtButton {
        private ManifestButton(int x, int y, int width, int height, Component message, OnPress onPress) {
            super(x, y, width, height, message, onPress, null, FreightGuiTheme.Surface.MANIFEST);
        }
    }

    @Override
    protected void renderCustomTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (mouseX < leftPos + 4 || mouseX >= leftPos + imageWidth - 4
                || mouseY < topPos + ORDER_VIEW_TOP || mouseY >= topPos + ORDER_VIEW_BOTTOM) return;
        if (renderOrderTextTooltip(graphics, mouseX, mouseY)) return;
        RewardDisplay.renderTooltipIfHovered(graphics, font, mouseX, mouseY, rewardIcons);
    }
}
