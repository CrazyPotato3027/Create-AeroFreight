// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** 模组默认 StructureSet 使用的配送站结构；与数据包兼容结构完全隔离。 */
public final class FreightStationDefaultStructure extends Structure {
    public static final MapCodec<FreightStationDefaultStructure> CODEC =
            Structure.simpleCodec(FreightStationDefaultStructure::new);

    public FreightStationDefaultStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        // 在 StructureSet 原候选附近确定性寻找岛面；订单预测调用同一解析器。
        var plan = GeneratedMod.stationPlan(context, chunk, true);
        if (plan == null) return Optional.empty();
        return Optional.of(new GenerationStub(plan.anchor(),
                builder -> builder.addPiece(new FreightStationDefaultPiece(plan.anchor(), plan.file()))));
    }

    @Override
    public StructureType<?> type() {
        return GeneratedMod.FREIGHT_STATION_DEFAULT_STRUCTURE_TYPE.get();
    }
}
