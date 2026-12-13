package com.anthonyahellman.realityunfolded.spell.runtime;

import com.anthonyahellman.realityunfolded.mana.SpellManaCost;
import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.programmer.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MotionBehaviorTest {
    @Test void continuousSpeedChangesComposeAndCancel() {
        Vec3 start = new Vec3(1, 0, 0);
        Vec3 faster = MotionBehavior.speedStep(start, 1);
        assertTrue(faster.length() > start.length());
        assertTrue(MotionBehavior.speedStep(faster, 1).length() > faster.length());
        assertEquals(start.length(), MotionBehavior.speedStep(faster, -1).length(), 1e-8);
        assertEquals(0, MotionBehavior.adjustTrend(1, -1));
        assertEquals(2, MotionBehavior.adjustTrend(1, 1));
    }

    @Test void speedBoundAndStationaryStateRemainSafe() {
        assertEquals(MotionBehavior.MAX_SPEED, MotionBehavior.speedStep(new Vec3(4, 0, 0), 4).length(), 1e-8);
        assertEquals(Vec3.ZERO, MotionBehavior.speedStep(Vec3.ZERO, 4));
        assertEquals(4, MotionBehavior.adjustTrend(Integer.MAX_VALUE, 1));
    }

    @Test void floatRemovesVerticalDriftButPreservesHorizontalVelocity() {
        assertEquals(new Vec3(2, 0, -3), MotionBehavior.floatMotion(new Vec3(2, 5, -3)));
        assertEquals(Vec3.ZERO, MotionBehavior.floatMotion(new Vec3(0, -5, 0)));
    }

    @Test void newWordsCompileThroughTextAndCanvasAndArePriced() throws Exception {
        SpellProgram text = SpellParser.parse("ORB ACCELERATE DECELERATE FLOAT");
        SpellGraphDraft graph = SpellGraphCodec.fromProgram(text);
        SpellProgram compiled = SpellGraphCompiler.compile(SpellGraphCodec.decode(SpellGraphCodec.encode(graph)));
        assertEquals(text.nodes(), compiled.nodes());
        assertEquals(17, SpellManaCost.quote(compiled));
        assertEquals(SpellWordId.FLOAT, compiled.node(3).word());
    }

    @Test void opposingImpulsesPreserveTangentialMotion() {
        Vec3 motion = new Vec3(0, 1, 0);
        Vec3 direction = new Vec3(8, 0, 0);
        Vec3 pushed = MotionBehavior.impulse(motion, direction, 0.75);
        assertEquals(new Vec3(0.75, 1, 0), pushed);
        assertEquals(motion, MotionBehavior.impulse(pushed, direction, -0.75));
        assertEquals(motion, MotionBehavior.impulse(motion, Vec3.ZERO, 1));
        assertEquals(motion, MotionBehavior.impulse(motion, direction, Double.NaN));
        assertEquals(4, MotionBehavior.impulse(new Vec3(3, 0, 0), direction, 4).length(), 1e-8);
        assertEquals(6, MotionBehavior.impulse(new Vec3(6, 0, 0), direction, 1).length(), 1e-8);
    }

    @Test void impulseAndSteeringGlyphsRoundTripWithTheSamePrice() throws Exception {
        SpellProgram program = SpellParser.parse("BOLT HOME REDIRECT IMPACT VACUUM BLAST");
        SpellGraphDraft graph = SpellGraphCodec.fromProgram(program);
        SpellProgram restored = SpellGraphCompiler.compile(SpellGraphCodec.decode(SpellGraphCodec.encode(graph)));
        assertEquals(program.nodes(), restored.nodes());
        assertEquals(22, SpellManaCost.quote(program));
        assertEquals(SpellManaCost.quote(program), SpellManaCost.quote(restored));
    }

    @Test void verticalTravelReversesGraduallyAndPreservesHorizontalMotion() {
        Vec3 motion = new Vec3(1, 0, 2);
        for (int tick = 0; tick < 20; tick++) motion = MotionBehavior.verticalTravelStep(motion, 1);
        assertEquals(0.30, motion.y, 1e-8);
        assertEquals(0.255, MotionBehavior.verticalTravelStep(motion, -1).y, 1e-8);
        for (int tick = 0; tick < 20; tick++) motion = MotionBehavior.verticalTravelStep(motion, -1);
        assertEquals(-0.30, motion.y, 1e-8);
        assertEquals(1, motion.x, 1e-8);
        assertEquals(2, motion.z, 1e-8);
        Vec3 launched = new Vec3(0, 1, 0);
        assertEquals(launched, MotionBehavior.verticalTravelStep(launched, 1));
        assertEquals(launched, MotionBehavior.verticalTravelStep(launched, 0));
    }

    @Test void verticalTravelCannotBypassTheSpeedCapAfterVelocity() {
        for (int sign : new int[]{1, -1}) {
            var motion = new Vec3(4, 0, 0);
            for (int i = 0; i < 20; i++) {
                motion = MotionBehavior.verticalTravelStep(motion, sign);
                assertTrue(motion.length() <= MotionBehavior.MAX_SPEED + 1.e-8);
                assertTrue(motion.y * sign > 0);
            }
        }
    }

    @Test void verticalTravelRoundTripsThroughTheCanvasAndSharesTextPricing() throws Exception {
        SpellProgram text = SpellParser.parse("ORB RISE DELAY(20) SINK");
        SpellGraphDraft graph = SpellGraphCodec.fromProgram(text);
        SpellProgram compiled = SpellGraphCompiler.compile(SpellGraphCodec.decode(SpellGraphCodec.encode(graph)));
        assertEquals(text.nodes(), compiled.nodes());
        assertEquals(17, SpellManaCost.quote(compiled));
        assertEquals(SpellManaCost.quote(text), SpellManaCost.quote(compiled));
    }
}
