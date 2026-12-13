package com.anthonyahellman.realityunfolded.spell.runtime;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/** A group shares one snapshot and one duration, never a mutable list of other entities. */
public record Convergence(Vec3 goal, int ticks) {
    public static final int MAX_TICKS = 1200;
    public record Member(Vec3 position, double speed, @Nullable Vec3 target) {}

    @Nullable
    public static Convergence plan(List<Member> group) {
        if (group.size() < 2) return null;
        Vec3 sum = Vec3.ZERO;
        int count = 0;
        for (Member member : group) {
            if (member.target() == null) continue;
            sum = sum.add(member.target());
            count++;
        }
        if (count == 0) {
            for (Member member : group) sum = sum.add(member.position());
            count = group.size();
        }
        Vec3 goal = sum.scale(1.0 / count);
        if (!Double.isFinite(goal.lengthSqr())) return null;
        int ticks = 1;
        for (Member member : group) {
            double distance = goal.distanceTo(member.position());
            double speed = Math.min(member.speed(), MotionBehavior.MAX_SPEED);
            if (!Double.isFinite(distance) || !Double.isFinite(speed) || speed < 0) return null;
            if (distance <= 1.e-8) continue;
            if (speed == 0 || distance > speed * MAX_TICKS) return null;
            ticks = Math.max(ticks, (int) Math.ceil(distance / speed - 1.e-9));
        }
        return new Convergence(goal, ticks);
    }

    @Nullable
    public Vec3 step(Vec3 current) {
        if (ticks < 1 || ticks > MAX_TICKS) return null;
        Vec3 velocity = goal.subtract(current).scale(1.0 / ticks);
        double distance = velocity.length();
        return Double.isFinite(distance) && distance <= MotionBehavior.MAX_SPEED + 1.e-8 ? velocity : null;
    }

    @Nullable public Convergence next() { return ticks <= 1 ? null : new Convergence(goal, ticks - 1); }

    public void save(CompoundTag tag) {
        tag.putInt("converge_ticks", ticks);
        tag.putDouble("converge_x", goal.x);
        tag.putDouble("converge_y", goal.y);
        tag.putDouble("converge_z", goal.z);
    }

    @Nullable public static Convergence load(CompoundTag tag) {
        int remaining = tag.getInt("converge_ticks");
        if (remaining < 1 || remaining > MAX_TICKS || !tag.contains("converge_x")
            || !tag.contains("converge_y") || !tag.contains("converge_z")) return null;
        Vec3 point = new Vec3(tag.getDouble("converge_x"), tag.getDouble("converge_y"), tag.getDouble("converge_z"));
        return Double.isFinite(point.lengthSqr()) ? new Convergence(point, remaining) : null;
    }
}
