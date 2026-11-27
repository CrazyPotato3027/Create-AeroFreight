// SPDX-License-Identifier: MPL-2.0

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;

import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.net.URI;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

// Run with JDK 21: java tests/StationDiscoveryRegression.java .
/** 守卫理论站点与真实结构共用坐标规则，并确保昂贵地形解析保持在后台预算内。 */
public final class StationDiscoveryRegression {
    private static final String PACKAGE_PATH = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String generated = Files.readString(root.resolve(PACKAGE_PATH + "GeneratedMod.java"));
        String stations = Files.readString(root.resolve(PACKAGE_PATH + "StationWorldData.java"));
        String players = Files.readString(root.resolve(PACKAGE_PATH + "PlayerStationData.java"));
        String structure = Files.readString(root.resolve(PACKAGE_PATH + "FreightStationDefaultStructure.java"));

        String potential = method(generated, "GeneratedMod", "potentialStationChunk", 4);
        require(potential.contains("regionX * placement.spacing()")
                        && potential.contains("regionZ * placement.spacing()"),
                "region coordinates must be expanded before calling vanilla placement");

        String ensure = method(generated, "GeneratedMod", "ensureSeededDestinationStations", 3);
        require(ensure.contains("queueDestinationDiscovery(level, source)")
                        && !ensure.contains("stationSurfaceY("),
                "the server thread must queue terrain and persisted-chunk validation work");

        String queue = method(generated, "GeneratedMod", "queueDestinationDiscovery", 2);
        String rangedQueue = method(generated, "GeneratedMod", "queueDestinationDiscovery", 4);
        require(queue.contains("OrderDestinationDistanceConfig.normalMinDistance()")
                        && queue.contains("OrderDestinationDistanceConfig.normalMaxDistance()")
                        && rangedQueue.contains("!data.hasEnoughDestinationCandidates(source, minimum, maximum, DESTINATION_TARGETS_PER_SOURCE)"),
                "destination discovery must support bounded normal and long-haul ranges and stop after filling each window");
        String pump = method(generated, "GeneratedMod", "pumpDestinationDiscovery", 2);
        require(pump.contains("submitted < DESTINATION_JOBS_PER_TICK")
                        && pump.contains("step < DESTINATION_ENUMERATION_STEPS_PER_TICK")
                        && pump.contains("discovery.inFlight < DESTINATION_IN_FLIGHT_LIMIT")
                        && pump.contains("discovery.deliver(resolveDestination(level, task), discovery.results)"),
                "background discovery must retain submission and in-flight budgets");
        String ring = method(generated, "GeneratedMod", "ringJobs", 2);
        require(ring.contains("new AnnularRegionTraversal.Cursor")
                        && !ring.contains("originRegionX - regionRadius")
                        && !ring.contains("originRegionZ - regionRadius"),
                "initial candidate discovery must traverse annular region spans instead of the bounding square");

        String wildDiscovery = method(stations, "StationWorldData", "discoverDestinationsAround", 2);
        require(wildDiscovery.contains("queueDestinationDiscovery(level, source, minimumDistance, maximumDistance)")
                        && !wildDiscovery.contains("discoveredDestinationSources")
                        && !wildDiscovery.contains("ensureSeededDestinationStations"),
                "wild station maintenance must only enqueue neighborhood discovery");
        String playerDestination = method(players, "PlayerStationData", "chooseOrderDestination", 4);
        require(playerDestination.contains("discoverDestinationsAround(level, source.position)")
                        && playerDestination.contains("orderDestinationCandidates(level, source, cargoWidth, cargoLength)")
                        && playerDestination.contains("if (candidates.isEmpty())")
                        && playerDestination.contains("ensureSeededDestinationStations(level, source.position, 1)"),
                "player stations may bootstrap one cached destination only when their pool is empty");

        require(structure.contains("ChunkPos chunk = context.chunkPos()")
                        && structure.contains("GeneratedMod.stationPlan(context, chunk)"),
                "real structure generation must use the shared configured station-plan resolver");
        require(method(generated, "GeneratedMod", "resolveSeededStationCandidate", 5)
                        .contains("stationSite(level, candidateChunk)"),
                "theoretical destinations must use the same station-site resolver");
        require(!generated.contains("materializeLoadedPredictedStation")
                        && !stations.contains("materializeLoadedPredictedStation"),
                "predicted destinations must never backfill structures into existing chunks");
        String inspect = method(generated, "GeneratedMod", "inspectStoredCandidate", 2);
        require(inspect.contains("chunkMap.read(candidateChunk)")
                        && inspect.contains("ChunkStatus.STRUCTURE_STARTS")
                        && inspect.contains("INVALID_EXISTING_CHUNK")
                        && inspect.contains("PENDING_GENERATION"),
                "stored candidate validation must distinguish future generation from invalid old chunks without loading them");
        String register = method(generated, "GeneratedMod", "registerDiscoveredStation", 6);
        require(register.contains("rejectGeneratedStation")
                        && register.contains("registerPredictedStation(level, candidate, candidateChunk)"),
                "discovery must persist invalid old chunks and register only validated pending destinations");
        require(stations.contains("enum StationState")
                        && stations.contains("CONFIRMED")
                        && stations.contains("PENDING_GENERATION")
                        && stations.contains("INVALID_EXISTING_CHUNK")
                        && stations.contains("DestinationValidationComplete"),
                "station SavedData must retain the three-state destination model and migration verdict");

