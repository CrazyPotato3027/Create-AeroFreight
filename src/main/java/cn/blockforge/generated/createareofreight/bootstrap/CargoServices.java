// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.bootstrap;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.api.cargo.CargoSpecification;
import cn.blockforge.generated.createareofreight.application.cargo.CargoSpecificationCatalog;
import cn.blockforge.generated.createareofreight.application.cargo.DefaultCargoSpecificationCatalog;

import java.util.List;

/** 内置货物规格的组合入口；扩展模组可通过公共 API 向同一目录追加规格。 */
public final class CargoServices {
    private static final CargoSpecificationCatalog SPECIFICATIONS = createSpecifications();

    private CargoServices() {}

    public static CargoSpecificationCatalog specifications() {
        return SPECIFICATIONS;
    }

    private static CargoSpecificationCatalog createSpecifications() {
        CargoSpecificationCatalog catalog = new DefaultCargoSpecificationCatalog();
        catalog.register(new CargoSpecification(GeneratedMod.id("small"), 1, 1, 1,
                GeneratedMod.CARGO_SHELL_SMALL::get, GeneratedMod.CARGO_SHELL_SMALL::get,
                true, false, List.of(GeneratedMod.CARGO_CONTAINER_SMALL::get), 1, 1));
        catalog.register(new CargoSpecification(GeneratedMod.id("medium"), 2, 2, 3,
                GeneratedMod.CARGO_SHELL_MEDIUM::get, GeneratedMod.CARGO_SHELL_MEDIUM::get,
                true, false, List.of(GeneratedMod.CARGO_CONTAINER_MEDIUM::get), 5, 2));
        catalog.register(new CargoSpecification(GeneratedMod.id("large"), 3, 3, 5,
                GeneratedMod.CARGO_SHELL_LARGE::get, GeneratedMod.CARGO_SHELL_LARGE::get,
                true, false, List.of(GeneratedMod.CARGO_CONTAINER_LARGE::get), 10, 3));
        catalog.register(new CargoSpecification(GeneratedMod.id("docking"), 3, 3, 11,
                GeneratedMod.CARGO_SHELL_YELLOW::get, GeneratedMod.CARGO_SHELL_YELLOW::get,
                false, true, List.of(GeneratedMod.CARGO_CONTAINER_YELLOW::get), 20, 4));
        return catalog;
    }
}
