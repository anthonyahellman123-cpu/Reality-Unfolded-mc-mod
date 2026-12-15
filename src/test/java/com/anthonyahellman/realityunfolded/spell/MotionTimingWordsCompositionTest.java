package com.anthonyahellman.realityunfolded.spell;

import com.anthonyahellman.realityunfolded.mana.SpellManaCost;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphCodec;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphCompiler;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DECELERATE, TIMER and CONVERGE as ordinary words: they must go through the shared parser,
 * graph codec, compiler, NBT and mana planner like every other word, with no special cases.
 */
class MotionTimingWordsCompositionTest {
    private static final List<String> COMPOSITIONS = List.of(
        "ORB FLIGHT VELOCITY(8) DECELERATE TIMER(40)",
        "OTHER BOLT FLIGHT SPLIT(3) DECELERATE LINK IMPACT CONVERGE",
        "BOLT HOME REDIRECT DECELERATE IMPACT CONVERGE",
        "ORB FLIGHT VELOCITY(4) SPLIT(4) DECELERATE TIMER(28) CONVERGE TIMER(14)",
        "ORB DELAY(10) RELEASE DECELERATE TIMER(20)");

    @Test void everyCompositionSurvivesTextGraphAndSavedProgramUnchanged() throws Exception {
        for (String text : COMPOSITIONS) {
            var parsed = SpellParser.parse(text);
            var graph = SpellGraphCodec.decode(SpellGraphCodec.encode(SpellGraphCodec.fromProgram(parsed)));
            var compiled = SpellGraphCompiler.compile(graph);
            assertEquals(parsed.nodes(), compiled.nodes(), text);
            assertEquals(parsed.nodes(), SpellProgram.load(parsed.save()).nodes(), text);
            assertEquals(SpellManaCost.quote(parsed), SpellManaCost.quote(compiled), text);
            assertEquals(SpellProgramAnalysis.estimatedManifestations(parsed),
                SpellProgramAnalysis.estimatedManifestations(compiled), text);
        }
    }

    @Test void decelerateAndConvergeTakeNoArgumentButTimerRequiresOne() {
        for (String invalid : List.of("ORB DECELERATE(3)", "BOLT SPLIT IMPACT CONVERGE(2)", "ORB TIMER")) {
            assertThrows(SpellValidationException.class, () -> SpellParser.parse(invalid), invalid);
        }
    }

    @Test void registeredPricesAreTheDocumentedMotionAndFlowCategories() {
        assertEquals(3, WordRegistry.presentation(SpellWordId.DECELERATE).manaCost());
        assertEquals(3, WordRegistry.presentation(SpellWordId.CONVERGE).manaCost());
        assertEquals(2, WordRegistry.presentation(SpellWordId.TIMER).manaCost());
        assertNull(WordRegistry.presentation(SpellWordId.DECELERATE).parameter());
        assertNull(WordRegistry.presentation(SpellWordId.CONVERGE).parameter());
        assertSame(WordRegistry.TICKS, WordRegistry.presentation(SpellWordId.TIMER).parameter());
    }

    @Test void decelerateAndConvergeEachCostOneMotionWordPerSplitChild() throws Exception {
        for (int children : new int[]{2, 3, 8, 16}) {
            String base = "BOLT FLIGHT SPLIT(" + children + ") IMPACT";
            int plain = SpellManaCost.quote(SpellParser.parse(base));
            assertEquals(plain + 3 * children,
                SpellManaCost.quote(SpellParser.parse(base.replace(" IMPACT", " DECELERATE IMPACT"))), "DECELERATE x" + children);
            assertEquals(plain + 3 * children,
                SpellManaCost.quote(SpellParser.parse(base + " CONVERGE")), "CONVERGE x" + children);
        }
        // Anchored to the documented price of the same shape with OTHER (+1): 45 for SPLIT(3).
        assertEquals(44, SpellManaCost.quote(SpellParser.parse("BOLT FLIGHT SPLIT(3) IMPACT CONVERGE")));
        assertEquals(53, SpellManaCost.quote(SpellParser.parse("BOLT FLIGHT SPLIT(3) DECELERATE IMPACT CONVERGE")));
    }

    @Test void timerIsPrepaidPerChildAndByWholeSecondsOfItsDuration() throws Exception {
        for (int ticks : new int[]{1, 20, 21, 200}) {
            for (int children : new int[]{2, 16}) {
                int without = SpellManaCost.quote(SpellParser.parse("ORB SPLIT(" + children + ")"));
                int with = SpellManaCost.quote(SpellParser.parse("ORB SPLIT(" + children + ") TIMER(" + ticks + ")"));
                assertEquals(children * (2 + (int) Math.ceil(ticks / 20.0)), with - without,
                    "TIMER(" + ticks + ") x SPLIT(" + children + ")");
            }
        }
    }
}
