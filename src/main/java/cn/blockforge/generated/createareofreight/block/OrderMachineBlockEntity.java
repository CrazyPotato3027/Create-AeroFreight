// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.OrderMachineConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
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

/** 订单机：消费打包货物并按选择模式产出订单券。 */
public final class OrderMachineBlockEntity extends BlockEntity implements Container, MenuProvider {
    private static final String PROGRESS_TAG = "OrderProgress";
    private static final String MODE_TAG = "OrderMode";
    private final NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
    private int progress;
    private int mode = 1;
    private int completionSignalTicks;
    private final IItemHandler itemHandler = new OrderMachineItemHandler(this);

    public OrderMachineBlockEntity(BlockPos pos, BlockState state) {
        super(GeneratedMod.ORDER_MACHINE_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, OrderMachineBlockEntity machine) {
        if (!level.isClientSide()) machine.processOneItem();
    }

    private void processOneItem() {
        if (level == null) return;
        int previousSignal = analogSignal();
        if (completionSignalTicks > 0) completionSignalTicks--;

        // 先结算模式切换或配置变更留下的溢出进度；输出槽满时保留进度，不能吞掉。
        boolean changed = flushCompletedProgress();
        boolean outputChanged = changed;
        // 输入槽允许玩家暂存任意物品，但只有“打包的货物”才会参与订单券生产。
        // 这样错误放入的物品不会被机器吞掉，也不会被误识别为原料。
        if (items.get(0).isEmpty() || !items.get(0).is(GeneratedMod.PACKED_CARGO.get())) {
            syncChanged(changed, outputChanged, previousSignal);
            return;
        }
        if (progress >= targetProgress() && !canOutput()) {
            syncChanged(changed, outputChanged, previousSignal);
            return;
        }
        removeItem(0, 1);
        progress++;
        changed = true;
        if (flushCompletedProgress()) outputChanged = true;
        syncChanged(changed, outputChanged, previousSignal);
    }

    /** 按当前模式把所有完整进度转换为订单券，直到输出槽没有空间或进度不足一张。 */
    private boolean flushCompletedProgress() {
        boolean changed = false;
        int target = targetProgress();
        while (progress >= target && canOutput()) {
            ItemStack result = items.get(1);
            if (result.isEmpty()) items.set(1, new ItemStack(outputItem()));
            else result.grow(1);
            progress -= target;
            completionSignalTicks = 2;
            changed = true;
        }
        return changed;
    }

    private void syncChanged(boolean dataChanged, boolean clientStateChanged, int previousSignal) {
        if (dataChanged) setChanged();
        if (level != null) {
            if (clientStateChanged) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
            if (previousSignal != analogSignal()) {
                level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
            }
        }
    }

    private int analogSignal() {
        int currentProgress = redstoneProgress();
        if (currentProgress <= 0) return 0;
        return Math.min(15, Math.max(1, currentProgress * 15 / targetProgress()));
    }

    private boolean canOutput() {
        ItemStack output = items.get(1);
        return output.isEmpty() || (output.is(outputItem()) && output.getCount() < output.getMaxStackSize());
    }

    public int progress() {
        return progress;
    }

    /** 比较器读取的进度；完成产物生成后短暂保持满格，确保 100% 可被读到。 */
    public int redstoneProgress() {
        return completionSignalTicks > 0 ? targetProgress() : progress;
    }

    public int targetProgress() {
        return OrderMachineConfig.cost(mode);
    }

    public int mode() {
        return mode;
    }

    public void setMode(int newMode) {
        int normalized = newMode == 2 ? 2 : 1;
        if (mode != normalized) {
            mode = normalized;
            // 不截断已有进度。下一次 tick 会按新模式结算所有完整进度，剩余部分继续累计。
            setChanged();
        }
    }

    public net.minecraft.world.item.Item outputItem() {
        return mode == 2 ? GeneratedMod.SPECIAL_ORDER_TICKET.get() : GeneratedMod.NORMAL_ORDER_TICKET.get();
    }

    public IItemHandler itemHandler() {
        return itemHandler;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.create_aerofreight.order_machine");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, net.minecraft.world.entity.player.Inventory inventory, Player player) {
        return OrderMachineMenu.server(containerId, inventory, this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ContainerHelper.loadAllItems(tag, items, registries);
        // 旧存档或自动化设备可能已经把其它物品放入输入槽；保留它们，避免加载时物品凭空消失。
        boolean invalidInput = !items.get(0).isEmpty() && !items.get(0).is(GeneratedMod.PACKED_CARGO.get());
        if (!items.get(1).isEmpty() && !items.get(1).is(GeneratedMod.NORMAL_ORDER_TICKET.get())
                && !items.get(1).is(GeneratedMod.SPECIAL_ORDER_TICKET.get())) {
            items.set(1, ItemStack.EMPTY);
        }
        progress = invalidInput ? 0 : Math.max(0, tag.getInt(PROGRESS_TAG));
        mode = tag.getInt(MODE_TAG) == 2 ? 2 : 1;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        // 输出槽内的订单券必须随方块实体同步到客户端，否则客户端槽位为空但服务端仍可取出。
        return saveWithoutMetadata(registries);
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt(PROGRESS_TAG, progress);
        tag.putInt(MODE_TAG, mode);
        super.saveAdditional(tag, registries);
    }

    @Override public int getContainerSize() { return items.size(); }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int slot) { return items.get(slot); }
    @Override public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) setChanged();
        return result;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) { return ContainerHelper.takeItem(items, slot); }
    @Override public void setItem(int slot, ItemStack stack) {
        if (slot == 1 && !stack.isEmpty() && !stack.is(GeneratedMod.NORMAL_ORDER_TICKET.get())
                && !stack.is(GeneratedMod.SPECIAL_ORDER_TICKET.get())) {
            return;
        }
        // 输入槽是暂存槽：允许任意物品停留，但 processOneItem 只消费 PACKED_CARGO。
        if (slot == 0 && stack.getCount() > getMaxStackSize()) stack = stack.copyWithCount(getMaxStackSize());
        items.set(slot, stack);
        setChanged();
    }
    @Override public int getMaxStackSize() { return 64; }
    @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(this, player); }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return slot == 0; }
    @Override public boolean canTakeItem(Container target, int slot, ItemStack stack) { return true; }
    @Override public void clearContent() { items.clear(); setChanged(); }
}

final class OrderMachineItemHandler implements IItemHandler {
    private final OrderMachineBlockEntity machine;

    OrderMachineItemHandler(OrderMachineBlockEntity machine) {
        this.machine = machine;
    }

    @Override public int getSlots() { return 2; }
    @Override public ItemStack getStackInSlot(int slot) { return machine.getItem(slot).copy(); }
    @Override public int getSlotLimit(int slot) { return 64; }
    @Override public boolean isItemValid(int slot, ItemStack stack) {
        return slot == 0 && machine.canPlaceItem(slot, stack);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!isItemValid(slot, stack)) return stack;
        ItemStack existing = machine.getItem(slot);
        if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, stack)) return stack;
        int room = 64 - (existing.isEmpty() ? 0 : existing.getCount());
        int moved = Math.min(room, stack.getCount());
        if (moved <= 0) return stack;
        if (!simulate) {
            if (existing.isEmpty()) machine.setItem(slot, stack.copyWithCount(moved));
            else existing.grow(moved);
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
