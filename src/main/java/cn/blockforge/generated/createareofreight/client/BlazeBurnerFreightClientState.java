// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** 客户端附加层的实例索引；同一坐标上的新方块实体不能继承旧绑定。 */
public final class BlazeBurnerFreightClientState {
    // 弱引用不延长方块实体及其 ClientLevel 的生命周期。
    private static final Set<BlockEntity> BOUND = Collections.newSetFromMap(new WeakHashMap<>());

    private BlazeBurnerFreightClientState() {}

    public static synchronized void update(BlockEntity blockEntity, boolean enabled) {
        if (enabled && !blockEntity.isRemoved()) {
            BOUND.add(blockEntity);
        } else {
            BOUND.remove(blockEntity);
        }
    }

    public static synchronized boolean isBound(BlockEntity blockEntity) {
        return !blockEntity.isRemoved() && BOUND.contains(blockEntity);
    }

    public static synchronized void remove(BlockEntity blockEntity) {
        BOUND.remove(blockEntity);
    }
}
