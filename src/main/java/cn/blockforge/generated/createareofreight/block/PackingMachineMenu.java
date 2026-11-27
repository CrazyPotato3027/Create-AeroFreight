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

/**
 * 装货机 GUI 菜单，提供输入槽、输出槽和分数同步。
 * 服务端直接读取方块实体的实时分数以便 broadcastChanges 检测到变化后下发；
 * 客户端把数值缓存到本地数组，打开菜单时先通过额外数据缓冲拿到初值。
 */
public final class PackingMachineMenu extends AbstractContainerMenu {
    private final PackingMachineBlockEntity machine;
    private final ContainerLevelAccess access;
    private final int[] syncedData = new int[2];

    public PackingMachineMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, getMachine(inventory.player.level(), buffer.readBlockPos()), true);
        syncedData[0] = buffer.readVarInt();
        syncedData[1] = buffer.readVarInt();
    }

    private PackingMachineMenu(int containerId, Inventory inventory, PackingMachineBlockEntity machine,
                               boolean clientSide) {
        super(GeneratedMod.PACKING_MACHINE_MENU.get(), containerId);
        this.machine = machine;
        this.access = ContainerLevelAccess.create(machine.getLevel(), machine.getBlockPos());
        addSlot(new Slot(machine, 0, 20, 34));
        addSlot(new OutputSlot(machine, 1, 140, 34));
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 142));
        }
        ContainerData data = clientSide ? cachedData(syncedData) : liveData(machine);
        addDataSlot(DataSlot.forContainer(data, 0));
        addDataSlot(DataSlot.forContainer(data, 1));
    }

    private static PackingMachineBlockEntity getMachine(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof PackingMachineBlockEntity machine) return machine;
        throw new IllegalStateException("Packing machine block entity missing");
    }

    public static PackingMachineMenu server(int containerId, Inventory inventory, PackingMachineBlockEntity machine) {
        return new PackingMachineMenu(containerId, inventory, machine, false);
    }

    /** 服务端用：每次 get 都读方块实体的实时值，分数一变 broadcastChanges 就能下发。 */
    private static ContainerData liveData(PackingMachineBlockEntity machine) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return index == 0 ? machine.score() : machine.targetScore();
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return 2;
            }
        };
    }

    /** 客户端用：服务端 setData 写进缓存数组，界面读取同一份缓存。 */
    private static ContainerData cachedData(int[] cache) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return cache[index];
            }

            @Override
            public void set(int index, int value) {
                cache[index] = value;
            }

            @Override
            public int getCount() {
                return cache.length;
            }
        };
    }

    public static void writeExtraData(RegistryFriendlyByteBuf buffer, BlockPos pos, int score, int targetScore) {
        buffer.writeBlockPos(pos);
        buffer.writeVarInt(score);
        buffer.writeVarInt(targetScore);
    }

    public int score() {
        return syncedData[0];
    }

    public int targetScore() {
        return Math.max(1, syncedData[1]);
    }

    public PackingMachineBlockEntity machine() {
        return machine;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return result;
        ItemStack stack = slot.getItem();
        result = stack.copy();
        if (index == 1) {
            if (!moveItemStackTo(stack, 2, slots.size(), true)) return ItemStack.EMPTY;
        } else if (index == 0) {
            if (!moveItemStackTo(stack, 2, slots.size(), true)) return ItemStack.EMPTY;
        } else if (getSlot(0).mayPlace(stack)) {
            if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(machine, player);
    }

    private static final class OutputSlot extends Slot {
        OutputSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override public boolean mayPlace(ItemStack stack) { return false; }
    }
}
