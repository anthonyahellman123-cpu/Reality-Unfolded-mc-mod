package com.anthonyahellman.realityunfolded.spell;

import com.anthonyahellman.realityunfolded.mana.SpellManaCost;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphCodec;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class SpatialWordsTest {
    static SpellExecutionContext origin() {
        UUID id = UUID.randomUUID();
        return new SpellExecutionContext(null, id, id, id, null, SpellPhase.CAST, Vec3.ZERO,
            null, null, null, null, null, null, false, false, 1, SpellExecutionContext.Focus.ORIGIN, false);
    }

    @Test void pointIsABranchLocalValueWithoutBlockAuthority() {
        var subject = origin().withBlockTarget(new BlockPos(4, -3, 7), Direction.WEST);
        var point = subject.atPosition(subject.spatialPoint()).delayed();
        assertEquals(new Vec3(4.5, -2.5, 7.5), point.position());
        assertEquals(SpellExecutionContext.Focus.POINT, point.focus());
        assertNull(point.blockTarget());
        assertNull(point.blockFace());
        assertNull(point.entityQuery());
        assertEquals(Direction.WEST, subject.blockFace());
        assertEquals(Vec3.ZERO, subject.position());
        assertTrue(point.condition());
        assertTrue(point.releaseAvailable());
    }

    @Test void missedSelectionsAndUnresolvedQueriesHaveNoPoint() {
        assertNull(origin().withBlockTarget(null, null).withCondition(true).spatialPoint());
        assertNull(origin().withEntityTarget(null).withQuery(EntityQuery.entities(), true).spatialPoint());
        assertEquals(Vec3.ZERO, origin().spatialPoint());
    }

    @Test void spatialCompositionsRoundTripInTheGrimoire() throws Exception {
        for (String text : List.of("TOUCH ORE IF BREAK", "TOUCH ORE IF MINE", "BOLT IMPACT LAND IF VACUUM",
                "ENTITY HOSTILE DETECT IF NEAREST POSITION ORB", "ORB AIR NOT IF BLAST")) {
            var parsed = SpellParser.parse(text);
            var draft = SpellGraphCodec.decode(SpellGraphCodec.encode(SpellGraphCodec.fromProgram(parsed)));
            var compiled = SpellGraphCompiler.compile(draft);
            assertEquals(parsed.nodes(), compiled.nodes(), text);
            assertEquals(SpellManaCost.quote(parsed), SpellManaCost.quote(compiled));
        }
        assertEquals(9, SpellManaCost.quote(SpellParser.parse("TOUCH ORE IF BREAK")));
    }
}
