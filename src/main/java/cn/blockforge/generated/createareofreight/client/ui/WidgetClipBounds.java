// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ui;

import org.joml.Matrix4fc;
import org.joml.Vector3f;

/** 将控件的界面矩形转换到真实 GUI 坐标；GuiGraphics 的裁剪不自动应用 PoseStack。 */
public record WidgetClipBounds(int left, int top, int right, int bottom) {
    public static WidgetClipBounds transformed(Matrix4fc transform, int left, int top, int right, int bottom) {
        float minimumX = Float.POSITIVE_INFINITY;
        float minimumY = Float.POSITIVE_INFINITY;
        float maximumX = Float.NEGATIVE_INFINITY;
        float maximumY = Float.NEGATIVE_INFINITY;
        Vector3f corner = new Vector3f();
        for (int x : new int[]{left, right}) {
            for (int y : new int[]{top, bottom}) {
                corner.set(x, y, 0.0F).mulPosition(transform);
                minimumX = Math.min(minimumX, corner.x);
                minimumY = Math.min(minimumY, corner.y);
                maximumX = Math.max(maximumX, corner.x);
                maximumY = Math.max(maximumY, corner.y);
            }
        }
        return new WidgetClipBounds((int) Math.floor(minimumX), (int) Math.floor(minimumY),
                (int) Math.ceil(maximumX), (int) Math.ceil(maximumY));
    }
}
