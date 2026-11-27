// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.PhysicsTractorBlockEntity;
import cn.blockforge.generated.createareofreight.block.TractorFacing;
import cn.blockforge.generated.createareofreight.block.TractorParameters;
import cn.blockforge.generated.createareofreight.compat.sable.TractorRaycast;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.ArrayDeque;
import java.lang.ref.WeakReference;

public final class PhysicsTractorRenderer implements BlockEntityRenderer<PhysicsTractorBlockEntity> {
    private static final PartialModel REAR = model("rear"), LEFT = model("left"), RIGHT = model("right");
    private final Map<PhysicsTractorBlockEntity, AimLength> aimLengths = new WeakHashMap<>();
    private record PendingAim(WeakReference<PhysicsTractorBlockEntity> device, AimLength length) {}
    private final ArrayDeque<PendingAim> pendingAims = new ArrayDeque<>();
    private long budgetWindow;
    private int scansInWindow;
    private static final class AimLength {
        Direction facing;
        long scanned, changed, seen;
        boolean queued;
        double from = Double.NaN, to = Double.NaN;
        double shown(long now) {
            return from + (to - from) * Math.clamp((now - changed) / 80_000_000.0, 0, 1);
        }
        void update(double distance, long now) {
            double current = shown(now);
            // New obstructions clip immediately; opening space expands smoothly.
            from = Double.isFinite(current) ? Math.min(current, distance) : distance;
            to = distance; changed = now; scanned = now;
        }
    }
    private static PartialModel model(String part) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "block/physics_tractor_" + part));
    }
    public static void initializeModels() { /* Called before model loading, also without opening a world. */ }
    public PhysicsTractorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public void render(PhysicsTractorBlockEntity be, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) return;
        Direction front = be.getBlockState().getValue(BlockStateProperties.FACING);
        Direction rear = front.getOpposite();
        Direction right = TractorFacing.right(front);
        // Use Create's clock, float arithmetic, position phase and per-network angle offset.
        // ExtraBlockPos identifies the independent control network, but rendering uses the
        // real block position so its phase matches the neighbouring physical shafts.
        float rearAngle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), rear.getAxis());
        float controlAngle = KineticBlockEntityRenderer.getAngleForBe(be.getExtraKinetics(), be.getBlockPos(), right.getAxis());
        pose.pushPose();
        pose.translate(.5, .5, .5);
        switch (front) {
            case SOUTH -> pose.mulPose(Axis.YP.rotationDegrees(-180));
            case WEST -> pose.mulPose(Axis.YP.rotationDegrees(-270));
            case EAST -> pose.mulPose(Axis.YP.rotationDegrees(-90));
            case UP -> pose.mulPose(Axis.XP.rotationDegrees(90));
            case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(-90));
            default -> { }
        }
        pose.translate(-.5, -.5, -.5);
        rotor(REAR, be, pose, buffers, light, overlay, rearAngle * rear.getAxisDirection().getStep(),
                Direction.Axis.Z, .5, .5, 1);
        rotor(LEFT, be, pose, buffers, light, overlay, controlAngle * right.getAxisDirection().getStep(),
                Direction.Axis.X, 0, .5, .5);
        rotor(RIGHT, be, pose, buffers, light, overlay, controlAngle * right.getAxisDirection().getStep(),
                Direction.Axis.X, 1, .5, .5);
        pose.popPose();

        if (!be.beamReady()) { aimLengths.remove(be); return; }
        boolean pulling = be.targetId() != null;
        boolean active = be.tractionEnabled();
        Vec3 start = new Vec3(.5, .5, .5).add(Vec3.atLowerCornerOf(front.getNormal()).scale(.505));
        Vec3 forward = Vec3.atLowerCornerOf(front.getNormal());
        Vec3 endpoint;
        if (pulling) {
            aimLengths.remove(be);
            var container = SubLevelContainer.getContainer(be.getLevel());
            var own = Sable.HELPER.getContaining(be);
            var target = container == null ? null : container.getSubLevel(be.targetId());
            if (target == null || target.isRemoved()) return;
            endpoint = visualPose(target, partial).transformPosition(be.grabbedPoint());
            if (own != null) endpoint = visualPose(own, partial).transformPositionInverse(endpoint);
            endpoint = endpoint.subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
        } else {
            double distance = aimDistance(be, partial, front);
            if (!Double.isFinite(distance)) return;
            endpoint = start.add(forward.scale(distance));
        }
        renderBeam(pose, buffers, start, endpoint, front, be.visualHoldDistance(partial), active, pulling);
    }

    /** Draws the beam from prepared endpoints, including in the Ponder scene world. */
    public static void renderBeam(PoseStack pose, MultiBufferSource buffers, Vec3 start, Vec3 endpoint,
                                  Direction front, double holdDistance, boolean active, boolean pulling) {
        if (!Double.isFinite(endpoint.lengthSqr()) || endpoint.distanceToSqr(start) > 34 * 34
                || endpoint.distanceToSqr(start) < 1.0E-8) return;
        VertexConsumer consumer = buffers.getBuffer(RenderType.lightning());
        // Redstone changes the color; only a real grab narrows and solidifies the beam.
        var style = TractorBeamGeometry.style(pulling);
        double width = style.halfWidth();
        int red = active ? 180 : 255, green = active ? 255 : 224, blue = active ? 215 : 154;
        Vec3 forward = Vec3.atLowerCornerOf(front.getNormal());
        Vec3 side = Vec3.atLowerCornerOf(TractorFacing.right(front).getNormal());
        var curve = TractorBeamGeometry.path(start, endpoint, forward, side, holdDistance, active && pulling);
        beamTube(pose, consumer, curve, side, width, active ? 70 : 214,
                active ? 180 : 175, active ? 150 : 99, style.shellAlpha(), !pulling);
        if (style.coreAlpha() > 0) beamTube(pose, consumer, curve, side, width * .6, red, green, blue, style.coreAlpha(), false);
    }

    private double aimDistance(PhysicsTractorBlockEntity be, float partial, Direction front) {
        long now = System.nanoTime(), window = now / 16_666_667;
        if (window != budgetWindow) { budgetWindow = window; scansInWindow = 0; }
        var aim = aimLengths.computeIfAbsent(be, ignored -> new AimLength());
        aim.seen = now;
        if (aim.facing != front) { aim.facing = front; aim.scanned = 0; aim.from = aim.to = Double.NaN; }
        // Only visible devices reach this method. A shared budget caps bursts when a
        // player looks at many tractors. FIFO prevents later devices starving at low FPS;
        // neither the cache nor pending work can retain unloaded block entities.
        if (!aim.queued && (aim.scanned == 0 || now - aim.scanned >= 50_000_000)) {
            aim.queued = true;
            pendingAims.addLast(new PendingAim(new WeakReference<>(be), aim));
        }
        while (scansInWindow < 6 && !pendingAims.isEmpty()) {
            var pending = pendingAims.removeFirst();
            var device = pending.device().get();
            var length = pending.length();
            length.queued = false;
            if (device == null || aimLengths.get(device) != length || device.isRemoved() || device.getLevel() == null
                    || !device.beamReady() || device.targetId() != null || now - length.seen > 250_000_000) continue;
            scansInWindow++;
            Direction facing = device.getBlockState().getValue(BlockStateProperties.FACING);
            Vec3 direction = Vec3.atLowerCornerOf(facing.getNormal());
            Vec3 from = Vec3.atCenterOf(device.getBlockPos()).add(direction.scale(.505));
            var source = Sable.HELPER.getContaining(device);
            if (source != null) {
                var pose = visualPose(source, partial);
                from = pose.transformPosition(from); direction = pose.transformNormal(direction).normalize();
            }
            var hit = TractorRaycast.trace(device.getLevel(), source, from,
                    from.add(direction.scale(TractorParameters.MAX_DISTANCE)), body -> visualPose(body, partial));
            Vec3 point = hit.body() == null ? hit.point() : visualPose(hit.body(), partial).transformPosition(hit.point());
            length.update(Math.clamp(from.distanceTo(point), 0, TractorParameters.MAX_DISTANCE), now);
        }
        return aim.shown(now);
    }

    private static Pose3dc visualPose(SubLevel body, float partial) {
        // Match the visible ship's interpolation; a logical-tick endpoint otherwise
        // makes the tether jump against a smoothly rendered source/target.
        return body instanceof ClientSubLevel client ? client.renderPose(partial) : body.logicalPose();
    }

    private static void rotor(PartialModel part, PhysicsTractorBlockEntity be, PoseStack pose,
                              MultiBufferSource buffers, int light, int overlay, float angle,
                              Direction.Axis axis, double x, double y, double z) {
        pose.pushPose();pose.translate(x, y, z);
        // getAngleForBe already returns radians; convert the complete angle (including its
        // phase) into the model's local axis before the housing orientation is applied.
        pose.mulPose((axis == Direction.Axis.X ? Axis.XP : Axis.ZP).rotation(angle));
        pose.translate(-x, -y, -z);
        CachedBuffers.partial(part, be.getBlockState()).light(light).overlay(overlay)
                .renderInto(pose, buffers.getBuffer(RenderType.solid()));
        pose.popPose();
    }
    private static void beamTube(PoseStack pose, VertexConsumer buffer, TractorBeamGeometry.Curve curve,
                                 Vec3 initialSide, double radius, int red, int green, int blue, int alpha, boolean fadeEnd) {
        Vec3[] previous = null;
        Vec3 side = initialSide;
        double length = curve.start().distanceTo(curve.end());
        // One additional ring marks the exact fade start. Vertex alpha interpolation
        // handles the entire last eight blocks without per-block subdivisions.
        int segments = fadeEnd ? (length > TractorBeamGeometry.END_FADE_LENGTH ? 2 : 1) : curve.segments();
        int previousAlpha = alpha;
        for (int i = 0; i <= segments; i++) {
            double t = fadeEnd && segments == 2 && i == 1
                    ? (length - TractorBeamGeometry.END_FADE_LENGTH) / length : (double) i / segments;
            int ringAlpha = fadeEnd ? (int) Math.round(alpha * TractorBeamGeometry.endOpacity(length, t * length)) : alpha;
            Vec3 tangent = curve.tangent(t);
            Vec3 projected = side.subtract(tangent.scale(side.dot(tangent)));
            if (projected.lengthSqr() < 1E-8)
                projected = tangent.cross(Math.abs(tangent.y) < .9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0));
            side = projected.normalize();
            Vec3 u = side.scale(radius), v = tangent.cross(side).normalize().scale(radius);
            Vec3 centre = curve.point(t);
            Vec3[] ring = {centre.subtract(u).subtract(v), centre.add(u).subtract(v),
                    centre.add(u).add(v), centre.subtract(u).add(v)};
            if (previous == null) doubleSidedQuad(pose, buffer, ring, red, green, blue, ringAlpha);
            else for (int edge = 0; edge < 4; edge++) {
                int next = (edge + 1) % 4;
                doubleSidedQuad(pose, buffer, new Vec3[]{previous[edge], previous[next], ring[next], ring[edge]},
                        red, green, blue, previousAlpha, ringAlpha);
            }
            if (i == segments && ringAlpha > 0) doubleSidedQuad(pose, buffer, ring, red, green, blue, ringAlpha);
            previous = ring;
            previousAlpha = ringAlpha;
        }
    }
    private static void doubleSidedQuad(PoseStack pose, VertexConsumer buffer, Vec3[] corners,
                                        int red, int green, int blue, int alpha) {
        doubleSidedQuad(pose, buffer, corners, red, green, blue, alpha, alpha);
    }
    private static void doubleSidedQuad(PoseStack pose, VertexConsumer buffer, Vec3[] corners,
                                        int red, int green, int blue, int startAlpha, int endAlpha) {
        // RenderType.lightning uses back-face culling. Both windings also keep the
        // square volume visible when the camera is within it or looking along its axis.
        for (int index : new int[]{0, 1, 2, 3, 3, 2, 1, 0}) {
            Vec3 point = corners[index];
            buffer.addVertex(pose.last().pose(), (float) point.x, (float) point.y, (float) point.z)
                    .setColor(red, green, blue, index < 2 ? startAlpha : endAlpha);
        }
    }
    @Override public int getViewDistance() { return 96; }
    @Override public boolean shouldRenderOffScreen(PhysicsTractorBlockEntity be) {
        // A visible beam may extend into another section while its emitter is behind
        // the camera. Like the laser pointer, register it outside section-local culling.
        // This flag must stay stable: changing it with power would leave stale section lists.
        return true;
    }
    @Override public AABB getRenderBoundingBox(PhysicsTractorBlockEntity be) {
        AABB housing = new AABB(be.getBlockPos());
        return be.beamReady() ? housing.inflate(35) : housing;
    }
}
