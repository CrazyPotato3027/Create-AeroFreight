// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;

/**
 * 货物的逻辑删除已经提交后发布。
 *
 * <p>卸载货物可能仍等待 Sable 在后台擦除磁盘数据；同一货物 UUID 在一次生命周期内只通知一次。
 */
public final class CargoDeletedEvent extends FreightCargoEvent {
    private final ServerPlayer actor;
    private final CargoDeletionReason reason;

    public CargoDeletedEvent(ServerLevel level, FreightCargoSnapshot cargo, ServerPlayer actor,
                             CargoDeletionReason reason) {
        super(level, cargo);
        this.actor = actor;
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public ServerPlayer actor() { return actor; }
    public CargoDeletionReason reason() { return reason; }
}
