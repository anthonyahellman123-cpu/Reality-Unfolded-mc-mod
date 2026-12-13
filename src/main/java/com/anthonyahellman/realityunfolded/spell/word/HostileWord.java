package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.runtime.TargetResolver;

public final class HostileWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        if (context.selectionQuery() == null) return WordOutcome.terminate(context.withCondition(false));
        EntityQuery query = context.selectionQuery().hostile();
        Boolean found = context.sensing() ? TargetResolver.any(context, query) : null;
        SpellExecutionContext refined = context.withEntityTarget(null).withQuery(query, found);
        if (found != null) SpellDebug.condition(refined, "HOSTILE", found);
        return WordOutcome.continueWith(refined);
    }
}
