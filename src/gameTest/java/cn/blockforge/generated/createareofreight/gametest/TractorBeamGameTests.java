// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.block.TractorFacing;
import cn.blockforge.generated.createareofreight.client.TractorBeamGeometry;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("create_aerofreight_traction")
@PrefixGameTestTemplate(false)
public final class TractorBeamGameTests {
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void uncapturedBeamFadesOnlyOverLastEightBlocks(GameTestHelper helper) {
        helper.assertTrue(TractorBeamGeometry.endOpacity(32, 0) == 1
                && TractorBeamGeometry.endOpacity(32, 24) == 1
                && TractorBeamGeometry.endOpacity(32, 28) == .5
                && TractorBeamGeometry.endOpacity(32, 32) == 0, "incorrect eight-block fade boundary");
        helper.assertTrue(TractorBeamGeometry.endOpacity(4, 0) == 1
                && TractorBeamGeometry.endOpacity(4, 2) == .5
                && TractorBeamGeometry.endOpacity(4, 4) == 0, "short beam must fade smoothly from its start");
        double previous = 1;
        for (int i = 0; i <= 320; i++) {
            double opacity = TractorBeamGeometry.endOpacity(32, i / 10.0);
            helper.assertTrue(opacity >= 0 && opacity <= previous, "fade opacity increased or escaped bounds");
            previous = opacity;
        }
        helper.assertTrue(TractorBeamGeometry.endOpacity(0, 0) == 0
                && TractorBeamGeometry.endOpacity(32, 40) == 0
                && TractorBeamGeometry.endOpacity(Double.NaN, 0) == 0, "invalid fade input");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void squareBeamWidthsAndSettledAlignment(GameTestHelper helper) {
        var search = TractorBeamGeometry.style(false);
        var hold = TractorBeamGeometry.style(true);
        helper.assertTrue(search.halfWidth() * 32 == 6 && search.coreAlpha() == 0 && search.shellAlpha() < 100,
                "idle and activated searching must be a transparent six-pixel shell without a core");
        helper.assertTrue(hold.halfWidth() * 32 == 2 && hold.coreAlpha() >= 240 && hold.shellAlpha() > search.shellAlpha(),
                "a captured target must use a dense two-pixel beam");
        for (Direction front : Direction.values()) {
            Vec3 forward = Vec3.atLowerCornerOf(front.getNormal());
            Vec3 side = Vec3.atLowerCornerOf(TractorFacing.right(front).getNormal());
            Vec3 start = new Vec3(.5, .5, .5), end = start.add(forward.scale(4));
            var settled = TractorBeamGeometry.path(start, end, forward, side, 4, true);
            helper.assertTrue(settled.segments() == 1 && settled.point(.5).distanceTo(start.lerp(end, .5)) < 1E-10,
                    "aligned beam should remain straight: " + front);
            var quiet = TractorBeamGeometry.path(start, end.add(side.scale(.02)), forward, side, 4, true);
            helper.assertTrue(quiet.segments() == 1, "small hold noise should not wiggle the beam");
            var standby = TractorBeamGeometry.path(start, end.add(side), forward, side, 2, false);
            helper.assertTrue(standby.segments() == 1, "aiming/searching must not curve before a grab");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void draggingCurvesStayAttachedFiniteAndBounded(GameTestHelper helper) {
        for (Direction front : Direction.values()) {
            Vec3 forward = Vec3.atLowerCornerOf(front.getNormal());
            Vec3 side = Vec3.atLowerCornerOf(TractorFacing.right(front).getNormal());
            Vec3 start = new Vec3(.5, .5, .5);
            for (Vec3 offset : new Vec3[]{side.scale(2), forward.scale(2), forward.scale(-2), side.scale(12)}) {
                Vec3 end = start.add(forward.scale(4)).add(offset);
                var curve = TractorBeamGeometry.path(start, end, forward, side, 4, true);
                helper.assertTrue(curve.segments() >= 8 && curve.segments() <= TractorBeamGeometry.MAX_SEGMENTS,
                        "dragging path exceeds its render budget");
                helper.assertTrue(curve.point(0).distanceTo(start) < 1E-10 && curve.point(1).distanceTo(end) < 1E-10,
                        "curve disconnected from emitter or grabbed block centre");
                helper.assertTrue(curve.tangent(0).dot(forward) > .999, "drag curve must leave the front of the lens");
                helper.assertTrue(curve.point(.5).distanceTo(start.lerp(end, .5)) > .01,
                        "lateral or axial displacement should produce visible bending");
                for (int i = 0; i <= 100; i++) {
                    double t = i / 100.0;
                    Vec3 point = curve.point(t), tangent = curve.tangent(t);
                    helper.assertTrue(Double.isFinite(point.lengthSqr()) && Double.isFinite(tangent.lengthSqr())
                            && Math.abs(tangent.length() - 1) < 1E-8, "invalid curve frame: " + front);
                    helper.assertTrue(point.distanceTo(start) <= start.distanceTo(end) + 2,
                            "bounded drag curve escaped its rendering bounds");
                }
            }
            // Crossing the quiet boundary must not introduce a visible shape jump.
            var below = TractorBeamGeometry.path(start, start.add(forward.scale(4)).add(side.scale(.03)), forward, side, 4, true);
            var above = TractorBeamGeometry.path(start, start.add(forward.scale(4)).add(side.scale(.03001)), forward, side, 4, true);
            helper.assertTrue(below.point(.5).distanceTo(above.point(.5)) < .0001, "quiet-zone discontinuity");
        }
        helper.succeed();
    }
}
