// SPDX-License-Identifier: MPL-2.0

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 保护玩家配送站访客订单访问与绑定者管理权限边界。 */
public final class PlayerStationVisitorRegression {
    private PlayerStationVisitorRegression() {
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String block = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/PlayerDispatchStationBlock.java");
        String menu = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/PlayerDispatchStationMenu.java");
        String screen = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/PlayerDispatchStationScreen.java");
        String data = read(root, "src/main/java/cn/blockforge/generated/createareofreight/PlayerStationData.java");
        String wildMenu = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/DispatchStationMenu.java");
        String wildScreen = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/DispatchStationScreen.java");
        String dispatchBlock = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/DispatchStationBlock.java");
        String platformMenu = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/PlayerPlatformMenu.java");
        String platformScreen = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/PlayerPlatformScreen.java");
        String network = read(root, "src/main/java/cn/blockforge/generated/createareofreight/infrastructure/neoforge/ModNetwork.java");

        require(block.contains("if (hit.getDirection() == facing) {")
                        && block.contains("openMenu(serverPlayer, pos, PlayerDispatchStationMenu.MODE_ORDERS)"),
                "配送站正面必须向访客开放订单菜单");
        require(block.contains("if (hit.getDirection() == facing.getOpposite()) {")
                        && block.contains("canManagePlatform")
                        && block.contains("player.hasPermissions(2)")
                        && platformMenu.contains("serverPlayer.hasPermissions(2)"),
                "配送站背面平台管理必须允许绑定者或管理员，并继续拒绝普通访客");
        require(menu.contains("mode != MODE_ORDERS && !data.isOwner")
                        && menu.contains("mode == MODE_ORDERS || PlayerStationData.get(level).isOwner"),
                "访客只能保持订单模式菜单有效");
        require(menu.contains("boolean ownerView = data.isOwner(stationPos, player.getUUID())")
                        && menu.contains("ownerView && id == 902")
                        && menu.contains("ownerView && id == 903")
                        && menu.contains("ownerView && id == CLEAR_PLATFORM_CARGO_BUTTON")
                        && menu.contains("ownerView && mode == MODE_ORDERS && deleteIndex >= 0")
                        && screen.contains("boolean ownerOrders = ordersMode && menu.canManageStation()")
                        && screen.contains("PlayerDispatchStationMenu.DELETE_ORDER_BUTTON_BASE + index"),
                "服务端必须拒绝访客伪造提交记录、货运通道和平台清理按钮请求");
        require(menu.contains("ownerView ? data.submissionsAt(pos) : List.of()")
                        && menu.contains("ownerView ? data.friendsAt(pos) : List.of()"),
                "访客客户端不得接收站点管理记录");
        require(screen.contains("if (menu.canManageStation())")
                        && screen.contains("boolean ownerOrders = ordersMode && menu.canManageStation()"),
                "访客界面必须隐藏提交记录和货运通道按钮");
        require(screen.contains("new ConfirmScreen")
                        && screen.contains("close_channel_confirm_message")
                        && screen.contains("if (!menu.channelOpen())"),
                "关闭货运通道必须二次确认，重新开启则可直接执行");
        require(screen.contains("clear_player_platform_cargo_confirm_message")
                        && screen.contains("requestPlatformCargoClear()")
                        && dispatchBlock.contains("clearPlayerStationPlatforms")
                        && dispatchBlock.contains(".filter(platform -> platform.groupId() > 0)"),
                "清空玩家站点货物必须二次确认，并且只作用于本站已绑定的平台");
        require(menu.contains("FRIEND_DELETE_BASE")
                        && menu.contains("data.removeFriend(stationPos, id - FRIEND_DELETE_BASE)")
                        && data.contains("public boolean removeFriend(BlockPos stationPos, int index)")
                        && screen.contains("screen.create_aerofreight.friend_delete")
                        && screen.contains("ChatFormatting.RED"),
                "友谊站点管理必须提供仅绑定者可触发的红色删除按钮");
        require(!data.contains("!record.generate || !record.channelOpen")
                        && !data.contains("!record.generate || !record.channelOpen || record.orders.size()"),
                "关闭货运通道不得停止本站自然订单刷新或刷新倒计时");
        require(screen.contains("PlayerDispatchStationMenu.MY_ORDERS_BUTTON")
                        && menu.contains("id == MY_ORDERS_BUTTON && mode == MODE_ORDERS")
                        && menu.contains("FreightManifestMenu.openFor(serverPlayer)"),
                "玩家配送站订单页必须为绑定者和访客提供我的订单入口");
        require(wildScreen.contains("DispatchStationMenu.MY_ORDERS_BUTTON")
                        && wildMenu.contains("id == MY_ORDERS_BUTTON")
                        && wildMenu.contains("FreightManifestMenu.openFor(serverPlayer)"),
                "野外配送站订单页必须提供我的订单入口");
        require(wildMenu.contains("DELETE_ORDER_BUTTON_BASE")
                        && wildMenu.contains("current.createdAt() == snapshot.createdAt()")
                        && wildMenu.contains("data.removeOrder(stationPos, snapshot.id())")
                        && wildScreen.contains("DispatchStationMenu.DELETE_ORDER_BUTTON_BASE + orderIndex"),
                "野外配送站必须按稳定订单身份校验并删除指定待接订单");
        require(data.contains("setAnnouncement(BlockPos pos")
                        && platformScreen.contains("PlayerStationAnnouncementPayload")
                        && platformScreen.contains("station_announcement_too_long")
                        && platformScreen.contains("if (editingAnnouncement) return;")
                        && platformScreen.contains("if (editingAnnouncement) {")
                        && platformScreen.indexOf("if (editingAnnouncement) {")
                        < platformScreen.indexOf("graphics.fill(leftPos + MAP_X")
                        && platformScreen.contains("renderAnnouncementEditor(graphics);")
                        && network.contains("PlayerStationAnnouncementConfig.validate")
                        && network.contains("menu.canManage(player)")
                        && network.contains("玩家配送站公告已更新")
                        && network.contains("player.getGameProfile().getName()"),
                "配送站公告必须持久化正文、记录服务端审计日志，并在客户端与服务端共同校验长度、违禁词和权限");
        require(platformScreen.contains("screen.create_aerofreight.group_delete")
                        && platformScreen.contains("GROUP_ACTION_WIDTH")
                        && platformScreen.contains("PlayerPlatformMenu.GROUP_DELETE_BUTTON_BASE + id")
                        && platformMenu.contains("data.unclaimPlatformGroup")
                        && data.contains("public boolean unclaimPlatformGroup(BlockPos stationPos, int groupId)")
                        && data.contains("platform.groupId = 0")
                        && data.contains("record.groups.removeIf(group -> group.id == groupId)"),
                "平台列表必须提供等宽删除按钮，并只解除本站对平台的认领");
        System.out.println("Player station visitor regression checks passed.");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(relative), StandardCharsets.UTF_8);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
