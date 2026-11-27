// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station.structure;

import cn.blockforge.generated.createareofreight.api.station.StationStructureVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** 可注册、可确定性选择的野外配送站布局目录。 */
public interface StationStructureCatalog {
    void register(StationStructureVariant variant);

    StationStructureVariant defaultVariant();

    StationStructureVariant resolveOrDefault(ResourceLocation id);

    StationStructureVariant select(long worldSeed, BlockPos anchor);

    List<StationStructureVariant> variants();
}
