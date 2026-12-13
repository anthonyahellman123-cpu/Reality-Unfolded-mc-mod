package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;

/** An unwired branch selects the terminal. Either output may be wired in a graph. */
public final class IfWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        if (context.condition() == null) return WordOutcome.terminate(context);
        boolean selected = context.condition();
        int next = selectBranch(node, selected);
        SpellDebug.branch(context, node.id(), (selected ? "TRUE" : "FALSE")
            + (next == SpellProgram.TERMINAL ? " (end)" : " → #" + next));
        return WordOutcome.branch(context, next);
    }

    public static int selectBranch(SpellNode node, boolean condition) {
        int branchIndex = condition ? 0 : 1;
        return node.next().size() > branchIndex ? node.next().get(branchIndex) : SpellProgram.TERMINAL;
    }
}
