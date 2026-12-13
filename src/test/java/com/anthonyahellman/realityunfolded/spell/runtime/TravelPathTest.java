package com.anthonyahellman.realityunfolded.spell.runtime;

import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.programmer.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TravelPathTest {
    @Test void reverseVisitsEveryTurnEvenAcrossSaveAndLoad() {
        var path = new TravelPath();
        assertFalse(path.begin());
        Vec3 a = new Vec3(1, 0, 1), b = a.add(0, 1, 0), c = b.add(-2, 0, 0);
        path.record(a, b);
        path.record(b, b);
        path.record(b, c);
        assertTrue(path.begin());
        assertFalse(path.begin());
        assertEquals(b, c.add(path.step(c)));
        var tag = new CompoundTag();
        path.save(tag);
        var reloaded = TravelPath.load(tag);
        assertTrue(reloaded.returning());
        assertEquals(a, b.add(reloaded.step(b)));
        assertFalse(reloaded.returning());
        assertNull(reloaded.step(a));
        assertFalse(reloaded.begin());
    }

    @Test void boundedHistoryDropsOldestAndRefusesWarpedSegments() {
        var path = new TravelPath();
        for (int i = 0; i < 400; i++) path.record(new Vec3(i, 0, 0), new Vec3(i + 1, 0, 0));
        assertEquals(TravelPath.CAPACITY, path.size());
        assertTrue(path.begin());
        Vec3 pos = new Vec3(400, 0, 0);
        while (path.returning()) pos = pos.add(path.step(pos));
        assertEquals(400 - TravelPath.CAPACITY, pos.x);
        path.record(pos, pos.add(1, 0, 0));
        path.record(pos, Vec3.ZERO);
        assertFalse(path.begin());
        path.record(pos, pos.add(1, 0, 0));
        assertTrue(path.begin());
        assertEquals(Vec3.ZERO, path.step(Vec3.ZERO));
        assertFalse(path.returning());
    }

    @Test void malformedSavedPathsAreDiscarded() {
        for (long[] data : new long[][]{new long[4], new long[TravelPath.CAPACITY * 3 + 3],
            {0, Double.doubleToLongBits(Double.NaN), 0}, {0,0,0, Double.doubleToLongBits(100),0,0}}) {
            CompoundTag tag = new CompoundTag();
            tag.putLongArray("travel_path", data);
            tag.putBoolean("retracing", true);
            var result = TravelPath.load(tag);
            assertFalse(result.returning());
            assertEquals(0, result.size());
        }
    }

    @Test void velocityReadStopAndSetSurviveAllEditingPaths() throws Exception {
        var source = "ORB VELOCITY VELOCITY(0) VELOCITY(40) TIMER(3) RETRACE";
        var program = SpellParser.parse(source);
        assertEquals(source, program.source());
        assertEquals(source, VisualSpellDraft.fromSource(source).source());
        var graph = SpellGraphCodec.decode(SpellGraphCodec.encode(SpellGraphCodec.fromProgram(program)));
        assertEquals(program.nodes(), SpellGraphCompiler.compile(graph).nodes());
        assertTrue(program.needsHistory());
        assertFalse(SpellParser.parse("ORB VELOCITY").needsHistory());
        assertThrows(SpellValidationException.class, () -> SpellParser.parse("VELOCITY(41)"));
        assertThrows(SpellValidationException.class, () -> SpellParser.parse("VELOCITY(-2)"));
    }

    @Test void velocityConservesDirectionAndCapsExternalVectors() {
        var v = new Vec3(3,0,-4);
        assertEquals(0, MotionBehavior.withSpeed(v, 2).distanceTo(new Vec3(1.2,0,-1.6)), 1.e-8);
        assertEquals(4, MotionBehavior.boundedVector(v).length(), 1.e-8);
        assertEquals(Vec3.ZERO, MotionBehavior.withSpeed(v, 0));
        assertEquals(Vec3.ZERO, MotionBehavior.boundedVector(new Vec3(0, Double.NaN, 0)));
    }
}
