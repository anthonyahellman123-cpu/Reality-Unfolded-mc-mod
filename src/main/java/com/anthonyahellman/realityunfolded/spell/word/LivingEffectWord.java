package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Literal, single-recipient effects. Selection/delivery are independent words. */
public final class LivingEffectWord implements SpellWord {
    // Playtest values, not progression or final AP balance; 1 HP = half a heart.
    public static final float HARM_HP = 6;
    public static final float HEAL_HP = 4;
    public static final int FREEZE_TICKS = 60;
    public static final int INVISIBLE_TICKS = 160;
    static final int MAX_STATUS_TICKS = 1200;
    private static final double MAX_HP_PER_EFFECT = 2048;

    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        LivingEntity target = LivingSubject.resolve(context);
        ServerPlayer caster = context.caster();
        double power = context.power(node);
        if (target == null || caster == null || !Double.isFinite(power) || power <= 0) {
            return WordOutcome.terminate(context.withCondition(false));
        }
        if ((node.word() == SpellWordId.HARM || node.word() == SpellWordId.FREEZE)
            && !LivingSubject.canHarm(caster, target)) {
            return WordOutcome.terminate(context.withCondition(false));
        }
        Vec3 center = target.getBoundingBox().getCenter();
        switch (node.word()) {
            case HARM -> {
                if (target.hurt(context.level().damageSources().indirectMagic(caster, caster), scaledHp(HARM_HP, power))) {
                    context.level().sendParticles(ParticleTypes.DAMAGE_INDICATOR, center.x, center.y, center.z,
                        5, .25, .3, .25, 0);
                }
            }
            case HEAL -> {
                float before = target.getHealth();
                target.heal(scaledHp(HEAL_HP, power));
                if (target.getHealth() > before) {
                    context.level().sendParticles(ParticleTypes.HEART, center.x, center.y, center.z,
                        5, .3, .3, .3, 0);
                }
            }
            case FREEZE -> {
                // A short chill/slow, not terrain replacement or an unresistable stun.
                if (target.canFreeze() && target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                    scaledDuration(FREEZE_TICKS, power), 2), caster)) {
                    context.level().sendParticles(ParticleTypes.SNOWFLAKE, center.x, center.y, center.z,
                        12, .35, .45, .35, .025);
                }
            }
            case INVISIBLE -> target.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,
                scaledDuration(INVISIBLE_TICKS, power), 0, false, false, true), caster);
            default -> throw new IllegalArgumentException("Not a living effect: " + node.word());
        }
        // A resisted effect isn't a new selection or predicate. Preserve the current branch context.
        return WordOutcome.continueWith(context);
    }

    static float scaledHp(float base, double power) {
        return (float) Math.min(MAX_HP_PER_EFFECT, base * power);
    }

    static int scaledDuration(int base, double power) {
        return (int) Math.min(MAX_STATUS_TICKS, Math.max(1, Math.ceil(base * power)));
    }
}
