// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.block.NavigationChamberBlockEntity;
import cn.blockforge.generated.createareofreight.block.NavigationChamberMenu;
import net.minecraft.network.chat.Component;

public final class NavigationChamberScreen extends HeldValueSettingsScreen<NavigationChamberMenu> {
    public NavigationChamberScreen(NavigationChamberMenu menu) {
        super(menu, Component.translatable("screen.create_aerofreight.navigation_chamber.stop_distance"),
                Component.translatable("screen.create_aerofreight.navigation_chamber.blocks"),
                0, NavigationChamberBlockEntity.MAX_STOP_DISTANCE, menu.initialDistance());
    }

    @Override
    protected void commit(int value) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, value);
    }
}
