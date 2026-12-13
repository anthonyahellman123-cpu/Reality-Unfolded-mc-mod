package com.anthonyahellman.realityunfolded.entity;

/** A compact read-only description for tracking clients. No client-side scheduling. */
public final class ManifestationAppearance {
    public static final int HELD = 1;
    public static final int TIMED = 2;
    public static final int SUSTAINED = 4;

    public static final int FLIGHT = 8;
    public static final int RETRACING = 16;
    public static final int CONVERGING = 32;
    public static final int DETOUR = 64;

    private ManifestationAppearance() {}

    public static byte flags(boolean held, boolean timed, boolean sustained, boolean flight) {
        return (byte) ((held ? HELD : 0) | (timed ? TIMED : 0) | (sustained ? SUSTAINED : 0)
            | (flight ? FLIGHT : 0));
    }
}
