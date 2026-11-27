// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.item.PrivateControllerItem;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

public final class PrivateControllerMenu extends LinkedControllerMenu {
    private final InteractionHand hand;
    private final PrivateRedstoneEntity bindingTarget;

    public PrivateControllerMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        super(PrivateRedstone.CONTROLLER_MENU.get(), id, inventory, buffer);
        hand = buffer.readEnum(InteractionHand.class);
        bindingTarget = null;
    }

    private PrivateControllerMenu(int id, Inventory inventory, ItemStack stack, InteractionHand hand,
                                  PrivateRedstoneEntity bindingTarget) {
        super(PrivateRedstone.CONTROLLER_MENU.get(), id, inventory, stack);
        this.hand = hand;
        this.bindingTarget = bindingTarget;
    }

    public static void open(ServerPlayer player, InteractionHand hand, PrivateRedstoneEntity target) {
        ItemStack stack = player.getItemInHand(hand);
        player.openMenu(new SimpleMenuProvider((id, inventory, user) -> new PrivateControllerMenu(id, inventory, stack, hand, target),
                stack.getHoverName()), buffer -> {
            ItemStack.STREAM_CODEC.encode(buffer, stack);
            buffer.writeEnum(hand);
        });
    }

    @Override protected ItemStackHandler createGhostInventory() {
        return PrivateControllerItem.frequencies(contentHolder);
    }

    public InteractionHand hand() { return hand; }

    @Override public void clicked(int slot, int button, net.minecraft.world.inventory.ClickType type, Player player) {
        int index = slot - playerInventory.items.size();
        if (bindingTarget != null && player instanceof ServerPlayer server && stillValid(player)
                && bindingTarget.accessible(server) && type == net.minecraft.world.inventory.ClickType.PICKUP
                && button == 0 && getCarried().isEmpty() && index >= 0 && index < ghostInventory.getSlots()) {
            int first = index & ~1;
            ghostInventory.setStackInSlot(first, bindingTarget.frequency(0).copy());
            ghostInventory.setStackInSlot(first + 1, bindingTarget.frequency(1).copy());
            broadcastChanges();
            return;
        }
        super.clicked(slot, button, type, player);
    }

    @Override public boolean stillValid(Player player) {
        return player.level().isClientSide || player.isAlive() && player.getItemInHand(hand) == contentHolder
                && contentHolder.is(PrivateRedstone.CONTROLLER.get());
    }
}
