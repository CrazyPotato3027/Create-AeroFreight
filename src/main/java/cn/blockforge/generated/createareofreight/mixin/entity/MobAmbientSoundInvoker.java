// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.entity;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Mob.class)
public interface MobAmbientSoundInvoker {
    @Invoker("getAmbientSound")
    @Nullable SoundEvent aerofreight$getAmbientSound();
}
