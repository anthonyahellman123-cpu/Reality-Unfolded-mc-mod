package com.anthonyahellman.realityunfolded.spell.runtime;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/** A live reference follows one UUID. An explicit POSITION retains just the captured point. */
public record ImpactGuidance(@Nullable UUID target, Vec3 point, double speed) {
    @Nullable
    public static ImpactGuidance create(@Nullable UUID target, Vec3 point, double speed) {
        if (!Double.isFinite(point.lengthSqr()) || !Double.isFinite(speed) || speed < 1.e-6) return null;
        return new ImpactGuidance(target, point, Math.min(speed, MotionBehavior.MAX_SPEED));
    }

    /** No snap to the target. The complete movement segment still passes through projectile collision. */
    @Nullable
    public Vec3 step(Vec3 position, @Nullable Vec3 liveCenter) {
        Vec3 destination = target == null ? point : liveCenter;
        if (destination == null) return null;
        Vec3 delta = destination.subtract(position);
        double distance = delta.length();
        if (!Double.isFinite(distance)) return null;
        return distance <= speed ? delta : delta.scale(speed / distance);
    }

    public void save(CompoundTag tag) {
        var data = new CompoundTag();
        if (target != null) data.putUUID("target", target);
        data.putDouble("x", point.x);
        data.putDouble("y", point.y);
        data.putDouble("z", point.z);
        data.putDouble("speed", speed);
        tag.put("impact_guidance", data);
    }

    @Nullable public static ImpactGuidance load(CompoundTag tag) {
        if (!tag.contains("impact_guidance")) return null;
        var data = tag.getCompound("impact_guidance");
        if (!data.contains("x") || !data.contains("y") || !data.contains("z")
            || (data.contains("target") && !data.hasUUID("target"))) return null;
        return create(data.hasUUID("target") ? data.getUUID("target") : null,
            new Vec3(data.getDouble("x"), data.getDouble("y"), data.getDouble("z")), data.getDouble("speed"));
    }
}
