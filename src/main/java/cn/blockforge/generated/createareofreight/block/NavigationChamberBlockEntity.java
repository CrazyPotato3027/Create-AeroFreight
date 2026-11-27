// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import dev.ryanhcode.sable.Sable;
import dev.simulated_team.simulated.content.blocks.nav_table.NavTableBlockEntity;
import dev.simulated_team.simulated.content.blocks.nav_table.navigation_target.NavigationTarget;
import dev.simulated_team.simulated.content.navigation_targets.lodestone_compass_compatability.LodestoneTrackingMap;
import dev.simulated_team.simulated.index.SimDataComponents;
import dev.simulated_team.simulated.index.SimNavigationTargets;
import dev.simulated_team.simulated.util.SimMathUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

public final class NavigationChamberBlockEntity extends NavTableBlockEntity {
    public static final int MAX_STOP_DISTANCE = 64;
    private static final int DEFAULT_STOP_DISTANCE = 4;
    public static final float IDLE_POINTER_ANGLE = -90;

    private final IItemHandler inputPort = new Port(false);
    private final IItemHandler outputPort = new Port(true);
    private ItemStack input = ItemStack.EMPTY;
    private ItemStack output = ItemStack.EMPTY;
    private int stopDistance = DEFAULT_STOP_DISTANCE;
    private boolean arrived;
    private int signals;
    private float pointerAngle = IDLE_POINTER_ANGLE;

    public NavigationChamberBlockEntity(BlockPos pos, BlockState state) {
        super(GeneratedMod.NAVIGATION_CHAMBER_BE.get(), pos, state);
        lerpedAngleDegrees.startWithValue(IDLE_POINTER_ANGLE);
    }

    static boolean accepts(ItemStack stack) {
        return NavigationTarget.ofStack(stack) != null;
    }

    @Override public ItemStack getHeldItem() { return input; }
    public ItemStack output() { return output; }
    public IItemHandler itemHandler(@Nullable Direction side) { return side == Direction.DOWN ? outputPort : inputPort; }
    public int stopDistance() { return stopDistance; }
    public float pointerAngle(float partialTick) { return lerpedAngleDegrees.getValue(partialTick); }

    public Vec3 worldCenter() {
        var structure = Sable.HELPER.getContaining(this);
        Vec3 center = Vec3.atCenterOf(worldPosition);
        return structure == null ? center : structure.logicalPose().transformPosition(center);
    }

    boolean setStopDistance(int value) {
        if (value < 0 || value > MAX_STOP_DISTANCE) return false;
        if (stopDistance != value) {
            stopDistance = value;
            tickChamber();
            notifyUpdate();
        }
        return true;
    }

