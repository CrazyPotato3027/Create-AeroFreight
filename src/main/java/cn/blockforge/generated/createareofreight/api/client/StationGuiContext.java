// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.client;

import net.minecraft.core.BlockPos;

import java.util.Objects;

/**
 * 客户端配送站界面的只读渲染上下文。
 * 所有坐标都处于界面自身的缩放前坐标系中。
 */
public record StationGuiContext(
        StationGuiType type,
        StationGuiPage page,
        int left,
        int top,
        int width,
        int height,
        BlockPos stationPosition,
        int orderCount,
        boolean canManageStation) {

    public StationGuiContext {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(page, "page");
        Objects.requireNonNull(stationPosition, "stationPosition");
        stationPosition = stationPosition.immutable();
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("GUI dimensions must be positive");
        if (orderCount < 0) throw new IllegalArgumentException("orderCount cannot be negative");
    }
}
