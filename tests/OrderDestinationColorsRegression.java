// SPDX-License-Identifier: MPL-2.0

import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.tools.ToolProvider;

// Run with JDK 21: java tests/OrderDestinationColorsRegression.java
public final class OrderDestinationColorsRegression {
    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        Path production = root.resolve(
                "src/main/java/cn/blockforge/generated/createareofreight/client/OrderDestinationColors.java");
        String source = Files.readString(production)
                .replace("package cn.blockforge.generated.createareofreight.client;", "")
                .replace("import net.minecraft.core.BlockPos;", "")
                .replace("public final class OrderDestinationColors", """
                        record BlockPos(int x, int y, int z) {
                            int getX() { return x; }
                            int getY() { return y; }
                            int getZ() { return z; }
                            BlockPos immutable() { return this; }
                        }
                        final class OrderDestinationColors""");
        String fixture = source + """
                class OrderDestinationColorsProbe {
                    public static void main(String[] args) {
                        List<BlockPos> destinations = java.util.stream.IntStream.range(0, 8)
                                .mapToObj(index -> new BlockPos(index, 64, index * 3))
                                .toList();
                        var colors = OrderDestinationColors.forDestinations(destinations);
                        require(colors.size() == 8, "all destinations must receive colors");
                        require(new java.util.HashSet<>(colors.values()).size() == 8,
                                "eight destinations must receive distinct border colors");
                        require(colors.containsValue(0xFFFFFFFF), "palette must include white");
                        require(OrderDestinationColors.forDestinations(List.of(destinations.getFirst(), destinations.getFirst())).size() == 1,
                                "the same destination must retain one stable color");
                        System.out.println("订单边框颜色回归通过：八种颜色互不冲突并包含白色。");
                    }
                    static void require(boolean condition, String message) {
                        if (!condition) throw new AssertionError(message);
                    }
                }
                """;
        Path output = root.resolve("out/order-destination-colors-regression");
        Files.createDirectories(output);
        Path probe = output.resolve("OrderDestinationColorsProbe.java");
        Files.writeString(probe, fixture);
        int status = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-encoding", "UTF-8", "-d", output.toString(), probe.toString());
        require(status == 0, "color fixture compilation failed");
        try (URLClassLoader loader = new URLClassLoader(new java.net.URL[]{output.toUri().toURL()})) {
            var main = loader.loadClass("OrderDestinationColorsProbe").getDeclaredMethod("main", String[].class);
            main.setAccessible(true);
            main.invoke(null, (Object) new String[0]);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
