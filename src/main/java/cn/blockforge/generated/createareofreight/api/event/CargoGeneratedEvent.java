// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;

/** 物理货物完成组装、登记索引并写入已知身份后发布。 */
public final class CargoGeneratedEvent extends FreightCargoEvent {
    private final ServerPlayer actor;
    private final CargoGenerationReason reason;

    public CargoGeneratedEvent(ServerLevel level, FreightCargoSnapshot cargo, ServerPlayer actor,
                               CargoGenerationReason reason) {
        super(level, cargo);
        this.actor = actor;
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    /** 触发生成的在线玩家；自动生成路径允许为空。 */
    public ServerPlayer actor() { return actor; }
    public CargoGenerationReason reason() { return reason; }
}
