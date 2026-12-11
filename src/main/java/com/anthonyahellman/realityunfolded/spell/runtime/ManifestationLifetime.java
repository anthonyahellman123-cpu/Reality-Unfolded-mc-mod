package com.anthonyahellman.realityunfolded.spell.runtime;

/** Paid preservation pauses normal active lifetime, not the server's clock. */
public final class ManifestationLifetime {
    private int activeTicks;
    public ManifestationLifetime(int savedTicks) {
        activeTicks = Math.max(0, savedTicks);
    }
    public int activeTicks() { return activeTicks; }
    public boolean tick(boolean delayed, int maximumActiveTicks) {
        if (!delayed && activeTicks < Integer.MAX_VALUE) activeTicks++;
        return activeTicks > maximumActiveTicks;
    }
}
