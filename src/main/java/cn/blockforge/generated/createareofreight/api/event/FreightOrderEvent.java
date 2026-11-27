// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

import java.util.Objects;
import java.util.UUID;

/** 所有订单生命周期通知的公共基类。事件只在逻辑服务端发布且不可取消。 */
public abstract class FreightOrderEvent extends Event {
    private final ServerLevel level;
    private final UUID ownerId;
    private final ServerPlayer owner;
    private final FreightOrderSnapshot order;

    protected FreightOrderEvent(ServerLevel level, UUID ownerId, ServerPlayer owner,
                                FreightOrderSnapshot order) {
        this.level = Objects.requireNonNull(level, "level");
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.owner = owner;
        this.order = Objects.requireNonNull(order, "order");
    }

    public final ServerLevel level() { return level; }
    public final UUID ownerId() { return ownerId; }
    /** 订单持有者在线时返回玩家实例；离线清理事件允许为空。 */
    public final ServerPlayer owner() { return owner; }
    public final FreightOrderSnapshot order() { return order; }
}
