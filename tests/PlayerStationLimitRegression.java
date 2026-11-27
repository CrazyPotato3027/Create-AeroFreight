// SPDX-License-Identifier: MPL-2.0

import javax.tools.ToolProvider;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/PlayerStationLimitRegression.java .
/** 验证玩家配送站上限的边界行为、配置注册和提示文本。 */
public final class PlayerStationLimitRegression {
    private static final String PACKAGE_PATH = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        Path policySource = root.resolve(PACKAGE_PATH + "PlayerStationLimitPolicy.java");
        Path output = root.resolve("out/player-station-limit-regression");
        Files.createDirectories(output);
        int status = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-encoding", "UTF-8", "-d", output.toString(), policySource.toString());
        require(status == 0, "station limit policy compilation failed");

        try (URLClassLoader loader = new URLClassLoader(new java.net.URL[]{output.toUri().toURL()})) {
            Class<?> policy = loader.loadClass(
                    "cn.blockforge.generated.createareofreight.PlayerStationLimitPolicy");
            var canRegister = policy.getDeclaredMethod("canRegister", int.class, int.class);
            canRegister.setAccessible(true);
            require((boolean) canRegister.invoke(null, 0, 0), "zero must mean unlimited");
            require((boolean) canRegister.invoke(null, 500, 0), "unlimited mode must ignore the current count");
            require((boolean) canRegister.invoke(null, 0, 1), "a player below the limit may register a station");
            require(!(boolean) canRegister.invoke(null, 1, 1), "a player at the limit must be rejected");
            require(!(boolean) canRegister.invoke(null, 2, 1), "a player above a lowered limit must be rejected");
        }

        String config = Files.readString(root.resolve(PACKAGE_PATH + "PlayerStationLimitConfig.java"));
        require(config.contains(".defineInRange(\"maxPlayerDispatchStations\", 0, 0, Integer.MAX_VALUE)"),
                "station limit config must default to unlimited and reject negative values");
        String configs = Files.readString(root.resolve(
                PACKAGE_PATH + "infrastructure/config/ModConfigs.java"));
        require(configs.contains("create_aerofreight-player-station-limit-common.toml"),
                "station limit config must be registered in the shared config directory");
        String data = Files.readString(root.resolve(PACKAGE_PATH + "PlayerStationData.java"));
        require(data.contains("for (ServerLevel level : server.getAllLevels())")
                        && data.contains("PlayerStationLimitPolicy.canRegister"),
                "station counts must cover every dimension and use the tested policy");
        String block = Files.readString(root.resolve(PACKAGE_PATH + "block/PlayerDispatchStationBlock.java"));
        int check = block.indexOf("PlayerStationData.canRegisterStation");
        int rejection = block.indexOf("return null;", check);
        require(check >= 0 && rejection > check,
                "the block must reject placement before a station core is consumed");
        String zh = Files.readString(root.resolve("src/main/resources/assets/create_aerofreight/lang/zh_cn.json"));
        require(zh.contains("\"message.create_aerofreight.player_station_limit_reached\": \"玩家配送站核心数量已达上限\""),
                "the configured rejection must use the requested Chinese message");
        System.out.println("玩家配送站上限回归通过：默认无限制、边界拒绝、跨维度统计和提示均有效。");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
