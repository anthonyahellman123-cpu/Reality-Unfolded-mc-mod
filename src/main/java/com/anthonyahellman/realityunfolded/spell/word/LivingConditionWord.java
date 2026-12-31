package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;

/** Evaluate the resolved subject, leaving it intact for IF's true and false edges. */
public final class LivingConditionWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        var target = LivingSubject.resolve(context);
        boolean result = switch (node.word()) {
            case ALIVE -> target != null;
            case SNEAKING -> target != null && target.isShiftKeyDown();
            default -> throw new IllegalArgumentException("Not a living condition: " + node.word());
        };
        SpellDebug.condition(context, node.word().name(), result);
        return WordOutcome.continueWith(context.withCondition(result));
    }
}
