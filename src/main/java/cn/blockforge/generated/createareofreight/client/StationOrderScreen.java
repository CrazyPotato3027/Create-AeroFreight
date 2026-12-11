// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.OrderIntroduction;
import cn.blockforge.generated.createareofreight.StationStatistics;
import cn.blockforge.generated.createareofreight.StationWorldData.FreightOrder;
import cn.blockforge.generated.createareofreight.api.client.StationGuiSprites;
import cn.blockforge.generated.createareofreight.api.client.StationGuiType;
import cn.blockforge.generated.createareofreight.client.ui.GuiPixelAlignment;
import cn.blockforge.generated.createareofreight.client.ui.OrderTitleBadges;
import cn.blockforge.generated.createareofreight.infrastructure.network.AcceptedOrderMapPoints;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.lwjgl.glfw.GLFW;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Objects;
import java.util.function.IntConsumer;

abstract class StationOrderScreen<T extends AbstractContainerMenu> extends CursorPreservingContainerScreen<T> {
    private static final int GAP = 4;
    private static final int TAB_PROTRUSION = SidePageTab.PROTRUSION;
    private static final int MIN_MAP_WIDTH = 156;
    private static final int MAX_MAP_WIDTH = 336;
    private static final int MIN_SCALED_MAP_WIDTH = 104;
    private static final int MIN_DETAILS_WIDTH = 128;
    private static final int PAGE_MARGIN = 12;
    private static final int FRAME_INSET = 6;
    private static final String TEXT = "screen.create_aerofreight.route_map.";
    private static final String DETAILS_TEXT = "screen.create_aerofreight.order_details.";
    private static final ResourceLocation SELECTED_ORDER_FLAG = ResourceLocation.fromNamespaceAndPath(
            GeneratedMod.MOD_ID, "station/shared/selected_order_flag");
    private static final int FLAG_WIDTH = 11;
    private static final int FLAG_HEIGHT = 12;
    private static RememberedMap remembered;

    private StationOrderMap routeMap = new StationOrderMap();
    private final SidePageTab mapTab = new SidePageTab("route_map", TEXT, button -> toggleOrderMap());
    private final SidePageTab detailsTab = new SidePageTab("order_details", DETAILS_TEXT, button -> toggleOrderDetails());
    private boolean restoreOnInit = true;
    private boolean expanded;
    private int panelWidth;
    private int extension;
    private boolean detailsExpanded = true;
    private boolean preferMap;
    private int detailsWidth;
    private int rightExtension;
    private int descriptionScroll;
    private int announcementScroll;
    private int descriptionMaxScroll;
    private int announcementMaxScroll;
    private int announcementTop;
    private DetailsLayout detailsLayout;

    private record DetailsLayout(Font font, Language language, FreightGuiTheme theme, int width,
                                 OrderIntroduction introduction, StationStatistics announcement,
                                 List<FormattedCharSequence> descriptionLines, List<FormattedCharSequence> announcementLines) {}

    private record RememberedMap(WeakReference<ClientLevel> level, Class<?> screenType, BlockPos station,
                                 StationOrderMap map, boolean expanded, boolean detailsExpanded, boolean preferMap, String orderId,
                                 int descriptionScroll, int announcementScroll) {}

    StationOrderScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    protected boolean showOrderMap() { return true; }
    protected boolean allowsRoutePlanning() { return true; }
    protected final StationOrderMap orderMap() { return routeMap; }
    protected abstract BlockPos mapStation();
    protected abstract StationGuiType mapStationType();
    protected abstract List<FreightOrder> mapOrders();
    protected abstract List<AcceptedOrderMapPoints> acceptedMapPoints();
    protected abstract String selectedMapOrderId();
    protected abstract void selectMapOrder(String orderId);
    protected abstract FreightOrder selectedFreightOrder();

    protected final void drawStationOrderTitle(GuiGraphics graphics, Component title, FreightOrder order,
                                               int x, int y, int availableWidth, boolean selected, boolean returnOrder) {
        int textWidth = availableWidth - (selected ? FLAG_WIDTH + GAP : 0);
        OrderTitleBadges.draw(graphics, font, title, x, y, textWidth, order.friendOrder(), returnOrder,
                guiTheme()::color, guiTheme().shadow(true));
        if (selected) {
            graphics.pose().pushPose();
            GuiPixelAlignment.translate(graphics, x + availableWidth - FLAG_WIDTH, y - 1);
            graphics.blitSprite(SELECTED_ORDER_FLAG, 0, 0, FLAG_WIDTH, FLAG_HEIGHT);
            graphics.pose().popPose();
        }
    }

