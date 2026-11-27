// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.minecraft;

import cn.blockforge.generated.createareofreight.FreightStationLayout;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.api.station.StationStructureVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** 当前内置配送站蓝图的布局适配器。 */
public final class EmbeddedFreightStationVariant implements StationStructureVariant {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(
            GeneratedMod.MOD_ID, "embedded/default_freight_station");

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public int selectionWeight() {
        return 1;
    }

    @Override
    public void place(WorldGenLevel level, BlockPos anchor, BoundingBox chunkBox, int flags, RandomSource random) {
        BlockPos origin = anchor.offset(FreightStationLayout.MIN_X_OFFSET,
                FreightStationLayout.MIN_Y_OFFSET, FreightStationLayout.MIN_Z_OFFSET);
        FreightStationLayout.place(level, origin, chunkBox, flags, random);
    }
}
