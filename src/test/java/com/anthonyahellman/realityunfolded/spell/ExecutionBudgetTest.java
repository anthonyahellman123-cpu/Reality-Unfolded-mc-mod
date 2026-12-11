package com.anthonyahellman.realityunfolded.spell;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExecutionBudgetTest {
    @Test
    void nestedAndSiblingResumesShareNodeBudget() {
        ExecutionBudget budget = new ExecutionBudget();
        assertTrue(budget.enterResume());
        assertTrue(budget.consumeNode());
        assertTrue(budget.enterResume());
        for (int i = 0; i < ExecutionBudget.MAX_NODES - 2; i++) {
            assertTrue(budget.consumeNode());
        }
        budget.exitResume();
        assertTrue(budget.enterResume());
        assertTrue(budget.consumeNode());
        assertFalse(budget.consumeNode());
        assertFalse(budget.enterResume());
        budget.exitResume();
        budget.exitResume();
        assertFalse(budget.canResume());
    }

    @Test
    void nestedResumeDepthIsBoundedAndUnwinds() {
        ExecutionBudget budget = new ExecutionBudget();
        for (int i = 0; i < ExecutionBudget.MAX_NESTED_RESUMES; i++) {
            assertTrue(budget.enterResume());
        }
        assertFalse(budget.enterResume());
        budget.exitResume();
        assertTrue(budget.enterResume());
        for (int i = 0; i < ExecutionBudget.MAX_NESTED_RESUMES; i++) {
            budget.exitResume();
        }
        assertTrue(budget.enterResume());
        budget.exitResume();
    }
}
