// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.create;

import cn.blockforge.generated.createareofreight.client.BlazeBurnerFreightClientState;
import cn.blockforge.generated.createareofreight.compat.create.BlazeBurnerFreightAccess;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 客户端方块移除时回收附加层状态，仅移除当前实例，不影响同坐标的新实例。 */
@Mixin(BlockEntity.class)
public abstract class BlazeBurnerFreightLifecycleMixin {
    @Inject(method = "setRemoved", at = @At("HEAD"))
    private void createAeroFreight$removeFreightLayer(CallbackInfo callback) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (self instanceof BlazeBurnerFreightAccess) {
            BlazeBurnerFreightClientState.remove(self);
        }
    }
}
