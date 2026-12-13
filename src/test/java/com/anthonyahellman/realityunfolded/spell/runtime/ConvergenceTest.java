package com.anthonyahellman.realityunfolded.spell.runtime;

import com.anthonyahellman.realityunfolded.spell.runtime.Convergence.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ConvergenceTest {
    @Test void unequalSpeedsMeetAtTheSameTimeWithoutSpeedingUp() {
        Vec3 a = new Vec3(-2, 0, 1), b = new Vec3(4, 0, 1);
        var route = Convergence.plan(List.of(new Member(a,.25,null), new Member(b,2,null)));
        assertNotNull(route);
        assertEquals(12, route.ticks());
        while (route != null) {
            assertTrue(a.distanceTo(b) > 0);
            assertTrue(route.step(a).length() <= .25);
            a = a.add(route.step(a));
            b = b.add(route.step(b));
            route = route.next();
        }
        assertEquals(a, b);
        assertEquals(new Vec3(1, 0, 1), a);
    }

    @Test void selectedDestinationSurvivesSaveAndHandlesDisplacedFormsSafely() {
        var target = new Vec3(0, 0, 6);
        var plan = Convergence.plan(List.of(new Member(Vec3.ZERO,1,target), new Member(target,0,target)));
        assertNotNull(plan);
        assertEquals(target, plan.goal());
        var tag = new CompoundTag();
        plan.save(tag);
        assertEquals(plan, Convergence.load(tag));
        assertNull(plan.step(new Vec3(200, 0, 0)));
        tag.putDouble("converge_x", Double.NEGATIVE_INFINITY);
        assertNull(Convergence.load(tag));
        tag.putInt("converge_ticks", Integer.MAX_VALUE);
        assertNull(Convergence.load(tag));
    }

    @Test void impossibleGroupsLeaveExistingMotionAlone() {
        Member a = new Member(Vec3.ZERO, .4, null);
        assertNull(Convergence.plan(List.of(a)));
        assertNull(Convergence.plan(List.of(a, new Member(new Vec3(3,0,0),0,null))));
        assertNull(Convergence.plan(List.of(a, new Member(new Vec3(3,0,0),.0001,null))));
        assertNull(Convergence.plan(List.of(a, new Member(new Vec3(3,0,0),.9,new Vec3(1,Double.NaN,2)))));
    }
}
