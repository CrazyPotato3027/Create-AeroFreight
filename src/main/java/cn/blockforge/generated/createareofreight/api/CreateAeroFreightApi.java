// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api;

import cn.blockforge.generated.createareofreight.api.cargo.CargoSpecification;
import cn.blockforge.generated.createareofreight.api.order.OrderIntroductionVariable;
import cn.blockforge.generated.createareofreight.application.order.OrderIntroductionVariables;
import cn.blockforge.generated.createareofreight.api.reward.RewardPoolSource;
import cn.blockforge.generated.createareofreight.api.reward.RewardStackCustomizer;
import cn.blockforge.generated.createareofreight.api.reward.RewardStackPreset;
import cn.blockforge.generated.createareofreight.api.station.StationStructureVariant;
import cn.blockforge.generated.createareofreight.api.station.StationStructureSet;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.ExternalStationStructures;
import cn.blockforge.generated.createareofreight.bootstrap.CargoServices;
import cn.blockforge.generated.createareofreight.bootstrap.RewardServices;
import cn.blockforge.generated.createareofreight.bootstrap.StationServices;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.TemplateFreightStationVariant;
import cn.blockforge.generated.createareofreight.modifier.ModifierCatalog;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierDefinition;
import cn.blockforge.generated.createareofreight.api.economy.OrderEconomy;
import cn.blockforge.generated.createareofreight.application.order.OrderEconomyRegistry;
import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;
import java.util.List;

/**
 * 其他模组接入 Create Aero Freight 的稳定入口。
 *
 * <p>兼容模组应在自身启动阶段完成注册，业务代码不需要访问本模组的 bootstrap 或 infrastructure 包。
 * 订单和货物生命周期通知位于 {@code api.event} 包，通过 {@code NeoForge.EVENT_BUS} 订阅。
 */
public final class CreateAeroFreightApi {
    public static final int VERSION = 14;

    private CreateAeroFreightApi() {}

    /** Registers a server-side transaction adapter during mod startup. */
    public static void registerEconomyProvider(ResourceLocation id, OrderEconomy.Provider provider) {
        OrderEconomyRegistry.registerProvider(id, provider);
    }

    public static void registerOrderCurrency(OrderEconomy.Currency currency) {
        OrderEconomyRegistry.registerCurrency(currency);
    }

    public static void registerOrderPricing(ResourceLocation id, OrderEconomy.PricingRule rule) {
        OrderEconomyRegistry.registerRule(id, rule);
    }

    public static void bindOrderPricing(OrderTemplateSource source, String templateId, ResourceLocation ruleId) {
        OrderEconomyRegistry.bind(source, templateId, ruleId);
    }

    /** Registers a namespaced placeholder during mod startup. */
    public static void registerOrderIntroductionVariable(ResourceLocation id, OrderIntroductionVariable provider) {
        OrderIntroductionVariables.register(id, provider);
    }

    public static void registerRewardPoolSource(RewardPoolSource source) {
        RewardServices.pools().register(Objects.requireNonNull(source, "source"));
    }

    public static void registerRewardStackCustomizer(RewardStackCustomizer customizer) {
        RewardServices.stacks().register(Objects.requireNonNull(customizer, "customizer"));
    }

    /** 注册可由奖励配置稳定引用的数据组件预设。 */
    public static void registerRewardStackPreset(RewardStackPreset preset) {
        RewardServices.presets().register(Objects.requireNonNull(preset, "preset"));
    }

    public static List<ResourceLocation> rewardStackPresetIds() {
        return RewardServices.presets().ids();
    }

    /** 注册新的货物物理规格；ID 和尺寸均必须保持全局唯一。 */
    public static void registerCargoSpecification(CargoSpecification specification) {
        CargoServices.specifications().register(Objects.requireNonNull(specification, "specification"));
    }

    /** 返回按注册顺序排列的不可变规格快照。 */
    public static List<CargoSpecification> cargoSpecifications() {
        return CargoServices.specifications().specifications();
    }

    /** 注册词条。自定义词条仅在玩家选中时生效，同组互斥；发布后应保持 ID 稳定。 */
    public static void registerModifier(ModifierDefinition definition, boolean defaultForCategory) {
        ModifierCatalog.register(Objects.requireNonNull(definition, "definition"), defaultForCategory);
    }

    public static List<ModifierDefinition> modifierDefinitions() {
        return ModifierCatalog.definitions();
    }

    public static void registerStationStructure(StationStructureVariant variant) {
        StationServices.structures().register(Objects.requireNonNull(variant, "variant"));
    }

    /** Makes selected structures from an existing worldgen structure set eligible for station discovery. */
    public static void registerStationStructureSet(StationStructureSet binding) {
        ExternalStationStructures.register(Objects.requireNonNull(binding, "binding"));
    }

    /** 注册符合标准配送站占地的 NBT 结构模板。 */
    public static void registerStationTemplate(ResourceLocation variantId, ResourceLocation templateId,
                                               int selectionWeight) {
        registerStationStructure(new TemplateFreightStationVariant(
                Objects.requireNonNull(variantId, "variantId"),
                Objects.requireNonNull(templateId, "templateId"),
                selectionWeight));
    }
}
