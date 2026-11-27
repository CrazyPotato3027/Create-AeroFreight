// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.order;

import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** Read-only order data available before a player accepts the order. */
public record OrderIntroductionVariableContext(
        String orderId, String templateId, OrderTemplateSource templateSource, String orderType, boolean express,
        String cargoType, String cargoTemplate, int width, int height, int length, int weight,
        int distanceBlocks, String rewardPool, int rewardScalePercent, int payout, long timeLimitTicks,
        boolean generalRewardsEnabled, boolean specialRewardsEnabled, boolean experienceRewardEnabled,
        ResourceLocation dimension, BlockPos sourceStation, BlockPos destination, String destinationName) {
    public OrderIntroductionVariableContext {
        sourceStation = sourceStation.immutable();
        destination = destination.immutable();
    }
}
