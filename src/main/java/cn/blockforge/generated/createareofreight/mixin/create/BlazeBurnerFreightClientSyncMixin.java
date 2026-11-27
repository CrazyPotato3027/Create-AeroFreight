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

/** 将 freightmanager 标记同步到客户端附加层索引。 */
@Mixin(targets = "com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity", remap = false)
public abstract class BlazeBurnerFreightClientSyncMixin {
    @Inject(method = "read", at = @At("TAIL"))
    private void createAeroFreight$syncFreightManager(CompoundTag compound, HolderLookup.Provider registries,
                                                       boolean clientPacket, CallbackInfo callback) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (!(self.getLevel() instanceof ClientLevel)) {
            return;
        }
        createAeroFreight$applyMarker(self, compound, clientPacket);
    }

    private static void createAeroFreight$applyMarker(BlockEntity self, CompoundTag compound, boolean clientPacket) {
        boolean hasNew = compound.contains(BlazeBurnerFreightAccess.FREIGHT_MANAGER_TAG, Tag.TAG_BYTE);
        boolean hasLegacy = compound.contains(BlazeBurnerFreightAccess.LEGACY_MANIFEST_KEEPER_TAG, Tag.TAG_BYTE);
        if (hasNew || hasLegacy || !clientPacket) {
            boolean enabled = compound.getBoolean(hasNew
                    ? BlazeBurnerFreightAccess.FREIGHT_MANAGER_TAG
                    : BlazeBurnerFreightAccess.LEGACY_MANIFEST_KEEPER_TAG);
            BlazeBurnerFreightClientState.update(self, enabled);
        }
    }
}
