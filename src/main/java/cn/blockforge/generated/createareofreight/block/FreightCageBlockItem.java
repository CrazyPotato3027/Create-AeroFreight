// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.context.BlockPlaceContext;

import java.util.ArrayList;
import java.util.List;

public final class FreightCageBlockItem extends FreightLayerBlockItem {
    public FreightCageBlockItem(FreightCageBlock block, Properties properties) {
        super(block, properties);
    }

    @Override
    List<BlockPos> planLayer(ServerLevel level, BlockPlaceContext context, BlockPos placed) {
        if (context.getItemInHand().has(DataComponents.BLOCK_ENTITY_DATA)) return List.of();
        var below = FreightCageLayout.cageAt(level, placed.below());
        if (below == null) return List.of();
        var box = below.layout();
        var root = box.root(level);
        if (box.width() == 1 || box.height() >= FreightCageLayout.maxHeight(box.width())
                || placed.getY() != box.anchor().getY() + box.height() || root == null || root.occupied()
                || !box.complete(level)) return List.of();

        List<BlockPos> layer = new ArrayList<>();
        for (int x = 0; x < box.width(); x++) {
            for (int z = 0; z < box.width(); z++) {
                BlockPos target = box.at(x, box.height(), z);
                if (target.equals(placed)) continue;
                var existing = FreightCageLayout.cageAt(level, target);
                if (existing != null) {
                    if (existing.occupied() || existing.layout().width() != 1) return List.of();
                    continue;
                }
                layer.add(target);
            }
        }
        return layer;
    }
}
