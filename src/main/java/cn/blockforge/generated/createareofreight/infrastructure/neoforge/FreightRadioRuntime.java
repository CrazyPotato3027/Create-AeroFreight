// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.FreightRadioBlockEntity;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Server thread only. The index holds active transmitters in loaded world chunks. */
public final class FreightRadioRuntime {
    private static final int BUCKET_SIZE = 128;
    private static final int PROBE_TIMEOUT = 60;
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final Map<ServerLevel, Map<Long, BroadcastBucket>> TRANSMITTERS = new IdentityHashMap<>();
    private static final Comparator<Candidate> NEAREST = Comparator.comparingDouble(Candidate::distance)
            .thenComparingLong(candidate -> candidate.pos().asLong());
    private static final DeferredRegister<DisplaySource> SOURCES =
            DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, GeneratedMod.MOD_ID);
    private static final Supplier<DisplaySource> RADIO_MESSAGE = SOURCES.register("freight_radio_message", RadioMessageSource::new);
    private static long sequence;
    private static long bucketRevision;

    private FreightRadioRuntime() {}

    public static void register(IEventBus modBus, IEventBus gameBus) {
        SOURCES.register(modBus);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() ->
                DisplaySource.BY_BLOCK.add(GeneratedMod.FREIGHT_RECEIVER.get(), RADIO_MESSAGE.get())));
        gameBus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof ServerLevel server) TRANSMITTERS.remove(server);
        });
    }

    public static void setBroadcasting(ServerLevel level, FreightRadioBlockEntity radio, boolean active) {
        BlockPos pos = radio.getBlockPos();
        long key = ChunkPos.asLong(bucket(pos.getX()), bucket(pos.getZ()));
        if (active) {
            var bucket = TRANSMITTERS.computeIfAbsent(level, ignored -> new HashMap<>())
                    .computeIfAbsent(key, ignored -> new BroadcastBucket());
            if (bucket.stations.put(pos, radio) != radio) bucket.revision = ++bucketRevision;
            return;
        }
        var index = TRANSMITTERS.get(level);
        if (index == null) return;
        var bucket = index.get(key);
        if (bucket == null || !bucket.stations.remove(pos, radio)) return;
        if (bucket.stations.isEmpty()) index.remove(key);
        else bucket.revision = ++bucketRevision;
        if (index.isEmpty()) TRANSMITTERS.remove(level);
    }

    public static void poll(ServerLevel level, FreightRadioBlockEntity receiver) {
        var owner = receiver.owner();
        ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        if (player == null || player.level() != level) {
            receiver.completeReception("");
            return;
        }
        boolean fixed = Sable.HELPER.getContaining(receiver) == null;
        List<BlockPos> candidates;
        if (fixed) {
            candidates = receiver.fixedCandidatePositions(level).stream().filter(pos -> sentTo(player, pos)).toList();
        } else {
            receiver.clearFixedCandidates();
            Vec3 center = receiver.worldCenter();
            int radius = receiver.range() * 16;
            candidates = collectCandidates(TRANSMITTERS.get(level), BucketRange.around(center, radius),
                    center, radius, pos -> sentTo(player, pos));
        }
        if (candidates.isEmpty()) {
            receiver.completeReception("");
            return;
        }
        long request = ++sequence;
        receiver.setPending(new Probe(request, level.getGameTime() + PROBE_TIMEOUT, candidates, fixed));
        PacketDistributor.sendToPlayer(player, new FreightRadioNetwork.Snapshot(receiver.getBlockPos(), request, candidates));
    }

    /** Only the loaded receiver holds this snapshot. Visibility is filtered separately on every poll. */
    public static FixedCandidates fixedCandidates(ServerLevel level, BlockPos origin, int radius,
                                                   @Nullable FixedCandidates previous) {
        var index = TRANSMITTERS.get(level);
        if (previous != null && previous.origin.equals(origin) && previous.radius == radius
                && previous.bounds.matches(index, previous.revisions)) return previous;

        Vec3 center = Vec3.atCenterOf(origin);
        var bounds = BucketRange.around(center, radius);
        return new FixedCandidates(origin, radius, bounds, bounds.revisions(index),
                collectCandidates(index, bounds, center, radius, pos -> true));
    }

    private static List<BlockPos> collectCandidates(@Nullable Map<Long, BroadcastBucket> index, BucketRange bounds,
                                                     Vec3 center, int radius, Predicate<BlockPos> visible) {
        if (index == null) return List.of();
        Map<Long, Candidate> byChunk = new HashMap<>();
        int radiusSquared = radius * radius;
        for (int i = 0; i < bounds.size(); i++) {
            var bucket = index.get(bounds.keyAt(i));
            if (bucket == null) continue;
            for (var entry : bucket.stations.entrySet()) {
                BlockPos pos = entry.getKey();
                double distance = horizontalDistance(center, pos);
                if (distance > radiusSquared || entry.getValue().isRemoved() || !visible.test(pos)) continue;
                byChunk.merge(ChunkPos.asLong(pos), new Candidate(pos, distance),
                        (previous, next) -> NEAREST.compare(previous, next) <= 0 ? previous : next);
            }
        }
        return byChunk.values().stream().sorted(NEAREST).map(Candidate::pos).toList();
    }

    public static void reply(ServerPlayer player, FreightRadioNetwork.Selection selection) {
        ServerLevel level = player.serverLevel();
        if (!(loadedEntity(level, selection.receiver()) instanceof FreightRadioBlockEntity receiver)
                || receiver.isTransmitter() || !player.getUUID().equals(receiver.owner())) return;
        Probe probe = receiver.pending();
        if (probe == null || probe.request() != selection.request() || level.getGameTime() >= probe.expiresAt()) return;
        if (probe.fixed() != (Sable.HELPER.getContaining(receiver) == null)) {
            receiver.clearFixedCandidates();
            receiver.setPending(null);
            return;
        }
        BlockPos source = selection.source().orElse(null);
        if (source != null && !probe.candidates().contains(source)) return;
        receiver.setPending(null);
        int radius = receiver.range() * 16;
        if (source == null || !sentTo(player, source)
                || horizontalDistance(receiver.worldCenter(), source) > radius * radius
                || !(loadedEntity(level, source) instanceof FreightRadioBlockEntity transmitter)) {
            receiver.completeReception("");
            return;
        }
        receiver.completeReception(transmitter.broadcastMessage());
    }

    private static boolean sentTo(ServerPlayer player, BlockPos pos) {
        int x = pos.getX() >> 4;
        int z = pos.getZ() >> 4;
        return player.getChunkTrackingView().contains(x, z)
                && !player.connection.chunkSender.isPending(ChunkPos.asLong(x, z));
    }

    public static @Nullable BlockEntity loadedEntity(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
    }

    public static boolean hasRedstone(ServerLevel level, BlockPos pos) {
        return redstonePower(level, pos, true) > 0;
    }

    public static int redstonePower(ServerLevel level, BlockPos pos) {
        return redstonePower(level, pos, false);
    }

    private static int redstonePower(ServerLevel level, BlockPos pos, boolean presenceOnly) {
        int strength = 0;
        for (Direction direction : DIRECTIONS) {
            BlockPos neighbor = pos.relative(direction);
            LevelChunk chunk = level.getChunkSource().getChunkNow(neighbor.getX() >> 4, neighbor.getZ() >> 4);
            if (chunk == null) continue;
            var state = chunk.getBlockState(neighbor);
            strength = Math.max(strength, state.getSignal(level, neighbor, direction));
            if (strength == 15 || presenceOnly && strength > 0) return strength;
            if (!state.shouldCheckWeakPower(level, neighbor, direction)) continue;
            for (Direction input : DIRECTIONS) {
                BlockPos source = neighbor.relative(input);
                if (source.equals(pos)) continue;
                LevelChunk sourceChunk = level.getChunkSource().getChunkNow(source.getX() >> 4, source.getZ() >> 4);
                if (sourceChunk == null) continue;
                strength = Math.max(strength, sourceChunk.getBlockState(source).getDirectSignal(level, source, input));
                if (strength == 15 || presenceOnly && strength > 0) return strength;
            }
        }
        return strength;
    }

    public static void updateDisplayLinks(ServerLevel level, BlockPos pos) {
        for (Direction side : DIRECTIONS) {
            if (loadedEntity(level, pos.relative(side)) instanceof DisplayLinkBlockEntity link
                    && link.activeSource instanceof RadioMessageSource && link.getSourcePosition().equals(pos)) {
                link.updateGatheredData();
            }
        }
    }

    private static int bucket(double coordinate) { return (int) Math.floor(coordinate / BUCKET_SIZE); }

    private static double horizontalDistance(Vec3 center, BlockPos source) {
        double x = center.x - (source.getX() + 0.5);
        double z = center.z - (source.getZ() + 0.5);
        return x * x + z * z;
    }

    public record Probe(long request, long expiresAt, List<BlockPos> candidates, boolean fixed) {}
    private record Candidate(BlockPos pos, double distance) {}

    private static final class BroadcastBucket {
        final Map<BlockPos, FreightRadioBlockEntity> stations = new HashMap<>();
        long revision;
    }

    public static final class FixedCandidates {
        private final BlockPos origin;
        private final int radius;
        private final BucketRange bounds;
        private final long[] revisions;
        private final List<BlockPos> positions;

        private FixedCandidates(BlockPos origin, int radius, BucketRange bounds, long[] revisions,
                                List<BlockPos> positions) {
            this.origin = origin;
            this.radius = radius;
            this.bounds = bounds;
            this.revisions = revisions;
            this.positions = positions;
        }

        public List<BlockPos> positions() { return positions; }
    }

    private record BucketRange(int x, int z, int width, int depth) {
        static BucketRange around(Vec3 center, int radius) {
            int x = bucket(center.x - radius);
            int z = bucket(center.z - radius);
            return new BucketRange(x, z, bucket(center.x + radius) - x + 1, bucket(center.z + radius) - z + 1);
        }

        int size() { return width * depth; }

        long keyAt(int i) { return ChunkPos.asLong(x + i % width, z + i / width); }

        long revisionAt(@Nullable Map<Long, BroadcastBucket> index, int i) {
            var bucket = index == null ? null : index.get(keyAt(i));
            // Empty buckets need no entry, and any recreated bucket gets a fresh revision.
            return bucket == null ? 0 : bucket.revision;
        }

        long[] revisions(@Nullable Map<Long, BroadcastBucket> index) {
            long[] result = new long[size()];
            for (int i = 0; i < result.length; i++) result[i] = revisionAt(index, i);
            return result;
        }

        boolean matches(@Nullable Map<Long, BroadcastBucket> index, long[] expected) {
            for (int i = 0; i < expected.length; i++) {
                if (expected[i] != revisionAt(index, i)) return false;
            }
            return true;
        }
    }

    private static final class RadioMessageSource extends MultilineDisplaySource {
        @Override
        protected String readText(DisplayLinkContext context) {
            return context.getSourceBlockEntity() instanceof FreightRadioBlockEntity radio && !radio.isTransmitter()
                    ? radio.received() : "";
        }

        @Override public boolean shouldPassiveReset() { return false; }

        @Override
        public Component getName() {
            return Component.translatable("display_source.create_aerofreight.freight_radio_message");
        }
    }
}
