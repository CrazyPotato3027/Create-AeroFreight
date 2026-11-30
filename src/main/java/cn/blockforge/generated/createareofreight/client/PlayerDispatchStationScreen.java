// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.OrderDestinationColors;
import cn.blockforge.generated.createareofreight.PlayerOrderSyncPayload;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationMenu;
import cn.blockforge.generated.createareofreight.infrastructure.network.AcceptedOrderMapPoints;
import cn.blockforge.generated.createareofreight.api.client.StationGuiContext;
import cn.blockforge.generated.createareofreight.api.client.StationGuiIconKind;
import cn.blockforge.generated.createareofreight.api.client.StationGuiLayer;
import cn.blockforge.generated.createareofreight.api.client.StationGuiPage;
import cn.blockforge.generated.createareofreight.api.client.StationGuiSprites;
import cn.blockforge.generated.createareofreight.api.client.StationGuiType;
import net.minecraft.client.gui.GuiGraphics;
import cn.blockforge.generated.createareofreight.client.ui.AnimalOrderPreview;
import cn.blockforge.generated.createareofreight.client.ui.DefaultFreightDisplay;
import cn.blockforge.generated.createareofreight.client.ui.OrderTypeDisplay;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;

import static cn.blockforge.generated.createareofreight.client.FreightGuiTheme.CARD_VERTICAL_PADDING;

