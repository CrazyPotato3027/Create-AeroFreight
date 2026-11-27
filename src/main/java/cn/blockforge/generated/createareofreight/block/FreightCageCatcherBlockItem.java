// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;

import java.util.ArrayList;
import java.util.List;

public final class FreightCageCatcherBlockItem extends FreightLayerBlockItem {
    public FreightCageCatcherBlockItem(FreightCageCatcherBlock block, Properties properties) {
        super(block, properties);
    }

    @Override
    List<BlockPos> planLayer(ServerLevel level, BlockPlaceContext context, BlockPos placed) {
        var box = FreightCageCatcherBlock.cageBelow(level, placed);
        if (box == null || !box.complete(level)) return List.of();

        List<BlockPos> layer = new ArrayList<>();
        for (BlockPos target : FreightCageCatcherBlock.roofCells(box)) {
            if (!level.hasChunkAt(target)) return List.of();
            if (!target.equals(placed) && !level.getBlockState(target).is(getBlock())) layer.add(target.immutable());
        }
        return layer;
    }
}
