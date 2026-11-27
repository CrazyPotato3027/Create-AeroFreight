// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.api.cargo.CargoRewardProfile;

import java.nio.file.Files;
import java.nio.file.Path;

// Run after main classes are compiled: java -cp <main-classes> tests/CargoRewardScalingRegression.java .
/** 验证内置规格奖励不变，自定义 NBT 按三维体积缩放，并限制异常奖励数量。 */
public final class CargoRewardScalingRegression {
    private static final String ROOT = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);

        assertProfile(1, 1, 1, 1, 1, 1);
        assertProfile(2, 2, 3, 2, 5, 2);
        assertProfile(3, 3, 5, 3, 10, 3);
        assertProfile(3, 3, 11, 3, 20, 4);

        CargoRewardProfile custom = CargoRewardProfile.forDimensions(7, 5, 11);
        require(custom.orderWeight() == 8, "7x5x11 自定义货物应按三维规模获得重量 8");
        require(custom.rewardUnitScale() == 78, "7x5x11 自定义货物应按体积获得奖励单位 78");
        require(custom.specialtyDrawCount() == 4, "大型自定义货物应抽取四个特殊奖励槽位");

        CargoRewardProfile extreme = CargoRewardProfile.forDimensions(
                Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
        require(extreme.orderWeight() == CargoRewardProfile.MAX_ORDER_WEIGHT,
                "极端规格的订单重量必须封顶");
        require(extreme.rewardUnitScale() == CargoRewardProfile.MAX_REWARD_UNIT_SCALE,
                "极端规格的奖励单位必须封顶");

        String factory = read(root, "FreightOrderFactory.java");
        String rewards = read(root, "FreightRewards.java");
        String rules = read(root, "application/order/FreightOrderRules.java");
        require(factory.contains("CargoRewardProfile.forDimensions")
                        && !factory.contains("normalizedWidth == 3 ? 3")
                        && !factory.contains("width == 3 ? 3"),
                "玩家站与野外站订单必须共用三维奖励档位");
        require(rewards.contains("CargoRewardProfile.forDimensions(width, height, length)")
                        && rewards.contains("MAX_REWARD_ITEM_COUNT = RewardEntry.MAX_FIXED_COUNT")
                        && rewards.contains("positiveRewardCountCeil")
                        && rewards.contains("WeightedSelector.select(pool, RewardEntry::chanceWeight"),
                "奖励计算必须修复未知规格降级、数量回绕和权重求和溢出，并限制堆叠列表规模");
        require(rules.contains("scaledPayout(long base")
                        && rules.contains("Math.min(Integer.MAX_VALUE, value)"),
                "经验奖励计算必须使用长整数输入并饱和到整数上限");

        System.out.println("货物奖励倍率回归通过：内置规格保持不变，自定义 NBT 按体积缩放且异常数量受限。");
    }

    private static void assertProfile(int width, int height, int length,
                                      int weight, int unitScale, int draws) {
        CargoRewardProfile profile = CargoRewardProfile.forDimensions(width, height, length);
        require(profile.orderWeight() == weight, "订单重量不符：" + width + "x" + height + "x" + length);
        require(profile.rewardUnitScale() == unitScale, "奖励单位不符：" + width + "x" + height + "x" + length);
        require(profile.specialtyDrawCount() == draws, "特殊奖励数不符：" + width + "x" + height + "x" + length);
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(ROOT + relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
