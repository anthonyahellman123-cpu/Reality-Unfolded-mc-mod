package com.anthonyahellman.realityunfolded.mana;

/** Immutable, validated server-to-client resource snapshot. Never an input to server payment. */
public record ManaSnapshot(double current, double maximum, double regenPerSecond) {
    public ManaSnapshot {
        if (!Double.isFinite(current) || !Double.isFinite(maximum) || !Double.isFinite(regenPerSecond)
            || current < 0 || maximum < 0 || current > maximum || regenPerSecond < 0) {
            throw new IllegalArgumentException("Invalid mana snapshot");
        }
    }

    public double fraction() {
        return maximum > 0 ? current / maximum : 0;
    }

    /** Provisional curve: base regeneration increases toward double at empty. */
    public double effectiveRegeneration() {
        double rate = regenPerSecond * (2.0D - fraction());
        return Double.isFinite(rate) ? rate : Double.MAX_VALUE;
    }
}
