// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.station;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * 野外配送站建筑布局的公共扩展边界。
 *
 * <p>所有变体共用配送站平台的标准占地、地基和净空规则，只负责在该范围内放置建筑内容。
 */
public interface StationStructureVariant {
    ResourceLocation id();

    int selectionWeight();

    void place(WorldGenLevel level, BlockPos anchor, BoundingBox chunkBox, int flags, RandomSource random);
}
