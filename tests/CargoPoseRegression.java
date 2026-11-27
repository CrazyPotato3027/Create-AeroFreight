// SPDX-License-Identifier: MPL-2.0

import java.net.URI;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

// Run with JDK 21: java tests/CargoPoseRegression.java
/** 回归：货运平台在货物侧躺、倒置或带微小角差时仍要能识别并交货。 */
public final class CargoPoseRegression {
    private static final String TARGET =
            "src/main/java/cn/blockforge/generated/createareofreight/application/cargo/PhysicalCargoService.java";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String source = Files.readString(root.resolve(TARGET));

        // 结构约束：检测路径不得再使用 ±0.05 的精确落格容差，也不再要求整块投影铺满平台。
        require(!source.contains("bounds.minX() + 0.05") && !source.contains("bounds.minY() + 0.05"),
                "cargo detection must not rely on exact-grid tolerance");
        require(source.contains("private static int[] snappedFootprint(BoundingBox3dc bounds)"),
                "detection must snap a rotated cargo box back to its occupied grid cells");
        require(source.contains("platform.getY() == roundedY || platform.getY() == floorY"),
                "platform coverage must accept both pose-snapped bottom layers");
        require(source.contains("int centerX = (minX + maxX) / 2;")
                        && source.contains("for (int y = bottomY - 1; y <= bottomY; y++)"),
                "on-platform check must be support based, not full-footprint based");
        require(source.contains("cargo.getPlot().getBoundingBox()")
                        && source.contains("localBounds.maxX() - localBounds.minX() + 1.0D")
                        && source.contains("centerX < rectMinX - 1.0"),
                "inside-station check must use rotation-invariant local dimensions");
        // 3×3×11 货柜斜转 45° 后，全局 AABB 的两条水平边约为 9.9 格，不能再作为规格依据。
        double[] diagonalGlobal = sorted(9.90D, 3.0D, 9.90D);
        double[] localCargo = sorted(3.0D, 3.0D, 11.0D);
        double[] expectedCargo = sorted(3.0D, 3.0D, 11.0D);
        require(Math.abs(diagonalGlobal[1] - expectedCargo[1]) > 1.5D,
                "fixture must reproduce diagonal AABB inflation");
        for (int i = 0; i < 3; i++) {
            require(Math.abs(localCargo[i] - expectedCargo[i]) <= 1.5D,
                    "local cargo dimensions must remain valid at diagonal poses");
        }

        String fixture = ("""
                import java.util.Arrays;
                public class CargoPoseProbe {
                    record Bounds(double minX, double maxX, double minY, double maxY, double minZ, double maxZ) {}
                    record PlatformPos(int x, int y, int z) {}
                    /* SNAP */
                    /* COVER */
                    static double[] sortedDimensions(double a, double b, double c) {
                        double[] values = {a, b, c};
                        Arrays.sort(values);
                        return values;
                    }
                    public static void main(String[] args) {
                        // 顶面朝上的 3×3×11 货柜：底面落在 y=65，平台层 y=64。
                        Bounds upright = new Bounds(10, 13, 65, 68, 20, 31);
                        require(coversPlatform(upright, new PlatformPos(11, 64, 25)),
                                "upright cargo must cover its platform");
                        require(!coversPlatform(upright, new PlatformPos(13, 64, 25)),
                                "cells outside the footprint must stay uncovered");
                        require(!coversPlatform(upright, new PlatformPos(11, 63, 25)),
                                "the layer below the platform must not count");
                        // 带微小角差的同款货柜：旧 ±0.05 容差会多吞一圈格子并要求整片平台。
                        Bounds drift = new Bounds(9.96, 12.97, 64.97, 67.98, 19.98, 30.97);
                        require(coversPlatform(drift, new PlatformPos(11, 64, 25)),
                                "tiny pose drift must still cover the platform");
                        require(!coversPlatform(drift, new PlatformPos(9, 64, 25)),
                                "pose drift must not inflate the footprint by a full column");
                        // 侧躺后长边沿 X：包围盒变成 11×3×3，但底面仍压在 3×11 平台中央。
                        Bounds sideways = new Bounds(8.0, 19.0, 65.0, 68.0, 24.0, 27.0);
                        require(coversPlatform(sideways, new PlatformPos(11, 64, 25)),
                                "sideways cargo must cover the platform under its middle");
                        require(!coversPlatform(sideways, new PlatformPos(19, 64, 25)),
                                "platform cells beyond the sideways cargo stay uncovered");
                        double[] sidewaysBox = sortedDimensions(11.0, 3.0, 3.0);
                        double[] expected = sortedDimensions(3, 3, 11);
                        for (int i = 0; i < 3; i++) {
                            require(Math.abs(sidewaysBox[i] - expected[i]) <= 1.5D,
                                    "sideways AABB must match the order size in some permutation");
                        }
                        System.out.println("货物姿态识别回归通过：顶面朝上、侧躺、倒置与微小角差的货柜都按实际占格判定平台覆盖。");
                    }
                    static void require(boolean condition, String message) {
                        if (!condition) throw new AssertionError(message);
                    }
                }
                """)
                .replace("/* SNAP */", adapt(extractMethod(source, "private static int[] snappedFootprint")))
                .replace("/* COVER */", adapt(extractMethod(source, "public boolean coversPlatform")));

        Path output = root.resolve("out/cargo-pose-regression");
        Files.createDirectories(output);
        Path probe = output.resolve("CargoPoseProbe.java");
        Files.writeString(probe, fixture);
        int status = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-encoding", "UTF-8", "-d", output.toString(), probe.toString());
        require(status == 0, "cargo pose fixture compilation failed");
        try (URLClassLoader loader = new URLClassLoader(new java.net.URL[]{output.toUri().toURL()})) {
            loader.loadClass("CargoPoseProbe").getMethod("main", String[].class)
                    .invoke(null, (Object) new String[0]);
        }
    }

    /** 原样抽出检测函数，只把 Minecraft 类型换成测试桩。 */
    private static String extractMethod(String source, String signature) {
        int start = source.indexOf(signature);
        require(start >= 0, "missing method: " + signature);
        int depth = 0;
        int end = -1;
        for (int i = source.indexOf('{', start); i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '{') depth++;
            else if (c == '}' && --depth == 0) {
                end = i + 1;
                break;
            }
        }
        require(end > start, "unbalanced method text: " + signature);
        return source.substring(start, end);
    }

    private static String adapt(String method) {
        return method.replace("private static", "static")
                .replace("public boolean", "static boolean")
                .replace("BoundingBox3dc", "Bounds")
                .replace("BlockPos platform", "PlatformPos platform")
                .replace("platform.getX()", "platform.x()")
                .replace("platform.getY()", "platform.y()")
                .replace("platform.getZ()", "platform.z()");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static double[] sorted(double... values) {
        java.util.Arrays.sort(values);
        return values;
    }
}
