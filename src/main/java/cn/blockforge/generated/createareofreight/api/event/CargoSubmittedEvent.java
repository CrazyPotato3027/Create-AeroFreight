// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;

/** 目标站点已确认货物并接受本次提交后发布。 */
public final class CargoSubmittedEvent extends FreightCargoEvent {
    private final FreightOrderSnapshot order;
    private final ServerPlayer carrier;
    private final ServerPlayer submitter;
    private final BlockPos destinationStation;

    public CargoSubmittedEvent(ServerLevel level, FreightCargoSnapshot cargo, FreightOrderSnapshot order,
                               ServerPlayer carrier, ServerPlayer submitter, BlockPos destinationStation) {
        super(level, cargo);
        this.order = Objects.requireNonNull(order, "order");
        this.carrier = Objects.requireNonNull(carrier, "carrier");
        this.submitter = Objects.requireNonNull(submitter, "submitter");
        this.destinationStation = Objects.requireNonNull(destinationStation, "destinationStation").immutable();
    }

    public FreightOrderSnapshot order() { return order; }
    public ServerPlayer carrier() { return carrier; }
    public ServerPlayer submitter() { return submitter; }
    public BlockPos destinationStation() { return destinationStation; }
}
