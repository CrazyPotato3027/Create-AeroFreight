// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.sable;

import cn.blockforge.generated.createareofreight.CargoIndexService;
import cn.blockforge.generated.createareofreight.CargoIndexSavedData;
import cn.blockforge.generated.createareofreight.application.cargo.DeletionRetryQueue;
import cn.blockforge.generated.createareofreight.compat.sable.HoldingDeletionAccess;
import org.spongepowered.asm.mixin.Unique;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/** 在 Sable 创建 ServerSubLevel 和读取其中方块实体之前隔离待删除货物。 */
@Mixin(value = SubLevelHoldingChunkMap.class, remap = false)
public abstract class SubLevelHoldingChunkMapMixin implements HoldingDeletionAccess {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private ServerSubLevelContainer container;
    @Shadow @Final private Object2ObjectMap<UUID, HoldingSubLevel> allHoldingSubLevels;
    @Unique private final DeletionRetryQueue<UUID> createAeroFreight$deletionRetries = new DeletionRetryQueue<>(200L, 16);

    @Inject(method = "loadHoldingSubLevel", at = @At("HEAD"), cancellable = true)
    private void createAeroFreight$blockDeletedCargo(HoldingSubLevel holding, CallbackInfo callback) {
        if (!CargoIndexService.shouldBlockHoldingLoad(level, holding)) return;
        UUID uuid = holding.data().uuid();
        CargoIndexSavedData index = CargoIndexSavedData.get(level);
        if (index.isDeletionRetryPaused(uuid)) {
            createAeroFreight$deletionRetries.remove(uuid);
            callback.cancel();
            return;
        }
        if (!createAeroFreight$deletionRetries.contains(uuid)
                && CargoIndexService.tryFinishBlockedHoldingDeletion(level, (SubLevelHoldingChunkMap) (Object) this, holding)) {
            allHoldingSubLevels.remove(uuid, holding);
        } else if (!index.isDeletionRetryPaused(uuid)) {
            createAeroFreight$deletionRetries.schedule(uuid, level.getGameTime());
        }
        callback.cancel();
    }

    @Override
    public boolean createAeroFreight$isDeletionQueued(UUID uuid) {
        return createAeroFreight$deletionRetries.contains(uuid);
    }

    @Override
    public void createAeroFreight$retryDeletions(long gameTime) {
        createAeroFreight$deletionRetries.retryDue(gameTime, uuid -> {
            CargoIndexSavedData index = CargoIndexSavedData.get(level);
            if (!index.isPendingDeletion(uuid) && !index.isDeletionTombstone(uuid)) return true;
            if (index.isDeletionRetryPaused(uuid)) return true;
            HoldingSubLevel holding = allHoldingSubLevels.get(uuid);
            if (holding == null) return false; // Wait for natural holding-chunk loading.
            if (!CargoIndexService.shouldBlockHoldingLoad(level, holding)) return true;
            if (!CargoIndexService.tryFinishBlockedHoldingDeletion(level, (SubLevelHoldingChunkMap) (Object) this, holding))
                return index.isDeletionRetryPaused(uuid);
            allHoldingSubLevels.remove(uuid, holding);
            return true;
        });
    }

    /** 已持久化货物重新进入活动容器后，按其自身标记恢复旧版本误删的 UUID 索引。 */
    @Inject(method = "loadHoldingSubLevel", at = @At("TAIL"))
    private void createAeroFreight$restoreCargoIndex(HoldingSubLevel holding, CallbackInfo callback) {
        var subLevel = container.getSubLevel(holding.data().uuid());
        if (subLevel instanceof ServerSubLevel cargo) {
            CargoIndexService.restoreIndexAfterHoldingLoad(cargo);
        }
    }
}
