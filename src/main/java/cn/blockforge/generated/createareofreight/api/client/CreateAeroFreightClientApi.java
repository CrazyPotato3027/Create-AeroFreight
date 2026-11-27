// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.client;

import cn.blockforge.generated.createareofreight.client.StationGuiExtensions;
import net.minecraft.resources.ResourceLocation;

/**
 * 配送站 GUI 的客户端扩展入口。只能在物理客户端初始化期间调用。
 */
public final class CreateAeroFreightClientApi {
    private CreateAeroFreightClientApi() {}

    /** 注册有稳定 ID 的装饰绘制器；重复 ID 会立即报错。 */
    public static void registerStationGuiRenderer(ResourceLocation id, StationGuiLayer layer,
                                                  StationGuiRenderer renderer) {
        StationGuiExtensions.registerRenderer(id, layer, renderer);
    }

    /** 为订单类型、货物类型或奖励池登记一个 GUI sprite。 */
    public static void registerStationGuiIcon(StationGuiIconKind kind, String value,
                                              ResourceLocation sprite) {
        StationGuiExtensions.registerIcon(kind, value, sprite);
    }

    /**
     * 注册订单介绍显示样式。样式 ID 应使用调用方模组的命名空间，并与样板配置中的 layout 一致。
     * 重复 ID 或占用本模组内置 ID 会立即报错；客户端缺少对应样式时自动使用原生样式。
     */
    public static void registerOrderIntroductionLayout(ResourceLocation id,
                                                       OrderIntroductionLayoutRenderer renderer) {
        StationGuiExtensions.registerOrderIntroductionLayout(id, renderer);
    }
}
