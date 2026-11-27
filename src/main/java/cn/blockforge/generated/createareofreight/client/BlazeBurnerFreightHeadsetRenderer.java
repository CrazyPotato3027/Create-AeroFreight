// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 绘制货运管理器专用的像素耳机与耳麦。
 *
 * <p>几何体由 Create 的 BlazeBurnerRenderer 在其原生
 * {@code MultiBufferSource} 中调用，直接挂在烈焰人头部的同一变换上。这样不会在
 * {@code RenderLevelStageEvent} 阶段写入已经结束的共享缓冲区。</p>
 */
public final class BlazeBurnerFreightHeadsetRenderer {
    // VertexConsumer.setColor(int) 读取 ARGB；必须显式保留不透明 alpha，否则几何层会完全透明。
    private static final ResourceLocation BLUE_TEXTURE = texture("freight_blue");
    private static final ResourceLocation BLUE_DARK_TEXTURE = texture("freight_blue_dark");
    private static final ResourceLocation BLACK_TEXTURE = texture("freight_black");

    private BlazeBurnerFreightHeadsetRenderer() {}

    /**
     * 在 Create 方块实体渲染器已经准备好的缓冲区中绘制附加层。
     * {@code poseStack} 此时已经位于方块原点，不应再次做世界坐标或相机坐标平移。
     */
    public static void render(BlockEntity blockEntity, float partialTick,
                              PoseStack poseStack, MultiBufferSource bufferSource) {
        float bob = BlazeBurnerRenderReflection.readLerped(
                blockEntity, "headAnimation", partialTick) * 0.175F;
        float angle = (float) Math.toRadians(BlazeBurnerRenderReflection.readLerped(
                blockEntity, "headAngle", partialTick));
        poseStack.pushPose();
        poseStack.translate(0.0D, bob, 0.0D);
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotation(angle));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        renderHeadset(poseStack, bufferSource);
        poseStack.popPose();
    }

    private static void renderHeadset(PoseStack stack, MultiBufferSource bufferSource) {
        // BufferSource 在切换 RenderType 时可能结束前一个 BufferBuilder。必须在取得下一个
        // VertexConsumer 之前写完当前材质，Ponder 的虚拟方块实体渲染也遵循这一约束。
        VertexConsumer blueDark = bufferSource.getBuffer(RenderType.entityCutoutNoCull(BLUE_DARK_TEXTURE));
        // 蓝色耳罩与头带：尺寸按烈焰人头部的 16 像素网格取整，避免护目镜的平面观感。
        cube(stack, blueDark, 0.16F, 0.62F, 0.38F, 0.28F, 0.84F, 0.62F);
        cube(stack, blueDark, 0.72F, 0.62F, 0.38F, 0.84F, 0.84F, 0.62F);
        cube(stack, blueDark, 0.25F, 0.86F, 0.40F, 0.75F, 0.93F, 0.48F);
        cube(stack, blueDark, 0.86F, 0.50F, 0.19F, 0.94F, 0.57F, 0.25F);

        VertexConsumer blue = bufferSource.getBuffer(RenderType.entityCutoutNoCull(BLUE_TEXTURE));
        cube(stack, blue, 0.18F, 0.65F, 0.35F, 0.27F, 0.81F, 0.59F);
        cube(stack, blue, 0.73F, 0.65F, 0.35F, 0.82F, 0.81F, 0.59F);

        // 黑色耳麦支臂和麦克风头，置于右侧前方并随头部一起旋转。
        VertexConsumer black = bufferSource.getBuffer(RenderType.entityCutoutNoCull(BLACK_TEXTURE));
        cube(stack, black, 0.74F, 0.56F, 0.25F, 0.80F, 0.63F, 0.32F);
        cube(stack, black, 0.79F, 0.51F, 0.21F, 0.90F, 0.61F, 0.28F);
    }

    private static void cube(PoseStack stack, VertexConsumer consumer,
                             float x1, float y1, float z1, float x2, float y2, float z2) {
        PoseStack.Pose pose = stack.last();
        quad(consumer, pose, x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1);
        quad(consumer, pose, x2, y1, z2, x1, y1, z2, x1, y2, z2, x2, y2, z2);
        quad(consumer, pose, x1, y1, z2, x1, y1, z1, x1, y2, z1, x1, y2, z2);
        quad(consumer, pose, x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1);
        quad(consumer, pose, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2);
        quad(consumer, pose, x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1);
    }

    private static void quad(VertexConsumer consumer, PoseStack.Pose pose,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4) {
        vertex(consumer, pose, x1, y1, z1, 0, 0);
        vertex(consumer, pose, x2, y2, z2, 1, 0);
        vertex(consumer, pose, x3, y3, z3, 1, 1);
        vertex(consumer, pose, x4, y4, z4, 0, 1);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v) {
        consumer.addVertex(pose, x, y, z)
                .setColor(0xFFFFFFFF)
                .setUv(u, v)
                .setUv1(0, 0)
                .setUv2(15728880, 15728880)
                .setNormal(pose, 0, 1, 0);
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("create_aerofreight", "textures/misc/" + name + ".png");
    }
}
