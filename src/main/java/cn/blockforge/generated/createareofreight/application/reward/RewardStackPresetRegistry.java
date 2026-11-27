// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.reward;

import cn.blockforge.generated.createareofreight.api.reward.RewardStackPreset;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

/** 数据组件预设的稳定注册表。 */
public interface RewardStackPresetRegistry {
    void register(RewardStackPreset preset);

    Optional<RewardStackPreset> find(ResourceLocation id);

    List<ResourceLocation> ids();
}
