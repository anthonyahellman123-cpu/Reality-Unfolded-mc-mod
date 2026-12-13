package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;

/** FLIGHT controls drag and gravity. BOUNCE changes the response to a solid face. */
public final class TravelWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        var form = context.manifestation();
        if (form == null || form.isRemoved() || form.impactSpent()) return WordOutcome.terminate(context);
        if (node.word() == SpellWordId.FLIGHT) form.enableFlight();
        else if (node.word() == SpellWordId.AVOID_WALLS) {
            if (!form.enableAvoidance()) return WordOutcome.terminate(context);
        } else if (!form.enableBounce()) return WordOutcome.terminate(context);
        return WordOutcome.continueWith(context);
    }
}
