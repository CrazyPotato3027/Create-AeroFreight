// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.jei;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.client.AdminOrderEditorScreen;
import cn.blockforge.generated.createareofreight.client.CursorPreservingContainerScreen;
import cn.blockforge.generated.createareofreight.client.DispatchStationScreen;
import cn.blockforge.generated.createareofreight.client.FreightManifestScreen;
import cn.blockforge.generated.createareofreight.client.PackingMachineScreen;
import cn.blockforge.generated.createareofreight.client.PlayerDispatchStationScreen;
import cn.blockforge.generated.createareofreight.client.RouteDispatchStationScreen;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGuiProperties;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * 装货机的 JEI 集成入口。类只在 JEI 已安装时被其扫描器实例化，
 * 因此不要求模组主类持有额外构造器，也不会影响未装 JEI 的环境。
 */
@JeiPlugin
public final class PackingMachineJeiPlugin implements IModPlugin {
    private static final ResourceLocation PLUGIN_UID =
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "packing_machine");
    private final java.util.Map<ResourceLocation, PackingMachineRecipeInfo> recipes = new java.util.LinkedHashMap<>();
    private mezz.jei.api.runtime.IJeiRuntime runtime;
    private final Runnable refreshListener = this::refreshRecipes;

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new PackingMachineCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        recipes.clear();
        var initial = PackingMachineRecipeInfo.fromSnapshot();
        for (var recipe : initial) recipes.put(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(recipe.input().getItem()), recipe);
        registration.addRecipes(PackingMachineCategory.TYPE, initial);

        addInfo(registration, GeneratedMod.DISPATCH_STATION_ITEM.get(), "dispatch_station");
        addInfo(registration, GeneratedMod.PLAYER_DISPATCH_STATION_ITEM.get(), "player_dispatch_station");
        addInfo(registration, GeneratedMod.CARGO_SHELL_SMALL_ITEM.get(), "cargo_shell");
        addInfo(registration, GeneratedMod.CARGO_SHELL_MEDIUM_ITEM.get(), "cargo_shell");
        addInfo(registration, GeneratedMod.CARGO_SHELL_LARGE_ITEM.get(), "cargo_shell");
        addInfo(registration, GeneratedMod.CARGO_SHELL_YELLOW_ITEM.get(), "cargo_shell");
        addInfo(registration, GeneratedMod.MODIFIER_CARGO_SHELL_ITEM.get(), "modifier_cargo_shell");
        addInfo(registration, GeneratedMod.CARGO_FRAME_ITEM.get(), "cargo_frame");
        addInfo(registration, GeneratedMod.FREIGHT_PLATFORM_ITEM.get(), "freight_platform");
        addInfo(registration, GeneratedMod.FREIGHT_DOCKING_INTERFACE_ITEM.get(), "freight_docking_interface");
        addInfo(registration, GeneratedMod.PACKING_MACHINE_ITEM.get(), "packing_machine");
        addInfo(registration, GeneratedMod.ORDER_MACHINE_ITEM.get(), "order_machine");
        addInfo(registration, GeneratedMod.PHYSICS_TRACTOR_ITEM.get(), "physics_tractor");
        addInfo(registration, GeneratedMod.TRACTION_ANCHOR_ITEM.get(), "traction_anchor");
        addInfo(registration, GeneratedMod.FREIGHT_TRANSMITTER_ITEM.get(), "freight_transmitter");
        addInfo(registration, GeneratedMod.FREIGHT_RECEIVER_ITEM.get(), "freight_receiver");
        addInfo(registration, GeneratedMod.PACKED_CARGO.get(), "packed_cargo");
        addInfo(registration, GeneratedMod.NORMAL_ORDER_TICKET.get(), "normal_order_ticket");
        addInfo(registration, GeneratedMod.SPECIAL_ORDER_TICKET.get(), "special_order_ticket");
        addInfo(registration, GeneratedMod.CUSTOM_ORDER_TICKET.get(), "custom_order_ticket");
        addInfo(registration, GeneratedMod.MODIFIER_ORDER_TICKET.get(), "modifier_order_ticket");
        addInfo(registration, GeneratedMod.FREIGHT_MANIFEST.get(), "freight_manifest");
        addInfo(registration, GeneratedMod.FREIGHT_COMPASS.get(), "freight_compass");
        addInfo(registration, GeneratedMod.ORDER_REFRESH_DEBUG_TOOL.get(), "order_refresh_debug_tool");
        addInfo(registration, GeneratedMod.FRIENDSHIP_CARD.get(), "friendship_card");
    }

    private static void addInfo(IRecipeRegistration registration, ItemLike item, String key) {
        registration.addIngredientInfo(new ItemStack(item), VanillaTypes.ITEM_STACK,
                Component.translatable("jei." + GeneratedMod.MOD_ID + "." + key + ".info"));
    }

    @Override
    public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime runtime) {
        this.runtime = runtime;
        cn.blockforge.generated.createareofreight.client.ServerDisplayState.addListener(refreshListener);
        refreshRecipes();
    }

    @Override
    public void onRuntimeUnavailable() {
        cn.blockforge.generated.createareofreight.client.ServerDisplayState.removeListener(refreshListener);
        runtime = null;
        recipes.clear();
    }

    private void refreshRecipes() {
        if (runtime == null) return;
        var manager = runtime.getRecipeManager();
        java.util.Set<ResourceLocation> active = new java.util.HashSet<>();
        java.util.List<PackingMachineRecipeInfo> added = new java.util.ArrayList<>();
        java.util.List<PackingMachineRecipeInfo> visible = new java.util.ArrayList<>();
        for (var next : PackingMachineRecipeInfo.fromSnapshot()) {
            ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(next.input().getItem());
            active.add(id);
            var existing = recipes.get(id);
            if (existing == null) {
                recipes.put(id, next);
                added.add(next);
                visible.add(next);
            } else {
                existing.update(next.progressPerItem(), next.targetScore());
                visible.add(existing);
            }
        }
        if (!added.isEmpty()) manager.addRecipes(PackingMachineCategory.TYPE, added);
        var hidden = recipes.entrySet().stream().filter(entry -> !active.contains(entry.getKey()))
                .map(java.util.Map.Entry::getValue).toList();
        if (!hidden.isEmpty()) manager.hideRecipes(PackingMachineCategory.TYPE, hidden);
        if (!visible.isEmpty()) manager.unhideRecipes(PackingMachineCategory.TYPE, visible);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(GeneratedMod.PACKING_MACHINE_ITEM.get()),
                PackingMachineCategory.TYPE);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(AdminOrderEditorScreen.class,
                new AdminOrderEditorGhostIngredientHandler());
        // 配送站和货运清单会在小分辨率或较大的 GUI 缩放下进行二次缩放。
        // 覆盖 JEI 默认读取的未缩放容器边界，防止收藏栏和物品列表侵入订单卡片。
        registration.addGuiScreenHandler(DispatchStationScreen.class,
                screen -> scaledGuiProperties(screen));
        registration.addGuiScreenHandler(PlayerDispatchStationScreen.class,
                screen -> scaledGuiProperties(screen));
        registration.addGuiScreenHandler(RouteDispatchStationScreen.class,
                screen -> scaledGuiProperties(screen));
        registration.addGuiScreenHandler(FreightManifestScreen.class,
                screen -> scaledGuiProperties(screen));
        // 点击 GUI 中部装货进度条区域直接打开装货机配方页（与界面里的进度条位置一致）
        registration.addRecipeClickArea(PackingMachineScreen.class,
                PackingMachineScreen.BAR_X - 2, PackingMachineScreen.BAR_Y - 3,
                PackingMachineScreen.BAR_WIDTH + 4, PackingMachineScreen.BAR_HEIGHT + 6,
                PackingMachineCategory.TYPE);
    }

    private static IGuiProperties scaledGuiProperties(CursorPreservingContainerScreen<?> screen) {
        // JEI may query a newly opened screen before Screen.init assigns its dimensions.
        // Match JEI's default handler: no usable GUI properties exist until initialization.
        if (screen.width <= 0 || screen.height <= 0) {
            return null;
        }
        return new ScaledGuiProperties(screen.getClass(),
                screen.scaledGuiLeft(), screen.scaledGuiTop(),
                screen.scaledGuiWidth(), screen.scaledGuiHeight(),
                screen.width, screen.height);
    }

    private record ScaledGuiProperties(Class<? extends Screen> screenClass,
                                       int guiLeft, int guiTop,
                                       int guiXSize, int guiYSize,
                                       int screenWidth, int screenHeight) implements IGuiProperties {
    }
}
