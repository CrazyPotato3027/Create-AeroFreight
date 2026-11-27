// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.minecraft;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.FreightGameplayConfig;
import cn.blockforge.generated.createareofreight.StationWorldData.StationState;
import cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration;
import cn.blockforge.generated.createareofreight.api.station.StationStructureSet;
import cn.blockforge.generated.createareofreight.application.station.AnnularRegionTraversal;
import cn.blockforge.generated.createareofreight.application.station.SourceDiscoveryQueue;
import cn.blockforge.generated.createareofreight.application.station.StationSiteCache;
import cn.blockforge.generated.createareofreight.mixin.worldgen.SinglePoolElementAccessor;
import cn.blockforge.generated.createareofreight.mixin.worldgen.StructureTemplateAccessor;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.minecraft.world.level.levelgen.structure.pools.ListPoolElement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;

/** Resolves opt-in vanilla structure plans without opening chunks or placing their pieces. */
public final class ExternalStationStructures {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new Gson();
    private static final String DIRECTORY = "create_aerofreight/station_structure_sets";
    private static final int MAX_CORE_OFFSET = 512;
    private static final Map<ResourceLocation, StationStructureSet> CODE_BINDINGS = new ConcurrentHashMap<>();
    private static final Map<ResourceManager, Map<ResourceLocation, StationStructureSet>> DATA_BINDINGS = new WeakHashMap<>();
    private static final Map<ServerLevel, WorldPlan> WORLDS = new WeakHashMap<>();
    private static final AtomicLong REVISIONS = new AtomicLong();

    private ExternalStationStructures() {}

    public static void register(StationStructureSet binding) {
        StationStructureSet previous = CODE_BINDINGS.putIfAbsent(binding.id(), binding);
        if (previous != null && !previous.equals(binding)) {
            throw new IllegalArgumentException("Duplicate station structure set binding: " + binding.id());
        }
    }

