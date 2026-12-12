package com.anthonyahellman.realityunfolded.spell.runtime;

import net.minecraft.world.phys.Vec3;

/** Provisional per-active-tick movement rules, independent of the casting UI. */
public final class MotionBehavior {
    private MotionBehavior() {}
    public static final double MAX_SPEED = 4.0D;
    private static final int MAX_TREND = 4;
    private static final double SPEED_FACTOR = 1.08D;

    public static int boundedTrend(int value) {
        return Math.max(-MAX_TREND, Math.min(MAX_TREND, value));
    }

    public static int adjustTrend(int current, int direction) {
        return boundedTrend(boundedTrend(current) + Integer.compare(direction, 0));
    }

    public static Vec3 speedStep(Vec3 motion, int trend) {
        double speed = motion.length();
        if (!Double.isFinite(speed)) return Vec3.ZERO;
        if (speed < 0.000001D) return Vec3.ZERO;
        if (trend == 0 && speed <= MAX_SPEED) return motion;
        double next = Math.min(MAX_SPEED, speed * Math.pow(SPEED_FACTOR, boundedTrend(trend)));
        return motion.scale(next / speed);
    }

    /** Apply one signed impulse, keeping motion perpendicular to the impulse before bounding speed. */
    public static Vec3 impulse(Vec3 motion, Vec3 direction, double strength) {
        double length = direction.length();
        if (!Double.isFinite(length) || length < 1.0e-6 || !Double.isFinite(strength)) return motion;
        Vec3 next = motion.add(direction.scale(Math.max(-MAX_SPEED, Math.min(MAX_SPEED, strength)) / length));
        double speed = next.length();
        if (!Double.isFinite(speed)) return motion;
        double limit = Math.max(MAX_SPEED, motion.length());
        return speed > limit ? next.scale(limit / speed) : next;
    }

    /** Steer toward a signed cruising speed while leaving horizontal motion and faster external impulses intact. */
    public static Vec3 verticalTravelStep(Vec3 motion, int direction) {
        int sign = Integer.signum(direction);
        double along = motion.y * sign;
        if (sign == 0 || along >= 0.30D) return motion;
        double delta = Math.min(0.045D, 0.30D - along);
        return new Vec3(motion.x, motion.y + sign * delta, motion.z);
    }

    /** Suspend vertical drift on activation; later explicit motion may still move the subject. */
    public static Vec3 floatMotion(Vec3 motion) {
        return new Vec3(motion.x, 0.0D, motion.z);
    }
}
