// SPDX-License-Identifier: MPL-2.0

import javax.tools.ToolProvider;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;

// Run with JDK 21: java tests/OrderDestinationPolicyRegression.java .
/** 验证野外站和玩家站共用的目的地轮换、重复保护与历史窗口规则。 */
public final class OrderDestinationPolicyRegression {
    private static final String PACKAGE_PATH =
            "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        Path contract = root.resolve(PACKAGE_PATH + "application/order/OrderDestinationPolicy.java");
        Path implementation = root.resolve(PACKAGE_PATH + "application/order/RotatingOrderDestinationPolicy.java");
        Path output = root.resolve("out/order-destination-policy-regression");
        Files.createDirectories(output);
        int status = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-encoding", "UTF-8", "-d", output.toString(), contract.toString(), implementation.toString());
        require(status == 0, "order destination policy compilation failed");

        try (URLClassLoader loader = new URLClassLoader(new java.net.URL[]{output.toUri().toURL()})) {
            Class<?> type = loader.loadClass(
                    "cn.blockforge.generated.createareofreight.application.order.RotatingOrderDestinationPolicy");
            Object policy = type.getConstructor().newInstance();
            var choose = Arrays.stream(type.getMethods()).filter(method -> method.getName().equals("choose")).findFirst().orElseThrow();
            var advance = Arrays.stream(type.getMethods()).filter(method -> method.getName().equals("advance")).findFirst().orElseThrow();
            var remember = Arrays.stream(type.getMethods()).filter(method -> method.getName().equals("remember")).findFirst().orElseThrow();
            Function<String, String> key = Function.identity();

            require("A".equals(choose.invoke(policy, List.of("A", "B"), key, List.of("A"), "A",
                    2, 3, 3, 100, true, fixed(0))), "100 percent repeat must keep the last destination below the limit");
            require("B".equals(choose.invoke(policy, List.of("A", "B", "C"), key, List.of("A"), "A",
                    1, 3, 3, 0, true, fixed(0))), "unused destinations must be preferred while history has room");
            require("C".equals(choose.invoke(policy, List.of("A", "B", "C"), key, List.of("A", "B"), "B",
                    1, 2, 3, 0, true, fixed(2))), "full history must reopen the complete candidate pool");
            require("B".equals(choose.invoke(policy, List.of("A", "B"), key, List.of("A", "B"), "A",
                    3, 2, 3, 100, true, (IntUnaryOperator) bound -> {
                        require(bound == 1, "consecutive limit must skip the repeat probability roll");
                        return 0;
                    })), "consecutive limit must force an alternative even with 100 percent repeat");
            require("A".equals(choose.invoke(policy, List.of("A"), key, List.of("A"), "A",
                    3, 1, 3, 0, true, fixed(0))), "the only candidate must remain eligible at the consecutive limit");
            require("B".equals(choose.invoke(policy, List.of("A", "B"), key, List.of("A"), "A",
                    4, 3, 3, 100, true, fixed(0))), "an alternative must be selected as soon as one is available again");
            require("B".equals(choose.invoke(policy, List.of("A", "B"), key, List.of("A"), "A",
                    1, 3, 3, 100, false, fixed(0))), "disabled repeat must bypass the probability branch");

            Object repeated = advance.invoke(policy, "A", 2, "A");
            require("A".equals(repeated.getClass().getMethod("lastDestination").invoke(repeated))
                            && (int) repeated.getClass().getMethod("consecutiveCount").invoke(repeated) == 3,
                    "repeating a destination must advance its streak");
            Object changed = advance.invoke(policy, "A", 3, "B");
            require("B".equals(changed.getClass().getMethod("lastDestination").invoke(changed))
                            && (int) changed.getClass().getMethod("consecutiveCount").invoke(changed) == 1,
                    "changing destination must reset the streak");

            List<String> history = new ArrayList<>(List.of("A", "B"));
            remember.invoke(policy, history, "C", 2);
            require(history.equals(List.of("B", "C")), "history must evict the oldest destination at capacity");
            remember.invoke(policy, history, "C", 2);
            require(history.equals(List.of("B", "C")), "history must not duplicate an existing destination");
        }

        String wild = Files.readString(root.resolve(PACKAGE_PATH + "StationWorldData.java"));
        String player = Files.readString(root.resolve(PACKAGE_PATH + "PlayerStationData.java"));
        String services = Files.readString(root.resolve(PACKAGE_PATH + "bootstrap/OrderServices.java"));
        require(wild.contains("OrderServices.destinations().choose")
                        && player.contains("OrderServices.destinations().choose"),
                "wild and player stations must share the destination policy");
        require(services.contains("OrderDestinationPolicy DESTINATIONS")
                        && services.contains("new RotatingOrderDestinationPolicy()"),
                "the order composition root must expose the implementation through its contract");

        System.out.println("订单目的地策略回归通过：概率沿用、路线铺开、连续保护和历史轮换均有效。");
    }

    private static IntUnaryOperator fixed(int value) {
        return bound -> Math.min(Math.max(0, value), bound - 1);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
