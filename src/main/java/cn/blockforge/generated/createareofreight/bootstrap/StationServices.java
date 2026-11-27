// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.bootstrap;

import cn.blockforge.generated.createareofreight.application.station.DefaultStationRegistrationService;
import cn.blockforge.generated.createareofreight.application.station.StationDataRepository;
import cn.blockforge.generated.createareofreight.application.station.StationRegistrationService;
import cn.blockforge.generated.createareofreight.application.station.structure.DefaultStationStructureCatalog;
import cn.blockforge.generated.createareofreight.application.station.structure.StationStructureCatalog;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.TemplateFreightStationVariant;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.SavedDataStationRepository;

/** 站点模块的组合入口，集中选择基础设施实现。 */
public final class StationServices {
    private static final StationDataRepository DATA = new SavedDataStationRepository();
    private static final StationRegistrationService REGISTRATIONS =
            new DefaultStationRegistrationService(DATA);
    private static final StationStructureCatalog STRUCTURES = createStructures();

    private StationServices() {}

    public static StationDataRepository data() {
        return DATA;
    }

    public static StationRegistrationService registrations() {
        return REGISTRATIONS;
    }

    public static StationStructureCatalog structures() {
        return STRUCTURES;
    }

    private static StationStructureCatalog createStructures() {
        StationStructureCatalog structures = new DefaultStationStructureCatalog();
        structures.register(new TemplateFreightStationVariant());
        return structures;
    }
}