    @Override
    FreightGuiTheme guiTheme() { return FreightGuiTheme.of(mapStationType()); }

    @Override
    protected void init() {
        if (restoreOnInit && showOrderMap()) {
            restoreOnInit = false;
            RememberedMap previous = remembered;
            remembered = null;
            if (previous != null && previous.level().get() == minecraft.level
                    && previous.screenType() == getClass() && previous.station().equals(mapStation())) {
                routeMap = previous.map();
                expanded = previous.expanded();
                detailsExpanded = previous.detailsExpanded();
                preferMap = previous.preferMap();
                selectMapOrder(previous.orderId());
                if (selectedMapOrderId().equals(previous.orderId())) {
                    descriptionScroll = previous.descriptionScroll();
                    announcementScroll = previous.announcementScroll();
                }
            }
            if (allowsRoutePlanning()) {
                var routeKey = ClientRouteStore.key(minecraft);
                routeMap.setRoute(ClientRouteStore.visit(routeKey, mapStation()),
                        stops -> ClientRouteStore.save(routeKey, stops));
            }
        }
        super.init();
        mapTab.visible = showOrderMap();
        if (!showOrderMap()) return;
        routeMap.setOrders(mapOrders());
        routeMap.setAcceptedOrders(acceptedMapPoints());
        routeMap.setSelection(selectedMapOrderId(), false);
        int pageLeft = panelWidth > 0 ? leftPos - GAP - panelWidth : leftPos;
        routeMap.setBounds(pageLeft, topPos, panelWidth, imageHeight, mapStation());
        int free = toInterface(width) - imageWidth - PAGE_MARGIN - 2 * TAB_PROTRUSION;
        mapTab.place(pageLeft - TAB_PROTRUSION, topPos + 5, panelWidth > 0, panelWidth > 0 || free >= minimumMapWidth() + GAP);
        addRenderableWidget(mapTab);
        int pageRight = leftPos + imageWidth + (detailsWidth > 0 ? GAP + detailsWidth : 0);
        detailsTab.place(pageRight - (detailsTab.getWidth() - TAB_PROTRUSION), topPos + 5,
                detailsWidth > 0, detailsWidth > 0 || free >= MIN_DETAILS_WIDTH + GAP);
        addRenderableWidget(detailsTab);
    }

    private void toggleOrderDetails() {
        routeMap.cancelGesture();
        detailsExpanded = detailsWidth == 0;
        preferMap = false;
        rebuildWidgets();
    }

    private void toggleOrderMap() {
        routeMap.cancelGesture();
        expanded = panelWidth == 0;
        preferMap = expanded && toInterface(width) - imageWidth - PAGE_MARGIN - 2 * TAB_PROTRUSION
                < minimumMapWidth() + MIN_DETAILS_WIDTH + 2 * GAP;
        rebuildWidgets();
    }

    @Override
    protected int minimumLayoutWidth() {
        return imageWidth + (showOrderMap() ? 2 * TAB_PROTRUSION : 0);
    }

    private int minimumMapWidth() {
        return Math.max(MIN_MAP_WIDTH, (int) Math.ceil(MIN_SCALED_MAP_WIDTH / interfaceScale()));
    }

    @Override
    protected int leftExtension(int virtualWidth) {
        panelWidth = extension = detailsWidth = rightExtension = 0;
        if (!showOrderMap()) return 0;
        int free = virtualWidth - imageWidth - PAGE_MARGIN - 2 * TAB_PROTRUSION;
        int mapMinimum = minimumMapWidth() + GAP;
        int detailsMinimum = MIN_DETAILS_WIDTH + GAP;
        boolean showDetails = detailsExpanded && free >= detailsMinimum;
        boolean showMap = expanded && free >= mapMinimum;
        if (showDetails && showMap && free < detailsMinimum + mapMinimum) {
            showDetails = !preferMap;
            showMap = preferMap;
        }
        int mapReserve = showMap ? mapMinimum : 0;
        detailsWidth = showDetails ? Math.min(imageWidth / 2, free - mapReserve - GAP) : 0;
        rightExtension = TAB_PROTRUSION + (showDetails ? GAP + detailsWidth : 0);
        panelWidth = showMap ? Math.min(MAX_MAP_WIDTH, free - (showDetails ? GAP + detailsWidth : 0) - GAP) : 0;
        extension = TAB_PROTRUSION + (showMap ? GAP + panelWidth : 0);
        return extension;
    }

