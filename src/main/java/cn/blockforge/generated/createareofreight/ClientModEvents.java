// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.block.FreightRadioMenu;
import cn.blockforge.generated.createareofreight.block.NavigationChamberMenu;
import cn.blockforge.generated.createareofreight.block.PrivateRedstoneMenu;
import cn.blockforge.generated.createareofreight.client.DispatchStationScreen;
import cn.blockforge.generated.createareofreight.client.FreightRadioScreen;
import cn.blockforge.generated.createareofreight.client.FreightReceiverRangeScreen;
import cn.blockforge.generated.createareofreight.client.NavigationChamberRenderer;
import cn.blockforge.generated.createareofreight.client.NavigationChamberScreen;
import cn.blockforge.generated.createareofreight.client.CargoGeneratorScreen;
import cn.blockforge.generated.createareofreight.client.CargoLocateOutline;
import cn.blockforge.generated.createareofreight.client.CargoListScreen;
import cn.blockforge.generated.createareofreight.client.PackingMachineScreen;
import cn.blockforge.generated.createareofreight.client.OrderMachineScreen;
import cn.blockforge.generated.createareofreight.client.FreightManifestScreen;
import cn.blockforge.generated.createareofreight.client.PlayerDispatchStationScreen;
import cn.blockforge.generated.createareofreight.client.PlayerPlatformScreen;
import cn.blockforge.generated.createareofreight.client.ClientMapIntegrations;
import cn.blockforge.generated.createareofreight.client.MapSourceSettingsScreen;
import cn.blockforge.generated.createareofreight.client.BlazeBurnerFreightVisualRegistration;
import cn.blockforge.generated.createareofreight.client.CustomOrderTicketScreen;
import cn.blockforge.generated.createareofreight.client.ModifierOrderTicketScreen;
import cn.blockforge.generated.createareofreight.client.AdminOrderEditorScreen;
import cn.blockforge.generated.createareofreight.client.StationGuiExtensions;
import cn.blockforge.generated.createareofreight.client.PrivateControllerScreen;
import cn.blockforge.generated.createareofreight.client.PrivateModulatingScreen;
import cn.blockforge.generated.createareofreight.client.PrivateRedstoneControls;
import cn.blockforge.generated.createareofreight.client.PrivateTypewriterScreen;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import cn.blockforge.generated.createareofreight.client.ponder.AeroFreightPonderPlugin;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerMenu;
import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.screen.LinkedTypewriterMenuCommon;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
/** 客户端菜单与同步入口。 */
@EventBusSubscriber(modid = GeneratedMod.MOD_ID, value = Dist.CLIENT)
public final class ClientModEvents {
    static {
        cn.blockforge.generated.createareofreight.client.PhysicsTractorRenderer.initializeModels();
        cn.blockforge.generated.createareofreight.client.PrivateRedstoneRenderer.initializeModels();
        NavigationChamberRenderer.initializeModels();
    }
    private ClientModEvents() {
    }

    @SubscribeEvent
    public static void registerCageParticles(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        event.registerBlock(new cn.blockforge.generated.createareofreight.client.FreightCageParticles(), GeneratedMod.FREIGHT_CAGE.get());
    }

