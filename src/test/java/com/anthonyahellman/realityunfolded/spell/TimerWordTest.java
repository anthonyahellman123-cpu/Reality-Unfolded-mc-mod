package com.anthonyahellman.realityunfolded.spell;

import com.anthonyahellman.realityunfolded.mana.SpellManaCost;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphCodec;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class TimerWordTest {
    @Test void movingOriginAndCapturedPositionDivergeWithoutAReleaseToken() {
        Vec3 arrival = new Vec3(3, 8, -2);
        var start = SpatialWordsTest.origin();
        var moving = start.afterTravel(arrival);
        assertEquals(arrival, moving.spatialPoint());
        assertFalse(moving.releaseAvailable());
        assertTrue(start.delayed().releaseAvailable());
        var selected = start.withBlockTarget(new BlockPos(11, 2, 5), Direction.UP);
        assertEquals(selected.blockTarget(), selected.afterTravel(arrival).blockTarget());
        var captured = selected.atPosition(selected.spatialPoint());
        assertSame(captured, captured.afterTravel(arrival));
        assertNull(captured.blockTarget());
    }

    @Test void acceptsOnlyTheSameTickRangeAsTheVisualControl() throws Exception {
        for (String invalid : List.of("TIMER", "TIMER(0)", "TIMER(-1)", "TIMER(201)", "TIMER(99999999999)")) {
            assertThrows(SpellValidationException.class, () -> SpellParser.parse(invalid), invalid);
        }
        for (String text : List.of("ORB TIMER(1)", "ORB RISE TIMER(40) SINK TIMER(200)",
                "BOLT TIMER(8) AIR IF VACUUM", "BOLT IMPACT TIMER(20) ORE IF BLAST")) {
            var parsed = SpellParser.parse(text);
            var graph = SpellGraphCodec.decode(SpellGraphCodec.encode(SpellGraphCodec.fromProgram(parsed)));
            assertEquals(text, parsed.source());
            assertEquals(parsed.nodes(), SpellGraphCompiler.compile(graph).nodes());
            assertEquals(parsed.nodes(), SpellProgram.load(parsed.save()).nodes());
        }
    }

    @Test void paysFiniteTimersOnceAndPrepaysEverySegmentOfARepeatingTimer() throws Exception {
        var finite = SpellManaCost.plan(SpellParser.parse("BOLT TIMER(20) IMPACT IGNITE"));
        assertEquals(new SpellManaCost.Plan(19, false), finite);
        var cycle = new SpellProgram(0, List.of(
            new SpellNode(0, SpellWordId.RISE, 0, 1, List.of(1)),
            new SpellNode(1, SpellWordId.TIMER, 21, 1, List.of(0))), "");
        assertEquals(new SpellManaCost.Plan(7, true), SpellManaCost.plan(cycle));
        assertEquals(28, SpellManaCost.quoteContinuation(cycle, List.of(0), 2));
        var bypass = new SpellProgram(0, List.of(
            new SpellNode(0, SpellWordId.TIMER, 1, 1, List.of(1)),
            new SpellNode(1, SpellWordId.IF, 0, 1, List.of(1, 0))), "");
        assertThrows(SpellValidationException.class, () -> SpellManaCost.plan(bypass));
    }
}
