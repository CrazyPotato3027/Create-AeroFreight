// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;
import dev.latvian.mods.kubejs.event.EventTargetType;
import dev.latvian.mods.kubejs.event.TargetedEventHandler;
import net.minecraft.resources.ResourceLocation;

/** KubeJS 中公开为 {@code AeroFreightEvents} 的事件目录。 */
public interface AeroFreightKubeJSEvents {
    EventGroup GROUP = EventGroup.of("AeroFreightEvents");

    EventHandler REGISTER_REWARD_POOLS = GROUP.startup("registerRewardPools",
            () -> RegisterRewardPoolsKubeEvent.class);
    EventHandler REGISTER_REWARD_PRESETS = GROUP.startup("registerRewardPresets",
            () -> RegisterRewardPresetsKubeEvent.class);
    EventHandler REGISTER_CARGO_SPECIFICATIONS = GROUP.startup("registerCargoSpecifications",
            () -> RegisterCargoSpecificationsKubeEvent.class);
    EventHandler REGISTER_MODIFIERS = GROUP.startup("registerModifiers",
            () -> RegisterModifiersKubeEvent.class);
    EventHandler REGISTER_STATION_STRUCTURES = GROUP.startup("registerStationStructures",
            () -> RegisterStationStructuresKubeEvent.class);
    EventHandler REGISTER_ORDER_INTRODUCTION_VARIABLES = GROUP.startup("registerOrderIntroductionVariables",
            () -> RegisterOrderIntroductionVariablesKubeEvent.class);

    EventHandler REGISTER_ECONOMIES = GROUP.startup("registerOrderEconomies",
            () -> RegisterOrderEconomyKubeEvent.class);
    EventHandler REGISTER_ORDER_PRICING = GROUP.startup("registerOrderPricing",
            () -> RegisterOrderEconomyKubeEvent.class);

    TargetedEventHandler<ResourceLocation> CUSTOMIZE_REWARD = GROUP.startup("customizeReward",
            () -> RewardCustomizeKubeEvent.class).supportsTarget(EventTargetType.ID);

    EventHandler ORDER_ACCEPTED = GROUP.server("orderAccepted",
            () -> LifecycleKubeEvents.OrderAccepted.class);
    EventHandler ORDER_COMPLETED = GROUP.server("orderCompleted",
            () -> LifecycleKubeEvents.OrderCompleted.class);
    EventHandler ORDER_CANCELLED = GROUP.server("orderCancelled",
            () -> LifecycleKubeEvents.OrderCancelled.class);
    EventHandler CARGO_GENERATED = GROUP.server("cargoGenerated",
            () -> LifecycleKubeEvents.CargoGenerated.class);
    EventHandler CARGO_DAMAGED = GROUP.server("cargoDamaged",
            () -> LifecycleKubeEvents.CargoDamaged.class);
    EventHandler CARGO_SUBMITTED = GROUP.server("cargoSubmitted",
            () -> LifecycleKubeEvents.CargoSubmitted.class);
    EventHandler CARGO_DELETED = GROUP.server("cargoDeleted",
            () -> LifecycleKubeEvents.CargoDeleted.class);
}
