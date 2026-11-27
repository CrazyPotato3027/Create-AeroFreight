// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.neoforged.neoforge.common.ModConfigSpec;

/** 每名玩家可放置并绑定的玩家配送站核心数量限制。 */
public final class PlayerStationLimitConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue MAX_PLAYER_DISPATCH_STATIONS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        MAX_PLAYER_DISPATCH_STATIONS = builder
                .comment(
                        "每名玩家可放置并绑定的玩家配送站核心数量。0 表示不限制。",
                        "示例：maxPlayerDispatchStations = 3 表示同一玩家最多拥有 3 个已绑定的玩家配送站核心。",
                        "达到上限后不能继续放置并绑定新核心；拆除自己的一个现有核心后可再次放置。",
                        "修改为更小的数值不会自动拆除已经存在的配送站，只会限制后续放置。")
                .defineInRange("maxPlayerDispatchStations", 0, 0, Integer.MAX_VALUE);
        SPEC = builder.build();
    }

    private PlayerStationLimitConfig() {}

    public static int maxPlayerDispatchStations() {
        return MAX_PLAYER_DISPATCH_STATIONS.get();
    }
}
