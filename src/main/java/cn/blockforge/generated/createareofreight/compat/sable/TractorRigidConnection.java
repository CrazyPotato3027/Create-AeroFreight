// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.sable;

import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.EnumSet;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/** One Sable joint locks all six degrees of freedom while the beam holds a target. */
public final class TractorRigidConnection {
    private GenericConstraintHandle joint;
    private ServerSubLevel source, target;
    private Vec3 sourceAnchor;
    private long adjustmentRevision;
    private final Vector3d linearImpulse = new Vector3d();
    private final Vector3d angularImpulse = new Vector3d();

    public boolean active() {
        return joint != null && joint.isValid();
    }

    public void update(SubLevelPhysicsSystem system, ServerSubLevel source, ServerSubLevel target,
                       Vec3 sourceAnchor, Vec3 targetAnchor, Quaterniondc relativeOrientation, long adjustmentRevision) {
        if (source == target || target.isRemoved() || source != null && source.isRemoved()) {
            clear();
            return;
        }
        if (!active() || this.source != source || this.target != target) {
            clear();
            var configuration = new GenericConstraintConfiguration(vector(sourceAnchor), vector(targetAnchor),
                    new Quaterniond(relativeOrientation), new Quaterniond(), EnumSet.allOf(ConstraintJointAxis.class));
            joint = system.getPipeline().addConstraint(source, target, configuration);
            if (!active()) throw new IllegalStateException("Sable did not create a rigid tractor connection");
            joint.setContactsEnabled(true);
            this.source = source;
            this.target = target;
        } else if (!sourceAnchor.equals(this.sourceAnchor)) {
            joint.setFrame1(vector(sourceAnchor), relativeOrientation);
            // Waking the target resumes solving the connected bodies.
            if (this.adjustmentRevision != adjustmentRevision) system.getPipeline().wakeUp(target);
        }
        this.sourceAnchor = sourceAnchor;
        this.adjustmentRevision = adjustmentRevision;
    }

    public double load(double delta) {
        if (!active() || !Double.isFinite(delta) || delta <= 0) return 0;
        joint.getJointImpulses(linearImpulse.zero(), angularImpulse.zero());
        double load = linearImpulse.length() / delta;
        return Double.isFinite(load) ? load : 0;
    }

    public void clear() {
        var previous = joint;
        joint = null;
        if (previous != null && previous.isValid()) previous.remove();
        source = null;
        target = null;
        sourceAnchor = null;
    }

    private static Vector3d vector(Vec3 position) {
        return new Vector3d(position.x, position.y, position.z);
    }
}
