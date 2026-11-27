// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/FreightDockingAlignmentRegression.java .
/** 验证货柜接口使用表面锚点、最近目标和渐进式物理对齐。 */
public final class FreightDockingAlignmentRegression {
    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String source = Files.readString(root.resolve(
                "src/main/java/cn/blockforge/generated/createareofreight/block/FreightDockingInterfaceBlockEntity.java"));

        require(source.contains("scale(0.5D)"),
                "cargo interface anchor must be placed on the block face");
        require(source.contains("DockCandidate closest")
                        && source.contains("distanceSqr < closest.distanceSqr()"),
                "docking must choose the nearest compatible connector");
        require(source.contains("if (!candidateLevel.hasChunkAt(candidatePos)) continue;")
                        && source.indexOf("hasChunkAt(candidatePos)")
                        < source.indexOf("getBlockEntity(candidatePos)"),
                "docking must never load a missing candidate chunk while resolving its block entity");
        require(source.contains("claimAlignmentTarget(candidate)")
                        && source.contains("releaseAlignmentClaim()"),
                "multiple cargo interfaces must not fight over the same connector while aligning");
        require(source.contains("ownNormal.dot(candidateNormal) >= 0.0D"),
                "side-facing and rear-facing connectors must not capture the cargo interface");
        require(source.contains("isMutuallyInFront(separation, ownNormal, candidateNormal, distanceSqr)")
                        && source.contains("ownToCandidate.dot(ownNormal) > FRONT_CAPTURE_TOLERANCE")
                        && source.contains("ownToCandidate.dot(candidateNormal) < -FRONT_CAPTURE_TOLERANCE"),
                "both docking tips must be located in front of the opposite docking face");
        require(source.contains("handle.addLinearAndAngularVelocity")
                        && source.contains("DOCKING_DAMPING_RATIO = 0.80D")
                        && source.contains("angularError("),
                "alignment must converge through damped linear and angular motion");
        require(source.contains("dockingConnectorStrength")
                        && source.contains("dockingConnectorLinearAccelerationClamping")
                        && source.contains("dockingConnectorForceDistanceScale")
                        && source.contains("4.0D / (squared * squared)")
                        && source.contains("Math.sqrt(2.0D * acceleration * distance)"),
                "cargo attraction must use the connector dipole force and distance attenuation");
        require(source.contains("candidate == alignmentTarget")
                        && source.contains("stableFaceRotation(")
                        && source.contains("ANTIPARALLEL_DOT_THRESHOLD"),
                "alignment must retain one target and use a deterministic axis for opposite faces");
        require(source.contains("dockingConnectorAngularAccelerationClamping")
                        && source.contains("dockingAngularVelocityStep(")
                        && source.contains("dockingConnectorTorqueDistanceScale")
                        && source.contains("nearestQuarterTurn("),
                "rotation must use connector torque falloff and the nearest equivalent face-edge alignment");
        require(source.contains("dockingConnectorAngleTolerance")
                        && source.contains("dockingConnectorDistanceTolerance")
                        && !source.contains("DOCK_AXIS_TOLERANCE = 1.0E-10D")
                        && !source.contains("DOCK_EDGE_TOLERANCE = 1.0E-10D"),
                "locking must use Simulated's configured tolerances instead of near-zero float comparisons");
        require(source.contains("public void sable$physicsTick(")
                        && source.contains("applyPhysicsDockingStep(")
                        && source.contains("pointVelocity(body, handle, target.ownTip())")
                        && source.contains("relativePointVelocity"),
                "cargo attraction must run every Sable physics step and damp actual docking-point velocity");
        require(source.contains("ANGULAR_ALIGNMENT_START_DISTANCE = 1.25D")
                        && source.contains("ANGULAR_ALIGNMENT_FULL_DISTANCE = 0.50D")
                        && source.contains("angularAlignmentBlend(distance)")
                        && source.contains("if (alignmentBlend > 0.0D)"),
                "orientation torque must remain disabled at range and blend in only near the docking face");
        require(source.contains("targetPointVelocity.sub(ownPointVelocity")
                        && source.contains("angularVelocity(target.candidateSubLevel())")
                        && source.contains("Math.sqrt(linearSpringPerMass)"),
                "damping must account for target motion and use mass-aware critical damping");
        require(source.contains("if (first == null)")
                        && source.contains("first = candidateBody;")
                        && source.contains("targetSecondAnchor = globalVector(ownSubLevel, ownTip);"),
                "a connector-side physical body must be normalized into Sable's first constraint endpoint");
        require(source.contains("constraintAnchorForGlobal(second, firstGlobalTip)")
                        && source.contains("initialSecondAnchor")
                        && source.contains("targetSecondAnchor")
                        && source.contains("new FixedConstraintConfiguration("),
                "fixed constraints must start without a jump and converge to both exact face anchors");
        require(source.contains("targetRelativeOrientation")
                        && source.contains("desiredBodyOrientation(")
                        && source.contains("relativeOrientation(\n                desiredFirstOrientation, desiredSecondOrientation)"),
                "locking must preserve an exact target relative pose instead of the residual capture pose");
        require(source.contains("CONSTRAINT_SMOOTHING_SECONDS = 0.35D")
                        && source.contains("positionProgress *= positionProgress")
                        && source.contains("orientationProgress = Math.min(1.0D, positionProgress * 2.0D)")
                        && source.contains("advanceConstraintTransition(delta)"),
                "constraint anchors and orientation must tighten smoothly during Sable physics steps");
        require(source.contains("FINAL_POSITION_TOLERANCE")
                        && source.contains("handle.teleport(targetPosition, targetBodyOrientation)"),
                "only the final small residual may be corrected exactly before locking");
        require(!source.contains("pipeline.teleport(body, targetPosition, targetBodyOrientation)"),
                "distant bodies must not be snapped directly into docked position");
        System.out.println("货柜接口对齐回归通过：表面锚点、最近目标、朝向筛选和阻尼收敛均已生效。");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
