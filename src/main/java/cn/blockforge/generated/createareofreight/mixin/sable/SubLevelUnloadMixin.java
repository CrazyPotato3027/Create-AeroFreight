// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.sable;

import cn.blockforge.generated.createareofreight.CargoIndexService;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 在 Sable 真正把子世界转入 holding 存储时保存一次货物的最后世界位置。 */
@Mixin(value = SubLevelContainer.class, remap = false)
public abstract class SubLevelUnloadMixin {
    @Inject(
            method = "removeSubLevel(Ldev/ryanhcode/sable/sublevel/SubLevel;Ldev/ryanhcode/sable/sublevel/storage/SubLevelRemovalReason;)V",
            at = @At("HEAD")
    )
    private void createAeroFreight$recordCargoUnload(SubLevel subLevel, SubLevelRemovalReason reason,
                                                     CallbackInfo callback) {
        if (subLevel instanceof ServerSubLevel cargo) {
            CargoIndexService.onSubLevelRemoving(cargo, reason);
        }
    }
}
