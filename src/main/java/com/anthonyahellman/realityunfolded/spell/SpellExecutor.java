package com.anthonyahellman.realityunfolded.spell;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SpellExecutor {
    // A guard only, not spell state; always cleared when the outer invocation ends.
    private static final ThreadLocal<ExecutionBudget> ACTIVE_BUDGET = new ThreadLocal<>();

    private SpellExecutor() {}

    public static void begin(SpellProgram program, SpellExecutionContext context) {
        SpellDebug.cast(program, context);
        execute(program, program.rootNode(), context);
    }

    public static void execute(SpellProgram program, int nodeId, SpellExecutionContext context) {
        execute(program, List.of(nodeId), context);
    }

    public static void execute(SpellProgram program, List<Integer> roots, SpellExecutionContext context) {
        if (roots.isEmpty()) return;
        if (context.caster() == null) {
            SpellDebug.termination(context, "caster not available in execution level");
            return;
        }
        ExecutionBudget budget = ACTIVE_BUDGET.get();
        boolean outermost = budget == null;
        if (outermost) {
            budget = new ExecutionBudget();
            ACTIVE_BUDGET.set(budget);
        }
        try {
            if (!budget.enterResume()) {
                SpellDebug.termination(context, "synchronous resume budget exceeded");
                return;
            }
            try {
                for (int root : roots) {
                    if (!budget.hasNodes()) break;
                    execute(program, root, context, new HashSet<>(), budget);
                }
            } finally {
                budget.exitResume();
            }
        } finally {
            if (outermost) ACTIVE_BUDGET.remove();
        }
    }

    /** Prevents nested manifestation creation from starting a fresh synchronous budget. */
    public static boolean canResumeSynchronously() {
        ExecutionBudget budget = ACTIVE_BUDGET.get();
        return budget == null || budget.canResume();
    }

    private static void execute(SpellProgram program, int nodeId, SpellExecutionContext context,
                                Set<Integer> activePath, ExecutionBudget budget) {
        if (nodeId == SpellProgram.TERMINAL) {
            SpellDebug.termination(context, "terminal continuation");
            return;
        }
        if (!budget.consumeNode()) {
            SpellDebug.termination(context, "execution budget exceeded");
            return;
        }
        if (!activePath.add(nodeId)) {
            SpellDebug.termination(context, "cycle detected at node " + nodeId);
            return;
        }

        SpellNode node = program.node(nodeId);
        if (node == null) {
            SpellDebug.termination(context, "missing node " + nodeId);
            return;
        }
        SpellDebug.node(node, context);
        SpellWord word = WordRegistry.get(node.word());
        WordOutcome outcome = word.execute(program, node, context);
        if (outcome.disposition() == WordDisposition.SUSPEND) return;
        if (outcome.disposition() == WordDisposition.TERMINATE) {
            SpellDebug.termination(outcome.context(), "word requested termination: " + node.word());
            return;
        }

        List<Integer> next = outcome.overridesContinuation() ? outcome.continuation() : node.next();
        if (next.isEmpty()) {
            SpellDebug.termination(outcome.context(), "branch complete");
            return;
        }
        for (int child : next) {
            execute(program, child, outcome.context(), new HashSet<>(activePath), budget);
        }
    }
}
