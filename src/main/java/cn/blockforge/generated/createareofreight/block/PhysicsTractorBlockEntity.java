// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.compat.sable.TractorRaycast;
import cn.blockforge.generated.createareofreight.compat.sable.TractorRigidConnection;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.TractorRuntime;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.simulated_team.simulated.util.extra_kinetics.ExtraBlockPos;
import dev.simulated_team.simulated.util.extra_kinetics.ExtraKinetics;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import java.util.List;
import java.util.UUID;

public final class PhysicsTractorBlockEntity extends KineticBlockEntity implements ExtraKinetics, BlockEntitySubLevelActor {
    private static final int ADJUSTMENT_WAKE_INTERVAL_TICKS = 30;

    private record Step(ServerSubLevel own, ServerSubLevel target, Vec3 sourceAnchor,
                        Vec3 targetAnchor, Quaterniond orientation, double ratedForce, long adjustmentRevision) {}
    private final ControlShaft control;
    private volatile Step step;
    private final TractorRigidConnection connection = new TractorRigidConnection();
    private Vec3 sourceAnchorBase = Vec3.ZERO;
    private Quaterniond heldOrientation = new Quaterniond();
    private volatile double displayForce;
    private UUID target;
    private Vec3 localPoint = Vec3.ZERO;
    private BlockPos grabbedBlock;
    private double holdDistance = 4;
    private int adjustmentDirection;
    private long adjustmentRevision;
    private long nextAdjustmentWakeTick;
    private long visualDistanceTick;
    private double maximum;
    private long lastTick = Long.MIN_VALUE;
    private int scanDelay;
    private int scanInterval;
    private boolean beamReady;
    private boolean tractionEnabled;
    private int syncDelay;
    private int lastSentHash;
    private Direction lastFacing;
    private volatile boolean physicsFailed;
    private volatile boolean overloaded;
    private boolean savedOverloaded;
    private boolean overloadPowerWasOff;
    private int overloadSteps;

    public PhysicsTractorBlockEntity(BlockPos pos, BlockState state) {
        super(GeneratedMod.PHYSICS_TRACTOR_BE.get(), pos, state);
        control = new ControlShaft(pos, state, this);
    }
    @Override public void setLevel(Level level) { super.setLevel(level); if (control != null) control.setLevel(level); }
    @Override public void initialize() {
        super.initialize();
        if (level instanceof ServerLevel server)
            cn.blockforge.generated.createareofreight.infrastructure.neoforge.TractorDisplaySources.sourceLoaded(server, worldPosition);
    }
    @Override public KineticBlockEntity getExtraKinetics() { return control; }
    @Override public boolean shouldConnectExtraKinetics() { return false; }
    @Override public String getExtraKineticsSaveName() { return "DistanceControl"; }
    @Override public float calculateStressApplied() { return lastStressApplied = (float) TractorParameters.STRESS_PER_RPM; }
    public float controlSpeed() { return control.getSpeed(); }
    public double ratedForce() { return maximum; }
    public double usage() { return TractorParameters.usage(displayForce, maximum); }
    public UUID targetId() { return target; }
    public Vec3 grabbedPoint() { return localPoint; }
    public double holdDistance() { return holdDistance; }
    public double visualHoldDistance(float partial) {
        if (level == null || !level.isClientSide() || target == null) return holdDistance;
        // Distance commands advance every tick, whereas snapshots arrive every ten ticks.
        // Predict only within that window so a smoothly adjusted tether cannot pulse at 2 Hz.
        double seconds = Math.clamp((level.getGameTime() + partial - visualDistanceTick) / 20, 0, .5);
        Direction facing = getBlockState().getValue(BlockStateProperties.FACING);
        double rate = -TractorParameters.controlVelocity(control.getSpeed())
                * TractorFacing.right(facing).getAxisDirection().getStep();
        return TractorParameters.distance(holdDistance + rate * seconds);
    }
    public boolean hasRigidConnection() { return connection.active(); }
    public boolean beamReady() { return beamReady; }
    public boolean tractionEnabled() { return tractionEnabled; }

