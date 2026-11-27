// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import java.util.Optional;

/**
 * 野外配送站的原版世界生成结构。位置由 StructureSet 的 RandomSpreadPlacement 决定，
 * 结构本身只根据区块生成器的理论高度选择锚点，不读取或生成目标区块。
 */
public final class FreightStationStructure extends Structure {
    public static final MapCodec<FreightStationStructure> CODEC = Structure.simpleCodec(FreightStationStructure::new);

    public FreightStationStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        // 此结构类型专供外部数据包或旧版资源引用；默认网格使用独立的
        // FreightStationDefaultStructure，不在这里反推 StructureSet 来源。
        ChunkPos chunk = context.chunkPos();
        var plan = GeneratedMod.stationPlan(context, chunk);
        if (plan == null) {
            return Optional.empty();
        }
        return Optional.of(new GenerationStub(plan.anchor(), builder ->
                builder.addPiece(new FreightStationPiece(plan.anchor(), plan.file()))));
    }

    @Override
    public StructureType<?> type() {
        return GeneratedMod.FREIGHT_STATION_STRUCTURE_TYPE.get();
    }
}
