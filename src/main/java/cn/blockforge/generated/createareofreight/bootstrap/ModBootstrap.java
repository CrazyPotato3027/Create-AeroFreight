// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.bootstrap;

import cn.blockforge.generated.createareofreight.block.FreightCageBlock;
import cn.blockforge.generated.createareofreight.infrastructure.config.ModConfigs;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightAdvancements;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.ModCapabilities;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.ModNetwork;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightRadioNetwork;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightRadioRuntime;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstonePackets;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.ServerEvents;
import cn.blockforge.generated.createareofreight.registry.ModRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.common.NeoForge;

/** 唯一的启动组合入口；在这里连接配置、注册表和 NeoForge 事件适配器。 */
public final class ModBootstrap {
    private ModBootstrap() {}

    public static void initialize(IEventBus modBus, ModContainer modContainer) {
        cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.migrateConfig(
                net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get());
        ModConfigs.register(modBus, modContainer);
        ModRegistries.register(modBus);
        FreightAdvancements.register(modBus, NeoForge.EVENT_BUS);
        cn.blockforge.generated.createareofreight.CargoIndexService.initializeTicketCompatibility();
        cn.blockforge.generated.createareofreight.infrastructure.neoforge.StationDisplaySources.register(modBus);
        cn.blockforge.generated.createareofreight.infrastructure.neoforge.TractorDisplaySources.register(modBus);
        ModCapabilities.register(modBus);
        ModNetwork.register(modBus);
        FreightRadioNetwork.register(modBus);
        FreightRadioRuntime.register(modBus, NeoForge.EVENT_BUS);
        FreightCageBlock.registerHooks(modBus, NeoForge.EVENT_BUS);
        PrivateRedstonePackets.register(modBus, NeoForge.EVENT_BUS);
        ServerEvents.register(NeoForge.EVENT_BUS);
        cn.blockforge.generated.createareofreight.infrastructure.neoforge.TractorRuntime.register(NeoForge.EVENT_BUS);
    }
}
