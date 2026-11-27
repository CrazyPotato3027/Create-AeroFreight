// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.client;

import cn.blockforge.generated.createareofreight.OrderIntroduction;
import net.minecraft.client.gui.Font;

import java.util.Objects;

/** 订单介绍样式的只读绘制上下文；坐标使用配送站界面的缩放前坐标系。 */
public record OrderIntroductionLayoutContext(
        StationGuiType stationType,
        OrderIntroduction introduction,
        Font font,
        int x,
        int y,
        int width,
        int height) {

    public OrderIntroductionLayoutContext {
        Objects.requireNonNull(stationType, "stationType");
        Objects.requireNonNull(introduction, "introduction");
        Objects.requireNonNull(font, "font");
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("Introduction panel dimensions must be positive");
    }
}
