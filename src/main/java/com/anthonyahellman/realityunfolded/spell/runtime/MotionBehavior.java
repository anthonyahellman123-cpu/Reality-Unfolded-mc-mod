package com.anthonyahellman.realityunfolded.spell.runtime;

import net.minecraft.world.phys.Vec3;

/** Provisional per-active-tick movement rules, independent of the casting UI. */
public final class MotionBehavior {
    private MotionBehavior() {}
    public static final double MAX_SPEED = 4.0D;
    private static final int MAX_TREND = 4;
    private static final double SPEED_FACTOR = 1.08D;

    public static Vec3 boundedVector(Vec3 velocity) {
        double speed = velocity.length();
        if (!Double.isFinite(speed)) return Vec3.ZERO;
        return speed > MAX_SPEED ? velocity.scale(MAX_SPEED / speed) : velocity;
    }

    public static Vec3 withSpeed(Vec3 direction, double speed) {
        if (!Double.isFinite(speed) || speed <= 0 || !Double.isFinite(direction.lengthSqr())) return Vec3.ZERO;
        return direction.normalize().scale(Math.min(MAX_SPEED, speed));
    }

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

    /** Reflect only the incoming component of motion along a unit surface normal. */
    public static Vec3 rebound(Vec3 motion, Vec3 normal) {
        double approach = motion.dot(normal);
        if (!Double.isFinite(approach) || approach >= 0) return motion;
        return motion.subtract(normal.scale(2 * approach));
    }

    /** Restore only drag loss. Preserve direction changes and stronger external impulses. */
    public static Vec3 maintainFlight(Vec3 beforeDrag, Vec3 afterDrag) {
        double before = beforeDrag.length();
        double after = afterDrag.length();
        if (!Double.isFinite(before) || !Double.isFinite(after) || after < 1.0e-8 || after >= before) {
            return afterDrag;
        }
        return afterDrag.scale(before / after);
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
        return boundedVector(new Vec3(motion.x, motion.y + sign * delta, motion.z));
    }

    /** Suspend vertical drift on activation; later explicit motion may still move the subject. */
    public static Vec3 floatMotion(Vec3 motion) {
        return new Vec3(motion.x, 0.0D, motion.z);
    }
}
