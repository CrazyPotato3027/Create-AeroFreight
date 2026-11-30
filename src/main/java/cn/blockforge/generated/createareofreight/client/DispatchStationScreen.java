// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.OrderDestinationColors;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.block.DispatchStationMenu;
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
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static cn.blockforge.generated.createareofreight.client.FreightGuiTheme.CARD_VERTICAL_PADDING;

/** 配送站订单可视化面板。 */
public final class DispatchStationScreen extends StationOrderScreen<DispatchStationMenu> {
    private static final int CARD_TOP = 32;
    private static final int CARD_HEIGHT = 126;
    private static final int CARD_GAP = 4;
    private static final int CARD_LEFT = 10;
    private static final int CARD_WIDTH = 178;
    private static final int CARD_COLUMNS = 2;
    private static final int BUTTON_WIDTH = 64;
    private static final int ORDER_ACTION_WIDTH = 80;
    private static final int ORDER_ACTION_HEIGHT = 18;
    private static final int ORDER_VIEW_TOP = CARD_TOP - CARD_VERTICAL_PADDING;
    /** 两行订单卡片，始终完整展示四个订单。 */
    private static final int ORDER_VIEW_BOTTOM = 292;
    private static final int DELIVERY_TOP = ORDER_VIEW_BOTTOM + 8;
    private static final int DELIVERY_COLUMNS = 3;
    private static final int DELIVERY_ROW_HEIGHT = 22;
    private int cardHeight() {
        return CARD_HEIGHT + (menu.orders().stream().anyMatch(order -> order.economy().present())
                ? CurrencyOrderDisplay.EXTRA_HEIGHT : 0);
    }
    private int rowHeight() { return cardHeight() + 2 * CARD_VERTICAL_PADDING + 2; }
    private int orderScroll;
    private int deliveryScroll;
    private int selectedOrder;
    private float artPartialTick;
    private java.util.List<RewardDisplay.RewardIcon> rewardIcons = java.util.List.of();

    public DispatchStationScreen(DispatchStationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 380;
        imageHeight = DELIVERY_TOP + visibleDeliveryRows() * DELIVERY_ROW_HEIGHT + 4;
    }

