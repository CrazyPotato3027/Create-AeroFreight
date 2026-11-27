// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 订单机菜单：输入、输出、模式按钮和进度同步。 */
public final class OrderMachineMenu extends AbstractContainerMenu {
    public static final int NORMAL_MODE_BUTTON = 1;
    public static final int SPECIAL_MODE_BUTTON = 2;
    public static final int MODE_ROW_HEIGHT = 25;
    private final OrderMachineBlockEntity machine;
    private final int[] syncedData = new int[3];

    public OrderMachineMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, getMachine(inventory.player.level(), buffer.readBlockPos()), true);
        syncedData[0] = buffer.readVarInt();
        syncedData[1] = buffer.readVarInt();
        syncedData[2] = buffer.readVarInt();
    }

    private OrderMachineMenu(int containerId, Inventory inventory, OrderMachineBlockEntity machine, boolean clientSide) {
        super(GeneratedMod.ORDER_MACHINE_MENU.get(), containerId);
        this.machine = machine;
        ContainerLevelAccess.create(machine.getLevel(), machine.getBlockPos());
        addSlot(new Slot(machine, 0, 20, 34 + MODE_ROW_HEIGHT));
        addSlot(new OutputSlot(machine, 1, 140, 34 + MODE_ROW_HEIGHT));
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + MODE_ROW_HEIGHT + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 142 + MODE_ROW_HEIGHT));
        }
        ContainerData data = clientSide ? cachedData(syncedData) : liveData(machine);
        addDataSlot(DataSlot.forContainer(data, 0));
        addDataSlot(DataSlot.forContainer(data, 1));
        addDataSlot(DataSlot.forContainer(data, 2));
    }

    private static OrderMachineBlockEntity getMachine(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof OrderMachineBlockEntity machine) return machine;
        throw new IllegalStateException("Order machine block entity missing");
    }

    public static OrderMachineMenu server(int containerId, Inventory inventory, OrderMachineBlockEntity machine) {
        return new OrderMachineMenu(containerId, inventory, machine, false);
    }

    private static ContainerData liveData(OrderMachineBlockEntity machine) {
        return new ContainerData() {
            @Override public int get(int index) {
                return index == 0 ? machine.progress() : index == 1 ? machine.targetProgress() : machine.mode();
            }
            @Override public void set(int index, int value) { }
            @Override public int getCount() { return 3; }
        };
    }

    private static ContainerData cachedData(int[] cache) {
        return new ContainerData() {
            @Override public int get(int index) { return cache[index]; }
            @Override public void set(int index, int value) { cache[index] = value; }
            @Override public int getCount() { return 3; }
        };
    }

    public static void writeExtraData(RegistryFriendlyByteBuf buffer, BlockPos pos, OrderMachineBlockEntity machine) {
        buffer.writeBlockPos(pos);
        buffer.writeVarInt(machine.progress());
        buffer.writeVarInt(machine.targetProgress());
        buffer.writeVarInt(machine.mode());
    }

    public int progress() { return syncedData[0]; }
    public int targetProgress() { return Math.max(1, syncedData[1]); }
    public int mode() { return syncedData[2] == 2 ? 2 : 1; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)
                || !(machine.getLevel() instanceof net.minecraft.server.level.ServerLevel)) return false;
        if (id == NORMAL_MODE_BUTTON || id == SPECIAL_MODE_BUTTON) {
            machine.setMode(id);
            broadcastChanges();
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack original = slot.getItem();
        ItemStack result = original.copy();
        if (index == 1) {
            if (!moveItemStackTo(original, 2, slots.size(), true)) return ItemStack.EMPTY;
        } else if (index == 0) {
            if (!moveItemStackTo(original, 2, slots.size(), true)) return ItemStack.EMPTY;
        } else if (getSlot(0).mayPlace(original)) {
            if (!moveItemStackTo(original, 0, 1, false)) return ItemStack.EMPTY;
        } else return ItemStack.EMPTY;
        if (original.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        return result;
    }

    @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(machine, player); }

    private static final class OutputSlot extends Slot {
        OutputSlot(Container container, int slot, int x, int y) { super(container, slot, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return false; }
    }
}
