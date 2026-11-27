// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import net.minecraft.world.phys.Vec3;

/** Visual-only path. Its samples never enter the force solver or the raycast. */
public final class TractorBeamGeometry {
    public static final double AIM_HALF_WIDTH = 3.0 / 16;
    public static final double HOLD_HALF_WIDTH = 1.0 / 16;
    public static final double QUIET_ERROR = .03;
    public static final int MAX_SEGMENTS = 20;
    public static final double END_FADE_LENGTH = 8;

    private TractorBeamGeometry() {}

    public record Style(double halfWidth, int shellAlpha, int coreAlpha) {}
    private static final Style SEARCH = new Style(AIM_HALF_WIDTH, 65, 0);
    private static final Style HOLD = new Style(HOLD_HALF_WIDTH, 160, 250);
    public static Style style(boolean holding) { return holding ? HOLD : SEARCH; }

    /** Short rays fade over their full length; long rays retain their normal body. */
    public static double endOpacity(double length, double distanceFromStart) {
        if (!Double.isFinite(length) || !Double.isFinite(distanceFromStart) || length <= 0) return 0;
        return Math.clamp((length - distanceFromStart) / Math.min(END_FADE_LENGTH, length), 0, 1);
    }

    public record Curve(Vec3 start, Vec3 first, Vec3 second, Vec3 end, int segments) {
        public Vec3 point(double t) {
            if (segments == 1) return start.lerp(end, t);
            double s = 1 - t;
            return start.scale(s * s * s).add(first.scale(3 * s * s * t))
                    .add(second.scale(3 * s * t * t)).add(end.scale(t * t * t));
        }

        public Vec3 tangent(double t) {
            if (segments == 1) return end.subtract(start).normalize();
            double s = 1 - t;
            Vec3 derivative = first.subtract(start).scale(3 * s * s)
                    .add(second.subtract(first).scale(6 * s * t))
                    .add(end.subtract(second).scale(3 * t * t));
            return derivative.lengthSqr() > 1E-12 ? derivative.normalize() : end.subtract(start).normalize();
        }
    }

    public static Curve path(Vec3 start, Vec3 end, Vec3 forward, Vec3 side,
                             double holdDistance, boolean holding) {
        Vec3 line = end.subtract(start);
        double length = line.length();
        double error = end.distanceTo(start.add(forward.scale(holdDistance)));
        if (!holding || !Double.isFinite(error) || error <= QUIET_ERROR || length < .1)
            return new Curve(start, start, end, end, 1);

        // Fade continuously out of the quiet zone, including at tiny diagonal offsets.
        double blend = Math.clamp((error - QUIET_ERROR) / .25, 0, 1);
        blend = blend * blend * (3 - 2 * blend);
        double handle = Math.min(length * .35, 4) * blend;
        Vec3 direction = line.normalize();
        Vec3 transverse = line.subtract(forward.scale(line.dot(forward)));
        // Lateral error already bends the departure away from the straight chord. A small
        // bow also represents pure stretch/compression, which otherwise stays collinear.
        double axialShare = 1 - Math.clamp(transverse.length() / Math.max(error, 1E-6), 0, 1);
        Vec3 bowDirection = forward.cross(side).normalize();
        double bow = Math.min(Math.min(error * .4, 1.5), length * .2) * blend * axialShare;
        Vec3 first = start.add(direction.scale(length / 3)).lerp(start.add(forward.scale(handle)), blend);
        Vec3 second = end.subtract(direction.scale(length / 3))
                .lerp(end.subtract(direction.scale(handle)).add(bowDirection.scale(bow)), blend);
        int segments = Math.clamp((int) Math.ceil(length * 1.5 + error * 2), 8, MAX_SEGMENTS);
        return new Curve(start, first, second, end, segments);
    }
}
