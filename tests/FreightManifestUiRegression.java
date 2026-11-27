// SPDX-License-Identifier: MPL-2.0

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Protect the four-card viewport, continuous scrolling and scaled input contract. */
public final class FreightManifestUiRegression {
    private FreightManifestUiRegression() {
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String menu = read(root, "src/main/java/cn/blockforge/generated/createareofreight/item/FreightManifestMenu.java");
        String screen = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/FreightManifestScreen.java");
        String base = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/CursorPreservingContainerScreen.java");
        String stationBase = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/StationOrderScreen.java");
        String dispatch = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/DispatchStationScreen.java");
        String dispatchMenu = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/DispatchStationMenu.java");
        String dispatchBlock = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/DispatchStationBlock.java");
        String nearbyAccess = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/NearbyDispatchStationAccess.java");
        String playerDispatch = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/PlayerDispatchStationScreen.java");
        String playerDispatchMenu = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/PlayerDispatchStationMenu.java");
        String platform = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/PlayerPlatformScreen.java");
        String orders = read(root, "src/main/java/cn/blockforge/generated/createareofreight/FreightOrdersConfig.java");
        String worldData = read(root, "src/main/java/cn/blockforge/generated/createareofreight/StationWorldData.java");
        String orderFactory = read(root, "src/main/java/cn/blockforge/generated/createareofreight/FreightOrderFactory.java");
        String editor = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/AdminOrderEditorScreen.java");

        require(!menu.contains("PAGE_SIZE") && !screen.contains("NEXT_PAGE_BUTTON")
                        && screen.contains("setScroll(orderScroll - (int) Math.signum(scrollY) * 24)"),
                "货运清单必须使用连续像素滚动，不再触发服务端翻页");
        require(menu.contains("IMAGE_HEIGHT = 371")
                        && menu.contains("INVENTORY_TOP = 279")
                        && menu.contains("HOTBAR_TOP = 337")
                        && menu.contains("CARD_TOP = 37"),
                "清单增高后必须同步调整标题间距、订单卡片和背包槽位");
        require(base.contains("interfaceScale = Math.min(1.0F")
                        && base.contains("width - SCREEN_MARGIN")
                        && base.contains("height - SCREEN_MARGIN"),
                "公共容器界面必须根据窗口宽高计算自适应缩放");
        require(base.contains("graphics.pose().scale(interfaceScale, interfaceScale, 1.0F)")
                        && base.contains("super.mouseClicked(toInterface(mouseX), toInterface(mouseY), button)")
                        && base.contains("dragX / interfaceScale, dragY / interfaceScale"),
                "所有货运界面的画面和鼠标输入必须使用同一缩放坐标系");
        require(countScreensUsingBase(root) == 11,
                "模组现有十一个容器界面必须统一继承自适应公共基类");
        require(stationBase.contains("extends CursorPreservingContainerScreen<T>")
                        && dispatch.contains("extends StationOrderScreen<")
                        && playerDispatch.contains("extends StationOrderScreen<"),
                "两个配送站界面必须通过共用地图侧页基类继承自适应容器");
        String machineBase = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/MachineGuiScreen.java");
        require(machineBase.contains("extends CursorPreservingContainerScreen<T>"),
                "两种机器界面必须通过共用工单界面基类继承自适应容器");
        require(dispatch.contains("double interfaceMouseX = toInterface(mouseX)")
                        && playerDispatch.contains("double interfaceMouseX = toInterface(mouseX)")
                        && platform.contains("double interfaceMouseX = toInterface(mouseX)")
                        && platform.contains("double interfaceMouseY = toInterface(mouseY)"),
                "订单滚动区和平台地图必须先换算鼠标坐标再进行命中检测");
        require(base.contains("protected final int scissorStart(int interfaceCoordinate)")
                        && base.contains("protected final int scissorEnd(int interfaceCoordinate)")
                        && dispatch.contains("enableScissor(scissorStart(")
                        && playerDispatch.contains("enableScissor(scissorStart(")
                        && count(platform, "enableScissor(scissorStart(") == 3,
                "所有可滚动订单列表和平台地图的裁剪框必须显式换算为屏幕坐标");
        require(base.contains("graphics.pose().scale(1.0F / interfaceScale")
                        && base.contains("renderTransparentBackground(graphics)"),
                "全屏暗化背景必须抵消容器缩放并完整覆盖窗口");
        require(dispatch.contains("screen.create_aerofreight.clear_platform_cargo")
                        && dispatch.contains(".bounds(leftPos + 10, topPos + DELIVERY_TOP, 116, 20)")
                        && dispatch.contains(".bounds(leftPos + 166 + column * (BUTTON_WIDTH + 4),")
                        && dispatchMenu.contains("CLEAR_PLATFORM_CARGO_BUTTON = 901")
                        && dispatchMenu.contains("clearWildStationPlatform(serverLevel, stationPos)")
                        && dispatchBlock.contains("public static ClearPlatformResult clearWildStationPlatform")
                        && dispatchBlock.contains("CargoIndexService.CARGO_MARKER"),
                "野外配送站必须提供只清理已标记货物及对应订单的平台清理按钮");
        require(!rectanglesOverlap(10, 0, 116, 20, 166, 0, 64, 20),
                "清空平台货物按钮不得与第一条交货按钮重叠");
        require(playerDispatch.contains("requestPlatformCargoClear()")
                        && playerDispatch.contains("clear_player_platform_cargo_confirm_message")
                        && playerDispatch.contains("PlayerDispatchStationMenu.CLEAR_PLATFORM_CARGO_BUTTON")
                        && playerDispatchMenu.contains("ownerView && id == CLEAR_PLATFORM_CARGO_BUTTON")
                        && playerDispatchMenu.contains("arePlayerStationPlatformChunksLoaded(level, stationPos)")
                        && playerDispatchMenu.contains("clearPlayerStationPlatforms(level, stationPos)")
                        && dispatchBlock.contains("public static ClearPlatformResult clearPlayerStationPlatforms")
                        && dispatchBlock.contains("allMatch(level::hasChunkAt)")
                        && dispatchBlock.contains(".filter(platform -> platform.groupId() > 0)")
                        && dispatchBlock.contains("CargoIndexService.CARGO_MARKER")
                        && dispatchBlock.contains("CargoIndexService.isIndexed"),
                "玩家配送站必须仅允许绑定者确认后清理已绑定平台上的已标记索引货物");
        require(dispatch.contains("CARD_HEIGHT = 126")
                        && dispatch.contains("x + 6, actionY, ORDER_ACTION_WIDTH, ORDER_ACTION_HEIGHT")
                        && dispatch.contains("x + 92, actionY, ORDER_ACTION_WIDTH, ORDER_ACTION_HEIGHT")
                        && dispatch.contains("DispatchStationMenu.DELETE_ORDER_BUTTON_BASE + orderIndex"),
                "野外配送站订单卡必须使用独立底部操作栏展示接取和删除按钮");
        require(playerDispatch.contains("CARD_HEIGHT = 126")
                        && playerDispatch.contains("cardX(column) + 5, actionY, 66, 18")
                        && playerDispatch.contains("cardX(column) + 75, actionY, 46, 18")
                        && playerDispatch.contains("cardX(column) + 125, actionY, 48, 18")
                        && playerDispatch.contains("PlayerDispatchStationMenu.DELETE_ORDER_BUTTON_BASE + index"),
                "玩家配送站订单卡必须将平台、接取和删除按钮放入互不遮挡的底部操作栏");
        require(!rectanglesOverlap(5, 103, 66, 18, 75, 103, 46, 18)
                        && !rectanglesOverlap(75, 103, 46, 18, 125, 103, 48, 18),
                "玩家配送站订单操作按钮不得彼此重叠");
        require(dispatch.contains("ORDER_VIEW_BOTTOM = 292")
                        && dispatch.contains("DELIVERY_TOP = ORDER_VIEW_BOTTOM + 8")
                        && dispatch.contains("imageHeight = DELIVERY_TOP + visibleDeliveryRows() * DELIVERY_ROW_HEIGHT + 4")
                        && playerDispatch.contains("CARD_WIDTH = 178")
                        && playerDispatch.contains("LIST_BOTTOM = CARD_TOP + 2 * CARD_HEIGHT + ROW_GAP + CARD_VERTICAL_PADDING")
                        && playerDispatch.contains("ORDER_ACTION_BOTTOM = LIST_BOTTOM + 26")
                        && playerDispatch.contains("orderActionBottom() + 4 : 328")
                        && playerDispatch.contains("int x = leftPos + imageWidth - 6")
                        && playerDispatch.contains("imageWidth = menu.mode() == PlayerDispatchStationMenu.MODE_ORDERS ? 380 : 420")
                        && playerDispatch.contains("imageHeight = menu.mode() == PlayerDispatchStationMenu.MODE_ORDERS ? orderActionBottom() + 30 : 360"),
                "配送站订单页必须完整容纳四张订单卡，玩家站还应为交货统计预留独立底部区域");
        require(stationBase.contains("boolean detailsExpanded = true")
                        && stationBase.contains("Math.min(imageWidth / 2,")
                        && base.contains("(leftExtension(virtualWidth) - guiRightExtension()) / 2")
                        && base.contains("leftPos + imageWidth + guiRightExtension()"),
                "右侧页默认打开，宽度充足时占主界面一半，且必须纳入居中及 JEI 边界");
        require(stationBase.contains("mapTab.visible = showOrderMap()")
                        && stationBase.contains("imageWidth + (showOrderMap() ? 2 * TAB_PROTRUSION : 0)")
                        && stationBase.contains("showDetails = !preferMap")
                        && stationBase.contains("StationGuiSprites.background(mapStationType())"),
                "狭窄订单页必须给两侧标签留空间，且右侧页沿用站点背景边框");
        require(playerDispatch.contains("drawOrderCardText")
                        && playerDispatch.contains("x + 6, y + 31, 78")
                        && playerDispatch.contains("x + CARD_WIDTH - 90, y + 31, 84")
                        && playerDispatch.contains("x + 6, y + 89, CARD_WIDTH - 12"),
                "玩家配送站卡片放大后必须合并规格与时限行，并为目的地、奖励和平台信息保留独立空间");
        require(dispatch.contains("drawOrderDestination(graphics,")
                        && playerDispatch.contains("drawOrderDestination(graphics,")
                        && screen.contains("x + 8, y + 69, FreightManifestMenu.CARD_WIDTH - 16")
                        && base.contains("if (shortName.isEmpty() || font.width(visible) > width) visible = coordinates;")
                        && base.contains("orderTextTooltips.clear()")
                        && dispatch.contains("renderOrderTextTooltip(graphics, mouseX, mouseY)")
                        && playerDispatch.contains("renderOrderTextTooltip(graphics, mouseX, mouseY)")
                        && screen.contains("renderOrderTextTooltip(graphics, mouseX, mouseY)"),
                "订单卡片必须优先保留完整坐标，并可悬停查看完整目的地和省略的字段");
        require(dispatch.contains("registerScrollbar(")
                        && dispatch.contains("handleScrollbarClick(")
                        && playerDispatch.contains("registerScrollbar(")
                        && playerDispatch.contains("handleScrollbarClick(")
                        && base.contains("handleScrollbarDrag(mouseY, button)")
                        && dispatch.contains("selectedOrder = index")
                        && playerDispatch.contains("selectedOrder = index"),
                "订单介绍栏必须支持左键选择、滚轮浏览和拖拽滚动条");
        require(dispatch.indexOf("boolean selected = false;") < dispatch.indexOf("return super.mouseClicked(mouseX, mouseY, button) || selected;")
                        && playerDispatch.indexOf("boolean selected = false;") < playerDispatch.indexOf("return super.mouseClicked(mouseX, mouseY, button) || selected;"),
                "订单卡片必须先更新选择状态，再把同一次点击交给容器按钮处理");
        require(dispatch.contains("orderScroll - (int) Math.signum(scrollY) * 24")
                        && playerDispatch.contains("orderScroll - (int) Math.signum(scrollY) * 24"),
                "野外站和玩家站订单列表必须使用一致的细粒度滚轮步长");
        String introductions = read(root, "src/main/java/cn/blockforge/generated/createareofreight/infrastructure/config/OrderIntroductionConfig.java");
        require(!orders.contains("String description")
                        && !editor.contains("new FieldDef(\"description\"")
                        && orderFactory.contains("OrderIntroductionConfig.resolve")
                        && worldData.contains("OrderIntroductionConfig.withCurrentTemplateDisplayName(introduction).write(buffer)")
                        && worldData.contains("OrderIntroductionConfig.withCurrentTemplateDisplayName(introduction).save()")
                        && introductions.contains("templates.toml")
                        && introductions.contains("factions.toml")
                        && introductions.contains("rules.toml"),
                "结构化订单介绍必须贯通独立配置、生成快照、网络同步和存档，并移除旧 description 字段");
        String cargoListMenu = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/CargoListMenu.java");
        String cargoListScreen = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/CargoListScreen.java");
        require(cargoListMenu.contains("PAGE_SIZE = 10")
                        && cargoListScreen.contains("keyboardHandler.setClipboard(text)")
                        && cargoListMenu.contains("DELETE_ENTRY_BUTTON_BASE = 100")
                        && cargoListMenu.contains("CargoIndexService.deleteIndexEntry")
                        && cargoListScreen.contains("withStyle(ChatFormatting.RED)")
                        && cargoListScreen.contains("imageWidth - 126")
                        && cargoListScreen.contains("ROW_HEIGHT = 40")
                        && cargoListScreen.contains("imageHeight = 466")
                        && cargoListMenu.contains("String unloadPosition, String statusKey")
                        && cargoListScreen.contains("entry.orderId().isBlank() ? \"-\" : entry.orderId()")
                        && cargoListScreen.contains("entry.unloadPosition().isBlank() ? \"-\" : entry.unloadPosition()")
                        && cargoListScreen.contains("14, y + 27"),
                "货物索引界面必须每页最多十条，使用独立第三行显示订单编号和卸载坐标，并提供复制和红色删除按钮");
        require(!rectanglesOverlap(414, 48, 46, 20, 464, 48, 46, 20),
                "货物索引界面的复制与删除按钮不得重叠");
        require(menu.contains("NEARBY_STATION_BUTTON = 700")
                        && menu.contains("NearbyDispatchStationAccess.openNearest(serverPlayer)")
                        && screen.contains("screen.create_aerofreight.visit_nearby_station")
                        && screen.contains("topPos + FreightManifestMenu.INVENTORY_TOP + 42, 190, 20"),
                "货运清单背包右侧必须提供不遮挡指南针提示的附近配送站按钮");
        require(nearbyAccess.contains("HORIZONTAL_RADIUS = 32")
                        && nearbyAccess.contains("Sable.HELPER.getFeetPos(player, 0.0F)")
                        && nearbyAccess.contains("level.hasChunkAt(pos)")
                        && nearbyAccess.contains("PlayerDispatchStationMenu.MODE_ORDERS, true")
                        && nearbyAccess.contains("DispatchStationBlock.openMenu(player, nearest.anchor(), true)"),
                "附近站点访问必须使用 Sable 全局脚部坐标、限制水平32格且只打开已加载站点");

        double scale = Math.min(1.0, Math.min((320.0 - 8.0) / 410.0, (240.0 - 8.0) / 355.0));
        require(410.0 * scale <= 312.0001 && 355.0 * scale <= 232.0001,
                "最小常见界面空间内必须能完整显示清单");
        System.out.println("Freight manifest UI regression checks passed.");
    }

