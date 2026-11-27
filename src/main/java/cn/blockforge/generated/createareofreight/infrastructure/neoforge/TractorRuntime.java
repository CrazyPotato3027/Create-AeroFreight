// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.block.PhysicsTractorBlockEntity;
import cn.blockforge.generated.createareofreight.block.TractionAnchorBlockEntity;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePostPhysicsTickEvent;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePrePhysicsTickEvent;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Runtime-only leases and protection cache; never keeps deleted cargo UUIDs or loading tickets. */
public final class TractorRuntime {
    private record Protection(boolean blocked, long checked) {}
    private static final class World {
        final Set<PhysicsTractorBlockEntity> devices = ConcurrentHashMap.newKeySet();
        final Map<UUID, PhysicsTractorBlockEntity> claims = new ConcurrentHashMap<>();
        final Map<UUID, Protection> protection = new ConcurrentHashMap<>();
        final Map<UUID, UUID> assemblyParents = new HashMap<>();
        long assemblyTick = Long.MIN_VALUE;
    }
    private static final Map<ServerLevel, World> WORLDS = new ConcurrentHashMap<>();
    private TractorRuntime() {}

    public static void register(IEventBus bus) {
        bus.addListener(TractorRuntime::physicsStep);
        bus.addListener(TractorRuntime::sampleConnectionLoads);
        // Release runtime grabs before Sable disposes the world's physics scene.
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, (LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof ServerLevel level) { clear(level); TractorDisplaySources.clear(level); }
        });
        bus.addListener((net.neoforged.neoforge.event.level.ChunkEvent.Load event) -> {
            if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk chunk)
                TractorDisplaySources.chunkLoaded(level, chunk);
        });
        bus.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) -> {
            for (var level : Set.copyOf(WORLDS.keySet())) clear(level);
            TractorDisplaySources.clearAll();
        });
        bus.addListener((LevelTickEvent.Post event) -> {
            if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % 200 == 0) {
                World world = WORLDS.get(level);
                if (world == null) return;
                world.devices.removeIf(be -> {
                    if (!be.isRemoved() && !be.isChunkUnloaded()) return false;
                    be.release(); return true;
                });
                world.claims.entrySet().removeIf(e -> e.getValue().isRemoved() || e.getValue().isChunkUnloaded());
                world.protection.entrySet().removeIf(e -> level.getGameTime() - e.getValue().checked() > 200);
                if (world.devices.isEmpty() && world.claims.isEmpty()) WORLDS.remove(level, world);
            }
        });
    }

    public static void track(ServerLevel level, PhysicsTractorBlockEntity device) {
        WORLDS.computeIfAbsent(level, ignored -> new World()).devices.add(device);
    }
    public static void untrack(ServerLevel level, PhysicsTractorBlockEntity device) {
        World world = WORLDS.get(level);
        if (world == null) return;
        world.devices.remove(device);
        world.claims.entrySet().removeIf(e -> e.getValue() == device);
        TractorDisplaySources.sourceRemoved(level, device.getBlockPos());
    }
    public static boolean claim(ServerLevel level, ServerSubLevel body, PhysicsTractorBlockEntity device) {
        World world = WORLDS.computeIfAbsent(level, ignored -> new World());
        var owner = world.claims.putIfAbsent(body.getUniqueId(), device);
        return owner == null || owner == device;
    }
    public static void release(ServerLevel level, UUID target, PhysicsTractorBlockEntity device) {
        World world = WORLDS.get(level);
        if (world != null && target != null) world.claims.remove(target, device);
    }

    /** Share one snapshot of reported connections per world tick with all mounted tractors. */
    public static boolean sameAssemblyOnGameTick(ServerLevel level, ServerSubLevel source, ServerSubLevel target) {
        if (source == null) return false;
        if (source == target) return true;
        World world = WORLDS.computeIfAbsent(level, ignored -> new World());
        long now = level.getGameTime();
        if (world.assemblyTick != now) {
            var parents = world.assemblyParents;
            parents.clear();
            var container = SubLevelContainer.getContainer(level);
            if (container != null) for (var body : container.getAllSubLevels()) {
                if (body.isRemoved()) continue;
                for (var actor : body.getPlot().getBlockEntityActors()) {
                    if (actor instanceof BlockEntity blockEntity && blockEntity.isRemoved()) continue;
                    var connections = actor.sable$getConnectionDependencies();
                    if (connections == null) continue;
                    for (var connection : connections) {
                        if (!(connection instanceof ServerSubLevel other) || other == body
                                || other.isRemoved() || other.getLevel() != level) continue;
                        // Bearings report parent-to-child links. Joining components also
                        // detects the reverse direction and children sharing a parent.
                        UUID parent = assemblyRoot(parents, body.getUniqueId());
                        UUID child = assemblyRoot(parents, other.getUniqueId());
                        if (!parent.equals(child)) parents.put(child, parent);
                    }
                }
            }
            world.assemblyTick = now;
        }
        return assemblyRoot(world.assemblyParents, source.getUniqueId())
                .equals(assemblyRoot(world.assemblyParents, target.getUniqueId()));
    }

    private static UUID assemblyRoot(Map<UUID, UUID> parents, UUID id) {
        UUID parent;
        while ((parent = parents.get(id)) != null) {
            UUID grandparent = parents.get(parent);
            if (grandparent == null) return parent;
            parents.put(id, grandparent);
            id = grandparent;
        }
        return id;
    }

    /** Only called on game ticks. Never scans the structure's block volume. */
    public static boolean protectedOnGameTick(ServerLevel level, ServerSubLevel body) {
        World world = WORLDS.computeIfAbsent(level, ignored -> new World());
        Protection cached = world.protection.get(body.getUniqueId());
        long now = level.getGameTime();
        if (cached != null && now - cached.checked() < 20) return cached.blocked();
        boolean blocked = false;
        for (var actor : body.getPlot().getBlockEntityActors()) {
            if (actor instanceof TractionAnchorBlockEntity anchor && !anchor.isRemoved()
                    && anchor.getBlockState().getValue(BlockStateProperties.POWERED)) { blocked = true; break; }
        }
        world.protection.put(body.getUniqueId(), new Protection(blocked, now));
        return blocked;
    }
    public static void invalidateProtection(ServerLevel level, ServerSubLevel body) {
        World world = WORLDS.get(level);
        if (world != null && body != null) world.protection.remove(body.getUniqueId());
    }
    public static boolean allowedInPhysicsStep(ServerLevel level, ServerSubLevel body, PhysicsTractorBlockEntity device) {
        World world = WORLDS.get(level);
        if (world == null || world.claims.get(body.getUniqueId()) != device) return false;
        Protection protection = world.protection.get(body.getUniqueId());
        // A redstone change invalidates the snapshot: fail closed until a game tick verifies it.
        return protection != null && !protection.blocked();
    }
    private static void physicsStep(ForgeSablePrePhysicsTickEvent event) {
        ServerLevel level = event.getPhysicsSystem().getLevel();
        World world = WORLDS.get(level);
        if (world == null) return;
        for (var device : world.devices) device.physicsStep(event.getPhysicsSystem(), event.getTimeStep());
    }
    private static void sampleConnectionLoads(ForgeSablePostPhysicsTickEvent event) {
        World world = WORLDS.get(event.getPhysicsSystem().getLevel());
        if (world == null) return;
        for (var device : world.claims.values()) device.sampleConnectionLoad(event.getTimeStep());
    }
    private static void clear(ServerLevel level) {
        World world = WORLDS.get(level);
        if (world != null) for (var device : world.devices) device.release();
        WORLDS.remove(level);
    }
}