/** 前方订单界面；订单卡片和提交记录子页保持独立布局。 */
public final class PlayerDispatchStationScreen extends StationOrderScreen<PlayerDispatchStationMenu> {
    private static final int CARD_LEFT = 10;
    private static final int CARD_TOP = 50;
    private static final int CARD_WIDTH = 178;
    private static final int CARD_GAP = 4;
    private static final int ROW_GAP = 2 + 2 * CARD_VERTICAL_PADDING;
    private static final int CARD_HEIGHT = 126;
    private static final int EXPANDED_HEIGHT = 216;
    private static final int CARD_COLUMNS = 2;
    private static final DateTimeFormatter SUBMISSION_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());
    private static final int LIST_TOP = CARD_TOP - CARD_VERTICAL_PADDING;
    /** 未展开平台选择器时完整容纳两行、共四张订单卡。 */
    private static final int LIST_BOTTOM = CARD_TOP + 2 * CARD_HEIGHT + ROW_GAP + CARD_VERTICAL_PADDING;
    private static final int ORDER_ACTION_BOTTOM = LIST_BOTTOM + 26;
    private static final int PLATFORMS_PER_ROW = 4;
    private int economyExtra() {
        return menu.orders().stream().anyMatch(view -> view.order().economy().present())
                ? CurrencyOrderDisplay.EXTRA_HEIGHT : 0;
    }
    private int cardHeight() { return CARD_HEIGHT + economyExtra(); }
    private int expandedHeight() { return EXPANDED_HEIGHT + economyExtra(); }
    private int expandedOrder = -1;
    private int orderScroll;
    private int selectedOrder;
    private float artPartialTick;
    private java.util.List<RewardDisplay.RewardIcon> rewardIcons = java.util.List.of();
    private Button channelButton;
    private Button likeButton;
    private int deliveryScroll;

    public PlayerDispatchStationScreen(PlayerDispatchStationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = menu.mode() == PlayerDispatchStationMenu.MODE_ORDERS ? 380 : 420;
        imageHeight = menu.mode() == PlayerDispatchStationMenu.MODE_ORDERS ? orderActionBottom() + 30 : 360;
    }

    @Override protected boolean showOrderMap() { return menu.mode() == PlayerDispatchStationMenu.MODE_ORDERS; }
    @Override protected net.minecraft.core.BlockPos mapStation() { return menu.stationPos(); }
    @Override protected StationGuiType mapStationType() { return StationGuiType.PLAYER_STATION; }
    @Override protected java.util.List<AcceptedOrderMapPoints> acceptedMapPoints() { return menu.acceptedMapPoints(); }
    @Override protected java.util.List<cn.blockforge.generated.createareofreight.StationWorldData.FreightOrder> mapOrders() {
        return menu.orders().stream().map(PlayerStationData.StationOrderView::order).toList();
    }

    @Override
    protected String selectedMapOrderId() {
        int index = selectedOrder();
        return index < 0 ? "" : menu.orders().get(index).id();
    }

    @Override
    protected void selectMapOrder(String orderId) {
        for (int index = 0; index < menu.orders().size(); index++) {
            if (!menu.orders().get(index).id().equals(orderId)) continue;
            selectOrderCard(index);
            int top = cardY(index / CARD_COLUMNS) - topPos + orderScroll - CARD_VERTICAL_PADDING;
            int bottom = top + cardHeight() + 2 * CARD_VERTICAL_PADDING;
            if (top - orderScroll < LIST_TOP) orderScroll = top - LIST_TOP;
            else if (bottom - orderScroll > LIST_BOTTOM) orderScroll = bottom - LIST_BOTTOM;
            orderScroll = Math.clamp(orderScroll, 0, maxOrderScroll());
            return;
        }
    }

    private int maxOrderScroll() {
        int rows = (menu.orders().size() + CARD_COLUMNS - 1) / CARD_COLUMNS;
        return Math.max(0, orderContentHeight(rows) - (LIST_BOTTOM - LIST_TOP));
    }

    private void selectOrderCard(int index) {
        if (selectedOrder != index) {
            selectedOrder = index;
            resetOrderDetailsScroll();
        }
    }

    @Override
    protected void init() {
        super.init();
        boolean ordersMode = menu.mode() == PlayerDispatchStationMenu.MODE_ORDERS;
        boolean ownerOrders = ordersMode && menu.canManageStation();
        addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION, Component.translatable("screen.create_aerofreight.order_tab"), b -> click(900))
                .bounds(leftPos + 8, topPos + 6, ownerOrders ? 56 : ordersMode ? 82 : 90, 20).build());
        if (ownerOrders) {
            addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION, Component.translatable("screen.create_aerofreight.submission_tab"), b -> click(902))
                    .bounds(leftPos + 68, topPos + 6, 58, 20).build());
            channelButton = addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION, channelLabel(), b -> requestChannelToggle())
                    .bounds(leftPos + 130, topPos + 6, 78, 20).build());
            addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION,
                            Component.translatable("screen.create_aerofreight.clear_platform_cargo"), b -> requestPlatformCargoClear())
                    .bounds(leftPos + 212, topPos + 6, 96, 20).build());
            addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION, Component.translatable("screen.create_aerofreight.my_orders"),
                            b -> click(PlayerDispatchStationMenu.MY_ORDERS_BUTTON))
                    .bounds(leftPos + 312, topPos + 6, 60, 20).build());
        } else {
            if (menu.canManageStation()) {
                addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION, Component.translatable("screen.create_aerofreight.submission_tab"), b -> click(902))
                        .bounds(leftPos + (ordersMode ? 94 : 102), topPos + 6, ordersMode ? 82 : 90, 20).build());
            }
            if (ordersMode) {
                addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION, Component.translatable("screen.create_aerofreight.my_orders"),
                                b -> click(PlayerDispatchStationMenu.MY_ORDERS_BUTTON))
                        .bounds(leftPos + 284, topPos + 6, 88, 20).build());
            }
        }
        rebuildOrderWidgets();
        if (menu.mode() == PlayerDispatchStationMenu.MODE_FRIENDS) {
            addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION, Component.translatable("screen.create_aerofreight.generate_friend_card"), b -> click(PlayerDispatchStationMenu.FRIEND_CARD_BUTTON))
                    .bounds(leftPos + 118, topPos + 44, 184, 20).build());
            int first = Math.max(0, Math.min(menu.friends().size(), orderScroll / 24));
            int visible = Math.min(menu.friends().size(), first + 10);
            for (int i = first; i < visible; i++) {
                final int index = i;
                addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION, Component.translatable(menu.friends().get(i).active()
                                ? "screen.create_aerofreight.friend_active" : "screen.create_aerofreight.friend_inactive"),
                                b -> click(PlayerDispatchStationMenu.FRIEND_TOGGLE_BASE + index))
                        .bounds(leftPos + 302, topPos + 72 + (i - first) * 24, 62, 20).build());
                addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION, Component.translatable("screen.create_aerofreight.friend_delete")
                                .withStyle(net.minecraft.ChatFormatting.RED),
                                b -> click(PlayerDispatchStationMenu.FRIEND_DELETE_BASE + index))
                        .bounds(leftPos + 368, topPos + 72 + (i - first) * 24, 40, 20).build());
            }
        }
    }

    @Override
    protected void rebuildWidgets() {
        clearWidgets();
        init();
    }

    private void rebuildOrderWidgets() {
        if (menu.mode() != PlayerDispatchStationMenu.MODE_ORDERS) return;
        for (int i = 0; i < menu.orders().size(); i++) {
            int row = i / CARD_COLUMNS;
            int column = i % CARD_COLUMNS;
            int y = cardY(row);
            final int index = i;
            int actionY = y + 103 + economyExtra();
            if (isWidgetVisible(actionY, 18)) {
                if (!menu.orders().get(i).order().animalOrder()) addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION, Component.translatable("screen.create_aerofreight.select_generation_platform"),
                        b -> toggleExpanded(index))
                        .bounds(cardX(column) + 5, actionY, 66, 18).build());
                addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION, Component.translatable("screen.create_aerofreight.accept"),
                        b -> confirmEconomyAcceptance(menu.orders().get(index).order().economy(), () -> click(index))).bounds(cardX(column) + 75, actionY, 46, 18).build());
                if (menu.canManageStation()) {
                    addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION, Component.translatable("screen.create_aerofreight.delete_order")
                                    .withStyle(net.minecraft.ChatFormatting.RED),
                            b -> click(PlayerDispatchStationMenu.DELETE_ORDER_BUTTON_BASE + index))
                            .bounds(cardX(column) + 125, actionY, 48, 18).build());
                }
            }
            int selectorY = y + cardHeight();
            if (expandedOrder == index) {
                var selectable = selectablePlatforms();
                if (isWidgetVisible(selectorY + 24, 18)) {
                    addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION, Component.translatable("screen.create_aerofreight.platform_auto"),
                            b -> choosePlatform(index, -1))
                            .bounds(cardX(column) + 96, selectorY + 24, 76, 18).build());
                }
                for (int platformIndex = 0; platformIndex < selectable.size(); platformIndex++) {
                    final int number = selectable.get(platformIndex).number();
                    int platformRow = platformIndex / PLATFORMS_PER_ROW;
                    int columnOffset = platformIndex % PLATFORMS_PER_ROW;
                    int platformY = selectorY + 45 + platformRow * 20;
                    if (isWidgetVisible(platformY, 18)) {
                        addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION, Component.literal("#" + number),
                                b -> choosePlatform(index, number))
                                .bounds(cardX(column) + 5 + columnOffset * 42,
                                platformY, 39, 18).build());
                    }
                }
            }
        }
        int deliverY = topPos + orderActionBottom() - 20;
        Button deliver = addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION,
                Component.translatable("screen.create_aerofreight.deliver_order"), b -> click(100))
                .bounds(leftPos + 10, deliverY, 76, 20).build());
        deliver.active = !menu.deliverableOrders().isEmpty();
        if (deliver.active) deliver.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                Component.literal(menu.deliverableOrders().get(0).id())));
        likeButton = addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION,
                Component.translatable("screen.create_aerofreight.station_like").withStyle(net.minecraft.ChatFormatting.YELLOW),
                b -> StationStatisticsClient.like(menu, StationStatisticsClient.at(menu, menu.stationPos())))
                .bounds(leftPos + 210, deliverY, 76, 20).build());
        deliveryScroll = Math.max(0, Math.min(deliveryScroll, Math.max(0, extraDeliveryRows() - 2)));
        int first = 1 + deliveryScroll * 4;
        int end = Math.min(menu.deliverableOrders().size(), first + visibleDeliveryRows() * 4);
        for (int i = first; i < end; i++) {
            final int index = i;
            int row = (i - first) / 4;
            int column = (i - first) % 4;
            Button extra = addRenderableWidget(StationArtButton.builder(StationGuiType.PLAYER_STATION,
                    Component.translatable("screen.create_aerofreight.deliver_order"), b -> click(100 + index))
                    .bounds(leftPos + 10 + column * 88, topPos + deliveryGridTop() + row * 22, 84, 20).build());
            extra.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(menu.deliverableOrders().get(i).id())));
        }
    }

    private int cardX(int column) {
        return leftPos + CARD_LEFT + column * (CARD_WIDTH + CARD_GAP);
    }

    private int cardY(int row) {
        int y = topPos + CARD_TOP - orderScroll;
        for (int currentRow = 0; currentRow < row; currentRow++) {
            y += rowHeight(currentRow);
        }
        return y;
    }

    private int rowHeight(int row) {
        int cardHeight = expandedOrder >= 0 && row == expandedOrder / CARD_COLUMNS ? expandedHeight() : cardHeight();
        return cardHeight + ROW_GAP;
    }

    private int orderContentHeight(int rowCount) {
        if (rowCount <= 0) return 0;
        int contentHeight = 0;
        for (int row = 0; row < rowCount; row++) contentHeight += rowHeight(row);
        return contentHeight - ROW_GAP + 2 * CARD_VERTICAL_PADDING;
    }

    private boolean isWidgetVisible(int y, int height) {
        return y >= topPos + LIST_TOP && y + height <= topPos + LIST_BOTTOM;
    }

    public void onOrderSync(PlayerOrderSyncPayload payload) {
        if (!menu.stationPos().equals(payload.stationPos())) return;
        String selectedId = selectedOrder() < 0 ? "" : menu.orders().get(selectedOrder()).id();
        menu.updateOrdersSnapshot(payload.orders());
        if (channelButton != null) channelButton.setMessage(channelLabel());
        expandedOrder = Math.min(expandedOrder, menu.orders().size() - 1);
        selectedOrder = 0;
        for (int index = 0; index < menu.orders().size(); index++) {
            if (menu.orders().get(index).id().equals(selectedId)) {
                selectedOrder = index;
                break;
            }
        }
        if (!selectedId.equals(selectedMapOrderId())) resetOrderDetailsScroll();
        if (showOrderMap()) orderScroll = Math.clamp(orderScroll, 0, maxOrderScroll());
        rebuildWidgets();
    }

    private void toggleExpanded(int index) {
        selectOrderCard(index);
        highlightMapSelection();
        expandedOrder = expandedOrder == index ? -1 : index;
        orderScroll = 0;
        rebuildWidgets();
    }

    private java.util.List<PlayerStationData.PlatformView> selectablePlatforms() {
        return menu.platforms().stream().filter(platform -> platform.groupId() > 0 && platform.generate()).toList();
    }

    private void choosePlatform(int orderIndex, int platformNumber) {
        click(menu.platformButtonId(orderIndex, platformNumber));
    }

    private String orderRemaining(cn.blockforge.generated.createareofreight.StationWorldData.FreightOrder order) {
        long totalSeconds = (order.remainingTicks(minecraft.level.getGameTime()) + 19L) / 20L;
        return Component.translatable("screen.create_aerofreight.order_remaining", totalSeconds / 60L,
                String.format(java.util.Locale.ROOT, "%02d", totalSeconds % 60L)).getString();
    }

    private Component channelLabel() {
        return Component.translatable(menu.channelOpen()
                ? "screen.create_aerofreight.close_channel" : "screen.create_aerofreight.open_channel");
    }

    private void requestChannelToggle() {
        if (!menu.channelOpen()) {
            click(903);
            return;
        }
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            minecraft.setScreen(this);
            if (confirmed) click(903);
        }, Component.translatable("screen.create_aerofreight.close_channel_confirm_title"),
                Component.translatable("screen.create_aerofreight.close_channel_confirm_message"),
                Component.translatable("screen.create_aerofreight.close_channel_confirm_yes"),
                Component.translatable("gui.cancel")));
    }

    private void requestPlatformCargoClear() {
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            minecraft.setScreen(this);
            if (confirmed) click(PlayerDispatchStationMenu.CLEAR_PLATFORM_CARGO_BUTTON);
        }, Component.translatable("screen.create_aerofreight.clear_platform_cargo_confirm_title"),
                Component.translatable("screen.create_aerofreight.clear_player_platform_cargo_confirm_message"),
                Component.translatable("screen.create_aerofreight.clear_platform_cargo_confirm_yes"),
                Component.translatable("gui.cancel")));
    }

    private void click(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        artPartialTick = partialTick;
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF01A2026);
        int panelBottom = menu.mode() == PlayerDispatchStationMenu.MODE_ORDERS ? imageHeight - 6 : 348;
        graphics.fill(leftPos + 8, topPos + 32, leftPos + imageWidth - 8, topPos + panelBottom, 0xFF28343A);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, 0xFF4E9F69);
        graphics.hLine(leftPos + 8, leftPos + imageWidth - 8, topPos + 30, 0xFF4E9F69);
        guiTheme().blit(graphics, StationGuiSprites.PLAYER_BACKGROUND, leftPos, topPos, imageWidth, imageHeight);
        StationGuiExtensions.render(StationGuiLayer.BACKGROUND, artContext(), graphics,
                mouseX, mouseY, partialTick);
        if (menu.mode() == PlayerDispatchStationMenu.MODE_ORDERS) renderOrders(graphics);
        else if (menu.mode() == PlayerDispatchStationMenu.MODE_FRIENDS) renderFriends(graphics);
        else renderSubmissions(graphics);
        StationGuiExtensions.render(StationGuiLayer.CONTENT, artContext(), graphics,
                mouseX, mouseY, partialTick);
    }

    private void renderOrders(GuiGraphics graphics) {
        java.util.List<RewardDisplay.RewardIcon> renderedRewardIcons = new java.util.ArrayList<>();
        guiTheme().draw(graphics, font, Component.translatable("screen.create_aerofreight.player_order_count", menu.orders().size(), PlayerStationData.MAX_GENERATED_ORDERS),
                leftPos + 12, topPos + 36, 0xFFB9D6D0);
        String generation = menu.generate()
                ? Component.translatable("screen.create_aerofreight.next_player_order", menu.generationSeconds() / 60,
                String.format(java.util.Locale.ROOT, "%02d", menu.generationSeconds() % 60)).getString()
                : Component.translatable("screen.create_aerofreight.player_generation_off").getString();
        drawFittedRight(graphics, generation, leftPos + imageWidth - 14, topPos + 36, 174, 0xFFFFD45C);

        int rowCount = (menu.orders().size() + CARD_COLUMNS - 1) / CARD_COLUMNS;
        graphics.enableScissor(scissorStart(leftPos + 8), scissorStart(topPos + LIST_TOP),
                scissorEnd(leftPos + imageWidth - 8), scissorEnd(topPos + LIST_BOTTOM));
        var destinationColors = OrderDestinationColors.forDestinations(
                menu.orders().stream().map(orderView -> orderView.order().destination()).toList());
        for (int i = 0; i < menu.orders().size(); i++) {
            int row = i / CARD_COLUMNS;
            int column = i % CARD_COLUMNS;
            int x = cardX(column);
            int y = cardY(row);
            int height = expandedOrder == i ? expandedHeight() : cardHeight();
            if (y + height + CARD_VERTICAL_PADDING <= topPos + LIST_TOP
                    || y - CARD_VERTICAL_PADDING >= topPos + LIST_BOTTOM) continue;
            var order = menu.orders().get(i).order();
            int destinationColor = destinationColors.getOrDefault(order.destination(),
                    OrderDestinationColors.borderColor(order.destination()));
            boolean selected = i == selectedOrder();
            guiTheme().orderCard(graphics, StationGuiSprites.PLAYER_CARD, x, y, CARD_WIDTH, height,
                    destinationColor, selected, (i & 1) != 0, 0xFF35444A, destinationColor);
            Component orderTitle = Component.literal(order.id() + "  ")
                    .append(guiTheme().orderType(OrderTypeDisplay.component(order.orderType())));
            int orderIconOffset = drawIcon(graphics, StationGuiIconKind.ORDER_TYPE, order.orderType(), x + 6, y + 4);
            drawStationOrderTitle(graphics, orderTitle, order, x + 6 + orderIconOffset, y + 6,
                    CARD_WIDTH - 12 - orderIconOffset, selected, menu.isReturnOrder(order.destination()));
            int cargoIconOffset = drawIcon(graphics, StationGuiIconKind.CARGO_TYPE, order.cargoType(), x + 6, y + 16);
            drawOrderCardText(graphics, (order.animalRequirement() == null ? Component.translatable("screen.create_aerofreight.cargo_type", DefaultFreightDisplay.cargo(order.cargoType()))
                    : AnimalOrderPreview.summary(order.animalRequirement(), font, CARD_WIDTH - 12 - cargoIconOffset)).getString(),
                    x + 6 + cargoIconOffset, y + 18, CARD_WIDTH - 12 - cargoIconOffset, 0xFFD5E0E0, false);
            if (!order.animalOrder()) drawOrderCardText(graphics, Component.translatable("screen.create_aerofreight.size", order.width(), order.height(), order.length()).getString(),
                    x + 6, y + 31, 78, 0xFFD5E0E0, false);
            String deliveryLimit = order.express()
                    ? Component.translatable("screen.create_aerofreight.deadline_minutes",
                    (order.timeLimitTicks() + 1199L) / 1200L).getString()
                    : Component.translatable("screen.create_aerofreight.permanent").getString();
            drawOrderCardText(graphics, deliveryLimit, x + CARD_WIDTH - 90, y + 31, 84, 0xFFD5E0E0, true);
            drawOrderDestination(graphics,
                    cn.blockforge.generated.createareofreight.BuiltinFreightNames.stationComponent(order.destinationName()),
                    order.destination(), x + 6, y + 44, CARD_WIDTH - 12, 0xFFB9D6D0);
            int rewardIconOffset = drawIcon(graphics, StationGuiIconKind.REWARD_POOL, order.rewardPool(), x + 6, y + 55);
            if (order.rewardPreviewTotal() > 0) renderedRewardIcons.addAll(drawOrderRewards(graphics, x + 6 + rewardIconOffset, y + 57,
                    order.rewardPreview(), order.rewardPreviewTotal(), order.id(), order.createdAt(),
                    CARD_WIDTH - 12 - rewardIconOffset, topPos + LIST_TOP, topPos + LIST_BOTTOM));
            if (order.economy().present()) CurrencyOrderDisplay.draw(this, graphics, order.economy(), x + 6,
                    y + (order.rewardPreviewTotal() > 0 ? 76 : 59), CARD_WIDTH - 12, false);
            drawOrderCardText(graphics, Component.translatable("screen.create_aerofreight.distance", order.distanceBlocks()).getString(),
                    x + 6, y + 76 + economyExtra(), 80, 0xFFB9D6D0, false);
            drawOrderCardText(graphics, orderRemaining(order), x + CARD_WIDTH - 86, y + 76 + economyExtra(), 80, 0xFFFFD45C, true);
            int assigned = menu.assignedPlatformNumber(i);
            String platform = assigned > 0 ? platformDescription(assigned) : Component.translatable("screen.create_aerofreight.platform_auto_value").getString();
            if (!order.animalOrder()) drawOrderCardText(graphics, platform, x + 6, y + 89 + economyExtra(), CARD_WIDTH - 12, 0xFF9ED8A6, false);
            if (expandedOrder == i) {
                guiTheme().draw(graphics, font, Component.translatable("screen.create_aerofreight.platform_select_hint"),
                        x + 6, y + cardHeight() + 7, 0xFFB9D6D0);
                // 具体的平台名称、尺寸和编号已经显示在卡片的“平台”摘要行；此处只保留选择按钮，避免文字互相覆盖。
            }
        }
        graphics.disableScissor();
        rewardIcons = java.util.List.copyOf(renderedRewardIcons);
        drawOrderScrollBar(graphics, rowCount);
        renderStationStatistics(graphics);
        drawOwnerBar(graphics);
    }

    private void drawOrderScrollBar(GuiGraphics graphics, int rowCount) {
        int contentHeight = orderContentHeight(rowCount);
        int viewportHeight = LIST_BOTTOM - LIST_TOP;
        if (contentHeight <= viewportHeight) return;
        int x = leftPos + imageWidth - 6;
        int y = topPos + LIST_TOP;
        int maxScroll = contentHeight - viewportHeight;
        graphics.fill(x, y, x + 4, topPos + LIST_BOTTOM, 0xFF344248);
        guiTheme().blit(graphics, StationGuiSprites.PLAYER_SCROLLBAR_TRACK, x, y, 4, viewportHeight);
        int thumbHeight = Math.max(20, viewportHeight * viewportHeight / contentHeight);
        int thumbY = y + (viewportHeight - thumbHeight) * orderScroll / maxScroll;
        graphics.fill(x, thumbY, x + 4, thumbY + thumbHeight, 0xFFB9D6D0);
        guiTheme().blit(graphics, StationGuiSprites.PLAYER_SCROLLBAR_THUMB, x, thumbY, 4, thumbHeight);
        registerScrollbar(x - 2, y, 8, viewportHeight, thumbHeight, orderScroll, maxScroll, value -> {
            orderScroll = value; rebuildWidgets();
        });
    }

    private int drawIcon(GuiGraphics graphics, StationGuiIconKind kind, String value, int x, int y) {
        var icon = StationGuiExtensions.icon(kind, value);
        if (icon.isEmpty()) return 0;
        graphics.blitSprite(icon.get(), x, y, 12, 12);
        return 15;
    }

    private int selectedOrder() {
        if (menu.orders().isEmpty()) return -1;
        selectedOrder = Math.max(0, Math.min(selectedOrder, menu.orders().size() - 1));
        return selectedOrder;
    }

    @Override
    protected cn.blockforge.generated.createareofreight.StationWorldData.FreightOrder selectedFreightOrder() {
        int selected = selectedOrder();
        return selected < 0 ? null : menu.orders().get(selected).order();
    }

    private int extraDeliveryRows() { return (Math.max(0, menu.deliverableOrders().size() - 1) + 3) / 4; }
    private int visibleDeliveryRows() { return Math.min(2, extraDeliveryRows()); }
    private int orderActionBottom() { return ORDER_ACTION_BOTTOM + visibleDeliveryRows() * 22; }
    private int deliveryGridTop() { return ORDER_ACTION_BOTTOM - 24; }

    private void renderStationStatistics(GuiGraphics graphics) {
        var statistics = StationStatisticsClient.at(menu, menu.stationPos());
        int y = topPos + orderActionBottom() - 14;
        drawFitted(graphics, Component.translatable("screen.create_aerofreight.station_total_deliveries",
                statistics == null ? "—" : Long.toString(statistics.deliveries())).getString(),
                leftPos + 92, y, 112, FreightGuiTheme.DELIVERIES_TEXT);
        drawFitted(graphics, Component.translatable("screen.create_aerofreight.station_total_likes",
                statistics == null ? "—" : Long.toString(statistics.likes())).getString(),
                leftPos + 292, y, 78, FreightGuiTheme.LIKES_TEXT);
        if (likeButton != null) {
            likeButton.active = StationStatisticsClient.canLike(menu, statistics);
            likeButton.setMessage(StationStatisticsClient.likeLabel(menu, false).copy().withStyle(net.minecraft.ChatFormatting.YELLOW));
            likeButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(StationStatisticsClient.likeTooltip(menu, statistics)));
        }
        if (extraDeliveryRows() > 2) drawPanelScrollBar(graphics, leftPos + imageWidth - 13,
                topPos + deliveryGridTop(), visibleDeliveryRows() * 22 - 2, extraDeliveryRows(), visibleDeliveryRows(),
                deliveryScroll, value -> { deliveryScroll = value; rebuildWidgets(); });
    }

    private StationGuiContext artContext() {
        StationGuiPage page = menu.mode() == PlayerDispatchStationMenu.MODE_ORDERS
                ? StationGuiPage.ORDERS
                : menu.mode() == PlayerDispatchStationMenu.MODE_FRIENDS
                ? StationGuiPage.FRIENDS : StationGuiPage.SUBMISSIONS;
        return new StationGuiContext(StationGuiType.PLAYER_STATION, page,
                leftPos, topPos, imageWidth, imageHeight, menu.stationPos(), menu.orders().size(),
                menu.canManageStation());
    }

    private String platformDescription(int number) {
        PlayerStationData.PlatformView platform = menu.platforms().stream()
                .filter(candidate -> candidate.number() == number).findFirst().orElse(null);
        if (platform == null) return Component.translatable("screen.create_aerofreight.platform_missing", number).getString();
        int minX = platform.positions().stream().mapToInt(pos -> pos.getX()).min().orElse(0);
        int maxX = platform.positions().stream().mapToInt(pos -> pos.getX()).max().orElse(0);
        int minZ = platform.positions().stream().mapToInt(pos -> pos.getZ()).min().orElse(0);
        int maxZ = platform.positions().stream().mapToInt(pos -> pos.getZ()).max().orElse(0);
        String name = menu.groups().stream().filter(group -> group.id() == platform.groupId())
                .map(group -> cn.blockforge.generated.createareofreight.BuiltinFreightNames.platformComponent(group.name(), group.defaultName()).getString())
                .findFirst().orElse(Component.translatable("screen.create_aerofreight.platform_ungrouped").getString());
        return Component.translatable("screen.create_aerofreight.platform_info",
                name,
                maxX - minX + 1, maxZ - minZ + 1, number).getString();
    }

    private void renderFriends(GuiGraphics graphics) {
        guiTheme().draw(graphics, font, Component.translatable("screen.create_aerofreight.friend_stations"), leftPos + 16, topPos + 40, 0xFFB9D6D0);
        if (menu.friends().isEmpty()) {
            guiTheme().draw(graphics, font, Component.translatable("screen.create_aerofreight.friend_empty"), leftPos + 24, topPos + 84, 0xFFD5E0E0);
            return;
        }
        int first = Math.max(0, Math.min(menu.friends().size(), orderScroll / 24));
        int visible = Math.min(menu.friends().size(), first + 10);
        for (int i = first; i < visible; i++) {
            var friend = menu.friends().get(i);
            int y = topPos + 72 + (i - first) * 24;
            String description = Component.translatable("screen.create_aerofreight.friend_station_entry",
                    friend.ownerName(), friend.position().getX(), friend.position().getY(), friend.position().getZ(),
                    friend.distance()).getString();
            drawFitted(graphics, description, leftPos + 18, y + 5, 276,
                    friend.active() ? 0xFF9ED8A6 : 0xFFD5E0E0);
        }
        int maximum = Math.max(0, menu.friends().size() - 10);
        if (maximum > 0) {
            int x = leftPos + imageWidth - 6, y = topPos + 72;
            int thumb = cn.blockforge.generated.createareofreight.client.ui.ScrollbarDrag.thumb(240, 10, menu.friends().size(), 20);
            int thumbY = y + (240 - thumb) * first / maximum;
            graphics.fill(x, y, x + 4, y + 240, 0xFF344248);
            graphics.fill(x, thumbY, x + 4, thumbY + thumb, 0xFFB9D6D0);
            guiTheme().blit(graphics, FreightGuiTheme.TRACK, x, y, 4, 240);
            guiTheme().blit(graphics, FreightGuiTheme.THUMB, x, thumbY, 4, thumb);
            registerScrollbar(x - 2, y, 8, 240, thumb, first, maximum, value -> {
                orderScroll = value * 24; rebuildWidgets();
            });
        }
    }

    private void renderSubmissions(GuiGraphics graphics) {
        guiTheme().draw(graphics, font, Component.translatable("screen.create_aerofreight.submission_history"), leftPos + 16, topPos + 40, 0xFFB9D6D0);
        int y = topPos + 58;
        for (var submission : menu.submissions().stream()
                .sorted(Comparator.comparingLong(PlayerStationData.SubmissionView::realTimeMillis).reversed())
                .toList()) {
            String submittedAt = submission.hasRealTime()
                    ? SUBMISSION_TIME_FORMAT.format(Instant.ofEpochMilli(submission.realTimeMillis()))
                    : Component.translatable("screen.create_aerofreight.submission_time_unknown").getString();
            guiTheme().draw(graphics, font, Component.translatable("screen.create_aerofreight.submission_entry",
                    submission.name(), submittedAt), leftPos + 24, y, 0xFFD5E0E0);
            y += 14;
            if (y > topPos + 310) break;
        }
        drawOwnerBar(graphics);
    }

    private void drawOwnerBar(GuiGraphics graphics) {
        String owner = Component.translatable("screen.create_aerofreight.bound_player", menu.stationOwnerName()).getString();
        int width = font.width(owner);
        int x = leftPos + (imageWidth - width) / 2;
        int ownerTop = menu.mode() == PlayerDispatchStationMenu.MODE_ORDERS ? orderActionBottom() + 4 : 328;
        guiTheme().panel(graphics, FreightGuiTheme.PANEL, leftPos + 8, topPos + ownerTop,
                imageWidth - 16, 20, 0xFF1E292E, 0xFF4E9F69);
        guiTheme().draw(graphics, font, owner, x, topPos + ownerTop + 6, 0xFFD9E3E2);
    }

    private void drawFitted(GuiGraphics graphics, String text, int x, int y, int maxWidth, int color) {
        int width = font.width(text);
        if (width <= maxWidth) {
            guiTheme().draw(graphics, font, text, x, y, color);
            return;
        }
        graphics.pose().pushPose();
        float scale = (float) maxWidth / width;
        graphics.pose().translate(x, y + font.lineHeight * (1 - scale) / 2, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        guiTheme().draw(graphics, font, text, 0, 0, color);
        graphics.pose().popPose();
    }

    private void drawFittedRight(GuiGraphics graphics, String text, int rightX, int y, int maxWidth, int color) {
        int width = font.width(text);
        float scale = width <= maxWidth ? 1.0F : (float) maxWidth / width;
        graphics.pose().pushPose();
        graphics.pose().translate(rightX - width * scale, y + font.lineHeight * (1 - scale) / 2, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        guiTheme().draw(graphics, font, text, 0, 0, color);
        graphics.pose().popPose();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (hasRewardDetails()) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        double interfaceMouseX = toInterface(mouseX);
        double interfaceMouseY = toInterface(mouseY);
        if (menu.mode() == PlayerDispatchStationMenu.MODE_ORDERS && extraDeliveryRows() > 2
                && interfaceMouseX >= leftPos + 10 && interfaceMouseX < leftPos + imageWidth - 8
                && interfaceMouseY >= topPos + deliveryGridTop()
                && interfaceMouseY < topPos + orderActionBottom() - 24) {
            deliveryScroll = Math.max(0, Math.min(extraDeliveryRows() - 2, deliveryScroll - (int) Math.signum(scrollY)));
            rebuildWidgets();
            return true;
        }
        if (menu.mode() == PlayerDispatchStationMenu.MODE_FRIENDS
                && interfaceMouseX >= leftPos + 8 && interfaceMouseX < leftPos + imageWidth - 8
                && interfaceMouseY >= topPos + LIST_TOP && interfaceMouseY < topPos + LIST_BOTTOM) {
            int maxScroll = Math.max(0, menu.friends().size() * 24 - 240);
            orderScroll = Math.max(0, Math.min(maxScroll, orderScroll - (int) Math.signum(scrollY) * 24));
            rebuildWidgets();
            return true;
        }
        if (menu.mode() == PlayerDispatchStationMenu.MODE_ORDERS
                && interfaceMouseX >= leftPos + 8 && interfaceMouseX < leftPos + imageWidth - 8
                && interfaceMouseY >= topPos + LIST_TOP && interfaceMouseY < topPos + LIST_BOTTOM) {
            orderScroll = Math.clamp(orderScroll - (int) Math.signum(scrollY) * 24, 0, maxOrderScroll());
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (handleRewardDetailsClick(mouseX, mouseY, button)) return true;
        if (handleScrollbarClick(mouseX, mouseY, button)) return true;
        if (menu.mode() != PlayerDispatchStationMenu.MODE_ORDERS)
            return super.mouseClicked(mouseX, mouseY, button);
        double x = toInterface(mouseX);
        double y = toInterface(mouseY);
        boolean selected = false;
        if (button == 0 && x >= leftPos + CARD_LEFT && x < leftPos + imageWidth - 10
                && y >= topPos + LIST_TOP && y < topPos + LIST_BOTTOM) {
            int localX = (int) x - leftPos - CARD_LEFT;
            int column = localX / (CARD_WIDTH + CARD_GAP);
            if (column >= 0 && column < CARD_COLUMNS && localX % (CARD_WIDTH + CARD_GAP) < CARD_WIDTH) {
                int contentY = (int) y - topPos - LIST_TOP + orderScroll;
                int rowTop = 0;
                int rowCount = (menu.orders().size() + CARD_COLUMNS - 1) / CARD_COLUMNS;
                for (int row = 0; row < rowCount; row++) {
                    int rowHeight = rowHeight(row);
                    int index = row * CARD_COLUMNS + column;
                    int cardHeight = index == expandedOrder ? expandedHeight() : cardHeight();
                    if (contentY >= rowTop && contentY < rowTop + cardHeight + 2 * CARD_VERTICAL_PADDING) {
                        if (index < menu.orders().size()) {
                            selectOrderCard(index);
                            highlightMapSelection();
                            selected = true;
                        }
                        break;
                    }
                    rowTop += rowHeight;
                }
            }
        }
        // 先记录卡片选择，再让容器基类处理卡片上的平台、接取和删除按钮。
        return super.mouseClicked(mouseX, mouseY, button) || selected;
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // 订单数量已在面板中显示，不再绘制重复的菜单标题。
        graphics.pose().pushPose();
        graphics.pose().translate(-leftPos, -topPos, 0.0F);
        guiTheme().blit(graphics, StationGuiSprites.PLAYER_FOREGROUND, leftPos, topPos, imageWidth, imageHeight);
        StationGuiExtensions.render(StationGuiLayer.FOREGROUND, artContext(), graphics,
                mouseX, mouseY, artPartialTick);
        graphics.pose().popPose();
    }

    @Override
    protected void renderCustomTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (menu.mode() == PlayerDispatchStationMenu.MODE_ORDERS
                && mouseY >= topPos + orderActionBottom() - 20 && mouseY < topPos + orderActionBottom()) {
            var statistics = StationStatisticsClient.at(menu, menu.stationPos());
            if (statistics != null && mouseX >= leftPos + 92 && mouseX < leftPos + 204) {
                graphics.renderTooltip(font, Component.translatable("screen.create_aerofreight.station_total_deliveries",
                        statistics.deliveries()), mouseX, mouseY);
                return;
            }
            if (statistics != null && mouseX >= leftPos + 292 && mouseX < leftPos + 370) {
                graphics.renderTooltip(font, Component.translatable("screen.create_aerofreight.station_total_likes",
                        statistics.likes()), mouseX, mouseY);
                return;
            }
        }
        if (menu.mode() != PlayerDispatchStationMenu.MODE_ORDERS
                || mouseX < leftPos + 8 || mouseX >= leftPos + imageWidth - 8
                || mouseY < topPos + LIST_TOP || mouseY >= topPos + LIST_BOTTOM) return;
        if (renderOrderTextTooltip(graphics, mouseX, mouseY)) return;
        RewardDisplay.renderTooltipIfHovered(graphics, font, mouseX, mouseY, rewardIcons);
    }
}