    @Override
    protected int guiLeftExtension() { return extension; }

    @Override
    protected final int guiRightExtension() { return rightExtension; }

    @Override
    protected boolean hasClickedOutside(double x, double y, int left, int top, int button) {
        return x < left - extension || x >= left + imageWidth + rightExtension
                || y < top || y >= top + imageHeight;
    }

    @Override
    public void removed() {
        if (showOrderMap() && minecraft != null && minecraft.level != null) {
            routeMap.cancelGesture();
            remembered = new RememberedMap(new WeakReference<>(minecraft.level), getClass(), mapStation(),
                    routeMap, expanded, detailsExpanded, preferMap, selectedMapOrderId(), descriptionScroll, announcementScroll);
        }
        super.removed();
    }

    protected final void highlightMapSelection() {
        routeMap.setSelection(selectedMapOrderId(), true);
    }

    protected final void resetOrderDetailsScroll() {
        descriptionScroll = announcementScroll = 0;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        if (panelWidth > 0) {
            routeMap.render(graphics, font, minecraft, mouseX, mouseY, interfaceScale(), partialTick, guiTheme());
        }
        if (detailsWidth > 0) renderOrderDetails(graphics);
    }

    private int detailsX() { return leftPos + imageWidth + GAP; }

    private final cn.blockforge.generated.createareofreight.client.ui.AnimalOrderPreview animalPreview =
            new cn.blockforge.generated.createareofreight.client.ui.AnimalOrderPreview();

