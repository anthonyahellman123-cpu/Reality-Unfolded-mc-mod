package com.anthonyahellman.realityunfolded.spell.runtime;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayDeque;

/** Bounded server travel history. Store actual positions so turns, drag and bounces are reversible. */
public final class TravelPath {
    public static final int CAPACITY = 256;
    private static final double MAX_STEP = MotionBehavior.MAX_SPEED + .02;
    private final ArrayDeque<Vec3> history = new ArrayDeque<>();
    private boolean returning;

    public int size() { return history.size(); }
    public boolean returning() { return returning; }

    private static boolean validSegment(Vec3 a, Vec3 b) {
        double d = a.distanceToSqr(b);
        return Double.isFinite(d) && d <= MAX_STEP * MAX_STEP;
    }

    public void record(Vec3 previous, Vec3 current) {
        if (returning) return;
        if (!validSegment(previous, current)) {
            history.clear();
            return;
        }
        if (previous.distanceToSqr(current) < 1.0e-12) return;
        if (history.size() == CAPACITY) history.removeFirst();
        history.addLast(previous);
    }

    public boolean begin() {
        if (returning || history.isEmpty()) return false;
        returning = true;
        return true;
    }

    public void cancel() {
        returning = false;
        history.clear();
    }

    /** Supply a normal tick displacement. Vanilla collision processing still decides contact. */
    @Nullable
    public Vec3 step(Vec3 current) {
        if (!returning || history.isEmpty()) return null;
        Vec3 destination = history.removeLast();
        if (!validSegment(current, destination)) {
            cancel();
            return Vec3.ZERO;
        }
        returning = !history.isEmpty();
        return destination.subtract(current);
    }

    public void save(CompoundTag tag) {
        if (history.isEmpty()) return;
        long[] data = new long[history.size() * 3];
        int i = 0;
        for (Vec3 point : history) {
            data[i++] = Double.doubleToLongBits(point.x);
            data[i++] = Double.doubleToLongBits(point.y);
            data[i++] = Double.doubleToLongBits(point.z);
        }
        tag.putLongArray("travel_path", data);
        tag.putBoolean("retracing", returning);
    }

    public static TravelPath load(CompoundTag tag) {
        TravelPath path = new TravelPath();
        long[] data = tag.getLongArray("travel_path");
        if (data.length % 3 != 0 || data.length > CAPACITY * 3) return path;
        for (int i = 0; i < data.length; i += 3) {
            Vec3 sample = new Vec3(Double.longBitsToDouble(data[i]), Double.longBitsToDouble(data[i + 1]),
                Double.longBitsToDouble(data[i + 2]));
            if (!Double.isFinite(sample.lengthSqr())
                || (!path.history.isEmpty() && !validSegment(path.history.getLast(), sample))) {
                return new TravelPath();
            }
            path.history.addLast(sample);
        }
        if (tag.getBoolean("retracing")) path.begin();
        return path;
    }
}
