// SPDX-License-Identifier: MPL-2.0

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;
import java.net.URI;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

// Run with JDK 21: java tests/StationPlacementRegression.java
public final class StationPlacementRegression {
    private static final String PACKAGE_PATH = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String source = FIXTURES
                .replace("/* LAYOUT */", layoutConstants(Files.readString(root.resolve(PACKAGE_PATH + "FreightStationLayout.java"))))
                .replace("/* TERRAIN */", nestedClass(Files.readString(root.resolve(PACKAGE_PATH + "FreightStationTerrain.java")), "FreightStationTerrain"))
                .replace("/* PLACEMENT */", nestedClass(Files.readString(root.resolve(PACKAGE_PATH + "FreightStationPlacement.java")), "FreightStationPlacement"));
        String compatPiece = Files.readString(root.resolve(PACKAGE_PATH + "FreightStationPiece.java"));
        require(!compatPiece.contains("synchronized void postProcess") && compatPiece.contains("synchronized (this)")
                && compatPiece.contains("volatile Boolean placementAllowed"), "only the once-per-piece verdict may serialize chunks");
        require(compatPiece.contains("if (placementAllowed == null)"), "compat piece must share one verdict across chunks");
        require(compatPiece.contains("ChunkStatus.STRUCTURE_STARTS).setUnsaved(true)"), "compat verdict must mark start chunk dirty");
        require(compatPiece.contains("tag.getBoolean(\"PlacementAllowed\")")
                && compatPiece.contains("tag.putBoolean(\"PlacementAllowed\", placementAllowed)"),
                "compat verdict must survive reload");
        require(compatPiece.indexOf("if (!placementAllowed(level))") < compatPiece.indexOf("GeneratedMod.buildStation"),
                "compat validation must happen before writes");
        String defaultPiece = Files.readString(root.resolve(PACKAGE_PATH + "FreightStationDefaultPiece.java"));
        require(!defaultPiece.contains("synchronized void postProcess"), "immutable default piece must not serialize chunk-local writes");
        require(!defaultPiece.contains("FreightStationPlacement.canPlace")
                        && !defaultPiece.contains(".queueRejected("),
                "predicted default station must not be rejected after its generation point is selected");
        require(defaultPiece.contains("GeneratedMod.buildStation")
                        && defaultPiece.contains("StationServices.registrations().queueDefault"),
                "default station must be built and registered at the predicted anchor");
        String generated = Files.readString(root.resolve(PACKAGE_PATH + "GeneratedMod.java"));
        String stations = Files.readString(root.resolve(PACKAGE_PATH + "StationWorldData.java"));
        require(!generated.contains("materializeLoadedPredictedStation")
                        && !generated.contains("isStationEnvelopeLoaded(level, anchor)"),
                "legacy chunks must never receive a backfilled station");
        require(generated.contains("inspectStoredCandidate")
                        && generated.contains("chunkMap.read(candidateChunk)")
                        && generated.contains("stationPlacements(level)"),
                "predicted destinations must use no-load persisted chunk validation");
        require(stations.contains("StationState.PENDING_GENERATION")
                        && stations.contains("StationState.INVALID_EXISTING_CHUNK")
                        && stations.contains("queuePredictedDestinationValidation"),
                "old predicted records must migrate through the three-state validation path");
        String dispatchStation = Files.readString(root.resolve(PACKAGE_PATH + "block/DispatchStationBlock.java"));
        require(!dispatchStation.contains("materializeLoadedPredictedStation")
                        && !dispatchStation.contains("buildStation(level, stationPos"),
                "delivery must not create a missing destination structure");
        require(generated.contains("Heightmap.Types.MOTION_BLOCKING_NO_LEAVES"),
                "station height must use a water-aware heightmap that ignores leaves");
        Path output = root.resolve("out/station-placement-regression");
        Files.createDirectories(output);
        Path probe = output.resolve("StationPlacementProbe.java");
        Files.writeString(probe, source);
        int status = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-encoding", "UTF-8", "-d", output.toString(), probe.toString());
        require(status == 0, "placement fixture compilation failed");
        try (URLClassLoader loader = new URLClassLoader(new java.net.URL[]{output.toUri().toURL()})) {
            loader.loadClass("StationPlacementProbe").getMethod("main", String[].class)
                    .invoke(null, (Object) new String[0]);
        }
    }

    private static String nestedClass(String source, String owner) throws Exception {
        List<String> result = new ArrayList<>();
        scan(source, owner, (unit, tree, start, end) -> result.add("static " + source.substring(start, end)));
        require(result.size() == 1, "missing class: " + owner);
        return result.getFirst();
    }

    private static String layoutConstants(String source) throws Exception {
        StringBuilder result = new StringBuilder("static class FreightStationLayout {\n");
        scan(source, "FreightStationLayout", (unit, tree, start, end) -> {
            for (Tree member : tree.getMembers()) {
                if (member instanceof VariableTree field && field.getName().toString().endsWith("_OFFSET")) {
                    result.append("static final int ").append(field.getName()).append(" = ")
                            .append(field.getInitializer()).append(";\n");
                }
            }
        });
        return result.append("}\n").toString();
    }

    interface Visitor {
        void accept(CompilationUnitTree unit, ClassTree tree, int start, int end);
    }

    private static void scan(String source, String owner, Visitor visitor) throws Exception {
        var file = new SimpleJavaFileObject(URI.create("string:///" + owner + ".java"),
                javax.tools.JavaFileObject.Kind.SOURCE) {
            @Override public CharSequence getCharContent(boolean ignore) { return source; }
        };
        JavacTask task = (JavacTask) ToolProvider.getSystemJavaCompiler().getTask(
                null, null, null, List.of("-proc:none"), null, List.of(file));
        var unit = task.parse().iterator().next();
        var positions = Trees.instance(task).getSourcePositions();
        new TreeScanner<Void, Void>() {
            @Override public Void visitClass(ClassTree tree, Void unused) {
                if (tree.getSimpleName().contentEquals(owner)) visitor.accept(unit, tree,
                        (int) positions.getStartPosition(unit, tree), (int) positions.getEndPosition(unit, tree));
                return super.visitClass(tree, unused);
            }
        }.scan(unit, null);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final String FIXTURES = """
            import java.util.*;
            import java.util.function.*;
            public class StationPlacementProbe {
                static class WildStationTemplateService {
                    record Layout(String file, int minXOffset, int maxXOffset, int minYOffset,
                                  int maxYOffset, int minZOffset, int maxZOffset) {
                        int bottomY(BlockPos core) { return core.y + minYOffset; }
                    }
                    static Layout layout(String file) { return null; }
                    static BoundingBox bounds(BlockPos anchor, Layout layout, int supportDepth, int clearanceHeight) {
                        int bottomY = layout.bottomY(anchor);
                        return new BoundingBox(anchor.x + layout.minXOffset(), bottomY - supportDepth,
                                anchor.z + layout.minZOffset(), anchor.x + layout.maxXOffset(),
                                Math.max(anchor.y + layout.maxYOffset(), bottomY + clearanceHeight),
                                anchor.z + layout.maxZOffset());
                    }
                }
                static class BlockPos {
                    int x, y, z;
                    BlockPos(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }
                    int getX() { return x; }
                    int getY() { return y; }
                    int getZ() { return z; }
                    @Override public boolean equals(Object value) {
                        return value instanceof BlockPos other && x == other.x && y == other.y && z == other.z;
                    }
                    @Override public int hashCode() { return Objects.hash(x, y, z); }
                    static final class MutableBlockPos extends BlockPos {
                        MutableBlockPos() { super(0, 0, 0); }
                        void set(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }
                    }
                }
                static class ChunkPos {
                    final int x, z;
                    ChunkPos(int x, int z) { this.x = x; this.z = z; }
                    ChunkPos(long packed) { this((int) packed, (int) (packed >> 32)); }
                    long asLong() { return (x & 0xffffffffL) | ((z & 0xffffffffL) << 32); }
                }
                record BoundingBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
                    boolean isInside(BlockPos pos) {
                        return pos.x >= minX && pos.x <= maxX && pos.y >= minY && pos.y <= maxY && pos.z >= minZ && pos.z <= maxZ;
                    }
                    boolean intersects(BoundingBox b) {
                        return minX <= b.maxX && maxX >= b.minX && minY <= b.maxY && maxY >= b.minY && minZ <= b.maxZ && maxZ >= b.minZ;
                    }
                }
                enum Direction { UP }
                enum ChunkStatus { STRUCTURE_STARTS, STRUCTURE_REFERENCES }
                enum BlockTags { DIRT, SAND, BASE_STONE_OVERWORLD, TERRACOTTA, LEAVES }
                static class Block {
                    static final int UPDATE_CLIENTS = 2, UPDATE_NONE = 4;
                    BlockState defaultBlockState() { return new BlockState(this); }
                }
                static class Blocks {
                    static final Block AIR = new Block(), DIRT = new Block(), STONE = new Block(),
                            GRAVEL = new Block(), CLAY = new Block(), SNOW_BLOCK = new Block(), BEDROCK = new Block(),
                            STONE_BRICKS = new Block(), SMOOTH_STONE = new Block(), LEAVES = new Block(), GRASS = new Block(), WATER = new Block(),
                            CHEST = new Block(), LOG = new Block();
                }
                record FluidState(boolean empty) { boolean isEmpty() { return empty; } }
                record BlockState(Block block) {
                    boolean is(Block b) { return block == b; }
                    boolean is(BlockTags tag) {
                        return (tag == BlockTags.DIRT && block == Blocks.DIRT)
                                || (tag == BlockTags.BASE_STONE_OVERWORLD && block == Blocks.STONE)
                                || (tag == BlockTags.LEAVES && block == Blocks.LEAVES);
                    }
                    boolean hasBlockEntity() { return block == Blocks.CHEST; }
                    boolean isAir() { return block == Blocks.AIR; }
                    boolean canBeReplaced() { return block == Blocks.GRASS || block == Blocks.WATER || isAir(); }
                    FluidState getFluidState() { return new FluidState(block != Blocks.WATER); }
                    boolean isFaceSturdy(WorldGenLevel level, BlockPos pos, Direction face) {
                        return block != Blocks.AIR && block != Blocks.GRASS && block != Blocks.WATER && block != Blocks.LEAVES;
                    }
                }
                static class StructurePiece {}
                record StructureStart(BoundingBox box, List<StructurePiece> pieces) {
                    boolean isValid() { return !pieces.isEmpty(); }
                    List<StructurePiece> getPieces() { return pieces; }
                    BoundingBox getBoundingBox() { return box; }
                }
                static class Chunk {
                    final Map<Object, Set<Long>> references = new HashMap<>();
                    final Map<Object, StructureStart> starts = new HashMap<>();
                    Map<Object, Set<Long>> getAllReferences() { return references; }
                    Map<Object, StructureStart> getAllStarts() { return starts; }
                    StructureStart getStartForStructure(Object key) { return starts.get(key); }
                }
                static class WorldGenLevel {
                    final Map<Long, Chunk> chunks = new HashMap<>();
                    final Map<BlockPos, BlockState> blocks = new HashMap<>();
                    final List<BlockPos> writes = new ArrayList<>();
                    final IntBinaryOperator height;
                    WorldGenLevel(IntBinaryOperator height) {
                        this.height = height;
                        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++)
                            chunks.put(new ChunkPos(x, z).asLong(), new Chunk());
                    }
                    int getMinBuildHeight() { return -64; }
                    int getMaxBuildHeight() { return 320; }
                    boolean hasChunk(int x, int z) { return chunks.containsKey(new ChunkPos(x, z).asLong()); }
                    Chunk getChunk(int x, int z, ChunkStatus status) {
                        Chunk chunk = chunks.get(new ChunkPos(x, z).asLong());
                        require(chunk != null, "must not read unavailable chunk");
                        return chunk;
                    }
                    BlockState getBlockState(BlockPos pos) {
                        return blocks.getOrDefault(pos, (pos.y < height.applyAsInt(pos.x, pos.z) ? Blocks.DIRT : Blocks.AIR).defaultBlockState());
                    }
                    void setBlock(BlockPos pos, BlockState state, int flags) {
                        BlockPos immutable = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
                        blocks.put(immutable, state);
                        writes.add(immutable);
                    }
                }
                /* LAYOUT */
                /* TERRAIN */
                /* PLACEMENT */
                static int checks;
                static void require(boolean value, String message) {
                    checks++;
                    if (!value) throw new AssertionError(message);
                }
                static int terrain(IntBinaryOperator height) {
                    return FreightStationTerrain.surfaceY(height, height, 0, 0, -64, 320);
                }
                public static void main(String[] args) {
                    require(terrain((x, z) -> 64) == 64, "flat land");
                    require(terrain((x, z) -> x < 0 ? 64 : 67) == 67, "anchor must use higher ground");
                    require(terrain((x, z) -> x < 0 ? 64 : 68) == 70, "rough terrain must use floating fallback");
                     require(terrain((x, z) -> x < 0 ? 64 : 81) == Integer.MIN_VALUE, "an excessive cliff must still be rejected");
                    require(terrain((x, z) -> -20) == -20, "valid negative altitude must not clamp to zero");
                    for (int h : new int[]{-64, -63, 314, 320, Integer.MIN_VALUE, Integer.MAX_VALUE})
                        require(terrain((x, z) -> h) == Integer.MIN_VALUE, "invalid build boundary " + h);
                    require(FreightStationTerrain.surfaceY((x, z) -> 64, (x, z) -> 50, 0, 0, -64, 320)
                            == 64, "height prediction must use the water surface, not the ocean floor");
                    for (int x = -3; x <= 3; x++) for (int z = -10; z <= 6; z++) {
                        int spikeX = x, spikeZ = z;
                        require(terrain((a, b) -> a == spikeX && b == spikeZ ? 81 : 64) == Integer.MIN_VALUE,
                                "missed single-column spike in the platform footprint");
                    }
                    // 地形高度是完整蓝图底面的世界 Y；默认核心在模板底面上一格。
                    BlockPos anchor = new BlockPos(0, 68, 0);
                    StructurePiece self = new StructurePiece();
                    BoundingBox box = FreightStationPlacement.bounds(anchor);
                    WorldGenLevel level = new WorldGenLevel((x, z) -> x < 0 ? 64 : 67);
                    require(FreightStationPlacement.canPlace(level, anchor, self), "supported slope");
                    Object structure = new Object();
                    level.getChunk(0, 0, ChunkStatus.STRUCTURE_STARTS).starts.put(structure, new StructureStart(box, List.of(self)));
                    require(FreightStationPlacement.canPlace(level, anchor, self), "must ignore self only");
                    var foreign = new StructureStart(box, List.of(new StructurePiece()));
                    level.getChunk(0, 0, ChunkStatus.STRUCTURE_STARTS).starts.put(new Object(), foreign);
                    require(!FreightStationPlacement.canPlace(level, anchor, self), "same type or foreign overlapping start");
                    require(level.writes.isEmpty(), "validation must not write blocks");
                    level = new WorldGenLevel((x, z) -> 67);
                    level.getChunk(-1, -1, ChunkStatus.STRUCTURE_REFERENCES).references.put(structure, Set.of(new ChunkPos(5, 5).asLong()));
                    level.getChunk(5, 5, ChunkStatus.STRUCTURE_STARTS).starts.put(structure, foreign);
                    require(!FreightStationPlacement.canPlace(level, anchor, self), "collision in non-anchor chunk");
                    level.getChunk(5, 5, ChunkStatus.STRUCTURE_STARTS).starts.put(structure,
                            new StructureStart(new BoundingBox(-3, -40, -10, 3, -10, 6), List.of(new StructurePiece())));
                    require(FreightStationPlacement.canPlace(level, anchor, self), "deep underground structure is separated");
                    level.getChunk(-1, -1, ChunkStatus.STRUCTURE_REFERENCES).references.put(structure, Set.of(new ChunkPos(99, 99).asLong()));
                    require(!FreightStationPlacement.canPlace(level, anchor, self), "unavailable reference must not force load");
                    for (Block obstacle : List.of(Blocks.CHEST, Blocks.WATER, Blocks.BEDROCK)) {
                        level = new WorldGenLevel((x, z) -> 67);
                        level.blocks.put(new BlockPos(3, 68, 6), obstacle.defaultBlockState());
                        require(!FreightStationPlacement.canPlace(level, anchor, self), "unsafe headroom");
                        require(level.writes.isEmpty(), "rejected location must remain unchanged");
                    }
                     level = new WorldGenLevel((x, z) -> 67);
                     level.blocks.put(new BlockPos(-1, 68, 0), Blocks.LOG.defaultBlockState());
                     require(FreightStationPlacement.canPlace(level, anchor, self), "ordinary headroom block may be cleared");
                     FreightStationPlacement.prepareGround(level, anchor, new BoundingBox(-16, -63, 0, -1, 319, 15), Block.UPDATE_NONE);
                     require(level.getBlockState(new BlockPos(-1, 68, 0)).isAir(), "ordinary block above platform must be cleared");
                    level = new WorldGenLevel((x, z) -> x == 3 && z == 6 ? 10 : 67);
                     level.blocks.put(new BlockPos(3, 65, 6), Blocks.WATER.defaultBlockState());
                    require(!FreightStationPlacement.canPlace(level, anchor, self), "water below the surface must remain unsupported");
                     level = new WorldGenLevel((x, z) -> 67);
                     level.blocks.put(new BlockPos(3, 66, 6), Blocks.WATER.defaultBlockState());
                     require(FreightStationPlacement.canPlace(level, anchor, self), "water surface must support an above-water station");
                    level = new WorldGenLevel((x, z) -> x < 0 ? 64 : 67);
                    level.blocks.put(new BlockPos(-1, 68, 0), Blocks.LEAVES.defaultBlockState());
                    require(FreightStationPlacement.canPlace(level, anchor, self), "replaceable vegetation");
                    BoundingBox chunkBox = new BoundingBox(-16, -63, 0, -1, 319, 15);
                    FreightStationPlacement.prepareGround(level, anchor, chunkBox, Block.UPDATE_NONE);
                    require(!level.writes.isEmpty(), "foundation and vegetation writes");
                    require(level.writes.stream().allMatch(chunkBox::isInside), "writes must stay in current chunk");
                    require(level.getBlockState(new BlockPos(-1, 65, 0)).is(Blocks.SMOOTH_STONE), "fill limited foundation gap with smooth stone");
                    require(level.getBlockState(new BlockPos(-1, 63, 0)).is(Blocks.DIRT), "ground must remain untouched");
                    require(level.getBlockState(new BlockPos(-1, 68, 0)).isAir(), "clear vegetation only");
                    for (int x = -32; x <= 32; x++) for (int z = -32; z <= 32; z++) {
                        BlockPos pos = new BlockPos(x, 67, z);
                        BoundingBox b = FreightStationPlacement.bounds(pos);
                        require((b.maxX() >> 4) - (b.minX() >> 4) <= 1
                                && (b.maxZ() >> 4) - (b.minZ() >> 4) <= 1,
                                "footprint must fit terrain-readable neighbor radius");
                    }
                    System.out.println("配送站放置回归通过：" + checks + " 项断言，覆盖地形、缓冲边缘、结构引用、实体障碍、跨区块和地基。");
                }
            }
            """;
}
