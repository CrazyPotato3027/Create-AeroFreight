// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.create;

import cn.blockforge.generated.createareofreight.client.BlazeBurnerFreightHeadsetRenderer;
import cn.blockforge.generated.createareofreight.client.BlazeBurnerFreightClientState;
import cn.blockforge.generated.createareofreight.client.BlazeBurnerRenderReflection;
import cn.blockforge.generated.createareofreight.compat.create.BlazeBurnerFreightAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.entity.BlockEntity;

import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 将货运耳机附加层接入 Create 的原生烈焰人渲染流程。
 *
 * <p>不能在 RenderLevelStageEvent 中直接写 Minecraft 的共享 BufferSource：该阶段
 * 可能已经结束批次。这里在 Create 已经准备好缓冲区时绘制，并为货运燃烧室补上
 * FADING（一级燃烧）基础模型。</p>
 */
@Mixin(targets = "com.simibubi.create.content.processing.burner.BlazeBurnerRenderer", remap = false)
public abstract class BlazeBurnerRendererMixin {
    @Inject(
            method = "renderSafe(Lcom/simibubi/create/content/processing/burner/BlazeBurnerBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void createAeroFreight$renderFreightManager(@Coerce BlockEntity blockEntity,
                                                         float partialTick,
                                                         PoseStack poseStack,
                                                         MultiBufferSource bufferSource,
                                                         int packedLight,
                                                         int packedOverlay,
                                                         CallbackInfo ci) {
        boolean marked = blockEntity instanceof BlazeBurnerFreightAccess access
                && access.createAeroFreight$isManifestKeeper();
        boolean clientFallback = BlazeBurnerFreightClientState.isBound(blockEntity);
        if (!marked && !clientFallback) {
            return;
        }

        float bob = BlazeBurnerRenderReflection.readLerped(blockEntity, "headAnimation", partialTick) * 0.175F;
        float angle = (float) Math.toRadians(
                BlazeBurnerRenderReflection.readLerped(blockEntity, "headAngle", partialTick));
        BlazeBurnerRenderReflection.renderNativeFading(blockEntity, poseStack, bufferSource, bob, angle);
        BlazeBurnerFreightHeadsetRenderer.render(blockEntity, partialTick, poseStack, bufferSource);
        ci.cancel();
    }
}
