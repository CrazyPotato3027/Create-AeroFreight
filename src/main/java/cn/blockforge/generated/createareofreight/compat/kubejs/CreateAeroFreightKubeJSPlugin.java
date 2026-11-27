// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.kubejs;

import cn.blockforge.generated.createareofreight.api.CreateAeroFreightApi;
import cn.blockforge.generated.createareofreight.api.event.CargoDamagedEvent;
import cn.blockforge.generated.createareofreight.api.event.CargoDeletedEvent;
import cn.blockforge.generated.createareofreight.api.event.CargoGeneratedEvent;
import cn.blockforge.generated.createareofreight.api.event.CargoSubmittedEvent;
import cn.blockforge.generated.createareofreight.api.event.OrderAcceptedEvent;
import cn.blockforge.generated.createareofreight.api.event.OrderCancelledEvent;
import cn.blockforge.generated.createareofreight.api.event.OrderCompletedEvent;
import cn.blockforge.generated.createareofreight.api.reward.RewardStackContext;
import cn.blockforge.generated.createareofreight.api.reward.RewardStackCustomizer;
import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.ScriptManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 可选的 KubeJS 原生桥接。该类只由 KubeJS 的插件发现器加载，主模组不直接引用它。
 */
public final class CreateAeroFreightKubeJSPlugin implements KubeJSPlugin {
    private static final AtomicBoolean INITIALIZED = new AtomicBoolean();
    private static final AtomicBoolean REGISTRATIONS_POSTED = new AtomicBoolean();

    @Override
    public void registerEvents(EventGroupRegistry registry) {
        registry.register(AeroFreightKubeJSEvents.GROUP);
    }

    @Override
    public void init() {
        if (!INITIALIZED.compareAndSet(false, true)) return;

        CreateAeroFreightApi.registerRewardStackCustomizer(new KubeJSRewardStackCustomizer());
        NeoForge.EVENT_BUS.addListener(CreateAeroFreightKubeJSPlugin::onOrderAccepted);
        NeoForge.EVENT_BUS.addListener(CreateAeroFreightKubeJSPlugin::onOrderCompleted);
        NeoForge.EVENT_BUS.addListener(CreateAeroFreightKubeJSPlugin::onOrderCancelled);
        NeoForge.EVENT_BUS.addListener(CreateAeroFreightKubeJSPlugin::onCargoGenerated);
        NeoForge.EVENT_BUS.addListener(CreateAeroFreightKubeJSPlugin::onCargoDamaged);
        NeoForge.EVENT_BUS.addListener(CreateAeroFreightKubeJSPlugin::onCargoSubmitted);
        NeoForge.EVENT_BUS.addListener(CreateAeroFreightKubeJSPlugin::onCargoDeleted);
    }

    /** 启动脚本已加载后只发布一次静态注册事件，防止脚本重载产生重复 ID。 */
    @Override
    public void afterScriptsLoaded(ScriptManager manager) {
        if (!manager.scriptType.isStartup()) return;
        if (!REGISTRATIONS_POSTED.compareAndSet(false, true)) return;

        RegisterRewardPresetsKubeEvent presets = new RegisterRewardPresetsKubeEvent();
        AeroFreightKubeJSEvents.REGISTER_REWARD_PRESETS.post(presets);
        presets.registerAll();

        RegisterRewardPoolsKubeEvent rewards = new RegisterRewardPoolsKubeEvent();
        AeroFreightKubeJSEvents.REGISTER_REWARD_POOLS.post(rewards);
        rewards.registerAll();

        AeroFreightKubeJSEvents.REGISTER_CARGO_SPECIFICATIONS.post(
                new RegisterCargoSpecificationsKubeEvent());
        AeroFreightKubeJSEvents.REGISTER_MODIFIERS.post(new RegisterModifiersKubeEvent());
        AeroFreightKubeJSEvents.REGISTER_STATION_STRUCTURES.post(
                new RegisterStationStructuresKubeEvent());
        AeroFreightKubeJSEvents.REGISTER_ORDER_INTRODUCTION_VARIABLES.post(
                new RegisterOrderIntroductionVariablesKubeEvent());
        AeroFreightKubeJSEvents.REGISTER_ECONOMIES.post(new RegisterOrderEconomyKubeEvent());
        AeroFreightKubeJSEvents.REGISTER_ORDER_PRICING.post(new RegisterOrderEconomyKubeEvent());
    }

    private static void onOrderAccepted(OrderAcceptedEvent event) {
        if (AeroFreightKubeJSEvents.ORDER_ACCEPTED.hasListeners()) {
            AeroFreightKubeJSEvents.ORDER_ACCEPTED.post(new LifecycleKubeEvents.OrderAccepted(event));
        }
    }

    private static void onOrderCompleted(OrderCompletedEvent event) {
        if (AeroFreightKubeJSEvents.ORDER_COMPLETED.hasListeners()) {
            AeroFreightKubeJSEvents.ORDER_COMPLETED.post(new LifecycleKubeEvents.OrderCompleted(event));
        }
    }

    private static void onOrderCancelled(OrderCancelledEvent event) {
        if (AeroFreightKubeJSEvents.ORDER_CANCELLED.hasListeners()) {
            AeroFreightKubeJSEvents.ORDER_CANCELLED.post(new LifecycleKubeEvents.OrderCancelled(event));
        }
    }

    private static void onCargoGenerated(CargoGeneratedEvent event) {
        if (AeroFreightKubeJSEvents.CARGO_GENERATED.hasListeners()) {
            AeroFreightKubeJSEvents.CARGO_GENERATED.post(new LifecycleKubeEvents.CargoGenerated(event));
        }
    }

    private static void onCargoDamaged(CargoDamagedEvent event) {
        if (AeroFreightKubeJSEvents.CARGO_DAMAGED.hasListeners()) {
            AeroFreightKubeJSEvents.CARGO_DAMAGED.post(new LifecycleKubeEvents.CargoDamaged(event));
        }
    }

    private static void onCargoSubmitted(CargoSubmittedEvent event) {
        if (AeroFreightKubeJSEvents.CARGO_SUBMITTED.hasListeners()) {
            AeroFreightKubeJSEvents.CARGO_SUBMITTED.post(new LifecycleKubeEvents.CargoSubmitted(event));
        }
    }

    private static void onCargoDeleted(CargoDeletedEvent event) {
        if (AeroFreightKubeJSEvents.CARGO_DELETED.hasListeners()) {
            AeroFreightKubeJSEvents.CARGO_DELETED.post(new LifecycleKubeEvents.CargoDeleted(event));
        }
    }

    private static final class KubeJSRewardStackCustomizer implements RewardStackCustomizer {
        @Override
        public String id() {
            return "create_aerofreight:kubejs";
        }

        @Override
        public boolean supports(ResourceLocation itemId) {
            return AeroFreightKubeJSEvents.CUSTOMIZE_REWARD.hasListeners(itemId);
        }

        @Override
        public ItemStack customize(ResourceLocation itemId, ItemStack stack, RewardStackContext context) {
            RewardCustomizeKubeEvent event = new RewardCustomizeKubeEvent(itemId, stack, context);
            AeroFreightKubeJSEvents.CUSTOMIZE_REWARD.post(event, itemId);
            return event.getStack();
        }
    }
}
