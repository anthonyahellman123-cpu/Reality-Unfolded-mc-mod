package com.anthonyahellman.realityunfolded.spell;

/** Deterministic information that both validation and player presentation can trust. */
public final class SpellProgramAnalysis {
    public static final int MAX_MANIFESTATIONS = 64;

    private SpellProgramAnalysis() {}

    public static int estimatedManifestations(SpellProgram program) {
        // Canvas drafts can contain disconnected experiments. Only root-reachable
        // instructions can run, so loose nodes cannot consume the safety estimate.
        java.util.Set<Integer> reachable = new java.util.HashSet<>();
        java.util.ArrayDeque<Integer> pending = new java.util.ArrayDeque<>();
        pending.add(program.rootNode());
        while (!pending.isEmpty()) {
            int id = pending.removeFirst();
            if (id == SpellProgram.TERMINAL || !reachable.add(id)) continue;
            SpellNode node = program.node(id);
            if (node != null) pending.addAll(node.next());
        }
        var executable = program.nodes().stream().filter(node -> reachable.contains(node.id())).toList();
        long count = executable.stream().filter(node -> node.word() == SpellWordId.BOLT
            || node.word() == SpellWordId.ORB).count();
        for (SpellNode node : executable) {
            if (node.word() == SpellWordId.SPLIT && count > 0L) {
                count *= node.integerArgument();
                if (count > MAX_MANIFESTATIONS) return MAX_MANIFESTATIONS + 1;
            }
        }
        return (int) count;
    }

    public static String canonicalSource(SpellProgram program) {
        return program.nodes().stream()
            .map(SpellProgramAnalysis::sourceToken)
            .reduce((left, right) -> left + " " + right)
            .orElse("");
    }

    private static String sourceToken(SpellNode node) {
        if (node.word() == SpellWordId.SPLIT && node.integerArgument() == 2) return "SPLIT";
        if (node.integerArgument() > 0) return node.word().name() + "(" + node.integerArgument() + ")";
        return node.word().name();
    }
}
