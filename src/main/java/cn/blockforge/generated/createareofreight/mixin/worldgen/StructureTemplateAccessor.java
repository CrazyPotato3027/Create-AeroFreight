// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.worldgen;

import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(StructureTemplate.class)
public interface StructureTemplateAccessor {
    @Accessor("palettes") List<StructureTemplate.Palette> aeroFreightPalettes();
}
