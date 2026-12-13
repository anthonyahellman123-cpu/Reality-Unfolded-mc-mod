package com.anthonyahellman.realityunfolded.entity;

import net.minecraft.core.particles.DustParticleOptions;
import org.joml.Vector3f;

/** Shared vanilla dust options, safe to reference on both physical sides. */
public final class VoidTrail {
    public static final DustParticleOptions INDIGO = new DustParticleOptions(new Vector3f(0.34F, 0.18F, 0.72F), 0.78F);
    public static final DustParticleOptions SILVER = new DustParticleOptions(new Vector3f(0.82F, 0.86F, 1.0F), 0.52F);
    private VoidTrail() {}
}
