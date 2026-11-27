// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.worldgen;

import com.mojang.datafixers.util.Either;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SinglePoolElement.class)
public interface SinglePoolElementAccessor {
    @Accessor("template") Either<ResourceLocation, StructureTemplate> aeroFreightTemplate();
    @Accessor("processors") Holder<StructureProcessorList> aeroFreightProcessors();
}