    @Override protected net.minecraft.core.BlockPos mapStation() { return menu.stationPos(); }
    @Override protected StationGuiType mapStationType() { return StationGuiType.WILD_STATION; }
    @Override protected java.util.List<StationWorldData.FreightOrder> mapOrders() { return menu.orders(); }
    @Override protected java.util.List<AcceptedOrderMapPoints> acceptedMapPoints() { return menu.acceptedMapPoints(); }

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
            int top = ORDER_VIEW_TOP + index / CARD_COLUMNS * rowHeight();
            int bottom = top + cardHeight() + 2 * CARD_VERTICAL_PADDING;
            if (top - orderScroll < ORDER_VIEW_TOP) orderScroll = top - ORDER_VIEW_TOP;
            else if (bottom - orderScroll > ORDER_VIEW_BOTTOM) orderScroll = bottom - ORDER_VIEW_BOTTOM;
            orderScroll = Math.clamp(orderScroll, 0, maxOrderScroll());
            return;
        }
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
        addRenderableWidget(StationArtButton.builder(StationGuiType.WILD_STATION, Component.translatable("screen.create_aerofreight.my_orders"),
                        button -> click(DispatchStationMenu.MY_ORDERS_BUTTON))
                .bounds(leftPos + 288, topPos + 6, 82, 20).build());
        addRenderableWidget(StationArtButton.builder(StationGuiType.WILD_STATION, Component.translatable("screen.create_aerofreight.clear_platform_cargo"),
                        button -> click(DispatchStationMenu.CLEAR_PLATFORM_CARGO_BUTTON))
                .bounds(leftPos + 10, topPos + DELIVERY_TOP, 116, 20).build());
        for (int i = 0; i < menu.orders().size(); i++) {
            final int orderIndex = i;
            int column = i % CARD_COLUMNS;
            int row = i / CARD_COLUMNS;
            int x = leftPos + CARD_LEFT + column * (CARD_WIDTH + 4);
            int y = topPos + CARD_TOP + row * rowHeight() - orderScroll;
            int actionY = y + cardHeight() - ORDER_ACTION_HEIGHT - 5;
            if (actionY < topPos + ORDER_VIEW_TOP
                    || actionY + ORDER_ACTION_HEIGHT > topPos + ORDER_VIEW_BOTTOM) continue;
            addRenderableWidget(StationArtButton.builder(StationGuiType.WILD_STATION, Component.translatable("screen.create_aerofreight.accept"),
                    button -> confirmEconomyAcceptance(menu.orders().get(orderIndex).economy(), () -> click(orderIndex)))
                    .bounds(x + 6, actionY, ORDER_ACTION_WIDTH, ORDER_ACTION_HEIGHT).build());
            addRenderableWidget(StationArtButton.builder(StationGuiType.WILD_STATION, Component.translatable("screen.create_aerofreight.delete_order")
                            .withStyle(net.minecraft.ChatFormatting.RED),
                    button -> click(DispatchStationMenu.DELETE_ORDER_BUTTON_BASE + orderIndex))
                    .bounds(x + 92, actionY, ORDER_ACTION_WIDTH, ORDER_ACTION_HEIGHT).build());
        }
        int first = deliveryScroll * DELIVERY_COLUMNS;
        int end = Math.min(menu.deliverableOrders().size(), first + visibleDeliveryRows() * DELIVERY_COLUMNS);
        for (int i = first; i < end; i++) {
            final int deliveryIndex = i;
            int row = (i - first) / DELIVERY_COLUMNS;
            int column = (i - first) % DELIVERY_COLUMNS;
            var deliver = addRenderableWidget(StationArtButton.builder(StationGuiType.WILD_STATION, Component.translatable("screen.create_aerofreight.deliver_order"),
                    button -> click(100 + deliveryIndex))
                    .bounds(leftPos + 166 + column * (BUTTON_WIDTH + 4),
                            topPos + DELIVERY_TOP + row * DELIVERY_ROW_HEIGHT, BUTTON_WIDTH, 20).build());
            deliver.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(menu.deliverableOrders().get(i).id())));
        }
    }

    private int deliveryRows() {
        return (menu.deliverableOrders().size() + DELIVERY_COLUMNS - 1) / DELIVERY_COLUMNS;
    }

    private int visibleDeliveryRows() { return Math.clamp(deliveryRows(), 1, 2); }

    @Override
    protected void rebuildWidgets() {
        clearWidgets();
        init();
    }

    private void click(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private int orderContentHeight() {
        int rowCount = (menu.orders().size() + CARD_COLUMNS - 1) / CARD_COLUMNS;
        return rowCount == 0 ? 0 : rowCount * rowHeight() - 2;
    }

    private int maxOrderScroll() {
        return Math.max(0, orderContentHeight() - (ORDER_VIEW_BOTTOM - ORDER_VIEW_TOP));
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        artPartialTick = partialTick;
        java.util.List<RewardDisplay.RewardIcon> renderedRewardIcons = new java.util.ArrayList<>();
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF01A2026);
        graphics.fill(leftPos + 8, topPos + 28, leftPos + imageWidth - 8, topPos + ORDER_VIEW_BOTTOM + 4, 0xFF28343A);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, 0xFFB67B3C);
        graphics.hLine(leftPos + 8, leftPos + imageWidth - 8, topPos + 27, 0xFFB67B3C);
        guiTheme().blit(graphics, StationGuiSprites.WILD_BACKGROUND, leftPos, topPos, imageWidth, imageHeight);
        StationGuiExtensions.render(StationGuiLayer.BACKGROUND, artContext(), graphics,
                mouseX, mouseY, partialTick);
        graphics.enableScissor(scissorStart(leftPos + 8), scissorStart(topPos + ORDER_VIEW_TOP),
                scissorEnd(leftPos + imageWidth - 8), scissorEnd(topPos + ORDER_VIEW_BOTTOM));
        var destinationColors = OrderDestinationColors.forDestinations(
                menu.orders().stream().map(StationWorldData.FreightOrder::destination).toList());

        for (int i = 0; i < menu.orders().size(); i++) {
            StationWorldData.FreightOrder order = menu.orders().get(i);
            int column = i % CARD_COLUMNS;
            int row = i / CARD_COLUMNS;
            int x = leftPos + CARD_LEFT + column * (CARD_WIDTH + 4);
            int y = topPos + CARD_TOP + row * rowHeight() - orderScroll;
            if (y + cardHeight() + CARD_VERTICAL_PADDING <= topPos + ORDER_VIEW_TOP
                    || y - CARD_VERTICAL_PADDING >= topPos + ORDER_VIEW_BOTTOM) continue;
            int destinationColor = destinationColors.getOrDefault(order.destination(),
                    OrderDestinationColors.borderColor(order.destination()));
            boolean selected = i == selectedOrder();
            guiTheme().orderCard(graphics, StationGuiSprites.WILD_CARD, x, y, CARD_WIDTH, cardHeight(),
                    destinationColor, selected, (i & 1) != 0, 0xFF35444A, destinationColor);
            int orderIconOffset = drawIcon(graphics, StationGuiIconKind.ORDER_TYPE, order.orderType(), x + 6, y + 4);
            drawStationOrderTitle(graphics,
                    Component.literal(order.id() + "  ").append(guiTheme().orderType(OrderTypeDisplay.component(order.orderType()))),
                    order, x + 6 + orderIconOffset, y + 6, CARD_WIDTH - 12 - orderIconOffset, selected,
                    menu.isReturnOrder(order.destination()));
            int cargoIconOffset = drawIcon(graphics, StationGuiIconKind.CARGO_TYPE, order.cargoType(), x + 6, y + 17);
            drawOrderCardText(graphics, (order.animalRequirement() == null ? Component.translatable("screen.create_aerofreight.cargo_type", DefaultFreightDisplay.cargo(order.cargoType()))
                    : AnimalOrderPreview.summary(order.animalRequirement(), font, CARD_WIDTH - 12 - cargoIconOffset)).getString(),
                    x + 6 + cargoIconOffset, y + 19, CARD_WIDTH - 12 - cargoIconOffset, 0xFFD5E0E0, false);
            if (!order.animalOrder()) drawOrderCardText(graphics, Component.translatable("screen.create_aerofreight.size",
                    order.width(), order.height(), order.length()).getString(),
                    x + 6, y + 32, CARD_WIDTH - 12, 0xFFD5E0E0, false);
            String deliveryLimit = order.express()
                    ? Component.translatable("screen.create_aerofreight.deadline_minutes",
                    (order.timeLimitTicks() + 1199L) / 1200L).getString()
                    : Component.translatable("screen.create_aerofreight.permanent").getString();
            drawOrderCardText(graphics, deliveryLimit, x + 6, y + 45, CARD_WIDTH - 12, 0xFFD5E0E0, false);
            drawOrderDestination(graphics,
                    cn.blockforge.generated.createareofreight.BuiltinFreightNames.stationComponent(order.destinationName()),
                    order.destination(), x + 6, y + 58, CARD_WIDTH - 12, 0xFFB9D6D0);
            drawOrderCardText(graphics, Component.translatable("screen.create_aerofreight.distance", order.distanceBlocks()).getString(),
                    x + 6, y + 71, 80, 0xFFB9D6D0, false);
            drawOrderCardText(graphics, orderRemaining(order), x + 92, y + 71, 80, 0xFFFFD45C, true);
            int rewardIconOffset = drawIcon(graphics, StationGuiIconKind.REWARD_POOL, order.rewardPool(), x + 6, y + 82);
            if (order.rewardPreviewTotal() > 0) renderedRewardIcons.addAll(drawOrderRewards(graphics, x + 6 + rewardIconOffset, y + 84,
                    order.rewardPreview(), order.rewardPreviewTotal(), order.id(), order.createdAt(),
                    CARD_WIDTH - 12 - rewardIconOffset, topPos + ORDER_VIEW_TOP, topPos + ORDER_VIEW_BOTTOM));
            if (order.economy().present()) CurrencyOrderDisplay.draw(this, graphics, order.economy(), x + 6,
                    y + (order.rewardPreviewTotal() > 0 ? 103 : 86), CARD_WIDTH - 12, false);
        }
        graphics.disableScissor();
        rewardIcons = java.util.List.copyOf(renderedRewardIcons);
        drawScrollBar(graphics, leftPos + imageWidth - 6, topPos + ORDER_VIEW_TOP,
                ORDER_VIEW_BOTTOM - ORDER_VIEW_TOP, orderContentHeight(),
                orderScroll, maxOrderScroll());
        drawPanelScrollBar(graphics, leftPos + imageWidth - 9, topPos + DELIVERY_TOP,
                visibleDeliveryRows() * DELIVERY_ROW_HEIGHT - 2, deliveryRows(), visibleDeliveryRows(),
                deliveryScroll, value -> { deliveryScroll = value; rebuildWidgets(); });
        StationGuiExtensions.render(StationGuiLayer.CONTENT, artContext(), graphics,
                mouseX, mouseY, partialTick);
    }

    private void drawScrollBar(GuiGraphics graphics, int x, int y, int height, int contentHeight,
                               int scroll, int maxScroll) {
        if (maxScroll <= 0) return;
        graphics.fill(x, y, x + 4, y + height, 0xFF344248);
        guiTheme().blit(graphics, StationGuiSprites.WILD_SCROLLBAR_TRACK, x, y, 4, height);
        int thumbHeight = Math.max(18, height * height / Math.max(height, contentHeight));
        int thumbY = y + (height - thumbHeight) * scroll / maxScroll;
        graphics.fill(x, thumbY, x + 4, thumbY + thumbHeight, 0xFFB9D6D0);
        guiTheme().blit(graphics, StationGuiSprites.WILD_SCROLLBAR_THUMB, x, thumbY, 4, thumbHeight);
        registerScrollbar(x - 2, y, 8, height, thumbHeight, scroll, maxScroll, value -> {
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
    protected StationWorldData.FreightOrder selectedFreightOrder() {
        int selected = selectedOrder();
        return selected < 0 ? null : menu.orders().get(selected);
    }

    private StationGuiContext artContext() {
        return new StationGuiContext(StationGuiType.WILD_STATION, StationGuiPage.ORDERS,
                leftPos, topPos, imageWidth, imageHeight, menu.stationPos(), menu.orders().size(), true);
    }

    private String orderRemaining(StationWorldData.FreightOrder order) {
        long totalSeconds = (order.remainingTicks(minecraft.level.getGameTime()) + 19L) / 20L;
        return Component.translatable("screen.create_aerofreight.order_remaining", totalSeconds / 60L,
                String.format(java.util.Locale.ROOT, "%02d", totalSeconds % 60L)).getString();
    }

    private void drawFitted(GuiGraphics graphics, String text, int x, int y, int maxWidth, int color) {
        int width = font.width(text);
        if (width <= maxWidth) {
            guiTheme().draw(graphics, font, text, x, y, color);
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        float scale = (float) maxWidth / width;
        graphics.pose().scale(scale, scale, 1.0F);
        guiTheme().draw(graphics, font, text, 0, 0, color);
        graphics.pose().popPose();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (hasRewardDetails()) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        double interfaceMouseX = toInterface(mouseX);
        double interfaceMouseY = toInterface(mouseY);
        if (scrollY != 0 && deliveryRows() > visibleDeliveryRows()
                && interfaceMouseX >= leftPos + 166 && interfaceMouseX < leftPos + imageWidth
                && interfaceMouseY >= topPos + DELIVERY_TOP && interfaceMouseY < topPos + imageHeight - 4) {
            deliveryScroll = Math.clamp(deliveryScroll - (int) Math.signum(scrollY), 0, deliveryRows() - visibleDeliveryRows());
            rebuildWidgets();
            return true;
        }
        if (scrollY != 0.0 && interfaceMouseX >= leftPos + 8 && interfaceMouseX < leftPos + imageWidth - 8
                && interfaceMouseY >= topPos + ORDER_VIEW_TOP && interfaceMouseY < topPos + ORDER_VIEW_BOTTOM) {
            orderScroll = Math.max(0, Math.min(maxOrderScroll(),
                    orderScroll - (int) Math.signum(scrollY) * 24));
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (handleRewardDetailsClick(mouseX, mouseY, button)) return true;
        if (handleScrollbarClick(mouseX, mouseY, button)) return true;
        double x = toInterface(mouseX);
        double y = toInterface(mouseY);
        boolean selected = false;
        if (button == 0 && x >= leftPos + CARD_LEFT && x < leftPos + imageWidth - 10
                && y >= topPos + ORDER_VIEW_TOP && y < topPos + ORDER_VIEW_BOTTOM) {
            int localX = (int) x - leftPos - CARD_LEFT;
            int localY = (int) y - topPos - ORDER_VIEW_TOP + orderScroll;
            int column = localX / (CARD_WIDTH + 4);
            int row = localY / rowHeight();
            if (column >= 0 && column < CARD_COLUMNS && localX % (CARD_WIDTH + 4) < CARD_WIDTH
                    && localY >= 0 && localY % rowHeight() < cardHeight() + 2 * CARD_VERTICAL_PADDING) {
                int index = row * CARD_COLUMNS + column;
                if (index < menu.orders().size()) {
                    selectOrderCard(index);
                    highlightMapSelection();
                    selected = true;
                }
            }
        }
        // 容器基类会把卡片区域本身视为已处理，因此必须先完成卡片选择，再分派按钮点击。
        return super.mouseClicked(mouseX, mouseY, button) || selected;
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        guiTheme().draw(graphics, font, title, 12, 8, 0xFFFFFFFF);
        guiTheme().draw(graphics, font, Component.translatable("screen.create_aerofreight.order_count", menu.orders().size()),
                12, 18, 0xFFB9C7C8);
        String generationStatus;
        if (menu.orders().size() >= StationWorldData.MAX_GENERATED_ORDERS) {
            generationStatus = Component.translatable("screen.create_aerofreight.order_generation_full").getString();
        } else {
            int totalSeconds = menu.generationSeconds();
            int minutes = totalSeconds / 60;
            int seconds = totalSeconds % 60;
            generationStatus = Component.translatable("screen.create_aerofreight.next_order",
                    minutes, String.format(java.util.Locale.ROOT, "%02d", seconds)).getString();
        }
        drawFitted(graphics, generationStatus, 194, 18, 86, 0xFFB9D6D0);
        renderArtForeground(graphics, mouseX, mouseY);
    }

    private void renderArtForeground(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(-leftPos, -topPos, 0.0F);
        guiTheme().blit(graphics, StationGuiSprites.WILD_FOREGROUND, leftPos, topPos, imageWidth, imageHeight);
        StationGuiExtensions.render(StationGuiLayer.FOREGROUND, artContext(), graphics,
                mouseX, mouseY, artPartialTick);
        graphics.pose().popPose();
    }

    @Override
    protected void renderCustomTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (mouseX < leftPos + 8 || mouseX >= leftPos + imageWidth - 8
                || mouseY < topPos + ORDER_VIEW_TOP || mouseY >= topPos + ORDER_VIEW_BOTTOM) return;
        if (renderOrderTextTooltip(graphics, mouseX, mouseY)) return;
        RewardDisplay.renderTooltipIfHovered(graphics, font, mouseX, mouseY, rewardIcons);
    }
}
