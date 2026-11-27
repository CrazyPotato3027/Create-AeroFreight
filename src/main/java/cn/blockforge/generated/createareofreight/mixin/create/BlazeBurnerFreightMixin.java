// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.create;

import cn.blockforge.generated.createareofreight.compat.create.BlazeBurnerFreightAccess;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 将货运清单绑定状态保存到 Create 燃烧室。
 *
 * <p>绑定后使用独立的 freightmanager 标记。一级燃烧视觉通过 Create 的渲染查询注入实现，
 * 耳机耳麦由模组自己的头部附加层绘制，不修改 Create 的 stockKeeper 语义。</p>
 */
@Mixin(targets = "com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity", remap = false)
public abstract class BlazeBurnerFreightMixin implements BlazeBurnerFreightAccess {
    /** 保持旧存档中可能残留的原生附加层关闭。 */
    @Shadow public boolean stockKeeper;

    /** Create 原生护目镜开关；绑定货运清单时关闭，避免显示成护目镜。 */
    @Shadow public boolean goggles;

    @Unique
    private boolean createAeroFreight$manifestKeeper;

    @Override
    public boolean createAeroFreight$isManifestKeeper() {
        return createAeroFreight$manifestKeeper;
    }

    @Override
    public void createAeroFreight$setManifestKeeper(boolean enabled) {
        createAeroFreight$manifestKeeper = enabled;
        stockKeeper = false;
        goggles = false;
        BlockEntity self = (BlockEntity) (Object) this;
        if (self.getLevel() != null && self.getLevel().isClientSide()) {
            // 客户端本地右键会先于服务器同步执行；立即登记附加层，避免等待区块更新包。
            createAeroFreight$notifyClientLayer(self, enabled);
        }
        if (self.getLevel() != null && !self.getLevel().isClientSide()) {
            self.setChanged();
            self.getLevel().sendBlockUpdated(self.getBlockPos(), self.getBlockState(), self.getBlockState(), 3);
        }
    }

    @Inject(method = "write", at = @At("HEAD"))
    private void createAeroFreight$writeManifestMarker(CompoundTag compound, HolderLookup.Provider registries,
                                                       boolean clientPacket, CallbackInfo callback) {
        compound.putBoolean(BlazeBurnerFreightAccess.FREIGHT_MANAGER_TAG, createAeroFreight$manifestKeeper);
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void createAeroFreight$readManifestMarker(CompoundTag compound, HolderLookup.Provider registries,
                                                       boolean clientPacket, CallbackInfo callback) {
        // 部分客户端更新缺字段时保留状态；完整存档读取缺字段则恢复为未绑定。
        boolean hasNewMarker = compound.contains(BlazeBurnerFreightAccess.FREIGHT_MANAGER_TAG, Tag.TAG_BYTE);
        boolean hasLegacyMarker = compound.contains(BlazeBurnerFreightAccess.LEGACY_MANIFEST_KEEPER_TAG, Tag.TAG_BYTE);
        if (hasNewMarker || hasLegacyMarker || !clientPacket) {
            createAeroFreight$manifestKeeper = compound.getBoolean(hasNewMarker
                    ? BlazeBurnerFreightAccess.FREIGHT_MANAGER_TAG
                    : BlazeBurnerFreightAccess.LEGACY_MANIFEST_KEEPER_TAG);
            if (createAeroFreight$manifestKeeper) {
                // 不复用 Create 的 stockKeeper 语义；由独立客户端附加层负责耳机耳麦。
                stockKeeper = false;
                goggles = false;
            }
        }
    }

    /** 让 Create 原生视觉显示一级燃烧状态，但不改变实际方块状态或 stockKeeper。 */
    @Inject(method = "getHeatLevelForRender", at = @At("HEAD"), cancellable = true)
    private void createAeroFreight$renderFreightManagerHeat(CallbackInfoReturnable<Object> callback) {
        if (!createAeroFreight$manifestKeeper) {
            return;
        }
        try {
            Class<?> enumClass = Class.forName(
                    "com.simibubi.create.content.processing.burner.BlazeBurnerBlock$HeatLevel");
            @SuppressWarnings("unchecked")
            Object fading = Enum.valueOf((Class<? extends Enum>) enumClass.asSubclass(Enum.class), "FADING");
            callback.setReturnValue(fading);
        } catch (ReflectiveOperationException ignored) {
            // Create 版本不匹配时保留其原生渲染结果，避免阻断客户端渲染。
        }
    }

    @Unique
    private static void createAeroFreight$notifyClientLayer(BlockEntity self, boolean enabled) {
        try {
            Class<?> stateClass = Class.forName(
                    "cn.blockforge.generated.createareofreight.client.BlazeBurnerFreightClientState");
            for (java.lang.reflect.Method method : stateClass.getMethods()) {
                if (method.getName().equals("update") && method.getParameterCount() == 2) {
                    method.invoke(null, self, enabled);
                    return;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Dedicated server或客户端类未加载时无需登记渲染状态。
        }
    }

}
