package com.anthonyahellman.realityunfolded.spell.runtime;

import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.programmer.*;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class TravelTest {
    @Test void allSixFacesReflectOnlyIncomingNormalMotion() {
        for (Direction face : Direction.values()) {
            Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
            Vec3 tangent = normal.cross(new Vec3(.3, -.4, .7));
            Vec3 incoming = tangent.subtract(normal.scale(1.2));
            Vec3 reflected = MotionBehavior.rebound(incoming, normal);
            assertEquals(1.2, reflected.dot(normal), 1.0e-9);
            assertEquals(incoming.length(), reflected.length(), 1.0e-9);
            assertEquals(tangent.lengthSqr(), tangent.dot(reflected), 1.0e-9);
            assertSame(reflected, MotionBehavior.rebound(reflected, normal));
        }
    }

    @Test void controlledFlightKeepsVerticalDriftAndExplicitSpeedChanges() {
        Vec3 travel = new Vec3(.5, .25, .125);
        for (int i = 0; i < 120; i++) {
            travel = MotionBehavior.maintainFlight(travel, travel.scale(.99));
        }
        assertEquals(.25, travel.y, 1.0e-9);
        var slower = MotionBehavior.speedStep(travel, -1);
        assertEquals(slower.length(), MotionBehavior.maintainFlight(slower, slower.scale(.99)).length(), 1.0e-9);
        assertTrue(slower.length() < travel.length());
        assertSame(Vec3.ZERO, MotionBehavior.maintainFlight(travel, Vec3.ZERO));
        assertSame(travel, MotionBehavior.maintainFlight(slower, travel));
    }

    @Test void movementComposesWithTriggersTimersAndSplit() throws Exception {
        for (String text : List.of("BOLT FLIGHT BOUNCE SPLIT LINK IMPACT VACUUM",
                "BOLT BOUNCE TIMER(80)", "ORB RISE TIMER(12) FLIGHT SINK")) {
            var p = SpellParser.parse(text);
            var compiled = SpellGraphCompiler.compile(SpellGraphCodec.fromProgram(p));
            assertEquals(p.nodes(), compiled.nodes());
            assertEquals(p.nodes(), SpellProgram.load(compiled.save()).nodes());
        }
    }
}