    @Override public void tick() {
        if (level == null || lastTick == level.getGameTime()) return;
        lastTick = level.getGameTime();
        super.tick();
        control.tick();
        if (!(level instanceof ServerLevel server)) return;
        TractorRuntime.track(server, this);
        Direction facing = getBlockState().getValue(BlockStateProperties.FACING);
        if (lastFacing != null && facing != lastFacing) { release(); scanInterval = 0; }
        lastFacing = facing;
        boolean wasReady = beamReady, wasEnabled = tractionEnabled;
        UUID previousTarget = target;
        double available = TractorParameters.ratedForce(getSpeed(), isOverStressed() || isRemoved());
        beamReady = available > 0;
        boolean signal = level.hasNeighborSignal(worldPosition);
        if (overloaded) {
            if (!signal && !overloadPowerWasOff) {
                overloadPowerWasOff = true;
                setChanged();
            } else if (signal && overloadPowerWasOff) {
                overloaded = false;
                overloadPowerWasOff = false;
            }
        }
        if (overloaded != savedOverloaded) {
            savedOverloaded = overloaded;
            setChanged();
        }
        tractionEnabled = beamReady && signal && !overloaded;
        if (beamReady != wasReady || tractionEnabled != wasEnabled) scanInterval = 0;
        maximum = tractionEnabled ? available : 0;
        if (scanDelay > 0) scanDelay--;
        if (maximum == 0 || physicsFailed) {
            release();
            if (physicsFailed) scanDelay = 100;
            physicsFailed = false;
        }
        if (tractionEnabled) {
            var containing = Sable.HELPER.getContaining(this);
            ServerSubLevel own = containing instanceof ServerSubLevel body ? body : null;
            Vec3 localForward = Vec3.atLowerCornerOf(facing.getNormal());
            Vec3 emitter = Vec3.atCenterOf(worldPosition).add(localForward.scale(.51));
            Vec3 start = global(own, emitter);
            Vec3 forward = own == null ? localForward : own.logicalPose().transformNormal(localForward).normalize();
            var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(server);
            ServerSubLevel body = target != null && container != null && container.getSubLevel(target) instanceof ServerSubLevel b ? b : null;
            Step previousStep = step;
            if (target != null && (body == null || body.isRemoved() || previousStep != null && previousStep.own() != own
                    || TractorRuntime.sameAssemblyOnGameTick(server, own, body)
                    || TractorRuntime.protectedOnGameTick(server, body)
                    || grabbedBlock == null || !grabbedBlockExists(server)
                    || start.distanceToSqr(global(body, localPoint)) > 33 * 33
                    || !TractorRaycast.unobstructed(server, own, body, start, global(body, localPoint)))) {
                release(); body = null;
            }
            if (target == null && scanInterval-- <= 0 && scanDelay == 0) {
                scanInterval = 4;
                var hit = TractorRaycast.cast(server, own, start, start.add(forward.scale(TractorParameters.MAX_DISTANCE)));
                if (hit != null
                        && !TractorRuntime.sameAssemblyOnGameTick(server, own, hit.body())
                        && !TractorRuntime.protectedOnGameTick(server, hit.body())
                        && TractorRuntime.claim(server, hit.body(), this)) {
                    body = hit.body(); target = body.getUniqueId(); grabbedBlock = hit.blockPos();
                    localPoint = Vec3.atCenterOf(grabbedBlock);
                    heldOrientation = own == null ? new Quaterniond(body.logicalPose().orientation())
                            : new Quaterniond(own.logicalPose().orientation()).invert().mul(body.logicalPose().orientation());
                    Vec3 grabbedWorld = global(body, localPoint);
                    holdDistance = TractorParameters.distance(start.distanceTo(grabbedWorld));
                    Vec3 sourceAnchor = own == null ? grabbedWorld : own.logicalPose().transformPositionInverse(grabbedWorld);
                    sourceAnchorBase = sourceAnchor.subtract(localForward.scale(holdDistance));
                    setChanged();
                }
            }
            if (target != null && body != null) {
                double rate = -TractorParameters.controlVelocity(control.getSpeed())
                        * TractorFacing.right(facing).getAxisDirection().getStep();
                double next = TractorParameters.distance(holdDistance + rate / 20);
                int direction = Double.compare(next, holdDistance);
                if (direction != 0) {
                    // Keep the wake request visible even if physics skips this game tick.
                    if (direction != adjustmentDirection || lastTick >= nextAdjustmentWakeTick) {
                        adjustmentRevision++;
                        nextAdjustmentWakeTick = lastTick + ADJUSTMENT_WAKE_INTERVAL_TICKS;
                    }
                    holdDistance = next;
                    setChanged();
                }
                adjustmentDirection = direction;
                step = new Step(own, body, sourceAnchorBase.add(localForward.scale(holdDistance)), localPoint,
                        heldOrientation, maximum, adjustmentRevision);
            }
        }
        if (beamReady != wasReady || tractionEnabled != wasEnabled
                || !java.util.Objects.equals(previousTarget, target)) sendData();
        if (++syncDelay >= 10) {
            syncDelay = 0;
            int fingerprint = java.util.Objects.hash(target, Math.round(maximum), Math.round(usage()),
                    getSpeed(), control.getSpeed(), target == null ? 0 : Math.round(holdDistance * 100));
            if (fingerprint != lastSentHash) { lastSentHash = fingerprint; sendData(); }
            cn.blockforge.generated.createareofreight.infrastructure.neoforge.TractorDisplaySources.update(server, this);
        }
    }
    @Override public void sable$tick(ServerSubLevel body) { tick(); }

