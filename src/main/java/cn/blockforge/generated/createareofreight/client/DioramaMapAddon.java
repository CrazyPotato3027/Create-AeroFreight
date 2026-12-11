// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.WaypointSyncPayload;
import dev.diorama.api.BlockCoord;
import dev.diorama.api.DimensionId;
import dev.diorama.api.DioramaAddon;
import dev.diorama.api.DioramaApi;
import dev.diorama.api.DioramaEntrypoint;
import dev.diorama.api.MapView;
import dev.diorama.api.NewWaypoint;
import dev.diorama.api.ViewPlace;
import dev.diorama.api.Waypoint;
import dev.diorama.api.WaypointBatch;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import java.util.Set;

/** Diorama discovers this entrypoint only when its optional client API is installed. */
@DioramaEntrypoint
public final class DioramaMapAddon implements DioramaAddon, ClientMapIntegrations.DioramaProvider {
    private DioramaApi api;
    private MapView view;
    private boolean mapUnavailable;

    @Override public void onReady(DioramaApi api) {
        this.api = api;
        try { DioramaApi.class.getMethod("openView", Set.class); }
        catch (NoSuchMethodException | LinkageError failure) { mapUnavailable = true; }
        ClientMapIntegrations.installDiorama(this);
    }
    @Override public boolean terrainAvailable() { return !mapUnavailable; }

    @Override public RouteMapProjection render(GuiGraphics graphics, StationOrderMap.Viewport vp,
                                                float scale, float partialTick) {
        if (mapUnavailable || vp.width() <= 0 || vp.height() <= 0) return null;
        double zoom = vp.zoom() * scale;
        if (zoom < ViewPlace.MIN_ZOOM || zoom > ViewPlace.MAX_ZOOM) return null;
        try {
            if (api.world().isEmpty()) return null;
            if (view == null || !view.isOpen()) view = api.openView(Set.of());
            int left = (int) Math.floor(vp.left() * scale), top = (int) Math.floor(vp.top() * scale);
            int right = (int) Math.ceil(vp.right() * scale), bottom = (int) Math.ceil(vp.bottom() * scale);
            ViewPlace place = ViewPlace.builder(left, top, right - left, bottom - top)
                    .center(vp.centerX(), vp.centerY(), vp.centerZ()).zoom(zoom).build();
            // Extreme distances still fit on the default grid when the provider clamps its zoom.
            if (Math.abs(view.zoom(place) / zoom - 1) > 0.01) return null;
            double x = vp.centerX(), y = vp.centerY(), z = vp.centerZ();
            // Sample inward at the world border, where the API rejects out-of-world coordinates.
            double dx = x > 29_999_872 ? -128 : 128;
            double dz = z > 29_999_872 ? -128 : 128;
            var center = view.project(place, x, y, z);
            var east = view.project(place, x + dx, y, z);
            var south = view.project(place, x, y, z + dz);
            var up = view.project(place, x, y + 128, z);
            double norm = 128 * zoom;
            // Quantize the basis rather than letting insignificant floating point changes
            // reset the station editor's debounced viewport request every frame.
            var projection = new RouteMapProjection(axis(east.x() - center.x(), dx * zoom),
                    axis(south.x() - center.x(), dz * zoom), axis(up.x() - center.x(), norm),
                    axis(east.y() - center.y(), dx * zoom), axis(south.y() - center.y(), dz * zoom),
                    axis(up.y() - center.y(), norm));
            if (!projection.valid()) return null;
            // Diorama requires untransformed GUI coordinates; our container screens can scale their pose.
            graphics.flush();
            graphics.pose().pushPose();
            try {
                graphics.pose().setIdentity();
                return view.render(graphics, place, partialTick) ? projection : null;
            } finally {
                graphics.flush();
                graphics.pose().popPose();
            }
        } catch (LinkageError | RuntimeException failure) {
            mapUnavailable = true;
            closeMap();
            LogUtils.getLogger().warn("Diorama terrain API unavailable; preserving waypoint support", failure);
            return null;
        }
    }
    private static double axis(double delta, double norm) {
        return Math.rint(delta / norm * 1.e8) / 1.e8;
    }

    @Override public boolean waypoint(WaypointSyncPayload payload) {
        var world = api.world().orElse(null);
        if (world == null) return false;
        var tag = payload.destinations();
        String orderId = tag.getString("OrderId");
        if (orderId.isBlank()) return false;
        String name = "AeroFreight " + orderId;
        if (name.length() > NewWaypoint.MAX_NAME_LENGTH) return false;
        var points = api.waypoints();
        long revision = points.revision();
        var batch = WaypointBatch.builder();
        String targetDimension = tag.getString("Dimension");
        for (Waypoint point : points.all()) {
            if (point.kind() == Waypoint.Kind.MANUAL && point.addedBy().filter(api.modId()::equals).isPresent()
                    && point.name().equals(name)
                    && (targetDimension.isBlank() || point.dimension().toString().equals(targetDimension))) batch.remove(point.id());
        }
        if ("add".equals(tag.getString("Action"))) {
            var mc = Minecraft.getInstance();
            if (mc.level == null) return false;
            String dimension = tag.getString("Dimension");
            if (dimension.isBlank()) dimension = mc.level.dimension().location().toString();
            if (!world.dimension().equals(DimensionId.of(dimension))) return false;
            batch.add(NewWaypoint.builder(name, DimensionId.of(dimension),
                            BlockCoord.of(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z")))
                    .initials("AF").rgb(0xAA55FF).folder("AeroFreight").build());
        }
        return points.edit(world, revision, batch.build()).applied();
    }
    @Override public void closeMap() {
        if (view != null) {
            MapView closing = view;
            view = null;
            closing.close();
        }
    }
}
