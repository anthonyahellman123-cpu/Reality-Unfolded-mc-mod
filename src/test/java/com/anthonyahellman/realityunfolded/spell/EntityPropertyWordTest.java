package com.anthonyahellman.realityunfolded.spell;

import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphCodec;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphCompiler;
import com.anthonyahellman.realityunfolded.mana.SpellManaCost;
import org.junit.jupiter.api.Test;
import java.util.EnumSet;
import static org.junit.jupiter.api.Assertions.*;

class EntityPropertyWordTest {
    @Test void propertyFiltersAreImmutableConjunctiveAndOrderIndependent() {
        var original = EntityQuery.entities();
        var filtered = original.hostile().withProperty(EntityQuery.Property.UNDEAD).other();
        assertTrue(original.properties().isEmpty());
        assertTrue(original.includeCaster());
        assertTrue(filtered.hostileOnly());
        assertTrue(filtered.requires(EntityQuery.Property.UNDEAD));
        assertFalse(filtered.requires(EntityQuery.Property.AQUATIC));
        assertFalse(filtered.includeCaster());
        assertEquals(filtered, original.other().withProperty(EntityQuery.Property.UNDEAD).hostile());
        assertEquals(filtered, filtered.withProperty(EntityQuery.Property.UNDEAD));
        var properties = EnumSet.of(EntityQuery.Property.AQUATIC);
        var copy = new EntityQuery(EntityQuery.Kind.PLAYER, properties, true);
        properties.clear();
        assertTrue(copy.requires(EntityQuery.Property.AQUATIC));
        assertEquals(EntityQuery.Kind.PLAYER, copy.other().kind());
        assertThrows(UnsupportedOperationException.class, () -> copy.properties().clear());
    }

    @Test void newWordsAreRealRegistryBackedGrammarWithGraphParity() throws Exception {
        for (String text : new String[]{
            "OTHER ENTITY UNDEAD NEAREST BOLT HOME",
            "SENSE ENTITY AQUATIC IF ORB TIMER(20)",
            "ENTITY HOSTILE UNDEAD CHAIN(3) ORB TIMER(20)"
        }) {
            var program = SpellParser.parse(text);
            var graph = SpellGraphCodec.decode(SpellGraphCodec.encode(SpellGraphCodec.fromProgram(program)));
            var compiled = SpellGraphCompiler.compile(graph);
            assertEquals(program.nodes(), compiled.nodes());
            assertEquals(SpellManaCost.quote(program), SpellManaCost.quote(compiled));
        }
        assertThrows(SpellValidationException.class, () -> SpellParser.parse("ENTITY UNDEAD(2)"));
        assertThrows(SpellValidationException.class, () -> SpellParser.parse("ENTITY AQUATIC(3)"));
    }
}
