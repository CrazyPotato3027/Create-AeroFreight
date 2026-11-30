// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.CargoLocateHighlightPayload;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import com.mojang.blaze3d.vertex.Tesselator;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** One client-local outline, attached to the displayed pose of the most recently located cargo. */
@EventBusSubscriber(modid = GeneratedMod.MOD_ID, value = Dist.CLIENT)
public final class CargoLocateOutline {
    private static final long DURATION = TimeUnit.SECONDS.toNanos(5);
    private static final long FADE_TIME = TimeUnit.MILLISECONDS.toNanos(450);
    private static final int PARTICLE_LIMIT = 192;
    private static final double PADDING = .075;
    private static final double FLOW_SPEED = 1.8;
    // Use the neutral vanilla end-rod sprites so the visible hue is set by the order card.
    private static final ResourceLocation SPARK_HEAD = ResourceLocation.withDefaultNamespace("glitter_7");
    private static final ResourceLocation SPARK_TAIL = ResourceLocation.withDefaultNamespace("glitter_3");
    private static Outline active;

    private CargoLocateOutline() {}

    public static void accept(CargoLocateHighlightPayload payload) {
        var level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().location().equals(payload.dimension())) return;
        if (loadedCargo(level, payload.cargo()) == null) return;
        active = new Outline(level, payload.cargo(), payload.color() & 0xFFFFFF, System.nanoTime());
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (active != null && (active.level != Minecraft.getInstance().level
                || System.nanoTime() - active.started >= DURATION
                || loadedCargo(active.level, active.cargo) == null)) active = null;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (active == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES
                || active.level != Minecraft.getInstance().level) return;
        long elapsed = System.nanoTime() - active.started;
        long remaining = DURATION - elapsed;
        if (remaining <= 0) return;
        var cargo = loadedCargo(active.level, active.cargo);
        if (cargo == null) return;
        var bounds = cargo.getPlot().getBoundingBox();
        if (bounds == null || bounds.maxX() < bounds.minX()
                || bounds.maxY() < bounds.minY() || bounds.maxZ() < bounds.minZ()) return;
        var plotBounds = new PlotBounds(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ());
        if (!plotBounds.equals(active.bounds)) {
            active.bounds = plotBounds;
            active.edges = buildEdges(plotBounds);
        }
        var particles = Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
        if (!(particles instanceof TextureAtlas atlas)) return;
        var headSprite = atlas.getSprite(SPARK_HEAD);
        var tailSprite = atlas.getSprite(SPARK_TAIL);
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var pose = cargo.renderPose(partialTick);
        var camera = event.getCamera();
        var eye = camera.getPosition();
        var right = new Vector3f(1, 0, 0).rotate(camera.rotation());
        var up = new Vector3f(0, 1, 0).rotate(camera.rotation());
        var matrix = event.getPoseStack().last().pose();
        var local = new Vector3d();
        var world = new Vector3d();
        double opacity = Math.min(1, (double) remaining / FADE_TIME);
        double seconds = elapsed / (double) TimeUnit.SECONDS.toNanos(1);
        // Build and submit our own mesh. Other renderers' shared buffers may already be flushed.
        var type = RenderType.text(TextureAtlas.LOCATION_PARTICLES);
        var vertices = Tesselator.getInstance().begin(type.mode(), type.format());
        for (var edge : active.edges) {
            double step = edge.length / edge.count;
            double offset = edge.offset(seconds);
            for (int i = 0; i < edge.count; i++) {
                double distance = (i + offset) * step;
                double brightness = edge.brightness(distance, seconds);
                double endpointFade = Math.min(1, Math.min(distance, edge.length - distance) / (step * .32));
                int alpha = (int) ((124 + 126 * brightness) * opacity * endpointFade);
                if (alpha < 10) continue;
                local.set(edge.start).setComponent(edge.axis, edge.start.get(edge.axis) + distance);
                pose.transformPosition(local, world);
                float x = (float) (world.x - eye.x);
                float y = (float) (world.y - eye.y);
                float z = (float) (world.z - eye.z);
                var sprite = brightness > .6 ? headSprite : tailSprite;
                float size = (float) (.055 + .047 * brightness);
                float rx = right.x * size, ry = right.y * size, rz = right.z * size;
                float ux = up.x * size, uy = up.y * size, uz = up.z * size;
                int color = alpha << 24 | active.color;
                vertices.addVertex(matrix, x - rx + ux, y - ry + uy, z - rz + uz)
                        .setColor(color).setUv(sprite.getU0(), sprite.getV0()).setLight(LightTexture.FULL_BRIGHT);
                vertices.addVertex(matrix, x - rx - ux, y - ry - uy, z - rz - uz)
                        .setColor(color).setUv(sprite.getU0(), sprite.getV1()).setLight(LightTexture.FULL_BRIGHT);
                vertices.addVertex(matrix, x + rx - ux, y + ry - uy, z + rz - uz)
                        .setColor(color).setUv(sprite.getU1(), sprite.getV1()).setLight(LightTexture.FULL_BRIGHT);
                vertices.addVertex(matrix, x + rx + ux, y + ry + uy, z + rz + uz)
                        .setColor(color).setUv(sprite.getU1(), sprite.getV0()).setLight(LightTexture.FULL_BRIGHT);
            }
        }
        var mesh = vertices.build();
        if (mesh != null) type.draw(mesh);
    }

    private static ClientSubLevel loadedCargo(ClientLevel level, UUID id) {
        var container = SubLevelContainer.getContainer(level);
        return container != null && container.getSubLevel(id) instanceof ClientSubLevel cargo && !cargo.isRemoved()
                ? cargo : null;
    }

    static List<Edge> buildEdges(PlotBounds bounds) {
        double[] low = {bounds.minX - PADDING, bounds.minY - PADDING, bounds.minZ - PADDING};
        // Sable's plot bounds are inclusive block positions.
        double[] high = {bounds.maxX + 1.0 + PADDING, bounds.maxY + 1.0 + PADDING, bounds.maxZ + 1.0 + PADDING};
        double perimeter = 4 * (high[0] - low[0] + high[1] - low[1] + high[2] - low[2]);
        double spacing = Math.max(.22, perimeter / (PARTICLE_LIMIT - 12));
        List<Edge> edges = new ArrayList<>(12);
        for (int corner = 0; corner < 8; corner++) {
            var start = new Vector3d((corner & 1) == 0 ? low[0] : high[0],
                    (corner & 2) == 0 ? low[1] : high[1], (corner & 4) == 0 ? low[2] : high[2]);
            for (int axis = 0; axis < 3; axis++) {
                if ((corner & (1 << axis)) != 0) continue;
                double length = high[axis] - low[axis];
                double wavelength = length / Math.max(1, Math.round(length / 1.6));
                double phase = (corner * 3 + axis + 1) * .381966;
                boolean reverse = (Integer.bitCount(corner) & 1) == 1;
                edges.add(new Edge(start, axis, length, (int) Math.ceil(length / spacing), wavelength, phase, reverse));
            }
        }
        return edges;
    }

    record PlotBounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {}

    record Edge(Vector3d start, int axis, double length, int count, double wavelength, double phase, boolean reverse) {
        double offset(double seconds) {
            double progress = phase + (reverse ? -1 : 1) * seconds * FLOW_SPEED * count / length;
            return progress - Math.floor(progress);
        }

        double brightness(double distance, double seconds) {
            double traveled = reverse ? length - distance : distance;
            double wave = (seconds * FLOW_SPEED - traveled) / wavelength + phase;
            double lag = wave - Math.floor(wave);
            return Math.max(0, 1 - lag / .56);
        }
    }

    private static final class Outline {
        private final ClientLevel level;
        private final UUID cargo;
        private final int color;
        private final long started;
        private PlotBounds bounds;
        private List<Edge> edges;

        private Outline(ClientLevel level, UUID cargo, int color, long started) {
            this.level = level;
            this.cargo = cargo;
            this.color = color;
            this.started = started;
        }
    }
}
