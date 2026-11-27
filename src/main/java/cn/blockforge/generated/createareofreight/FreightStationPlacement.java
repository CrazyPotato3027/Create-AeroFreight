// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.infrastructure.minecraft.WildStationTemplateService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

final class FreightStationPlacement {
    private FreightStationPlacement() {}

    static BoundingBox bounds(BlockPos anchor) {
        return bounds(anchor, "default.nbt");
    }

    static BoundingBox bounds(BlockPos anchor, String templateFile) {
        WildStationTemplateService.Layout layout = WildStationTemplateService.layout(templateFile);
        if (layout != null) {
            return WildStationTemplateService.bounds(anchor, layout, FreightStationTerrain.SUPPORT_DEPTH,
                    FreightStationTerrain.CLEARANCE_HEIGHT);
        }
        return new BoundingBox(anchor.getX() + FreightStationLayout.MIN_X_OFFSET,
                anchor.getY() + FreightStationLayout.MIN_Y_OFFSET - FreightStationTerrain.SUPPORT_DEPTH,
                anchor.getZ() + FreightStationLayout.MIN_Z_OFFSET,
                anchor.getX() + FreightStationLayout.MAX_X_OFFSET,
                Math.max(anchor.getY() + FreightStationLayout.MAX_Y_OFFSET,
                        anchor.getY() + FreightStationLayout.MIN_Y_OFFSET + FreightStationTerrain.CLEARANCE_HEIGHT),
                anchor.getZ() + FreightStationLayout.MAX_Z_OFFSET);
    }

    static boolean canPlace(WorldGenLevel level, BlockPos anchor, StructurePiece self) {
        return canPlace(level, anchor, "default.nbt", self);
    }

