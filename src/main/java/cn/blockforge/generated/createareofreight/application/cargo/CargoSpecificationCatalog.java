// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.cargo;

import cn.blockforge.generated.createareofreight.api.cargo.CargoSpecification;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Optional;

/** 货物规格目录；业务代码通过尺寸或稳定 ID 查询，不依赖具体方块常量。 */
public interface CargoSpecificationCatalog {
    void register(CargoSpecification specification);

    Optional<CargoSpecification> find(ResourceLocation id);

    Optional<CargoSpecification> find(int width, int height, int length);

    /** 精确尺寸不存在时按旧版宽度规则回退，保证旧配置和存档仍能生成货物。 */
    CargoSpecification resolveOrLegacy(int width, int height, int length);

    List<CargoSpecification> specifications();

    List<CargoSpecification> randomOrderSpecifications();

    boolean recognizes(Block block);
}
