package com.anthonyahellman.realityunfolded.spell.runtime;

import com.anthonyahellman.realityunfolded.mana.SpellManaCost;
import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.programmer.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ImpactVolleyTest {
    private final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();

    @Test void firstClaimConsumesOnlyItsGateAndDoesNotIncludeSpentSource() {
        var volley = new ImpactVolley();
        UUID other = UUID.randomUUID();
        volley.arm(a, 2);
        volley.arm(b, 2);
        volley.arm(c, 2);
        volley.arm(other, 4);
        assertEquals(List.of(b, c), volley.claim(a));
        assertTrue(volley.claim(b).isEmpty());
        assertTrue(volley.claim(c).isEmpty());
        volley.arm(a, 4);
        assertEquals(List.of(a), volley.claim(other));
    }

    @Test void aWallOrUnloadedMemberDoesNotTakeTheSignalFromItsPeers() {
        var volley = new ImpactVolley();
        volley.arm(a, 2);
        volley.arm(b, 2);
        volley.arm(c, 2);
        volley.leave(a);
        assertTrue(volley.claim(a).isEmpty());
        assertEquals(List.of(c), volley.claim(b));
        volley.arm(a, 2);
        assertTrue(volley.claim(c).isEmpty());
        volley.arm(b, 2);
        assertEquals(List.of(a), volley.claim(b));
    }

    @Test void aMovingReferenceTracksOnlyTheSuppliedCenterWhilePositionRemainsFixed() {
        var hit = new Vec3(0,0,15);
        var moving = ImpactGuidance.create(a, hit, 1.5);
        var fixed = ImpactGuidance.create(null, hit, 1.5);
        assertNotNull(moving);
        assertNotNull(fixed);
        var changed = new Vec3(12,0,0);
        assertEquals(new Vec3(1.5,0,0), moving.step(Vec3.ZERO, changed));
        assertEquals(new Vec3(0,0,1.5), fixed.step(Vec3.ZERO, changed));
        assertNull(moving.step(Vec3.ZERO, null));
        assertEquals(new Vec3(0,0,.25), fixed.step(new Vec3(0,0,14.75), null));
        assertEquals(4, ImpactGuidance.create(a, hit, 90).step(Vec3.ZERO, changed).length(), 1.e-8);
        assertNull(ImpactGuidance.create(a, hit, 0));
        assertNull(ImpactGuidance.create(a, hit, Double.NaN));
    }

    @Test void guidanceSurvivesEntitySaveWithoutKeepingAnEntityReference() {
        for (var action : List.of(ImpactGuidance.create(a, Vec3.ZERO, .7), ImpactGuidance.create(null, Vec3.ZERO, .7))) {
            CompoundTag tag = new CompoundTag();
            action.save(tag);
            assertEquals(action, ImpactGuidance.load(tag));
            tag.getCompound("impact_guidance").putDouble("speed", Double.NaN);
            assertNull(ImpactGuidance.load(tag));
        }
    }

    @Test void noTimerAndNoAdditionalFormsOrPaymentsForTheSignal() throws Exception {
        String source = "OTHER BOLT FLIGHT SPLIT(3) LINK IMPACT CONVERGE";
        var p = SpellParser.parse(source);
        assertEquals(3, SpellProgramAnalysis.estimatedManifestations(p));
        assertEquals(51, SpellManaCost.quote(p));
        assertEquals(45, SpellManaCost.quote(SpellParser.parse(source.replace(" LINK", ""))));
        var graph = SpellGraphCodec.decode(SpellGraphCodec.encode(SpellGraphCodec.fromProgram(p)));
        var compiled = SpellGraphCompiler.compile(graph);
        assertEquals(p.nodes(), compiled.nodes());
        assertEquals(SpellManaCost.quote(p), SpellManaCost.quote(compiled));
    }
}
