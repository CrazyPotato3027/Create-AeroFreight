// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

import cn.blockforge.generated.createareofreight.api.economy.OrderEconomy;
import net.minecraft.core.BlockPos;

import java.util.Objects;
import java.util.UUID;

/**
 * 订单生命周期事件使用的不可变快照。
 *
 * <p>该类型有意不暴露模组内部的活动订单实现，便于兼容模组跨版本保存或转发所需字段。
 * 生物订单和无法解析货物 UUID 的旧订单没有 {@code cargoId}，只有生物订单提供 {@code animalRequirement}。
 */
public record FreightOrderSnapshot(String id, String templateId, OrderTemplateSource templateSource,
                                   String cargoType, String rewardPool, String orderType,
                                   boolean express, int distanceBlocks, int weight,
                                   int width, int height, int length, int payout,
                                   long timeLimitTicks, int rewardScalePercent, long rewardSeed,
                                   long acceptedAt, long deadline, BlockPos sourceStation,
                                   BlockPos destination, String destinationName, BlockPos cargoOrigin,
                                   UUID cargoId, String modifierData, double deliveryIntegrity,
                                   boolean generalRewardsEnabled, boolean specialRewardsEnabled,
                                   boolean experienceRewardEnabled, AnimalOrderRequirement animalRequirement,
                                   OrderEconomy.Price economy) {
    public FreightOrderSnapshot {
        id = Objects.requireNonNull(id, "id");
        templateId = templateId == null ? "" : templateId;
        templateSource = Objects.requireNonNull(templateSource, "templateSource");
        cargoType = Objects.requireNonNull(cargoType, "cargoType");
        rewardPool = Objects.requireNonNull(rewardPool, "rewardPool");
        orderType = Objects.requireNonNull(orderType, "orderType");
        sourceStation = Objects.requireNonNull(sourceStation, "sourceStation").immutable();
        destination = Objects.requireNonNull(destination, "destination").immutable();
        destinationName = Objects.requireNonNull(destinationName, "destinationName");
        cargoOrigin = Objects.requireNonNull(cargoOrigin, "cargoOrigin").immutable();
        modifierData = Objects.requireNonNull(modifierData, "modifierData");
        deliveryIntegrity = Math.max(0.0D, Math.min(1.0D, deliveryIntegrity));
    }

    /** Compatibility constructor for extensions compiled before order economy support. */
    public FreightOrderSnapshot(String id, String templateId, OrderTemplateSource templateSource,
                                String cargoType, String rewardPool, String orderType,
                                boolean express, int distanceBlocks, int weight,
                                int width, int height, int length, int payout,
                                long timeLimitTicks, int rewardScalePercent, long rewardSeed,
                                long acceptedAt, long deadline, BlockPos sourceStation, BlockPos destination,
                                String destinationName, BlockPos cargoOrigin, UUID cargoId, String modifierData,
                                double deliveryIntegrity, boolean generalRewardsEnabled, boolean specialRewardsEnabled,
                                boolean experienceRewardEnabled, AnimalOrderRequirement animalRequirement) {
        this(id, templateId, templateSource, cargoType, rewardPool, orderType, express, distanceBlocks, weight,
                width, height, length, payout, timeLimitTicks, rewardScalePercent, rewardSeed, acceptedAt, deadline,
                sourceStation, destination, destinationName, cargoOrigin, cargoId, modifierData, deliveryIntegrity,
                generalRewardsEnabled, specialRewardsEnabled, experienceRewardEnabled, animalRequirement, null);
    }

    /** Compatibility constructor for extensions compiled before live-animal orders. */
    public FreightOrderSnapshot(String id, String templateId, OrderTemplateSource templateSource,
                                String cargoType, String rewardPool, String orderType,
                                boolean express, int distanceBlocks, int weight,
                                int width, int height, int length, int payout,
                                long timeLimitTicks, int rewardScalePercent, long rewardSeed,
                                long acceptedAt, long deadline, BlockPos sourceStation, BlockPos destination,
                                String destinationName, BlockPos cargoOrigin, UUID cargoId, String modifierData,
                                double deliveryIntegrity, boolean generalRewardsEnabled, boolean specialRewardsEnabled,
                                boolean experienceRewardEnabled) {
        this(id, templateId, templateSource, cargoType, rewardPool, orderType, express, distanceBlocks, weight,
                width, height, length, payout, timeLimitTicks, rewardScalePercent, rewardSeed, acceptedAt, deadline,
                sourceStation, destination, destinationName, cargoOrigin, cargoId, modifierData, deliveryIntegrity,
                generalRewardsEnabled, specialRewardsEnabled, experienceRewardEnabled, null);
    }

    /** API 版本 7 至 10 的构造签名，默认发放所有原生奖励。 */
    public FreightOrderSnapshot(String id, String templateId, OrderTemplateSource templateSource,
                                String cargoType, String rewardPool, String orderType,
                                boolean express, int distanceBlocks, int weight,
                                int width, int height, int length, int payout,
                                long timeLimitTicks, int rewardScalePercent, long rewardSeed,
                                long acceptedAt, long deadline, BlockPos sourceStation,
                                BlockPos destination, String destinationName, BlockPos cargoOrigin,
                                UUID cargoId, String modifierData, double deliveryIntegrity) {
        this(id, templateId, templateSource, cargoType, rewardPool, orderType, express,
                distanceBlocks, weight, width, height, length, payout, timeLimitTicks,
                rewardScalePercent, rewardSeed, acceptedAt, deadline, sourceStation, destination,
                destinationName, cargoOrigin, cargoId, modifierData, deliveryIntegrity, true, true, true);
    }

    /** API 版本 6 的兼容构造器；无法恢复模板来源的数据明确标记为 UNKNOWN。 */
    public FreightOrderSnapshot(String id, String cargoType, String rewardPool, String orderType,
                                boolean express, int distanceBlocks, int weight,
                                int width, int height, int length, int payout,
                                long timeLimitTicks, int rewardScalePercent, long rewardSeed,
                                long acceptedAt, long deadline, BlockPos sourceStation,
                                BlockPos destination, String destinationName, BlockPos cargoOrigin,
                                UUID cargoId, String modifierData, double deliveryIntegrity) {
        this(id, "", OrderTemplateSource.UNKNOWN, cargoType, rewardPool, orderType, express,
                distanceBlocks, weight, width, height, length, payout, timeLimitTicks,
                rewardScalePercent, rewardSeed, acceptedAt, deadline, sourceStation, destination,
                destinationName, cargoOrigin, cargoId, modifierData, deliveryIntegrity);
    }

    public boolean normalTemplate() {
        return templateSource == OrderTemplateSource.NORMAL;
    }

    public boolean specialTemplate() {
        return templateSource == OrderTemplateSource.SPECIAL;
    }

    public boolean modifierOrder() {
        return !modifierData.isBlank();
    }
}
