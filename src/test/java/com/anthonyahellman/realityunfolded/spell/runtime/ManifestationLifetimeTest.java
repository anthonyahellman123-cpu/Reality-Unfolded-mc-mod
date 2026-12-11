package com.anthonyahellman.realityunfolded.spell.runtime;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ManifestationLifetimeTest {
    @Test void prepaidDelayOutlastsOrdinaryBoltLifetime() {
        ManifestationLifetime age = new ManifestationLifetime(0);
        for (int i = 0; i < 100; i++) assertFalse(age.tick(false, 120));
        for (int i = 0; i < 200; i++) assertFalse(age.tick(true, 120));
        assertEquals(100, age.activeTicks());
        for (int i = 0; i < 20; i++) assertFalse(age.tick(false, 120));
        assertTrue(age.tick(false, 120));
    }

    @Test void savedAgeDoesNotResetOnReload() {
        ManifestationLifetime age = new ManifestationLifetime(120);
        assertTrue(age.tick(false, 120));
        assertEquals(0, new ManifestationLifetime(-1).activeTicks());
    }
}
