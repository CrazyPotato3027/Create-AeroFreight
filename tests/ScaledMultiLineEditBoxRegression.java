// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.client.ui.WidgetClipBounds;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.nio.file.Files;
import java.nio.file.Path;

/** 实际执行控件裁剪投影，覆盖窄窗口、矮窗口、正常尺寸和正文滚动的固定视口。 */
public final class ScaledMultiLineEditBoxRegression {
    public static void main(String[] args) throws Exception {
        int[][] windows = {{320, 180}, {320, 240}, {427, 240}, {640, 360}, {680, 390}, {1280, 720}};
        for (int[] window : windows) {
            float scale = Math.min(1.0F, Math.min((window[0] - 8.0F) / 680, (window[1] - 8.0F) / 390));
            int left = (Math.max(680, (int) Math.floor(window[0] / scale)) - 680) / 2;
            int top = (Math.max(390, (int) Math.floor(window[1] / scale)) - 390) / 2;
            int x = left + 450;
            int y = top + 180;
            Matrix4f pose = new Matrix4f().scale(scale, scale, 1.0F);
            WidgetClipBounds clip = WidgetClipBounds.transformed(pose, x + 1, y + 1, x + 199, y + 51);
            // 第一行文字、靠近右侧的选区与底部可见行必须都位于实际裁剪区域内。
            for (Vector3f point : new Vector3f[]{new Vector3f(x + 4, y + 4, 0),
                    new Vector3f(x + 195, y + 4, 0), new Vector3f(x + 4, y + 46, 0)}) {
                require(inside(clip, point.mulPosition(pose)), "visible text must not be clipped at " + window[0] + "x" + window[1]);
            }
            if (window[0] == 320 && window[1] == 180) {
                Vector3f firstLine = new Vector3f(x + 4, y + 4, 0).mulPosition(pose);
                require(firstLine.x < x + 1, "fixture must reproduce the old unscaled-scissor failure");
            }
            // 滚动后的某一行移入第一行位置，使用相同固定视口，不应跟随内容上移。
            Matrix4f scrolled = new Matrix4f(pose).translate(0, -90, 0);
            require(inside(clip, new Vector3f(x + 4, y + 94, 0).mulPosition(scrolled)),
                    "scrolling text into the viewport must remain visible");
        }
        require(WidgetClipBounds.transformed(new Matrix4f(), 11, 21, 109, 69)
                        .equals(new WidgetClipBounds(11, 21, 109, 69)),
                "normal-size input boxes must retain their original clipping bounds");
        Matrix4f translated = new Matrix4f().translate(0.25F, 0.75F, 500).scale(0.5F, 0.5F, 1);
        require(WidgetClipBounds.transformed(translated, 11, 21, 109, 69)
                        .equals(new WidgetClipBounds(5, 11, 55, 36)),
                "fractional bounds must round outward, without clipping edge pixels or using GUI depth as an offset");

        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String prefix = "src/main/java/cn/blockforge/generated/createareofreight/client/";
        String widget = Files.readString(root.resolve(prefix + "ScaledMultiLineEditBox.java"));
        String editor = Files.readString(root.resolve(prefix + "AdminOrderEditorScreen.java"));
        String platform = Files.readString(root.resolve(prefix + "PlayerPlatformScreen.java"));
        require(editor.contains("MultiLineEditBox body = new ScaledMultiLineEditBox")
                        && editor.contains("MultiLineEditBox forbiddenWords = new ScaledMultiLineEditBox")
                        && platform.contains("announcementBox = new ScaledMultiLineEditBox"),
                "all multiline fields inside scaled screens must use the corrected widget");
        require(widget.indexOf("WidgetClipBounds.transformed") < widget.indexOf("-scrollAmount()")
                        && widget.contains("renderContents(graphics, mouseX, mouseY, partialTick)")
                        && widget.contains("finally") && widget.contains("graphics.disableScissor()"),
                "fixed viewport must be computed before scrolling, and clipping state must be restored afterward");

        String input = Files.readString(root.resolve(prefix + "ui/ContainerTextInput.java"));
        String base = Files.readString(root.resolve(prefix + "CursorPreservingContainerScreen.java"));
        String radio = Files.readString(root.resolve(prefix + "FreightRadioScreen.java"));
        for (String screen : new String[]{base, radio}) {
            int shortcut = screen.indexOf("ContainerTextInput.handleShortcut(minecraft.options, getFocused()");
            require(shortcut >= 0 && shortcut < screen.lastIndexOf("super.keyPressed(keyCode, scanCode, modifiers)"),
                    "focused text input must intercept container shortcuts before vanilla handles them");
        }
        require(input.contains("field.canConsumeInput()")
                        && input.contains("multiline.isActive() && multiline.isFocused()")
                        && input.contains("keyCode == GLFW.GLFW_KEY_ESCAPE")
                        && input.contains("options.keyInventory.isActiveAndMatches(key)")
                        && input.contains("options.keyDrop.isActiveAndMatches(key)")
                        && input.contains("options.keySwapOffhand.isActiveAndMatches(key)")
                        && input.contains("options.keyPickItem.isActiveAndMatches(key)")
                        && input.contains("options.keyHotbarSlots")
                        && input.contains("focused.keyPressed(keyCode, scanCode, modifiers)"),
                "protect single-line and multiline editors from configured shortcuts while preserving Escape and editing keys");
        require(platform.contains("if (editingAnnouncement && announcementBox.isActive()) setInitialFocus(announcementBox);")
                        && radio.contains("setInitialFocus(messageBox);")
                        && editor.contains("!ContainerTextInput.isEditing(getFocused())"),
                "an open text editor must receive keystrokes, including immediately after opening an announcement");
        System.out.println("Scaled multiline edit box regression checks passed.");
    }

    private static boolean inside(WidgetClipBounds bounds, Vector3f point) {
        return point.x >= bounds.left() && point.x < bounds.right()
                && point.y >= bounds.top() && point.y < bounds.bottom();
    }
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
