package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.mana.ManaSnapshot;

/** Presentation cache only. Null until the current server sends its first snapshot. */
public final class ClientManaState {
    private static ManaSnapshot snapshot;
    private ClientManaState() {}
    public static void accept(ManaSnapshot value) { snapshot = value; }
    public static ManaSnapshot snapshot() { return snapshot; }
    public static void clear() { snapshot = null; }
}
