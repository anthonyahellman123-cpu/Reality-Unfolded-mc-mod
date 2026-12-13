package com.anthonyahellman.realityunfolded.spell.programmer;

import com.anthonyahellman.realityunfolded.mana.SpellManaCost;
import com.anthonyahellman.realityunfolded.spell.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SpellPathsTest {
    @Test void allFourPreviewProgramsRoundTripAndFitStartingMana() throws Exception {
        int[] maximumMana = {52, 26, 80, 21};
        int example = 0;
        for (String source : List.of(
            "OTHER ENTITY HOSTILE CHAIN(3) ORB VELOCITY(0) TIMER(40)",
            "ORB FLIGHT VELOCITY(7) RISE TIMER(16) RETRACE TIMER(16)",
            "ORB FLIGHT VELOCITY(4) SPLIT(4) TIMER(28) CONVERGE TIMER(14)",
            "BOLT FLIGHT VELOCITY(5) AVOID_WALLS TIMER(24)")) {
            var text = SpellParser.parse(source);
            var wire = SpellGraphCodec.encode(SpellGraphCodec.fromProgram(text));
            var graph = SpellGraphCompiler.compile(SpellGraphCodec.decode(wire));
            assertEquals(text.nodes(), graph.nodes());
            assertEquals(SpellManaCost.quote(text), SpellManaCost.quote(graph));
            assertEquals(maximumMana[example++], SpellManaCost.quote(graph), source);
        }
    }

    @Test void sameControlsCanReachEveryVisibleValue() throws Exception {
        for (var word : WordRegistry.presentations()) {
            if (!word.hasPlayerParameter()) continue;
            var graph = new SpellGraphDraft();
            int id = graph.add(word.id(), 0, 0).id();
            var spec = word.parameter();
            assertEquals(spec.defaultValue(), graph.node(id).integerArgument());
            for (int i = spec.defaultValue(); i >= spec.minimum(); i--) graph.adjustParameter(id, -1, true);
            for (int i = spec.minimum(); i <= spec.maximum(); i++) {
                assertEquals(i, graph.node(id).integerArgument());
                var p = SpellGraphCompiler.compile(graph);
                assertEquals(i, SpellParser.parse(SpellProgramAnalysis.canonicalSource(p)).node(id).integerArgument());
                graph.adjustParameter(id, 1, true);
            }
            assertEquals(spec.maximum(), graph.node(id).integerArgument());
        }
        assertThrows(SpellValidationException.class, () -> SpellParser.parse("VELOCITY(-1)"));
    }

    @Test void editedAndForgedSplitCountsUseTheSameLimits() throws Exception {
        var graph = SpellGraphCodec.fromProgram(SpellParser.parse("BOLT SPLIT(4) SPLIT(16)"));
        assertEquals(64, SpellProgramAnalysis.estimatedManifestations(SpellGraphCompiler.compile(graph)));
        graph.adjustParameter(1, 1);
        assertThrows(SpellValidationException.class, () -> SpellGraphCompiler.compile(graph));
        for (int count : List.of(-1, 0, 1, 17, Integer.MAX_VALUE)) {
            var malformed = SpellGraphCodec.fromProgram(SpellParser.parse("BOLT SPLIT"));
            String bad = SpellGraphCodec.encode(malformed).replace(",SPLIT,2,", ",SPLIT," + count + ",");
            assertThrows(SpellValidationException.class, () -> SpellGraphCompiler.compile(SpellGraphCodec.decode(bad)));
        }
    }
}
