package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.SpellExecutionContext;
import com.anthonyahellman.realityunfolded.spell.runtime.TargetResolver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import javax.annotation.Nullable;

/** Revalidate resolved subjects after delays and before touching world state. Never invent a recipient. */
final class LivingSubject {
    private LivingSubject() {}

    @Nullable static LivingEntity resolve(SpellExecutionContext context) {
        return context.entityTarget() instanceof LivingEntity living && valid(context, living) ? living : null;
    }

    static boolean valid(SpellExecutionContext context, LivingEntity target) {
        return target.level() == context.level() && !target.isRemoved() && target.isAlive()
            && !target.isSpectator() && context.permits(target)
            && context.level().getEntity(target.getUUID()) == target
            && (context.entityQuery() == null || TargetResolver.matches(context, context.entityQuery(), target));
    }

    /** Harmful non-damage statuses must respect the same player/team rules as direct damage. */
    static boolean canHarm(ServerPlayer caster, LivingEntity target) {
        return !(target instanceof ServerPlayer player) || caster == player || caster.canHarmPlayer(player);
    }
}
