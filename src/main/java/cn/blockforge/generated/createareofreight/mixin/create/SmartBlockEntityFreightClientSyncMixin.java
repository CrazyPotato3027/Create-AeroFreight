// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.create;

import cn.blockforge.generated.createareofreight.client.BlazeBurnerFreightClientState;
import cn.blockforge.generated.createareofreight.compat.create.BlazeBurnerFreightAccess;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Create 的 SmartBlockEntity 客户端读取路径，确保方块实体同步包登记 freightmanager。 */
@Mixin(targets = "com.simibubi.create.foundation.blockEntity.SmartBlockEntity", remap = false)
public abstract class SmartBlockEntityFreightClientSyncMixin {
    @Inject(method = "readClient", at = @At("TAIL"))
    private void createAeroFreight$syncFreightManagerClient(CompoundTag compound,
                                                             HolderLookup.Provider registries,
                                                             CallbackInfo callback) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (!(self.getLevel() instanceof ClientLevel)
                || !(self instanceof BlazeBurnerFreightAccess)) {
            return;
        }
        boolean hasNew = compound.contains(BlazeBurnerFreightAccess.FREIGHT_MANAGER_TAG, Tag.TAG_BYTE);
        boolean hasLegacy = compound.contains(BlazeBurnerFreightAccess.LEGACY_MANIFEST_KEEPER_TAG, Tag.TAG_BYTE);
        if (hasNew || hasLegacy) {
            boolean enabled = compound.getBoolean(hasNew
                    ? BlazeBurnerFreightAccess.FREIGHT_MANAGER_TAG
                    : BlazeBurnerFreightAccess.LEGACY_MANIFEST_KEEPER_TAG);
            BlazeBurnerFreightClientState.update(self, enabled);
        }
    }
}
