package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;

public final class VerticalTravelWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        var subject = context.manifestation();
        if (subject == null || subject.isRemoved()) return WordOutcome.terminate(context);
        subject.setVerticalTravel(node.word() == SpellWordId.RISE ? 1 : -1);
        return WordOutcome.continueWith(context);
    }
}
