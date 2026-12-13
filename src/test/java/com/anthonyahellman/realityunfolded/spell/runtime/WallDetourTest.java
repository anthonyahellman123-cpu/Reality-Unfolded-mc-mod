package com.anthonyahellman.realityunfolded.spell.runtime;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class WallDetourTest {
    @Test void clearFlightIsCheapAndSealedTerrainFallsBackToImpact() {
        var tests = new AtomicInteger();
        var east = new Vec3(1, 0, 0);
        assertNull(WallDetour.find(Vec3.ZERO, east, (a,b) -> { tests.incrementAndGet(); return true; }));
        assertEquals(1, tests.get());
        tests.set(0);
        assertNull(WallDetour.find(Vec3.ZERO, east, (a,b) -> { tests.incrementAndGet(); return false; }));
        assertTrue(tests.get() <= 13);
        assertNull(WallDetour.find(Vec3.ZERO, Vec3.ZERO, (a,b) -> fail()));
        assertNull(WallDetour.find(Vec3.ZERO, new Vec3(Double.NaN,0,0), (a,b) -> fail()));
    }

    @Test void bothFlanksBlockedChooseVerticalAndRejoinWithoutCuttingCorners() {
        Vec3 p = Vec3.ZERO;
        Vec3 velocity = new Vec3(1,0,0);
        var detour = WallDetour.find(p, velocity, (a,b) -> Math.max(a.y,b.y) > 1);
        assertNotNull(detour);
        assertEquals(1, detour.side().y, 1.e-8);
        boolean cleared = false;
        int steps = 0;
        while (detour != null && steps++ < 20) {
            Vec3 step = detour.step(p);
            assertTrue(step.length() <= velocity.length() + 1.e-8);
            p = p.add(step);
            if (p.x > 1 && p.x < 3) {
                assertTrue(p.y > 1);
                cleared = true;
            }
            detour = detour.afterMove(p);
            if (detour != null) {
                CompoundTag tag = new CompoundTag();
                detour.save(tag);
                assertEquals(detour, WallDetour.load(tag, p));
                assertNull(WallDetour.load(tag, p.add(100,0,0)));
            }
        }
        assertTrue(cleared);
        assertNull(detour);
        assertTrue(p.x > 4);
        assertEquals(0, p.y, 1.e-8);
    }

    @Test void verticalApproachAndFastestLegalSpeedAlsoHaveSidePaths() {
        for (Vec3 v : new Vec3[]{new Vec3(0,4,0), new Vec3(-4,0,0)}) {
            var route = WallDetour.find(Vec3.ZERO, v,
                (a,b) -> a.cross(v).length() > 0 || b.cross(v).length() > 0);
            assertNotNull(route);
            assertEquals(0, route.side().dot(v), 1.e-8);
            assertTrue(route.step(Vec3.ZERO).length() < 1.2);
        }
    }
}
