// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.entity;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingSoundVolumeInvoker {
    @Invoker("getSoundVolume")
    float aerofreight$getSoundVolume();
}
