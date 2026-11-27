// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

/** 与游戏对象无关的玩家配送站数量规则，供业务代码和回归测试共用。 */
final class PlayerStationLimitPolicy {
    private PlayerStationLimitPolicy() {}

    static boolean canRegister(int currentStationCount, int configuredMaximum) {
        return configuredMaximum <= 0 || currentStationCount < configuredMaximum;
    }
}
