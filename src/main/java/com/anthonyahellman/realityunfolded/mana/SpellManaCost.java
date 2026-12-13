package com.anthonyahellman.realityunfolded.mana;

import com.anthonyahellman.realityunfolded.spell.*;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Provisional conservative prepayment for the current finite spell runtime.
 * A quote is based on executable edges, never the source string or client data.
 * Cycles through DELAY or TIMER may prepay one finite segment at a time.
 */
public final class SpellManaCost {
    private SpellManaCost() {}

    public record Plan(int initialMana, boolean segmented) {}

    public static int quote(SpellProgram program) throws SpellValidationException {
        return plan(program).initialMana();
    }

    public static Plan plan(SpellProgram program) throws SpellValidationException {
        try {
            return new Plan(Math.max(1, quoteRoots(program, java.util.List.of(program.rootNode()), false)), false);
        } catch (CycleDetected ignored) {
            // Verify every reachable segment, not just the initial one. A cycle
            // that bypasses all paid boundaries cannot be executed safely.
            Set<Integer> visited = new HashSet<>();
            ArrayDeque<Integer> nodes = new ArrayDeque<>();
            nodes.add(program.rootNode());
            try {
                int initial = quoteRoots(program, java.util.List.of(program.rootNode()), true);
                while (!nodes.isEmpty()) {
                    int id = nodes.removeFirst();
                    if (id == SpellProgram.TERMINAL || !visited.add(id)) continue;
                    SpellNode node = program.node(id);
                    if (node == null) throw new SpellValidationException("Mana quote references missing node " + id);
                    if (node.word().isTimed()) quoteRoots(program, node.next(), true);
                    nodes.addAll(node.next());
                }
                return new Plan(Math.max(1, initial), true);
            } catch (CycleDetected invalid) {
                throw new SpellValidationException("Cycle requires a paid DELAY or TIMER boundary on every repeating path");
            }
        }
    }

    /** The plan still validates and quotes the largest graph. A CHAIN buys each suffix on demand. */
    public static int entryPayment(SpellProgram program, Plan plan) throws SpellValidationException {
        if (!program.hasChain()) return plan.initialMana();
        return Math.max(1, quoteRoots(program, java.util.List.of(program.rootNode()), plan.segmented(), true));
    }

    public static int quoteRecipient(SpellProgram program, SpellNode node, double power, boolean hop)
        throws SpellValidationException {
        if (node.word() != SpellWordId.CHAIN) throw new SpellValidationException("Expected CHAIN");
        try {
            int cost = quoteRoots(program, node.next(), program.segmentedPayment(), true);
            return scaledCost(cost + (hop ? 1.0 : 0.0), power);
        } catch (CycleDetected invalid) {
            throw new SpellValidationException("Unbounded chain cannot be prepaid");
        }
    }

    private static int scaledCost(double base, double power) throws SpellValidationException {
        if (!Double.isFinite(power) || power <= 0) throw new SpellValidationException("Invalid continuation power");
        double scaled = Math.ceil(base * Math.pow(Math.max(1, power), 2));
        if (!Double.isFinite(scaled) || scaled > Integer.MAX_VALUE) {
            throw new SpellValidationException("Continuation mana quote exceeds supported range");
        }
        return (int) scaled;
    }

    /** Called exactly once when a segmented cast schedules a new continuation. */
    public static int quoteContinuation(SpellProgram program, java.util.List<Integer> roots, double inheritedPower)
        throws SpellValidationException {
        try {
            return scaledCost(quoteRoots(program, roots, true, true), inheritedPower);
        } catch (CycleDetected invalid) {
            throw new SpellValidationException("Unbounded continuation cannot be prepaid");
        }
    }

    private static int quoteRoots(SpellProgram program, java.util.List<Integer> roots, boolean stopAtTimedWord)
        throws SpellValidationException {
        return quoteRoots(program, roots, stopAtTimedWord, false);
    }

