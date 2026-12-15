package com.anthonyahellman.realityunfolded.spell.runtime;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DECELERATE is a persistent negative speed trend applied once per active tick. These checks pin
 * the invariants of that rule, not the provisional rate or bounds, so tuning cannot break them.
 */
class DecelerateBehaviorTest {
    private static final Vec3 HEADING = new Vec3(3, -4, 12).normalize();
    private static final int DEEPEST = MotionBehavior.boundedTrend(Integer.MIN_VALUE);

    @Test void everyDeceleratingTrendOnlyShrinksSpeedAndNeverTurnsTheForm() {
        assertTrue(DEEPEST < 0);
        for (int trend = -1; trend >= DEEPEST; trend--) {
            Vec3 motion = HEADING.scale(2.0);
            double previous = motion.length();
            for (int tick = 0; tick < 300; tick++) {
                motion = MotionBehavior.speedStep(motion, trend);
                double speed = motion.length();
                assertTrue(speed <= previous, "speed rose at trend " + trend + " tick " + tick);
                if (previous > 0 && speed > 0) assertTrue(speed < previous, "speed stalled above rest");
                if (speed > 0) {
                    assertEquals(HEADING.x, motion.x / speed, 1.e-9);
                    assertEquals(HEADING.y, motion.y / speed, 1.e-9);
                    assertEquals(HEADING.z, motion.z / speed, 1.e-9);
                }
                previous = speed;
            }
        }
    }

    @Test void strongerTrendsDecayFasterAndEveryTrendEventuallyComesToRest() {
        double[] afterTenTicks = new double[-DEEPEST + 1];
        for (int magnitude = 1; magnitude <= -DEEPEST; magnitude++) {
            Vec3 motion = HEADING.scale(2.0);
            for (int tick = 0; tick < 10; tick++) motion = MotionBehavior.speedStep(motion, -magnitude);
            afterTenTicks[magnitude] = motion.length();
            assertTrue(afterTenTicks[magnitude] < 2.0);
            if (magnitude > 1) assertTrue(afterTenTicks[magnitude] < afterTenTicks[magnitude - 1]);

            Vec3 coasting = HEADING.scale(2.0);
            int ticks = 0;
            while (!Vec3.ZERO.equals(coasting) && ticks++ < 10_000) {
                coasting = MotionBehavior.speedStep(coasting, -magnitude);
            }
            assertEquals(Vec3.ZERO, coasting, "trend " + -magnitude + " never settled");
            assertEquals(Vec3.ZERO, MotionBehavior.speedStep(coasting, -magnitude));
        }
    }

    @Test void aSubjectAboveTheSpeedCapIsPulledBackToAtMostTheCapNotLaunched() {
        double reduced = MotionBehavior.speedStep(new Vec3(6, 0, 0), -1).length();
        assertTrue(reduced <= MotionBehavior.MAX_SPEED + 1.e-9);
        assertTrue(reduced < 6);
    }

    @Test void trendIsADirectionNotAnAmountAndStaysBoundedBothWays() {
        assertEquals(DEEPEST, MotionBehavior.adjustTrend(DEEPEST, -1));
        assertEquals(DEEPEST, MotionBehavior.adjustTrend(Integer.MIN_VALUE, -1));
        assertEquals(0, MotionBehavior.adjustTrend(MotionBehavior.adjustTrend(0, -1), 1));
        assertEquals(-1, MotionBehavior.adjustTrend(0, -5));
        assertEquals(0, MotionBehavior.adjustTrend(0, 0));
        assertEquals(DEEPEST, MotionBehavior.boundedTrend(-1_000));
    }

    @Test void restingAndNonFiniteSubjectsStayHarmless() {
        assertEquals(Vec3.ZERO, MotionBehavior.speedStep(Vec3.ZERO, -3));
        assertEquals(Vec3.ZERO, MotionBehavior.speedStep(new Vec3(Double.NaN, 0, 0), -1));
        assertEquals(Vec3.ZERO, MotionBehavior.speedStep(new Vec3(Double.POSITIVE_INFINITY, 0, 0), -1));
        assertEquals(Vec3.ZERO, MotionBehavior.speedStep(new Vec3(0, Double.NEGATIVE_INFINITY, 0), -1));
    }
}
