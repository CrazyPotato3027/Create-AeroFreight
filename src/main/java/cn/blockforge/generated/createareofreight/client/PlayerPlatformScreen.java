// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.PlatformGroupPayload;
import cn.blockforge.generated.createareofreight.PlayerPlatformSyncPayload;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementPayload;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementResultPayload;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.block.PlayerPlatformMenu;
import cn.blockforge.generated.createareofreight.block.RouteDispatchStationBlock;
import net.minecraft.client.gui.GuiGraphics;
import cn.blockforge.generated.createareofreight.client.ui.AdaptiveButtons;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;

/** 后方平台管理地图：每个格子对应一个世界方块，支持双击认领、缩放和平移。 */
public final class PlayerPlatformScreen extends CursorPreservingContainerScreen<PlayerPlatformMenu> {
    @Override FreightGuiTheme guiTheme() { return FreightGuiTheme.of(FreightGuiTheme.Surface.PLATFORM); }
    private static final int MAP_X = 8;
    private static final int MAP_Y = 36;
    private static final int MAP_WIDTH = 270;
    private static final int MAP_HEIGHT = 236;
    private static final int GROUP_LIST_TOP = 42;
    private static final int GROUP_LIST_BOTTOM = 222;
    private static final int GROUP_ROW_HEIGHT = 36;
    private static final int GROUP_ACTION_WIDTH = 44;
    private static final int GROUP_ACTION_GAP = 2;
    private static final int LEGEND_LEFT = 286;
    private static final int LEGEND_RIGHT = 378;
    private static final int LEGEND_COLUMN_GAP = 8;
    private static final double MIN_SCALE = 2.0;
    private static final double MAX_SCALE = 16.0;
    private final Map<Long, PlayerStationData.PlatformView> platformByBlock = new HashMap<>();
    private double scale = 3.0;
    private double panX;
    private double panY;
    private double lastDragX;
    private double lastDragY;
    private boolean draggingMap;
    private int lastClickedPlatformNumber = -1;
    private long lastPlatformClickTime;
    private int selectedPlatformNumber = -1;
    private int groupScroll;
    private int seenSnapshotVersion = -1;
    private EditBox groupName;
    private int selectedGroupId = -1;
    private boolean editingAnnouncement;
    private MultiLineEditBox announcementBox;
    private String announcementDraft = "";
    private boolean announcementShowLikes;
    private boolean announcementShowDeliveries;
    private Button visibilityButton;

    public PlayerPlatformScreen(PlayerPlatformMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 470;
        imageHeight = 320;
    }

