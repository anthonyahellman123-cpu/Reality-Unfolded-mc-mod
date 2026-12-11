package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;

/** SELF refers to the current manifestation, never implicitly to its caster. */
public final class SelfWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        var manifestation = context.manifestation();
        return manifestation == null || manifestation.isRemoved()
            ? WordOutcome.terminate(context.withCondition(false))
            : WordOutcome.continueWith(context.withEntityTarget(manifestation).withQuery(null, true));
    }
}
