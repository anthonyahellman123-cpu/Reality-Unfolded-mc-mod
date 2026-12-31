package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.client.GrimoireEditHistory.Draft;
import com.anthonyahellman.realityunfolded.client.GrimoireEditorSlot.Stored;
import com.anthonyahellman.realityunfolded.grimoire.GrimoireSlotRevision;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Local, bounded, versioned draft journal. It never updates server-owned knowledge.
 * A failed read leaves the old file untouched; replacements are written to a peer temp file first.
 */
public final class GrimoireDraftStore {
    private static final int MAGIC = 0x52554431; // RUD1
    private static final int VERSION = 1;
    private static final int SLOT_COUNT = 8;
    private static final int MAX_NAME = 48;
    private static final int MAX_GRAPH = 16_384;
    private static final long MAX_FILE_BYTES = 512 * 1024;
    private final Path path;

    public GrimoireDraftStore(Path path) { this.path = Objects.requireNonNull(path); }

    public static Path scopedPath(Path gameDirectory, UUID player, String world) {
        String identity = GrimoireSlotRevision.identity(player.toString(), world);
        return gameDirectory.resolve("reality_unfolded").resolve("drafts").resolve(identity + ".bin");
    }

    public Map<Integer, Stored> load() throws IOException {
        if (Files.notExists(path)) return Map.of();
        if (Files.size(path) > MAX_FILE_BYTES) throw new IOException("Draft journal exceeds its size limit");
        Map<Integer, Stored> result = new HashMap<>();
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))) {
            if (in.readInt() != MAGIC || in.readInt() != VERSION) throw new IOException("Unsupported draft journal");
            int count = in.readInt();
            if (count < 0 || count > SLOT_COUNT) throw new IOException("Invalid draft count");
            for (int i = 0; i < count; i++) {
                int slot = in.readInt();
                Stored entry = new Stored(in.readUTF(), new Draft(in.readUTF(), in.readUTF()));
                validate(slot, entry);
                if (result.put(slot, entry) != null) throw new IOException("Duplicate draft slot");
            }
            if (in.read() != -1) throw new IOException("Unexpected draft data");
        }
        return Map.copyOf(result);
    }

    public void save(Map<Integer, Stored> entries) throws IOException {
        if (entries.size() > SLOT_COUNT) throw new IOException("Too many draft slots");
        for (var entry : entries.entrySet()) validate(entry.getKey(), entry.getValue());
        Path parent = path.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "draft-", ".tmp");
        try {
            try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(temporary)))) {
                out.writeInt(MAGIC);
                out.writeInt(VERSION);
                out.writeInt(entries.size());
                for (var entry : new TreeMap<>(entries).entrySet()) {
                    out.writeInt(entry.getKey());
                    out.writeUTF(entry.getValue().originRevision());
                    out.writeUTF(entry.getValue().draft().name());
                    out.writeUTF(entry.getValue().draft().graph());
                }
            }
            try {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void validate(int slot, Stored entry) throws IOException {
        if (slot < 0 || slot >= SLOT_COUNT || entry == null
            || !entry.originRevision().matches("[0-9a-f]{64}")
            || entry.draft().name().length() > MAX_NAME || entry.draft().graph().length() > MAX_GRAPH) {
            throw new IOException("Invalid stored draft");
        }
    }
}