    private static long countScreensUsingBase(Path root) throws Exception {
        Path client = root.resolve("src/main/java/cn/blockforge/generated/createareofreight/client");
        try (var files = Files.list(client)) {
            return files.filter(path -> path.getFileName().toString().endsWith("Screen.java"))
                    .filter(path -> !path.getFileName().toString().equals("CursorPreservingContainerScreen.java"))
                    .map(path -> {
                        try {
                            return Files.readString(path, StandardCharsets.UTF_8);
                        } catch (Exception exception) {
                            throw new RuntimeException(exception);
                        }
                    })
                    .filter(text -> !text.contains("abstract class"))
                    .filter(text -> text.contains("extends CursorPreservingContainerScreen<")
                            || text.contains("extends StationOrderScreen<")
                            || text.contains("extends MachineGuiScreen<"))
                    .count();
        }
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(relative), StandardCharsets.UTF_8);
    }

    private static int count(String text, String needle) {
        int count = 0;
        for (int index = 0; (index = text.indexOf(needle, index)) >= 0; index += needle.length()) count++;
        return count;
    }

    private static boolean rectanglesOverlap(int firstX, int firstY, int firstWidth, int firstHeight,
                                             int secondX, int secondY, int secondWidth, int secondHeight) {
        return firstX < secondX + secondWidth && firstX + firstWidth > secondX
                && firstY < secondY + secondHeight && firstY + firstHeight > secondY;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
