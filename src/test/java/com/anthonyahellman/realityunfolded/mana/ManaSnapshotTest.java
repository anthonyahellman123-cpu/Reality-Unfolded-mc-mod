package com.anthonyahellman.realityunfolded.mana;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ManaSnapshotTest {
    @Test void regenerationIncreasesAsManaIsMissing() {
        assertEquals(1, new ManaSnapshot(100, 100, 1).effectiveRegeneration());
        assertEquals(1.5, new ManaSnapshot(50, 100, 1).effectiveRegeneration());
        assertEquals(2, new ManaSnapshot(0, 100, 1).effectiveRegeneration());
    }

    @Test void zeroCapacityAndExtremeFiniteRatesAreSafe() {
        assertEquals(0, new ManaSnapshot(0, 0, 0).fraction());
        assertTrue(Double.isFinite(new ManaSnapshot(0, 100, Double.MAX_VALUE).effectiveRegeneration()));
    }

    @Test void rejectsMalformedSnapshots() {
        assertThrows(IllegalArgumentException.class, () -> new ManaSnapshot(Double.NaN, 100, 1));
        assertThrows(IllegalArgumentException.class, () -> new ManaSnapshot(101, 100, 1));
        assertThrows(IllegalArgumentException.class, () -> new ManaSnapshot(0, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> new ManaSnapshot(0, 100, -1));
    }
}