    private static int quoteRoots(SpellProgram program, java.util.List<Integer> roots, boolean stopAtTimedWord,
                                  boolean deferRecipients) throws SpellValidationException {
        Map<Integer, Integer> totals = new HashMap<>();
        Set<Integer> active = new HashSet<>();
        ArrayDeque<Visit> pending = new ArrayDeque<>();
        for (int root : roots) pending.push(new Visit(root, false));
        while (!pending.isEmpty()) {
            Visit visit = pending.pop();
            int id = visit.id();
            if (id == SpellProgram.TERMINAL || totals.containsKey(id)) continue;
            SpellNode node = program.node(id);
            if (node == null) throw new SpellValidationException("Mana quote references missing node " + id);
            if (!visit.exit()) {
                if (!active.add(id)) {
                    throw new CycleDetected();
                }
                pending.push(new Visit(id, true));
                if (!(stopAtTimedWord && node.word().isTimed())) {
                    for (int child : node.next()) pending.push(new Visit(child, false));
                }
                continue;
            }
            double power = node.powerMultiplier();
            if (!Double.isFinite(power) || power <= 0) {
                throw new SpellValidationException("Invalid spell power for mana quote");
            }
            double scale = Math.pow(Math.max(1.0D, power), 2);
            int base = WordRegistry.presentation(node.word()).manaCost();
            // DAMPEN buys precision. Price falls by the fourth root of power, rounded per
            // operation. Never discount unrelated downstream work or upkeep payments.
            double own = power < 1 && node.word().acceptsPower()
                ? Math.max(1, Math.round(base * Math.pow(power, .25))) : base * scale;
            double downstream = 0;
            for (int child : stopAtTimedWord && node.word().isTimed() ? java.util.List.<Integer>of() : node.next()) {
                int cost = child == SpellProgram.TERMINAL ? 0 : totals.get(child);
                downstream = node.word() == SpellWordId.IF ? Math.max(downstream, cost) : downstream + cost;
            }
            if (node.word().isTimed()) {
                if (node.integerArgument() < WordRegistry.TICKS.minimum()
                    || node.integerArgument() > WordRegistry.TICKS.maximum()) {
                    throw new SpellValidationException("Invalid " + node.word() + " duration for mana quote");
                }
                own += Math.ceil(node.integerArgument() / 20.0D);
            }
            if (node.word() == SpellWordId.CHAIN) {
                int targets = node.integerArgument();
                if (targets < WordRegistry.CHAIN_TARGETS.minimum() || targets > WordRegistry.CHAIN_TARGETS.maximum()) {
                    throw new SpellValidationException("Invalid chain size for mana quote");
                }
                if (deferRecipients) downstream = 0;
                else {
                    own += targets - 1;
                    downstream *= targets;
                }
            }
            if (node.word() == SpellWordId.SPLIT) {
                int copies = node.integerArgument();
                if (copies < 2 || copies > 16) {
                    throw new SpellValidationException("Invalid split for mana quote");
                }
                own += (copies - 1) * WordRegistry.presentation(SpellWordId.BOLT).manaCost();
                downstream *= copies;
            }
            // An amplified manifestation carries its power into later impact contexts.
            if (node.word() == SpellWordId.BOLT || node.word() == SpellWordId.ORB) downstream *= scale;
            double total = Math.ceil(own + downstream);
            if (!Double.isFinite(total) || total > Integer.MAX_VALUE || total < 0) {
                throw new SpellValidationException("Spell mana quote exceeds supported numeric range");
            }
            totals.put(id, (int) total);
            active.remove(id);
        }
        long sum = 0;
        for (int root : roots) sum += totals.getOrDefault(root, 0);
        if (sum > Integer.MAX_VALUE) throw new SpellValidationException("Continuation quote exceeds supported range");
        return (int) sum;
    }

    private static final class CycleDetected extends RuntimeException {}
    private record Visit(int id, boolean exit) {}
}
