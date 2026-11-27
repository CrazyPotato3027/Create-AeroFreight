// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aeronautics 对接接口的物理端点。对 Create Aeronautics 的类只做运行时反射，
 * 这样未安装 Aeronautics 时本方块仍能安全加载；安装后则接入其激活连接器的搜索范围。
 */
public final class FreightDockingInterfaceBlockEntity extends BlockEntity implements BlockEntitySubLevelActor {
    private static final double DOCK_TIP_TOLERANCE = 0.30D;
    private static final double CONNECTOR_CAPTURE_DISTANCE_SQR = 16.0D;
    private static final double FRONT_CAPTURE_TOLERANCE = 0.05D;
    private static final double FINAL_POSITION_TOLERANCE = 0.04D;
    private static final double FINAL_ANGLE_TOLERANCE = Math.toRadians(1.0D);
    /** 超出该端点距离时只做平移牵引，避免远处物理体跟随连接器转向。 */
    private static final double ANGULAR_ALIGNMENT_START_DISTANCE = 1.25D;
    /** 进入该距离后使用完整姿态控制；中间区间使用平滑渐入。 */
    private static final double ANGULAR_ALIGNMENT_FULL_DISTANCE = 0.50D;
    /** 与航空学连接器脚展开速度接近的约束收紧时间，约七个游戏刻。 */
    private static final double CONSTRAINT_SMOOTHING_SECONDS = 0.35D;
    // 航空学 DockingConnectorPair 使用 0.8 的阻尼比；货柜接口保持相同的收敛手感。
    private static final double DOCKING_DAMPING_RATIO = 0.80D;
    private static final double PHYSICS_TICK_SECONDS = 1.0D / 20.0D;
    private static final double MAX_DOCKING_SPEED = 4.0D;
    private static final double MAX_DOCKING_ANGULAR_SPEED = 6.0D;
    private static final double ANTIPARALLEL_DOT_THRESHOLD = -0.999999D;
    private static final double QUARTER_TURN = Math.PI / 2.0D;
    private static final String CONNECTOR_CLASS_NAME =
            "dev.simulated_team.simulated.content.blocks.docking_connector.DockingConnectorBlockEntity";
    private static final String MOVEMENT_CONTEXT_CLASS_NAME = "dev.simulated_team.simulated.util.SimMovementContext";
    private static final Map<Object, FreightDockingInterfaceBlockEntity> CLAIMED_CONNECTORS =
            Collections.synchronizedMap(new IdentityHashMap<>());

    private static volatile ReflectionApi reflectionApi;
    private FixedConstraintHandle constraintHandle;
    private Object connector;
    private Object alignmentTarget;
    private volatile DockingTarget activeDockingTarget;
    private volatile ConstraintTransition constraintTransition;
    private ServerSubLevel connectorSubLevel;
    private int scanCooldown;
    private boolean magnetRegistered;
    private Level registeredMagnetLevel;
    private SectionPos registeredMagnetSection;

