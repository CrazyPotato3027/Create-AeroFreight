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
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** 数据包兼容配送站；整座站点共用并持久化一次安全判定。 */
public final class FreightStationPiece extends StructurePiece {
    private static final String TEMPLATE_TAG = "StationTemplate";

    private final BlockPos anchor;
    private final String templateFile;
    private volatile Boolean placementAllowed;

    public FreightStationPiece(BlockPos anchor) {
        this(anchor, "default.nbt");
    }

    public FreightStationPiece(BlockPos anchor, String templateFile) {
        super(GeneratedMod.FREIGHT_STATION_PIECE.get(), 0, FreightStationPlacement.bounds(anchor, templateFile));
        this.anchor = anchor.immutable();
        this.templateFile = templateFile == null || templateFile.isBlank() ? "default.nbt" : templateFile;
    }

    public FreightStationPiece(CompoundTag tag) {
        super(GeneratedMod.FREIGHT_STATION_PIECE.get(), tag);
        this.anchor = new BlockPos(tag.getInt("AnchorX"), tag.getInt("AnchorY"), tag.getInt("AnchorZ"));
        this.templateFile = tag.contains(TEMPLATE_TAG) ? tag.getString(TEMPLATE_TAG) : "default.nbt";
        this.placementAllowed = tag.contains("PlacementAllowed") ? tag.getBoolean("PlacementAllowed") : null;
    }

    public FreightStationPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        this(tag);
    }

    @Override
    protected synchronized void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("AnchorX", anchor.getX());
        tag.putInt("AnchorY", anchor.getY());
        tag.putInt("AnchorZ", anchor.getZ());
        tag.putString(TEMPLATE_TAG, templateFile);
        if (placementAllowed != null) tag.putBoolean("PlacementAllowed", placementAllowed);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                                          RandomSource random, BoundingBox chunkBox, ChunkPos chunkPos, BlockPos reference) {
        if (!getBoundingBox().intersects(chunkBox)) return;
        if (!placementAllowed(level)) {
            StationServices.registrations().queueRejected(level.getLevel(), anchor);
            return;
        }
        GeneratedMod.buildStation(level, anchor, chunkBox, random, true, templateFile);
        // C2ME 的生成线程只投递任务，登记和平台边框刷新留在服务器线程。
        StationServices.registrations().queueCompatible(level.getLevel(), anchor, templateFile, chunkPos);
    }

    /** Only the once-per-piece safety decision is shared; chunk-local writes need no piece monitor. */
    private boolean placementAllowed(WorldGenLevel level) {
        Boolean allowed = placementAllowed;
        if (allowed != null) return allowed;
        synchronized (this) {
            if (placementAllowed == null) {
                boolean decision = FreightStationPlacement.canPlace(level, anchor, templateFile, this);
                ChunkPos startChunk = new ChunkPos(anchor);
                level.getChunk(startChunk.x, startChunk.z, ChunkStatus.STRUCTURE_STARTS).setUnsaved(true);
                placementAllowed = decision;
            }
            return placementAllowed;
        }
    }

    public BlockPos anchor() {
        return anchor;
    }

}
