// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.worldgen;

import cn.blockforge.generated.createareofreight.FreightGameplayConfig;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {
    // Only natural starts go through this method. Already-saved starts can finish placing their pieces.
    @Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
    private void createAeroFreight$skipDisabledWildStation(StructureSet.StructureSelectionEntry entry,
            StructureManager structureManager, RegistryAccess registries, RandomState randomState,
            StructureTemplateManager templates, long seed, ChunkAccess chunk, ChunkPos chunkPos,
            SectionPos sectionPos, CallbackInfoReturnable<Boolean> callback) {
        if (FreightGameplayConfig.blocksNaturalStationGeneration(entry.structure().value())) {
            callback.setReturnValue(false);
        }
    }
}
