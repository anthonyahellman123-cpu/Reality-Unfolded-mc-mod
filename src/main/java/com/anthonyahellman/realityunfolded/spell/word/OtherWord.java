package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.runtime.TargetResolver;

/** Explicit, branch-local exclusion. Preserve an existing player/hostile filter. */
public final class OtherWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        SpellExecutionContext filtered = context.excludingCaster();
        if (context.entityTarget() != null && !filtered.permits(context.entityTarget())) {
            SpellTrace.note(filtered, "OTHER rejected the selected caster");
            return WordOutcome.terminate(filtered.withCondition(false));
        }
        if (context.manifestation() != null) context.manifestation().excludeCaster();
        if (filtered.sensing() && filtered.entityTarget() == null) {
            boolean found = TargetResolver.any(filtered, filtered.selectionQuery());
            filtered = filtered.withCondition(found);
            SpellDebug.condition(filtered, "OTHER", found);
        }
        SpellTrace.note(filtered, "OTHER excludes caster");
        return WordOutcome.continueWith(filtered);
    }
}
