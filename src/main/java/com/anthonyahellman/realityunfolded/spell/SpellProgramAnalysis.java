package com.anthonyahellman.realityunfolded.spell;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Deterministic information that both validation and player presentation can trust. */
public final class SpellProgramAnalysis {
    public static final int MAX_MANIFESTATIONS = 64;

    private SpellProgramAnalysis() {}

    private record State(int id, boolean hasForm) {}
    private record Visit(State state, boolean exit) {}

    /** Estimate one traversal. Count a split's replacement children and a chain's suffix only.
     * The mana planner separately verifies payment boundaries on repeating paths. */
    public static int estimatedManifestations(SpellProgram program) {
        State root = new State(program.rootNode(), false);
        ArrayDeque<Visit> pending = new ArrayDeque<>();
        Set<Integer> active = new HashSet<>();
        Map<State, Integer> totals = new HashMap<>();
        pending.push(new Visit(root, false));
        while (!pending.isEmpty()) {
            Visit visit = pending.pop();
            State state = visit.state();
            SpellNode node = program.node(state.id());
            if (node == null || totals.containsKey(state)) continue;
            boolean creates = node.word() == SpellWordId.BOLT || node.word() == SpellWordId.ORB;
            boolean childForm = node.word() != SpellWordId.CHAIN && (creates || state.hasForm());
            if (!visit.exit()) {
                if (!active.add(state.id())) continue;
                pending.push(new Visit(state, true));
                for (int id : node.next()) pending.push(new Visit(new State(id, childForm), false));
                continue;
            }
            long suffix = 0;
            for (int id : node.next()) {
                if (active.contains(id)) continue;
                int cost = totals.getOrDefault(new State(id, childForm), 0);
                suffix = node.word() == SpellWordId.IF ? Math.max(suffix, cost) : suffix + cost;
            }
            long count = switch (node.word()) {
                case SPLIT -> state.hasForm() ? node.integerArgument() - 1L + node.integerArgument() * suffix : 0;
                case CHAIN -> node.integerArgument() * suffix;
                default -> (creates ? 1 : 0) + suffix;
            };
            totals.put(state, (int) Math.min(count, MAX_MANIFESTATIONS + 1));
            active.remove(state.id());
        }
        return totals.getOrDefault(root, 0);
    }

    public static String canonicalSource(SpellProgram program) {
        return program.nodes().stream()
            .map(SpellProgramAnalysis::sourceToken)
            .reduce((left, right) -> left + " " + right)
            .orElse("");
    }

    private static String sourceToken(SpellNode node) {
        if (node.word() == SpellWordId.SPLIT && node.integerArgument() == 2) return "SPLIT";
        if (node.word() == SpellWordId.VELOCITY && node.integerArgument() == 0) return "VELOCITY(0)";
        if (node.integerArgument() > 0) return node.word().name() + "(" + node.integerArgument() + ")";
        return node.word().name();
    }
}
