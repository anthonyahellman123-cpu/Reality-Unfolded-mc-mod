package com.anthonyahellman.realityunfolded.entity;

import com.anthonyahellman.realityunfolded.spell.SpellProgram;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

public final class SpellBoltEntity extends SpellManifestationEntity {
    public SpellBoltEntity(EntityType<? extends SpellBoltEntity> type, Level level) { super(type, level); }

    public static SpellBoltEntity create(ServerLevel level, SpellProgram program, UUID casterId,
                                         UUID castId, @Nullable UUID parent, Vec3 position,
                                         Vec3 direction, double power) {
        SpellBoltEntity bolt = new SpellBoltEntity(ModEntities.SPELL_BOLT.get(), level);
        bolt.initialize(program, casterId, castId, parent, position, direction, power, 1.35D);
        return bolt;
    }

    @Override protected int maximumLifetimeTicks() { return 120; }
    @Override protected void clientParticles() {
        Vec3 here = position();
        Vec3 travel = here.subtract(xo, yo, zo);
        // Ignore the initial position and network corrections when sampling the previous segment.
        if (tickCount > 1 && travel.lengthSqr() <= 16.0D) {
            Vec3 tail = here.subtract(travel.scale(0.65D));
            level().addParticle(VoidTrail.INDIGO, tail.x, tail.y, tail.z, 0, 0, 0);
        }
        level().addParticle(VoidTrail.SILVER, here.x, here.y, here.z, 0, 0, 0);
    }
    @Override protected SpellManifestationEntity createChild(ServerLevel level, @Nullable UUID parent,
                                                              Vec3 position, Vec3 direction, double power) {
        return create(level, program, casterId, castId, parent, position, direction, power);
    }
}
