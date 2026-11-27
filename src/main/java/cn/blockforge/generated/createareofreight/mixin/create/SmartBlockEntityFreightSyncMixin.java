// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.create;

import cn.blockforge.generated.createareofreight.compat.create.BlazeBurnerFreightAccess;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create 的 SmartBlockEntity 专用客户端写入路径。
 * 燃烧室始终携带明确的绑定状态，不改变其它 Create 方块实体的同步数据。
 */
@Mixin(targets = "com.simibubi.create.foundation.blockEntity.SmartBlockEntity", remap = false)
public abstract class SmartBlockEntityFreightSyncMixin {
    @Inject(method = "writeClient", at = @At("RETURN"), cancellable = true)
    private void createAeroFreight$writeClientManifestMarker(CompoundTag compound,
                                                              HolderLookup.Provider registries,
                                                              CallbackInfoReturnable<CompoundTag> callback) {
        Object self = this;
        if (self instanceof BlazeBurnerFreightAccess burner) {
            compound.putBoolean(BlazeBurnerFreightAccess.FREIGHT_MANAGER_TAG,
                    burner.createAeroFreight$isManifestKeeper());
            callback.setReturnValue(compound);
        }
    }
}
