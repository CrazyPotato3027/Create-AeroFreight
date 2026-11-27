// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

import java.util.Objects;

/** 所有货物生命周期通知的公共基类。事件只在逻辑服务端发布且不可取消。 */
public abstract class FreightCargoEvent extends Event {
    private final ServerLevel level;
    private final FreightCargoSnapshot cargo;

    protected FreightCargoEvent(ServerLevel level, FreightCargoSnapshot cargo) {
        this.level = Objects.requireNonNull(level, "level");
        this.cargo = Objects.requireNonNull(cargo, "cargo");
    }

    /** 货物所属的主世界维度。 */
    public final ServerLevel level() { return level; }
    public final FreightCargoSnapshot cargo() { return cargo; }
}
