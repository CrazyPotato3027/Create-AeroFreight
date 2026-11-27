// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.PrivateRedstoneBlock;
import cn.blockforge.generated.createareofreight.block.PrivateRedstoneEntity;
import cn.blockforge.generated.createareofreight.block.PrivateControllerLecternEntity;
import cn.blockforge.generated.createareofreight.item.PrivateControllerItem;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone.Device;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.renderer.LightTexture;
import net.createmod.catnip.math.AngleHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.IntStream;

@EventBusSubscriber(modid = GeneratedMod.MOD_ID, value = Dist.CLIENT)
public final class PrivateRedstoneRenderer implements BlockEntityRenderer<PrivateRedstoneEntity> {
    private static final int[] TYPEWRITER_KEYS = "UYTREWQHGFDSAMNBVCXZ ".chars().toArray();
    // Model order is D, S, A, W, jump, sneak. ControlsUtil uses W, S, A, D, jump, sneak.
    private static final int[] CONTROLLER_KEYS = {3, 1, 2, 0, 4, 5};
    private static final ModelResourceLocation[] TYPEWRITER = keys("typewriter", TYPEWRITER_KEYS.length);
    private static final ModelResourceLocation[] CONTROLLER = keys("controller", PrivateControllerItem.BUTTONS);
    private static final ModelResourceLocation CONTROLLER_IDLE = model("controller_idle");
    private static final ModelResourceLocation CONTROLLER_POWERED = model("controller_powered");
    public static final PartialModel MODULATING_PLATE = PartialModel.of(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "block/private_redstone/modulating_receiver_plate"));
    private static final ModelResourceLocation CONTROLLER_ITEM = ModelResourceLocation.inventory(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, PrivateRedstone.CONTROLLER_ID));
    private static final RenderType CUTOUT = RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS);
    private final Map<PrivateRedstoneEntity, KeyMotion[]> typewriters = new WeakHashMap<>();

    public static void initializeModels() {}

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        Arrays.stream(TYPEWRITER).forEach(event::register);
        Arrays.stream(CONTROLLER).forEach(event::register);
        event.register(CONTROLLER_IDLE);
        event.register(CONTROLLER_POWERED);
    }

    @SubscribeEvent
    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(PrivateRedstone.ENTITY.get(), context -> new PrivateRedstoneRenderer());
        event.registerBlockEntityRenderer(PrivateRedstone.LECTERN_ENTITY.get(), context -> new LecternRenderer());
    }

    @SubscribeEvent
    public static void markControllerModel(ModelEvent.ModifyBakingResult event) {
        event.getModels().computeIfPresent(CONTROLLER_ITEM, (key, model) -> new BakedModelWrapper<>(model) {
            @Override public boolean isCustomRenderer() { return true; }

            @Override
            public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean left) {
                originalModel.applyTransform(context, pose, left);
                return this;
            }
        });
    }

    @SubscribeEvent
    public static void registerItemRenderer(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new ControllerRenderer();
                return renderer;
            }
        }, PrivateRedstone.CONTROLLER.get());
    }

    @Override
    public void render(PrivateRedstoneEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        var state = entity.getBlockState();
        if (entity.device() == Device.TYPEWRITER) {
            pose.pushPose();
            pose.translate(.5, .5, .5);
            pose.mulPose(Axis.YN.rotationDegrees(PrivateRedstoneBlock.modelYRotation(state.getValue(PrivateRedstoneBlock.FACING))));
            pose.translate(-.5, -.5, -.5);
            KeyMotion[] motions = typewriters.computeIfAbsent(entity, ignored -> motions(TYPEWRITER.length));
            double now = renderTime(partialTick);
            for (int i = 0; i < TYPEWRITER.length; i++) {
                drawKey(TYPEWRITER[i], motions[i].offset(entity.keyHeld(TYPEWRITER_KEYS[i]), now) * .47,
                        pose, buffers, light, overlay);
            }
            pose.popPose();
            return;
        }
        pose.pushPose();
        pose.translate(.5, .5, .5);
        var block = (PrivateRedstoneBlock) state.getBlock();
        pose.mulPose(block.modelRotation(state));
        pose.translate(-.5, -.5, -.5);
        if (entity.device() == Device.MODULATING) {
            drawPlate(entity.minRange(), 0, pose, buffers, light, overlay);
            drawPlate(entity.maxRange(), .5, pose, buffers, light, overlay);
        }
        var mc = Minecraft.getInstance();
        int targeted = mc.hitResult instanceof BlockHitResult hit && entity.getBlockPos().equals(hit.getBlockPos())
                ? PrivateRedstoneBlock.frequencySlot(state, entity.getBlockPos(), hit) : -1;
        for (int i = 0; i < 2; i++) {
            ItemStack item = entity.frequency(i);
            pose.pushPose();
            var center = block.frequencyCenter(state, i);
            pose.translate(center.x, center.y, center.z);
            if (i == targeted) drawFrequencyCorners(pose, buffers, overlay);
            if (!item.isEmpty()) {
                // Use Create's separate 2D / 3D scaling and item depth offsets.
                pose.translate(0, -(entity.device() == Device.TERMINAL ? .26 : .02) / 16, 0);
                pose.mulPose(Axis.XP.rotationDegrees(90));
                float scale = entity.device() == Device.TERMINAL ? .4975f : .5f;
                pose.scale(scale, scale, scale);
                ValueBoxRenderer.renderItemIntoValueBox(item, pose, buffers, light, overlay);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    private static void drawPlate(int range, double separation, PoseStack pose, MultiBufferSource buffers,
                                  int light, int overlay) {
        // Simulated's receiver compresses the long end of the 1–256 block scale.
        double fromMinimum = Math.clamp(range, 1, 256) - 1;
        double offset = 5.5 * fromMinimum * 275 / (255 * (20 + fromMinimum));
        pose.pushPose();
        pose.translate(0, (offset + separation) / 16, 0);
        draw(MODULATING_PLATE.get(), pose, buffers, light, overlay);
        pose.popPose();
    }

    private static void drawFrequencyCorners(PoseStack pose, MultiBufferSource buffers, int overlay) {
        var consumer = buffers.getBuffer(CUTOUT);
        var sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(ResourceLocation.withDefaultNamespace("block/white_concrete"));
        var matrix = pose.last();
        float u = (sprite.getU0() + sprite.getU1()) / 2;
        float v = (sprite.getV0() + sprite.getV1()) / 2;
        for (float x : new float[]{-2f / 16, 1f / 16}) {
            for (float z : new float[]{-2f / 16, 1f / 16}) {
                float right = x + 1f / 16;
                float bottom = z + 1f / 16;
                for (float[] vertex : new float[][]{{x,z}, {x,bottom}, {right,bottom}, {right,z}}) {
                    consumer.addVertex(matrix, vertex[0], 0, vertex[1]).setColor(255, 238, 177, 255)
                            .setUv(u, v).setOverlay(overlay).setLight(LightTexture.FULL_BRIGHT).setNormal(matrix, 0, 1, 0);
                }
            }
        }
    }

    private static class ControllerRenderer extends BlockEntityWithoutLevelRenderer {
        private final KeyMotion[] motions = motions(CONTROLLER.length);

        ControllerRenderer() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
            float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            boolean holding = context.firstPerson();
            int pressed = holding ? PrivateRedstoneControls.renderedButtons(stack) : 0;
            float raised = holding ? PrivateRedstoneControls.raiseProgress(stack, partial) : 0;
            pose.pushPose();
            if (raised > 0) {
                int side = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? -1 : 1;
                pose.translate(0, raised / 4, raised / 4 * side);
                pose.translate(.5, .5, .5);
                pose.mulPose(Axis.YP.rotationDegrees(-30 * raised * side));
                pose.mulPose(Axis.ZP.rotationDegrees(-30 * raised));
                pose.translate(-.5, -.5, -.5);
            }
            renderController((holding || context == ItemDisplayContext.GUI) && PrivateRedstoneControls.remoteActive(stack),
                    pressed, holding ? motions : null, partial, pose, buffers, light, overlay);
            pose.popPose();
        }
    }

    private static final class LecternRenderer implements BlockEntityRenderer<PrivateControllerLecternEntity> {
        private final Map<PrivateControllerLecternEntity, KeyMotion[]> lecterns = new WeakHashMap<>();

        @Override
        public void render(PrivateControllerLecternEntity lectern, float partial, PoseStack pose,
                           MultiBufferSource buffers, int light, int overlay) {
            if (lectern.controller().isEmpty()) return;
            pose.pushPose();
            pose.translate(.5, 1.45, .5);
            pose.mulPose(Axis.YP.rotationDegrees(AngleHelper.horizontalAngle(lectern.getBlockState().getValue(LecternBlock.FACING)) - 90));
            pose.translate(.28, 0, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(-22));
            pose.translate(-.5, -.5, -.5);
            KeyMotion[] keys = lecterns.computeIfAbsent(lectern, ignored -> motions(CONTROLLER.length));
            renderController(lectern.active(), lectern.buttons(), keys, partial, pose, buffers, light, overlay);
            pose.popPose();
        }
    }

    private static void renderController(boolean powered, int pressed, KeyMotion[] motions, float partial,
                                         PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        draw(powered ? CONTROLLER_POWERED : CONTROLLER_IDLE, pose, buffers, light, overlay);
        double now = renderTime(partial);
        for (int i = 0; i < CONTROLLER.length; i++) {
            double travel = motions == null ? 0 : motions[i].offset((pressed & (1 << CONTROLLER_KEYS[i])) != 0, now) * .52;
            drawKey(CONTROLLER[i], travel, pose, buffers, light, overlay);
        }
    }

    private static void drawKey(ModelResourceLocation model, double travel, PoseStack pose, MultiBufferSource buffers,
                                int light, int overlay) {
        pose.pushPose();
        pose.translate(0, -travel / 16, 0);
        draw(model, pose, buffers, light, overlay);
        pose.popPose();
    }

    private static void draw(ModelResourceLocation model, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var mc = Minecraft.getInstance();
        draw(mc.getModelManager().getModel(model), pose, buffers, light, overlay);
    }

    private static void draw(BakedModel model, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(CUTOUT), null,
                model, 1, 1, 1, light, overlay, ModelData.EMPTY, null);
    }

    private static double renderTime(float partialTick) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime() + partialTick;
    }

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID,
                "block/private_redstone/" + name));
    }

    private static ModelResourceLocation[] keys(String device, int count) {
        return IntStream.range(0, count).mapToObj(i -> model(device + "_key_" + i)).toArray(ModelResourceLocation[]::new);
    }

    private static KeyMotion[] motions(int count) {
        return IntStream.range(0, count).mapToObj(i -> new KeyMotion()).toArray(KeyMotion[]::new);
    }

    private static final class KeyMotion {
        double start;
        double from;
        boolean pressed;

        double offset(boolean target, double now) {
            double t = Math.clamp((now - start) / (pressed ? 2.4 : 3.2), 0, 1);
            double value = from + ((pressed ? 1 : 0) - from) * t * t * (3 - 2 * t);
            if (pressed != target) {
                pressed = target;
                from = value;
                start = now;
            }
            return value;
        }
    }
}
