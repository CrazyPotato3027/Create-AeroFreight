// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;
import java.util.UUID;

/**
 * 货物生命周期事件使用的不可变身份快照。
 *
 * <p>未绑定订单的调试货物允许 {@code ownerId} 为空。货物处于卸载或待删除状态且没有可靠位置时，
 * {@code position} 允许为空。无法从索引恢复的尺寸使用 {@code 0} 表示未知。
 */
public record FreightCargoSnapshot(UUID cargoId, String orderId, String cargoType, UUID ownerId,
                                   ResourceLocation dimension, BlockPos position,
                                   int width, int height, int length, long acceptedAt) {
    public FreightCargoSnapshot {
        cargoId = Objects.requireNonNull(cargoId, "cargoId");
        orderId = orderId == null ? "" : orderId;
        cargoType = cargoType == null ? "" : cargoType;
        dimension = Objects.requireNonNull(dimension, "dimension");
        position = position == null ? null : position.immutable();
        width = Math.max(0, width);
        height = Math.max(0, height);
        length = Math.max(0, length);
        acceptedAt = Math.max(0L, acceptedAt);
    }

    public boolean orderBound() {
        return !orderId.isBlank();
    }
}
