// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.block.PrivateControllerMenu;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerMenu;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class PrivateControllerScreen extends LinkedControllerScreen {
    public PrivateControllerScreen(LinkedControllerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override protected void containerTick() {
        var menu = (PrivateControllerMenu) getMenu();
        if (!ItemStack.matches(menu.player.getItemInHand(menu.hand()), menu.contentHolder)) menu.player.closeContainer();
    }
}
