// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.WaypointSyncPayload;
import cn.blockforge.generated.createareofreight.infrastructure.config.ClientMapConfig;
import cn.blockforge.generated.createareofreight.infrastructure.config.ClientMapConfig.Source;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

/** Optional providers are never referenced from common/network code. */
@EventBusSubscriber(modid = GeneratedMod.MOD_ID, value = Dist.CLIENT)
public final class ClientMapIntegrations {
    interface DioramaProvider {
        boolean terrainAvailable();
        RouteMapProjection render(GuiGraphics graphics, StationOrderMap.Viewport viewport, float scale, float partialTick);
        boolean waypoint(WaypointSyncPayload payload);
        void closeMap();
    }
    private static DioramaProvider diorama;
    private static boolean xaeroTerrainAvailable, xaeroWaypointAvailable, providersChecked;
    private static int idleTicks;
    private static Source lastTerrain = Source.NONE;

    private ClientMapIntegrations() {}
    static void installDiorama(DioramaProvider provider) { diorama = provider; }

    private static void checkProviders() {
        if (providersChecked) return;
        providersChecked = true;
        xaeroTerrainAvailable = ModList.get().getModContainerById("xaeroworldmap")
                .map(c -> c.getModInfo().getVersion().compareTo(new DefaultArtifactVersion("1.43.0")) >= 0)
                .orElse(false);
        xaeroWaypointAvailable = ModList.get().isLoaded("xaerominimap");
    }
    static Source choose(Source preference, boolean xaero, boolean diorama) {
        return switch (preference) {
            case AUTO -> xaero ? Source.XAERO : diorama ? Source.DIORAMA : Source.NONE;
            case XAERO -> xaero ? Source.XAERO : Source.NONE;
            case DIORAMA -> diorama ? Source.DIORAMA : Source.NONE;
            case NONE -> Source.NONE;
        };
    }
    static Source availableTiles(Source source) {
        checkProviders();
        return choose(source, xaeroTerrainAvailable, diorama != null && diorama.terrainAvailable());
    }
    static Source availableWaypoints(Source source) {
        checkProviders();
        return choose(source, xaeroWaypointAvailable, diorama != null);
    }

    static RouteMapProjection renderTerrain(GuiGraphics graphics, Minecraft minecraft, StationOrderMap.Viewport viewport,
                                            float scale, float partialTick) {
        Source selected = availableTiles(ClientMapConfig.MAP_TILES.get());
        if (selected != lastTerrain) {
            clearTerrain();
            lastTerrain = selected;
        }
        idleTicks = 0;
        if (selected == Source.XAERO) {
            XaeroStationMap.render(graphics, minecraft, viewport);
        } else if (selected == Source.DIORAMA) {
            try {
                RouteMapProjection projection = diorama.render(graphics, viewport, scale, partialTick);
                if (projection != null && projection.valid()) return projection;
            } catch (RuntimeException | LinkageError failure) {
                LogUtils.getLogger().warn("Diorama map view failed; displaying the route grid", failure);
                clearTerrain();
            }
        }
        return RouteMapProjection.FLAT;
    }

    public static void applyWaypoint(WaypointSyncPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        String action = payload.destinations().getString("Action");
        Source preference = ClientMapConfig.WAYPOINTS.get();
        if ("remove".equals(action)) {
            // A player may have selected another provider since creating the waypoint.
            checkProviders();
            if (xaeroWaypointAvailable) XaeroWaypointBridge.apply(payload);
            if (diorama != null) safeDioramaWaypoint(payload);
            return;
        }
        if (!"add".equals(action)) return;
        Source selected = availableWaypoints(preference);
        boolean success = switch (selected) {
            case XAERO -> XaeroWaypointBridge.apply(payload);
            case DIORAMA -> safeDioramaWaypoint(payload);
            default -> false;
        };
        mc.player.displayClientMessage(Component.translatable(success
                ? "message.create_aerofreight.waypoint_created"
                : "message.create_aerofreight.waypoint_unavailable"), false);
    }
    private static boolean safeDioramaWaypoint(WaypointSyncPayload payload) {
        try { return diorama != null && diorama.waypoint(payload); }
        catch (RuntimeException | LinkageError failure) {
            LogUtils.getLogger().warn("Diorama order waypoint could not be updated", failure);
            return false;
        }
    }
    public static void clearTerrain() {
        XaeroStationMap.clear();
        if (diorama != null) {
            try { diorama.closeMap(); }
            catch (RuntimeException | LinkageError failure) {
                LogUtils.getLogger().warn("Unable to close Diorama route map", failure);
            }
        }
        lastTerrain = Source.NONE;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (lastTerrain == Source.DIORAMA && ++idleTicks > 20) clearTerrain();
    }
}
