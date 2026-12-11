package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;

/** SUSTAIN purchases continuous upkeep of the current persistent manifestation. */
public final class SustainWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        if (context.manifestation() == null || !context.manifestation().activateSustain()) {
            return WordOutcome.terminate(context);
        }
        return WordOutcome.continueWith(context);
    }
}
