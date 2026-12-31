package com.anthonyahellman.realityunfolded.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/** Bounded, independent history for one working spell slot. Snapshots are immutable. */
public final class GrimoireEditHistory {
    public static final int LIMIT = 64;
    private static final long NAME_GROUP_NS = 750_000_000L;
    private final Deque<Draft> undo = new ArrayDeque<>();
    private final Deque<Draft> redo = new ArrayDeque<>();
    private Draft current;
    private boolean nameGroup;
    private long lastNameEdit;

    public record Draft(String name, String graph) {
        public Draft {
            Objects.requireNonNull(name);
            Objects.requireNonNull(graph);
        }
    }

    public GrimoireEditHistory(Draft initial) { current = Objects.requireNonNull(initial); }
    public Draft current() { return current; }
    public boolean canUndo() { return !undo.isEmpty(); }
    public boolean canRedo() { return !redo.isEmpty(); }

    /** Group consecutive keystrokes in a rename, but not across other actions. */
    public boolean record(Draft next, boolean rename, long now) {
        Objects.requireNonNull(next);
        if (current.equals(next)) return false;
        boolean sameNameGroup = rename && nameGroup && redo.isEmpty()
            && current.graph().equals(next.graph()) && now - lastNameEdit >= 0
            && now - lastNameEdit <= NAME_GROUP_NS;
        if (!sameNameGroup) push(undo, current);
        redo.clear();
        current = next;
        nameGroup = rename;
        lastNameEdit = now;
        return true;
    }

    public void endGroup() { nameGroup = false; }

    public boolean undo() {
        endGroup();
        if (!canUndo()) return false;
        push(redo, current);
        current = undo.removeLast();
        return true;
    }

    public boolean redo() {
        endGroup();
        if (!canRedo()) return false;
        push(undo, current);
        current = redo.removeLast();
        return true;
    }

    private static void push(Deque<Draft> stack, Draft draft) {
        if (stack.size() == LIMIT) stack.removeFirst();
        stack.addLast(draft);
    }
}
