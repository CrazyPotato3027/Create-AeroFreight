// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.reward;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;

/** 构造一组锁定奖励时提供给兼容模组的稳定上下文。 */
public record RewardStackContext(RegistryAccess registries, long rewardSeed, int stackIndex,
                                 ResourceLocation presetId) {
    public RewardStackContext(RegistryAccess registries, long rewardSeed, int stackIndex) {
        this(registries, rewardSeed, stackIndex, null);
    }
}
