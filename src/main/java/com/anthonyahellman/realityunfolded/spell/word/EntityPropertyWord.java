package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.runtime.TargetResolver;

/** Adds one property to an existing branch-local query; never invents a target or broadens the selection. */
public final class EntityPropertyWord implements SpellWord {
    private final EntityQuery.Property property;

    public EntityPropertyWord(EntityQuery.Property property) { this.property = property; }

    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        EntityQuery original = context.selectionQuery();
        if (original == null) return WordOutcome.terminate(context.withCondition(false));
        EntityQuery query = original.withProperty(property);
        Boolean found = context.sensing() ? TargetResolver.any(context, query) : null;
        SpellExecutionContext refined = context.withEntityTarget(null).withQuery(query, found);
        if (found != null) SpellDebug.condition(refined, node.word().name(), found);
        return WordOutcome.continueWith(refined);
    }
}
