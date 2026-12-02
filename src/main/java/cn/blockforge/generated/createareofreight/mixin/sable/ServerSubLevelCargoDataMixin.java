// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.sable;

import cn.blockforge.generated.createareofreight.CargoIndexService;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerSubLevel.class, remap = false)
public abstract class ServerSubLevelCargoDataMixin {
    @Inject(method = "setUserDataTag", at = @At("TAIL"))
    private void createAeroFreight$queueCargoIndexRestore(CompoundTag userData, CallbackInfo callback) {
        CargoIndexService.queueIndexRestore((ServerSubLevel) (Object) this);
    }
}
