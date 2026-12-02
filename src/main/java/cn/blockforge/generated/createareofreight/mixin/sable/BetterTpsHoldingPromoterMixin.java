// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.sable;

import cn.blockforge.generated.createareofreight.CargoIndexService;
import cn.blockforge.generated.createareofreight.compat.sable.BetterTpsHoldingStorage;
import cn.blockforge.generated.createareofreight.compat.sable.HoldingDeletionAccess;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.Collection;

@Pseudo
@Mixin(targets = "com.moepus.sablebettertps.storage.HoldingPromoter", remap = false)
public abstract class BetterTpsHoldingPromoterMixin {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private ServerSubLevelContainer container;

    @ModifyVariable(method = "promote(Ljava/util/Collection;)V", at = @At("HEAD"), argsOnly = true)
    private Collection<HoldingSubLevel> createAeroFreight$filterDeletedCargo(Collection<HoldingSubLevel> group) {
        var holdingMap = container.getHoldingChunkMap();
        var retries = (HoldingDeletionAccess) holdingMap;
        // takeGroup can already have withdrawn the members from the engine's holding maps.
        ArrayList<HoldingSubLevel> allowed = null;
        for (var holding : group) {
            if (!CargoIndexService.shouldBlockHoldingLoad(level, holding)) continue;
            if (allowed == null) allowed = new ArrayList<>(group);
            allowed.remove(holding);
            var uuid = holding.data().uuid();
            if (retries.createAeroFreight$isDeletionQueued(uuid)
                    || !CargoIndexService.tryFinishBlockedHoldingDeletion(level, holdingMap, holding)) {
                BetterTpsHoldingStorage.restoreQuarantined(holdingMap, holding);
                retries.createAeroFreight$queueDeletionRetry(uuid);
            }
        }
        return allowed == null ? group : allowed;
    }
}
