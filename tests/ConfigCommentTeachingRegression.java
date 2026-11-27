// SPDX-License-Identifier: MPL-2.0

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** 验证配置教学示例仍由 ModConfigSpec 注释生成，且覆盖所有用户可编辑配置。 */
public final class ConfigCommentTeachingRegression {
    private ConfigCommentTeachingRegression() {
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        Map<String, Integer> expectedExamples = new LinkedHashMap<>();
        expectedExamples.put("AcceptedOrderLifetimeConfig.java", 1);
        expectedExamples.put("FreightGameplayConfig.java", 2);
        expectedExamples.put("OrderDestinationDistanceConfig.java", 3);
        expectedExamples.put("FreightOrdersConfig.java", 3);
        expectedExamples.put("SpecialFreightOrdersConfig.java", 1);
        expectedExamples.put("PackingMachineConfig.java", 2);
        expectedExamples.put("OrderMachineConfig.java", 2);
        expectedExamples.put("PlayerStationLimitConfig.java", 1);
        expectedExamples.put("WildStationStructureConfig.java", 1);

        for (Map.Entry<String, Integer> expected : expectedExamples.entrySet()) {
            String source = read(root, expected.getKey());
            require(count(source, "\"示例：") >= expected.getValue(),
                    expected.getKey() + " 缺少配置示例");
            verifyExamplesAreComments(source, expected.getKey());
        }

        String rewards = Files.readString(root.resolve(
                "src/main/java/cn/blockforge/generated/createareofreight/infrastructure/config/RewardPoolFileConfig.java"),
                StandardCharsets.UTF_8);
        require(rewards.contains("kind=general 表示每个订单都会获得")
                        && rewards.contains("kind=pool 表示按几率权重抽取"),
                "独立奖励池文件必须保留格式教学注释");

        String orders = read(root, "FreightOrdersConfig.java");
        String specialOrders = read(root, "SpecialFreightOrdersConfig.java");
        require(orders.contains("作为 orders 列表中的一个带引号字符串")
                        && specialOrders.contains("坐标无效时不会生成订单"),
                "普通与特殊订单注释必须解释列表写法、固定目的地和无效模板行为");

        String structures = read(root, "WildStationStructureConfig.java");
        require(structures.contains("所有 chance 之和小于 1")
                        && structures.contains("连续平台区域最多识别 8 组")
                        && structures.contains("机械动力本身不会主动扫描此目录"),
                "野外站点注释必须解释概率、平台识别和 NBT 目录边界");

        System.out.println("配置注释教学回归通过：示例与解释均保持为 ModConfigSpec 注释。");
    }

    private static String read(Path root, String file) throws Exception {
        return Files.readString(root.resolve(
                "src/main/java/cn/blockforge/generated/createareofreight/" + file), StandardCharsets.UTF_8);
    }

    private static void verifyExamplesAreComments(String source, String file) {
        int index = 0;
        while ((index = source.indexOf("\"示例：", index)) >= 0) {
            int commentStart = source.lastIndexOf(".comment(", index);
            int definition = source.indexOf(".define", index);
            require(commentStart >= 0 && definition > index,
                    file + " 的示例必须位于 builder.comment(...) 内");
            index += 4;
        }
    }

    private static int count(String text, String needle) {
        int result = 0;
        for (int index = 0; (index = text.indexOf(needle, index)) >= 0; index += needle.length()) result++;
        return result;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
