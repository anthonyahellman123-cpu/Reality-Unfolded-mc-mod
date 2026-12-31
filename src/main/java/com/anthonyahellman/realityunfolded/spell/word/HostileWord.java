package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;

/** Existing hostile filter uses exactly the same conjunctive property machinery as other criteria. */
public final class HostileWord implements SpellWord {
    private static final EntityPropertyWord FILTER = new EntityPropertyWord(EntityQuery.Property.HOSTILE);

    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        return FILTER.execute(program, node, context);
    }
}
