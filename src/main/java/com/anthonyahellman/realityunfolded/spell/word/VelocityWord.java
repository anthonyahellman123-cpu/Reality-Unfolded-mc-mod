package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.entity.SpellManifestationEntity;
import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.runtime.MotionBehavior;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Bare VELOCITY samples a vector. A numbered use sets form speed in tenths of a block per tick. */
public final class VelocityWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        SpellManifestationEntity form = context.manifestation();
        Entity source = context.entityTarget() != null ? context.entityTarget() : form;
        if (node.integerArgument() < 0) {
            if (source == null || !source.isAlive() || source.level() != context.level()
                || !context.permits(source)) return WordOutcome.terminate(context);
            Vec3 motion = source instanceof SpellManifestationEntity other
                ? other.effectiveMotion() : source.getDeltaMovement();
            SpellTrace.note(context, "VELOCITY read " + motion);
            if (form != null && source != form && !form.impactSpent()) {
                form.acceptImpulse(MotionBehavior.boundedVector(motion));
            }
            return WordOutcome.continueWith(context);
        }
        if (form == null || form.isRemoved() || form.impactSpent()) return WordOutcome.terminate(context);
        Vec3 heading = form.effectiveMotion();
        if (heading.lengthSqr() < 1.0e-8 && context.caster() != null) heading = context.caster().getLookAngle();
        Vec3 velocity = MotionBehavior.withSpeed(heading, node.integerArgument() / 10.0);
        form.acceptImpulse(velocity);
        SpellTrace.note(context, "VELOCITY set " + velocity);
        return WordOutcome.continueWith(context);
    }
}
