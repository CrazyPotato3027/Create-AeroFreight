// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.infrastructure.config.ModConfigs;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Client-only route plans, shared by station screens in the same world and dimension. */
@EventBusSubscriber(modid = GeneratedMod.MOD_ID, value = Dist.CLIENT)
final class ClientRouteStore {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int VERSION = 1;
    private static final int SAVE_DELAY_MS = 250;
    private static final ScheduledExecutorService WRITER = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "AeroFreight route writer");
        thread.setDaemon(true);
        return thread;
    });
    private static Map<Key, List<BlockPos>> routes;
    private static Map<Key, List<BlockPos>> pending;
    private static ScheduledFuture<?> scheduled;
    private static volatile boolean showOtherRoutes = true;

    private ClientRouteStore() {}

    record Key(String world, String player, String dimension) {}
    private record Entry(Key key, List<Long> stops) {}
    private record SavedRoutes(int version, List<Entry> routes, Boolean showOtherRoutes) {}

    static boolean showOtherRoutes() { routes(); return showOtherRoutes; }

    static void toggleOtherRoutes() {
        var current = routes();
        showOtherRoutes = !showOtherRoutes;
        queueSave(Map.copyOf(current));
    }

    static Key key(Minecraft minecraft) {
        if (minecraft.player == null || minecraft.level == null) return null;
        String world;
        var integratedServer = minecraft.getSingleplayerServer();
        var remote = minecraft.getCurrentServer();
        if (integratedServer != null) {
            world = "local:" + integratedServer.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        } else if (remote != null) {
            var address = ServerAddress.parseString(remote.ip);
            world = "server:" + address.getHost().toLowerCase(Locale.ROOT) + ":" + address.getPort();
        } else return null;
        return new Key(world, minecraft.player.getUUID().toString(), minecraft.level.dimension().location().toString());
    }

    static List<BlockPos> plannedStops(Key key) {
        return key == null ? List.of() : routes().getOrDefault(key, List.of());
    }

    static List<BlockPos> visit(Key key, BlockPos station) {
        List<BlockPos> stops = plannedStops(key);
        if (!stops.contains(station)) return stops;
        List<BlockPos> remaining = new ArrayList<>(stops);
        remaining.remove(station);
        save(key, remaining);
        return List.copyOf(remaining);
    }

    static void save(Key key, List<BlockPos> stops) {
        if (key == null) return;
        var allRoutes = routes();
        if (stops.isEmpty()) allRoutes.remove(key);
        else allRoutes.put(key, List.copyOf(stops));

        queueSave(Map.copyOf(allRoutes));
    }

    private static synchronized void queueSave(Map<Key, List<BlockPos>> snapshot) {
        pending = snapshot;
        if (scheduled == null) {
            scheduled = WRITER.schedule(() -> writePending(true), SAVE_DELAY_MS, TimeUnit.MILLISECONDS);
        }
    }

    private static void writePending(boolean scheduledWrite) {
        Map<Key, List<BlockPos>> snapshot;
        synchronized (ClientRouteStore.class) {
            if (scheduledWrite) scheduled = null;
            snapshot = pending;
            pending = null;
        }
        if (snapshot != null) write(snapshot, path());
    }

    private static void write(Map<Key, List<BlockPos>> snapshot, Path target) {
        Path temporary = null;
        try {
            Files.createDirectories(target.getParent());
            temporary = Files.createTempFile(target.getParent(), "client_routes-", ".tmp");
            var entries = snapshot.entrySet().stream().map(entry -> new Entry(entry.getKey(),
                    entry.getValue().stream().map(BlockPos::asLong).toList())).toList();
            Files.writeString(temporary, GSON.toJson(new SavedRoutes(VERSION, entries, showOtherRoutes)));
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            LOGGER.warn("Unable to save freight routes to {}", target, exception);
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException exception) {
                    LOGGER.warn("Unable to clean up temporary freight route file {}", temporary, exception);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        RouteMapClient.clear();
        ClientMapIntegrations.clearTerrain();
        flushPending();
    }

    @SubscribeEvent
    public static void onShutdown(GameShuttingDownEvent event) {
        try {
            flushPending().get(5, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException exception) {
            LOGGER.warn("Unable to finish saving freight routes before shutdown", exception);
        }
    }

    private static Future<?> flushPending() {
        return WRITER.submit(() -> writePending(false));
    }

    private static Map<Key, List<BlockPos>> routes() {
        if (routes != null) return routes;
        routes = new LinkedHashMap<>();
        Path file = path();
        if (!Files.isRegularFile(file)) return routes;
        try (var reader = Files.newBufferedReader(file)) {
            var saved = GSON.fromJson(reader, SavedRoutes.class);
            if (saved == null || saved.version() != VERSION || saved.routes() == null) return routes;
            showOtherRoutes = !Boolean.FALSE.equals(saved.showOtherRoutes());
            for (Entry entry : saved.routes()) {
                if (entry == null || entry.key() == null || entry.stops() == null) continue;
                var stops = new LinkedHashSet<BlockPos>();
                entry.stops().stream().filter(Objects::nonNull).map(BlockPos::of).forEach(stops::add);
                if (!stops.isEmpty()) routes.put(entry.key(), List.copyOf(stops));
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Unable to read freight routes from {}", file, exception);
        }
        return routes;
    }

    private static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve(ModConfigs.CONFIG_DIRECTORY).resolve("client_routes.json");
    }
}