    private void renderOrderDetails(GuiGraphics graphics) {
        FreightOrder order = selectedFreightOrder();
        OrderIntroduction introduction = order == null ? OrderIntroduction.EMPTY : order.introduction();
        StationStatistics announcement = order == null ? null
                : StationStatisticsClient.announcement(menu, order.destination(), introduction);
        boolean hasAnnouncement = OrderIntroductionPanel.hasStationAnnouncement(announcement);
        FreightGuiTheme theme = guiTheme();
        int frameInset = theme.paper ? FRAME_INSET : 0;
        theme.panel(graphics, StationGuiSprites.background(mapStationType()),
                detailsX(), topPos, detailsWidth, imageHeight, 0xFF202B30, 0xFF7C9297);
        int panelWidth = detailsWidth - 2 * frameInset;
        int contentHeight = imageHeight - 2 * frameInset - (hasAnnouncement ? GAP : 0);
        int noticeHeight = hasAnnouncement ? contentHeight / 3 : 0;
        int descriptionHeight = contentHeight - noticeHeight;
        int x = detailsX() + frameInset;
        int y = topPos + frameInset;
        DetailsLayout layout = layoutDetails(introduction, announcement, theme, panelWidth - 20);
        graphics.fill(x, y, x + panelWidth, y + descriptionHeight, 0xFF202B30);
        if (!theme.paper || OrderIntroductionPanel.usesBuiltinLayout(introduction)) {
            theme.blit(graphics, StationGuiSprites.detailsPanel(mapStationType()), x, y, panelWidth, descriptionHeight);
        }
        if (!theme.paper) graphics.renderOutline(x, y, panelWidth, descriptionHeight, 0xFF7C9297);
        graphics.enableScissor(scissorStart(x), scissorStart(y), scissorEnd(x + panelWidth), scissorEnd(y + descriptionHeight));
        OrderIntroductionPanel.renderHeader(graphics, font, introduction, mapStationType(), x, y, panelWidth, descriptionHeight);
        graphics.disableScissor();
        var description = layout.descriptionLines();
        if (order != null && order.economy().present()) {
            var lines = new java.util.ArrayList<FormattedCharSequence>();
            for (Component line : CurrencyOrderDisplay.details(order.economy(), false, false)) {
                lines.addAll(font.split(line, Math.max(12, panelWidth - 20)));
            }
            lines.add(Component.empty().getVisualOrderText());
            lines.addAll(description);
            description = lines;
        }
        int descriptionTextTop = y + OrderIntroductionPanel.HEADER_HEIGHT + 3;
        int descriptionBottom = y + descriptionHeight - 6;
        if (order != null && order.animalRequirement() != null) {
            var animal = order.animalRequirement();
            int previewHeight = Math.min(57, Math.max(22, (descriptionBottom - descriptionTextTop) / 2));
            int size = Math.min(Math.max(18, panelWidth / 3), previewHeight);
            graphics.enableScissor(scissorStart(x + 6), scissorStart(descriptionTextTop),
                    scissorEnd(x + panelWidth - 8), scissorEnd(descriptionTextTop + previewHeight));
            try {
                animalPreview.render(graphics, animal.species(), animal.adultOnly(), x + 7, descriptionTextTop, size, previewHeight);
                int textX = x + size + 10;
                int wrapWidth = Math.max(12, x + panelWidth - 12 - textX);
                int lineY = descriptionTextTop + 3;
                var lines = font.split(cn.blockforge.generated.createareofreight.client.ui.AnimalOrderPreview.summary(animal), wrapWidth);
                for (var line : lines) {
                    theme.draw(graphics, font, line, textX, lineY, 0xFFD5E0E0, false);
                    lineY += 10;
                }
                var cage = Component.translatable("screen.create_aerofreight.animal.size", animal.cageWidth(), animal.cageHeight());
                for (var line : font.split(cage, wrapWidth)) {
                    theme.draw(graphics, font, line, textX, lineY, 0xFFB9D6D0, false);
                    lineY += 10;
                }
                if (animal.adultOnly()) theme.draw(graphics, font,
                        Component.translatable("screen.create_aerofreight.animal.adult_required"), textX, lineY, 0xFFB9D6D0, false);
            } finally { graphics.disableScissor(); }
            descriptionTextTop += previewHeight + 2;
        }
        int descriptionVisible = visibleDetailsLines(descriptionBottom - descriptionTextTop);
        descriptionMaxScroll = Math.max(0, description.size() - descriptionVisible);
        descriptionScroll = Math.clamp(descriptionScroll, 0, descriptionMaxScroll);
        graphics.enableScissor(scissorStart(x + 6), scissorStart(descriptionTextTop),
                scissorEnd(x + panelWidth - 10), scissorEnd(descriptionBottom));
        for (int index = descriptionScroll; index < Math.min(description.size(), descriptionScroll + descriptionVisible); index++) {
            int lineY = descriptionTextTop + (index - descriptionScroll) * OrderIntroductionPanel.LINE_HEIGHT;
            OrderIntroductionPanel.renderBodyLine(graphics, font, introduction, mapStationType(),
                    x, y, panelWidth, descriptionHeight, description.get(index), index, x + 7, lineY);
        }
        graphics.disableScissor();
        drawPanelScrollBar(graphics, x + panelWidth - 6, descriptionTextTop,
                descriptionBottom - descriptionTextTop, description.size(), descriptionVisible,
                descriptionScroll, value -> descriptionScroll = value);

        announcementTop = topPos + imageHeight;
        announcementMaxScroll = 0;
        if (hasAnnouncement) renderAnnouncement(graphics, announcement, layout.announcementLines(),
                x, y + descriptionHeight + GAP, panelWidth, noticeHeight);
    }

    private DetailsLayout layoutDetails(OrderIntroduction introduction, StationStatistics announcement, FreightGuiTheme theme, int width) {
        Language language = Language.getInstance();
        DetailsLayout previous = detailsLayout;
        boolean sameMetrics = previous != null && previous.width() == width && previous.font() == font
                && previous.language() == language && previous.theme() == theme;
        boolean sameDescription = sameMetrics && previous.introduction().equals(introduction);
        boolean sameAnnouncement = sameMetrics && Objects.equals(previous.announcement(), announcement);
        if (sameDescription && sameAnnouncement) return previous;
        detailsLayout = new DetailsLayout(font, language, theme, width, introduction, announcement,
                sameDescription ? previous.descriptionLines() : OrderIntroductionPanel.bodyLines(font, introduction, width),
                sameAnnouncement ? previous.announcementLines() : OrderIntroductionPanel.announcementLines(font, announcement, width, theme));
        return detailsLayout;
    }

