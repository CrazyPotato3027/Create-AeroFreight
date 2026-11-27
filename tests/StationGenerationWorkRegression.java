// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.application.station.*;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.WildStationTemplateService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.IntBinaryOperator;

/** Exercises the production queues, budgets, resumable scans and shared terrain cache without a live save. */
public final class StationGenerationWorkRegression {
    public static void main(String[] args) throws Exception {
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        net.minecraft.SharedConstants.tryDetectVersion(); net.minecraft.server.Bootstrap.bootStrap();
        budget(); queue(); cache(); templateEnvelope(); platformBorders(); sparseFairness(); platformCoverage(); sharedPositionBudget(); terrain(); terrainPruning();
        contracts(Path.of(args[0]));
        System.out.println("Station generation work passed: shared tick limits, concurrent deduplication, missing chunks, border recovery, 65x65 coverage, terrain equivalence and cache isolation.");
        net.minecraft.Util.shutdownExecutors();
    }
    static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
    static StationWorkBudget generous(int positions) {
        return new StationWorkBudget(() -> 0L, 1L, 2, positions, 128);
    }
    static void budget() {
        AtomicLong clock = new AtomicLong(0);
        var b = new StationWorkBudget(clock::get, 2_000_000L, 2, 512, 128);
        require(b.tryRegistration() && b.tryRegistration() && !b.tryRegistration(), "global registration cap");
        for (int i = 0; i < 512; i++) require(b.tryPosition(), "position budget lost early");
        require(!b.tryPosition(), "position limit exceeded");
        clock.set(2_000_000L);
        require(!b.hasTime() && !b.tryTask(), "deadline must stop dispatch");
    }
    static void queue() throws Exception {
        var q = new CoalescingStationQueue<Integer, Integer>();
        try (var workers = Executors.newFixedThreadPool(4)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < 4; t++) futures.add(workers.submit(() -> {
                for (int i = 0; i < 1000; i++) q.add(i, i);
            }));
            for (var f : futures) f.get(10, TimeUnit.SECONDS);
            require(q.size() == 1000, "concurrent duplicate notices were not merged");
            Set<Integer> seen = new HashSet<>(); Integer value;
            while ((value = q.poll()) != null) require(seen.add(value), "duplicate queue entry");
            require(seen.size() == 1000 && q.isEmpty(), "queue lost work");
            CountDownLatch start = new CountDownLatch(1);
            futures.clear();
            for (int t = 0; t < 4; t++) {
                final int producer = t;
                futures.add(workers.submit(() -> {
                    try { start.await(); } catch (InterruptedException e) { throw new RuntimeException(e); }
                    for (int i = 0; i < 1000; i++) q.add(producer * 1000 + i, producer * 1000 + i);
                }));
            }
            start.countDown(); seen.clear();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (seen.size() < 4000 && System.nanoTime() < deadline) {
                value = q.poll();
                if (value != null) require(seen.add(value), "duplicate during simultaneous drain");
                else Thread.yield();
            }
            for (var f : futures) f.get(10, TimeUnit.SECONDS);
            require(seen.size() == 4000 && q.isEmpty(), "producer/drain race lost notices");
        }
    }
    static void cache() throws Exception {
        var cache = new StationSiteCache<String, Integer>(2);
        AtomicInteger calls = new AtomicInteger();
        require(cache.resolve("valid", () -> { calls.incrementAndGet(); return 73; }) == 73, "cache valid value");
        require(cache.resolve("valid", () -> { throw new AssertionError("valid recomputed"); }) == 73, "valid cache hit");
        require(cache.resolve("invalid", () -> { calls.incrementAndGet(); return null; }) == null, "negative result");
        require(cache.resolve("invalid", () -> { throw new AssertionError("negative recomputed"); }) == null, "negative hit");
        require(calls.get() == 2, "unexpected terrain recalculation");
        try { cache.resolve("failure", () -> { throw new IllegalStateException("temporary"); }); throw new AssertionError(); }
        catch (IllegalStateException expected) {}
        require(cache.resolve("failure", () -> 9) == 9, "temporary failure poisoned cache");
        for (int i = 0; i < 100; i++) { final int value = i; cache.resolve("key" + i, () -> value); }
        require(cache.size() == 2, "cache exceeded capacity");
        var concurrent = new StationSiteCache<String, Integer>(8);
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        try (var workers = Executors.newFixedThreadPool(3)) {
            Future<Integer> owner = workers.submit(() -> concurrent.resolve("site", () -> {
                entered.countDown();
                try { if (!release.await(10, TimeUnit.SECONDS)) throw new AssertionError("release timeout"); }
                catch (InterruptedException e) { throw new RuntimeException(e); }
                return 51;
            }));
            require(entered.await(10, TimeUnit.SECONDS), "owner never entered");
            try {
                require(concurrent.resolve("other", () -> 2) == 2, "calculation holds global cache lock");
                Future<Integer> noWait = workers.submit(() -> concurrent.resolve("site", () -> 51, false));
                require(noWait.get(2, TimeUnit.SECONDS) == 51, "main-compatible lookup waited for terrain worker");
                Future<Integer> follower = workers.submit(() -> concurrent.resolve("site", () -> { throw new AssertionError("duplicate worker"); }));
                release.countDown();
                require(owner.get(10, TimeUnit.SECONDS) == 51 && follower.get(10, TimeUnit.SECONDS) == 51, "shared result changed");
            } finally { release.countDown(); }
        }
        require(new StationSiteCache<String, Integer>(2).resolve("site", () -> 7) == 7, "world/reload caches leaked results");
    }
    static BlockState platform() {
        return Blocks.IRON_BARS.defaultBlockState().setValue(BlockStateProperties.NORTH, true)
                .setValue(BlockStateProperties.SOUTH, true).setValue(BlockStateProperties.EAST, true)
                .setValue(BlockStateProperties.WEST, true);
    }
    static void templateEnvelope() {
        var area = StationPlatformRefresh.Area.template(15, 0, -2, -1, 4, 15);
        require(area.equals(new StationPlatformRefresh.Area(12, -2, 20, 16)), "template must include neighbouring platform edges");
        require(area.chunkHalo(0, 0).equals(new StationPlatformRefresh.Area(12, -1, 16, 16)), "changed-chunk halo clipping");
        require(StationPlatformRefresh.Area.template(0, 0, -32, -32, 32, 32)
                .equals(new StationPlatformRefresh.Area(-32, -32, 32, 32)), "maximum legacy range changed");
        Grid grid = new Grid();
        for (int x = -1; x <= 2; x++) for (int z = -1; z <= 2; z++) grid.load(x, z);
        BlockPos inside = new BlockPos(19, 64, 7), outside = inside.east();
        grid.blocks.put(inside, platform()); grid.blocks.put(outside, platform());
        var scan = new StationPlatformRefresh(64); scan.include(area);
        for (int tick = 0; tick < 100 && !scan.isComplete(); tick++) scan.step(grid, generous(512), tick, 64);
        require(scan.isComplete() && !grid.blocks.get(outside).getValue(BlockStateProperties.WEST), "existing platform outside template was not refreshed");
    }
    static final class Grid implements StationPlatformRefresh.Access {
        final Map<BlockPos, BlockState> blocks = new HashMap<>();
        final Set<Long> ready = new HashSet<>();
        int reads, writes, unavailable;
        static long chunk(int x, int z) { return ((long) x << 32) ^ (z & 0xffffffffL); }
        void load(int x, int z) { ready.add(chunk(x, z)); }
        public BlockState read(BlockPos pos) {
            reads++;
            if (!ready.contains(chunk(pos.getX() >> 4, pos.getZ() >> 4))) { unavailable++; return null; }
            return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }
        public boolean isPlatform(BlockState state) { return state.is(Blocks.IRON_BARS); }
        public BlockState edges(BlockState state, boolean n, boolean s, boolean e, boolean w) {
            return state.setValue(BlockStateProperties.NORTH, n).setValue(BlockStateProperties.SOUTH, s)
                    .setValue(BlockStateProperties.EAST, e).setValue(BlockStateProperties.WEST, w);
        }
        public void write(BlockPos pos, BlockState state) {
            require(ready.contains(chunk(pos.getX() >> 4, pos.getZ() >> 4)), "write into unloaded chunk");
            require(isPlatform(blocks.get(pos)), "non-platform block overwritten");
            blocks.put(pos, state); writes++;
        }
    }
    static void platformBorders() {
        Grid grid = new Grid(); grid.load(0, 0);
        BlockPos left = new BlockPos(15, 64, 7), right = left.east();
        grid.blocks.put(left, platform()); grid.blocks.put(right, platform());
        var scan = new StationPlatformRefresh(64); scan.include(14, 6, 17, 8);
        scan.step(grid, generous(512), 0, 64);
        require(!scan.isComplete(), "missing chunk silently discarded");
        require(grid.blocks.get(left).getValue(BlockStateProperties.EAST), "unavailable neighbour treated as air or updated early");
        int reads = grid.reads; scan.step(grid, generous(512), 1, 64);
        require(grid.reads == reads, "unavailable work retried every tick");
        grid.load(1, 0);
        for (int tick = 20; tick < 100 && !scan.isComplete(); tick++) scan.step(grid, generous(512), tick, 64);
        require(scan.isComplete(), "cross-chunk refresh never finished");
        require(!grid.blocks.get(left).getValue(BlockStateProperties.EAST)
                && !grid.blocks.get(right).getValue(BlockStateProperties.WEST), "shared border not repaired");
        // A later piece changes the topology after the previous scan has already completed.
        grid.blocks.remove(right); scan.include(15, 7, 16, 7);
        for (int tick = 100; tick < 150 && !scan.isComplete(); tick++) scan.step(grid, generous(512), tick, 64);
        require(grid.blocks.get(left).getValue(BlockStateProperties.EAST), "later chunk update was lost");
    }
    static void platformCoverage() {
        Grid grid = new Grid();
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) grid.load(x, z);
        Set<BlockPos> positions = new HashSet<>();
        for (int x = -32; x <= 32; x++) for (int z = -32; z <= 32; z++) {
            BlockPos p = new BlockPos(x, 64, z);
            if ((x * x + z * z) % 7 != 0) { positions.add(p); grid.blocks.put(p, platform()); }
        }
        BlockPos decoration = new BlockPos(0, 64, 0); grid.blocks.put(decoration, Blocks.GOLD_BLOCK.defaultBlockState());
        var scan = new StationPlatformRefresh(64); scan.include(-32, -32, 32, 32);
        // Merge a repeated callback while the first scan is only partially processed.
        scan.step(grid, generous(512), 0, 37); scan.include(-16, -16, 16, 16);
        int ticks = 0;
        while (!scan.isComplete() && ticks++ < 500) {
            int before = grid.reads; scan.step(grid, generous(128), ticks, 37);
            require(grid.reads - before <= 37 * 5, "one quantum exceeded position/read bound");
        }
        require(scan.isComplete() && ticks > 1, "65x65 scan was not resumable");
        for (BlockPos p : positions) {
            BlockState expected = grid.edges(platform(), !positions.contains(p.north()), !positions.contains(p.south()),
                    !positions.contains(p.east()), !positions.contains(p.west()));
            require(grid.blocks.get(p).equals(expected), "wrong final edges at " + p);
        }
        require(grid.blocks.get(decoration).is(Blocks.GOLD_BLOCK), "decoration changed");
    }
    static void sparseFairness() {
        Grid grid = new Grid(); grid.load(0, 0);
        var scan = new StationPlatformRefresh(64);
        for (int i = 0; i < 64; i++) scan.includePoint(new BlockPos(1000 + 16 * i, 64, 0));
        BlockPos ready = new BlockPos(8, 64, 8);
        grid.blocks.put(ready, platform().setValue(BlockStateProperties.EAST, false));
        scan.includePoint(ready);
        for (int tick = 0; tick < 5; tick++) scan.step(grid, generous(512), tick, 64);
        require(grid.blocks.get(ready).getValue(BlockStateProperties.EAST),
                "unloaded boundary prefix starved a ready platform");
    }
    static void sharedPositionBudget() {
        Grid grid = new Grid(); for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) grid.load(x, z);
        var shared = generous(512);
        for (int world = 0; world < 8; world++) {
            var scan = new StationPlatformRefresh(64); scan.include(-32, -32, 32, 32);
            scan.step(grid, shared, 0, 128);
        }
        require(grid.reads == 512, "worlds received independent position budgets");
    }
    static void terrain() throws Exception {
        var type = Class.forName("cn.blockforge.generated.createareofreight.FreightStationTerrain");
        var surface = type.getDeclaredMethod("surfaceY", IntBinaryOperator.class, IntBinaryOperator.class,
                int.class, int.class, int.class, int.class, WildStationTemplateService.Layout.class);
        var promising = type.getDeclaredMethod("isPromising", IntBinaryOperator.class, IntBinaryOperator.class,
                int.class, int.class, int.class, int.class, WildStationTemplateService.Layout.class);
        surface.setAccessible(true); promising.setAccessible(true);
        var layout = new WildStationTemplateService.Layout("reference.nbt", new Vec3i(7, 6, 17), new BlockPos(2, 1, 1));
        long rawCalls = 0, memoCalls = 0;
        for (int scenario = 0; scenario < 64; scenario++) {
            final int seed = scenario;
            AtomicInteger raw = new AtomicInteger(), memo = new AtomicInteger();
            IntBinaryOperator terrain = (x, z) -> 70 + (int) Math.floorMod((long) x * 31 + (long) z * 17 + seed, seed % 19 + 1);
            IntBinaryOperator water = (x, z) -> terrain.applyAsInt(x, z) - (seed % 5 == 0 ? 15 : 1);
            IntBinaryOperator a = (x, z) -> { raw.incrementAndGet(); return terrain.applyAsInt(x, z); };
            IntBinaryOperator b = (x, z) -> { raw.incrementAndGet(); return water.applyAsInt(x, z); };
            IntBinaryOperator c = StationSiteCache.memoizedHeight((x, z) -> { memo.incrementAndGet(); return terrain.applyAsInt(x, z); });
            IntBinaryOperator d = StationSiteCache.memoizedHeight((x, z) -> { memo.incrementAndGet(); return water.applyAsInt(x, z); });
            for (int x = -24; x <= 24; x += 8) for (int z = -24; z <= 24; z += 8) {
                require(promising.invoke(null, a, b, x, z, -64, 320, layout).equals(promising.invoke(null, c, d, x, z, -64, 320, layout)), "precheck terrain result changed");
                require(surface.invoke(null, a, b, x, z, -64, 320, layout).equals(surface.invoke(null, c, d, x, z, -64, 320, layout)), "terrain result changed");
            }
            rawCalls += raw.get(); memoCalls += memo.get();
        }
        require(memoCalls < rawCalls, "column memoization did not reduce height sampling");
        System.out.println("Height sampling equivalence: 3136 footprints; raw=" + rawCalls + ", memoized=" + memoCalls);
    }
    static void contracts(Path root) throws Exception {
        Path source = root.resolve("src/main/java/cn/blockforge/generated/createareofreight");
        String adapter = Files.readString(source.resolve("infrastructure/minecraft/LoadedStationBlocks.java"));
        require(adapter.contains("getChunkNow(") && !adapter.contains("level.getBlockState(") && !adapter.contains("level.setBlock("), "adapter can force a world read/write");
        String service = Files.readString(source.resolve("application/station/DefaultStationRegistrationService.java"));
        require(service.contains(".isDone()") && service.contains(".getNow(null)") && !service.contains(".join()")
                && !service.contains("preparation.get("), "main-thread registration waits on terrain");
        require(service.contains("registerValidatedGeneratedStation") && !service.contains("FreightPlatformBlock.refreshStation("), "registration repeats synchronous terrain/platform work");
        require(service.contains("closedLevels.add(level)") && service.contains("pendingByLevel.remove(level)"), "world unload retains jobs");
        String events = Files.readString(source.resolve("infrastructure/neoforge/ServerEvents.java"));
        require(events.contains("registrations().unload(level)") && events.contains("ChunkEvent.Load") && events.contains("getTickCount(), levels.size()"), "lifecycle recovery/fairness not connected");
        String main = Files.readString(source.resolve("GeneratedMod.java"));
        require(main.contains("StationSiteCache.memoizedHeight") && main.contains("SITE_CACHES.clear()") && main.contains("SITE_CACHES.remove("), "shared terrain lifecycle missing");
    }

    /** Frozen pre-pruning reference: compare outcomes, not just two invocations of the new code. */
    static int originalSurface(IntBinaryOperator surface, IntBinaryOperator solid, int cx, int cz,
                               WildStationTemplateService.Layout layout) {
        int lowest=Integer.MAX_VALUE, highest=Integer.MIN_VALUE, supported=0, inspected=0;
        int columns=layout.size().getX()*layout.size().getZ(), minimum=(columns*65+99)/100;
        boolean core=true;
        for(int x=cx+layout.minXOffset();x<=cx+layout.maxXOffset();x++) for(int z=cz+layout.minZOffset();z<=cz+layout.maxZOffset();z++) {
            int s=surface.applyAsInt(x,z), ground=solid.applyAsInt(x,z);
            boolean present=(long)ground>=-59 && (long)s>=-64 && (long)s<320 && (long)s+20<320;
            if(x-cx>=-1 && x-cx<=1 && z-cz>=-2 && z-cz<=2 && !present) core=false;
            if(present){supported++;lowest=Math.min(lowest,s);highest=Math.max(highest,s);}
            if(supported+columns-++inspected<minimum)return Integer.MIN_VALUE;
        }
        if(!core || supported<minimum || highest==Integer.MIN_VALUE || (long)highest-lowest>16)return Integer.MIN_VALUE;
        if((long)highest-lowest<=3)return highest;
        return (long)highest+2+20>=320?Integer.MIN_VALUE:highest+2;
    }
    static void terrainPruning() throws Exception {
        var type=Class.forName("cn.blockforge.generated.createareofreight.FreightStationTerrain");
        var method=type.getDeclaredMethod("surfaceY",IntBinaryOperator.class,IntBinaryOperator.class,
                int.class,int.class,int.class,int.class,WildStationTemplateService.Layout.class);
        method.setAccessible(true);
        var layouts=List.of(new WildStationTemplateService.Layout("small",new Vec3i(7,6,17),new BlockPos(3,1,8)),
                new WildStationTemplateService.Layout("large",new Vec3i(65,6,65),new BlockPos(32,1,32)),
                new WildStationTemplateService.Layout("offset",new Vec3i(13,6,11),new BlockPos(1,1,2)));
        long oldCalls=0,newCalls=0;int cases=0;
        for(int scenario=0;scenario<96;scenario++) {
            int seed=scenario;
            IntBinaryOperator field=(x,z)->switch(seed%6){
                case 0->70;
                case 1->70+Math.floorMod(x+z,2)*20;
                case 2->70+Math.floorMod(x*31+z*17+seed,17);
                case 3->Math.floorMod(x*31+z*17+seed,100)<35?-64:70;
                case 4->295+Math.floorMod(x+z+seed,16);
                default->70+Math.floorMod(x*31+z*17+seed,34);
            };
            for(var layout:layouts)for(int x=-16;x<=16;x+=8)for(int z=-16;z<=16;z+=8){
                AtomicInteger before=new AtomicInteger(),after=new AtomicInteger();
                int reference=originalSurface((a,b)->{before.incrementAndGet();return field.applyAsInt(a,b);},
                        (a,b)->{before.incrementAndGet();return field.applyAsInt(a,b)-1;},x,z,layout);
                int actual=(int)method.invoke(null,(IntBinaryOperator)(a,b)->{after.incrementAndGet();return field.applyAsInt(a,b);},
                        (IntBinaryOperator)(a,b)->{after.incrementAndGet();return field.applyAsInt(a,b)-1;},x,z,-64,320,layout);
                require(reference==actual,"pruning changed station height/verdict");
                require(after.get()<=before.get(),"pruning increased samples");
                oldCalls+=before.get();newCalls+=after.get();cases++;
            }
        }
        require(newCalls<oldCalls,"invalid terrain was not pruned");
        System.out.println("Pruning equivalence: "+cases+" footprints, before="+oldCalls+", after="+newCalls);
    }
}
