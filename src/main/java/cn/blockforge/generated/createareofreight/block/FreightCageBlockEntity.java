// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class FreightCageBlockEntity extends BlockEntity {
    private int width = 1;
    private int height = 1;
    private int x;
    private int y;
    private int depth;
    private CompoundTag captive = new CompoundTag();
    private CompoundTag appearance = new CompoundTag();

    public FreightCageBlockEntity(BlockPos pos, BlockState state) {
        super(GeneratedMod.FREIGHT_CAGE_BE.get(), pos, state);
    }

    public FreightCageLayout layout() {
        var front = getBlockState().getValue(FreightCageBlock.FACING);
        BlockPos anchor = worldPosition.relative(front.getCounterClockWise(), x).below(y).relative(front, depth);
        return new FreightCageLayout(anchor, front, width, height);
    }

    public boolean occupied() {
        return !captive.isEmpty();
    }

    public CompoundTag appearance() {
        return appearance;
    }

    CompoundTag captive() {
        return captive;
    }

    void setCaptive(CompoundTag data) {
        FreightCageSounds.stop(this);
        this.captive = data;
        this.appearance = FreightCageAnimals.appearance(data);
        FreightCageSounds.track(this);
        sync();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        FreightCageSounds.track(this);
    }

    @Override
    public void setRemoved() {
        FreightCageSounds.stop(this);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        FreightCageSounds.stop(this);
        super.onChunkUnloaded();
    }

    void configure(FreightCageLayout layout, int x, int y, int depth) {
        boolean changedRoof = !layout.equals(layout()) && (this.y == height - 1 || y == layout.height() - 1);
        this.width = layout.width();
        this.height = layout.height();
        this.x = x;
        this.y = y;
        this.depth = depth;
        if (level instanceof ServerLevel server) {
            BlockState state = getBlockState();
            server.setBlock(worldPosition, FreightCageBlock.memberState(state, layout, x, y, depth), Block.UPDATE_CLIENTS);
            if (changedRoof) FreightCageCatcherBlock.roofChanged(server, worldPosition.above());
        }
        sync();
    }

    private void sync() {
        setChanged();
        if (level instanceof ServerLevel server) {
            BlockState state = getBlockState();
            server.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private CompoundTag writeLayout(CompoundTag tag) {
        if (width != 1 || height != 1) {
            tag.putInt("Width", width);
            tag.putInt("Height", height);
            tag.putInt("CellX", x);
            tag.putInt("CellY", y);
            tag.putInt("CellDepth", depth);
        }
        return tag;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeLayout(tag);
        if (occupied()) {
            tag.put("Captive", captive.copy());
        } else if (!appearance.isEmpty()) {
            // NeoForge saves the client replica in a block snapshot before predicting a break.
            tag.put("Appearance", appearance.copy());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int w = tag.getInt("Width"), h = tag.getInt("Height");
        int cx = tag.getInt("CellX"), cy = tag.getInt("CellY"), cd = tag.getInt("CellDepth");
        if (h >= 1 && h <= FreightCageLayout.maxHeight(w)
                && cx >= 0 && cx < w && cy >= 0 && cy < h && cd >= 0 && cd < w) {
            width = w;
            height = h;
            x = cx;
            y = cy;
            depth = cd;
        } else {
            width = height = 1;
            x = y = depth = 0;
        }
        FreightCageSounds.stop(this);
        captive = tag.contains("Captive", Tag.TAG_COMPOUND) ? tag.getCompound("Captive") : new CompoundTag();
        appearance = occupied() ? FreightCageAnimals.appearance(captive) : tag.getCompound("Appearance");
        FreightCageSounds.track(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = writeLayout(new CompoundTag());
        // NeoForge ignores a completely empty update packet. Send the empty compound on release too.
        tag.put("Appearance", appearance.copy());
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
