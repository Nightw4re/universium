package com.universium.astraporta.core.geometry;

import java.util.BitSet;
import java.util.List;

/**
 * A closed gate: its plane, the opening as a bit mask over its bounding box, and the construction blocks that close it.
 * Corner blocks that do not close anything are not part of it.
 */
public record GateShape(Plane plane, int w, int uMin, int vMin, int width, int height, BitSet open,
                        Pos core, List<Pos> blocks, List<Pos> nodes, List<Pos> interfaces) {
    public boolean isOpen(int u, int v) {
        int du = u - uMin;
        int dv = v - vMin;
        return du >= 0 && du < width && dv >= 0 && dv < height && open.get(dv * width + du);
    }

    public int area() {
        return open.cardinality();
    }

    /** Every position of the opening. */
    public List<Pos> opening() {
        return open.stream().mapToObj(i -> plane.at(uMin + i % width, vMin + i / width, w)).toList();
    }

    public boolean opens(Pos pos) {
        return plane.w(pos) == w && isOpen(plane.u(pos), plane.v(pos));
    }

    public Vec center() {
        return plane.vec(uMin + width / 2.0, vMin + height / 2.0, w + 0.5);
    }
}
