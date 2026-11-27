// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;

/** 已登记货物中的一个方块即将因已确认的破坏行为消失时发布。 */
public final class CargoDamagedEvent extends FreightCargoEvent {
    private final BlockPos blockPosition;
    private final BlockState blockState;
    private final ServerPlayer actor;
    private final CargoDamageCause cause;

    public CargoDamagedEvent(ServerLevel level, FreightCargoSnapshot cargo, BlockPos blockPosition,
                             BlockState blockState, ServerPlayer actor, CargoDamageCause cause) {
        super(level, cargo);
        this.blockPosition = Objects.requireNonNull(blockPosition, "blockPosition").immutable();
        this.blockState = Objects.requireNonNull(blockState, "blockState");
        this.actor = actor;
        this.cause = Objects.requireNonNull(cause, "cause");
    }

    /** Sable 子世界内的方块坐标。 */
    public BlockPos blockPosition() { return blockPosition; }
    public BlockState blockState() { return blockState; }
    public ServerPlayer actor() { return actor; }
    public CargoDamageCause cause() { return cause; }
}
