// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.create;

import cn.blockforge.generated.createareofreight.compat.create.BlazeBurnerFreightAccess;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 将燃烧室的货运清单绑定标记加入方块实体更新包。
 *
 * <p>Create 的 SmartBlockEntity 沿用原版 BlockEntity.getUpdateTag() 的空实现，
 * 因此仅写入 write/read 只能保存到磁盘，不能让客户端及时得知绑定状态。</p>
 */
@Mixin(BlockEntity.class)
public abstract class BlockEntityUpdateTagMixin {
    @Inject(method = "getUpdateTag", at = @At("RETURN"), cancellable = true)
    private void createAeroFreight$syncManifestMarker(HolderLookup.Provider registries,
                                                       CallbackInfoReturnable<CompoundTag> callback) {
        Object self = this;
        if (self instanceof BlazeBurnerFreightAccess burner) {
            CompoundTag tag = callback.getReturnValue();
            tag.putBoolean(BlazeBurnerFreightAccess.FREIGHT_MANAGER_TAG,
                    burner.createAeroFreight$isManifestKeeper());
            callback.setReturnValue(tag);
        }
    }
}
