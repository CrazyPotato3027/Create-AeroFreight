// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.fml.ModList;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.joml.Matrix4f;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.LinkedHashSet;
import java.util.List;

/** Read the installed Xaero client's map session. Xaero owns the loading queue and GPU textures. */
final class XaeroStationMap {
    private static final String MOD_ID = "xaeroworldmap";
    private static final ArtifactVersion MINIMUM_VERSION = new DefaultArtifactVersion("1.43.0");
    private static final String REQUEST = "AeroFreight route map";
    private static final int TILES_PER_REGION = 8;
    private static final int LEAF_TILE_SIZE = 64;
    private static final int LEAF_REGION_SIZE = TILES_PER_REGION * LEAF_TILE_SIZE;
    private static final int MAX_LOD = 3;
    private static final int MAX_DRAWN_TILES = 512;
    private static final int MAX_TILE_LOOKUPS = 2_048;
    private static final int MAX_COVERAGE_UPDATES = 8;
    private static final int UNKNOWN_HEIGHT = 32767;
    private static final int LOAD_INTERVAL_MS = 180;
    private static final int DETECTION_SCAN_BUDGET = 64;
    private static final int BRANCH_CHECK_BUDGET = 6;
    private static final Cache<Object, Coverage> COVERAGE = CacheBuilder.newBuilder()
            .weakKeys().maximumSize(1_024).build();
    private static Access access;
    private static boolean checked;
    private static Object renderLevel;
    private static Object renderDimension;
    private static int renderLayer;
    private static long nextLoad;
    private static int branchCursor;
    private static Area lastBranchArea;
    private static int lastBranchLod;
    private static List<MapRegion> visibleRegions = List.of();
    private static DetectedRegions survey;

    private XaeroStationMap() {}

    static void clear() {
        renderLevel = null;
        renderDimension = null;
        nextLoad = 0;
        branchCursor = 0;
        lastBranchArea = null;
        visibleRegions = List.of();
        survey = null;
        COVERAGE.invalidateAll();
    }

