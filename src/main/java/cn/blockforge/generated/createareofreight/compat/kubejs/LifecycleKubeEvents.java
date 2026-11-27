// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.kubejs;

import cn.blockforge.generated.createareofreight.api.event.CargoDamagedEvent;
import cn.blockforge.generated.createareofreight.api.event.CargoDeletedEvent;
import cn.blockforge.generated.createareofreight.api.event.CargoGeneratedEvent;
import cn.blockforge.generated.createareofreight.api.event.CargoSubmittedEvent;
import cn.blockforge.generated.createareofreight.api.event.FreightCargoEvent;
import cn.blockforge.generated.createareofreight.api.event.FreightCargoSnapshot;
import cn.blockforge.generated.createareofreight.api.event.FreightOrderEvent;
import cn.blockforge.generated.createareofreight.api.event.FreightOrderSnapshot;
import cn.blockforge.generated.createareofreight.api.event.OrderAcceptedEvent;
import cn.blockforge.generated.createareofreight.api.event.OrderCancelledEvent;
import cn.blockforge.generated.createareofreight.api.event.OrderCompletedEvent;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/** NeoForge 公共生命周期事件的只读 KubeJS 视图。 */
public final class LifecycleKubeEvents {
    private LifecycleKubeEvents() {}

    public abstract static class Order implements KubeEvent {
        private final FreightOrderEvent source;

        protected Order(FreightOrderEvent source) { this.source = source; }

        public ServerLevel getLevel() { return source.level(); }
        public UUID getOwnerId() { return source.ownerId(); }
        public ServerPlayer getOwner() { return source.owner(); }
        public FreightOrderSnapshot getOrder() { return source.order(); }
        public String getOrderId() { return source.order().id(); }
        public String getTemplateId() { return source.order().templateId(); }
        public String getTemplateSource() { return source.order().templateSource().serializedName(); }
    }

    public static final class OrderAccepted extends Order {
        OrderAccepted(OrderAcceptedEvent source) { super(source); }
    }

    public static final class OrderCompleted extends Order {
        private final OrderCompletedEvent source;

        OrderCompleted(OrderCompletedEvent source) {
            super(source);
            this.source = source;
        }

        public ServerPlayer getSubmitter() { return source.submitter(); }
        public BlockPos getDestinationStation() { return source.destinationStation(); }
    }

    public static final class OrderCancelled extends Order {
        private final OrderCancelledEvent source;

        OrderCancelled(OrderCancelledEvent source) {
            super(source);
            this.source = source;
        }

        public String getReason() { return source.reason().name().toLowerCase(java.util.Locale.ROOT); }
    }

    public abstract static class Cargo implements KubeEvent {
        private final FreightCargoEvent source;

        protected Cargo(FreightCargoEvent source) { this.source = source; }

        public ServerLevel getLevel() { return source.level(); }
        public FreightCargoSnapshot getCargo() { return source.cargo(); }
        public UUID getCargoId() { return source.cargo().cargoId(); }
        public String getOrderId() { return source.cargo().orderId(); }
    }

    public static final class CargoGenerated extends Cargo {
        private final CargoGeneratedEvent source;

        CargoGenerated(CargoGeneratedEvent source) {
            super(source);
            this.source = source;
        }

        public ServerPlayer getActor() { return source.actor(); }
        public String getReason() { return source.reason().name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final class CargoDamaged extends Cargo {
        private final CargoDamagedEvent source;

        CargoDamaged(CargoDamagedEvent source) {
            super(source);
            this.source = source;
        }

        public BlockPos getBlockPosition() { return source.blockPosition(); }
        public BlockState getBlockState() { return source.blockState(); }
        public ServerPlayer getActor() { return source.actor(); }
        public String getCause() { return source.cause().name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final class CargoSubmitted extends Cargo {
        private final CargoSubmittedEvent source;

        CargoSubmitted(CargoSubmittedEvent source) {
            super(source);
            this.source = source;
        }

        public FreightOrderSnapshot getOrder() { return source.order(); }
        public ServerPlayer getCarrier() { return source.carrier(); }
        public ServerPlayer getSubmitter() { return source.submitter(); }
        public BlockPos getDestinationStation() { return source.destinationStation(); }
    }

    public static final class CargoDeleted extends Cargo {
        private final CargoDeletedEvent source;

        CargoDeleted(CargoDeletedEvent source) {
            super(source);
            this.source = source;
        }

        public ServerPlayer getActor() { return source.actor(); }
        public String getReason() { return source.reason().name().toLowerCase(java.util.Locale.ROOT); }
    }
}