        int xMin = constant(generated, "STATION_LOCAL_X_MIN");
        int xMax = constant(generated, "STATION_LOCAL_X_MAX");
        int zMin = constant(generated, "STATION_LOCAL_Z_MIN");
        int zMax = constant(generated, "STATION_LOCAL_Z_MAX");
        String probeSource = """
                public class StationAnchorProbe {
                    record ChunkPos(int x, int z) {
                        int getMinBlockX() { return x * 16; }
                        int getMinBlockZ() { return z * 16; }
                    }
                    static class GeneratedMod {
                        static final int STATION_LOCAL_X_MIN = %d;
                        static final int STATION_LOCAL_X_MAX = %d;
                        static final int STATION_LOCAL_Z_MIN = %d;
                        static final int STATION_LOCAL_Z_MAX = %d;
                        %s
                        %s
                        %s
                    }
                    static void require(boolean value, String message) {
                        if (!value) throw new AssertionError(message);
                    }
                    public static void main(String[] args) {
                        java.util.Set<String> offsets = new java.util.HashSet<>();
                        for (long seed : new long[]{0L, 1L, -1L, 42L, Long.MAX_VALUE, Long.MIN_VALUE}) {
                            for (int x : new int[]{-39000, -1, 0, 1, 39000}) {
                                for (int z : new int[]{-39000, -1, 0, 1, 39000}) {
                                    ChunkPos chunk = new ChunkPos(x, z);
                                    int anchorX = GeneratedMod.stationAnchorX(seed, chunk);
                                    int anchorZ = GeneratedMod.stationAnchorZ(seed, chunk);
                                    int localX = anchorX - chunk.getMinBlockX();
                                    int localZ = anchorZ - chunk.getMinBlockZ();
                                    require(localX >= GeneratedMod.STATION_LOCAL_X_MIN
                                                    && localX <= GeneratedMod.STATION_LOCAL_X_MAX,
                                            "X anchor left its candidate range");
                                    require(localZ >= GeneratedMod.STATION_LOCAL_Z_MIN
                                                    && localZ <= GeneratedMod.STATION_LOCAL_Z_MAX,
                                            "Z anchor left its candidate range");
                                    require(anchorX == GeneratedMod.stationAnchorX(seed, chunk)
                                                    && anchorZ == GeneratedMod.stationAnchorZ(seed, chunk),
                                            "station anchors must be deterministic");
                                    offsets.add(localX + ":" + localZ);
                                }
                            }
                        }
                        require(offsets.size() > 8, "anchors must vary across seeds and regions");
                    }
                }
                """.formatted(xMin, xMax, zMin, zMax,
                method(generated, "GeneratedMod", "stationAnchorX", 2),
                method(generated, "GeneratedMod", "stationAnchorZ", 2),
                method(generated, "GeneratedMod", "seededLocalOffset", 6));

        Path output = root.resolve("out/station-discovery-regression");
        Files.createDirectories(output);
        Path probe = output.resolve("StationAnchorProbe.java");
        Files.writeString(probe, probeSource);
        int status = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-encoding", "UTF-8", "-d", output.toString(), probe.toString());
        require(status == 0, "station anchor fixture compilation failed");
        try (URLClassLoader loader = new URLClassLoader(new java.net.URL[]{output.toUri().toURL()})) {
            loader.loadClass("StationAnchorProbe").getMethod("main", String[].class)
                    .invoke(null, (Object) new String[0]);
        }
        System.out.println("站点发现回归通过：坐标确定性、共享落点规则和后台预算均保持有效。");
    }

    private static int constant(String source, String name) {
        var matcher = Pattern.compile("\\b" + Pattern.quote(name) + "\\s*=\\s*(-?\\d+)").matcher(source);
        require(matcher.find(), "missing integer constant: " + name);
        return Integer.parseInt(matcher.group(1));
    }

    private static String method(String source, String owner, String name, int parameterCount) throws Exception {
        var unit = new SimpleJavaFileObject(URI.create("string:///" + owner + ".java"),
                javax.tools.JavaFileObject.Kind.SOURCE) {
            @Override public CharSequence getCharContent(boolean ignoreEncodingErrors) { return source; }
        };
        JavacTask task = (JavacTask) ToolProvider.getSystemJavaCompiler().getTask(
                null, null, null, List.of("-proc:none"), null, List.of(unit));
        CompilationUnitTree parsed = task.parse().iterator().next();
        var positions = Trees.instance(task).getSourcePositions();
        List<String> matches = new ArrayList<>();
        new TreeScanner<Void, Void>() {
            @Override public Void visitClass(ClassTree tree, Void unused) {
                if (tree.getSimpleName().contentEquals(owner)) {
                    for (Tree member : tree.getMembers()) {
                        if (member instanceof MethodTree candidate && candidate.getName().contentEquals(name)
                                && candidate.getParameters().size() == parameterCount) {
                            matches.add(source.substring((int) positions.getStartPosition(parsed, member),
                                    (int) positions.getEndPosition(parsed, member)));
                        }
                    }
                }
                return super.visitClass(tree, unused);
            }
        }.scan(parsed, null);
        require(matches.size() == 1, "missing or ambiguous production method: " + owner + "." + name);
        return matches.getFirst();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
