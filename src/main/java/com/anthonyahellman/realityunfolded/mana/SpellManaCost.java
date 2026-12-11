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
 * Cyclic drafts remain editable; executing them awaits a bounded payment model.
 */
public final class SpellManaCost {
    private SpellManaCost() {}

    public static int quote(SpellProgram program) throws SpellValidationException {
        Map<Integer, Integer> totals = new HashMap<>();
        Set<Integer> active = new HashSet<>();
        ArrayDeque<Visit> pending = new ArrayDeque<>();
        pending.push(new Visit(program.rootNode(), false));
        while (!pending.isEmpty()) {
            Visit visit = pending.pop();
            int id = visit.id();
            if (id == SpellProgram.TERMINAL || totals.containsKey(id)) continue;
            SpellNode node = program.node(id);
            if (node == null) throw new SpellValidationException("Mana quote references missing node " + id);
            if (!visit.exit()) {
                if (!active.add(id)) {
                    throw new SpellValidationException("Cyclic spell cannot yet be prepaid safely");
                }
                pending.push(new Visit(id, true));
                for (int child : node.next()) pending.push(new Visit(child, false));
                continue;
            }
            double power = node.powerMultiplier();
            if (!Double.isFinite(power) || power <= 0) {
                throw new SpellValidationException("Invalid spell power for mana quote");
            }
            double scale = Math.pow(Math.max(1.0D, power), 2);
            double own = WordRegistry.presentation(node.word()).manaCost() * scale;
            double downstream = 0;
            for (int child : node.next()) {
                int cost = child == SpellProgram.TERMINAL ? 0 : totals.get(child);
                downstream = node.word() == SpellWordId.IF ? Math.max(downstream, cost) : downstream + cost;
            }
            if (node.word() == SpellWordId.DELAY) {
                if (node.integerArgument() < 1 || node.integerArgument() > 200) {
                    throw new SpellValidationException("Invalid delay for mana quote");
                }
                own += Math.ceil(node.integerArgument() / 20.0D);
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
        return Math.max(1, totals.getOrDefault(program.rootNode(), 0));
    }

    private record Visit(int id, boolean exit) {}
}
