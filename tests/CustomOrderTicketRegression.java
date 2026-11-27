// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

/** 保护自定义订单券的创造栏来源、模板绑定、提示和精确刷新边界。 */
public final class CustomOrderTicketRegression {
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String generated = read(root, "src/main/java/cn/blockforge/generated/createareofreight/GeneratedMod.java");
        String item = read(root, "src/main/java/cn/blockforge/generated/createareofreight/item/CustomOrderTicketItem.java");
        String menu = read(root, "src/main/java/cn/blockforge/generated/createareofreight/item/CustomOrderTicketMenu.java");
        String screen = read(root, "src/main/java/cn/blockforge/generated/createareofreight/client/CustomOrderTicketScreen.java");
        String stations = read(root, "src/main/java/cn/blockforge/generated/createareofreight/PlayerStationData.java");

        require(generated.contains("CUSTOM_ORDER_TEMPLATE")
                        && generated.contains("CUSTOM_ORDER_TICKET = ITEMS.register")
                        && generated.contains("output.accept(CUSTOM_ORDER_TICKET.get())"),
                "custom ticket must persist its binding and be available from the mod creative tab");
        require(item.contains("CustomOrderTicketMenu.open(serverPlayer, hand, 0)")
                        && item.contains("if (isBound(stack)) return InteractionResultHolder.pass(stack)")
                        && item.contains("player.isSecondaryUseActive()")
                        && item.contains("refreshWithCustomTicket")
                        && item.contains("return isBound(stack) || super.isFoil(stack)")
                        && item.contains("Screen.hasShiftDown()"),
                "unbound tickets must open selection while bound tickets glow, show Shift details and refresh a player station");
        require(menu.contains("SpecialFreightOrdersConfig.templates()")
                        && menu.contains("PAGE_SIZE = 6")
                        && menu.contains("CustomOrderTicketItem.bind")
                        && menu.contains("serverPlayer.closeContainer()"),
                "selection menu must page through all special templates and close after server-authoritative binding");
        require(screen.contains("BIND_BUTTON_BASE") && screen.contains("preserveMouseOnMenuRefresh()"),
                "selection screen must expose a bind button and safe pagination");
        require(stations.contains("public boolean refreshWithCustomTicket")
                        && stations.contains("templateId.equals(candidate.id())")
                        && stations.contains("filter(template -> !template.ticketRefreshDisabled())")
                        && stations.contains("refreshWithTicketTemplate(level, stationPos, template, true)")
                        && stations.contains("chooseSpecialOrderDestination")
                        && stations.contains("!special && !isValidTemplateDestination")
                        && stations.contains("return chooseWildDestination(level, source"),
                "random special tickets must exclude disabled templates while bound custom tickets preserve their exact template");
        require(Files.isRegularFile(root.resolve(
                        "src/main/resources/assets/create_aerofreight/textures/item/custom_order_ticket.png"))
                        && Files.isRegularFile(root.resolve(
                        "src/main/resources/assets/create_aerofreight/models/item/custom_order_ticket.json")),
                "custom ticket must provide its pink item texture and model");
        require(!Files.exists(root.resolve(
                        "src/main/resources/data/create_aerofreight/recipe/custom_order_ticket.json")),
                "custom ticket must not have a survival recipe");
        System.out.println("Custom order ticket regression checks passed.");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
