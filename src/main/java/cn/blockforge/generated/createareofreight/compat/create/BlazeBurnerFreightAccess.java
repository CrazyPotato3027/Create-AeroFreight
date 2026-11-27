// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.create;

/**
 * 货运清单对 Create 烈焰人燃烧室的最小兼容接口。
 *
 * <p>该接口由可选的 Mixin 注入到 Create 的燃烧室方块实体，业务代码不直接依赖
 * Create 的类名，便于在 Create 更新时集中调整兼容层。</p>
 */
public interface BlazeBurnerFreightAccess {
    /** 独立于 Create stockKeeper 的货运管理器标记。 */
    String FREIGHT_MANAGER_TAG = "freightmanager";
    /** 旧版本标记，仅用于读取已有存档。 */
    String LEGACY_MANIFEST_KEEPER_TAG = "CreateAeroFreightManifestKeeper";

    boolean createAeroFreight$isManifestKeeper();

    void createAeroFreight$setManifestKeeper(boolean enabled);
}
