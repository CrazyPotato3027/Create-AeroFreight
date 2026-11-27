// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.common.ModConfigSpec;

/** 货运玩法通用配置，文件为 config/CreateAeroFreight/create_aerofreight-common.toml。 */
public final class FreightGameplayConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue MAX_ACTIVE_ORDERS;
    public static final ModConfigSpec.IntValue REPEAT_DESTINATION_CHANCE_PERCENT;
    public static final ModConfigSpec.IntValue MAX_ROUTES_PER_PLAYER;
    public static final ModConfigSpec.IntValue ROUTE_MIN_LEG_DISTANCE;
    public static final ModConfigSpec.IntValue ROUTE_MAX_LEG_DISTANCE;
    public static final ModConfigSpec.IntValue ROUTE_MAX_TOTAL_DISTANCE;
    public static final ModConfigSpec.IntValue MAX_ROUTE_ORDERS_PER_DIRECTION;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> ROUTE_ORDERS;
    private static final ModConfigSpec.BooleanValue GENERATE_WILD_DISPATCH_STATIONS;
    private static final ModConfigSpec.IntValue CAGE_CATCHER_RANGE;
    private static final ModConfigSpec.DoubleValue CAGE_CATCHER_MIN_THRESHOLD;
    private static final ModConfigSpec.IntValue CAGE_CATCHER_HEALTH_PERCENT;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        MAX_ACTIVE_ORDERS = builder.comment(
                        "每名玩家允许同时持有的进行中订单数量。",
                        "修改后只影响新的接单校验；已经存在的订单不会被自动删除。",
                        "示例：maxActiveOrders = 20 表示每名玩家最多同时承接 20 份尚未完成的订单。",
                        "有效范围：1 到 512。")
                .defineInRange("maxActiveOrders", 100, 1, 512);
        REPEAT_DESTINATION_CHANCE_PERCENT = builder.comment(
                        "野外配送站与玩家配送站刷新新订单时，目的地沿用上一份订单目的地的概率（百分比）。",
                        "默认 50 表示满足沿用条件时，有一半概率选择上一份订单的目的地。",
                        "好友订单不受此规则影响，仍按友谊卡好友权重独立决定目的地。",
                        "上一目的地仍可选且连续选中少于 3 次时，按此概率沿用。达到 3 次后优先排除该站，仅剩该站时仍可刷新订单。",
                        "示例：repeatDestinationChancePercent = 25 表示满足沿用条件时，有四分之一概率沿用上一目的地。",
                        "有效范围：0 到 100。0 表示从不沿用，100 表示满足沿用条件时必定沿用。")
                .defineInRange("repeatDestinationChancePercent", 50, 0, 100);
        GENERATE_WILD_DISPATCH_STATIONS = builder.comment(
                        "是否允许野外配送站结构随世界自然生成，包括使用本模组野外配送站结构类型的数据包。",
                        "true（默认）：允许自然生成。false：关闭本模组两种野外配送站结构类型的自然生成及其提前发单。",
                        "其他结构类型的站点继续按自身规则生成，符合条件时仍可提前发单。",
                        "已有站点和已有订单保留。修改后需重启游戏或服务端。")
                .gameRestart()
                .define("generateWildDispatchStations", true);
        MAX_ROUTES_PER_PLAYER = builder.comment("每名玩家可创建的专线总数，跨维度统计。")
                .defineInRange("maxRoutesPerPlayer", 4, 1, 64);
        ROUTE_MIN_LEG_DISTANCE = builder.comment("专线相邻站点的最短水平距离（格，含边界）。")
                .defineInRange("routeMinLegDistance", 128, 0, 60000000);
        ROUTE_MAX_LEG_DISTANCE = builder.comment("专线相邻站点的最长水平距离（格，含边界）。")
                .defineInRange("routeMaxLegDistance", 4096, 1, 60000000);
        ROUTE_MAX_TOTAL_DISTANCE = builder.comment("所有相邻站点距离的单程总和上限（格）。0 表示不限。")
                .defineInRange("routeMaxTotalDistance", 0, 0, Integer.MAX_VALUE);
        MAX_ROUTE_ORDERS_PER_DIRECTION = builder.comment("每站每条专线的去程、返程待接订单各自的上限。")
                .defineInRange("maxRouteOrdersPerDirection", 8, 1, 32);
        ROUTE_ORDERS = builder.comment("专线订单模板池。补充待接订单时按符合条件的模板权重随机抽选。")
                .defineListAllowEmpty("routeOrders", () -> java.util.List.of(
                        "route_standard|cargo=random|size=1x1x1|type=normal|chance=1.0"),
                        value -> value instanceof String);
        builder.push("freightCageCatcher");
        CAGE_CATCHER_RANGE = builder.comment("货笼捕获器搜索笼顶上方的高度（格）。水平范围与笼顶一致。")
                .defineInRange("searchHeight", 2, 1, 16);
        CAGE_CATCHER_MIN_THRESHOLD = builder.comment("最低捕获生命值门槛，1 点生命值等于半颗心。",
                        "当前生命值小于或等于此值与最大生命值百分比门槛中较高的一项时，可以捕获。")
                .defineInRange("minimumHealthThreshold", 2.0, 0.0, 2048.0);
        CAGE_CATCHER_HEALTH_PERCENT = builder.comment("按目标最大生命值计算的捕获门槛百分比。")
                .defineInRange("maximumHealthThresholdPercent", 20, 0, 100);
        builder.pop();
        SPEC = builder.build();
    }

    private FreightGameplayConfig() {
    }

    public static int maxActiveOrders() {
        return MAX_ACTIVE_ORDERS.get();
    }

    public static int routeSetting(ModConfigSpec.IntValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    public static int cageCatcherSearchHeight() {
        return CAGE_CATCHER_RANGE.get();
    }

    public static float cageCatcherHealthThreshold(float maxHealth) {
        return (float) Math.max(CAGE_CATCHER_MIN_THRESHOLD.get(), maxHealth * (CAGE_CATCHER_HEALTH_PERCENT.get() / 100.0));
    }

    public static boolean generateWildDispatchStations() {
        return SPEC.isLoaded() ? GENERATE_WILD_DISPATCH_STATIONS.get() : GENERATE_WILD_DISPATCH_STATIONS.getDefault();
    }

    public static boolean blocksNaturalStationGeneration(Structure structure) {
        return (structure instanceof FreightStationDefaultStructure || structure instanceof FreightStationStructure)
                && !generateWildDispatchStations();
    }

    /** 配置可能被外部改写，这里再做一次 0 到 100 的钳制。 */
    public static int repeatDestinationChancePercent() {
        return Math.max(0, Math.min(100, REPEAT_DESTINATION_CHANCE_PERCENT.get()));
    }
}
