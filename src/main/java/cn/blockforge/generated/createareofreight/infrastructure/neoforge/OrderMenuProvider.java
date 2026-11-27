// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuConstructor;

/** Replaces an open order menu without briefly returning the client to gameplay. */
public record OrderMenuProvider(MenuConstructor constructor, Component title, boolean refresh) implements MenuProvider {
    @Override public Component getDisplayName() { return title; }

    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return constructor.createMenu(id, inventory, player);
    }

    @Override public boolean shouldTriggerClientSideContainerClosingOnOpen() { return !refresh; }
}
