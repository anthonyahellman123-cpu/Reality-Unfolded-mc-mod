package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.runtime.TargetResolver;

/** Probe once. NEAREST can still resolve the same filtered query afterwards. */
public final class DetectWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        boolean found;
        if (context.entityTarget() != null) {
            found = context.spatialPoint() != null;
        } else if (context.selectionQuery() != null) {
            found = TargetResolver.any(context, context.selectionQuery());
        } else if (context.focus() == SpellExecutionContext.Focus.ORIGIN && context.manifestation() != null) {
            found = !context.manifestation().isRemoved();
        } else if (context.blockTarget() != null) {
            var block = context.blockTarget();
            found = SpaceWord.available(context, block) && !context.level().getBlockState(block).isAir();
        } else {
            found = context.focus() == SpellExecutionContext.Focus.POINT;
        }
        SpellDebug.condition(context, "DETECT", found);
        return WordOutcome.continueWith(context.withCondition(found));
    }
}
