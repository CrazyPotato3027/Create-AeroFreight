// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.application.reward.ModPresence;
import net.neoforged.fml.ModList;

/** 通过 NeoForge 模组列表查询可选依赖。 */
public final class NeoForgeModPresence implements ModPresence {
    @Override
    public boolean isLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }
}