    public void release() {
        step = null; displayForce = 0;
        adjustmentDirection = 0;
        overloadSteps = 0;
        connection.clear();
        if (level instanceof ServerLevel server) TractorRuntime.release(server, target, this);
        boolean changed = target != null;
        target = null;
        grabbedBlock = null;
        if (changed && level != null && !level.isClientSide()) sendData();
    }

    void onRedstoneOff() {
        if (overloaded && !overloadPowerWasOff) {
            overloadPowerWasOff = true;
            setChanged();
        }
        release();
    }

    private boolean grabbedBlockExists(ServerLevel server) {
        var chunk = server.getChunkSource().getChunkNow(grabbedBlock.getX() >> 4, grabbedBlock.getZ() >> 4);
        return chunk != null && !chunk.getBlockState(grabbedBlock).isAir();
    }

    /** Create or update the locked frames before Sable solves the joint. */
    public void physicsStep(SubLevelPhysicsSystem system, double delta) {
        Step value = step;
        if (value == null || isRemoved() || isChunkUnloaded() || delta <= 0 || delta > .25
                || !Double.isFinite(delta) || value.target().isRemoved() || value.own() != null && value.own().isRemoved()
                || !TractorRuntime.allowedInPhysicsStep(system.getLevel(), value.target(), this)) {
            connection.clear(); displayForce = 0; return;
        }
        try {
            if (step != value) return;
            connection.update(system, value.own(), value.target(), value.sourceAnchor(), value.targetAnchor(),
                    value.orientation(), value.adjustmentRevision());
            if (step != value) connection.clear();
        } catch (RuntimeException exception) {
            connection.clear(); step = null; displayForce = 0; physicsFailed = true;
            com.mojang.logging.LogUtils.getLogger().warn("Tractor at {} released its target after a physics error", worldPosition, exception);
        }
    }

