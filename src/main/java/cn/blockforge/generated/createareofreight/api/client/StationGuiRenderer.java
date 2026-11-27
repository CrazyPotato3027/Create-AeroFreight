// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.client;

import net.minecraft.client.gui.GuiGraphics;

/** 客户端配送站界面装饰绘制器。实现不得修改服务端订单状态。 */
@FunctionalInterface
public interface StationGuiRenderer {
    void render(StationGuiContext context, GuiGraphics graphics, int mouseX, int mouseY, float partialTick);
}
