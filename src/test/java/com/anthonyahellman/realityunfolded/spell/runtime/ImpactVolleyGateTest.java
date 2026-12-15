package com.anthonyahellman.realityunfolded.spell.runtime;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** Gate and ordering rules of the shared index behind SPLIT, LINK and IMPACT CONVERGE. */
class ImpactVolleyGateTest {
    private static UUID id(int n) { return new UUID(0, n); }

    @Test void rearmingMovesAMemberToItsNewGate() {
        var volley = new ImpactVolley();
        volley.arm(id(1), 2);
        volley.arm(id(2), 2);
        volley.arm(id(1), 4);
        assertTrue(volley.claim(id(2)).isEmpty(), "a member that re-armed elsewhere must leave the old gate");
        volley.arm(id(3), 4);
        assertEquals(List.of(id(3)), volley.claim(id(1)));
    }

    @Test void followersAreSignalledInTheOrderTheyArmedSoRedirectsAreDeterministic() {
        var volley = new ImpactVolley();
        volley.arm(id(3), 1);
        volley.arm(id(1), 1);
        volley.arm(id(2), 1);
        assertEquals(List.of(id(3), id(1)), volley.claim(id(2)));
    }

    @Test void aSourceNeverSignalsItselfAndAClaimIsSingleUse() {
        var volley = new ImpactVolley();
        volley.arm(id(1), 1);
        assertTrue(volley.claim(id(1)).isEmpty());
        assertTrue(volley.claim(id(1)).isEmpty());
        assertTrue(volley.claim(id(99)).isEmpty(), "an unarmed bolt has nothing to claim");
    }

    @Test void aMaximumSizedSplitIsClaimedExactlyOnce() {
        var volley = new ImpactVolley();
        IntStream.rangeClosed(1, 16).forEach(n -> volley.arm(id(n), 7));
        var followers = volley.claim(id(16));
        assertEquals(15, followers.size());
        assertFalse(followers.contains(id(16)));
        IntStream.rangeClosed(1, 15).forEach(n -> assertTrue(volley.claim(id(n)).isEmpty(), "second signal for " + n));
        // After a full claim the index is clean and can be armed again for another gate.
        volley.arm(id(1), 8);
        volley.arm(id(2), 8);
        assertEquals(List.of(id(2)), volley.claim(id(1)));
    }
}
