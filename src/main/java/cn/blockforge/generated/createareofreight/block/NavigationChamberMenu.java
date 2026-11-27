// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class NavigationChamberMenu extends AbstractContainerMenu {
    private final @Nullable NavigationChamberBlockEntity chamber;
    private final int initialDistance;

    public NavigationChamberMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, null, buffer.readVarInt());
    }

    NavigationChamberMenu(int id, NavigationChamberBlockEntity chamber) {
        this(id, chamber, chamber.stopDistance());
    }

    private NavigationChamberMenu(int id, @Nullable NavigationChamberBlockEntity chamber, int initialDistance) {
        super(GeneratedMod.NAVIGATION_CHAMBER_MENU.get(), id);
        this.chamber = chamber;
        this.initialDistance = initialDistance;
    }

    @Nullable NavigationChamberBlockEntity chamber() { return chamber; }
    public int initialDistance() { return initialDistance; }

    @Override
    public boolean stillValid(Player player) {
        if (chamber == null) return player.level().isClientSide;
        var level = player.level();
        return level == chamber.getLevel() && !chamber.isRemoved()
                && player.position().distanceToSqr(chamber.worldCenter()) <= 64
                && level.hasChunkAt(chamber.getBlockPos())
                && level.getBlockEntity(chamber.getBlockPos()) == chamber;
    }

    @Override
    public boolean clickMenuButton(Player player, int value) {
        return chamber != null && player.containerMenu == this && stillValid(player) && chamber.setStopDistance(value);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
