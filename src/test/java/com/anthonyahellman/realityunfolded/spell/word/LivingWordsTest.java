package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.mana.SpellManaCost;
import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.programmer.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class LivingWordsTest {
    @Test void newWordsAreOrdinaryRegistryEntriesAndRoundTripThroughGraphAndNbt() throws Exception {
        for (String text : List.of("CASTER HEAL DAMPEN", "TOUCH HARM AMPLIFY", "OTHER BOLT HOME IMPACT FREEZE",
            "PLAYER NEAREST INVISIBLE", "OTHER ENTITY CHAIN(3) LIGHTNING",
            "CASTER SNEAKING IF HEAL", "CASTER ALIVE IF INVISIBLE")) {
            var parsed = SpellParser.parse(text);
            var draft = SpellGraphCodec.decode(SpellGraphCodec.encode(SpellGraphCodec.fromProgram(parsed)));
            var compiled = SpellGraphCompiler.compile(draft);
            assertEquals(parsed.nodes(), compiled.nodes());
            assertEquals(parsed.nodes(), SpellProgram.load(parsed.save()).nodes());
            assertEquals(SpellManaCost.quote(parsed), SpellManaCost.quote(compiled));
        }
        for (var id : List.of(SpellWordId.HARM, SpellWordId.HEAL, SpellWordId.FREEZE,
                SpellWordId.INVISIBLE, SpellWordId.LIGHTNING)) {
            assertTrue(id.acceptsPower());
            assertEquals("EFFECT", WordRegistry.presentation(id).category());
        }
        for (var id : List.of(SpellWordId.ALIVE, SpellWordId.SNEAKING)) {
            assertFalse(id.acceptsPower());
            assertEquals("LOGIC", WordRegistry.presentation(id).category());
        }
    }

    @Test void baseAndAmplifiedEffectsHaveNonlinearManaCosts() throws Exception {
        assertEquals(7, SpellManaCost.quote(SpellParser.parse("CASTER HEAL")));
        assertEquals(5, SpellManaCost.quote(SpellParser.parse("CASTER HEAL DAMPEN")));
        assertEquals(28, SpellManaCost.quote(SpellParser.parse("TOUCH HARM AMPLIFY")));
        assertEquals(12, SpellManaCost.quote(SpellParser.parse("LIGHTNING")));
        assertEquals(51, SpellManaCost.quote(SpellParser.parse("LIGHTNING AMPLIFY")));
        var chain = SpellParser.parse("OTHER ENTITY CHAIN(3) HEAL");
        assertEquals(4, SpellManaCost.entryPayment(chain, SpellManaCost.plan(chain)));
        assertEquals(6, SpellManaCost.quoteRecipient(chain, chain.node(2), 1, false));
        assertEquals(7, SpellManaCost.quoteRecipient(chain, chain.node(2), 1, true));
    }

    @Test void effectsDoNotAcceptUnpricedParameters() {
        for (String id : List.of("HARM", "HEAL", "FREEZE", "INVISIBLE", "LIGHTNING", "ALIVE", "SNEAKING")) {
            assertThrows(SpellValidationException.class, () -> SpellParser.parse(id + "(999)"));
        }
    }

    @Test void numericStrengthScalesAndDurationsStayBounded() {
        assertEquals(1.5F, LivingEffectWord.scaledHp(LivingEffectWord.HARM_HP, .25));
        assertEquals(8F, LivingEffectWord.scaledHp(LivingEffectWord.HEAL_HP, 2));
        assertEquals(15, LivingEffectWord.scaledDuration(LivingEffectWord.FREEZE_TICKS, .25));
        assertEquals(320, LivingEffectWord.scaledDuration(LivingEffectWord.INVISIBLE_TICKS, 2));
        assertEquals(1, LivingEffectWord.scaledDuration(60, 1.e-12));
        assertEquals(LivingEffectWord.MAX_STATUS_TICKS, LivingEffectWord.scaledDuration(60, 1.e30));
        assertTrue(Float.isFinite(LivingEffectWord.scaledHp(8, 1.e100)));
    }
}
