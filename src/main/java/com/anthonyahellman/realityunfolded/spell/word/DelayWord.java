package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.runtime.DelayedSpellRuntime;

public final class DelayWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        return DelayedSpellRuntime.schedule(program, node.next(), context, node.integerArgument())
            ? WordOutcome.suspend(context) : WordOutcome.terminate(context);
    }
}
