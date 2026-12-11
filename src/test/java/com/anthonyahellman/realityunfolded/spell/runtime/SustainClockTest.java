package com.anthonyahellman.realityunfolded.spell.runtime;

import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import static org.junit.jupiter.api.Assertions.*;

class SustainClockTest {
    @Test void activationAndEachWindowMustBePaidExactlyOnce() {
        SustainClock clock = new SustainClock(false, 0);
        AtomicInteger count = new AtomicInteger();
        BooleanSupplier pay = () -> { count.incrementAndGet(); return true; };
        assertTrue(clock.activate(pay));
        assertTrue(clock.activate(pay));
        assertEquals(1, count.get());
        for (int i = 0; i < 20; i++) assertTrue(clock.tick(pay));
        assertEquals(1, count.get());
        assertTrue(clock.tick(pay));
        assertEquals(2, count.get());
        assertEquals(19, clock.paidTicks());
    }

    @Test void noUnpaidGracePeriod() {
        SustainClock clock = new SustainClock(false, 0);
        assertFalse(clock.activate(() -> false));
        assertFalse(clock.active());
        assertTrue(clock.activate(() -> true));
        for (int i = 0; i < 20; i++) assertTrue(clock.tick(() -> false));
        assertFalse(clock.tick(() -> false));
    }

    @Test void reloadPreservesRemainingPaidTicks() {
        SustainClock clock = new SustainClock(true, 2);
        assertTrue(clock.tick(() -> false));
        assertTrue(clock.tick(() -> false));
        assertFalse(clock.tick(() -> false));
        assertEquals(20, new SustainClock(true, Integer.MAX_VALUE).paidTicks());
        assertEquals(0, new SustainClock(false, 20).paidTicks());
    }
}
