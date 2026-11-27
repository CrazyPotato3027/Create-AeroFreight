// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.worldgen;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChunkAccess.class)
public interface ChunkAccessAccessor {
    @Accessor("levelHeightAccessor")
    LevelHeightAccessor aerofreight$getLevelHeightAccessor();
}