    public void sampleConnectionLoad(double delta) {
        Step value = step;
        double load = value == null ? 0 : connection.load(delta);
        displayForce = load;
        if (value == null || overloaded) return;
        overloadSteps = TractorParameters.overloadSteps(load, value.ratedForce(), overloadSteps);
        if (TractorParameters.tripsOverload(overloadSteps)) {
            overloaded = true;
            step = null;
            connection.clear();
        }
    }

    public static Vec3 global(ServerSubLevel body, Vec3 point) { return body == null ? point : body.logicalPose().transformPosition(point); }

    @Override protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("HoldDistance", holdDistance);
        if (overloaded) {
            tag.putBoolean("OverloadLocked", true);
            tag.putBoolean("OverloadPowerWasOff", overloadPowerWasOff);
        }
        if (clientPacket) {
            tag.putBoolean("BeamReady", beamReady); tag.putBoolean("TractionEnabled", tractionEnabled);
            tag.putDouble("MaximumForce", maximum); tag.putDouble("ActualForce", displayForce);
            if (target != null) { tag.putUUID("TractorTarget", target); tag.putDouble("GrabX", localPoint.x); tag.putDouble("GrabY", localPoint.y); tag.putDouble("GrabZ", localPoint.z); }
        }
    }
    @Override protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        holdDistance = TractorParameters.distance(tag.getDouble("HoldDistance"));
        overloaded = tag.getBoolean("OverloadLocked");
        savedOverloaded = overloaded;
        overloadPowerWasOff = overloaded && tag.getBoolean("OverloadPowerWasOff");
        if (clientPacket) {
            visualDistanceTick = level == null ? 0 : level.getGameTime();
            beamReady = tag.getBoolean("BeamReady"); tractionEnabled = tag.getBoolean("TractionEnabled");
            maximum = Math.clamp(tag.getDouble("MaximumForce"), 0, TractorParameters.MAX_FORCE);
            double load = tag.getDouble("ActualForce");
            displayForce = Double.isFinite(load) ? Math.max(0, load) : 0;
            target = tag.hasUUID("TractorTarget") ? tag.getUUID("TractorTarget") : null;
            localPoint = new Vec3(tag.getDouble("GrabX"), tag.getDouble("GrabY"), tag.getDouble("GrabZ"));
        }
    }
    @Override public void remove() {
        release();
        if (level instanceof ServerLevel server) TractorRuntime.untrack(server, this);
        super.remove();
    }
    @Override public void onChunkUnloaded() {
        release();
        if (level instanceof ServerLevel server) TractorRuntime.untrack(server, this);
        super.onChunkUnloaded();
    }
    @Override public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        super.addToGoggleTooltip(tooltip, sneaking);
        String state = overloaded ? "overloaded"
                : !beamReady ? "stopped" : !tractionEnabled ? "aiming" : target == null ? "searching" : "holding";
        tooltip.add(Component.translatable("tooltip.create_aerofreight.tractor_state",
                Component.translatable("tooltip.create_aerofreight.tractor_state." + state)));
        tooltip.add(Component.translatable("tooltip.create_aerofreight.tractor_maximum", Math.round(maximum)));
        tooltip.add(Component.translatable("tooltip.create_aerofreight.tractor_usage", Math.round(usage())));
        return true;
    }
    public static final class ControlShaft extends KineticBlockEntity implements ExtraKinetics.ExtraKineticsBlockEntity {
        private final PhysicsTractorBlockEntity parent;
        ControlShaft(BlockPos pos, BlockState state, PhysicsTractorBlockEntity parent) {
            super(GeneratedMod.PHYSICS_TRACTOR_BE.get(), new ExtraBlockPos(pos), state); this.parent = parent;
        }
        @Override public KineticBlockEntity getParentBlockEntity() { return parent; }
        @Override public float calculateStressApplied() { return lastStressApplied = (float) TractorParameters.CONTROL_STRESS_PER_RPM; }
        @Override public Component getKey() { return Component.translatable("block.create_aerofreight.tractor_control_shaft"); }
    }
}
