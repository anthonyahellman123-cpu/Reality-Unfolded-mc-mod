package com.anthonyahellman.realityunfolded.spell.runtime;

import com.anthonyahellman.realityunfolded.spell.runtime.Convergence.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Planning limits, goal selection and persistence for the timed group form of CONVERGE. */
class ConvergenceEdgeCasesTest {
    @Test void selectedCentersAreAveragedAndAnUntargetedMemberOnlyAffectsTheDuration() {
        var plan = Convergence.plan(List.of(
            new Member(Vec3.ZERO, 1, new Vec3(4, 0, 0)),
            new Member(new Vec3(10, 0, 0), 1, new Vec3(8, 0, 0)),
            new Member(new Vec3(0, 0, 10), 1, null)));
        assertNotNull(plan);
        assertEquals(new Vec3(6, 0, 0), plan.goal());
        // The untargeted member is the farthest from the shared goal, so it sets the pace.
        assertEquals(12, plan.ticks());
    }

    @Test void withNoSelectedCenterTheGroupMeetsAtItsOwnCentroid() {
        var plan = Convergence.plan(List.of(
            new Member(new Vec3(-4, 0, 0), 1, null), new Member(new Vec3(4, 0, 0), 1, null)));
        assertNotNull(plan);
        assertEquals(Vec3.ZERO, plan.goal());
        assertEquals(4, plan.ticks());
    }

    @Test void theMaximumDurationIsInclusiveAndFailsClosedBeyondIt() {
        Vec3 edge = new Vec3(Convergence.MAX_TICKS, 0, 0);
        var reachable = Convergence.plan(List.of(new Member(Vec3.ZERO, 1, edge), new Member(edge, 0, edge)));
        assertNotNull(reachable);
        assertEquals(Convergence.MAX_TICKS, reachable.ticks());
        assertNotNull(reachable.step(Vec3.ZERO));

        Vec3 beyond = new Vec3(Convergence.MAX_TICKS + .5, 0, 0);
        assertNull(Convergence.plan(List.of(new Member(Vec3.ZERO, 1, beyond), new Member(beyond, 0, beyond))));
    }

    @Test void planningUsesTheCappedSpeedNotTheClaimedOne() {
        double reach = MotionBehavior.MAX_SPEED * Convergence.MAX_TICKS;
        Vec3 limit = new Vec3(reach, 0, 0);
        var plan = Convergence.plan(List.of(new Member(Vec3.ZERO, 10, limit), new Member(limit, 0, limit)));
        assertNotNull(plan);
        assertEquals(Convergence.MAX_TICKS, plan.ticks());
        assertNotNull(plan.step(Vec3.ZERO));

        Vec3 past = new Vec3(reach + 1, 0, 0);
        assertNull(Convergence.plan(List.of(new Member(Vec3.ZERO, 10, past), new Member(past, 0, past))));
    }

    @Test void savedRoutesKeepOnlyTheirRemainingTicksAndRejectCorruptValues() {
        Vec3 goal = new Vec3(1, 2, 3);
        var tag = new CompoundTag();
        new Convergence(goal, Convergence.MAX_TICKS).save(tag);
        assertEquals(new Convergence(goal, Convergence.MAX_TICKS), Convergence.load(tag));
        for (int corrupt : new int[]{0, -1, Convergence.MAX_TICKS + 1}) {
            tag.putInt("converge_ticks", corrupt);
            assertNull(Convergence.load(tag), "ticks=" + corrupt);
        }
        tag.putInt("converge_ticks", 5);
        assertNotNull(Convergence.load(tag));
        tag.remove("converge_y");
        assertNull(Convergence.load(tag));
    }

    @Test void aRouteCountsDownToItsEndAndRefusesOutOfRangeDurations() {
        Vec3 goal = new Vec3(0, 0, 9);
        assertNull(new Convergence(goal, 1).next());
        assertEquals(new Convergence(goal, 2), new Convergence(goal, 3).next());
        assertNull(new Convergence(goal, 0).step(Vec3.ZERO));
        assertNull(new Convergence(goal, Convergence.MAX_TICKS + 1).step(Vec3.ZERO));
    }
}
