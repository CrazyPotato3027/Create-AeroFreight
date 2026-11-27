// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

/** Server-authoritative mechanics; independent of rendering and world state. */
public final class TractorParameters {
    public static final double STRESS_PER_RPM = 128;
    public static final double CONTROL_STRESS_PER_RPM = 2;
    public static final double MIN_CONTROL_RPM = 16;
    public static final double MIN_RPM = 64;
    public static final double MAX_RPM = 256;
    public static final double MAX_FORCE = 40960;
    public static final double MIN_DISTANCE = 2;
    public static final double MAX_DISTANCE = 32;
    private static final double SEVERE_OVERLOAD = 1.5;
    private static final int OVERLOAD_STEPS = 4;
    private TractorParameters() {}

    public static double ratedForce(double rpm, boolean disabled) {
        if (disabled || !Double.isFinite(rpm) || Math.abs(rpm) < MIN_RPM) return 0;
        return MAX_FORCE * Math.min(Math.abs(rpm), MAX_RPM) / MAX_RPM;
    }

    public static double controlVelocity(double rpm) {
        if (!Double.isFinite(rpm) || Math.abs(rpm) < MIN_CONTROL_RPM) return 0;
        return Math.clamp(rpm / 64, -4, 4);
    }

    public static double distance(double value) {
        return Double.isFinite(value) ? Math.clamp(value, MIN_DISTANCE, MAX_DISTANCE) : MIN_DISTANCE;
    }

    public static double usage(double force, double ratedForce) {
        return ratedForce > 0 && Double.isFinite(force) ? Math.max(0, force / ratedForce * 100) : 0;
    }

    static int overloadSteps(double force, double ratedForce, int previousSteps) {
        if (!(ratedForce > 0) || !(force > ratedForce)) return 0;
        return force >= ratedForce * SEVERE_OVERLOAD ? OVERLOAD_STEPS : previousSteps + 1;
    }

    static boolean tripsOverload(int steps) {
        return steps >= OVERLOAD_STEPS;
    }
}