    private void renderAnnouncement(GuiGraphics graphics, StationStatistics announcement, List<FormattedCharSequence> lines,
                                    int x, int y, int width, int height) {
        announcementTop = y;
        FreightGuiTheme theme = guiTheme();
        theme.panel(graphics, FreightGuiTheme.PANEL, x, y, width, height, 0xFF202B30, 0xFF7C9297);
        OrderIntroductionPanel.renderAnnouncementHeader(graphics, font, announcement, x, y, width, theme);
        int textTop = y + 34;
        int bottom = y + height - 6;
        int visible = visibleDetailsLines(bottom - textTop);
        announcementMaxScroll = Math.max(0, lines.size() - visible);
        announcementScroll = Math.clamp(announcementScroll, 0, announcementMaxScroll);
        graphics.enableScissor(scissorStart(x + 6), scissorStart(textTop),
                scissorEnd(x + width - 10), scissorEnd(bottom));
        for (int index = announcementScroll; index < Math.min(lines.size(), announcementScroll + visible); index++) {
            graphics.pose().pushPose();
            GuiPixelAlignment.translate(graphics, x + 7, textTop + (index - announcementScroll) * OrderIntroductionPanel.LINE_HEIGHT);
            theme.draw(graphics, font, lines.get(index), 0, 0, 0xFFD5E0E0, false);
            graphics.pose().popPose();
        }
        graphics.disableScissor();
        drawPanelScrollBar(graphics, x + width - 6, textTop, bottom - textTop,
                lines.size(), visible, announcementScroll, value -> announcementScroll = value);
    }

    private static int visibleDetailsLines(int height) {
        return Math.max(1, height / OrderIntroductionPanel.LINE_HEIGHT);
    }

    protected final void drawPanelScrollBar(GuiGraphics graphics, int x, int y, int height, int totalLines,
                                             int visibleLines, int scroll, IntConsumer change) {
        int maxScroll = totalLines - visibleLines;
        if (maxScroll <= 0) return;
        int thumbHeight = Math.min(height, Math.max(14, height * visibleLines / totalLines));
        int thumbY = y + (height - thumbHeight) * scroll / maxScroll;
        graphics.fill(x, y, x + 3, y + height, 0xFF344248);
        graphics.fill(x, thumbY, x + 3, thumbY + thumbHeight, 0xFFB9D6D0);
        guiTheme().blit(graphics, FreightGuiTheme.TRACK, x, y, 3, height);
        guiTheme().blit(graphics, FreightGuiTheme.THUMB, x, thumbY, 3, thumbHeight);
        registerScrollbar(x - 3, y, 8, height, thumbHeight, scroll, maxScroll, change);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!hasRewardDetails() && panelWidth > 0) {
            double x = toInterface(mouseX);
            double y = toInterface(mouseY);
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && !mapTab.isMouseOver(x, y)
                    && routeMap.press(x, y)) return true;
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && routeMap.removeRoutePoint(x, y)) return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && routeMap.drag(toInterface(mouseX), toInterface(mouseY))) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && routeMap.isPressed()) {
            String orderId = routeMap.release(toInterface(mouseX), toInterface(mouseY));
            if (orderId != null) {
                selectMapOrder(orderId);
                rebuildWidgets();
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!hasRewardDetails()) {
            double x = toInterface(mouseX);
            double y = toInterface(mouseY);
            if (panelWidth > 0 && routeMap.scroll(x, y, scrollY)) return true;
            if (detailsWidth > 0 && scrollY != 0 && x >= detailsX() && x < detailsX() + detailsWidth
                    && y >= topPos && y < topPos + imageHeight) {
                int step = -(int) Math.signum(scrollY);
                if (y >= announcementTop) announcementScroll = Math.clamp(announcementScroll + step, 0, announcementMaxScroll);
                else descriptionScroll = Math.clamp(descriptionScroll + step, 0, descriptionMaxScroll);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

}
