// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** 创造模式货柜生成器菜单；所有生成请求仍在服务端校验。 */
public final class CargoGeneratorMenu extends AbstractContainerMenu {
    public static final int TYPE_COUNT = CargoGenerator.CARGO_TYPE_COUNT;
    public static final int SIZE_COUNT = 4;
    public static final int SIZE_BUTTON_BASE = 20;
    public static final int SPAWN_BUTTON = 100;
    public static final int CLOSE_BUTTON = 101;
    private int selectedType;
    private int selectedSize = 2;

    public CargoGeneratorMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        super(GeneratedMod.CARGO_GENERATOR_MENU.get(), containerId);
    }

    private CargoGeneratorMenu(int containerId, Inventory inventory) {
        super(GeneratedMod.CARGO_GENERATOR_MENU.get(), containerId);
    }

    public static CargoGeneratorMenu server(int containerId, Inventory inventory, Player player) {
        return new CargoGeneratorMenu(containerId, inventory);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) || !player.isCreative()) {
            return false;
        }
        if (id == CLOSE_BUTTON) {
            serverPlayer.closeContainer();
            return true;
        }
        if (id >= 0 && id < TYPE_COUNT) {
            selectedType = id;
            return true;
        }
        if (id >= SIZE_BUTTON_BASE && id < SIZE_BUTTON_BASE + SIZE_COUNT) {
            selectedSize = id - SIZE_BUTTON_BASE;
            return true;
        }
        if (id == SPAWN_BUTTON) {
            return CargoGenerator.spawn(serverPlayer, selectedType, selectedSize);
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isCreative();
    }
}