    void tickChamber() {
        if (level == null || isVirtual()) return;
        if (level.isClientSide) {
            lerpedAngleDegrees.tickChaser();
            return;
        }
        if (input.isEmpty() || arrived) {
            if (arrived) deliverIfPossible();
            updateNavigation(0, IDLE_POINTER_ANGLE);
            return;
        }

        subLevel = Sable.HELPER.getContaining(this);
        NavigationTarget navigation = getNavTableItem();
        currentTarget = resolveTarget(navigation);
        Vec3 target = getTargetPosition(true);
        if (target == null || !Double.isFinite(target.x) || !Double.isFinite(target.y) || !Double.isFinite(target.z)) {
            currentTarget = null;
            updateNavigation(0, IDLE_POINTER_ANGLE);
            return;
        }

        Vec3 offset = target.subtract(getProjectedSelfPos());
        if (withinStopDistance(offset.x, offset.z, stopDistance)) {
            stopNavigation();
            arrived = true;
            if (!deliverIfPossible()) setChanged();
            return;
        }

        int nextSignals = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            // Vanilla queries a signal using the direction from the receiver to the source.
            int strength = Mth.clamp(navigation.getRedstoneStrength(this, side.getOpposite(), input), 0, 15);
            nextSignals |= strength << signalShift(side);
        }
        Vec3 local = SimMathUtils.rotateQuat(offset, getSublevelRot());
        float angle = (float) Math.round(Math.toDegrees(Math.atan2(-local.x, -local.z)));
        updateNavigation(nextSignals, angle);
    }

    private @Nullable Vec3 resolveTarget(@Nullable NavigationTarget navigation) {
        if (navigation == null) return null;
        if (navigation == SimNavigationTargets.COMPASS.get()) {
            var tracker = input.get(DataComponents.LODESTONE_TRACKER);
            GlobalPos fixed = tracker == null ? null : tracker.target().orElse(null);
            if (tracker != null && (fixed == null || !level.dimension().equals(fixed.dimension()))) return null;
            var trackedLodestone = input.get(SimDataComponents.LODESTONE_COMPASS_SUBLEVEL_TRACKER);
            if (trackedLodestone != null) {
                var lodestones = LodestoneTrackingMap.getOrLoad(level);
                if (lodestones == null || lodestones.getInformation(trackedLodestone) == null) return null;
            } else if (fixed != null) {
                return Vec3.atCenterOf(fixed.pos());
            }
        } else if (navigation == SimNavigationTargets.MAP.get()) {
            var mapId = input.get(DataComponents.MAP_ID);
            var map = mapId == null ? null : level.getMapData(mapId);
            if (map == null || !level.dimension().equals(map.dimension)) return null;
        }
        return navigation.getTarget(this, input);
    }

    static boolean withinStopDistance(double dx, double dz, int radius) {
        return dx * dx + dz * dz <= radius * radius;
    }

    private static int signalShift(Direction side) { return side.get2DDataValue() * 4; }

    public int signalThrough(Direction side) {
        return side.getAxis().isHorizontal() ? (signals >> signalShift(side)) & 15 : 0;
    }

    @Override
    public int getRedstoneStrength(Direction direction) {
        return signalThrough(direction.getOpposite());
    }

    private void updateNavigation(int nextSignals, float angle) {
        int previous = signals;
        signals = nextSignals;
        isPowering = nextSignals != 0;
        BlockState state = getBlockState();
        int oldLamps = state.getValue(NavigationChamberBlock.LAMPS);
        int lamps = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (signalThrough(side) != 0) lamps |= 1 << side.get2DDataValue();
        }
        if (oldLamps != lamps) {
            level.setBlock(worldPosition, state.setValue(NavigationChamberBlock.LAMPS, lamps),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        if (oldLamps != lamps || previous != nextSignals) {
            level.updateNeighborsAt(worldPosition, state.getBlock());
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos neighbor = worldPosition.relative(side);
                if (((oldLamps ^ lamps) & (1 << side.get2DDataValue())) != 0
                        || (((previous ^ nextSignals) >> signalShift(side)) & 15) != 0) {
                    if (level.hasChunkAt(neighbor)) level.updateNeighborsAt(neighbor, state.getBlock());
                }
            }
        }
        if (pointerAngle != angle || previous != nextSignals) {
            pointerAngle = angle;
            sendData();
        }
    }

    boolean insertInput(ItemStack stack, boolean simulate, @Nullable Player player) {
        if (level == null || level.isClientSide || isRemoved() || !input.isEmpty() || !accepts(stack)) return false;
        if (!simulate) {
            ItemStack inserted = stack.copyWithCount(1);
            NavigationTarget.ofStack(inserted).onInsert(inserted, this, player);
            input = inserted;
            arrived = false;
            notifyUpdate();
        }
        return true;
    }

    ItemStack removeInput(@Nullable Player player) {
        if (input.isEmpty()) return ItemStack.EMPTY;
        ItemStack removed = input;
        NavigationTarget target = getNavTableItem();
        input = ItemStack.EMPTY;
        arrived = false;
        stopNavigation();
        if (target != null) target.onExtract(removed, this, player);
        notifyUpdate();
        return removed;
    }

    private void stopNavigation() {
        currentTarget = null;
        updateNavigation(0, IDLE_POINTER_ANGLE);
    }

    private boolean deliverIfPossible() {
        if (!output.isEmpty() || input.isEmpty()) return false;
        NavigationTarget target = getNavTableItem();
        output = input;
        input = ItemStack.EMPTY;
        arrived = false;
        if (target != null) target.onExtract(output, this, null);
        notifyUpdate();
        return true;
    }

    public ItemStack takeOutput(boolean simulate) {
        if (level == null || level.isClientSide || isRemoved() || output.isEmpty()) return ItemStack.EMPTY;
        ItemStack result = output.copy();
        if (!simulate) {
            output = ItemStack.EMPTY;
            if (!arrived || !deliverIfPossible()) notifyUpdate();
        }
        return result;
    }

    void dropContents() {
        // The containing block is being replaced. Do not publish block-state updates here.
        NavigationTarget target = getNavTableItem();
        if (target != null) target.onExtract(input, this, null);
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), input);
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), output);
        input = ItemStack.EMPTY;
        output = ItemStack.EMPTY;
        arrived = false;
        signals = 0;
    }

    @Override
    public void clearContent() {
        input = ItemStack.EMPTY;
        output = ItemStack.EMPTY;
        arrived = false;
        if (level != null && !level.isClientSide && !isRemoved()) {
            stopNavigation();
            notifyUpdate();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        // The parent supplies the navigation API context. This block owns its inventory and wire state.
        tag.put("Input", input.saveOptional(registries));
        tag.put("Output", output.saveOptional(registries));
        tag.putInt("StopDistance", stopDistance);
        if (clientPacket) {
            tag.putFloat("PointerAngle", pointerAngle);
            tag.putInt("Signals", signals);
        }
        else tag.putBoolean("Arrived", arrived);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        input = ItemStack.parseOptional(registries, tag.getCompound("Input"));
        output = ItemStack.parseOptional(registries, tag.getCompound("Output"));
        stopDistance = tag.contains("StopDistance", Tag.TAG_INT)
                ? Mth.clamp(tag.getInt("StopDistance"), 0, MAX_STOP_DISTANCE) : DEFAULT_STOP_DISTANCE;
        if (clientPacket) {
            signals = tag.getInt("Signals") & 0xffff;
            forceCurrentAngle(tag.contains("PointerAngle", Tag.TAG_FLOAT) ? tag.getFloat("PointerAngle") : IDLE_POINTER_ANGLE);
        }
        else arrived = tag.getBoolean("Arrived") && !input.isEmpty();
    }

    private final class Port implements IItemHandler {
        private final boolean extracting;

        private Port(boolean extracting) { this.extracting = extracting; }
        @Override public int getSlots() { return 1; }
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return slot == 0 && !extracting && accepts(stack); }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot != 0 ? ItemStack.EMPTY : extracting ? output : input;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) && insertInput(stack, simulate, null)
                    ? stack.copyWithCount(stack.getCount() - 1) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == 0 && extracting && amount > 0 ? takeOutput(simulate) : ItemStack.EMPTY;
        }
    }
}
