package com.anthonyahellman.realityunfolded.mana;

import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.programmer.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SpellManaCostTest {
    private int quote(String source) throws Exception { return SpellManaCost.quote(SpellParser.parse(source)); }

    @Test void chargesPrimitivesAndAmplificationNonlinearly() throws Exception {
        assertEquals(6, quote("EXPLOSION"));
        assertEquals(27, quote("EXPLOSION AMPLIFY"));
        assertTrue(quote("EXPLOSION AMPLIFY AMPLIFY") > 2 * quote("EXPLOSION AMPLIFY"));
    }

    @Test void delayAndSplitReserveDownstreamCosts() throws Exception {
        assertTrue(quote("BOLT DELAY(200) IMPACT IGNITE") > quote("BOLT DELAY(20) IMPACT IGNITE"));
        assertTrue(quote("BOLT SPLIT IMPACT IGNITE") > quote("BOLT IMPACT IGNITE"));
        assertTrue(quote("BOLT AMPLIFY IMPACT IGNITE") > quote("BOLT IMPACT IGNITE"));
    }

    @Test void conditionalReservesMostExpensiveBranchNotBoth() throws Exception {
        SpellProgram program = new SpellProgram(0, List.of(
            new SpellNode(0, SpellWordId.IF, 0, 1, List.of(1, 2)),
            new SpellNode(1, SpellWordId.BOLT, 0, 1, List.of()),
            new SpellNode(2, SpellWordId.IGNITE, 0, 1, List.of())), "");
        assertEquals(9, SpellManaCost.quote(program));
    }

    @Test void disconnectedExperimentsDoNotCostMana() throws Exception {
        SpellGraphDraft graph = new SpellGraphDraft();
        graph.add(SpellWordId.BOLT, 0, 0);
        graph.add(SpellWordId.ORB, 10, 10);
        assertEquals(quote("BOLT"), SpellManaCost.quote(SpellGraphCompiler.compile(graph)));
    }

    @Test void unboundedAndNonfiniteProgramsCannotExecuteForAnInvalidQuote() {
        SpellProgram cycle = new SpellProgram(0, List.of(
            new SpellNode(0, SpellWordId.BREAK, 0, 1, List.of(0))), "");
        SpellProgram infinite = new SpellProgram(0, List.of(
            new SpellNode(0, SpellWordId.EXPLOSION, 0, Double.POSITIVE_INFINITY, List.of())), "");
        assertThrows(SpellValidationException.class, () -> SpellManaCost.quote(cycle));
        assertThrows(SpellValidationException.class, () -> SpellManaCost.quote(infinite));
    }

    @Test void convergingBranchesAreNotMistakenForCycles() throws Exception {
        SpellProgram diamond = new SpellProgram(0, List.of(
            new SpellNode(0, SpellWordId.IF, 0, 1, List.of(1, 2)),
            new SpellNode(1, SpellWordId.BOLT, 0, 1, List.of(3)),
            new SpellNode(2, SpellWordId.BREAK, 0, 1, List.of(3)),
            new SpellNode(3, SpellWordId.IGNITE, 0, 1, List.of())), "");
        assertEquals(15, SpellManaCost.quote(diamond));
    }
    @Test void delayBoundedCyclesPrepayEachFiniteSegment() throws Exception {
        SpellProgram cycle = new SpellProgram(0, List.of(
            new SpellNode(0, SpellWordId.IGNITE, 0, 1, List.of(1)),
            new SpellNode(1, SpellWordId.DELAY, 20, 1, List.of(0))), "");
        SpellManaCost.Plan plan = SpellManaCost.plan(cycle);
        assertTrue(plan.segmented());
        assertEquals(9, plan.initialMana());
        assertEquals(9, SpellManaCost.quoteContinuation(cycle, List.of(0), 1));
        assertEquals(36, SpellManaCost.quoteContinuation(cycle, List.of(0), 2));
        assertTrue(SpellProgram.load(cycle.withSegmentedPayment(true).save()).segmentedPayment());
    }

    @Test void rejectsUnboundedCycleHiddenBeyondDelay() {
        SpellProgram program = new SpellProgram(0, List.of(
            new SpellNode(0, SpellWordId.DELAY, 20, 1, List.of(1)),
            new SpellNode(1, SpellWordId.IF, 0, 1, List.of(0, 1))), "");
        assertThrows(SpellValidationException.class, () -> SpellManaCost.plan(program));
    }

    @Test void finiteDelayStaysFullyPrepaid() throws Exception {
        SpellManaCost.Plan plan = SpellManaCost.plan(SpellParser.parse("BOLT DELAY(20) IMPACT IGNITE"));
        assertFalse(plan.segmented());
        assertEquals(19, plan.initialMana());
    }
}