    @SubscribeEvent
    public static void registerTractorRenderer(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(GeneratedMod.PHYSICS_TRACTOR_BE.get(),
                cn.blockforge.generated.createareofreight.client.PhysicsTractorRenderer::new);
        event.registerBlockEntityRenderer(GeneratedMod.FREIGHT_CAGE_BE.get(),
                cn.blockforge.generated.createareofreight.client.FreightCageRenderer::new);
        event.registerBlockEntityRenderer(GeneratedMod.NAVIGATION_CHAMBER_BE.get(), context -> new NavigationChamberRenderer());
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        PrivateRedstoneControls.setup();
        event.<PrivateRedstoneMenu, PrivateModulatingScreen>register(PrivateRedstone.MENU.get(),
                (menu, inventory, title) -> new PrivateModulatingScreen(menu, title));
        event.<LinkedControllerMenu, PrivateControllerScreen>register(PrivateRedstone.CONTROLLER_MENU.get(),
                PrivateControllerScreen::new);
        event.<LinkedTypewriterMenuCommon, PrivateTypewriterScreen>register(PrivateRedstone.TYPEWRITER_MENU.get(),
                PrivateTypewriterScreen::new);
        FreightRadioScreen.registerNetworkHandlers();
        event.register(GeneratedMod.FREIGHT_RADIO_MENU.get(),
                (FreightRadioMenu menu, Inventory inventory, Component title) -> (Screen & MenuAccess<FreightRadioMenu>)
                        (menu.transmitter() ? new FreightRadioScreen(menu, inventory, title) : new FreightReceiverRangeScreen(menu)));
        event.<NavigationChamberMenu, NavigationChamberScreen>register(GeneratedMod.NAVIGATION_CHAMBER_MENU.get(),
                (menu, inventory, title) -> new NavigationChamberScreen(menu));
        StationStatisticsPayload.setClientHandler(cn.blockforge.generated.createareofreight.client.StationStatisticsClient::accept);
        RewardDetailsPayload.setClientHandler(payload -> {
            if (Minecraft.getInstance().screen instanceof cn.blockforge.generated.createareofreight.client.CursorPreservingContainerScreen<?> screen)
                screen.onRewardDetails(payload);
        });
        RewardImportResultPayload.setClientHandler(payload -> {
            if (Minecraft.getInstance().screen instanceof AdminOrderEditorScreen screen)
                screen.onRewardImport(payload);
        });
        ReturnOrderOriginsPayload.setClientHandler(payload -> {
            var player = Minecraft.getInstance().player;
            if (player == null || player.containerMenu.containerId != payload.containerId()) return;
            if (player.containerMenu instanceof cn.blockforge.generated.createareofreight.block.DispatchStationMenu menu
                    && menu.stationPos().equals(payload.stationPos())) {
                menu.updateReturnOrderOrigins(payload.origins());
            } else if (player.containerMenu instanceof cn.blockforge.generated.createareofreight.block.PlayerDispatchStationMenu menu
                    && menu.stationPos().equals(payload.stationPos())) {
                menu.updateReturnOrderOrigins(payload.origins());
            }
        });
        DisplayConfigSyncPayload.setClientHandler(cn.blockforge.generated.createareofreight.client.ServerDisplayState::accept);
        CargoLocateHighlightPayload.setClientHandler(CargoLocateOutline::accept);
        PlayerPlatformSyncPayload.setClientHandler(payload -> Minecraft.getInstance().execute(() -> {
            if (Minecraft.getInstance().screen instanceof PlayerPlatformScreen screen) {
                screen.onPlatformSync(payload);
            }
        }));
        PlayerStationAnnouncementResultPayload.setClientHandler(payload -> Minecraft.getInstance().execute(() -> {
            if (Minecraft.getInstance().screen instanceof PlayerPlatformScreen screen) {
                screen.onAnnouncementResult(payload);
            }
        }));
        PlayerOrderSyncPayload.setClientHandler(payload -> Minecraft.getInstance().execute(() -> {
            if (Minecraft.getInstance().screen instanceof PlayerDispatchStationScreen screen) {
                screen.onOrderSync(payload);
            }
        }));
        WaypointSyncPayload.setClientHandler(payload -> Minecraft.getInstance().execute(() ->
                ClientMapIntegrations.applyWaypoint(payload)));
        event.register(GeneratedMod.DISPATCH_STATION_MENU.get(), DispatchStationScreen::new);
        event.register(GeneratedMod.FREIGHT_MANIFEST_MENU.get(), FreightManifestScreen::new);
        event.register(GeneratedMod.CUSTOM_ORDER_TICKET_MENU.get(), CustomOrderTicketScreen::new);
        event.register(GeneratedMod.MODIFIER_ORDER_TICKET_MENU.get(), ModifierOrderTicketScreen::new);
        event.register(GeneratedMod.CARGO_LIST_MENU.get(), CargoListScreen::new);
        event.register(GeneratedMod.PLAYER_DISPATCH_STATION_MENU.get(), PlayerDispatchStationScreen::new);
        event.register(GeneratedMod.ROUTE_DISPATCH_STATION_MENU.get(),
                cn.blockforge.generated.createareofreight.client.RouteDispatchStationScreen::new);
        event.register(GeneratedMod.PLAYER_PLATFORM_MENU.get(), PlayerPlatformScreen::new);
        event.register(GeneratedMod.CARGO_GENERATOR_MENU.get(), CargoGeneratorScreen::new);
        event.register(GeneratedMod.PACKING_MACHINE_MENU.get(), PackingMachineScreen::new);
        event.register(GeneratedMod.ORDER_MACHINE_MENU.get(), OrderMachineScreen::new);
        event.register(GeneratedMod.ADMIN_ORDER_EDITOR_MENU.get(), AdminOrderEditorScreen::new);
    }

    @SubscribeEvent
    public static void registerClientReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) StationGuiExtensions::reload);
    }

    /** 为独立货运目标注册与原版指南针一致的平滑指针动画。 */
    @SubscribeEvent
    public static void registerItemProperties(FMLClientSetupEvent event) {
        PonderIndex.addPlugin(new AeroFreightPonderPlugin());
        event.enqueueWork(() -> {
            net.neoforged.fml.ModList.get().getModContainerById(GeneratedMod.MOD_ID).ifPresent(container ->
                    container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                            (net.neoforged.neoforge.client.gui.IConfigScreenFactory)
                                    (mod, parent) -> new MapSourceSettingsScreen(parent)));
            ItemProperties.register(GeneratedMod.FREIGHT_COMPASS.get(),
                    ResourceLocation.withDefaultNamespace("angle"),
                    new CompassItemPropertyFunction((level, stack, entity) -> {
                        var target = stack.get(GeneratedMod.FREIGHT_COMPASS_TARGET.get());
                        return target == null ? null : target.destination();
                    }));
            BlazeBurnerFreightVisualRegistration.register();
        });
    }
}
