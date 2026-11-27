// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.block.TractorParameters;

/** Boundary cases for drive rating, signed control speed and corrupted persisted distances. */
public final class TractorMechanicsRegression {
    public static void main(String[] args) {
        check(TractorParameters.ratedForce(63.99, false) == 0, "minimum speed");
        check(TractorParameters.ratedForce(64, false) == 10240, "64rpm force");
        check(TractorParameters.ratedForce(-128, false) == 20480, "reversed drive force");
        check(TractorParameters.ratedForce(256, false) == 40960, "maximum force");
        check(TractorParameters.ratedForce(512, false) == 40960, "overspeed cap");
        check(TractorParameters.ratedForce(128, true) == 0, "disabled drive");
        check(TractorParameters.ratedForce(Double.NaN, false) == 0, "invalid rpm");
        check(TractorParameters.controlVelocity(256) == 4 && TractorParameters.controlVelocity(-512) == -4, "signed control cap");
        check(TractorParameters.controlVelocity(64) == 1, "distance speed scaling");
        check(TractorParameters.controlVelocity(15.99) == 0 && TractorParameters.controlVelocity(-15.99) == 0,
                "side shaft ignores speeds below 16 rpm in either direction");
        check(TractorParameters.controlVelocity(16) == .25 && TractorParameters.controlVelocity(-16) == -.25,
                "side shaft starts at a quarter block per second");
        check(TractorParameters.distance(Double.NaN) == 2 && TractorParameters.distance(100) == 32, "corrupt distance clamp");
        check(TractorParameters.usage(50, 100) == 50 && TractorParameters.usage(100, 0) == 0
                && TractorParameters.usage(200, 100) == 200, "force utilization");
        System.out.println("Tractor mechanics: all boundary cases passed");
    }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
