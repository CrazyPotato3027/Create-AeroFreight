// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.NavigationChamberBlockEntity;
import cn.blockforge.generated.createareofreight.block.OrderMachineBlockEntity;
import cn.blockforge.generated.createareofreight.block.PackingMachineBlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** NeoForge 方块能力适配器。 */
public final class ModCapabilities {
    private ModCapabilities() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(ModCapabilities::onRegister);
    }

    private static void onRegister(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, blockEntity, context) ->
                        blockEntity instanceof PackingMachineBlockEntity machine ? machine.itemHandler() : null,
                GeneratedMod.PACKING_MACHINE.get());
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, blockEntity, context) ->
                        blockEntity instanceof OrderMachineBlockEntity machine ? machine.itemHandler() : null,
                GeneratedMod.ORDER_MACHINE.get());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, GeneratedMod.NAVIGATION_CHAMBER_BE.get(),
                NavigationChamberBlockEntity::itemHandler);
    }
}
