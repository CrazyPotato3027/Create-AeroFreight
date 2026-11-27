// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Aligns a text origin under the GUI's axis-aligned translation and scaling. */
public final class GuiPixelAlignment {
    private GuiPixelAlignment() {}

    public static void translate(GuiGraphics graphics, float x, float y) {
        var pose = graphics.pose().last().pose();
        double guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        double scaleX = pose.m00() * guiScale;
        double scaleY = pose.m11() * guiScale;
        double pixelX = x * scaleX + pose.m30() * guiScale;
        double pixelY = y * scaleY + pose.m31() * guiScale;
        graphics.pose().translate(x + (Math.round(pixelX) - pixelX) / scaleX,
                y + (Math.round(pixelY) - pixelY) / scaleY, 0);
    }
}