    public static void addReloadListener(AddReloadListenerEvent event) {
        event.addListener(new SimpleJsonResourceReloadListener(GSON, DIRECTORY) {
            @Override
            protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
                Map<ResourceLocation, StationStructureSet> bindings = parseBindings(files);
                synchronized (DATA_BINDINGS) { DATA_BINDINGS.put(resources, bindings); }
            }
        });
    }

    private static Map<ResourceLocation, StationStructureSet> dataBindings(ResourceManager resources) {
        synchronized (DATA_BINDINGS) {
            // New singleplayer worlds can reuse the prepared server data with a different resource manager.
            return DATA_BINDINGS.computeIfAbsent(resources, manager -> {
                Map<ResourceLocation, JsonElement> files = new HashMap<>();
                SimpleJsonResourceReloadListener.scanDirectory(manager, DIRECTORY, GSON, files);
                return parseBindings(files);
            });
        }
    }

    private static Map<ResourceLocation, StationStructureSet> parseBindings(Map<ResourceLocation, JsonElement> files) {
        Map<ResourceLocation, StationStructureSet> bindings = new HashMap<>();
        files.forEach((id, json) -> {
            try {
                JsonObject record = json.getAsJsonObject();
                bindings.put(id, new StationStructureSet(id, ResourceLocation.parse(record.get("structure_set").getAsString()),
                        ids(record, "structures"), ids(record, "dimensions")));
            } catch (RuntimeException failure) {
                LOGGER.warn("Ignoring invalid AeroFreight station structure binding {}: {}", id, failure.toString());
            }
        });
        return Map.copyOf(bindings);
    }

    private static Set<ResourceLocation> ids(JsonObject object, String field) {
        Set<ResourceLocation> result = new HashSet<>();
        object.getAsJsonArray(field).forEach(id -> result.add(ResourceLocation.parse(id.getAsString())));
        return result;
    }

    public static synchronized WorldPlan world(ServerLevel level) {
        ResourceManager resources = level.getServer().getResourceManager();
        WorldPlan cached = WORLDS.get(level);
        if (cached != null && cached.resources == resources) return cached;

        Map<ResourceLocation, StationStructureSet> combined = new HashMap<>(CODE_BINDINGS);
        combined.putAll(dataBindings(resources));
        var sets = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        Set<StructureSet> possible = new HashSet<>();
        level.getChunkSource().getGeneratorState().possibleStructureSets().forEach(entry -> possible.add(entry.value()));
        List<Binding> active = new ArrayList<>();
        combined.values().stream().sorted(java.util.Comparator.comparing(binding -> binding.id().toString())).forEach(binding -> {
            if (!binding.dimensions().contains(level.dimension().location())) return;
            var set = sets.get(binding.structureSet());
            if (set == null || !set.structures().stream().map(StructureSet.StructureSelectionEntry::structure)
                    .map(ExternalStationStructures::structureId).collect(java.util.stream.Collectors.toSet())
                    .containsAll(binding.structures())) {
                LOGGER.warn("Ignoring AeroFreight station binding {}: missing structure set or members in {}",
                        binding.id(), binding.structureSet());
                return;
            }
            var type = set.placement().type();
            if (type != StructurePlacementType.RANDOM_SPREAD && type != StructurePlacementType.CONCENTRIC_RINGS) {
                LOGGER.info("AeroFreight station binding {} uses a custom placement; recognition occurs after generation", binding.id());
            }
            active.add(new Binding(binding, set, possible.contains(set)));
        });
        WorldPlan plan = new WorldPlan(resources, List.copyOf(active));
        WORLDS.put(level, plan);
        return plan;
    }

    public static synchronized void unload(ServerLevel level) { WORLDS.remove(level); }

    private static ResourceLocation structureId(Holder<Structure> holder) {
        return holder.unwrapKey().map(key -> key.location()).orElse(null);
    }

    private record Binding(StationStructureSet declared, StructureSet set, boolean available) {}
    private record CandidateKey(ResourceLocation set, ChunkPos chunk) {}
    private record CandidateResult(ResourceLocation id, BlockPos core) {}
    private record TemplateCore(BlockPos position, boolean ambiguous) {}
    public record Prediction(ResourceLocation bindingId, ResourceLocation structureId, BlockPos core) {}
    public record Revalidation(Prediction prediction, ChunkPos start, WorldPlan plan) {}
    public record LoadedStructureMatch(List<net.minecraft.world.level.levelgen.structure.BoundingBox> pieces,
                                       boolean waiting) {}

    public static final class Candidate {
        private final WorldPlan plan;
        private final Binding binding;
        private final ChunkPos chunk;

        private Candidate(WorldPlan plan, Binding binding, ChunkPos chunk) {
            this.plan = plan;
            this.binding = binding;
            this.chunk = chunk;
        }

        public ChunkPos chunk() { return chunk; }
        public WorldPlan plan() { return plan; }

        public Prediction resolve(ServerLevel level) {
            var key = new CandidateKey(binding.declared().structureSet(), chunk);
            CandidateResult selected = plan.cores.resolve(key, () -> select(level, plan, binding.set(), chunk));
            if (selected == null || !binding.declared().structures().contains(selected.id())) return null;
            return new Prediction(binding.declared().id(), selected.id(), selected.core());
        }
    }

    public static final class WorldPlan {
        private final long revision = REVISIONS.incrementAndGet();
        private final ResourceManager resources;
        private final List<Binding> bindings;
        private final Set<Structure> declaredStructures;
        private final StationSiteCache<CandidateKey, CandidateResult> cores = new StationSiteCache<>(4096);
        private final StationSiteCache<StructureTemplate, TemplateCore> offsets = new StationSiteCache<>(1024);
        private final Map<ConcentricRingsStructurePlacement, CompletableFuture<List<ChunkPos>>> rings = new HashMap<>();

        private WorldPlan(ResourceManager resources, List<Binding> bindings) {
            this.resources = resources;
            this.bindings = bindings;
            Set<Structure> structures = new HashSet<>();
            for (Binding binding : bindings) {
                for (var entry : binding.set().structures()) {
                    if (binding.declared().structures().contains(structureId(entry.structure()))) structures.add(entry.structure().value());
                }
            }
            declaredStructures = Set.copyOf(structures);
        }

        public boolean isEmpty() { return bindings.isEmpty(); }
        public long revision() { return revision; }

        private StationState revalidateUnplaced(ServerLevel level, Revalidation check, CompoundTag storedStartChunk) {
            Prediction expected = check.prediction();
            Binding binding = bindings.stream().filter(entry -> entry.declared().id().equals(expected.bindingId()))
                    .findFirst().orElse(null);
            if (binding == null || !binding.available() || !binding.declared().structures().contains(expected.structureId())
                    || !level.getServer().getWorldData().worldGenOptions().generateStructures()) {
                return StationState.INVALID_EXISTING_CHUNK;
            }
            if (storedStartChunk != null && atLeast(storedStartChunk, ChunkStatus.STRUCTURE_STARTS)) {
                String id = expected.structureId().toString();
                CompoundTag savedStart = storedStartChunk.getCompound("structures").getCompound("starts").getCompound(id);
                if (!savedStart.getString("id").equals(id)) return StationState.INVALID_EXISTING_CHUNK;
                StructureStart start = StructureStart.loadStaticStart(
                        StructurePieceSerializationContext.fromLevel(level), savedStart, level.getSeed());
                if (start == null) return null;
                return start.isValid() && expected.core().equals(findCore(level, start))
                        ? StationState.PENDING_GENERATION : StationState.INVALID_EXISTING_CHUNK;
            }
            return expected.equals(new Candidate(this, binding, check.start()).resolve(level))
                    ? StationState.PENDING_GENERATION : StationState.INVALID_EXISTING_CHUNK;
        }

        public boolean matchesLoadedStructure(ServerLevel level, LevelChunk chunk, BlockPos core) {
            return !loadedStructureAt(level, chunk, core).pieces().isEmpty();
        }

        public LoadedStructureMatch loadedStructureAt(ServerLevel level, LevelChunk chunk, BlockPos core) {
            boolean waiting = false;
            for (var entry : chunk.getAllReferences().entrySet()) {
                if (!declaredStructures.contains(entry.getKey())) continue;
                for (long reference : entry.getValue()) {
                    ChunkPos startPos = new ChunkPos(reference);
                    var startChunk = level.getChunkSource().getChunkNow(startPos.x, startPos.z);
                    if (startChunk == null) {
                        waiting = true;
                        continue;
                    }
                    StructureStart start = startChunk.getStartForStructure(entry.getKey());
                    if (start != null && start.isValid() && start.getPieces().stream()
                            .anyMatch(piece -> piece.getBoundingBox().isInside(core)))
                        return new LoadedStructureMatch(start.getPieces().stream()
                                .map(net.minecraft.world.level.levelgen.structure.StructurePiece::getBoundingBox).toList(), false);
                }
            }
            return new LoadedStructureMatch(List.of(), waiting);
        }

        public List<SourceDiscoveryQueue.Cursor<Candidate>> cursors(ServerLevel level, BlockPos origin,
                                                                    int minimum, int maximum, Executor executor) {
            if (bindings.isEmpty() || !level.getServer().getWorldData().worldGenOptions().generateStructures()) return List.of();
            List<SourceDiscoveryQueue.Cursor<Candidate>> result = new ArrayList<>();
            long seed = level.getSeed();
            for (Binding binding : bindings) {
                if (!binding.available()) continue;
                var placementType = binding.set().placement().type();
                if (placementType == StructurePlacementType.RANDOM_SPREAD
                        && binding.set().placement() instanceof RandomSpreadStructurePlacement placement) {
                    var cursor = new AnnularRegionTraversal.Cursor(origin.getX(), origin.getZ(), placement.spacing(),
                            -MAX_CORE_OFFSET, MAX_CORE_OFFSET + 15, -MAX_CORE_OFFSET, MAX_CORE_OFFSET + 15,
                            minimum, maximum, seed ^ origin.asLong() ^ binding.declared().id().hashCode());
                    result.add(new SourceDiscoveryQueue.Cursor<>() {
                        public boolean hasNext() { return cursor.hasNext(); }
                        public Candidate advance() {
                            var region = cursor.advance();
                            if (region == null) return null;
                            var chunk = placement.getPotentialStructureChunk(seed,
                                    region.x() * placement.spacing(), region.z() * placement.spacing());
                            return nearRange(origin, minimum, maximum, chunk) ? new Candidate(WorldPlan.this, binding, chunk) : null;
                        }
                    });
                } else if (placementType == StructurePlacementType.CONCENTRIC_RINGS
                        && binding.set().placement() instanceof ConcentricRingsStructurePlacement placement) {
                    var state = level.getChunkSource().getGeneratorState();
                    var future = rings.computeIfAbsent(placement, ignored -> CompletableFuture.supplyAsync(() -> {
                        var found = state.getRingPositionsFor(placement);
                        return found == null ? List.<ChunkPos>of() : List.copyOf(found);
                    }, executor));
                    result.add(new SourceDiscoveryQueue.Cursor<>() {
                        private int index;
                        public boolean hasNext() { return !future.isDone() || index < positions().size(); }
                        private List<ChunkPos> positions() {
                            return future.isCompletedExceptionally() ? List.of() : future.getNow(List.of());
                        }
                        public Candidate advance() {
                            var positions = positions();
                            if (index >= positions.size()) return null;
                            var chunk = positions.get(index++);
                            return nearRange(origin, minimum, maximum, chunk) ? new Candidate(WorldPlan.this, binding, chunk) : null;
                        }
                    });
                }
            }
            return result;
        }

        private BlockPos findCore(ServerLevel level, StructureStart start) {
            if (!(start.getStructure() instanceof JigsawStructure)) return null;
            BlockPos core = null;
            StructurePiece owner = null;
            for (StructurePiece piece : start.getPieces()) {
                if (!(piece instanceof PoolElementStructurePiece pool) || pool.getElement() instanceof ListPoolElement) return null;
                if (!(pool.getElement() instanceof SinglePoolElement single)) continue;
                var access = (SinglePoolElementAccessor) single;
                StructureTemplate template = access.aeroFreightTemplate().map(
                        id -> level.getStructureManager().get(id).orElse(null), value -> value);
                if (template == null) return null;
                var offset = offsets.resolve(template, () -> templateCore(template));
                if (offset.ambiguous()) return null;
                if (offset.position() == null) continue;
                if (core != null || single.getProjection() != StructureTemplatePool.Projection.RIGID
                        || !access.aeroFreightProcessors().value().list().isEmpty()) return null;
                core = StructureTemplate.transform(offset.position(), Mirror.NONE, pool.getRotation(), BlockPos.ZERO)
                        .offset(pool.getPosition());
                owner = piece;
            }
            if (core == null) return null;
            for (StructurePiece piece : start.getPieces()) {
                if (piece != owner && piece.getBoundingBox().isInside(core)) return null;
            }
            return core;
        }
    }

    private static boolean nearRange(BlockPos origin, int minimum, int maximum, ChunkPos chunk) {
        long dx = (long) chunk.getMinBlockX() - origin.getX();
        long dz = (long) chunk.getMinBlockZ() - origin.getZ();
        long margin = 2L * MAX_CORE_OFFSET;
        long inner = Math.max(0, minimum - margin);
        long outer = maximum + margin;
        long distance = dx * dx + dz * dz;
        return distance >= inner * inner && distance <= outer * outer;
    }

    private static boolean withinCoreOffset(ChunkPos chunk, BlockPos core) {
        return Math.abs((long) chunk.getMinBlockX() - core.getX()) <= MAX_CORE_OFFSET
                && Math.abs((long) chunk.getMinBlockZ() - core.getZ()) <= MAX_CORE_OFFSET;
    }

    private static CandidateResult select(ServerLevel level, WorldPlan plan, StructureSet set, ChunkPos chunk) {
        var source = level.getChunkSource();
        if (!set.placement().isStructureChunk(source.getGeneratorState(), chunk.x, chunk.z)) return null;
        var generator = source.getGenerator();
        var random = new WorldgenRandom(new LegacyRandomSource(0));
        random.setLargeFeatureSeed(level.getSeed(), chunk.x, chunk.z);
        var entries = new ArrayList<>(set.structures());
        int weight = entries.stream().mapToInt(StructureSet.StructureSelectionEntry::weight).sum();
        var height = LevelHeightAccessor.create(level.getMinBuildHeight(), level.getHeight());
        while (!entries.isEmpty()) {
            int ticket = random.nextInt(weight);
            int index = 0;
            while ((ticket -= entries.get(index).weight()) >= 0) index++;
            var entry = entries.remove(index);
            Structure structure = entry.structure().value();
            weight -= entry.weight();
            if (FreightGameplayConfig.blocksNaturalStationGeneration(structure)) continue;
            if (!BuiltInRegistries.STRUCTURE_TYPE.getKey(structure.type()).getNamespace().equals("minecraft")) return null;
            var start = structure.generate(level.registryAccess(), generator, generator.getBiomeSource(), source.randomState(),
                    level.getStructureManager(), level.getSeed(), chunk, 0, height, structure.biomes()::contains);
            if (start.isValid()) {
                if (!plan.declaredStructures.contains(structure)) return null;
                BlockPos core = plan.findCore(level, start);
                return core == null || !withinCoreOffset(chunk, core) ? null : new CandidateResult(structureId(entry.structure()), core);
            }
        }
        return null;
    }

    private static TemplateCore templateCore(StructureTemplate template) {
        BlockPos core = null;
        boolean missing = false;
        for (var palette : ((StructureTemplateAccessor) template).aeroFreightPalettes()) {
            var blocks = palette.blocks().stream().filter(block -> block.state().is(GeneratedMod.DISPATCH_STATION.get())).toList();
            if (blocks.isEmpty()) {
                missing = true;
                continue;
            }
            if (blocks.size() != 1 || core != null && !core.equals(blocks.getFirst().pos())) return new TemplateCore(null, true);
            core = blocks.getFirst().pos();
        }
        return new TemplateCore(core, missing && core != null);
    }

    public static CompletableFuture<StationState> inspectStored(ServerLevel level, ChunkPos start, Prediction prediction) {
        var storage = level.getChunkSource().chunkMap;
        return storage.read(start).thenCompose(stored -> {
            if (stored.isPresent() && atLeast(stored.get(), ChunkStatus.STRUCTURE_STARTS)) {
                String id = prediction.structureId().toString();
                var structure = stored.get().getCompound("structures").getCompound("starts").getCompound(id);
                if (!structure.getString("id").equals(id)) {
                    return CompletableFuture.completedFuture(StationState.INVALID_EXISTING_CHUNK);
                }
            }
            ChunkPos coreChunk = new ChunkPos(prediction.core());
            var coreData = coreChunk.equals(start) ? CompletableFuture.completedFuture(stored) : storage.read(coreChunk);
            return coreData.thenApply(coreStored -> {
                if (coreStored.isEmpty() || !atLeast(coreStored.get(), ChunkStatus.FEATURES)) return StationState.PENDING_GENERATION;
                return hasStoredCore(coreStored.get(), prediction.core()) ? StationState.CONFIRMED : StationState.INVALID_EXISTING_CHUNK;
            });
        });
    }

    /** Existing cores take precedence over changed declarations. Consult the saved start for partially generated terrain. */
    public static CompletableFuture<StationState> revalidate(ServerLevel level, Revalidation check, Executor executor) {
        var storage = level.getChunkSource().chunkMap;
        BlockPos core = check.prediction().core();
        ChunkPos coreChunk = new ChunkPos(core);
        return storage.read(coreChunk).thenCompose(storedCore -> {
            if (storedCore.isPresent() && atLeast(storedCore.get(), ChunkStatus.FEATURES)) {
                return CompletableFuture.completedFuture(hasStoredCore(storedCore.get(), core)
                        ? StationState.CONFIRMED : StationState.INVALID_EXISTING_CHUNK);
            }
            var storedStart = coreChunk.equals(check.start()) ? CompletableFuture.completedFuture(storedCore)
                    : storage.read(check.start());
            return storedStart.thenApplyAsync(saved -> check.plan().revalidateUnplaced(level, check, saved.orElse(null)), executor);
        });
    }

    private static boolean atLeast(CompoundTag tag, ChunkStatus expected) {
        var status = ChunkStatus.byName(tag.getString("Status"));
        return status != null && status.isOrAfter(expected);
    }

    private static boolean hasStoredCore(CompoundTag chunk, BlockPos pos) {
        var sections = chunk.getList("sections", Tag.TAG_COMPOUND);
        for (int i = 0; i < sections.size(); i++) {
            var section = sections.getCompound(i);
            if (section.getByte("Y") != pos.getY() >> 4) continue;
            var states = section.getCompound("block_states");
            var palette = states.getList("palette", Tag.TAG_COMPOUND);
            if (palette.isEmpty()) return false;
            int index = 0;
            if (palette.size() > 1) {
                int bits = Math.max(4, Mth.ceillog2(palette.size()));
                int local = (pos.getY() & 15) << 8 | (pos.getZ() & 15) << 4 | pos.getX() & 15;
                index = new SimpleBitStorage(bits, 4096, states.getLongArray("data")).get(local);
            }
            return "create_aerofreight:dispatch_station".equals(
                    NamespaceMigration.canonicalId(palette.getCompound(index).getString("Name")));
        }
        return false;
    }
}
