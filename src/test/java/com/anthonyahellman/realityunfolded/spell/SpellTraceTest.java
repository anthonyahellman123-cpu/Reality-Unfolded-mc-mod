package com.anthonyahellman.realityunfolded.spell;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class SpellTraceTest {
    @Test void isolatesPlayersAndRejectsLateEventsFromSupersededCasts() {
        var first = SpatialWordsTest.origin();
        var other = SpatialWordsTest.origin();
        SpellTrace.begin(first);
        SpellTrace.begin(other);
        SpellTrace.note(first, "first");
        assertTrue(SpellTrace.latest(other.casterId()).isEmpty());
        var next = new SpellExecutionContext(null, first.casterId(), UUID.randomUUID(), UUID.randomUUID(),
            null, SpellPhase.CAST, first.position(), null, null, null, null, null, null, false, false,
            1, SpellExecutionContext.Focus.ORIGIN, false);
        SpellTrace.begin(next);
        SpellTrace.note(first, "stale callback");
        assertTrue(SpellTrace.latest(first.casterId()).isEmpty());
        for (int i = 0; i < 40; i++) SpellTrace.note(next, "event " + i);
        var snapshot = SpellTrace.latest(first.casterId());
        assertEquals(SpellTrace.MAX_LINES, snapshot.size());
        assertTrue(snapshot.get(0).endsWith("event 24"));
        assertTrue(snapshot.get(15).endsWith("event 39"));
        SpellTrace.stopping(null);
        assertTrue(SpellTrace.latest(first.casterId()).isEmpty());
    }
}
