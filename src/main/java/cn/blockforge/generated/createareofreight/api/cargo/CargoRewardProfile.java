// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.cargo;

/**
 * 根据货物外接长方体规格推导默认订单重量和奖励规模。
 *
 * <p>内置四种规格保持历史数值；未注册的自定义 NBT 使用体积插值，避免大于三格宽的货物
 * 退回最小奖励。扩展模组仍可在 {@link CargoSpecification} 中显式覆盖奖励单位和特殊奖励数量。
 */
public record CargoRewardProfile(int orderWeight, int rewardUnitScale, int specialtyDrawCount) {
    public static final int MAX_ORDER_WEIGHT = 100;
    public static final int MAX_REWARD_UNIT_SCALE = 4_096;

    public CargoRewardProfile {
        if (orderWeight < 1) throw new IllegalArgumentException("orderWeight 必须大于零");
        if (rewardUnitScale < 1) throw new IllegalArgumentException("rewardUnitScale 必须大于零");
        if (specialtyDrawCount < 1) throw new IllegalArgumentException("specialtyDrawCount 必须大于零");
    }

    public static CargoRewardProfile forDimensions(int width, int height, int length) {
        validateDimension("width", width);
        validateDimension("height", height);
        validateDimension("length", length);

        if (width == 1 && height == 1 && length == 1) return new CargoRewardProfile(1, 1, 1);
        if (width == 2 && height == 2 && length == 3) return new CargoRewardProfile(2, 5, 2);
        if (width == 3 && height == 3 && length == 5) return new CargoRewardProfile(3, 10, 3);
        if (width == 3 && height == 3 && length == 11) return new CargoRewardProfile(3, 20, 4);

        double volume = (double) width * height * length;
        int weight = Math.min(MAX_ORDER_WEIGHT, Math.max(1, (int) Math.ceil(Math.cbrt(volume))));
        int unitScale = rewardUnitScale(volume);
        int draws = unitScale <= 1 ? 1 : unitScale <= 5 ? 2 : unitScale <= 10 ? 3 : 4;
        return new CargoRewardProfile(weight, unitScale, draws);
    }

    private static int rewardUnitScale(double volume) {
        double scale;
        if (volume <= 12.0D) {
            scale = interpolate(volume, 1.0D, 1.0D, 12.0D, 5.0D);
        } else if (volume <= 45.0D) {
            scale = interpolate(volume, 12.0D, 5.0D, 45.0D, 10.0D);
        } else if (volume <= 99.0D) {
            scale = interpolate(volume, 45.0D, 10.0D, 99.0D, 20.0D);
        } else {
            scale = volume * 20.0D / 99.0D;
        }
        if (!Double.isFinite(scale) || scale >= MAX_REWARD_UNIT_SCALE) return MAX_REWARD_UNIT_SCALE;
        return Math.max(1, (int) Math.ceil(scale));
    }

    private static double interpolate(double value, double lowerValue, double lowerScale,
                                      double upperValue, double upperScale) {
        double progress = (value - lowerValue) / (upperValue - lowerValue);
        return lowerScale + progress * (upperScale - lowerScale);
    }

    private static void validateDimension(String name, int value) {
        if (value < 1) throw new IllegalArgumentException(name + " 必须大于零");
    }
}
