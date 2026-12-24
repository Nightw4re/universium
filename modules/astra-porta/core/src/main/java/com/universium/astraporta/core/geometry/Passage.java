package com.universium.astraporta.core.geometry;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.function.Predicate;

/**
 * Going through a gate: detecting the crossing, carrying position and direction to the other gate, and finding room
 * there. Positions of entities are their feet, as in the game.
 */
public final class Passage {
    private static final double EPSILON = 1.0E-4;
    private static final int MOST_CHECKS = 4096;

    /** Right, up and forward of a traveller going through a plane; forward is the normal times the sign. */
    public record Basis(Vec right, Vec up, Vec forward) {
        public static Basis of(Plane plane, int sign) {
            Vec forward = plane.vec(0, 0, sign);
            Vec up = plane.vertical() ? new Vec(0, 1, 0) : new Vec(0, 0, sign > 0 ? 1 : -1);
            return new Basis(forward.cross(up), up, forward);
        }

        /** A direction of this traveller, as seen after they came out in the other basis. */
        public Vec carry(Vec direction, Basis to) {
            return to.right.scale(direction.dot(right)).add(to.up.scale(direction.dot(up)))
                    .add(to.forward.scale(direction.dot(forward)));
        }
    }

    /** Sign is the direction of travel along the normal, point where the path met the plane. */
    public record Crossing(int sign, Vec point) {
    }

    /** Where an entity is in an opening: 0 to 1 from the left and from the bottom, as the traveller sees them. */
    public record Relative(double across, double up) {
    }

    private Passage() {
    }

    /** Whether the path of a point from one tick to the next went through the opening. */
    public static Optional<Crossing> crossing(GateShape gate, Vec from, Vec to) {
        double middle = gate.w() + 0.5;
        double before = gate.plane().w(from) - middle;
        double after = gate.plane().w(to) - middle;
        int sign = before < 0 && after >= 0 ? 1 : before > 0 && after <= 0 ? -1 : 0;
        if (sign == 0) {
            return Optional.empty();
        }
        double part = before / (before - after);
        Vec point = from.add(to.add(from.scale(-1)).scale(part));
        return gate.isOpen((int) Math.floor(gate.plane().u(point)), (int) Math.floor(gate.plane().v(point)))
                ? Optional.of(new Crossing(sign, point)) : Optional.empty();
    }

    /** The height counts from the feet in a vertical gate and from the middle of the body in a horizontal one. */
    public static Relative relative(GateShape gate, Basis basis, Vec feet, double height) {
        Vec at = gate.plane().vertical() ? feet : feet.add(new Vec(0, height / 2, 0));
        return new Relative(fraction(gate.plane().u(at), gate.uMin(), gate.width(), gate.plane().u(basis.right())),
                fraction(gate.plane().v(at), gate.vMin(), gate.height(), gate.plane().v(basis.up())));
    }

    private static double fraction(double value, int min, int size, double direction) {
        double fraction = Math.clamp((value - min) / size, 0, 1);
        return direction > 0 ? fraction : 1 - fraction;
    }

    /**
     * The feet position nearest to the relative one at which an entity of that width and height is wholly within the
     * opening and {@code free} accepts it, on the side of the gate given by the sign. Empty when there is none.
     */
    public static Optional<Vec> exit(GateShape gate, int sign, Relative relative, double width, double height,
                                     Predicate<Vec> free) {
        Basis basis = Basis.of(gate.plane(), sign);
        Plane plane = gate.plane();
        double half = width / 2;
        // The extent of the body over the plane, below and above the reference position.
        double vBelow = plane.vertical() ? 0 : half;
        double vAbove = plane.vertical() ? height : half;
        double idealU = gate.uMin()
                + gate.width() * (plane.u(basis.right()) > 0 ? relative.across() : 1 - relative.across());
        double idealV = gate.vMin()
                + gate.height() * (plane.v(basis.up()) > 0 ? relative.up() : 1 - relative.up());
        List<Double> us = candidates(idealU, gate.uMin(), gate.width(), half, half);
        List<Double> vs = candidates(idealV, gate.vMin(), gate.height(), vBelow, vAbove);

        record Pair(int u, int v, double distance) {
        }
        PriorityQueue<Pair> queue = new PriorityQueue<>((a, b) -> Double.compare(a.distance(), b.distance()));
        for (int i = 0; i < us.size(); i++) {
            queue.add(new Pair(i, 0, distance(us.get(i), idealU) + distance(vs.getFirst(), idealV)));
        }
        int checks = 0;
        while (!queue.isEmpty() && checks < MOST_CHECKS) {
            Pair pair = queue.poll();
            double u = us.get(pair.u());
            double v = vs.get(pair.v());
            if (pair.v() + 1 < vs.size()) {
                queue.add(new Pair(pair.u(), pair.v() + 1,
                        distance(u, idealU) + distance(vs.get(pair.v() + 1), idealV)));
            }
            if (!covers(gate, u - half, u + half, v - vBelow, v + vAbove)) {
                continue;
            }
            checks++;
            Vec feet;
            if (plane.vertical()) {
                double w = sign > 0 ? gate.w() + 1 + half + EPSILON : gate.w() - half - EPSILON;
                feet = plane.vec(u, v, w);
            } else {
                double y = sign > 0 ? gate.w() + 1 + EPSILON : gate.w() - height - EPSILON;
                feet = plane.vec(u, v, y);
            }
            if (free.test(feet)) {
                return Optional.of(feet);
            }
        }
        return Optional.empty();
    }

    private static List<Double> candidates(double ideal, int min, int size, double below, double above) {
        List<Double> out = new ArrayList<>();
        out.add(ideal);
        for (int k = min; k < min + size; k++) {
            out.add(k + below + EPSILON);
            out.add(k + 1 - above - EPSILON);
            out.add(k + 0.5 + (below - above) / 2);
        }
        out.sort((a, b) -> Double.compare(distance(a, ideal), distance(b, ideal)));
        return out;
    }

    private static double distance(double a, double b) {
        return (a - b) * (a - b);
    }

    private static boolean covers(GateShape gate, double uFrom, double uTo, double vFrom, double vTo) {
        for (int u = (int) Math.floor(uFrom + EPSILON / 2); u <= (int) Math.floor(uTo - EPSILON / 2); u++) {
            for (int v = (int) Math.floor(vFrom + EPSILON / 2); v <= (int) Math.floor(vTo - EPSILON / 2); v++) {
                if (!gate.isOpen(u, v)) {
                    return false;
                }
            }
        }
        return true;
    }
}
