// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ui;

/** Shared scrollbar input geometry. Coordinates are in the owning widget's coordinate system. */
public final class ScrollbarDrag {
    private boolean dragging;
    private double grabOffset;

    public static int thumb(int height, int visible, int total, int minimum) {
        return Math.min(height, Math.max(minimum, (int) ((long) height * visible / Math.max(1, total))));
    }

    public boolean begin(double mouseX, double mouseY, int x, int y, int width, int height,
                         int thumb, int scroll, int maximum) {
        if (maximum <= 0 || height <= thumb || mouseX < x || mouseX >= x + width
                || mouseY < y || mouseY >= y + height) return false;
        double exactTop = y + (double) (height - thumb) * scroll / maximum;
        int top = (int) Math.floor(exactTop);
        grabOffset = mouseY >= top && mouseY < top + thumb ? mouseY - exactTop : thumb / 2.0;
        dragging = true;
        return true;
    }

    public int position(double mouseY, int y, int height, int thumb, int maximum) {
        double ratio = (mouseY - y - grabOffset) / Math.max(1, height - thumb);
        return (int) Math.round(Math.max(0, Math.min(1, ratio)) * Math.max(0, maximum));
    }

    public boolean dragging() { return dragging; }
    public void release() { dragging = false; }
}
