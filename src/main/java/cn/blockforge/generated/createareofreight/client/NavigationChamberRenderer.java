// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.NavigationChamberBlock;
import cn.blockforge.generated.createareofreight.block.NavigationChamberBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.simulated_team.simulated.util.SimColors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Quaternionf;

public final class NavigationChamberRenderer implements BlockEntityRenderer<NavigationChamberBlockEntity> {
    private static final PartialModel POINTER = model("pointer");
    private static final PartialModel INDICATORS = model("indicators");

    private static PartialModel model(String part) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID,
                "block/navigation_chamber/" + part));
    }

    public static void initializeModels() {}

    @Override
    public void render(NavigationChamberBlockEntity chamber, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light, int overlay) {
        Minecraft minecraft = Minecraft.getInstance();
        float angle = chamber.pointerAngle(partialTick);
        String stopDistance = Integer.toString(chamber.stopDistance());
        FormattedCharSequence number = FormattedCharSequence.forward(stopDistance, Style.EMPTY);
        float numberX = -minecraft.font.width(stopDistance) / 2.0f;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(180 - side.toYRot()));
            pose.translate(-0.5, 0, -0.5);
            renderModel(INDICATORS.get(), pose, buffers, light, overlay,
                    SimColors.redstone(chamber.signalThrough(side) / 15.0f));
            renderStopDistance(minecraft.font, number, numberX, pose, buffers);
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(angle - NavigationChamberBlockEntity.IDLE_POINTER_ANGLE));
        pose.translate(-0.5, 0, -0.5);
        renderModel(POINTER.get(), pose, buffers, light, overlay, 0xffffff);
        pose.popPose();

        if (!chamber.getHeldItem().isEmpty()) {
            pose.pushPose();
            boolean model3d = isGui3d(chamber.getHeldItem());
            pose.translate(0.5, model3d ? 1.05 : 0.95, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(angle));
            pose.mulPose(Axis.XN.rotationDegrees(90));
            renderItem(chamber.getHeldItem(), model3d, chamber, pose, buffers, light, overlay);
            pose.popPose();
        }

        if (!chamber.output().isEmpty()) {
            pose.pushPose();
            pose.translate(0.5, 6.5 / 16, 0.5);
            if (Sable.HELPER.getContaining(chamber) instanceof ClientSubLevel structure) {
                var rotation = structure.renderPose(partialTick).orientation();
                pose.mulPose(new Quaternionf((float) rotation.x(), (float) rotation.y(),
                        (float) rotation.z(), (float) rotation.w()).conjugate());
            }
            pose.mulPose(minecraft.getEntityRenderDispatcher().cameraOrientation());
            renderItem(chamber.output(), isGui3d(chamber.output()), chamber, pose, buffers, light, overlay);
            pose.popPose();
        }
    }

    private static void renderStopDistance(Font font, FormattedCharSequence number, float x, PoseStack pose,
                                           MultiBufferSource buffers) {
        pose.pushPose();
        pose.translate(0.5, NavigationChamberBlock.STOP_DISTANCE_PANEL_CENTER_Y,
                -NavigationChamberBlock.STOP_DISTANCE_PANEL_OUTSET - 1.0 / 256);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(1.0f / 64, -1.0f / 64, 1.0f / 64);
        font.drawInBatch8xOutline(number, x, -4, 0xffededed, 0xff333333, pose.last().pose(), buffers, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void renderModel(BakedModel model, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                                    int color) {
        float red = ((color >> 16) & 255) / 255.0f;
        float green = ((color >> 8) & 255) / 255.0f;
        float blue = (color & 255) / 255.0f;
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(RenderType.cutout()), null, model, red, green, blue, light, overlay, ModelData.EMPTY, null);
    }

    private static boolean isGui3d(ItemStack stack) {
        return Minecraft.getInstance().getItemRenderer().getModel(stack, null, null, 0).isGui3d();
    }

    private static void renderItem(ItemStack stack, boolean model3d, NavigationChamberBlockEntity chamber, PoseStack pose,
                                   MultiBufferSource buffers, int light, int overlay) {
        float scale = model3d ? 0.5f : 0.375f;
        pose.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, overlay,
                pose, buffers, chamber.getLevel(), 0);
    }
}
