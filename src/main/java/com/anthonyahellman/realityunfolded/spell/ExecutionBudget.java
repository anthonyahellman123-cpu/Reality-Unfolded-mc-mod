package com.anthonyahellman.realityunfolded.spell;

/** A synchronous execution scope, shared by every nested resume in that scope. */
final class ExecutionBudget {
    static final int MAX_NODES = 256;
    static final int MAX_NESTED_RESUMES = 32;
    private int remaining = MAX_NODES;
    private int nesting;

    boolean canResume() {
        return hasNodes() && nesting < MAX_NESTED_RESUMES;
    }

    boolean enterResume() {
        if (!canResume()) return false;
        nesting++;
        return true;
    }

    void exitResume() {
        nesting--;
    }

    boolean hasNodes() {
        return remaining > 0;
    }

    boolean consumeNode() {
        if (remaining <= 0) return false;
        remaining--;
        return true;
    }
}
