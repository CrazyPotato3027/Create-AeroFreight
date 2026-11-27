// SPDX-License-Identifier: MPL-2.0

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 回归：运行时只识别 Sable 物理货柜，不得恢复旧版静态方块阵列扫描。 */
public final class StaticCargoCompatibilityRegression {
    private StaticCargoCompatibilityRegression() {
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String station = read(root,
                "src/main/java/cn/blockforge/generated/createareofreight/block/DispatchStationBlock.java");
        String physical = read(root,
                "src/main/java/cn/blockforge/generated/createareofreight/application/cargo/PhysicalCargoService.java");

        require(station.contains("PhysicalCargoService PHYSICAL_CARGO")
                        && station.contains("PHYSICAL_CARGO.occupiedPlatforms")
                        && station.contains("PHYSICAL_CARGO.removeForDelivery"),
                "station order flow must delegate cargo runtime work to the physical cargo service");
        require(!station.contains("findCargo(")
                        && !station.contains("matchesCargo(")
                        && !station.contains("clearCargoStructure(")
                        && !station.contains("isLegacyCargoBlock(")
                        && !station.contains("hasFreightPlatform("),
                "legacy static cargo discovery and world-block deletion must remain removed");
        require(!station.contains("CargoServices.specifications().recognizes")
                        && !station.contains("resolveOrLegacy(width, height, length)"),
                "station runtime must not recognize a cargo by scanning registered shell or core blocks");
        require(physical.contains("SubLevelContainer.getContainer(level)")
                        && physical.contains("GeneratedModOrderId")
                        && physical.contains("CargoIndexService.locate")
                        && physical.contains("rawUuid == null || rawUuid.isBlank()"),
                "cargo detection and location must require a Sable UUID and order-marked sublevel");
        require(!physical.contains("removeBlock(")
                        && !physical.contains("CargoServices")
                        && !physical.contains("CARGO_FRAME"),
                "physical cargo lifecycle must never delete a guessed static block cuboid");
        System.out.println("静态货柜兼容移除回归通过：平台、交货、定位和删除只处理带 UUID 的 Sable 物理货柜。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(relative), StandardCharsets.UTF_8);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