    static boolean canPlace(WorldGenLevel level, BlockPos anchor, String templateFile, StructurePiece self) {
        BoundingBox box = bounds(anchor, templateFile);
        if (box.minY() <= level.getMinBuildHeight() || box.maxY() >= level.getMaxBuildHeight()) return false;
        // Inspect the entire footprint before any chunk writes its part of the station.
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) return false;
                var chunk = level.getChunk(cx, cz, ChunkStatus.STRUCTURE_REFERENCES);
                for (var entry : chunk.getAllReferences().entrySet()) {
                    for (long reference : entry.getValue()) {
                        ChunkPos startChunk = new ChunkPos(reference);
                        // Neighbor references can point outside this generation region. Never load them.
                        if (!level.hasChunk(startChunk.x, startChunk.z)) return false;
                        StructureStart start = level.getChunk(startChunk.x, startChunk.z, ChunkStatus.STRUCTURE_STARTS)
                                .getStartForStructure(entry.getKey());
                        if (conflicts(start, self, box)) return false;
                    }
                }
                for (StructureStart start : chunk.getAllStarts().values()) {
                    if (conflicts(start, self, box)) return false;
                }
            }
        }
        int stationBaseY = stationBaseY(anchor, templateFile);
        int supportMinY = supportMinY(level, stationBaseY);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                boolean hasSupport = false;
                for (int y = stationBaseY - 1; y >= supportMinY; y--) {
                    cursor.set(x, y, z);
                    BlockState state = level.getBlockState(cursor);
                    if (isGround(level, cursor, state) || isWaterSurface(state, cursor, stationBaseY)) {
                        hasSupport = true;
                        break;
                    }
                    // 树干、枝干等普通固体可以穿过后继续寻找地面；它们会由
                    // 布局方块覆盖或留在平台下方。水面也属于有效承重点，平台会
                    // 在该高度覆盖水块；其它流体和方块实体不能安全跨越。
                    if (state.hasBlockEntity() || !state.getFluidState().isEmpty()) return false;
                }
                // 每一列都必须在搜索深度内接到地面，保证平滑石地基不会在底部悬空。
                if (!hasSupport) return false;
                for (int y = stationBaseY; y <= box.maxY(); y++) {
                    // 平台及其上方是交货空间：树叶、雪、可替换方块和普通固体
                    // 都在结构写入前清理；流体和方块实体保留为危险位置并拒绝生成。
                    cursor.set(x, y, z);
                    if (!canClearHeadroom(level.getBlockState(cursor))) return false;
                }
            }
        }
        return true;
    }

    private static boolean conflicts(StructureStart start, StructurePiece self, BoundingBox box) {
        if (start == null || !start.isValid()) return false;
        if (start.getPieces().stream().anyMatch(piece -> piece == self)) return false;
        return start.getBoundingBox().intersects(box);
    }

    private static boolean isGround(WorldGenLevel level, BlockPos pos, BlockState state) {
        return !state.hasBlockEntity() && state.getFluidState().isEmpty()
                && state.isFaceSturdy(level, pos, Direction.UP)
                && (state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.TERRACOTTA)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.BEDROCK));
    }

    private static boolean isWaterSurface(BlockState state, BlockPos pos, int stationBaseY) {
        return pos.getY() == stationBaseY - 1 && state.is(Blocks.WATER);
    }

    static boolean canClear(BlockState state) {
        return !state.hasBlockEntity() && state.getFluidState().isEmpty()
                && (state.isAir() || state.canBeReplaced() || state.is(BlockTags.LEAVES));
    }

    static void prepareGround(WorldGenLevel level, BlockPos anchor, BoundingBox chunkBox, int flags) {
        prepareGround(level, anchor, "default.nbt", chunkBox, flags);
    }

    static void prepareGround(WorldGenLevel level, BlockPos anchor, String templateFile,
                              BoundingBox chunkBox, int flags) {
        BoundingBox box = bounds(anchor, templateFile);
        int stationBaseY = stationBaseY(anchor, templateFile);
        int foundationMinY = supportMinY(level, stationBaseY);
        int minX = Math.max(box.minX(), chunkBox.minX());
        int maxX = Math.min(box.maxX(), chunkBox.maxX());
        int minZ = Math.max(box.minZ(), chunkBox.minZ());
        int maxZ = Math.min(box.maxZ(), chunkBox.maxZ());
        if (minX > maxX || minZ > maxZ) return;
        int foundationStartY = Math.min(stationBaseY - 1, chunkBox.maxY());
        int foundationEndY = Math.max(foundationMinY, chunkBox.minY());
        int headroomStartY = Math.max(stationBaseY, chunkBox.minY());
        int headroomEndY = Math.min(box.maxY(), chunkBox.maxY());
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                // 从完整 NBT 蓝图的底面下一格开始一直填到真实地面，
                // 让抬高到崎岖地形上方的站点也拥有连续的平滑石地基。
                for (int y = foundationStartY; y >= foundationEndY; y--) {
                    cursor.set(x, y, z);
                    BlockState state = level.getBlockState(cursor);
                    if (isGround(level, cursor, state)) break;
                    if (state.hasBlockEntity() || !state.getFluidState().isEmpty()) break;
                    level.setBlock(cursor, Blocks.SMOOTH_STONE.defaultBlockState(), flags);
                }
                for (int y = headroomStartY; y <= headroomEndY; y++) {
                    cursor.set(x, y, z);
                    BlockState state = level.getBlockState(cursor);
                    if (!state.isAir() && canClearHeadroom(state)) {
                        level.setBlock(cursor, Blocks.AIR.defaultBlockState(), flags);
                    }
                }
            }
        }
    }

    private static int stationBaseY(BlockPos anchor, String templateFile) {
        WildStationTemplateService.Layout layout = WildStationTemplateService.layout(templateFile);
        return layout == null ? anchor.getY() + FreightStationLayout.MIN_Y_OFFSET : layout.bottomY(anchor);
    }

    private static int supportMinY(WorldGenLevel level, int stationBaseY) {
        return Math.max(level.getMinBuildHeight(), stationBaseY - FreightStationTerrain.SUPPORT_DEPTH);
    }

    private static boolean canClearHeadroom(BlockState state) {
        return !state.hasBlockEntity() && state.getFluidState().isEmpty() && !state.is(Blocks.BEDROCK);
    }
}
