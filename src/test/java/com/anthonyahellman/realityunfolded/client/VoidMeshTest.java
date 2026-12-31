package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.entity.ManifestationAppearance;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class VoidMeshTest {
    private record Sample(double x, double y, double z, int rgb, int alpha) {}

    private static List<Sample> sample(boolean orb, double t, int flags) {
        List<Sample> points = new ArrayList<>();
        VoidMesh.Vertex vertex = (x, y, z, rgb, a) -> points.add(new Sample(x, y, z, rgb, a));
        if (orb) VoidMesh.orb(vertex, t);
        else VoidMesh.bolt(vertex, t);
        VoidMesh.accents(vertex, orb, t, flags);
        return points;
    }

    @Test void geometryIsFiniteBoundedAndQuadAlignedForAllStates() {
        for (boolean orb : List.of(false, true)) {
            for (int flags = 0; flags < 128; flags++) {
                for (double t : List.of(0.0, 7.5, 29.25, 2000000.0)) {
                    var points = sample(orb, t, flags);
                    assertEquals(0, points.size() % 4);
                    assertTrue(points.size() > 0 && points.size() <= 1100);
                    for (var v : points) {
                        assertTrue(v.x*v.x + v.y*v.y + v.z*v.z < .36);
                        assertTrue(v.alpha > 0 && v.alpha <= 255);
                    }
                }
            }
        }
    }

    @Test void orbShellCoversBothHemispheresAndPoles() {
        var points = sample(true, 0, 0).subList(0, 288);
        for (int axis = 0; axis < 3; axis++) {
            final int i = axis;
            assertTrue(points.stream().anyMatch(v -> (i == 0 ? v.x : i == 1 ? v.y : v.z) > .18));
            assertTrue(points.stream().anyMatch(v -> (i == 0 ? v.x : i == 1 ? v.y : v.z) < -.18));
        }
        for (var v : points) assertEquals(.19 * .19, v.x*v.x + v.y*v.y + v.z*v.z, 1e-9);
    }

    @Test void animatedLinkGeometryNeverOvershootsEitherEnd() {
        for (double length : List.of(.012, 1.5, 300.0)) {
            List<Sample> points = new ArrayList<>();
            VoidMesh.thread((x, y, z, rgb, a) -> points.add(new Sample(x, y, z, rgb, a)), length, 41.95);
            assertEquals(40, points.size());
            assertTrue(points.stream().allMatch(v -> v.z >= 0 && v.z <= length));
            assertTrue(points.stream().anyMatch(v -> v.z == 0));
            assertTrue(points.stream().anyMatch(v -> v.z == length));
        }
    }

    @Test void independentCuesAndFlightHaveDistinctSilhouettes() {
        assertEquals(0, ManifestationAppearance.flags(false, false, false, false));
        assertEquals(7, ManifestationAppearance.flags(true, true, true, false));
        var held = sample(true, 5, ManifestationAppearance.flags(true, false, false, false));
        var timer = sample(true, 5, ManifestationAppearance.flags(false, true, false, false));
        var sustained = sample(true, 5, ManifestationAppearance.flags(false, false, true, false));
        assertNotEquals(held, timer);
        assertNotEquals(timer, sustained);
        assertNotEquals(held, sustained);
        assertNotEquals(sample(false, 0, 0), sample(true, 0, 0));
        assertNotEquals(sample(false, 0, 0), sample(false, 2.5, 0));
    }
}
