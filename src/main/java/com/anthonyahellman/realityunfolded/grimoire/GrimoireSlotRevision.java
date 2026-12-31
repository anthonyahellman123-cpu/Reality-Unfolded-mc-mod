package com.anthonyahellman.realityunfolded.grimoire;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** A content revision, not a sequence number; all saved fields participate. */
public final class GrimoireSlotRevision {
    private GrimoireSlotRevision() {}

    public static String of(String name, String source, String graph, boolean legacy) {
        MessageDigest digest = sha256();
        add(digest, name);
        add(digest, source);
        add(digest, graph);
        digest.update((byte)(legacy ? 1 : 0));
        return HexFormat.of().formatHex(digest.digest());
    }

    public static String identity(String player, String world) {
        MessageDigest digest = sha256();
        add(digest, player);
        add(digest, world);
        return HexFormat.of().formatHex(digest.digest());
    }

    private static void add(MessageDigest digest, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        int n = bytes.length;
        digest.update((byte)(n >>> 24));
        digest.update((byte)(n >>> 16));
        digest.update((byte)(n >>> 8));
        digest.update((byte)n);
        digest.update(bytes);
    }

    private static MessageDigest sha256() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
}
