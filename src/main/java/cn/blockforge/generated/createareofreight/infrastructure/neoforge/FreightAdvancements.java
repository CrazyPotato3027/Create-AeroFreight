// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.api.event.OrderAcceptedEvent;
import cn.blockforge.generated.createareofreight.api.event.OrderCompletedEvent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;
import java.util.function.Supplier;

public final class FreightAdvancements {
    private static final DeferredRegister<CriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPE, GeneratedMod.MOD_ID);
    private static final Supplier<ActionTrigger> ACTION_TRIGGER = TRIGGERS.register("freight_action", ActionTrigger::new);

    private FreightAdvancements() {}

    public static void register(IEventBus modBus, IEventBus gameBus) {
        TRIGGERS.register(modBus);
        gameBus.addListener(FreightAdvancements::onOrderAccepted);
        gameBus.addListener(FreightAdvancements::onOrderCompleted);
    }

    public static void trigger(ServerPlayer player, Action action) {
        ACTION_TRIGGER.get().trigger(player, action);
    }

    private static void onOrderAccepted(OrderAcceptedEvent event) {
        trigger(event.owner(), Action.ACCEPT_ORDER);
    }

    private static void onOrderCompleted(OrderCompletedEvent event) {
        trigger(event.owner(), Action.COMPLETE_ORDER);
        var order = event.order();
        if (order.express() && order.deadline() > 0 && event.level().getGameTime() <= order.deadline()) {
            trigger(event.owner(), Action.COMPLETE_EXPRESS_ON_TIME);
        }
    }

    public enum Action implements StringRepresentable {
        BROWSE_STATION("browse_station"),
        ACCEPT_ORDER("accept_order"),
        BIND_COMPASS("bind_compass"),
        COMPLETE_ORDER("complete_order"),
        COMPLETE_EXPRESS_ON_TIME("complete_express_on_time"),
        REGISTER_STATION("register_station"),
        CLAIM_PLATFORM("claim_platform"),
        ADD_FRIEND_STATION("add_friend_station"),
        REFRESH_NORMAL_ORDER("refresh_normal_order"),
        START_BROADCAST("start_broadcast"),
        RECEIVE_BROADCAST("receive_broadcast");

        private static final Codec<Action> CODEC = StringRepresentable.fromEnum(Action::values);
        private final String id;

        Action(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    private static final class ActionTrigger extends SimpleCriterionTrigger<ActionInstance> {
        @Override
        public Codec<ActionInstance> codec() {
            return ActionInstance.CODEC;
        }

        void trigger(ServerPlayer player, Action action) {
            super.trigger(player, instance -> instance.action() == action);
        }
    }

    private record ActionInstance(Optional<ContextAwarePredicate> player, Action action)
            implements SimpleCriterionTrigger.SimpleInstance {
        private static final Codec<ActionInstance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(ActionInstance::player),
                Action.CODEC.fieldOf("action").forGetter(ActionInstance::action)
        ).apply(instance, ActionInstance::new));
    }
}
