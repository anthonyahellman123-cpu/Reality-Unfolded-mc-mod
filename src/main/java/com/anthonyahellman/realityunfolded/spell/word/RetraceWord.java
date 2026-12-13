package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;

public final class RetraceWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        var form = context.manifestation();
        if (form == null || !form.beginRetrace()) {
            SpellTrace.note(context, "RETRACE needs a live form with a recorded path");
            return WordOutcome.terminate(context);
        }
        SpellTrace.note(context, "RETRACE returning along recorded travel");
        return WordOutcome.continueWith(context);
    }
}
