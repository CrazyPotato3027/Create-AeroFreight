// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightRadioRuntime;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstonePackets;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public final class PrivateControllerLecternEntity extends BlockEntity {
    private ItemStack controller = ItemStack.EMPTY;
    private UUID owner;
    private ServerPlayer operator;
    private boolean active;
    private int buttons;

    public PrivateControllerLecternEntity(BlockPos pos, BlockState state) {
        super(PrivateRedstone.LECTERN_ENTITY.get(), pos, state);
    }

    public void mount(ServerPlayer player, ItemStack stack) {
        owner = player.getUUID();
        controller = stack.copyWithCount(1);
        setChanged();
        sync();
    }

    public ItemStack controller() { return controller; }
    public boolean active() { return active; }
    public int buttons() { return buttons; }

    public ItemStack takeController() {
        ItemStack stack = controller;
        controller = ItemStack.EMPTY;
        return stack;
    }

    public Vec3 worldCenter() {
        Vec3 point = Vec3.atCenterOf(worldPosition);
        var structure = Sable.HELPER.getContaining(this);
        return structure == null ? point : structure.logicalPose().transformPosition(point);
    }

    public boolean canOperate(ServerPlayer player) {
        double range = player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
        return owner != null && owner.equals(player.getUUID()) && player.isAlive() && !player.isSpectator()
                && !player.hasDisconnected() && !isRemoved() && player.level() == level
                && player.containerMenu == player.inventoryMenu && !controller.isEmpty()
                && worldCenter().distanceToSqr(player.getEyePosition()) <= range * range
                && FreightRadioRuntime.loadedEntity(player.serverLevel(), worldPosition) == this;
    }

    public void toggleUse(ServerPlayer player) {
        if (operator == player) {
            stopUse();
        } else if (operator == null && canOperate(player)) {
            PrivateRedstonePackets.startLectern(player, this);
            operator = player;
            active = true;
            sync();
        }
    }

    public void stopUse() {
        if (operator == null) return;
        ServerPlayer previous = operator;
        operator = null;
        active = false;
        buttons = 0;
        PrivateRedstonePackets.endLectern(previous, this);
        sync();
    }

    public void setButtons(int mask) {
        if (buttons == mask) return;
        buttons = mask;
        sync();
    }

    private void sync() {
        if (level != null && !isRemoved()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override public void setRemoved() {
        super.setRemoved();
        stopUse();
    }

    @Override public void onChunkUnloaded() {
        stopUse();
        super.onChunkUnloaded();
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.put("Controller", controller.saveOptional(registries));
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        controller = ItemStack.parseOptional(registries, tag.getCompound("Controller"));
        if (!controller.is(PrivateRedstone.CONTROLLER.get())) controller = ItemStack.EMPTY;
        active = tag.getBoolean("Active");
        buttons = tag.getInt("Buttons");
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        tag.putBoolean("Active", active);
        tag.putInt("Buttons", buttons);
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
