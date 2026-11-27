// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.client;

import cn.blockforge.generated.createareofreight.OrderIntroduction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * 客户端订单介绍样式。宿主界面负责面板边界、裁剪和滚动，扩展只负责标题与正文行的视觉表现。
 * 实现不得在绘制方法中访问网络或修改服务端状态。
 */
public interface OrderIntroductionLayoutRenderer {
    /** 将正文与签名拆分为可滚动的显示行。 */
    default List<FormattedCharSequence> bodyLines(Font font, OrderIntroduction introduction, int width) {
        Component body = introduction == null || introduction.isEmpty()
                ? Component.translatable("screen.create_aerofreight.order_description_empty")
                : Component.literal(introduction.body());
        List<FormattedCharSequence> result = new ArrayList<>(font.split(body, width));
        if (introduction != null && !introduction.signature().isBlank()) {
            result.add(FormattedCharSequence.EMPTY);
            result.addAll(font.split(Component.literal(introduction.signature()), width));
        }
        return List.copyOf(result);
    }

    /** 绘制固定高度的介绍标题区域。内容应限制在上下文给出的面板矩形内。 */
    void renderHeader(OrderIntroductionLayoutContext context, GuiGraphics graphics);

    /** 绘制一行已经换行处理的正文；默认使用模组原生文字颜色。 */
    default void renderBodyLine(OrderIntroductionLayoutContext context, GuiGraphics graphics,
                                FormattedCharSequence line, int lineIndex, int x, int y) {
        graphics.drawString(context.font(), line, x, y, 0xFFD5E0E0);
    }
}