    public FreightDockingInterfaceBlockEntity(BlockPos pos, BlockState state) {
        super(GeneratedMod.FREIGHT_DOCKING_INTERFACE_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  FreightDockingInterfaceBlockEntity entity) {
        if (!(level instanceof ServerLevel serverLevel) || entity.isRemoved()) return;
        entity.tickDocking(level, serverLevel);
    }

    /** Sable 在物理子世界中不会走原版 ServerLevel ticker，必须通过该 actor 回调继续扫描。 */
    @Override
    public void sable$tick(ServerSubLevel subLevel) {
        if (isRemoved() || subLevel == null || !(subLevel.getLevel() instanceof ServerLevel serverLevel)) return;
        tickDocking(getLevel(), serverLevel);
    }

    /**
     * Sable 物理步内连续施加吸力与阻尼。目标搜索仍在服务端游戏刻执行，物理线程只读取不可变快照，
     * 避免旧实现每三刻追加一次大速度造成越过目标和往复颤抖。
     */
    @Override
    public void sable$physicsTick(ServerSubLevel subLevel, RigidBodyHandle handle, double delta) {
        ConstraintTransition transition = constraintTransition;
        if (transition != null && transition.physicsDriven()) {
            advanceConstraintTransition(delta);
            return;
        }
        DockingTarget target = activeDockingTarget;
        if (target == null || constraintHandle != null || handle == null || !handle.isValid()
                || subLevel == null || delta <= 0.0D || delta > 0.25D) return;
        applyPhysicsDockingStep(subLevel, handle, delta, target);
    }

    private void tickDocking(Level physicalLevel, ServerLevel serverLevel) {
        ConstraintTransition transition = constraintTransition;
        if (transition != null && !transition.physicsDriven()) {
            advanceConstraintTransition(PHYSICS_TICK_SECONDS);
        }
        ReflectionApi api = ReflectionApi.load();
        if (api != null) registerMagnet(physicalLevel, api);
        if (constraintTransition == null && constraintHandle != null && !constraintHandle.isValid()) {
            detach();
        }
        if (connector != null) {
            if (constraintHandle == null || !connectorStillValid(serverLevel)) detach();
            return;
        }
        if (scanCooldown-- > 0) return;
        scanCooldown = 2;
        tryDock(physicalLevel, serverLevel);
    }

    /** 按物理子世界的全局区段登记磁力点；货柜移动后必须同步迁移索引。 */
    private void registerMagnet(Level level, ReflectionApi api) {
        if (level == null || api == null) return;
        try {
            Vec3 localCenter = Vec3.atCenterOf(getBlockPos());
            Object context = api.getMovementContext.invoke(null, level, localCenter);
            Vec3 globalCenter = (Vec3) api.globalPosition.invoke(context);
            SectionPos section = SectionPos.of(globalCenter);
            BlockPos localPos = (BlockPos) api.localBlockPos.invoke(context);
            Object controller = api.magnetController.get(null);
            if (magnetRegistered && level == registeredMagnetLevel && section.equals(registeredMagnetSection)) return;
            if (magnetRegistered) {
                api.removeMagnet.invoke(controller, registeredMagnetLevel, registeredMagnetSection, getBlockPos());
            }
            api.addMagnet.invoke(controller, level, section, localPos);
            magnetRegistered = true;
            registeredMagnetLevel = level;
            registeredMagnetSection = section;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // 磁力图或物理子世界正在切换时，下一次 tick 重试。
        }
    }

    private void unregisterMagnet(Level level, ReflectionApi api) {
        if (!magnetRegistered || api == null) return;
        Level indexedLevel = registeredMagnetLevel != null ? registeredMagnetLevel : level;
        SectionPos indexedSection = registeredMagnetSection != null
                ? registeredMagnetSection : SectionPos.of(getBlockPos());
        if (indexedLevel != null) {
            try {
                api.removeMagnet.invoke(api.magnetController.get(null), indexedLevel, indexedSection, getBlockPos());
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // 磁力图正在卸载时无需额外处理。
            }
        }
        magnetRegistered = false;
        registeredMagnetLevel = null;
        registeredMagnetSection = null;
    }

    private void tryDock(Level physicalLevel, ServerLevel serverLevel) {
        ReflectionApi api = ReflectionApi.load();
        if (api == null) return;
        try {
            Vec3 tip = tipPosition(getBlockState(), getBlockPos());
            Object context = api.getMovementContext.invoke(null, physicalLevel, tip);
            Object magnetMap = api.magnetController.get(null);
            Iterable<?> nearby = (Iterable<?>) api.findNearby.invoke(magnetMap, context);
            SubLevel ownSubLevel = Sable.HELPER.getContaining(this);
            DockCandidate closest = null;
            for (Object nearbyContext : nearby) {
                SubLevel candidateSubLevel = (SubLevel) api.subLevel.invoke(nearbyContext);
                if (candidateSubLevel == ownSubLevel) continue;
                BlockPos candidatePos = (BlockPos) api.localBlockPos.invoke(nearbyContext);
                Level candidateLevel = (Level) api.level.invoke(nearbyContext);
                // 磁力索引在子世界卸载边界可能短暂保留旧候选。读取方块实体前只接受
                // 已经自然加载的候选区块，避免 getBlockEntity 隐式取得远端区块。
                if (!candidateLevel.hasChunkAt(candidatePos)) continue;
                BlockEntity candidate = candidateLevel.getBlockEntity(candidatePos);
                FreightDockingInterfaceBlockEntity claimant = CLAIMED_CONNECTORS.get(candidate);
                if (candidate == null || !api.connectorClass.isInstance(candidate)
                        || claimant != null && claimant != this) continue;
                if (!(boolean) api.isExtended.invoke(candidate)
                        || !(boolean) api.magnetActive.invoke(candidate)
                        || (boolean) api.hasOtherConnector.invoke(candidate)) continue;
                Vec3 candidateTip = (Vec3) api.getTipPosition.invoke(candidate);
                Vec3 ownGlobalTip = globalPosition(ownSubLevel, tip);
                Vec3 candidateGlobalTip = globalPosition(candidateSubLevel, candidateTip);
                double distanceSqr = ownGlobalTip.distanceToSqr(candidateGlobalTip);
                if (distanceSqr > CONNECTOR_CAPTURE_DISTANCE_SQR) continue;
                Direction candidateFacing = candidate.getBlockState().getValue(BlockStateProperties.FACING);
                Vector3d ownNormal = globalDirection(ownSubLevel,
                        getBlockState().getValue(BlockStateProperties.FACING));
                Vector3d candidateNormal = globalDirection(candidateSubLevel, candidateFacing);
                // 与航空学连接器一致，只吸附大致相向的对接面，避免侧面或背面的连接器抢占目标。
                if (ownNormal.dot(candidateNormal) >= 0.0D) continue;
                Vector3d separation = new Vector3d(
                        candidateGlobalTip.x - ownGlobalTip.x,
                        candidateGlobalTip.y - ownGlobalTip.y,
                        candidateGlobalTip.z - ownGlobalTip.z);
                if (!isMutuallyInFront(separation, ownNormal, candidateNormal, distanceSqr)) continue;
                DockCandidate compatible = new DockCandidate(candidate, candidateSubLevel, candidateTip, distanceSqr);
                // 对齐期间固定使用最初认领的连接器，避免两个邻近连接器因距离交替而让货柜翻面。
                if (candidate == alignmentTarget) {
                    closest = compatible;
                    break;
                }
                if (closest == null || distanceSqr < closest.distanceSqr()) closest = compatible;
            }
            if (closest == null) {
                releaseAlignmentClaim();
                return;
            }
            Object candidate = closest.connector();
            claimAlignmentTarget(candidate);
            SubLevel candidateSubLevel = closest.subLevel();
            Vec3 candidateTip = closest.tip();
            if (!isDockGeometryAligned(ownSubLevel, getBlockState().getValue(BlockStateProperties.FACING),
                    tip, candidateSubLevel,
                    ((BlockEntity) candidate).getBlockState().getValue(BlockStateProperties.FACING), candidateTip,
                    api.dockingAngleTolerance(), api.dockingDistanceTolerance())) {
                // 使用带阻尼的线速度和角速度逐步吸附；只有进入很小误差范围后才做最终精确校正。
                if (alignForDock(serverLevel, candidate, ownSubLevel, candidateSubLevel,
                        tip, candidateTip, api)) {
                    scanCooldown = 0;
                } else {
                    releaseAlignmentClaim();
                }
                return;
            }
            if (addConstraint(serverLevel, candidate, ownSubLevel, candidateSubLevel, tip, candidateTip, api)) {
                CLAIMED_CONNECTORS.put(candidate, this);
                alignmentTarget = null;
                activeDockingTarget = null;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Aeronautics 版本不匹配或物理子世界正在卸载时，下一次扫描重试。
        }
    }

    private void applyPhysicsDockingStep(ServerSubLevel body, RigidBodyHandle handle, double delta,
                                         DockingTarget target) {
        Vec3 ownGlobalTip = globalPosition(body, target.ownTip());
        Vec3 targetGlobalTip = globalPosition(target.candidateSubLevel(), target.candidateTip());
        Vector3d positionError = new Vector3d(targetGlobalTip.x - ownGlobalTip.x,
                targetGlobalTip.y - ownGlobalTip.y, targetGlobalTip.z - ownGlobalTip.z);
        double distance = positionError.length();
        if (distance < 1.0E-8D || distance * distance > CONNECTOR_CAPTURE_DISTANCE_SQR) return;

        Vector3d currentForward = globalDirection(body, target.ownFacing());
        Vector3d targetNormal = globalDirection(target.candidateSubLevel(), target.candidateFacing());
        Vector3d relativePosition = new Vector3d(positionError).negate();
        Vector3d magneticForce = dockingConnectorForce(relativePosition, currentForward, targetNormal,
                target.strength());
        double mass = Math.max(1.0D, body.getMassTracker().getMass());
        Vector3d linearAcceleration = magneticForce.div(mass, new Vector3d());

        // 使用两个连接点而非两个质心的相对速度。旋转物理体时，ω×r 产生的端点速度也参与阻尼，
        // 与 Simulated MagnetPair 的临界阻尼目的相同，且不会把旋转误差错误转换为平移目标跳变。
        Vector3d ownPointVelocity = pointVelocity(body, handle, target.ownTip());
        Vector3d targetPointVelocity = pointVelocity(target.candidateSubLevel(), target.candidateTip());
        Vector3d relativePointVelocity = targetPointVelocity.sub(ownPointVelocity, new Vector3d());
        double linearSpringPerMass = target.strength()
                * dockingConnectorForceDistanceScale(distance) / mass;
        linearAcceleration.fma(2.0D * DOCKING_DAMPING_RATIO * Math.sqrt(linearSpringPerMass),
                relativePointVelocity);
        clampLength(linearAcceleration, target.linearAccelerationLimit());

        Vector3d angularAcceleration = new Vector3d();
        double alignmentBlend = angularAlignmentBlend(distance);
        if (alignmentBlend > 0.0D) {
            Vector3d desiredForward = new Vector3d(targetNormal).negate();
            Quaterniond currentBodyOrientation = bodyOrientation(body);
            Quaterniond correction = dockingCorrection(body, target.ownFacing(), currentForward, desiredForward,
                    target.candidateSubLevel(), target.candidateFacing());
            Quaterniond targetBodyOrientation = correction.mul(currentBodyOrientation).normalize();
            Vector3d orientationError = angularError(body.logicalPose().orientation(), targetBodyOrientation);
            double angularStiffness = target.strength()
                    * dockingConnectorTorqueDistanceScale(distance) * alignmentBlend;
            angularAcceleration.set(orientationError).mul(angularStiffness);
            Vector3d relativeAngularVelocity = angularVelocity(target.candidateSubLevel())
                    .sub(handle.getAngularVelocity(), new Vector3d());
            angularAcceleration.fma(2.0D * DOCKING_DAMPING_RATIO * Math.sqrt(angularStiffness),
                    relativeAngularVelocity);
            clampLength(angularAcceleration, target.angularAccelerationLimit() * alignmentBlend);
        }

        handle.addLinearAndAngularVelocity(new Vector3d(linearAcceleration).mul(delta),
                angularAcceleration.mul(delta));
    }

    private static Vector3d pointVelocity(SubLevel subLevel, Vec3 localPoint) {
        if (!(subLevel instanceof ServerSubLevel body)) return new Vector3d();
        RigidBodyHandle handle = RigidBodyHandle.of(body);
        return handle == null || !handle.isValid() ? new Vector3d() : pointVelocity(body, handle, localPoint);
    }

    private static Vector3d pointVelocity(ServerSubLevel body, RigidBodyHandle handle, Vec3 localPoint) {
        Vec3 globalPoint = globalPosition(body, localPoint);
        Vector3d lever = new Vector3d(globalPoint.x, globalPoint.y, globalPoint.z)
                .sub(body.logicalPose().position());
        Vector3d rotationalVelocity = handle.getAngularVelocity(new Vector3d()).cross(lever, new Vector3d());
        return rotationalVelocity.add(handle.getLinearVelocity(new Vector3d()));
    }

    private static Vector3d angularVelocity(SubLevel subLevel) {
        if (!(subLevel instanceof ServerSubLevel body)) return new Vector3d();
        RigidBodyHandle handle = RigidBodyHandle.of(body);
        return handle == null || !handle.isValid() ? new Vector3d() : handle.getAngularVelocity(new Vector3d());
    }

    private static double angularAlignmentBlend(double distance) {
        double span = ANGULAR_ALIGNMENT_START_DISTANCE - ANGULAR_ALIGNMENT_FULL_DISTANCE;
        if (span <= 0.0D || distance >= ANGULAR_ALIGNMENT_START_DISTANCE) return 0.0D;
        if (distance <= ANGULAR_ALIGNMENT_FULL_DISTANCE) return 1.0D;
        double value = (ANGULAR_ALIGNMENT_START_DISTANCE - distance) / span;
        return value * value * (3.0D - 2.0D * value);
    }

    private boolean alignForDock(ServerLevel level, Object candidate, SubLevel ownSubLevel,
                                  SubLevel candidateSubLevel, Vec3 ownTip, Vec3 candidateTip,
                                  ReflectionApi api) throws ReflectiveOperationException {
        ServerSubLevel ownBody = ownSubLevel instanceof ServerSubLevel server ? server : null;
        ServerSubLevel candidateBody = candidateSubLevel instanceof ServerSubLevel server ? server : null;
        if (ownBody == null && candidateBody == null) return false;

        // 货柜接口所在的物理体是主动调整的一方；只有接口不在物理体中时才退回移动连接器。
        ServerSubLevel body = ownBody != null ? ownBody : candidateBody;
        boolean movingOwnBody = ownBody != null;
        Vec3 bodyTip = movingOwnBody ? ownTip : candidateTip;
        Vec3 targetTip = movingOwnBody
                ? globalPosition(candidateSubLevel, candidateTip)
                : globalPosition(ownSubLevel, ownTip);
        Direction ownFacing = getBlockState().getValue(BlockStateProperties.FACING);
        Direction candidateFacing = ((BlockEntity) candidate).getBlockState()
                .getValue(BlockStateProperties.FACING);
        SubLevel targetSubLevel = movingOwnBody ? candidateSubLevel : ownSubLevel;
        Direction targetFacing = movingOwnBody ? candidateFacing : ownFacing;
        Direction bodyFacing = movingOwnBody ? ownFacing : candidateFacing;
        Direction desiredFacing = targetFacing.getOpposite();

        if (movingOwnBody) {
            activeDockingTarget = new DockingTarget(candidate, candidateSubLevel, ownTip, candidateTip,
                    ownFacing, candidateFacing, api.dockingStrength(), api.dockingLinearAccelerationLimit(),
                    api.dockingAngularAccelerationLimit());
            return true;
        }
        activeDockingTarget = null;

        Vector3d currentForward = globalDirection(body, bodyFacing);
        Vector3d desiredForward = globalDirection(targetSubLevel, desiredFacing);
        Quaterniond currentBodyOrientation = bodyOrientation(body);
        Quaterniond correction = dockingCorrection(body, bodyFacing, currentForward, desiredForward,
                targetSubLevel, targetFacing);
        Quaterniond targetBodyOrientation = correction.mul(currentBodyOrientation).normalize();
        Vector3d scaledLocalTip = new Vector3d(bodyTip.x, bodyTip.y, bodyTip.z)
                .sub(body.logicalPose().rotationPoint()).mul(body.logicalPose().scale());
        Vector3d rotatedTip = targetBodyOrientation.transform(scaledLocalTip);
        Vector3d targetPosition = new Vector3d(targetTip.x, targetTip.y, targetTip.z).sub(rotatedTip);
        RigidBodyHandle handle = RigidBodyHandle.of(body);
        if (handle == null || !handle.isValid()) return false;

        Vector3d positionError = targetPosition.sub(body.logicalPose().position(), new Vector3d());
        Vector3d angularError = angularError(body.logicalPose().orientation(), targetBodyOrientation);
        if (positionError.lengthSquared() <= FINAL_POSITION_TOLERANCE * FINAL_POSITION_TOLERANCE
                && angularError.lengthSquared() <= FINAL_ANGLE_TOLERANCE * FINAL_ANGLE_TOLERANCE) {
            // 最后几厘米内一次性消除浮点误差，下一 tick 以完全重合的表面锚点建立固定约束。
            handle.teleport(targetPosition, targetBodyOrientation);
            return true;
        }

        double mass = Math.max(1.0D, body.getMassTracker().getMass());
        Vector3d relativePosition = new Vector3d(positionError).negate();
        Vector3d targetNormal = new Vector3d(desiredForward).negate();
        Vector3d magneticForce = dockingConnectorForce(relativePosition, currentForward, targetNormal,
                api.dockingStrength());
        double acceleration = Math.min(api.dockingLinearAccelerationLimit(), magneticForce.length() / mass);
        Vector3d linearStep = dockingLinearVelocityStep(
                positionError, magneticForce, handle.getLinearVelocity(), acceleration);
        double torqueAcceleration = Math.min(api.dockingAngularAccelerationLimit(),
                api.dockingStrength() * dockingConnectorTorqueDistanceScale(positionError.length()));
        Vector3d angularStep = dockingAngularVelocityStep(
                angularError, handle.getAngularVelocity(), torqueAcceleration);
        handle.addLinearAndAngularVelocity(linearStep, angularStep);
        return true;
    }

    /**
     * 使用航空学对接连接器的 strength 和线性加速度上限计算吸附速度。
     * sqrt(2as) 让物理体在剩余距离内具有可制动的目标速度，避免提高吸力后反复越过对接面。
     */
    private static Vector3d dockingLinearVelocityStep(Vector3d positionError, Vector3d magneticForce,
                                                       org.joml.Vector3dc currentVelocity,
                                                       double acceleration) {
        double distance = positionError.length();
        if (distance < 1.0E-8D || acceleration <= 0.0D) return new Vector3d();
        double targetSpeed = Math.min(MAX_DOCKING_SPEED, Math.sqrt(2.0D * acceleration * distance));
        Vector3d attraction = magneticForce.lengthSquared() > 1.0E-12D
                && magneticForce.dot(positionError) > 0.0D ? magneticForce : positionError;
        Vector3d targetVelocity = new Vector3d(attraction).normalize(targetSpeed);
        Vector3d velocityStep = targetVelocity.sub(currentVelocity).mul(DOCKING_DAMPING_RATIO);
        clampLength(velocityStep, acceleration * PHYSICS_TICK_SECONDS);
        return velocityStep;
    }

    /**
     * 与 Simulated DockingConnectorPair#getForce 相同的偶极磁力与距离衰减公式。
     * relativePosition 的方向为当前接口端点减去目标端点。
     */
    private static Vector3d dockingConnectorForce(Vector3d relativePosition, Vector3d firstNormal,
                                                   Vector3d secondNormal, double strength) {
        double distance = relativePosition.length();
        if (distance < 1.0E-8D || strength <= 0.0D) return new Vector3d();
        double momentLength = Math.sqrt(strength);
        Vector3d moment1 = new Vector3d(firstNormal).normalize(momentLength);
        Vector3d moment2 = new Vector3d(secondNormal).normalize(momentLength);
        double firstAlongSeparation = moment1.dot(relativePosition);
        double secondAlongSeparation = moment2.dot(relativePosition);
        Vector3d force = new Vector3d(moment2).mul(-0.5D * firstAlongSeparation)
                .fma(-0.5D * secondAlongSeparation, moment1)
                .fma(moment1.dot(moment2), relativePosition)
                .fma(3.0D * firstAlongSeparation * secondAlongSeparation
                                / (relativePosition.lengthSquared() + 1.0E-12D),
                        relativePosition);
        return force.mul(dockingConnectorForceDistanceScale(distance) / 3.0D);
    }

    /** DockingConnectorPair 的 4 / (1 + max(0, d - 0.25))^4。 */
    private static double dockingConnectorForceDistanceScale(double distance) {
        double denominator = 1.0D + Math.max(0.0D, distance - 0.25D);
        double squared = denominator * denominator;
        return 4.0D / (squared * squared);
    }

    /** DockingConnectorPair 的 1 / (1 + max(0, d - 0.5))^2。 */
    private static double dockingConnectorTorqueDistanceScale(double distance) {
        double denominator = 1.0D + Math.max(0.0D, distance - 0.5D);
        return 1.0D / (denominator * denominator);
    }

    /**
     * 使用航空学对接连接器的角加速度上限进行快速旋转，并按剩余角度提前制动。
     * 这样扭矩明显强于旧的固定 0.08 速度步长，同时不会在目标姿态两侧持续摆动。
     */
    private static Vector3d dockingAngularVelocityStep(Vector3d angularError,
                                                        org.joml.Vector3dc currentVelocity,
                                                        double angularAcceleration) {
        double angle = angularError.length();
        if (angle < 1.0E-8D || angularAcceleration <= 0.0D) return new Vector3d();
        double targetSpeed = Math.min(MAX_DOCKING_ANGULAR_SPEED,
                Math.sqrt(2.0D * angularAcceleration * angle));
        Vector3d targetVelocity = angularError.mul(targetSpeed / angle, new Vector3d());
        Vector3d velocityStep = targetVelocity.sub(currentVelocity).mul(DOCKING_DAMPING_RATIO);
        clampLength(velocityStep, angularAcceleration * PHYSICS_TICK_SECONDS);
        return velocityStep;
    }

    /**
     * 两个端点必须分别位于对方对接面的正面。只在端点已经进入最终贴合范围时允许投影接近零，
     * 防止距离收敛至零的最后一个物理刻错误丢失目标。
     */
    private static boolean isMutuallyInFront(Vector3d ownToCandidate, Vector3d ownNormal,
                                              Vector3d candidateNormal, double distanceSqr) {
        if (distanceSqr <= DOCK_TIP_TOLERANCE * DOCK_TIP_TOLERANCE) return true;
        return ownToCandidate.dot(ownNormal) > FRONT_CAPTURE_TOLERANCE
                && ownToCandidate.dot(candidateNormal) < -FRONT_CAPTURE_TOLERANCE;
    }

    private void claimAlignmentTarget(Object candidate) {
        if (alignmentTarget == candidate) return;
        releaseAlignmentClaim();
        CLAIMED_CONNECTORS.put(candidate, this);
        alignmentTarget = candidate;
    }

    private void releaseAlignmentClaim() {
        activeDockingTarget = null;
        if (alignmentTarget != null) {
            CLAIMED_CONNECTORS.remove(alignmentTarget, this);
            alignmentTarget = null;
        }
    }

    /** 返回从当前姿态旋转到目标姿态的最短轴角向量。 */
    private static Vector3d angularError(Quaterniond current, Quaterniond target) {
        Quaterniond delta = new Quaterniond(target).mul(new Quaterniond(current).conjugate()).normalize();
        if (delta.w < 0.0D) delta.set(-delta.x, -delta.y, -delta.z, -delta.w);
        double w = Math.max(-1.0D, Math.min(1.0D, delta.w));
        double angle = 2.0D * Math.acos(w);
        double sinHalf = Math.sqrt(Math.max(0.0D, 1.0D - w * w));
        if (sinHalf < 1.0E-8D || angle < 1.0E-8D) return new Vector3d();
        return new Vector3d(delta.x / sinHalf, delta.y / sinHalf, delta.z / sinHalf).mul(angle);
    }

    private static void clampLength(Vector3d vector, double maximum) {
        double lengthSquared = vector.lengthSquared();
        if (lengthSquared > maximum * maximum) vector.mul(maximum / Math.sqrt(lengthSquared));
    }

    private synchronized boolean addConstraint(ServerLevel level, Object candidate, SubLevel ownSubLevel,
                                               SubLevel candidateSubLevel, Vec3 ownTip, Vec3 candidateTip,
                                               ReflectionApi api) throws ReflectiveOperationException {
        ServerSubLevel ownBody = ownSubLevel instanceof ServerSubLevel server ? server : null;
        ServerSubLevel candidateBody = candidateSubLevel instanceof ServerSubLevel server ? server : null;
        if (ownBody == null && candidateBody == null) return false;
        // 两端都在同一物理子世界时无需重复创建约束；只有跨物理体连接才锁为刚性整体。
        if (ownBody != null && ownBody == candidateBody) return false;

        PhysicsPipeline pipeline = new ServerSubLevelContainerAccess(level).pipeline();
        if (pipeline == null) return false;

        Direction ownFacing = getBlockState().getValue(BlockStateProperties.FACING);
        Direction candidateFacing = ((BlockEntity) candidate).getBlockState()
                .getValue(BlockStateProperties.FACING);

        // 保存真正的目标姿态，而不是把刚进入容差时仍带误差的当前姿态固化到约束中。
        Quaterniond desiredOwnOrientation = bodyOrientation(ownBody);
        Quaterniond desiredCandidateOrientation = bodyOrientation(candidateBody);
        if (ownBody != null) {
            desiredOwnOrientation = desiredBodyOrientation(ownBody, ownFacing,
                    candidateSubLevel, candidateFacing);
        } else if (candidateBody != null) {
            desiredCandidateOrientation = desiredBodyOrientation(candidateBody, candidateFacing,
                    ownSubLevel, ownFacing);
        }

        ServerSubLevel first = ownBody;
        ServerSubLevel second = candidateBody;
        Vector3d firstAnchor = new Vector3d(ownTip.x, ownTip.y, ownTip.z);
        Vector3d targetSecondAnchor = candidateBody == null
                ? globalVector(candidateSubLevel, candidateTip)
                : new Vector3d(candidateTip.x, candidateTip.y, candidateTip.z);
        Quaterniond desiredFirstOrientation = desiredOwnOrientation;
        Quaterniond desiredSecondOrientation = desiredCandidateOrientation;

        // Sable 固定约束要求第一个端点属于物理体。接口在主世界、连接器在物理体时交换两端。
        if (first == null) {
            first = candidateBody;
            second = null;
            firstAnchor = new Vector3d(candidateTip.x, candidateTip.y, candidateTip.z);
            targetSecondAnchor = globalVector(ownSubLevel, ownTip);
            desiredFirstOrientation = desiredCandidateOrientation;
            desiredSecondOrientation = desiredOwnOrientation;
        }

        // 起始第二锚点选择为第一锚点当前所在的位置，使刚建立的约束完全无跳变；随后再把它
        // 平滑移回真实对接面锚点。这样既使用精确表面坐标，又不会在锁定瞬间猛拉物理体。
        Vec3 firstGlobalTip = first == ownBody
                ? globalPosition(ownSubLevel, ownTip)
                : globalPosition(candidateSubLevel, candidateTip);
        Vector3d initialSecondAnchor = constraintAnchorForGlobal(second, firstGlobalTip);
        Quaterniond initialRelativeOrientation = relativeOrientation(first, second);
        Quaterniond targetRelativeOrientation = relativeOrientation(
                desiredFirstOrientation, desiredSecondOrientation);

        ConstraintTransition transition = new ConstraintTransition(pipeline, first, second,
                firstAnchor, initialSecondAnchor, targetSecondAnchor,
                initialRelativeOrientation, targetRelativeOrientation,
                candidate, api, ownBody != null, 0.0D);
        connector = candidate;
        connectorSubLevel = candidateBody;
        constraintTransition = transition;
        if (!replaceConstraint(transition, 0.0D)) {
            constraintTransition = null;
            connector = null;
            connectorSubLevel = null;
            return false;
        }
        setConnectorConstraintState(transition, true);
        return true;
    }

    /**
     * 按原生 ConstraintSmoother 的节奏逐步收紧固定约束：位置使用进度平方，姿态以两倍
     * 位置进度提前完成。过渡结束后保留最终约束，不再产生每物理步重建的持续开销。
     */
    private synchronized void advanceConstraintTransition(double delta) {
        ConstraintTransition transition = constraintTransition;
        if (transition == null || !Double.isFinite(delta) || delta <= 0.0D || delta > 0.25D) return;
        double elapsed = Math.min(CONSTRAINT_SMOOTHING_SECONDS, transition.elapsedSeconds() + delta);
        ConstraintTransition advanced = transition.withElapsedSeconds(elapsed);
        constraintTransition = advanced;
        double extension = Math.min(1.0D, elapsed / CONSTRAINT_SMOOTHING_SECONDS);
        if (!replaceConstraint(advanced, extension)) {
            detach();
            return;
        }
        setConnectorConstraintState(advanced, true);
        if (extension >= 1.0D) constraintTransition = null;
    }

    private boolean replaceConstraint(ConstraintTransition transition, double extension) {
        double positionProgress = Math.max(0.0D, Math.min(1.0D, extension));
        positionProgress *= positionProgress;
        double orientationProgress = Math.min(1.0D, positionProgress * 2.0D);
        Vector3d secondAnchor = new Vector3d(transition.initialSecondAnchor())
                .lerp(transition.targetSecondAnchor(), positionProgress);
        Quaterniond orientation = new Quaterniond(transition.initialRelativeOrientation())
                .slerp(transition.targetRelativeOrientation(), orientationProgress)
                .normalize();

        if (constraintHandle != null) constraintHandle.remove();
        FixedConstraintConfiguration configuration = new FixedConstraintConfiguration(
                transition.firstAnchor(), secondAnchor, orientation);
        constraintHandle = transition.pipeline().addConstraint(
                transition.first(), transition.second(), configuration);
        return constraintHandle != null && constraintHandle.isValid();
    }

    private void setConnectorConstraintState(ConstraintTransition transition, boolean locked) {
        try {
            transition.api().connectorConstraintHandle.setAccessible(true);
            transition.api().connectorConstraintHandle.set(transition.candidate(), constraintHandle);
            if (transition.api().connectorVirtualLock != null) {
                transition.api().connectorVirtualLock.setAccessible(true);
                transition.api().connectorVirtualLock.setBoolean(transition.candidate(), locked);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // 连接器可能在本物理步内卸载；常规有效性检查会在下一服务端 tick 清理约束。
        }
    }

    private static Quaterniond desiredBodyOrientation(ServerSubLevel body, Direction bodyFacing,
                                                      SubLevel targetSubLevel, Direction targetFacing) {
        Vector3d currentForward = globalDirection(body, bodyFacing);
        Vector3d desiredForward = globalDirection(targetSubLevel, targetFacing.getOpposite());
        Quaterniond currentOrientation = bodyOrientation(body);
        Quaterniond correction = dockingCorrection(body, bodyFacing, currentForward, desiredForward,
                targetSubLevel, targetFacing);
        return correction.mul(currentOrientation).normalize();
    }

    private static Vector3d constraintAnchorForGlobal(ServerSubLevel body, Vec3 globalPoint) {
        Vector3d point = new Vector3d(globalPoint.x, globalPoint.y, globalPoint.z);
        return body == null ? point : body.logicalPose().transformPositionInverse(point, new Vector3d());
    }

    private static Vector3d globalVector(SubLevel subLevel, Vec3 localPoint) {
        Vec3 global = globalPosition(subLevel, localPoint);
        return new Vector3d(global.x, global.y, global.z);
    }

    /**
     * 返回 Sable 固定约束所需的第一物理体到第二物理体的相对姿态。
     * 约束创建前两端已经通过 dockingCorrection 完成对接面和边方向的精确校正，
     * 因此这里必须依据当前物理体姿态计算，而不能再次叠加方块 FACING 旋转。
     */
    private static Quaterniond relativeOrientation(ServerSubLevel first, ServerSubLevel second) {
        return relativeOrientation(bodyOrientation(first), bodyOrientation(second));
    }

    private static Quaterniond relativeOrientation(Quaterniond firstOrientation,
                                                   Quaterniond secondOrientation) {
        // 与 Create Aeronautics 的 DockingConnectorPair 一致：inverse(q1) * q2。
        // JOML 的 mul 顺序不可交换，必须保持第一物理体到第二物理体的局部关系。
        return new Quaterniond(firstOrientation).conjugate().mul(secondOrientation).normalize();
    }

    /** 对接面按 Simulated 配置容差贴合，边方向只需落在最近的 90° 等价网格姿态。 */
    private static boolean isDockGeometryAligned(SubLevel firstSubLevel, Direction firstFacing,
                                                   Vec3 firstTip, SubLevel secondSubLevel,
                                                   Direction secondFacing, Vec3 secondTip,
                                                   double angleTolerance, double distanceTolerance) {
        Vector3d firstNormal = globalDirection(firstSubLevel, firstFacing);
        Vector3d secondNormal = globalDirection(secondSubLevel, secondFacing);
        double faceAngle = Math.acos(clampUnit(-firstNormal.dot(secondNormal)));
        if (faceAngle > angleTolerance) return false;

        Vector3d firstEdge = globalDirection(firstSubLevel, edgeDirection(firstFacing));
        Vector3d secondEdge = globalDirection(secondSubLevel, edgeDirection(secondFacing));
        double rollError = faceRollError(firstEdge, secondEdge, firstNormal);
        if (Math.abs(rollError) > angleTolerance) return false;

        Vec3 firstGlobalTip = globalPosition(firstSubLevel, firstTip);
        Vec3 secondGlobalTip = globalPosition(secondSubLevel, secondTip);
        return firstGlobalTip.distanceToSqr(secondGlobalTip) <= distanceTolerance * distanceTolerance;
    }

    /**
     * 先对齐对接面法线，再绕法线校正方块边方向；这与连接器的网格姿态对齐一致，
     * 可避免法线相同但方块发生 90 度滚转时仍建立刚性连接。
     */
    private static Quaterniond dockingCorrection(ServerSubLevel body, Direction bodyFacing,
                                                  Vector3d currentForward, Vector3d desiredForward,
                                                  SubLevel targetSubLevel, Direction targetFacing) {
        Vector3d localEdge = directionVector(edgeDirection(bodyFacing));
        Quaterniond currentOrientation = bodyOrientation(body);
        Vector3d currentEdge = currentOrientation.transform(localEdge).normalize();
        Vector3d targetEdge = globalDirection(targetSubLevel, edgeDirection(targetFacing));
        Vector3d forward = new Vector3d(desiredForward).normalize();

        // rotationTo 在接近 180° 时会从多个等价旋转轴中随机受浮点误差影响。
        // 明确使用货柜表面的边方向作为反向旋转轴，可保证正面始终转向目标对接面。
        Quaterniond faceCorrection = stableFaceRotation(
                new Vector3d(currentForward).normalize(), forward, currentEdge);
        Vector3d correctedEdge = projectOntoFace(faceCorrection.transform(new Vector3d(currentEdge)), forward);
        Vector3d projectedTargetEdge = projectOntoFace(new Vector3d(targetEdge), forward);
        if (correctedEdge.lengthSquared() < 1.0E-12D || projectedTargetEdge.lengthSquared() < 1.0E-12D) {
            return faceCorrection.normalize();
        }
        correctedEdge.normalize();
        projectedTargetEdge.normalize();
        double cosine = Math.max(-1.0D, Math.min(1.0D, correctedEdge.dot(projectedTargetEdge)));
        double sine = forward.dot(new Vector3d(correctedEdge).cross(projectedTargetEdge));
        double edgeAngle = nearestQuarterTurn(Math.atan2(sine, cosine));
        Quaterniond edgeCorrection = new Quaterniond().fromAxisAngleRad(
                forward.x, forward.y, forward.z, edgeAngle);
        return edgeCorrection.mul(faceCorrection).normalize();
    }

    private static double faceRollError(Vector3d firstEdge, Vector3d secondEdge, Vector3d faceNormal) {
        Vector3d first = projectOntoFace(new Vector3d(firstEdge), faceNormal);
        Vector3d second = projectOntoFace(new Vector3d(secondEdge), faceNormal);
        if (first.lengthSquared() < 1.0E-12D || second.lengthSquared() < 1.0E-12D) return 0.0D;
        first.normalize();
        second.normalize();
        double cosine = clampUnit(first.dot(second));
        double sine = faceNormal.dot(new Vector3d(first).cross(second));
        return nearestQuarterTurn(Math.atan2(sine, cosine));
    }

    private static double nearestQuarterTurn(double angle) {
        return angle - Math.rint(angle / QUARTER_TURN) * QUARTER_TURN;
    }

    private static double clampUnit(double value) {
        return Math.max(-1.0D, Math.min(1.0D, value));
    }

    private static Quaterniond stableFaceRotation(Vector3d from, Vector3d to, Vector3d preferredAxis) {
        double dot = Math.max(-1.0D, Math.min(1.0D, from.dot(to)));
        if (dot > 1.0D - 1.0E-12D) return new Quaterniond();
        if (dot < ANTIPARALLEL_DOT_THRESHOLD) {
            Vector3d axis = projectOntoFace(new Vector3d(preferredAxis), from);
            if (axis.lengthSquared() < 1.0E-12D) axis = perpendicularAxis(from);
            axis.normalize();
            return new Quaterniond().fromAxisAngleRad(axis.x, axis.y, axis.z, Math.PI);
        }
        Vector3d axis = new Vector3d(from).cross(to).normalize();
        return new Quaterniond().fromAxisAngleRad(axis.x, axis.y, axis.z, Math.acos(dot));
    }

    private static Vector3d perpendicularAxis(Vector3d direction) {
        Vector3d reference = Math.abs(direction.y) < 0.9D
                ? new Vector3d(0.0D, 1.0D, 0.0D)
                : new Vector3d(1.0D, 0.0D, 0.0D);
        return direction.cross(reference, new Vector3d()).normalize();
    }

    private static Vector3d projectOntoFace(Vector3d vector, Vector3d normal) {
        return vector.fma(-vector.dot(normal), normal);
    }

    private static Direction edgeDirection(Direction facing) {
        return facing.getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
    }

    private static Vector3d directionVector(Direction direction) {
        return new Vector3d(direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }

    private static Vector3d globalDirection(SubLevel subLevel, Direction direction) {
        Vector3d local = new Vector3d(direction.getStepX(), direction.getStepY(), direction.getStepZ());
        return subLevel == null
                ? local
                : new Quaterniond(subLevel.logicalPose().orientation()).transform(local).normalize();
    }

    private static Quaterniond bodyOrientation(ServerSubLevel body) {
        return body == null ? new Quaterniond() : new Quaterniond(body.logicalPose().orientation());
    }

    private boolean connectorStillValid(ServerLevel level) {
        ReflectionApi api = ReflectionApi.load();
        if (connector == null || api == null || !api.connectorClass.isInstance(connector)) return false;
        if (!(connector instanceof BlockEntity blockEntity) || blockEntity.isRemoved()) return false;
        try {
            if (!(boolean) api.isExtended.invoke(connector)) return false;
            return ((BlockEntity) connector).getLevel() != null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    public synchronized void detach() {
        constraintTransition = null;
        if (constraintHandle != null) {
            constraintHandle.remove();
            constraintHandle = null;
        }
        ReflectionApi api = ReflectionApi.load();
        unregisterMagnet(getLevel(), api);
        releaseAlignmentClaim();
        if (connector != null) {
            CLAIMED_CONNECTORS.remove(connector, this);
            if (api != null) {
                try {
                    api.connectorConstraintHandle.setAccessible(true);
                    api.connectorConstraintHandle.set(connector, null);
                    if (api.connectorVirtualLock != null) {
                        api.connectorVirtualLock.setAccessible(true);
                        api.connectorVirtualLock.setBoolean(connector, false);
                    }
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // 连接器正在卸载时无需额外清理。
                }
            }
        }
        connector = null;
        connectorSubLevel = null;
    }

    @Override
    public Iterable<SubLevel> sable$getConnectionDependencies() {
        return connectorSubLevel == null ? List.of() : List.of(connectorSubLevel);
    }

    @Override
    public void setRemoved() {
        detach();
        super.setRemoved();
    }

    private static Vec3 tipPosition(BlockState state, BlockPos pos) {
        Direction facing = state.getValue(BlockStateProperties.FACING);
        // 货柜接口没有伸缩臂，对接面就是方块外表面；航空学连接器自身仍使用其 1.5 格伸出端点。
        return Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.5D));
    }

    private static Vec3 globalPosition(SubLevel subLevel, Vec3 localPosition) {
        return subLevel == null ? localPosition : subLevel.logicalPose().transformPosition(localPosition);
    }

    private static final class ReflectionApi {
        private final Class<?> connectorClass;
        private final Field magnetController;
        private final Method addMagnet;
        private final Method removeMagnet;
        private final Method getMovementContext;
        private final Method findNearby;
        private final Method level;
        private final Method subLevel;
        private final Method localBlockPos;
        private final Method globalPosition;
        private final Method isExtended;
        private final Method magnetActive;
        private final Method hasOtherConnector;
        private final Method getTipPosition;
        private final Field connectorConstraintHandle;
        private final Field connectorVirtualLock;
        private final Object configService;
        private final Method configServer;
        private final Field serverPhysics;
        private final Field dockingStrength;
        private final Field dockingLinearAcceleration;
        private final Field dockingAngularAcceleration;
        private final Field dockingAngleTolerance;
        private final Field dockingDistanceTolerance;
        private final Method configValueGet;

        private ReflectionApi(Class<?> connectorClass, Field magnetController, Method addMagnet,
                              Method removeMagnet, Method getMovementContext, Method findNearby,
                              Method level, Method subLevel, Method localBlockPos, Method globalPosition, Method isExtended,
                              Method magnetActive, Method hasOtherConnector, Method getTipPosition,
                              Field connectorConstraintHandle, Field connectorVirtualLock,
                              Object configService, Method configServer, Field serverPhysics,
                              Field dockingStrength, Field dockingLinearAcceleration,
                              Field dockingAngularAcceleration, Field dockingAngleTolerance,
                              Field dockingDistanceTolerance, Method configValueGet) {
            this.connectorClass = connectorClass;
            this.magnetController = magnetController;
            this.addMagnet = addMagnet;
            this.removeMagnet = removeMagnet;
            this.getMovementContext = getMovementContext;
            this.findNearby = findNearby;
            this.level = level;
            this.subLevel = subLevel;
            this.localBlockPos = localBlockPos;
            this.globalPosition = globalPosition;
            this.isExtended = isExtended;
            this.magnetActive = magnetActive;
            this.hasOtherConnector = hasOtherConnector;
            this.getTipPosition = getTipPosition;
            this.connectorConstraintHandle = connectorConstraintHandle;
            this.connectorVirtualLock = connectorVirtualLock;
            this.configService = configService;
            this.configServer = configServer;
            this.serverPhysics = serverPhysics;
            this.dockingStrength = dockingStrength;
            this.dockingLinearAcceleration = dockingLinearAcceleration;
            this.dockingAngularAcceleration = dockingAngularAcceleration;
            this.dockingAngleTolerance = dockingAngleTolerance;
            this.dockingDistanceTolerance = dockingDistanceTolerance;
            this.configValueGet = configValueGet;
        }

        private double dockingStrength() {
            return configDouble(dockingStrength, 1000.0D);
        }

        private double dockingLinearAccelerationLimit() {
            return configDouble(dockingLinearAcceleration, 500.0D);
        }

        private double dockingAngularAccelerationLimit() {
            return configDouble(dockingAngularAcceleration, 50.0D);
        }

        private double dockingAngleTolerance() {
            return Math.toRadians(configDouble(dockingAngleTolerance, 5.0D));
        }

        private double dockingDistanceTolerance() {
            return configDouble(dockingDistanceTolerance, 0.25D);
        }

        private double configDouble(Field valueField, double fallback) {
            try {
                Object server = configServer.invoke(configService);
                Object physics = serverPhysics.get(server);
                Object configValue = valueField.get(physics);
                Object value = configValueGet.invoke(configValue);
                return value instanceof Number number && Double.isFinite(number.doubleValue())
                        ? Math.max(0.0D, number.doubleValue()) : fallback;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                return fallback;
            }
        }

        private static ReflectionApi load() {
            ReflectionApi cached = reflectionApi;
            if (cached != null) return cached;
            try {
                Class<?> connector = Class.forName(CONNECTOR_CLASS_NAME);
                Class<?> context = Class.forName(MOVEMENT_CONTEXT_CLASS_NAME);
                Class<?> configServiceClass = Class.forName(
                        "dev.simulated_team.simulated.service.SimConfigService");
                Field controller = connector.getField("MAGNET_CONTROLLER");
                Class<?> magnetMap = controller.getType();
                Object configService = configServiceClass.getField("INSTANCE").get(null);
                Method configServer = configServiceClass.getMethod("server");
                Class<?> serverConfigClass = configServer.getReturnType();
                Field serverPhysics = serverConfigClass.getField("physics");
                Class<?> physicsClass = serverPhysics.getType();
                Field dockingStrength = physicsClass.getField("dockingConnectorStrength");
                Field dockingLinearAcceleration = physicsClass.getField(
                        "dockingConnectorLinearAccelerationClamping");
                Field dockingAngularAcceleration = physicsClass.getField(
                        "dockingConnectorAngularAccelerationClamping");
                Field dockingAngleTolerance = physicsClass.getField("dockingConnectorAngleTolerance");
                Field dockingDistanceTolerance = physicsClass.getField("dockingConnectorDistanceTolerance");
                Method configValueGet = dockingStrength.getType().getMethod("get");
                ReflectionApi created = new ReflectionApi(connector, controller,
                        magnetMap.getMethod("addMagnet", net.minecraft.world.level.LevelAccessor.class,
                                SectionPos.class, BlockPos.class),
                        magnetMap.getMethod("removeMagnet", net.minecraft.world.level.LevelAccessor.class,
                                SectionPos.class, BlockPos.class),
                        context.getMethod("getMovementContext", Level.class, Vec3.class),
                        magnetMap.getMethod("findNearby", context),
                        context.getMethod("level"), context.getMethod("subLevel"),
                        context.getMethod("localBlockPos"), context.getMethod("globalPosition"),
                        connector.getMethod("isExtended"), connector.getMethod("magnetActive"),
                        connector.getMethod("hasOtherConnector"), connector.getMethod("getTipPosition"),
                        connector.getDeclaredField("constraintHandle"), connector.getDeclaredField("virtualLock"),
                        configService, configServer, serverPhysics, dockingStrength,
                        dockingLinearAcceleration, dockingAngularAcceleration, dockingAngleTolerance,
                        dockingDistanceTolerance, configValueGet);
                reflectionApi = created;
                return created;
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return null;
            }
        }
    }

    private record DockCandidate(Object connector, SubLevel subLevel, Vec3 tip, double distanceSqr) {}

    private record DockingTarget(Object connector, SubLevel candidateSubLevel, Vec3 ownTip, Vec3 candidateTip,
                                 Direction ownFacing, Direction candidateFacing, double strength,
                                 double linearAccelerationLimit, double angularAccelerationLimit) {}

    private record ConstraintTransition(PhysicsPipeline pipeline, ServerSubLevel first, ServerSubLevel second,
                                        Vector3d firstAnchor, Vector3d initialSecondAnchor,
                                        Vector3d targetSecondAnchor,
                                        Quaterniond initialRelativeOrientation,
                                        Quaterniond targetRelativeOrientation,
                                        Object candidate, ReflectionApi api, boolean physicsDriven,
                                        double elapsedSeconds) {
        private ConstraintTransition withElapsedSeconds(double elapsed) {
            return new ConstraintTransition(pipeline, first, second, firstAnchor, initialSecondAnchor,
                    targetSecondAnchor, initialRelativeOrientation, targetRelativeOrientation,
                    candidate, api, physicsDriven, elapsed);
        }
    }

    private record ServerSubLevelContainerAccess(ServerLevel level) {
        private PhysicsPipeline pipeline() {
            var container = SubLevelContainer.getContainer(level);
            return container == null || container.physicsSystem() == null
                    ? null : container.physicsSystem().getPipeline();
        }
    }
}
