package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;
import net.minecraft.server.level.ServerPlayer;

/** Explicit casting entity reference, independent of the current manifestation. */
public final class CasterWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        ServerPlayer caster = context.caster();
        return caster == null || context.excludeCaster() ? WordOutcome.terminate(context.withCondition(false))
            : WordOutcome.continueWith(context.withEntityTarget(caster).withQuery(null, true));
    }
}
