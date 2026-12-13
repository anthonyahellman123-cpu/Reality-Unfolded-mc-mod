package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.entity.SpellManifestationEntity;
import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.network.ModNetwork;
import com.anthonyahellman.realityunfolded.network.SpellVisualPacket.Kind;
import com.anthonyahellman.realityunfolded.spell.runtime.MotionBehavior;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Point impulses use the current execution location unless a subject or block supplies a center. */
public final class ImpulseWord implements SpellWord {
    private static final double RADIUS = 4.0D;
    private static final int MAX_SUBJECTS = 64;

    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        Entity target = context.entityTarget();
        if ((target == null && context.entityQuery() != null)
            || (target != null && (target.isRemoved() || target.level() != context.level()))) {
            return WordOutcome.terminate(context);
        }
        double strength = context.power(node) * 0.75D;
        if (node.word() == SpellWordId.BLAST && target != null) {
            if (!context.permits(target) || !movable(target)) return WordOutcome.terminate(context);
            Vec3 direction = context.manifestation() == null ? Vec3.ZERO : context.manifestation().effectiveMotion();
            if (direction.lengthSqr() < 1.0e-8) {
                var caster = context.caster();
                if (caster == null) return WordOutcome.terminate(context);
                direction = caster.getLookAngle();
            }
            apply(target, direction, strength);
            Vec3 start = target.getBoundingBox().getCenter();
            ModNetwork.visual(context.level(), Kind.DIRECTED, start, start.add(direction.normalize()), 0);
        } else {
            Vec3 center = center(context);
            List<Entity> subjects = new ArrayList<>();
            context.level().getEntities(EntityTypeTest.forClass(Entity.class), new AABB(center, center).inflate(RADIUS),
                entity -> context.permits(entity) && movable(entity) && entity.getBoundingBox().getCenter().distanceToSqr(center) <= RADIUS * RADIUS,
                subjects, MAX_SUBJECTS);
            double signed = node.word() == SpellWordId.VACUUM ? -strength : strength;
            for (Entity entity : subjects) apply(entity, entity.getBoundingBox().getCenter().subtract(center), signed);
            ModNetwork.visual(context.level(), signed < 0 ? Kind.INWARD : Kind.OUTWARD,
                center, center, (float) RADIUS);
        }
        return WordOutcome.continueWith(context);
    }

    private static Vec3 center(SpellExecutionContext context) {
        if (context.focus() == SpellExecutionContext.Focus.POINT || context.phase() == SpellPhase.IMPACT) return context.position();
        if (context.entityTarget() != null) return context.entityTarget().getBoundingBox().getCenter();
        if (context.blockTarget() != null && context.manifestation() == null) return Vec3.atCenterOf(context.blockTarget());
        return context.manifestation() == null ? context.position() : context.manifestation().position();
    }

    private static boolean movable(Entity entity) {
        return entity.isAlive() && !entity.isSpectator()
            && (entity.isPushable() || entity instanceof Projectile || entity instanceof ItemEntity);
    }

    private static void apply(Entity entity, Vec3 direction, double strength) {
        if (entity instanceof SpellManifestationEntity manifestation) {
            manifestation.acceptImpulse(MotionBehavior.impulse(manifestation.effectiveMotion(), direction, strength));
        } else {
            entity.setDeltaMovement(MotionBehavior.impulse(entity.getDeltaMovement(), direction, strength));
            entity.hasImpulse = true;
            entity.hurtMarked = true;
        }
    }
}
