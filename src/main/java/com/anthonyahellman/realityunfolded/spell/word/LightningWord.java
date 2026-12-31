package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.network.ModNetwork;
import com.anthonyahellman.realityunfolded.network.SpellVisualPacket;
import com.anthonyahellman.realityunfolded.spell.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** One electrical strike event, distinct from a persistent lightning reagent. */
public final class LightningWord implements SpellWord {
    public static final double RADIUS = 2.5;
    public static final float DAMAGE_HP = 8;
    private static final int MAX_RECIPIENTS = 16;

    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        ServerPlayer caster = context.caster();
        double power = context.power(node);
        if (caster == null || !Double.isFinite(power) || power <= 0) {
            return WordOutcome.terminate(context.withCondition(false));
        }
        LivingEntity target = LivingSubject.resolve(context);
        Vec3 center;
        if (context.entityTarget() != null) {
            // A stale, excluded or incompatible entity must never become an area strike.
            if (target == null || !LivingSubject.canHarm(caster, target)) {
                return WordOutcome.terminate(context.withCondition(false));
            }
            center = target.getBoundingBox().getCenter();
        } else {
            // An unresolved query is not a spatial location.
            if (context.entityQuery() != null) return WordOutcome.terminate(context.withCondition(false));
            center = context.spatialPoint();
        }
        if (center == null || !SpaceWord.available(context, BlockPos.containing(center))) {
            return WordOutcome.terminate(context.withCondition(false));
        }

        float damage = LivingEffectWord.scaledHp(DAMAGE_HP, power);
        if (target != null) {
            strike(context, caster, target, damage);
        } else {
            List<LivingEntity> targets = new ArrayList<>();
            context.level().getEntities(EntityTypeTest.forClass(LivingEntity.class),
                new AABB(center, center).inflate(RADIUS),
                living -> LivingSubject.valid(context, living) && LivingSubject.canHarm(caster, living)
                    && living.getBoundingBox().getCenter().distanceToSqr(center) <= RADIUS * RADIUS,
                targets, MAX_RECIPIENTS);
            for (LivingEntity living : targets) strike(context, caster, living, damage);
        }

        // Reuse the bounded server-confirmed electrical line visual. No vanilla lightning entity:
        // that would add uncontrolled strikes, fires, block events and mob transformations.
        double height = Math.max(0, Math.min(12, context.level().getMaxBuildHeight() - 1 - center.y));
        ModNetwork.visual(context.level(), SpellVisualPacket.Kind.CHAIN, center.add(0, height, 0), center, 0);
        context.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y, center.z,
            18, .35, .5, .35, .15);
        context.level().playSound(null, center.x, center.y, center.z,
            SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, .8F, 1.1F);
        return WordOutcome.continueWith(context);
    }

    private static void strike(SpellExecutionContext context, ServerPlayer caster, LivingEntity target, float damage) {
        // Standard, caster-attributed magical damage; vanilla/Forge hooks decide resistance.
        if (LivingSubject.valid(context, target) && LivingSubject.canHarm(caster, target)) {
            target.hurt(context.level().damageSources().indirectMagic(caster, caster), damage);
        }
    }
}
