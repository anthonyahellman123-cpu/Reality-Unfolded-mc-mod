package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.network.SpellVisualPacket;
import com.anthonyahellman.realityunfolded.network.SpellVisualPacket.Kind;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class VoidParticlePathsTest {
    private static final ResourceLocation WORLD = new ResourceLocation("realityunfolded", "test_reality");
    private static final Vec3 FROM = new Vec3(12.25, 65.5, -100);
    private static final Vec3 TO = FROM.add(256, 0, 0);

    private static SpellVisualPacket event(Kind kind) {
        return switch (kind) {
            case OUTWARD, INWARD -> new SpellVisualPacket(WORLD, kind, FROM, FROM, 4);
            case DIRECTED, CHAIN -> new SpellVisualPacket(WORLD, kind, FROM, FROM.add(0, 1, 0), 0);
            case LINK -> new SpellVisualPacket(WORLD, kind, FROM, TO, 0, 512, 65000);
        };
    }

    private static List<Vec3> points(Kind kind, int age) {
        List<Vec3> points = new ArrayList<>();
        VoidParticlePaths.sample(event(kind), age, (p, silver) -> points.add(p));
        return points;
    }

    @Test void packetsRoundTripWithoutReadingTheNextEvent() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (Kind kind : Kind.values()) SpellVisualPacket.encode(event(kind), buf);
            for (Kind kind : Kind.values()) assertEquals(event(kind), SpellVisualPacket.decode(buf));
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test void longLinkIsBoundedAndVisibleFromItsMiddle() {
        var link = event(Kind.LINK);
        assertTrue(link.near(FROM.add(128, 47, 0), 48));
        assertFalse(link.near(FROM.add(-49, 0, 0), 48));
        assertFalse(link.near(TO.add(0, 0, 49), 48));
        assertTrue(event(Kind.INWARD).near(FROM, 48));
        var line = points(Kind.LINK, 0);
        assertEquals(33, line.size());
        assertEquals(FROM, line.get(0));
        assertEquals(TO, line.get(line.size() - 1));
        assertTrue(points(Kind.LINK, 1).isEmpty());
    }

    @Test void areaEventsTraceTheSameRadiusInReverseAndStop() {
        double previous = 0;
        for (int t = 0; t < VoidParticlePaths.PULSE_TICKS; t++) {
            var outward = points(Kind.OUTWARD, t);
            var inward = points(Kind.INWARD, VoidParticlePaths.PULSE_TICKS - 1 - t);
            assertEquals(20, outward.size());
            double radius = outboundRadius(outward);
            assertTrue(radius > previous);
            previous = radius;
            for (int i = 0; i < outward.size(); i++) {
                assertEquals(radius, FROM.distanceTo(outward.get(i)), 1.0e-8);
                assertEquals(0, outward.get(i).distanceTo(inward.get(i)), 1.0e-8);
            }
        }
        assertEquals(4, previous, 1.0e-8);
        assertTrue(points(Kind.OUTWARD, VoidParticlePaths.PULSE_TICKS).isEmpty());
    }

    private static double outboundRadius(List<Vec3> points) {
        return FROM.distanceTo(points.get(0));
    }

    @Test void aChainArcStartsAndEndsAtItsRecipientsEvenOnAVerticalJump() {
        var start = points(Kind.CHAIN, 0);
        var end = points(Kind.CHAIN, VoidParticlePaths.PULSE_TICKS - 1);
        assertEquals(FROM, start.get(0));
        assertEquals(0, event(Kind.CHAIN).to().distanceTo(end.get(3)), 1.0e-8);
        assertTrue(points(Kind.CHAIN, VoidParticlePaths.PULSE_TICKS).isEmpty());
    }

    @Test void verticalDirectionalPushStaysNarrow() {
        for (Vec3 point : points(Kind.DIRECTED, VoidParticlePaths.PULSE_TICKS - 1)) {
            assertEquals(1, point.y - FROM.y, 1.0e-8);
            assertTrue(point.subtract(FROM).horizontalDistance() <= .026);
        }
    }
}