    @Override
    protected void init() {
        super.init();
        visibilityButton = null;
        if (editingAnnouncement) {
            addAnnouncementWidgets();
            seenSnapshotVersion = menu.snapshotVersion();
            return;
        }
        addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM, Component.translatable("screen.create_aerofreight.station_announcement"),
                        b -> openAnnouncementEditor())
                .bounds(leftPos + 118, topPos + 6, 88, 20).build());
        addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM, Component.translatable("screen.create_aerofreight.platform_scan"), b -> click(901))
                .bounds(leftPos + 286, topPos + 6, 58, 20).build());
        addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM, Component.translatable("screen.create_aerofreight.platform_unregister"), b -> unregisterSelected())
                .bounds(leftPos + 346, topPos + 6, 76, 20).build());
        var core = minecraft.level == null ? null : minecraft.level.getBlockState(menu.stationPos());
        if (core != null && RouteDispatchStationBlock.isPlayerDedicatedLineStation(core)) {
            addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM,
                            Component.translatable("screen.create_aerofreight.route_station.edit_lines"),
                            b -> click(PlayerPlatformMenu.EDIT_LINES_BUTTON))
                    .bounds(leftPos + 210, topPos + 6, 72, 20).build());
            visibilityButton = addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM,
                            routeVisibilityLabel(), b -> click(PlayerPlatformMenu.TOGGLE_ROUTE_VISIBILITY_BUTTON))
                    .bounds(leftPos + 426, topPos + 6, 36, 20).build());
            visibilityButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                    Component.translatable("screen.create_aerofreight.route_station.visibility_hint")));
        } else if (menu.ownerView() && (core == null || !RouteDispatchStationBlock.isDedicatedLineStation(core))) {
            addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM, Component.translatable("screen.create_aerofreight.friend_stations"), b -> click(950))
                    .bounds(leftPos + 210, topPos + 6, 72, 20).build());
        }
        groupName = new EditBox(font, leftPos + 286, topPos + 258, 126, 18,
                Component.translatable("screen.create_aerofreight.group_name"));
        groupName.setMaxLength(24);
        if (selectedGroupId >= 0) {
            menu.groups().stream().filter(group -> group.id() == selectedGroupId).findFirst()
                    .ifPresent(group -> groupName.setValue(group.name()));
        }
        addRenderableWidget(groupName);
        addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM, Component.translatable("screen.create_aerofreight.group_save"), b -> saveGroup())
                .bounds(leftPos + 414, topPos + 257, 40, 20).build());
        addGroupWidgets();
        seenSnapshotVersion = menu.snapshotVersion();
    }

    private Component routeVisibilityLabel() {
        return Component.translatable("screen.create_aerofreight.route_station."
                + (menu.publicRouteCore() ? "visibility_public" : "visibility_private"));
    }

    @Override protected void containerTick() {
        super.containerTick();
        if (visibilityButton != null) {
            var label = routeVisibilityLabel();
            if (!label.equals(visibilityButton.getMessage())) visibilityButton.setMessage(label);
        }
    }

    private void addAnnouncementWidgets() {
        int panelX = leftPos + (imageWidth - 314) / 2;
        int panelY = topPos + 44;
        announcementBox = new ScaledMultiLineEditBox(font, panelX + 12, panelY + 34, 290, 114,
                Component.translatable("screen.create_aerofreight.station_announcement"),
                Component.translatable("screen.create_aerofreight.station_announcement_hint"));
        ((ScaledMultiLineEditBox) announcementBox).setCharacterCountVisible(false);
        announcementBox.setValue(announcementDraft);
        announcementBox.setValueListener(value -> announcementDraft = value);
        announcementBox.active = menu.announcementMaxLength() > 0;
        addRenderableWidget(announcementBox);
        addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM, announcementToggle("likes", announcementShowLikes), b -> {
            announcementShowLikes = !announcementShowLikes;
            b.setMessage(announcementToggle("likes", announcementShowLikes));
        }).bounds(panelX + 12, panelY + 158, 142, 20).build());
        addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM, announcementToggle("deliveries", announcementShowDeliveries), b -> {
            announcementShowDeliveries = !announcementShowDeliveries;
            b.setMessage(announcementToggle("deliveries", announcementShowDeliveries));
        }).bounds(panelX + 160, panelY + 158, 142, 20).build());
        Button save = StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM, Component.translatable("screen.create_aerofreight.station_announcement_save"),
                        b -> submitAnnouncement(announcementDraft))
                .bounds(panelX + 12, panelY + 186, 92, 20).build();
        addRenderableWidget(save);
        addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM, Component.translatable("screen.create_aerofreight.station_announcement_clear"),
                        b -> submitAnnouncement(""))
                .bounds(panelX + 110, panelY + 186, 92, 20).build());
        addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM, Component.translatable("gui.cancel"), b -> closeAnnouncementEditor())
                .bounds(panelX + 208, panelY + 186, 94, 20).build());
        if (announcementBox.isActive()) setInitialFocus(announcementBox);
    }

    private Component announcementToggle(String statistic, boolean enabled) {
        return Component.translatable("screen.create_aerofreight.announcement_show_" + statistic,
                Component.translatable(enabled ? "screen.create_aerofreight.option_on"
                        : "screen.create_aerofreight.option_off"));
    }

    private void openAnnouncementEditor() {
        editingAnnouncement = true;
        announcementDraft = menu.announcement();
        announcementShowLikes = menu.showAnnouncementLikes();
        announcementShowDeliveries = menu.showAnnouncementDeliveries();
        rebuildWidgets();
    }

    private void closeAnnouncementEditor() {
        editingAnnouncement = false;
        announcementBox = null;
        rebuildWidgets();
    }

    private void submitAnnouncement(String value) {
        int length = value.codePointCount(0, value.length());
        if (length > menu.announcementMaxLength()) {
            showAnnouncementError(Component.translatable("screen.create_aerofreight.station_announcement_too_long",
                    length, menu.announcementMaxLength()).getString());
            return;
        }
        PacketDistributor.sendToServer(new PlayerStationAnnouncementPayload(
                menu.stationPos().getX(), menu.stationPos().getY(), menu.stationPos().getZ(), value,
                announcementShowLikes, announcementShowDeliveries));
    }

    public void onAnnouncementResult(PlayerStationAnnouncementResultPayload payload) {
        if (payload.success()) {
            announcementDraft = payload.announcement();
            closeAnnouncementEditor();
            if (minecraft.player != null) minecraft.player.displayClientMessage(
                    Component.translatable("message.create_aerofreight.station_announcement_saved"), false);
            return;
        }
        showAnnouncementError(payload.message());
    }

    private void showAnnouncementError(String message) {
        minecraft.setScreen(new ConfirmScreen(ignored -> minecraft.setScreen(this),
                Component.translatable("screen.create_aerofreight.station_announcement_error"),
                cn.blockforge.generated.createareofreight.LocalizedMessages.component(message),
                Component.translatable("gui.ok"), Component.translatable("gui.ok")));
    }

    private void addGroupWidgets() {
        int maxScroll = maxGroupScroll();
        groupScroll = Math.max(0, Math.min(maxScroll, groupScroll));
        int y = topPos + GROUP_LIST_TOP - groupScroll;
        for (PlayerStationData.GroupView group : menu.groups()) {
            if (y >= topPos + GROUP_LIST_TOP && y + GROUP_ROW_HEIGHT <= topPos + GROUP_LIST_BOTTOM) {
                final int id = group.id();
                int platformNumber = displayPlatformNumber(group);
                // 按钮展示当前平台编号；内部编组 ID 只用于服务端操作，不再冒充平台编号。
                addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM, Component.literal("#" + platformNumber), b -> selectGroup(group))
                        .bounds(leftPos + 286, y + 20, 30, 16).build());
                int actionX = leftPos + 318;
                addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM, Component.translatable("screen.create_aerofreight.group_generation"),
                                b -> click(PlayerPlatformMenu.GROUP_GENERATION_BUTTON_BASE + id))
                        .bounds(actionX, y + 20, GROUP_ACTION_WIDTH, 16).build());
                actionX += GROUP_ACTION_WIDTH + GROUP_ACTION_GAP;
                addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM, Component.translatable("screen.create_aerofreight.group_submission"),
                                b -> click(PlayerPlatformMenu.GROUP_SUBMISSION_BUTTON_BASE + id))
                        .bounds(actionX, y + 20, GROUP_ACTION_WIDTH, 16).build());
                actionX += GROUP_ACTION_WIDTH + GROUP_ACTION_GAP;
                addRenderableWidget(StationArtButton.builder(FreightGuiTheme.Surface.PLATFORM, Component.translatable("screen.create_aerofreight.group_delete"),
                                b -> click(PlayerPlatformMenu.GROUP_DELETE_BUTTON_BASE + id))
                        .bounds(actionX, y + 20, GROUP_ACTION_WIDTH, 16).build());
            }
            y += GROUP_ROW_HEIGHT;
        }
    }

    private int maxGroupScroll() {
        return Math.max(0, menu.groups().size() * GROUP_ROW_HEIGHT - (GROUP_LIST_BOTTOM - GROUP_LIST_TOP));
    }

    private boolean inGroupList(double mouseX, double mouseY) {
        return mouseX >= leftPos + 282 && mouseX < leftPos + imageWidth - 6
                && mouseY >= topPos + GROUP_LIST_TOP && mouseY < topPos + GROUP_LIST_BOTTOM;
    }

    private int displayPlatformNumber(PlayerStationData.GroupView group) {
        return menu.platforms().stream()
                .filter(platform -> platform.groupId() == group.id())
                .mapToInt(PlayerStationData.PlatformView::number)
                .min().orElse(0);
    }

    private void click(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private void unregisterSelected() {
        if (selectedPlatformNumber > 0) click(904 + selectedPlatformNumber);
    }

    private void selectGroup(PlayerStationData.GroupView group) {
        selectedGroupId = group.id();
        groupName.setValue(group.name());
    }

    private void saveGroup() {
        if (selectedGroupId < 0 || minecraft.player == null) return;
        PacketDistributor.sendToServer(new PlatformGroupPayload(menu.stationPos().getX(), menu.stationPos().getY(),
                menu.stationPos().getZ(), selectedGroupId, groupName.getValue()));
    }

    public void onPlatformSync(PlayerPlatformSyncPayload payload) {
        if (!menu.stationPos().equals(payload.stationPos())) return;
        menu.updateSnapshot(payload.snapshot());
        if (selectedGroupId >= 0 && menu.groups().stream().noneMatch(group -> group.id() == selectedGroupId)) {
            selectedGroupId = -1;
        }
        rebuildWidgets();
        seenSnapshotVersion = menu.snapshotVersion();
        if (selectedPlatformNumber > 0 && menu.platforms().stream()
                .noneMatch(platform -> platform.number() == selectedPlatformNumber)) selectedPlatformNumber = -1;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (menu.snapshotVersion() != seenSnapshotVersion) {
            rebuildWidgets();
            seenSnapshotVersion = menu.snapshotVersion();
        }
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF0141B20);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, 0xFFB04A4A);
        guiTheme().blit(graphics, FreightGuiTheme.PLATFORM_BACKGROUND, leftPos, topPos, imageWidth, imageHeight);
        if (editingAnnouncement) {
            renderAnnouncementEditor(graphics);
            return;
        }
        graphics.fill(leftPos + MAP_X, topPos + MAP_Y, leftPos + MAP_X + MAP_WIDTH,
                topPos + MAP_Y + MAP_HEIGHT, 0xFF202C31);
        guiTheme().blit(graphics, FreightGuiTheme.PLATFORM_MAP, leftPos + MAP_X, topPos + MAP_Y, MAP_WIDTH, MAP_HEIGHT);
        int leftLegendWidth = LEGEND_RIGHT - LEGEND_LEFT - LEGEND_COLUMN_GAP;
        int rightLegendWidth = imageWidth - 16 - LEGEND_RIGHT;
        drawLegendEntry(graphics, leftPos + LEGEND_LEFT, topPos + 228, leftLegendWidth, 0xFF3C8ED1,
                Component.translatable("screen.create_aerofreight.platform_available"));
        drawLegendEntry(graphics, leftPos + LEGEND_RIGHT, topPos + 228, rightLegendWidth, 0xFF4EAF69,
                Component.translatable("screen.create_aerofreight.platform_registered"));
        drawLegendEntry(graphics, leftPos + LEGEND_LEFT, topPos + 240, leftLegendWidth, 0xFFD45151,
                Component.translatable("screen.create_aerofreight.platform_unavailable"));
        drawLegendEntry(graphics, leftPos + LEGEND_RIGHT, topPos + 240, rightLegendWidth, 0xFFB04AE8,
                Component.translatable("screen.create_aerofreight.station_position"));
        drawMap(graphics, mouseX, mouseY);
        int listTop = topPos + GROUP_LIST_TOP;
        int listHeight = GROUP_LIST_BOTTOM - GROUP_LIST_TOP;
        if (!guiTheme().blit(graphics, FreightGuiTheme.PANEL, leftPos + 282, listTop, imageWidth - 288, listHeight)) {
            graphics.fill(leftPos + 282, listTop, leftPos + imageWidth - 6, listTop + listHeight, 0xFF182126);
        }
        graphics.enableScissor(scissorStart(leftPos + 282), scissorStart(topPos + GROUP_LIST_TOP),
                scissorEnd(leftPos + imageWidth - 6), scissorEnd(topPos + GROUP_LIST_BOTTOM));
        int y = topPos + GROUP_LIST_TOP - groupScroll;
        for (PlayerStationData.GroupView group : menu.groups()) {
            String groupText = "#" + displayPlatformNumber(group) + " "
                    + cn.blockforge.generated.createareofreight.BuiltinFreightNames.platformComponent(group.name(), group.defaultName()).getString()
                    + " (" + group.size() + ")";
            drawFitted(graphics, groupText, leftPos + 286, y + 4, 114,
                    group.id() == selectedGroupId ? 0xFFFFD45C : 0xFFF2D39B);
            guiTheme().draw(graphics, font, (group.generate() ? "G" : "-") + " / " + (group.submit() ? "S" : "-"),
                    leftPos + 410, y + 8, 0xFF9ED8A6);
            y += GROUP_ROW_HEIGHT;
        }
        graphics.disableScissor();
        drawScrollBar(graphics, leftPos + imageWidth - 10, topPos + GROUP_LIST_TOP, GROUP_LIST_BOTTOM - GROUP_LIST_TOP,
                menu.groups().size() * GROUP_ROW_HEIGHT, GROUP_LIST_BOTTOM - GROUP_LIST_TOP, groupScroll);
        if (!menu.ownerView()) {
            drawFitted(graphics, Component.translatable("screen.create_aerofreight.station_admin_mode").getString(),
                    leftPos + 210, topPos + 13, 72, 0xFFFFD45C);
        }
    }

    private void renderAnnouncementEditor(GuiGraphics graphics) {
        int panelX = leftPos + (imageWidth - 314) / 2;
        int panelY = topPos + 44;
        graphics.fill(leftPos + 1, topPos + 1, leftPos + imageWidth - 1, topPos + imageHeight - 1, 0xAA000000);
        guiTheme().panel(graphics, FreightGuiTheme.PANEL, panelX, panelY, 314, 230, 0xFF202B30, 0xFF7C9297);
        guiTheme().draw(graphics, font, Component.translatable("screen.create_aerofreight.station_announcement_title"),
                panelX + 12, panelY + 10, 0xFFF2D39B);
        int length = announcementDraft.codePointCount(0, announcementDraft.length());
        int color = length > menu.announcementMaxLength() ? 0xFFFF6B6B : 0xFFB9D6D0;
        String counter = length + "/" + menu.announcementMaxLength();
        guiTheme().draw(graphics, font, counter, panelX + 302 - font.width(counter), panelY + 10, color);
        if (menu.announcementMaxLength() == 0) {
            guiTheme().draw(graphics, font, Component.translatable("screen.create_aerofreight.station_announcement_disabled"),
                    panelX + 12, panelY + 22, 0xFFFF8F7A);
        }
    }

    @Override
    protected void rebuildWidgets() {
        clearFocus();
        clearWidgets();
        init();
    }

    private void drawMap(GuiGraphics graphics, int mouseX, int mouseY) {
        platformByBlock.clear();
        for (PlayerStationData.PlatformView platform : menu.platforms()) {
            for (var position : platform.positions()) platformByBlock.put(position.asLong(), platform);
        }
        int centerX = menu.stationPos().getX() - 0;
        int centerZ = menu.stationPos().getZ() - 0;
        int mapLeft = leftPos + MAP_X;
        int mapTop = topPos + MAP_Y;
        int mapCenterX = mapLeft + MAP_WIDTH / 2;
        int mapCenterY = mapTop + MAP_HEIGHT / 2;
        graphics.enableScissor(scissorStart(mapLeft), scissorStart(mapTop),
                scissorEnd(mapLeft + MAP_WIDTH), scissorEnd(mapTop + MAP_HEIGHT));
        for (int localX = -PlayerPlatformMenu.MAP_RADIUS; localX <= PlayerPlatformMenu.MAP_RADIUS; localX++) {
            for (int localZ = -PlayerPlatformMenu.MAP_RADIUS; localZ <= PlayerPlatformMenu.MAP_RADIUS; localZ++) {
                int worldX = centerX + localX;
                int worldZ = centerZ + localZ;
                int x = (int) Math.floor(mapCenterX + (localX - 0.5) * scale + panX);
                int y = (int) Math.floor(mapCenterY + (localZ - 0.5) * scale + panY);
                int nextX = (int) Math.ceil(mapCenterX + (localX + 0.5) * scale + panX);
                int nextY = (int) Math.ceil(mapCenterY + (localZ + 0.5) * scale + panY);
                PlayerStationData.PlatformView platform = platformByBlock.get(BlockPosKey(worldX, menu.stationPos().getY() - 1, worldZ));
                int color = platform == null ? (guiTheme().paper ? 0xFFE7DFCB : 0xFF38484C) : platform.claimStatus() == 1 ? 0xFF4EAF69
                        : platform.claimStatus() == 2 ? 0xFFD45151 : 0xFF3C8ED1;
                if (selectedPlatformNumber > 0 && platform != null && platform.number() == selectedPlatformNumber) color = 0xFF7ED48D;
                graphics.fill(x, y, Math.max(x + 1, nextX), Math.max(y + 1, nextY), color);
                if (scale >= 4.5) graphics.renderOutline(x, y, Math.max(1, nextX - x), Math.max(1, nextY - y), 0x553F565A);
            }
        }
        graphics.disableScissor();
        graphics.enableScissor(scissorStart(mapLeft), scissorStart(mapTop),
                scissorEnd(mapLeft + MAP_WIDTH), scissorEnd(mapTop + MAP_HEIGHT));
        drawStationMarker(graphics, mapCenterX, mapCenterY);
        drawPlatformNumbers(graphics, mapCenterX, mapCenterY);
        graphics.disableScissor();
        graphics.renderOutline(mapLeft, mapTop, MAP_WIDTH, MAP_HEIGHT, 0xFF6F8C8D);
    }

    private void drawStationMarker(GuiGraphics graphics, int mapCenterX, int mapCenterY) {
        int x = (int) Math.floor(mapCenterX - scale / 2.0 + panX);
        int y = (int) Math.floor(mapCenterY - scale / 2.0 + panY);
        int size = Math.max(3, (int) Math.ceil(scale));
        graphics.fill(x, y, x + size, y + size, 0xFFB04AE8);
        graphics.renderOutline(x, y, size, size, 0xFFF1C8FF);
    }

    private void drawPlatformNumbers(GuiGraphics graphics, int mapCenterX, int mapCenterY) {
        for (PlayerStationData.PlatformView platform : menu.platforms()) {
            if (platform.positions().isEmpty() || platform.claimStatus() != 1) continue;
            double worldX = platform.positions().stream().mapToInt(position -> position.getX()).average().orElse(menu.stationPos().getX());
            double worldZ = platform.positions().stream().mapToInt(position -> position.getZ()).average().orElse(menu.stationPos().getZ());
            int x = (int) Math.round(mapCenterX + (worldX - menu.stationPos().getX() - 0.5) * scale + panX);
            int y = (int) Math.round(mapCenterY + (worldZ - menu.stationPos().getZ() - 0.5) * scale + panY);
            String label = Integer.toString(platform.number());
            int width = font.width(label);
            int size = Math.max(10, Math.min(18, (int) Math.round(scale * 1.35)));
            graphics.fill(x - width / 2 - 3, y - size / 2 - 2, x + width / 2 + 4, y + size / 2 + 3, 0xDD182126);
            graphics.renderOutline(x - width / 2 - 3, y - size / 2 - 2, width + 7, size + 5, 0xFFEEE0B0);
            graphics.drawString(font, label, x - width / 2, y - 3, 0xFFFFD45C, guiTheme().shadow(true));
        }
    }

    private static long BlockPosKey(int x, int y, int z) {
        return net.minecraft.core.BlockPos.asLong(x, y, z);
    }

    private int cellIndex(int localX, int localZ) {
        return (localX + PlayerPlatformMenu.MAP_RADIUS) * PlayerPlatformMenu.MAP_SIZE
                + (localZ + PlayerPlatformMenu.MAP_RADIUS);
    }

    private int cellAt(double mouseX, double mouseY) {
        int mapCenterX = leftPos + MAP_X + MAP_WIDTH / 2;
        int mapCenterY = topPos + MAP_Y + MAP_HEIGHT / 2;
        int localX = (int) Math.floor((mouseX - mapCenterX - panX) / scale + 0.5);
        int localZ = (int) Math.floor((mouseY - mapCenterY - panY) / scale + 0.5);
        if (localX < -PlayerPlatformMenu.MAP_RADIUS || localX > PlayerPlatformMenu.MAP_RADIUS
                || localZ < -PlayerPlatformMenu.MAP_RADIUS || localZ > PlayerPlatformMenu.MAP_RADIUS) return -1;
        return cellIndex(localX, localZ);
    }

    private boolean inMap(double mouseX, double mouseY) {
        return mouseX >= leftPos + MAP_X && mouseX < leftPos + MAP_X + MAP_WIDTH
                && mouseY >= topPos + MAP_Y && mouseY < topPos + MAP_Y + MAP_HEIGHT;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (editingAnnouncement) return super.mouseClicked(mouseX, mouseY, button);
        if (handleScrollbarClick(mouseX, mouseY, button)) return true;
        double interfaceMouseX = toInterface(mouseX);
        double interfaceMouseY = toInterface(mouseY);
        if (inMap(interfaceMouseX, interfaceMouseY) && button == 2) {
            draggingMap = true;
            lastDragX = interfaceMouseX;
            lastDragY = interfaceMouseY;
            return true;
        }
        if (inMap(interfaceMouseX, interfaceMouseY) && button == 0) {
            int cell = cellAt(interfaceMouseX, interfaceMouseY);
            if (cell < 0) return true;
            int localX = cell / PlayerPlatformMenu.MAP_SIZE - PlayerPlatformMenu.MAP_RADIUS;
            int localZ = cell % PlayerPlatformMenu.MAP_SIZE - PlayerPlatformMenu.MAP_RADIUS;
            PlayerStationData.PlatformView platform = menu.platforms().stream()
                    .filter(candidate -> candidate.positions().stream().anyMatch(position ->
                            position.getX() == menu.stationPos().getX() + localX
                                    && position.getY() == menu.stationPos().getY() - 1
                                    && position.getZ() == menu.stationPos().getZ() + localZ))
                    .findFirst().orElse(null);
            selectedPlatformNumber = platform == null ? -1 : platform.number();
            long now = System.currentTimeMillis();
            if (platform != null && platform.claimStatus() == 0
                    && lastClickedPlatformNumber == platform.number() && now - lastPlatformClickTime <= 350L) {
                int platformIndex = menu.platforms().indexOf(platform);
                if (platformIndex >= 0) click(20000 + platformIndex);
                lastClickedPlatformNumber = -1;
                lastPlatformClickTime = 0L;
            } else {
                lastClickedPlatformNumber = selectedPlatformNumber;
                lastPlatformClickTime = now;
            }
            return true;
        }
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        // Mouse dispatch can focus the button that opened the editor after it has rebuilt the widgets.
        if (editingAnnouncement && announcementBox.isActive()) setInitialFocus(announcementBox);
        return handled;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (editingAnnouncement) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        double interfaceMouseX = toInterface(mouseX);
        double interfaceMouseY = toInterface(mouseY);
        if (handleScrollbarDrag(mouseY, button)) return true;
        if (draggingMap && button == 2) {
            panX += interfaceMouseX - lastDragX;
            panY += interfaceMouseY - lastDragY;
            lastDragX = interfaceMouseX;
            lastDragY = interfaceMouseY;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (handleScrollbarRelease(button)) return true;
        if (button == 2 && draggingMap) {
            draggingMap = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (editingAnnouncement) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        if (scrollY == 0.0) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        double interfaceMouseX = toInterface(mouseX);
        double interfaceMouseY = toInterface(mouseY);
        if (inGroupList(interfaceMouseX, interfaceMouseY)) {
            groupScroll = Math.max(0, Math.min(maxGroupScroll(), groupScroll - (int) Math.signum(scrollY) * GROUP_ROW_HEIGHT));
            rebuildWidgets();
            return true;
        }
        if (!inMap(interfaceMouseX, interfaceMouseY)) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        int mapCenterX = leftPos + MAP_X + MAP_WIDTH / 2;
        int mapCenterY = topPos + MAP_Y + MAP_HEIGHT / 2;
        double relativeX = (interfaceMouseX - mapCenterX - panX) / scale;
        double relativeY = (interfaceMouseY - mapCenterY - panY) / scale;
        double nextScale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale * (scrollY > 0 ? 1.25 : 0.8)));
        panX = interfaceMouseX - mapCenterX - relativeX * nextScale;
        panY = interfaceMouseY - mapCenterY - relativeY * nextScale;
        scale = nextScale;
        return true;
    }

    private void drawLegendEntry(GuiGraphics graphics, int x, int y, int width, int color, Component label) {
        graphics.fill(x, y, x + 8, y + 8, color);
        drawFitted(graphics, label.getString(), x + 12, y, width - 12, 0xFFD5E0E0);
    }

    private void drawScrollBar(GuiGraphics graphics, int x, int y, int height, int contentHeight,
                               int viewportHeight, int scroll) {
        if (contentHeight <= viewportHeight) return;
        graphics.fill(x, y, x + 4, y + height, 0xFF344248);
        int thumbHeight = Math.max(16, height * viewportHeight / contentHeight);
        int thumbY = y + (height - thumbHeight) * scroll / Math.max(1, contentHeight - viewportHeight);
        graphics.fill(x, thumbY, x + 4, thumbY + thumbHeight, 0xFFB9D6D0);
        guiTheme().blit(graphics, FreightGuiTheme.TRACK, x, y, 4, height);
        guiTheme().blit(graphics, FreightGuiTheme.THUMB, x, thumbY, 4, thumbHeight);
        registerScrollbar(x - 2, y, 8, height, thumbHeight, scroll, contentHeight - viewportHeight, value -> {
            groupScroll = value; rebuildWidgets();
        });
    }

    private void drawFitted(GuiGraphics graphics, String text, int x, int y, int maxWidth, int color) {
        int width = font.width(text);
        if (width <= maxWidth) {
            guiTheme().draw(graphics, font, text, x, y, color, false);
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        float factor = (float) maxWidth / width;
        graphics.pose().scale(factor, factor, 1.0F);
        guiTheme().draw(graphics, font, text, 0, 0, color, false);
        graphics.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // 公告编辑器由 renderBg 绘制在界面内容之上；打开时不再绘制底层前景文字，
        // 避免标题、平台编组名称和右下角提示穿过公告面板。
        if (editingAnnouncement) return;
        drawFitted(graphics, Component.translatable("screen.create_aerofreight.platform_scan_prompt").getString(),
                12, 20, 100, 0xFFFFFFFF);
        guiTheme().draw(graphics, font, Component.translatable("screen.create_aerofreight.platform_groups"), 286, 34, 0xFFFFFFFF);
        // Dedicated footer columns stay outside the map, legend and group-name controls.
        AdaptiveButtons.renderFieldLabel(graphics, font,
                Component.translatable("screen.create_aerofreight.map_hint"),
                16, 278, 198, 22, guiTheme().color(0xFFB9D6D0));
        drawFitted(graphics, Component.translatable("screen.create_aerofreight.platform_count",
                menu.registeredPlatformCount(), PlayerStationData.MAX_REGISTERED_PLATFORMS).getString(),
                16, 302, 198, 0xFFFFD45C);
        AdaptiveButtons.renderFieldLabel(graphics, font,
                Component.translatable("screen.create_aerofreight.cargo_length_axis_hint"),
                228, 278, imageWidth - 244, 12, guiTheme().color(0xFFFFD45C));
        AdaptiveButtons.renderFieldLabel(graphics, font,
                Component.translatable("screen.create_aerofreight.platform_scan_hint"),
                228, 291, imageWidth - 244, 22, guiTheme().color(0xFFFFD45C));
    }
}
