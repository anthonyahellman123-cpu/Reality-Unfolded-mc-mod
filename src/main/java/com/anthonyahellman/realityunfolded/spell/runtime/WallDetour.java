package com.anthonyahellman.realityunfolded.spell.runtime;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.BiPredicate;

/** One short bypass with a known exit. Each motion step traverses at most one clear segment. */
public record WallDetour(Vec3 origin, Vec3 incoming, Vec3 side, int leg) {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private static double lookAhead(double speed) { return Math.max(2.0, speed + .5); }

    @Nullable
    public static WallDetour find(Vec3 start, Vec3 velocity, BiPredicate<Vec3, Vec3> clear) {
        double speed = velocity.length();
        if (!(speed > .0001 && speed <= MotionBehavior.MAX_SPEED + 1.e-8)) return null;
        Vec3 forward = velocity.normalize();
        if (clear.test(start, start.add(forward.scale(lookAhead(speed))))) return null;
        Vec3 right = forward.cross(UP);
        right = right.lengthSqr() < .0001 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = right.cross(forward).normalize();
        for (Vec3 side : List.of(right, right.scale(-1), up, up.scale(-1))) {
            WallDetour candidate = new WallDetour(start, velocity, side, 0);
            Vec3 a = candidate.corner(0), b = candidate.corner(1), c = candidate.corner(2);
            if (clear.test(start, a) && clear.test(a, b) && clear.test(b, c)) return candidate;
        }
        // No clear bypass. The original motion goes through ordinary projectile collision.
        return null;
    }

    private Vec3 corner(int index) {
        Vec3 forward = incoming.normalize();
        double span = lookAhead(incoming.length()) + 1.25;
        Vec3 offset = side.scale(1.15);
        return switch (index) {
            case 0 -> origin.add(offset);
            case 1 -> origin.add(offset).add(forward.scale(span));
            default -> origin.add(forward.scale(span + 1.15));
        };
    }

    public Vec3 step(Vec3 position) {
        Vec3 delta = corner(leg).subtract(position);
        double distance = delta.length();
        return distance <= incoming.length() ? delta : delta.scale(incoming.length() / distance);
    }

    @Nullable public WallDetour afterMove(Vec3 position) {
        if (position.distanceToSqr(corner(leg)) > 1.e-10) return this;
        return leg == 2 ? null : new WallDetour(origin, incoming, side, leg + 1);
    }

    public void save(CompoundTag tag) {
        long[] data = new long[10];
        int index = 0;
        for (Vec3 v : List.of(origin, incoming, side)) {
            data[index++] = Double.doubleToLongBits(v.x);
            data[index++] = Double.doubleToLongBits(v.y);
            data[index++] = Double.doubleToLongBits(v.z);
        }
        data[9] = leg;
        tag.putLongArray("wall_detour", data);
    }

    @Nullable public static WallDetour load(CompoundTag tag, Vec3 current) {
        long[] data = tag.getLongArray("wall_detour");
        if (data.length != 10 || data[9] < 0 || data[9] > 2) return null;
        Vec3 origin = unpack(data, 0), incoming = unpack(data, 3), side = unpack(data, 6);
        if (!(origin.distanceToSqr(current) <= 64 && incoming.length() > .0001
            && incoming.length() <= MotionBehavior.MAX_SPEED + 1.e-8
            && Math.abs(side.lengthSqr() - 1) < 1.e-6 && Math.abs(side.dot(incoming.normalize())) < .011)) return null;
        return new WallDetour(origin, incoming, side, (int) data[9]);
    }

    private static Vec3 unpack(long[] data, int i) {
        return new Vec3(Double.longBitsToDouble(data[i]), Double.longBitsToDouble(data[i + 1]),
            Double.longBitsToDouble(data[i + 2]));
    }
}
