package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.network.SpellVisualPacket;
import net.minecraft.world.phys.Vec3;

/** Sample original effect paths without a renderer, a world or any gameplay mutations. */
public final class VoidParticlePaths {
    public static final int PULSE_TICKS = 6;
    private static final int MAX_LINK_STEPS = 32;
    private static final double TAU = 2 * Math.PI;

    @FunctionalInterface
    public interface Dust {
        void put(Vec3 point, boolean silver);
    }

    private VoidParticlePaths() {}

    public static void sample(SpellVisualPacket event, int age, Dust dust) {
        if (age < 0 || age >= PULSE_TICKS) return;
        double phase = age / (PULSE_TICKS - 1.0);
        switch (event.kind()) {
            case LINK -> {
                if (age != 0) return;
                Vec3 delta = event.to().subtract(event.from());
                int steps = Math.min(MAX_LINK_STEPS, Math.max(1, (int) Math.ceil(delta.length() * 3)));
                for (int i = 0; i <= steps; i++) {
                    dust.put(event.from().add(delta.scale(i / (double) steps)), i % 4 == 0 || i == steps);
                }
            }
            case CHAIN -> {
                Vec3 delta = event.to().subtract(event.from());
                Vec3 normal = delta.normalize().cross(new Vec3(0, 1, 0));
                if (normal.lengthSqr() < .0001) normal = new Vec3(1, 0, 0);
                normal = normal.normalize();
                for (int i = 0; i < 4; i++) {
                    double t = (age * 4 + i) / (PULSE_TICKS * 4.0 - 1);
                    double offset = Math.sin(t * Math.PI) * Math.sin(3 * Math.PI * t)
                        * Math.min(.21, delta.length() * .1);
                    dust.put(event.from().add(delta.scale(t)).add(normal.scale(offset)), i == 3);
                }
            }
            case DIRECTED -> {
                Vec3 forward = event.to().subtract(event.from()).normalize();
                Vec3 axis = Math.abs(forward.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
                Vec3 right = forward.cross(axis).normalize();
                Vec3 up = right.cross(forward);
                Vec3 center = event.from().add(forward.scale(phase));
                double width = .19 * (1 - phase) + .025;
                for (int i = 0; i < 4; i++) {
                    double angle = i * TAU / 4 + phase * .7;
                    dust.put(center.add(right.scale(width * Math.cos(angle)))
                        .add(up.scale(width * Math.sin(angle))), i % 2 == 0);
                }
            }
            case OUTWARD, INWARD -> {
                boolean inward = event.kind() == SpellVisualPacket.Kind.INWARD;
                double radius = event.radius() * (.07 + .93 * (inward ? 1 - phase : phase));
                // Equatorial ring plus four meridian samples show the vertical extent.
                for (int i = 0; i < 16; i++) {
                    double angle = TAU * i / 16;
                    dust.put(event.from().add(radius * Math.cos(angle), 0, radius * Math.sin(angle)),
                        inward ? i % 4 == 0 : i % 4 != 0);
                }
                for (int i = 0; i < 4; i++) {
                    double sign = i < 2 ? 1 : -1;
                    double offset = i % 2 == 0 ? .6 : -.6;
                    dust.put(event.from().add(radius * offset, sign * .8 * radius, 0), !inward);
                }
            }
        }
    }
}
