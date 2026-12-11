package com.anthonyahellman.realityunfolded.spell.runtime;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DelayedSpellRuntimeTest {
    @Test
    void siblingsRemainPendingUntilTheirOwnDispatchAndCanBeCancelled() {
        List<Integer> pending = new ArrayList<>(List.of(1, 2, 3));
        List<Integer> resumed = new ArrayList<>();

        DelayedSpellRuntime.resumeBatch(pending, tick -> tick <= 2, tick -> {
            resumed.add(tick);
            assertEquals(List.of(2, 3), pending);
            pending.remove(Integer.valueOf(2));
        });

        assertEquals(List.of(1), resumed);
        assertEquals(List.of(3), pending);
    }

    @Test
    void backlogAndNewWorkWaitForLaterBatches() {
        List<Integer> pending = new ArrayList<>(IntStream.rangeClosed(1, 33).boxed().toList());
        List<Integer> resumed = new ArrayList<>();

        DelayedSpellRuntime.resumeBatch(pending, tick -> true, tick -> {
            resumed.add(tick);
            if (tick == 1) pending.add(34);
        });

        assertEquals(IntStream.rangeClosed(1, 32).boxed().toList(), resumed);
        assertEquals(List.of(33, 34), pending);
        DelayedSpellRuntime.resumeBatch(pending, tick -> true, resumed::add);
        assertEquals(IntStream.rangeClosed(1, 34).boxed().toList(), resumed);
        assertEquals(List.of(), pending);
    }
}
