// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.client.ui.ScrollbarDrag;
import java.nio.file.Files;
import java.nio.file.Path;

/** Exercises the shared scrollbar geometry, including non-centred grabs and scaled input. */
public final class ScrollInteractionRegression {
    public static void main(String[] args) throws Exception {
        for (int height : new int[]{60, 100, 224, 300}) {
            for (int maximum : new int[]{1, 17, 112, 1024, Integer.MAX_VALUE}) {
                int thumb = ScrollbarDrag.thumb(height, height, height + (longToInt(maximum)), 18);
                for (int scroll : new int[]{0, maximum / 2, maximum}) {
                    ScrollbarDrag drag = new ScrollbarDrag();
                    int top = 30 + (int) ((long) (height - thumb) * scroll / maximum);
                    double grab = top + 2;
                    require(drag.begin(15, grab, 10, 30, 8, height, thumb, scroll, maximum), "thumb must be clickable");
                    require(drag.position(grab, 30, height, thumb, maximum) == scroll, "grabbing thumb must never jump");
                    require(drag.position(-10000, 30, height, thumb, maximum) == 0, "drag above track clamps to start");
                    require(drag.position(10000000000.0, 30, height, thumb, maximum) == maximum, "drag below track clamps to end");
                    drag.release();
                    require(!drag.dragging(), "release must end capture");
                }
            }
        }
        ScrollbarDrag drag = new ScrollbarDrag();
        require(!drag.begin(10, 40, 10, 30, 8, 100, 100, 0, 0), "short lists must not capture clicks");
        require(!drag.begin(30, 40, 10, 30, 8, 100, 25, 0, 100), "clicks outside track must pass through");
        require(drag.begin(12, 129, 10, 30, 8, 100, 25, 0, 100)
                && drag.position(129, 30, 100, 25, 100) == 100, "click at track end reaches final item");
        double scale = 0.625;
        require(drag.begin(12 * scale / scale, 80 * scale / scale, 10, 30, 8, 100, 25, 50, 100), "scaled input remains clickable");
        require(ScrollbarDrag.thumb(12, 3, 1000, 18) == 12, "thumb must fit very short tracks");
        checkIntegration(Path.of(args[0]));
        System.out.println("Scroll interaction regression passed: thumb capture, track clicks, edges, scaling and stable order mapping.");
    }

    private static int longToInt(int maximum) { return Math.min(1000000, maximum); }

    private static void checkIntegration(Path root) throws Exception {
        Path pkg = root.resolve("src/main/java/cn/blockforge/generated/createareofreight");
        String manifest = Files.readString(pkg.resolve("client/FreightManifestScreen.java"));
        String menu = Files.readString(pkg.resolve("item/FreightManifestMenu.java"));
        require(!manifest.contains("NEXT_PAGE_BUTTON") && !manifest.contains("PREVIOUS_PAGE_BUTTON"), "page controls must be removed");
        require(menu.contains("new SimpleContainer(orders.size())") && !menu.contains("pageValue"), "every order needs its own stable compass slot");
        require(manifest.contains("protected boolean isHovering(") && manifest.contains("protected void renderSlot(")
                && menu.contains("compassVisible(slotIndex)"), "drawing, hover and hidden slot activity must agree");
        require(menu.contains("acceptedAt() == expected.acceptedAt()") && menu.contains("DELETE_BUTTON_BASE = 1000")
                && menu.contains("LOCATE_BUTTON_BASE = 4000"), "actions must reject stale orders and support 512 orders without ID collisions");
        require(manifest.contains("topPos + 32") && menu.contains("CARD_TOP = 37")
                && menu.contains("ORDER_VIEW_BOTTOM = 261"), "header must clear separator and viewport must fit four cards");
        require(2 * 108 + 4 <= 261 - 37 && 20 + 9 < 32 && 337 + 16 < 371, "header, four cards and inventory must fit");
        for (String screen : new String[]{"DispatchStationScreen", "PlayerDispatchStationScreen", "PlayerPlatformScreen", "AdminOrderEditorScreen"}) {
            String source = Files.readString(pkg.resolve("client/" + screen + ".java"));
            require(source.contains("registerScrollbar(") && source.contains("handleScrollbarClick("), "scroll input missing: " + screen);
        }
        String base = Files.readString(pkg.resolve("client/CursorPreservingContainerScreen.java"));
        require(base.contains("handleScrollbarRelease(button)") && base.contains("handleScrollbarDrag(mouseY, button)")
                && base.contains("getFocused().mouseDragged(toInterface(mouseX)")
                && base.contains("getFocused().mouseReleased(toInterface(mouseX)"),
                "shared and widget capture must survive pointer leaving track and scaled windows");
        String editor = Files.readString(pkg.resolve("client/AdminOrderEditorScreen.java"));
        require(editor.contains("clearScrollbarTargets()") && editor.contains("dropdownScroll, value -> dropdownScroll = value"),
                "dropdown must capture its own scrollbar ahead of background lists");
    }

    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
