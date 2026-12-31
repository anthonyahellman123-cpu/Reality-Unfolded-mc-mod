package com.anthonyahellman.realityunfolded.client;

import static com.anthonyahellman.realityunfolded.entity.ManifestationAppearance.*;
import static java.lang.Math.*;

/** Original, texture-free geometry in blocks. All paths emit complete POSITION_COLOR quads. */
public final class VoidMesh {
    private static final int SILVER = 0xdbeaff;
    private static final int IRIS = 0x9584ff;
    private static final int INDIGO = 0x5128d7;
    private static final int PALE = 0x89daff;
    private static final double TAU = 2 * PI;

    @FunctionalInterface
    public interface Vertex {
        void put(double x, double y, double z, int rgb, int alpha);
    }

    private VoidMesh() {}

    /** Two crossed ribbons connect interpolated endpoints. Four bright knots run down the cord. */
    public static void thread(Vertex out, double length, double ticks) {
        if (length < .001 || !Double.isFinite(length)) return;
        for (int plane = 0; plane < 2; plane++) {
            double x = plane == 0 ? .012 : 0, y = plane == 1 ? .012 : 0;
            out.put(-x, -y, 0, IRIS, 174);
            out.put(x, y, 0, IRIS, 174);
            out.put(x, y, length, IRIS, 174);
            out.put(-x, -y, length, IRIS, 174);
            double half = min(.11, length * .06);
            for (int i = 0; i < 4; i++) {
                double z = ((i * .25 + ticks / 42) % 1) * length;
                out.put(0, 0, max(0, z - half), IRIS, 170);
                out.put(x * 2.5, y * 2.5, z, SILVER, 246);
                out.put(0, 0, min(length, z + half), PALE, 170);
                out.put(-x * 2.5, -y * 2.5, z, SILVER, 246);
            }
        }
    }

    /** Tapered double pyramid and four swept fins, pointing along local +Z. */
    public static void bolt(Vertex out, double ticks) {
        double spin = ticks * 0.19;
        for (int i = 0; i < 4; i++) {
            double a = spin + i * PI / 2;
            double x = cos(a), y = sin(a);
            out.put(0, 0, .27, SILVER, 250);
            out.put(.075*x, .075*y, 0, IRIS, 210);
            out.put(0, 0, -.38, INDIGO, 60);
            out.put(-.075*y, .075*x, 0, IRIS, 200);
            out.put(.043*x, .043*y, .105, SILVER, 240);
            out.put(.15*x, .15*y, -.12, PALE, 210);
            out.put(.16*x - .07*y, .16*y + .07*x, -.35, INDIGO, 35);
            out.put(.068*x - .04*y, .068*y + .04*x, -.14, INDIGO, 190);
        }
    }

    /** Split, hollow tear with four orbiting channels. Angled orbits extend in depth. */
    public static void orb(Vertex out, double ticks) {
        double beat = 1 + .045 * sin(ticks * .16);
        // Closed latitude/longitude shell, including both poles and both depth hemispheres.
        for (int lat = 0; lat < 6; lat++) {
            double a = PI * lat / 6, b = PI * (lat + 1) / 6;
            for (int lon = 0; lon < 12; lon++) {
                double u = TAU * lon / 12, v = TAU * (lon + 1) / 12;
                spherePoint(out, a, u, beat);
                spherePoint(out, a, v, beat);
                spherePoint(out, b, v, beat);
                spherePoint(out, b, u, beat);
            }
        }
        for (int i = 0; i < 4; i++) {
            double start = ticks * .053 + i * TAU / 4;
            arc(out, .263 * beat, .018, start, 1.14, 0, 7, IRIS, 208);
            arc(out, .294 * beat, .009, start + .72, .41, 0, 3, SILVER, 244);
            diamond(out, .265 * beat * cos(start), .265 * beat * sin(start), .021, .021, SILVER);
        }
        for (int i = 0; i < 2; i++) {
            arc(out, .326, .012, i * PI - ticks * .09, 2.37, 1.08 + .19 * sin(ticks * .07),
                12, PALE, 154);
        }
    }

    private static void spherePoint(Vertex out, double latitude, double longitude, double beat) {
        double radius = .19 * beat;
        double z = sin(latitude) * sin(longitude);
        out.put(radius * sin(latitude) * cos(longitude), radius * cos(latitude),
            radius * z, z > .45 ? IRIS : INDIGO, 145);
    }

