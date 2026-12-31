package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.client.GrimoireEditHistory.Draft;
import com.anthonyahellman.realityunfolded.client.GrimoireEditorSlot.Saved;
import com.anthonyahellman.realityunfolded.client.GrimoireEditorSlot.Stored;
import com.anthonyahellman.realityunfolded.grimoire.GrimoireSlotRevision;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class GrimoireEditorStateTest {
    private static final Draft ORIGINAL = new Draft("Original", "graph1");
    private static final Draft EDIT = new Draft("Edited", "graph2");
    private static final Draft LATER = new Draft("Later", "graph3");
    private static final String REV1 = "a".repeat(64);
    private static final String REV2 = "b".repeat(64);

    @Test void nameTypingCoalescesAndNewEditsInvalidateRedo() {
        var h = new GrimoireEditHistory(ORIGINAL);
        h.record(new Draft("O", ORIGINAL.graph()), true, 1);
        h.record(new Draft("Or", ORIGINAL.graph()), true, 100_000_000);
        h.record(new Draft("Orb", ORIGINAL.graph()), true, 200_000_000);
        assertTrue(h.undo());
        assertEquals(ORIGINAL, h.current());
        assertFalse(h.canUndo());
        assertTrue(h.redo());
        assertEquals("Orb", h.current().name());
        h.record(EDIT, false, 300_000_000);
        h.undo();
        h.record(LATER, false, 400_000_000);
        assertFalse(h.canRedo());
    }

    @Test void historyIsBoundedAndNoOpsDoNotConsumeEntries() {
        var h = new GrimoireEditHistory(ORIGINAL);
        assertFalse(h.record(ORIGINAL, false, 0));
        for (int i=0; i<100; i++) h.record(new Draft("Spell", "g"+i), false, i);
        int undone = 0;
        while (h.undo()) undone++;
        assertEquals(GrimoireEditHistory.LIMIT, undone);
    }

    @Test void laterEditsSurviveAcknowledgementAndUndoCanReachSavedVersion() {
        var slot = new GrimoireEditorSlot(new Saved(REV1, ORIGINAL), null);
        slot.record(EDIT, false, 0);
        slot.record(LATER, false, 1);
        slot.accept(new Saved(REV2, EDIT), EDIT);
        assertEquals(LATER, slot.current());
        assertTrue(slot.dirty());
        assertFalse(slot.conflict());
        assertEquals(REV2, slot.stored().originRevision());
        slot.undo();
        assertEquals(EDIT, slot.current());
        assertFalse(slot.dirty());
        assertNull(slot.stored());
    }

    @Test void externalChangeDoesNotDestroyUnsavedWork() {
        var slot = new GrimoireEditorSlot(new Saved(REV1, ORIGINAL), new Stored(REV1, EDIT));
        slot.accept(new Saved(REV2, LATER), null);
        assertEquals(EDIT, slot.current());
        assertTrue(slot.conflict());
        assertTrue(slot.revert(2));
        assertFalse(slot.dirty());
        assertTrue(slot.undo());
        assertEquals(EDIT, slot.current());
        assertTrue(slot.dirty());
        assertTrue(slot.conflict());
    }

    @Test void cleanSlotFollowsServerAndMatchingStoredDraftIsNotRestored() {
        var slot = new GrimoireEditorSlot(new Saved(REV1, ORIGINAL), new Stored(REV2, ORIGINAL));
        assertFalse(slot.dirty());
        slot.accept(new Saved(REV2, EDIT), null);
        assertEquals(EDIT, slot.current());
        assertFalse(slot.dirty());
        assertFalse(slot.canUndo());
    }

    @Test void diskRoundTripAndScopeIsolation(@TempDir Path root) throws Exception {
        UUID player = UUID.randomUUID();
        var p = GrimoireDraftStore.scopedPath(root, player, "world:a");
        var differentWorld = GrimoireDraftStore.scopedPath(root, player, "world:b");
        var differentPlayer = GrimoireDraftStore.scopedPath(root, UUID.randomUUID(), "world:a");
        assertNotEquals(p, differentWorld);
        assertNotEquals(p, differentPlayer);
        assertFalse(p.toString().contains("world:a"));
        var store = new GrimoireDraftStore(p);
        assertTrue(store.load().isEmpty());
        var entries = Map.of(0,new Stored(REV1, EDIT), 7,new Stored(REV2,LATER));
        store.save(entries);
        assertEquals(entries, store.load());
        assertTrue(new GrimoireDraftStore(differentWorld).load().isEmpty());
        store.save(Map.of(7,new Stored(REV2,LATER)));
        assertEquals(Map.of(7,new Stored(REV2,LATER)), store.load());
        store.save(Map.of());
        assertTrue(store.load().isEmpty());
    }

    @Test void invalidWritesAndCorruptFilesDoNotDestroyPreviousData(@TempDir Path root) throws Exception {
        var p = root.resolve("draft.bin");
        var store = new GrimoireDraftStore(p);
        var entries = Map.of(0, new Stored(REV1, EDIT));
        store.save(entries);
        byte[] previous = Files.readAllBytes(p);
        assertThrows(java.io.IOException.class, () -> store.save(Map.of(8,new Stored(REV1,EDIT))));
        assertArrayEquals(previous, Files.readAllBytes(p));
        Files.write(p, new byte[]{1,2,3});
        assertThrows(java.io.IOException.class, store::load);
        assertArrayEquals(new byte[]{1,2,3}, Files.readAllBytes(p));
    }

    @Test void revisionCoversAllSavedFieldsAndAvoidsConcatenationAmbiguity() {
        String r = GrimoireSlotRevision.of("a","bc","d",false);
        assertNotEquals(r, GrimoireSlotRevision.of("ab","c","d",false));
        assertNotEquals(r, GrimoireSlotRevision.of("a","bc","d",true));
        assertEquals(r, GrimoireSlotRevision.of("a","bc","d",false));
    }
}
