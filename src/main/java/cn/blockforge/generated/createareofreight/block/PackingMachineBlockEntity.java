// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PackingMachineConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/** 装货机的两个物品槽和可持久化装货分数。 */
public final class PackingMachineBlockEntity extends BlockEntity implements Container, MenuProvider {
    private static final String SCORE_TAG = "PackingScore";
    private final NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
    private int score;
    private int completionSignalTicks;
    private final IItemHandler itemHandler = new MachineItemHandler(this);

    public PackingMachineBlockEntity(BlockPos pos, BlockState state) {
        super(GeneratedMod.PACKING_MACHINE_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PackingMachineBlockEntity machine) {
        if (!level.isClientSide()) machine.processOneItem();
    }

    private void processOneItem() {
        if (level == null) return;
        int previousSignal = analogSignal();
        if (completionSignalTicks > 0) {
            completionSignalTicks--;
            if (completionSignalTicks == 0) {
                score = 0;
                syncChanged(false, previousSignal);
            }
            return;
        }
        if (items.get(0).isEmpty()) return;
        int value = PackingMachineConfig.scoreFor(items.get(0));
        if (value <= 0) return;
        int target = PackingMachineConfig.TARGET_SCORE.get();
        if (score + value >= target && !canOutputPackedCargo()) return;

        removeItem(0, 1);
        boolean outputChanged = score + value >= target;
        if (outputChanged) {
            score = target;
            completionSignalTicks = 2;
            ItemStack output = items.get(1);
            if (output.isEmpty()) items.set(1, new ItemStack(GeneratedMod.PACKED_CARGO.get()));
            else output.grow(1);
        } else {
            score += value;
        }
        syncChanged(outputChanged, previousSignal);
    }

    private void syncChanged(boolean clientStateChanged, int previousSignal) {
        setChanged();
        if (level == null) return;
        if (clientStateChanged) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        if (previousSignal != analogSignal()) {
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    private int analogSignal() {
        int progress = redstoneProgress();
        if (progress <= 0) return 0;
        return Math.min(15, Math.max(1, progress * 15 / targetScore()));
    }

    private boolean canOutputPackedCargo() {
        ItemStack output = items.get(1);
        return output.isEmpty() || (output.is(GeneratedMod.PACKED_CARGO.get()) && output.getCount() < output.getMaxStackSize());
    }

    public int score() {
        return score;
    }

    /** 比较器读取的进度；完成产物生成后短暂保持满格，确保 100% 可被读到。 */
    public int redstoneProgress() {
        return completionSignalTicks > 0 ? targetScore() : score;
    }

    public int targetScore() {
        return Math.max(1, PackingMachineConfig.TARGET_SCORE.get());
    }

    public IItemHandler itemHandler() {
        return itemHandler;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.create_aerofreight.packing_machine");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, net.minecraft.world.entity.player.Inventory inventory, Player player) {
        return PackingMachineMenu.server(containerId, inventory, this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ContainerHelper.loadAllItems(tag, items, registries);
        score = Math.max(0, tag.getInt(SCORE_TAG));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        // 区块加载 / 发给追踪玩家的完整状态：包含槽内物品与分数
        return saveWithoutMetadata(registries);
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        // sendBlockUpdated 时下发；客户端默认经 loadWithComponents 走 loadAdditional 应用
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt(SCORE_TAG, score);
        super.saveAdditional(tag, registries);
    }

    @Override public int getContainerSize() { return items.size(); }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int slot) { return items.get(slot); }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) setChanged();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack result = ContainerHelper.takeItem(items, slot);
        if (!result.isEmpty()) setChanged();
        return result;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        setChanged();
    }

    @Override public int getMaxStackSize() { return 64; }
    @Override public void setChanged() { super.setChanged(); }
    @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(this, player); }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return slot == 0 && PackingMachineConfig.scoreFor(stack) > 0; }
    @Override public boolean canTakeItem(Container target, int slot, ItemStack stack) { return true; }
    @Override public void clearContent() { items.clear(); setChanged(); }
}

final class MachineItemHandler implements IItemHandler {
    private final PackingMachineBlockEntity machine;

    MachineItemHandler(PackingMachineBlockEntity machine) {
        this.machine = machine;
    }

    @Override public int getSlots() { return 2; }
    @Override public ItemStack getStackInSlot(int slot) { return machine.getItem(slot).copy(); }
    @Override public int getSlotLimit(int slot) { return 64; }
    @Override public boolean isItemValid(int slot, ItemStack stack) { return slot == 0 && machine.canPlaceItem(slot, stack); }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (slot != 0 || stack.isEmpty() || !isItemValid(slot, stack)) return stack;
        ItemStack existing = machine.getItem(0);
        int limit = Math.min(getSlotLimit(slot), stack.getMaxStackSize());
        if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, stack)) return stack;
        int room = limit - (existing.isEmpty() ? 0 : existing.getCount());
        if (room <= 0) return stack;
        int moved = Math.min(room, stack.getCount());
        if (!simulate) {
            ItemStack copy = stack.copyWithCount(moved);
            if (existing.isEmpty()) machine.setItem(0, copy);
            else existing.grow(moved);
            machine.setChanged();
        }
        return stack.copyWithCount(stack.getCount() - moved);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot != 1 || amount <= 0) return ItemStack.EMPTY;
        ItemStack existing = machine.getItem(1);
        if (existing.isEmpty()) return ItemStack.EMPTY;
        int moved = Math.min(amount, existing.getCount());
        ItemStack result = existing.copyWithCount(moved);
        if (!simulate) machine.removeItem(1, moved);
        return result;
    }
}
