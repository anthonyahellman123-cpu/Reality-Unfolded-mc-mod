package com.anthonyahellman.realityunfolded.spell;

import com.anthonyahellman.realityunfolded.mana.SpellManaCost;
import com.anthonyahellman.realityunfolded.spell.programmer.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PowerModifierTest {
    private static int cost(String source) throws Exception {
        return SpellManaCost.quote(SpellParser.parse(source));
    }

    @Test void costFallsMoreSlowlyThanPowerAndKeepsTheFloor() throws Exception {
        assertEquals(.25, SpellParser.parse("BLAST DAMPEN").node(0).powerMultiplier());
        assertEquals(2, cost("BLAST DAMPEN"));
        assertEquals(4, cost("EXPLOSION DAMPEN"));
        assertEquals(3, cost("EXPLOSION DAMPEN DAMPEN"));
        assertEquals(1, cost("EXPLOSION" + " DAMPEN".repeat(12)));
        assertEquals(1, cost("DAMPEN"));
        assertEquals(6 + 2 + 6, cost("BOLT DAMPEN IMPACT IGNITE"));
        assertEquals(8 + 2 + 4, cost("BOLT IMPACT IGNITE DAMPEN"));
    }

    @Test void repeatedMixedPostfixWordsAreIdenticalAfterSavingAGraph() throws Exception {
        for (String text : List.of("BOLT AMPLIFY AMPLIFY IMPACT BLAST DAMPEN",
                "VACUUM AMPLIFY DAMPEN AMPLIFY", "IGNITE DAMPEN DAMPEN EXPLOSION AMPLIFY",
                "BOLT IMPACT DAMPEN BLAST")) {
            SpellProgram parsed = SpellParser.parse(text);
            var draft = SpellGraphCodec.decode(SpellGraphCodec.encode(SpellGraphCodec.fromProgram(parsed)));
            var compiled = SpellGraphCompiler.compile(draft);
            assertEquals(parsed.nodes(), compiled.nodes());
            assertEquals(SpellManaCost.quote(parsed), SpellManaCost.quote(compiled));
        }
        assertEquals(1, SpellParser.parse("VACUUM AMPLIFY DAMPEN AMPLIFY").node(0).powerMultiplier());
    }

    @Test void aModifierAfterAJoinAppliesToEachEligiblePath() throws Exception {
        var graph = new SpellGraphDraft();
        var branch = graph.add(SpellWordId.IF, 0, 0);
        var left = graph.add(SpellWordId.BLAST, 1, 0);
        var right = graph.add(SpellWordId.VACUUM, 1, 1);
        var suffix = graph.add(SpellWordId.DAMPEN, 2, 0);
        graph.connect(branch.id(), SpellPort.TRUE, left.id());
        graph.connect(branch.id(), SpellPort.FALSE, right.id());
        graph.connect(left.id(), SpellPort.NEXT, suffix.id());
        graph.connect(right.id(), SpellPort.NEXT, suffix.id());
        var compiled = SpellGraphCompiler.compile(graph);
        assertEquals(.25, compiled.node(left.id()).powerMultiplier());
        assertEquals(.25, compiled.node(right.id()).powerMultiplier());
        assertEquals(3, SpellManaCost.quote(compiled));
    }
}
