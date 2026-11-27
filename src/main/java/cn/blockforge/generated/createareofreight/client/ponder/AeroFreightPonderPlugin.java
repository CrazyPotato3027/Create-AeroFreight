// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ponder;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.infrastructure.ponder.AllCreatePonderTags;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

import java.util.HashSet;
import java.util.Set;

/** Registers the in-game Ponder tutorials for the freight workflow. */
public final class AeroFreightPonderPlugin implements PonderPlugin {
    public static final ResourceLocation FREIGHT_LOGISTICS = id("freight_logistics");

    @Override
    public String getModId() {
        return GeneratedMod.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        PonderSceneRegistrationHelper<ItemLike> items = helper.withKeyFunction(
                item -> BuiltInRegistries.ITEM.getKey(item.asItem()));

        items.forComponents(
                        GeneratedMod.DISPATCH_STATION.get(),
                        GeneratedMod.FREIGHT_PLATFORM.get(),
                        GeneratedMod.NORMAL_ORDER_TICKET.get())
                .addStoryBoard("tutorials/station_basics", AeroFreightPonderScenes::stationBasics,
                        FREIGHT_LOGISTICS);

        items.forComponents(
                        GeneratedMod.FREIGHT_PLATFORM.get(),
                        GeneratedMod.FREIGHT_COMPASS.get())
                .addStoryBoard("tutorials/cargo_transport", AeroFreightPonderScenes::cargoTransport,
                        FREIGHT_LOGISTICS);

        items.forComponents(GeneratedMod.FREIGHT_DOCKING_INTERFACE.get())
                .addStoryBoard("tutorials/docking_interface", AeroFreightPonderScenes::dockingInterface,
                        FREIGHT_LOGISTICS);

        items.forComponents(GeneratedMod.MODIFIER_ORDER_TICKET.get())
                .addStoryBoard("tutorials/modifier_orders", AeroFreightPonderScenes::modifierOrders,
                        FREIGHT_LOGISTICS);

        items.forComponents(
                        GeneratedMod.PLAYER_DISPATCH_STATION.get(),
                        GeneratedMod.SPECIAL_ORDER_TICKET.get(),
                        GeneratedMod.FRIENDSHIP_CARD.get())
                .addStoryBoard("tutorials/player_station", AeroFreightPonderScenes::playerStation,
                        FREIGHT_LOGISTICS);

        items.forComponents(GeneratedMod.ROUTE_DISPATCH_STATION.get(), GeneratedMod.PLAYER_DEDICATED_LINE_STATION.get())
                .addStoryBoard("tutorials/dedicated_line_station", AeroFreightPonderScenes::dedicatedLineStation,
                        FREIGHT_LOGISTICS);

        items.forComponents(GeneratedMod.FREIGHT_MANIFEST.get())
                .addStoryBoard("tutorials/manifest_burner", AeroFreightPonderScenes::manifestBurner,
                        FREIGHT_LOGISTICS);

        items.forComponents(GeneratedMod.PACKING_MACHINE.get())
                .addStoryBoard("tutorials/packing_machine", AeroFreightPonderScenes::packingMachine,
                        FREIGHT_LOGISTICS);

        items.forComponents(GeneratedMod.ORDER_MACHINE.get())
                .addStoryBoard("tutorials/order_machine", AeroFreightPonderScenes::orderMachine,
                        FREIGHT_LOGISTICS);

        items.forComponents(GeneratedMod.FREIGHT_TRANSMITTER.get())
                .addStoryBoard("tutorials/freight_transmitter", AeroFreightDeviceScenes::freightTransmitter,
                        FREIGHT_LOGISTICS);

        items.forComponents(GeneratedMod.FREIGHT_RECEIVER.get())
                .addStoryBoard("tutorials/freight_receiver", AeroFreightDeviceScenes::freightReceiver,
                        FREIGHT_LOGISTICS);
        items.forComponents(GeneratedMod.FREIGHT_CAGE.get())
                .addStoryBoard("tutorials/freight_cage", AeroFreightHandlingScenes::freightCage, FREIGHT_LOGISTICS);
        items.forComponents(GeneratedMod.FREIGHT_CAGE_CATCHER.get())
                .addStoryBoard("tutorials/freight_cage_catcher", AeroFreightHandlingScenes::freightCageCatcher, FREIGHT_LOGISTICS);
        items.forComponents(GeneratedMod.NAVIGATION_CHAMBER.get())
                .addStoryBoard("tutorials/navigation_chamber", AeroFreightHandlingScenes::navigationChamber, FREIGHT_LOGISTICS);
        items.forComponents(PrivateRedstone.TERMINAL_ITEM.get(), PrivateRedstone.CONTROLLER.get(),
                        PrivateRedstone.TYPEWRITER_ITEM.get(), PrivateRedstone.DIRECTIONAL_ITEM.get(),
                        PrivateRedstone.MODULATING_ITEM.get())
                .addStoryBoard("tutorials/private_redstone", AeroFreightDeviceScenes::privateRedstone,
                        FREIGHT_LOGISTICS);

        items.forComponents(GeneratedMod.PHYSICS_TRACTOR.get())
                .addStoryBoard("tutorials/physics_tractor", AeroFreightDeviceScenes::physicsTractor,
                        FREIGHT_LOGISTICS)
                .addStoryBoard("tutorials/traction_anchor", AeroFreightDeviceScenes::tractionAnchor,
                        FREIGHT_LOGISTICS);

        items.forComponents(GeneratedMod.TRACTION_ANCHOR.get())
                .addStoryBoard("tutorials/traction_anchor", AeroFreightDeviceScenes::tractionAnchor,
                        FREIGHT_LOGISTICS)
                .addStoryBoard("tutorials/physics_tractor", AeroFreightDeviceScenes::physicsTractor,
                        FREIGHT_LOGISTICS);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.registerTag(FREIGHT_LOGISTICS)
                .title("Aero Freight Logistics")
                .description("Orders, cargo handling, stations and docking")
                .item(GeneratedMod.FREIGHT_DOCKING_INTERFACE.get())
                .addToIndex()
                .register();

        PonderTagRegistrationHelper<ItemLike> items = helper.withKeyFunction(
                item -> BuiltInRegistries.ITEM.getKey(item.asItem()));
        items.addToTag(FREIGHT_LOGISTICS)
                .add(GeneratedMod.DISPATCH_STATION.get())
                .add(GeneratedMod.FREIGHT_PLATFORM.get())
                .add(GeneratedMod.PLAYER_DISPATCH_STATION.get())
                .add(GeneratedMod.ROUTE_DISPATCH_STATION.get())
                .add(GeneratedMod.PLAYER_DEDICATED_LINE_STATION.get())
                .add(GeneratedMod.FREIGHT_DOCKING_INTERFACE.get())
                .add(GeneratedMod.PACKING_MACHINE.get())
                .add(GeneratedMod.ORDER_MACHINE.get())
                .add(GeneratedMod.NORMAL_ORDER_TICKET.get())
                .add(GeneratedMod.SPECIAL_ORDER_TICKET.get())
                .add(GeneratedMod.MODIFIER_ORDER_TICKET.get())
                .add(GeneratedMod.FREIGHT_MANIFEST.get())
                .add(GeneratedMod.FREIGHT_COMPASS.get())
                .add(GeneratedMod.FRIENDSHIP_CARD.get())
                .add(GeneratedMod.FREIGHT_TRANSMITTER.get())
                .add(GeneratedMod.FREIGHT_RECEIVER.get())
                .add(GeneratedMod.FREIGHT_CAGE.get())
                .add(GeneratedMod.FREIGHT_CAGE_CATCHER.get())
                .add(GeneratedMod.NAVIGATION_CHAMBER.get())
                .add(PrivateRedstone.TERMINAL_ITEM.get())
                .add(PrivateRedstone.CONTROLLER.get())
                .add(PrivateRedstone.TYPEWRITER_ITEM.get())
                .add(PrivateRedstone.DIRECTIONAL_ITEM.get())
                .add(PrivateRedstone.MODULATING_ITEM.get())
                .add(GeneratedMod.PHYSICS_TRACTOR.get())
                .add(GeneratedMod.TRACTION_ANCHOR.get());
        addCompatibleDisplaySources(items);
    }

    private static void addCompatibleDisplaySources(PonderTagRegistrationHelper<ItemLike> items) {
        Set<Block> blockEntitySources = new HashSet<>();
        for (var type : BuiltInRegistries.BLOCK_ENTITY_TYPE) {
            if (!DisplaySource.BY_BLOCK_ENTITY.get(type).isEmpty()) blockEntitySources.addAll(type.getValidBlocks());
        }

        var tag = items.addToTag(AllCreatePonderTags.DISPLAY_SOURCES);
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!GeneratedMod.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(block).getNamespace())
                    || block.asItem() == Items.AIR) continue;
            if (blockEntitySources.contains(block) || !DisplaySource.BY_BLOCK.get(block).isEmpty()) tag.add(block);
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, path);
    }
}
