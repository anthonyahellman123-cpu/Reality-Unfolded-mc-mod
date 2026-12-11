package com.anthonyahellman.realityunfolded.spell.runtime;

import java.util.function.BooleanSupplier;

/** One manifestation's paid upkeep window, measured in server ticks. */
public final class SustainClock {
    public static final int WINDOW_TICKS = 20;
    private boolean active;
    private int paidTicks;
    public SustainClock(boolean active, int paidTicks) {
        this.active = active;
        this.paidTicks = active ? Math.max(0, Math.min(WINDOW_TICKS, paidTicks)) : 0;
    }

    public boolean active() { return active; }
    public int paidTicks() { return paidTicks; }

    /** Activation prepays the first window. Repeating the word does not stack upkeep. */
    public boolean activate(BooleanSupplier pay) {
        if (active) return true;
        if (!pay.getAsBoolean()) return false;
        active = true;
        paidTicks = WINDOW_TICKS;
        return true;
    }

    /** False means termination; there is never an unpaid grace tick. */
    public boolean tick(BooleanSupplier pay) {
        if (!active) return true;
        if (paidTicks == 0) {
            if (!pay.getAsBoolean()) return false;
            paidTicks = WINDOW_TICKS;
        }
        paidTicks--;
        return true;
    }
}
