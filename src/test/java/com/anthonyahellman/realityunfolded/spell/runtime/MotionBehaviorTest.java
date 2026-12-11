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
}
