package com.anthonyahellman.realityunfolded.entity;

import com.anthonyahellman.realityunfolded.spell.SpellProgram;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/** Persistent, non-impacting manifestation form; it is not a reskinned bolt. */
public final class SpellOrbEntity extends SpellManifestationEntity {
    public SpellOrbEntity(EntityType<? extends SpellOrbEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static SpellOrbEntity create(ServerLevel level, SpellProgram program, UUID casterId,
                                        UUID castId, @Nullable UUID parent, Vec3 position,
                                        Vec3 direction, double power) {
        SpellOrbEntity orb = new SpellOrbEntity(ModEntities.SPELL_ORB.get(), level);
        orb.initialize(program, casterId, castId, parent, position, direction, power, 0.08D);
        return orb;
    }

    @Override protected int maximumLifetimeTicks() { return 600; }
    @Override protected void clientParticles() {
        double phase = tickCount * 0.31D + getId();
        double x = Math.cos(phase) * 0.19D;
        double z = Math.sin(phase) * 0.19D;
        double y = Math.sin(phase * 2.0D) * 0.08D;
        level().addParticle(VoidTrail.INDIGO, getX() + x, getY() + y, getZ() + z, 0, 0, 0);
        level().addParticle(VoidTrail.SILVER, getX() - x, getY() - y, getZ() - z, 0, 0, 0);
    }
    @Override protected SpellManifestationEntity createChild(ServerLevel level, @Nullable UUID parent,
                                                              Vec3 position, Vec3 direction, double power) {
        return create(level, program, casterId, castId, parent, position, direction, power);
    }
    @Override protected boolean supportsImpact() { return false; }
}