    /** Facing the viewer, independent of travel direction. The moving mark is activity, not a countdown. */
    public static void accents(Vertex out, boolean orb, double ticks, int flags) {
        double r = orb ? .36 : .19;
        if (!orb) {
            diamond(out, 0, 0, .047, .115, IRIS);
            diamond(out, 0, 0, .10, .032, SILVER);
        }
        if ((flags & DETOUR) != 0 && !orb) {
            double turn = .043 * sin(.32 * ticks);
            for (int sign = -1; sign <= 1; sign += 2) {
                diamond(out, sign * .24, turn, .041, .013, PALE);
                diamond(out, sign * .20, turn + .034, .017, .017, IRIS);
            }
        }
        if ((flags & CONVERGING) != 0) {
            double radius = r + .088 - .18 * ((ticks % 10) / 10.0);
            for (int i = 0; i < 4; i++) {
                double a = PI * (.25 + i * .5);
                diamond(out, radius * cos(a), radius * sin(a), .019, .036, SILVER);
                diamond(out, (radius + .042) * cos(a), (radius + .042) * sin(a), .012, .017, IRIS);
            }
        }
        if ((flags & RETRACING) != 0) {
            // Two opposed trails rotate backward inside the status rings.
            for (int i = 0; i < 2; i++) {
                double a = i * PI - ticks * .16;
                for (int j = 0; j < 3; j++) {
                    double angle = a + j * .18;
                    double size = .028 - .006 * j;
                    diamond(out, (r - .033) * cos(angle), (r - .033) * sin(angle), size, size,
                        j == 0 ? PALE : IRIS);
                }
            }
        }
        if ((flags & SUSTAINED) != 0) {
            double ring = r + .025 * sin(ticks * .21);
            arc(out, ring, .012, ticks * .04, TAU, 0, 32, PALE, 142);
            for (int i = 0; i < 2; i++) {
                double a = ticks * .04 + i * PI;
                diamond(out, ring * cos(a), ring * sin(a), .015, .031, PALE);
            }
            r += .067;
        }
        if ((flags & TIMED) != 0) {
            double a = ticks * TAU / 20;
            for (int i = 0; i < 12; i++) {
                arc(out, r, i % 3 == 0 ? .034 : .016, i * TAU / 12, .095, 0, 1, IRIS, 225);
            }
            arc(out, r, .012, -a + PI / 2, 1.03, 0, 6, SILVER, 210);
            diamond(out, r * sin(a), r * cos(a), .028, .028, SILVER);
            r += .055;
        }
        if ((flags & HELD) != 0) {
            for (int i = 0; i < 4; i++) {
                arc(out, r, .027, i * TAU / 4 + .40, .77, 0, 2, SILVER, 240);
            }
            for (int side = -1; side <= 1; side += 2) {
                double x = side * .024;
                out.put(x - .009, -.06, .02, SILVER, 235);
                out.put(x + .009, -.06, .02, SILVER, 235);
                out.put(x + .009, .06, .02, SILVER, 235);
                out.put(x - .009, .06, .02, SILVER, 235);
            }
        }
    }

    private static void diamond(Vertex out, double x, double y, double w, double h, int rgb) {
        out.put(x, y + h, .01, rgb, 245);
        out.put(x + w, y, .01, rgb, 195);
        out.put(x, y - h, .01, rgb, 245);
        out.put(x - w, y, .01, rgb, 195);
    }

    private static void arc(Vertex out, double radius, double width, double start, double sweep,
                            double tilt, int segments, int rgb, int alpha) {
        double c = cos(tilt), s = sin(tilt);
        double x = cos(start), y = sin(start);
        double inner = radius - width * .5, outer = radius + width * .5;
        for (int i = 1; i <= segments; i++) {
            double angle = start + sweep * i / segments;
            double u = cos(angle), v = sin(angle);
            out.put(x * inner, y * inner * c, y * inner * s, rgb, alpha);
            out.put(x * outer, y * outer * c, y * outer * s, rgb, alpha);
            out.put(u * outer, v * outer * c, v * outer * s, rgb, alpha);
            out.put(u * inner, v * inner * c, v * inner * s, rgb, alpha);
            x = u;
            y = v;
        }
    }
}
