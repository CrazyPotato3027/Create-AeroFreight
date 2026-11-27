// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.PhysicsTractorBlockEntity;
import cn.blockforge.generated.createareofreight.block.TractorParameters;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.List;
import java.util.function.Supplier;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;

public final class TractorDisplaySources {
    private static final DeferredRegister<DisplaySource> SOURCES = DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, GeneratedMod.MOD_ID);
    private static final Supplier<DisplaySource> MAXIMUM = SOURCES.register("tractor_maximum_force", () -> new ForceSource(false));
    private static final Supplier<DisplaySource> USAGE = SOURCES.register("tractor_force_usage", () -> new ForceSource(true));
    private static final Map<ServerLevel, Map<BlockPos, List<Tracked>>> LINKS = new IdentityHashMap<>();
    private static final class Tracked {
        final WeakReference<DisplayLinkBlockEntity> link;
        String last;
        Tracked(DisplayLinkBlockEntity link, String last) { this.link = new WeakReference<>(link); this.last = last; }
    }
    private TractorDisplaySources() {}
    public static void register(IEventBus bus) {
        SOURCES.register(bus);
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            DisplaySource.BY_BLOCK.add(GeneratedMod.PHYSICS_TRACTOR.get(), MAXIMUM.get());
            DisplaySource.BY_BLOCK.add(GeneratedMod.PHYSICS_TRACTOR.get(), USAGE.get());
            BlockStressValues.IMPACTS.register(GeneratedMod.PHYSICS_TRACTOR.get(), () -> TractorParameters.STRESS_PER_RPM);
        }));
    }
    public static void update(ServerLevel level, PhysicsTractorBlockEntity tractor) {
        var world = LINKS.get(level);
        var links = world == null ? null : world.get(tractor.getBlockPos());
        if (links == null) return;
        for (var tracked : List.copyOf(links)) {
            var link = tracked.link.get();
            if (link == null || link.isRemoved() || !level.hasChunkAt(link.getBlockPos())
                    || !(link.activeSource instanceof ForceSource source)
                    || !link.getSourcePosition().equals(tractor.getBlockPos())) { links.remove(tracked); continue; }
            String next = source.value(tractor);
            if (!next.equals(tracked.last)) { tracked.last = next; link.updateGatheredData(); }
        }
        if (links.isEmpty()) world.remove(tractor.getBlockPos());
    }
    public static void clear(ServerLevel level) { LINKS.remove(level); }
    public static void clearAll() { LINKS.clear(); }
    public static void sourceRemoved(ServerLevel level, BlockPos pos) {
        var world = LINKS.get(level);
        if (world != null) world.remove(pos);
    }
    public static void sourceLoaded(ServerLevel level, BlockPos pos) {
        for (var direction : net.minecraft.core.Direction.values()) {
            BlockPos neighbor = pos.relative(direction);
            if (level.hasChunkAt(neighbor) && level.getBlockEntity(neighbor) instanceof DisplayLinkBlockEntity link
                    && link.activeSource instanceof ForceSource && link.getSourcePosition().equals(pos))
                link.updateGatheredData();
        }
    }
    public static void chunkLoaded(ServerLevel level, net.minecraft.world.level.chunk.LevelChunk chunk) {
        List<BlockPos> positions = chunk.getBlockEntities().values().stream()
                .filter(be -> be instanceof DisplayLinkBlockEntity).map(be -> be.getBlockPos().immutable()).toList();
        if (positions.isEmpty()) return;
        level.getServer().execute(() -> {
            if (level.getServer().getLevel(level.dimension()) != level) return;
            for (BlockPos pos : positions) if (level.hasChunkAt(pos)
                    && level.getBlockEntity(pos) instanceof DisplayLinkBlockEntity link && link.activeSource instanceof ForceSource)
                link.updateGatheredData();
        });
    }
    private static final class ForceSource extends DisplaySource {
        private final boolean usage;
        private ForceSource(boolean usage) { this.usage = usage; }
        private String value(PhysicsTractorBlockEntity tractor) {
            return usage ? Math.round(tractor.usage()) + "%" : Math.round(tractor.ratedForce()) + " pN";
        }
        @Override public boolean shouldPassiveReset() { return false; }
        @Override public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
            if (!(context.getSourceBlockEntity() instanceof PhysicsTractorBlockEntity tractor)) return EMPTY;
            String next = value(tractor);
            if (context.level() instanceof ServerLevel level) {
                var links = LINKS.computeIfAbsent(level, ignored -> new HashMap<>())
                        .computeIfAbsent(context.getSourcePos().immutable(), ignored -> new ArrayList<>());
                links.removeIf(tracked -> tracked.link.get() == null || tracked.link.get().isRemoved());
                var old = links.stream().filter(tracked -> tracked.link.get() == context.blockEntity()).findFirst();
                if (old.isPresent()) old.get().last = next;
                else links.add(new Tracked(context.blockEntity(), next));
            }
            return List.of(Component.literal(next));
        }
        @Override public Component getName() {
            return Component.translatable("display_source.create_aerofreight.tractor_" + (usage ? "force_usage" : "maximum_force"));
        }
    }
}
