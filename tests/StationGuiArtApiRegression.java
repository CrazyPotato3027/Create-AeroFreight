// SPDX-License-Identifier: MPL-2.0

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 保护配送站 GUI 的资源包素材、图标清单和三层客户端扩展边界。 */
public final class StationGuiArtApiRegression {
    private StationGuiArtApiRegression() {}

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String api = read(root, "src/main/java/cn/blockforge/generated/createareofreight/api/client/CreateAeroFreightClientApi.java");
        String sprites = read(root, "src/main/java/cn/blockforge/generated/createareofreight/api/client/StationGuiSprites.java");
        String extensions = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/StationGuiExtensions.java");
        String panel = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/OrderIntroductionPanel.java");
        String layoutRenderer = read(root, "src/main/java/cn/blockforge/generated/createareofreight/api/client/OrderIntroductionLayoutRenderer.java");
        String layoutContext = read(root, "src/main/java/cn/blockforge/generated/createareofreight/api/client/OrderIntroductionLayoutContext.java");
        String wild = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/DispatchStationScreen.java");
        String player = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/PlayerDispatchStationScreen.java");
        String clientEvents = read(root, "src/main/java/cn/blockforge/generated/createareofreight/ClientModEvents.java");

        require(api.contains("registerStationGuiRenderer") && api.contains("registerStationGuiIcon")
                        && api.contains("registerOrderIntroductionLayout"),
                "客户端公共 API 必须允许注册三层装饰、类型图标和订单介绍样式");
        require(sprites.contains("WILD_BACKGROUND") && sprites.contains("PLAYER_BACKGROUND")
                        && sprites.contains("order_card") && sprites.contains("details_panel") && sprites.contains("scrollbar_thumb")
                        && sprites.contains("button_hovered") && sprites.contains("foreground"),
                "野外站和玩家站必须公开稳定的背景、卡片、滚动条、按钮和前景 sprite");
        require(extensions.contains("order_types") && extensions.contains("cargo_types")
                        && extensions.contains("reward_pools") && extensions.contains("Duplicate station GUI renderer id")
                        && extensions.contains("Duplicate order introduction layout id")
                        && extensions.contains("Cannot replace built-in order introduction layout")
                        && extensions.contains("Station GUI renderer {} failed"),
                "图标清单必须覆盖三种字段，扩展 ID 必须唯一，内置样式不得被覆盖");
        require(layoutRenderer.contains("bodyLines(") && layoutRenderer.contains("renderHeader(")
                        && layoutRenderer.contains("renderBodyLine(")
                        && layoutContext.contains("StationGuiType stationType")
                        && layoutContext.contains("OrderIntroduction introduction")
                        && panel.contains("using the built-in layout")
                        && panel.contains("orElse(DEFAULT_RENDERER)"),
                "订单介绍样式接口必须提供只读上下文、正文与标题渲染，并在缺失或异常时回退原生样式");
        require(clientEvents.contains("RegisterClientReloadListenersEvent")
                        && clientEvents.contains("StationGuiExtensions::reload"),
                "图标清单必须随客户端资源包热重载");
        require(wild.contains("StationGuiLayer.BACKGROUND") && wild.contains("StationGuiLayer.CONTENT")
                        && wild.contains("StationGuiLayer.FOREGROUND")
                        && wild.contains("renderArtForeground(graphics, mouseX, mouseY)")
                        && wild.contains("StationGuiSprites.WILD_CARD")
                        && wild.contains("StationGuiIconKind.ORDER_TYPE")
                        && wild.contains("StationGuiIconKind.CARGO_TYPE")
                        && wild.contains("StationGuiIconKind.REWARD_POOL"),
                "野外配送站必须接入三层装饰、订单卡片和全部可选图标");
        require(player.contains("StationGuiLayer.BACKGROUND") && player.contains("StationGuiLayer.CONTENT")
                        && player.contains("StationGuiLayer.FOREGROUND")
                        && player.contains("StationGuiSprites.PLAYER_CARD")
                        && player.contains("graphics.pose().translate(-leftPos, -topPos")
                        && player.contains("StationArtButton.builder(StationGuiType.PLAYER_STATION"),
                "玩家配送站必须接入三层装饰、订单卡片和可换肤按钮");
        require(Files.exists(root.resolve("src/main/resources/assets/create_aerofreight/station_gui_icons.json"))
                        && Files.exists(root.resolve("src/main/resources/assets/create_aerofreight/textures/gui/sprites/station/wild/background.png"))
                        && Files.exists(root.resolve("src/main/resources/assets/create_aerofreight/textures/gui/sprites/station/player/foreground.png")),
                "默认图标清单和透明回退 sprite 必须随模组发布");

        System.out.println("配送站 GUI 美术扩展回归通过：资源包覆盖、图标字段和三层客户端 API 已接通。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(relative), StandardCharsets.UTF_8);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
