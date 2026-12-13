package com.anthonyahellman.realityunfolded.spell;

import com.anthonyahellman.realityunfolded.mana.SpellManaCost;
import com.anthonyahellman.realityunfolded.spell.programmer.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ChainWordTest {
    @Test void textAndGraphAgreeOnCountAndReserveEveryRecipient() throws Exception {
        var text = SpellParser.parse("ENTITY HOSTILE CHAIN ORB TIMER(20)");
        assertEquals("ENTITY HOSTILE CHAIN(3) ORB TIMER(20)", text.source());
        var encoded = SpellGraphCodec.encode(SpellGraphCodec.fromProgram(text));
        var compiled = SpellGraphCompiler.compile(SpellGraphCodec.decode(encoded));
        assertEquals(text.nodes(), compiled.nodes());
        assertEquals(39, SpellManaCost.quote(compiled));
        assertEquals(3, SpellProgramAnalysis.estimatedManifestations(compiled));
    }

    @Test void theTriggeringFormIsNotDuplicatedByTheChain() throws Exception {
        assertEquals(1, SpellProgramAnalysis.estimatedManifestations(
            SpellParser.parse("BOLT IMPACT CHAIN(6) IGNITE")));
        assertEquals(7, SpellProgramAnalysis.estimatedManifestations(
            SpellParser.parse("BOLT IMPACT CHAIN(3) ORB SPLIT")));
        assertThrows(SpellValidationException.class, () -> SpellParser.parse("CHAIN(8) CHAIN(8) ORB SPLIT"));
    }

    @Test void onlyReachedTargetsBuyTheirSuffixAndNestedChainsNeverDoubleCharge() throws Exception {
        var p = SpellParser.parse("ENTITY HOSTILE CHAIN(4) ORB TIMER(5)");
        var plan = SpellManaCost.plan(p);
        assertEquals(51, plan.initialMana());
        assertEquals(4, SpellManaCost.entryPayment(p, plan));
        assertEquals(11, SpellManaCost.quoteRecipient(p, p.node(2), 1, false));
        assertEquals(12, SpellManaCost.quoteRecipient(p, p.node(2), 1, true));
        assertEquals(48, SpellManaCost.quoteRecipient(p, p.node(2), 2, true));
        var nested = SpellParser.parse("ENTITY CHAIN(2) CHAIN(2) ORB");
        assertEquals(3, SpellManaCost.entryPayment(nested, SpellManaCost.plan(nested)));
        assertEquals(2, SpellManaCost.quoteRecipient(nested, nested.node(1), 1, false));
        assertEquals(9, SpellManaCost.quoteRecipient(nested, nested.node(2), 1, true));
        assertEquals(2, SpellManaCost.quoteContinuation(nested, List.of(1), 1));
    }

    @Test void badCountsCannotBypassCostValidation() {
        for (String invalid : List.of("CHAIN(0)", "CHAIN(9)", "CHAIN(-1)")) {
            assertThrows(SpellValidationException.class, () -> SpellParser.parse(invalid));
        }
        var forged = new SpellProgram(0, List.of(new SpellNode(0, SpellWordId.CHAIN, 0, 1, List.of())), "");
        assertThrows(SpellValidationException.class, () -> SpellManaCost.quote(forged));
    }
}
