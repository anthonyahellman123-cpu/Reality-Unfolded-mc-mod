package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;

public final class DecelerateWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        if (context.manifestation() == null || context.manifestation().isRemoved()) return WordOutcome.terminate(context);
        context.manifestation().decelerate();
        return WordOutcome.continueWith(context);
    }
}
