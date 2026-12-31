package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.client.GrimoireEditHistory.Draft;
import java.util.Objects;

/** Separates working instructions, their origin revision and the latest authoritative saved version. */
public final class GrimoireEditorSlot {
    public record Saved(String revision, Draft draft) {
        public Saved { Objects.requireNonNull(revision); Objects.requireNonNull(draft); }
    }
    public record Stored(String originRevision, Draft draft) {
        public Stored { Objects.requireNonNull(originRevision); Objects.requireNonNull(draft); }
    }

    private Saved saved;
    private String originRevision;
    private GrimoireEditHistory history;

    public GrimoireEditorSlot(Saved saved, Stored stored) {
        this.saved = Objects.requireNonNull(saved);
        boolean restore = stored != null && !stored.draft().equals(saved.draft());
        originRevision = restore ? stored.originRevision() : saved.revision();
        history = new GrimoireEditHistory(restore ? stored.draft() : saved.draft());
    }

    public Draft current() { return history.current(); }
    public Saved saved() { return saved; }
    public boolean dirty() { return !current().equals(saved.draft()); }
    public boolean conflict() { return dirty() && !originRevision.equals(saved.revision()); }
    public Stored stored() { return dirty() ? new Stored(originRevision, current()) : null; }
    public boolean canUndo() { return history.canUndo(); }
    public boolean canRedo() { return history.canRedo(); }
    public void endGroup() { history.endGroup(); }

    public boolean record(Draft next, boolean rename, long now) {
        if (current().equals(next)) return false;
        if (!dirty()) originRevision = saved.revision();
        return history.record(next, rename, now);
    }

    public boolean undo() {
        // A revert can be undone; retain the old origin so an older draft stays conflicted.
        return history.undo();
    }

    public boolean redo() {
        return history.redo();
    }

    /** Reverting is itself undoable, even for a restored conflicting draft. */
    public boolean revert(long now) {
        history.endGroup();
        return record(saved.draft(), false, now);
    }

    /** Acknowledge only the exact submitted snapshot; later edits remain unsaved. */
    public void accept(Saved next, Draft acknowledged) {
        boolean wasDirty = dirty();
        saved = Objects.requireNonNull(next);
        if (acknowledged != null && next.draft().equals(acknowledged)) {
            originRevision = next.revision();
        } else if (!wasDirty) {
            // A clean editor follows the server. Drop history only when content actually changed.
            if (!current().equals(next.draft())) history = new GrimoireEditHistory(next.draft());
            originRevision = next.revision();
        } else if (!dirty()) {
            originRevision = next.revision();
        }
        history.endGroup();
    }
}
