package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.spell.SpellWordId;
import com.anthonyahellman.realityunfolded.spell.WordRegistry;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphDraft;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GrimoireParameterInputTest {
    @Test void velocityUsesRealUnitsAndExplicitReadMode() {
        var velocity = WordRegistry.presentation(SpellWordId.VELOCITY);
        assertEquals("0.7", GrimoireParameterInput.display(velocity, 7));
        assertEquals(7, GrimoireParameterInput.parse(velocity, ".7"));
        assertEquals(40, GrimoireParameterInput.parse(velocity, "4"));
        assertEquals(-1, GrimoireParameterInput.parse(velocity, "read"));
        assertThrows(IllegalArgumentException.class, () -> GrimoireParameterInput.parse(velocity,"4.1"));
        assertThrows(IllegalArgumentException.class, () -> GrimoireParameterInput.parse(velocity,"0.75"));
        assertThrows(IllegalArgumentException.class, () -> GrimoireParameterInput.parse(velocity,"-1"));
    }

    @Test void exactValuesUseExistingWordBoundsAndDoNotClamp() {
        var timer = WordRegistry.presentation(SpellWordId.TIMER);
        assertEquals(137, GrimoireParameterInput.parse(timer,"137"));
        assertThrows(IllegalArgumentException.class, () -> GrimoireParameterInput.parse(timer,"201"));
        assertThrows(IllegalArgumentException.class, () -> GrimoireParameterInput.parse(timer,"1.5"));
        var graph = new SpellGraphDraft();
        int id = graph.add(SpellWordId.TIMER,0,0).id();
        assertTrue(graph.setParameter(id,137));
        assertFalse(graph.setParameter(id,201));
        assertEquals(137,graph.node(id).integerArgument());
        int bolt = graph.add(SpellWordId.BOLT,100,0).id();
        assertFalse(graph.setParameter(bolt,1));
    }

    @Test void positioningDoesNotInvalidateTheSemanticQuote() {
        var graph = new SpellGraphDraft();
        int timer = graph.add(SpellWordId.TIMER,0,0).id();
        long initial = graph.semanticRevision();
        graph.move(timer,100,100);
        assertEquals(initial,graph.semanticRevision());
        graph.setParameter(timer,137);
        assertTrue(graph.semanticRevision() > initial);
    }
}
