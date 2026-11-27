// SPDX-License-Identifier: MPL-2.0

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 保护接单前的 Sable 空间检测以及订单保留顺序。 */
public final class CargoGenerationSpaceRegression {
    private CargoGenerationSpaceRegression() {
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String wild = read(root,
                "src/main/java/cn/blockforge/generated/createareofreight/block/DispatchStationBlock.java");
        String player = read(root,
                "src/main/java/cn/blockforge/generated/createareofreight/block/PlayerDispatchStationBlock.java");
        String physicalCargo = read(root,
                "src/main/java/cn/blockforge/generated/createareofreight/application/cargo/PhysicalCargoService.java");

        String physicalCheck = method(wild, "public static boolean isCargoPhysicalSpaceClear");
        require(physicalCheck.contains("container.queryIntersecting(cargoBounds)")
                        && !physicalCheck.contains("getAllSubLevels"),
                "空间检测必须查询候选包围盒的 Sable 空间桶，不能遍历全部物理体");
        require(physicalCheck.contains("origin.getX() + width - inset")
                        && physicalCheck.contains("origin.getY() + height - inset")
                        && physicalCheck.contains("origin.getZ() + length - inset"),
                "空间检测必须覆盖完整货柜体积并内收边界以允许相邻接触");
        String occupiedPlatforms = method(physicalCargo, "public Set<BlockPos> occupiedPlatforms");
        require(occupiedPlatforms.contains("container.queryIntersecting(platformQueryBounds(group))")
                        && occupiedPlatforms.contains("connectedPlatformGroups(targets)")
                        && !occupiedPlatforms.contains("getAllSubLevels"),
                "平台占用检测必须按连续平台组查询 Sable 空间索引，不能扫描当前维度的全部物理体");
        require(occupiedPlatforms.contains("GeneratedModOrderId")
                        && occupiedPlatforms.contains("coversPlatform(bounds, platform)"),
                "空间索引候选仍须经过订单货物身份和逐平台覆盖精确校验");

        String wildAccept = method(wild, "public static boolean acceptOrder");
        String wildAnimalAcceptance = method(wildAccept, "if (order.animalOrder())");
        String wildCargoAcceptance = wildAccept.replace(wildAnimalAcceptance, "");
        require(wildCargoAcceptance.contains("cargo_physical_space_occupied")
                        && wildCargoAcceptance.indexOf("cargo_physical_space_occupied") < wildCargoAcceptance.indexOf("placePrepared")
                        && wildCargoAcceptance.indexOf("placePrepared") < wildCargoAcceptance.indexOf("removeOrder"),
                "野外站必须在生成和移除订单前拒绝被物理体占用的空间");
        String playerAccept = method(player, "public static boolean acceptOrder");
        String destinationRejection = method(playerAccept, "if (!data.isOrderDestinationAvailable");
        require(destinationRejection.contains("return false;") && !destinationRejection.contains("placePrepared"),
                "失效目的地的清理分支必须终止接单，不能生成货物");
        String playerAnimalAcceptance = method(playerAccept, "if (selected.order().animalOrder())");
        String playerCargoAcceptance = playerAccept.replace(destinationRejection, "").replace(playerAnimalAcceptance, "");
        require(playerCargoAcceptance.contains("isCargoPhysicalSpaceClear")
                        && playerCargoAcceptance.indexOf("isCargoPhysicalSpaceClear") < playerCargoAcceptance.indexOf("placePrepared")
                        && playerCargoAcceptance.indexOf("placePrepared") < playerCargoAcceptance.indexOf("removeOrder"),
                "玩家站必须在生成和移除订单前拒绝被物理体占用的空间");
        require(wildAccept.contains("withStyle(ChatFormatting.RED)")
                        && playerAccept.contains("withStyle(ChatFormatting.RED)"),
                "物理空间占用提示必须使用红色文字");
        for (String animalAcceptance : new String[]{wildAnimalAcceptance, playerAnimalAcceptance}) {
            require(animalAcceptance.contains("acceptAnimalOrder") && !animalAcceptance.contains("placePrepared"),
                    "生物订单必须独立接取而不生成物理货柜");
        }
        System.out.println("Cargo generation space regression checks passed.");
    }

    private static String method(String source, String signature) {
        int start = source.indexOf(signature);
        require(start >= 0, "缺少方法: " + signature);
        int open = source.indexOf('{', start);
        int depth = 0;
        for (int index = open; index < source.length(); index++) {
            char value = source.charAt(index);
            if (value == '{') depth++;
            if (value == '}' && --depth == 0) return source.substring(start, index + 1);
        }
        throw new AssertionError("方法括号不完整: " + signature);
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(relative), StandardCharsets.UTF_8);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
