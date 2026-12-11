package com.anthonyahellman.realityunfolded.mana;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ManaDataTest {
    @Test void newPlayerAndReloadPreserveDebit() {
        CompoundTag tag = new CompoundTag();
        ManaData mana = new ManaData(tag);
        assertEquals(100, mana.current());
        assertTrue(mana.consume(31));
        assertEquals(69, new ManaData(tag.copy()).current());
    }

    @Test void rejectsInvalidAndUnaffordableDebitsWithoutMutation() {
        ManaData mana = new ManaData(new CompoundTag());
        for (double amount : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY, 100.0000001, Double.MIN_VALUE}) {
            assertFalse(mana.consume(amount));
            assertEquals(100, mana.current());
        }
        assertTrue(mana.consume(100));
        assertEquals(0, mana.current());
        assertFalse(mana.consume(1));
    }

    @Test void regenerationCapsAtMaximumAndIgnoresInvalidElapsedTicks() {
        ManaData mana = new ManaData(new CompoundTag());
        assertTrue(mana.consume(2));
        assertFalse(mana.regenerate(-20));
        assertTrue(mana.regenerate(10));
        assertEquals(98.51, mana.current(), 0.000001);
        assertTrue(mana.regenerate(200));
        assertEquals(100, mana.current());
        assertFalse(mana.regenerate(20));
    }

    @Test void malformedExistingBalanceDoesNotGrantFreeMana() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("initialized", true);
        tag.putDouble("current", Double.NaN);
        tag.putDouble("maximum", -1);
        ManaData mana = new ManaData(tag);
        assertEquals(0, mana.current());
        assertEquals(100, mana.maximum());
    }
}
