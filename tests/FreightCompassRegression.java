// SPDX-License-Identifier: MPL-2.0

import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 保护货运指南针的独立目标、订单失效和导航台兼容边界。 */
public final class FreightCompassRegression {
    private FreightCompassRegression() {
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String generated = read(root, "src/main/java/cn/blockforge/generated/createareofreight/GeneratedMod.java");
        String menu = read(root, "src/main/java/cn/blockforge/generated/createareofreight/item/FreightManifestMenu.java");
        String item = read(root, "src/main/java/cn/blockforge/generated/createareofreight/item/FreightCompassItem.java");
        String bindings = read(root, "src/main/java/cn/blockforge/generated/createareofreight/FreightCompassBindingSavedData.java");
        String navigation = read(root,
                "src/main/java/cn/blockforge/generated/createareofreight/compat/simulated/FreightCompassNavigationTarget.java");
        String dispatch = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/DispatchStationBlock.java");

        require(generated.contains("FREIGHT_COMPASS_TARGET")
                        && generated.contains("FREIGHT_COMPASS_NAVIGATION_TARGET")
                        && generated.contains("new FreightCompassItem"),
                "货运指南针必须注册独立物品、同步目标组件和 Simulated 导航目标");
        require(menu.contains("FreightCompassItem.isFreightCompass(stack)")
                        && menu.contains("FreightCompassItem.bind(destinationLevel, player, compass, order, target)")
                        && menu.contains("order.orderDimension()")
                        && menu.contains("if (destinationLevel == null) return;")
                        && !menu.contains("LodestoneTracker")
                        && !menu.contains("DataComponents.LODESTONE_TRACKER"),
                "货运清单只能绑定货运指南针，且不得继续写入原版磁石组件");
        require(item.contains("stack.set(SimDataComponents.TARGET")
                        && item.contains("stack.remove(SimDataComponents.TARGET)")
                        && item.contains("player.isSecondaryUseActive()")
                        && item.contains("clearInvalidInventoryCompasses"),
                "绑定、Shift 复位和失效清理必须同步维护导航台目标");
        require(bindings.contains("只保存仍然有效的货运指南针绑定")
                        && bindings.contains("public void reconcile")
                        && bindings.contains("public void invalidateOrder"),
                "持久索引必须仅维护有效绑定并能按订单失效");
        require(navigation.contains("implements NavigationTarget")
                        && navigation.contains("FreightCompassBindingSavedData.get")
                        && navigation.contains("Vec3.atCenterOf(target.destination().pos())"),
                "航空学导航台必须通过活动绑定读取货运目的地");
        require(dispatch.contains("FreightCompassItem.reconcile(level, serverPlayer, orders)")
                        && count(dispatch, "FreightCompassItem.invalidateOrder(level, player, order.id())") >= 2,
                "订单保存、交付和删除必须让对应指南针及时失效");

        Path textures = root.resolve("src/main/resources/assets/create_aerofreight/textures/item");
        Path models = root.resolve("src/main/resources/assets/create_aerofreight/models/item");
        for (int frame = 0; frame < 32; frame++) {
            String suffix = String.format("%02d", frame);
            Path texture = textures.resolve("freight_compass_" + suffix + ".png");
            Path model = models.resolve("freight_compass_" + suffix + ".json");
            require(Files.isRegularFile(texture) && Files.isRegularFile(model),
                    "缺少货运指南针旋转帧 " + suffix);
            var image = ImageIO.read(texture.toFile());
            require(image != null && image.getWidth() == 16 && image.getHeight() == 16,
                    "货运指南针纹理必须保持原版 16×16 像素规格: " + suffix);
        }
        require(read(root, "src/main/resources/assets/create_aerofreight/models/item/freight_compass.json")
                        .contains("create_aerofreight:item/freight_compass_16"),
                "货运指南针主模型必须以浅蓝色第16帧作为基础纹理");
        require(Files.isRegularFile(root.resolve("src/main/resources/data/create_aerofreight/recipe/freight_compass.json")),
                "必须提供货运指南针生存合成配方");
        System.out.println("Freight compass regression checks passed.");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(relative), StandardCharsets.UTF_8);
    }

    private static int count(String text, String needle) {
        int count = 0;
        for (int index = 0; (index = text.indexOf(needle, index)) >= 0; index += needle.length()) count++;
        return count;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
