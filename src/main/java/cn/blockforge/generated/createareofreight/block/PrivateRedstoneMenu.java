// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

public final class PrivateRedstoneMenu extends AbstractContainerMenu {
    private final PrivateRedstoneEntity entity;
    private final BlockPos pos;
    private final int min;
    private final int max;
    private final DataSlot receiverOutput = DataSlot.standalone();
    private final DataSlot receiverDistance = DataSlot.standalone();

    public PrivateRedstoneMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, null, buffer.readBlockPos(), buffer.readVarInt(), buffer.readVarInt());
    }

    private PrivateRedstoneMenu(int id, PrivateRedstoneEntity entity, BlockPos pos, int min, int max) {
        super(PrivateRedstone.MENU.get(), id);
        this.entity = entity;
        this.pos = pos;
        this.min = min;
        this.max = max;
        addDataSlot(receiverOutput);
        addDataSlot(receiverDistance);
        updateReceiverData();
    }

    public static void openBlock(ServerPlayer player, PrivateRedstoneEntity entity) {
        if (!entity.accessible(player)) return;
        if (entity.device() == PrivateRedstone.Device.TYPEWRITER) {
            PrivateTypewriterMenu.open(player, entity);
            return;
        }
        player.openMenu(new SimpleMenuProvider((id, inventory, user) ->
                new PrivateRedstoneMenu(id, entity, entity.getBlockPos(), entity.minRange(), entity.maxRange()),
                entity.getBlockState().getBlock().getName()), buffer -> {
            buffer.writeBlockPos(entity.getBlockPos());
            buffer.writeVarInt(entity.minRange());
            buffer.writeVarInt(entity.maxRange());
        });
    }

    public int min() { return min; }
    public int max() { return max; }
    public BlockPos pos() { return pos; }
    public int receiverOutput() { return receiverOutput.get(); }
    public double receiverDistance() { return receiverDistance.get() / 100.0; }

    private void updateReceiverData() {
        if (entity == null) return;
        receiverOutput.set(entity.output());
        receiverDistance.set((int) Math.round(entity.receiverDistance() * 100));
    }

    @Override public void broadcastChanges() {
        updateReceiverData();
        super.broadcastChanges();
    }

    public void edit(ServerPlayer player, int min, int max) {
        if (stillValid(player) && min >= 0 && min <= max && max <= PrivateRedstoneEntity.MAX_RANGE) entity.setRange(min, max);
    }

    @Override public boolean stillValid(Player player) {
        return !(player instanceof ServerPlayer server) || entity != null && entity.accessible(server);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
