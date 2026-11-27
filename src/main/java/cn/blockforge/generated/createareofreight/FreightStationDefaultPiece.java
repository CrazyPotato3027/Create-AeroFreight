// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.bootstrap.StationServices;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** 模组默认配送站结构片段；始终在订单预测使用的确定性锚点完成放置。 */
public final class FreightStationDefaultPiece extends StructurePiece {
    private static final String TEMPLATE_TAG = "StationTemplate";

    private final BlockPos anchor;
    private final String templateFile;

    public FreightStationDefaultPiece(BlockPos anchor) {
        this(anchor, "default.nbt");
    }

    public FreightStationDefaultPiece(BlockPos anchor, String templateFile) {
        super(GeneratedMod.FREIGHT_STATION_DEFAULT_PIECE.get(), 0, FreightStationPlacement.bounds(anchor, templateFile));
        this.anchor = anchor.immutable();
        this.templateFile = templateFile == null || templateFile.isBlank() ? "default.nbt" : templateFile;
    }

    public FreightStationDefaultPiece(CompoundTag tag) {
        super(GeneratedMod.FREIGHT_STATION_DEFAULT_PIECE.get(), tag);
        this.anchor = new BlockPos(tag.getInt("AnchorX"), tag.getInt("AnchorY"), tag.getInt("AnchorZ"));
        this.templateFile = tag.contains(TEMPLATE_TAG) ? tag.getString(TEMPLATE_TAG) : "default.nbt";
    }

    public FreightStationDefaultPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        this(tag);
    }

    @Override
    protected synchronized void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("AnchorX", anchor.getX());
        tag.putInt("AnchorY", anchor.getY());
        tag.putInt("AnchorZ", anchor.getZ());
        tag.putString(TEMPLATE_TAG, templateFile);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                                          RandomSource random, BoundingBox chunkBox, ChunkPos chunkPos, BlockPos reference) {
        if (!getBoundingBox().intersects(chunkBox)) return;
        // 默认 StructureSet 与订单预测共用同一个确定性锚点。地形已经在
        // findGenerationPoint 阶段筛选，不能再因跨区块加载时序或邻近结构引用否决，
        // 否则订单显示的理论目的地最终可能没有配送站。
        GeneratedMod.buildStation(level, anchor, chunkBox, random, true, templateFile);
        StationServices.registrations().queueDefault(level.getLevel(), anchor, templateFile, chunkPos);
    }

    public BlockPos anchor() {
        return anchor;
    }

}
