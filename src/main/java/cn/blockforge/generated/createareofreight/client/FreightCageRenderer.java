// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.block.FreightCageBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

import java.util.WeakHashMap;

/** The preview entity is never registered in the client level or advanced by entity ticks. */
public final class FreightCageRenderer implements BlockEntityRenderer<FreightCageBlockEntity> {
    private static final int TURN_INTERVAL = 128;
    private static final float LOOK_AHEAD_TICKS = 12;
    private static final float TURN_TICKS = 40;
    private static final float MAX_HEAD_OFFSET = 40;

    private final WeakHashMap<FreightCageBlockEntity, Visual> previews = new WeakHashMap<>();

    public FreightCageRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public AABB getRenderBoundingBox(FreightCageBlockEntity cage) {
        return cage.layout().bounds();
    }

    @Override
    public void render(FreightCageBlockEntity cage, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light, int overlay) {
        var tag = cage.appearance();
        if (tag.isEmpty() || cage.getLevel() == null) {
            previews.remove(cage);
            return;
        }
        var preview = previews.get(cage);
        if (preview == null || !preview.tag.equals(tag)) {
            preview = buildPreview(cage, tag);
            previews.put(cage, preview);
        }
        var animal = preview.entity;
        if (animal == null || preview.failed) return;

        var box = cage.layout();
        var center = box.bounds().getCenter();
        var pos = cage.getBlockPos();
        float yaw = box.front().toYRot();
        long age = Math.max(0, cage.getLevel().getGameTime() - preview.startedAt);
        long seed = pos.asLong();
        var motionNow = motionAt(seed, age);
        var motionBefore = motionAt(seed, Math.max(0, age - 1));
        float bodyYaw = Mth.rotLerp(partialTick, motionBefore.bodyYaw(), motionNow.bodyYaw());
        pose.pushPose();
        pose.translate(center.x-pos.getX(), 0.125, center.z-pos.getZ());
        // Keep visuals inside the one-pixel roof and floor even for a mob that just fits its nominal height.
        float scale = Math.min(1, (box.height()-0.25f) / Math.max(0.01f, animal.getBbHeight()));
        pose.scale(scale, scale, scale);
        // Rotate the whole model in cage coordinates, including renderers that ignore body yaw.
        pose.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        animal.tickCount = (int) Math.min(age, Integer.MAX_VALUE);
        animal.setYRot(yaw);
        animal.yRotO = yaw;
        animal.setYBodyRot(yaw);
        animal.setYHeadRot(yaw + motionNow.headOffset());
        if (animal instanceof LivingEntity living) {
            living.yBodyRotO = yaw;
            living.yHeadRotO = yaw + motionBefore.headOffset();
        }
        try {
            var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            dispatcher.getRenderer(animal).render(animal, yaw, partialTick, pose, buffers, light);
        } catch (RuntimeException ex) {
            preview.failed = true;
            LogUtils.getLogger().warn("Could not render a freight cage preview for {}", animal.getType(), ex);
        } finally {
            pose.popPose();
        }
    }

    private static Visual buildPreview(FreightCageBlockEntity cage, CompoundTag tag) {
        long startedAt = cage.getLevel().getGameTime();
        try {
            return new Visual(tag.copy(), EntityType.create(tag.copy(), cage.getLevel()).orElse(null), startedAt);
        } catch (RuntimeException ex) {
            LogUtils.getLogger().warn("Could not create a freight cage visual for {}", tag.getString("id"), ex);
            return new Visual(tag.copy(), null, startedAt);
        }
    }

    private static Motion motionAt(long seed, long tick) {
        long cycle = tick / TURN_INTERVAL;
        float time = tick % TURN_INTERVAL;
        float previous = cycle == 0 ? 0 : heading(seed, cycle - 1);
        float change = Mth.wrapDegrees(heading(seed, cycle) - previous);
        float turn = ease((time - LOOK_AHEAD_TICKS) / TURN_TICKS);
        float look = ease(time / LOOK_AHEAD_TICKS) * (1 - turn);
        return new Motion(previous + change * turn, Mth.clamp(change, -MAX_HEAD_OFFSET, MAX_HEAD_OFFSET) * look);
    }

    private static float heading(long seed, long cycle) {
        int mixed = Mth.murmurHash3Mixer(Long.hashCode(seed + cycle * 0x9E3779B97F4A7C15L));
        return (mixed >>> 16) * (360f / 65_536f);
    }

    private static float ease(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private record Motion(float bodyYaw, float headOffset) {}

    private static final class Visual {
        private final CompoundTag tag;
        private final Entity entity;
        private final long startedAt;
        private boolean failed;

        private Visual(CompoundTag tag, Entity entity, long startedAt) {
            this.tag = tag;
            this.entity = entity;
            this.startedAt = startedAt;
        }
    }
}