    static void render(GuiGraphics graphics, Minecraft minecraft, StationOrderMap.Viewport view) {
        if (minecraft.level == null || minecraft.player == null) return;
        try {
            if (!checked) {
                checked = true;
                var installed = ModList.get().getModContainerById(MOD_ID);
                if (installed.isPresent() && installed.get().getModInfo().getVersion().compareTo(MINIMUM_VERSION) >= 0) {
                    access = new Access();
                }
            }
            if (access == null) return;
            Object session = access.currentSession.invoke(null);
            if (session == null) return;
            Object processor = access.mapProcessor.invoke(session);
            if (processor == null || access.clientWorld.invoke(processor) != minecraft.level
                    || !(boolean) access.worldUsable.invoke(processor)
                    || (boolean) access.waitingForWorld.invoke(processor)
                    || (boolean) access.mapLocked.invoke(processor)) return;
            Object mapWorld = access.mapWorld.invoke(processor);
            if (mapWorld == null || !minecraft.level.dimension().equals(access.dimension.invoke(mapWorld))) return;
            if ((boolean) access.hasEffect.invoke(null, minecraft.player, access.noMap)
                    || (boolean) access.hasEffect.invoke(null, minecraft.player, access.noMapHarmful)) return;
            Object requiredItem = access.mapItem.invoke(processor);
            if (requiredItem != null && !(boolean) access.hasItem.invoke(null, minecraft.player, requiredItem)) return;

            Object loader = access.mapLoader.invoke(processor);
            if (!(boolean) access.detectionComplete.invoke(loader)) return;
            int layer = (int) access.caveLayer.invoke(processor);
            Object dimension = access.currentDimension.invoke(mapWorld);
            if (dimension == null) return;
            if (renderLevel != minecraft.level || renderDimension != dimension || renderLayer != layer) {
                clear();
                renderLevel = minecraft.level;
                renderDimension = dimension;
                renderLayer = layer;
            }
            int lod = 0;
            while (lod < MAX_LOD && (LEAF_TILE_SIZE << lod) * view.zoom() < 14) lod++;
            requestVisibleRegions(processor, dimension, loader, layer, lod, view);

            ShaderInstance shader = (ShaderInstance) access.worldMapShader.get(null);
            if (shader == null) return;
            var brightness = shader.getUniform("Brightness");
            var withLight = shader.getUniform("WithLight");
            if (brightness == null || withLight == null) return;
            graphics.flush();
            ShaderInstance previousShader = RenderSystem.getShader();
            int previousTexture = RenderSystem.getShaderTexture(0);
            float previousBrightness = brightness.getFloatBuffer().get(0);
            int previousLight = withLight.getIntBuffer().get(0);
            brightness.set((float) access.brightness.invoke(processor));
            RenderSystem.setShader(() -> shader);
            try {
                // The coarse mask only paints explored areas. Finer levels underneath stay visible in its gaps.
                for (int fallback = 0; fallback < lod; fallback++) {
                    drawLevel(graphics, fallback, view, 160 / lod, MAX_TILE_LOOKUPS / lod, withLight);
                }
                drawLevel(graphics, lod, view, MAX_DRAWN_TILES, MAX_TILE_LOOKUPS, withLight);
            } finally {
                brightness.set(previousBrightness);
                withLight.set(previousLight);
                RenderSystem.setShaderTexture(0, previousTexture);
                RenderSystem.setShader(() -> previousShader);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            access = null;
            clear();
            LogUtils.getLogger().warn("Xaero route-map terrain is unavailable; falling back to the map grid", failure);
        }
    }

    private static void requestVisibleRegions(Object processor, Object dimension, Object loader, int layer, int lod,
                                              StationOrderMap.Viewport view) throws ReflectiveOperationException {
        long now = Util.getMillis();
        if (now < nextLoad) return;
        nextLoad = now + LOAD_INTERVAL_MS;
        Area visible = Area.of(view, LEAF_REGION_SIZE);
        if (!visible.equals(lastBranchArea) || lod != lastBranchLod) {
            lastBranchArea = visible;
            lastBranchLod = lod;
            branchCursor = 0;
        }
        Object manager = access.regionManager.invoke(dimension);
        visibleRegions = collectVisibleRegions(manager, layer, lod, visible, view);
        if ((boolean) access.uploadingPaused.invoke(processor) || access.pauseRequests.getBoolean(null)) return;
        if (lod > 0) completeBranches(processor, loader, lod, visible);
        if ((int) access.pendingLeaves.invoke(loader) < 4) requestVisibleLeaf(processor, loader, manager, layer, visible, view);
    }

    private static List<MapRegion> collectVisibleRegions(Object manager, int layer, int lod, Area area,
                                                          StationOrderMap.Viewport view) throws ReflectiveOperationException {
        List<?> loaded = (List<?>) access.loadedRegions.invoke(manager);
        List<?> snapshot;
        synchronized (loaded) {
            snapshot = new ArrayList<>(loaded);
        }
        List<MapRegion> regions = new ArrayList<>();
        for (Object region : snapshot) {
            int level = (int) access.regionLevel.invoke(region);
            if (level > lod || (int) access.regionLayer.invoke(region) != layer) continue;
            int x = (int) access.regionX.invoke(region);
            int z = (int) access.regionZ.invoke(region);
            if (area.contains(x, z, level)) regions.add(new MapRegion(region, x, z, level));
        }
        regions.sort(Comparator.comparingDouble(region -> region.distanceFrom(view)));
        return regions;
    }

    private static void completeBranches(Object processor, Object loader, int lod, Area visible)
            throws ReflectiveOperationException {
        if (visibleRegions.isEmpty()) return;
        var checked = new LinkedHashSet<Object>();
        var requests = new ArrayList<>();
        var waiting = new boolean[1];
        for (int i = 0; i < Math.min(DETECTION_SCAN_BUDGET, visibleRegions.size()) && checked.size() < BRANCH_CHECK_BUDGET; i++) {
            var region = visibleRegions.get(Math.floorMod(branchCursor++, visibleRegions.size()));
            Object parent = region.handle();
            for (int level = region.lod() + 1; level <= lod && checked.size() < BRANCH_CHECK_BUDGET; level++) {
                parent = access.parentRegion.invoke(parent);
                if (parent == null) break;
                if (!checked.add(parent)) continue;
                // Xaero's native map uses this check to merge children and collect missing branch caches.
                access.checkBranch.invoke(parent, processor, false, waiting, requests, lod,
                        visible.minX(), visible.minZ(), visible.maxX(), visible.maxZ());
            }
        }
        int room = 2 - (int) access.pendingBranches.invoke(loader);
        for (Object branch : requests) {
            if (room <= 0) break;
            if (!(boolean) access.loaded.invoke(branch) && !(boolean) access.reloadRequested.invoke(branch)
                    && !(boolean) access.recacheRequested.invoke(branch)) {
                access.setReloadRequested.invoke(branch, true, REQUEST);
                access.requestBranch.invoke(loader, branch, REQUEST, false);
                room--;
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void requestVisibleLeaf(Object processor, Object loader, Object manager, int layer, Area visible,
                                           StationOrderMap.Viewport view) throws ReflectiveOperationException {
        int centerX = (int) Math.floor(view.centerX() / LEAF_REGION_SIZE);
        int centerZ = (int) Math.floor(view.centerZ() / LEAF_REGION_SIZE);
        if (requestLeaf(processor, loader, layer, centerX, centerZ)) return;
        for (int z = centerZ - 1; z <= centerZ + 1; z++) {
            for (int x = centerX - 1; x <= centerX + 1; x++) {
                if (x == centerX && z == centerZ) continue;
                if (visible.contains(x, z, 0) && requestLeaf(processor, loader, layer, x, z)) return;
            }
        }
        Object mapLayer = access.mapLayer.invoke(manager, layer);
        if (mapLayer == null) return;
        var detected = (Hashtable<Integer, Hashtable<Integer, ?>>) access.detectedRegions.invoke(mapLayer);
        if (survey == null || survey.detected != detected) survey = new DetectedRegions(detected);
        for (int i = 0; i < DETECTION_SCAN_BUDGET; i++) {
            if (survey.rows.hasMoreElements()) {
                int z = survey.rows.nextElement();
                if (visible.contains(survey.x, z, 0) && requestLeaf(processor, loader, layer, survey.x, z)) return;
            } else if (survey.columns.hasMoreElements()) {
                survey.x = survey.columns.nextElement();
                var column = detected.get(survey.x);
                if (survey.x >= visible.minX() && survey.x <= visible.maxX() && column != null) survey.rows = column.keys();
            } else {
                survey.columns = detected.keys();
                return;
            }
        }
    }

    private static boolean requestLeaf(Object processor, Object loader, int layer, int x, int z)
            throws ReflectiveOperationException {
        Object leaf = access.leafRegion.invoke(processor, layer, x, z, false);
        if (leaf == null && (boolean) access.detectedRegion.invoke(processor, layer, x, z)) {
            leaf = access.leafRegion.invoke(processor, layer, x, z, true);
        }
        if (leaf == null || (boolean) access.loaded.invoke(leaf) || !(boolean) access.canRequestLeaf.invoke(leaf)) return false;
        access.requestLeaf.invoke(loader, leaf, REQUEST, false);
        return true;
    }

    private static final class DetectedRegions {
        final Hashtable<Integer, Hashtable<Integer, ?>> detected;
        Enumeration<Integer> columns;
        Enumeration<Integer> rows = Collections.emptyEnumeration();
        int x;

        DetectedRegions(Hashtable<Integer, Hashtable<Integer, ?>> detected) {
            this.detected = detected;
            columns = detected.keys();
        }
    }

    private record MapRegion(Object handle, int x, int z, int lod) {
        double distanceFrom(StationOrderMap.Viewport view) {
            int size = LEAF_REGION_SIZE << lod;
            double dx = (x + .5) * size - view.centerX();
            double dz = (z + .5) * size - view.centerZ();
            return dx * dx + dz * dz;
        }
    }

    private static void drawLevel(GuiGraphics graphics, int lod, StationOrderMap.Viewport view,
                                  int budget, int lookupBudget, Uniform withLight)
            throws ReflectiveOperationException {
        int tileSize = LEAF_TILE_SIZE << lod;
        Area tiles = Area.of(view, tileSize);
        int drawn = 0;
        int lookups = 0;
        int light = -1;
        int coverageUpdates = 0;
        for (var visible : visibleRegions) {
            if (visible.lod() != lod || !(boolean) access.hasTextures.invoke(visible.handle())) continue;
            Object region = visible.handle();
            int baseX = visible.x() * TILES_PER_REGION;
            int baseZ = visible.z() * TILES_PER_REGION;
            int endX = Math.min(TILES_PER_REGION - 1, tiles.maxX() - baseX);
            int endZ = Math.min(TILES_PER_REGION - 1, tiles.maxZ() - baseZ);
            for (int tz = Math.max(0, tiles.minZ() - baseZ); tz <= endZ; tz++) {
                for (int tx = Math.max(0, tiles.minX() - baseX); tx <= endX; tx++) {
                    if (++lookups > lookupBudget) return;
                    Object texture = access.texture.invoke(region, tx, tz);
                    if (texture == null) continue;
                    int id = (int) access.textureId.invoke(texture);
                    if (id <= 0) continue;
                    List<TileArea> areas = FULL_TILE;
                    if (lod > 0) {
                        int version = (int) access.textureVersion.invoke(texture);
                        Coverage coverage = COVERAGE.getIfPresent(texture);
                        if (coverage == null || coverage.textureId() != id || coverage.version() != version) {
                            if (coverageUpdates >= MAX_COVERAGE_UPDATES) continue;
                            coverageUpdates++;
                            coverage = new Coverage(id, version, coveredAreas(texture));
                            COVERAGE.put(texture, coverage);
                        }
                        areas = coverage.areas();
                        if (areas.isEmpty()) continue;
                    }
                    int nextLight = (boolean) access.textureHasLight.invoke(texture) ? 1 : 0;
                    if (light != nextLight) {
                        withLight.set(nextLight);
                        light = nextLight;
                    }
                    drawTile(graphics, view, (baseX + tx) * tileSize, (baseZ + tz) * tileSize, tileSize, id, areas);
                    if (++drawn == budget) return;
                }
            }
        }
    }

    // Xaero clears missing quadrants in a branch texture to opaque black. Its height
    // metadata marks those texels as absent and still identifies valid black terrain.
    private static List<TileArea> coveredAreas(Object texture) throws ReflectiveOperationException {
        List<TileArea> areas = new ArrayList<>();
        long previous = 0;
        int top = 0;
        try {
            for (int z = 0; z < LEAF_TILE_SIZE; z++) {
                long row = 0;
                for (int x = 0; x < LEAF_TILE_SIZE; x++) {
                    if ((int) access.terrainHeight.invokeExact(texture, x, z) != UNKNOWN_HEIGHT
                            || (int) access.terrainTopHeight.invokeExact(texture, x, z) != UNKNOWN_HEIGHT) {
                        row |= 1L << x;
                    }
                }
                if (row != previous) {
                    addAreas(areas, previous, top, z);
                    top = z;
                    previous = row;
                }
            }
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Throwable failure) {
            throw new ReflectiveOperationException("Unable to read Xaero terrain coverage", failure);
        }
        if (top == 0 && previous == -1L) return FULL_TILE;
        addAreas(areas, previous, top, LEAF_TILE_SIZE);
        return List.copyOf(areas);
    }

    private static void addAreas(List<TileArea> areas, long row, int top, int bottom) {
        while (row != 0) {
            int left = Long.numberOfTrailingZeros(row);
            int length = Long.numberOfTrailingZeros(~(row >>> left));
            int right = left + length;
            areas.add(new TileArea(left, top, right, bottom));
            if (right == LEAF_TILE_SIZE) break;
            row &= -1L << right;
        }
    }

    private static void drawTile(GuiGraphics graphics, StationOrderMap.Viewport view, int x, int z, int size,
                                 int texture, List<TileArea> areas) {
        float left = (float) view.xAt(x);
        float right = (float) view.xAt(x + size);
        float top = (float) view.yAt(z);
        float bottom = (float) view.yAt(z + size);
        var pose = graphics.pose().last().pose();
        RenderSystem.setShaderTexture(0, texture);
        var vertices = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (TileArea area : areas) {
            area.addQuad(vertices, pose, left, top, right - left, bottom - top);
        }
        BufferUploader.drawWithShader(vertices.buildOrThrow());
    }

    private static final List<TileArea> FULL_TILE = List.of(new TileArea(0, 0, LEAF_TILE_SIZE, LEAF_TILE_SIZE));

    private record Coverage(int textureId, int version, List<TileArea> areas) {}

    private record TileArea(int x0, int z0, int x1, int z1) {
        void addQuad(BufferBuilder vertices, Matrix4f pose, float left, float top, float width, float height) {
            float u0 = (float) x0 / LEAF_TILE_SIZE;
            float v0 = (float) z0 / LEAF_TILE_SIZE;
            float u1 = (float) x1 / LEAF_TILE_SIZE;
            float v1 = (float) z1 / LEAF_TILE_SIZE;
            float xMin = left + u0 * width;
            float xMax = left + u1 * width;
            float yMin = top + v0 * height;
            float yMax = top + v1 * height;
            vertices.addVertex(pose, xMin, yMin, 0).setUv(u0, v0);
            vertices.addVertex(pose, xMin, yMax, 0).setUv(u0, v1);
            vertices.addVertex(pose, xMax, yMax, 0).setUv(u1, v1);
            vertices.addVertex(pose, xMax, yMin, 0).setUv(u1, v0);
        }
    }

    private record Area(int minX, int minZ, int maxX, int maxZ) {
        static Area of(StationOrderMap.Viewport view, int size) {
            return new Area((int) Math.floor(view.worldX(view.left()) / size),
                    (int) Math.floor(view.worldZ(view.top()) / size),
                    (int) Math.floor(view.worldX(view.right()) / size),
                    (int) Math.floor(view.worldZ(view.bottom()) / size));
        }
        boolean contains(int x, int z, int lod) {
            return x >= (minX >> lod) && x <= (maxX >> lod) && z >= (minZ >> lod) && z <= (maxZ >> lod);
        }
    }

    private static final class Access {
        final Method currentSession;
        final Method mapProcessor;
        final Method clientWorld;
        final Method worldUsable;
        final Method waitingForWorld;
        final Method mapLocked;
        final Method mapWorld;
        final Method dimension;
        final Method currentDimension;
        final Method regionManager;
        final Method mapLayer;
        final Method detectedRegions;
        final Method loadedRegions;
        final Method regionX;
        final Method regionZ;
        final Method regionLevel;
        final Method regionLayer;
        final Method parentRegion;
        final Method checkBranch;
        final Method uploadingPaused;
        final Field pauseRequests;
        final Method hasEffect;
        final Method hasItem;
        final Method mapItem;
        final Object noMap;
        final Object noMapHarmful;
        final Method mapLoader;
        final Method detectionComplete;
        final Method caveLayer;
        final Method pendingLeaves;
        final Method pendingBranches;
        final Method leafRegion;
        final Method detectedRegion;
        final Method loaded;
        final Method reloadRequested;
        final Method recacheRequested;
        final Method setReloadRequested;
        final Method canRequestLeaf;
        final Method requestBranch;
        final Method requestLeaf;
        final Method hasTextures;
        final Method texture;
        final Method textureId;
        final Method textureVersion;
        final MethodHandle terrainHeight;
        final MethodHandle terrainTopHeight;
        final Method textureHasLight;
        final Method brightness;
        final Field worldMapShader;

        Access() throws ReflectiveOperationException {
            Class<?> session = Class.forName("xaero.map.WorldMapSession");
            Class<?> processor = Class.forName("xaero.map.MapProcessor");
            Class<?> world = Class.forName("xaero.map.world.MapWorld");
            Class<?> mapDimension = Class.forName("xaero.map.world.MapDimension");
            Class<?> manager = Class.forName("xaero.map.region.LayeredRegionManager");
            Class<?> layer = Class.forName("xaero.map.region.MapLayer");
            Class<?> effects = Class.forName("xaero.map.effects.Effects");
            Class<?> misc = Class.forName("xaero.map.misc.Misc");
            Class<?> loader = Class.forName("xaero.map.file.MapSaveLoad");
            Class<?> leaf = Class.forName("xaero.map.region.MapRegion");
            Class<?> leveled = Class.forName("xaero.map.region.LeveledRegion");
            Class<?> branch = Class.forName("xaero.map.region.BranchLeveledRegion");
            Class<?> regionTexture = Class.forName("xaero.map.region.texture.RegionTexture");
            currentSession = session.getMethod("getCurrentSession");
            mapProcessor = session.getMethod("getMapProcessor");
            clientWorld = processor.getMethod("getWorld");
            worldUsable = processor.getMethod("isMapWorldUsable");
            waitingForWorld = processor.getMethod("isWaitingForWorldUpdate");
            mapLocked = processor.getMethod("isCurrentMapLocked");
            mapWorld = processor.getMethod("getMapWorld");
            dimension = world.getMethod("getCurrentDimensionId");
            currentDimension = world.getMethod("getCurrentDimension");
            regionManager = mapDimension.getMethod("getLayeredMapRegions");
            mapLayer = manager.getMethod("getLayer", int.class);
            detectedRegions = layer.getMethod("getDetectedRegions");
            loadedRegions = manager.getMethod("getLoadedListUnsynced");
            regionX = leveled.getMethod("getRegionX");
            regionZ = leveled.getMethod("getRegionZ");
            regionLevel = leveled.getMethod("getLevel");
            regionLayer = leveled.getMethod("getCaveLayer");
            parentRegion = leveled.getMethod("getParent");
            checkBranch = branch.getMethod("checkForUpdates", processor, boolean.class, boolean[].class, ArrayList.class,
                    int.class, int.class, int.class, int.class, int.class);
            uploadingPaused = processor.getMethod("isUploadingPaused");
            pauseRequests = Class.forName("xaero.map.WorldMap").getField("pauseRequests");
            hasEffect = misc.getMethod("hasEffect", Player.class, Holder.class);
            hasItem = misc.getMethod("hasItem", Player.class, Item.class);
            mapItem = processor.getMethod("getMapItem");
            noMap = effects.getField("NO_WORLD_MAP").get(null);
            noMapHarmful = effects.getField("NO_WORLD_MAP_HARMFUL").get(null);
            mapLoader = processor.getMethod("getMapSaveLoad");
            detectionComplete = loader.getMethod("isRegionDetectionComplete");
            caveLayer = processor.getMethod("getCurrentCaveLayer");
            pendingLeaves = loader.getMethod("getSizeOfToLoad");
            pendingBranches = loader.getMethod("getSizeOfToLoadBranchCache");
            leafRegion = processor.getMethod("getLeafMapRegion", int.class, int.class, int.class, boolean.class);
            detectedRegion = processor.getMethod("regionDetectionExists", int.class, int.class, int.class);
            loaded = leveled.getMethod("isLoaded");
            reloadRequested = leveled.getMethod("reloadHasBeenRequested");
            recacheRequested = leveled.getMethod("recacheHasBeenRequested");
            setReloadRequested = leveled.getMethod("setReloadHasBeenRequested", boolean.class, String.class);
            canRequestLeaf = leaf.getMethod("canRequestReload_unsynced");
            requestBranch = loader.getMethod("requestBranchCache", branch, String.class, boolean.class);
            requestLeaf = loader.getMethod("requestLoad", leaf, String.class, boolean.class);
            hasTextures = leveled.getMethod("hasTextures");
            texture = leveled.getMethod("getTexture", int.class, int.class);
            textureId = regionTexture.getMethod("getGlColorTexture");
            textureVersion = regionTexture.getMethod("getTextureVersion");
            var lookup = MethodHandles.publicLookup();
            var heightType = MethodType.methodType(int.class, Object.class, int.class, int.class);
            terrainHeight = lookup.unreflect(regionTexture.getMethod("getHeight", int.class, int.class)).asType(heightType);
            terrainTopHeight = lookup.unreflect(regionTexture.getMethod("getTopHeight", int.class, int.class)).asType(heightType);
            textureHasLight = regionTexture.getMethod("getTextureHasLight");
            brightness = processor.getMethod("getBrightness");
            worldMapShader = Class.forName("xaero.lib.client.graphics.shader.LibShaders").getField("WORLD_MAP");
        }
    }
}
