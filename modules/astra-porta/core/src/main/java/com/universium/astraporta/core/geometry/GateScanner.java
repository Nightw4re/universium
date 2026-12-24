package com.universium.astraporta.core.geometry;

import com.universium.astraporta.core.geometry.ScanResult.Status;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Finds the gate a Core belongs to. The opening is flood-filled by face only, so a frame may run diagonally; the
 * construction blocks that touch the opening by a face are the gate.
 */
public final class GateScanner {
    public static final int NODES = 8;
    private static final int[][] FACES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /** Span is the widest bounding box, area the most cells of an opening, blocks the most construction blocks. */
    public record Limits(int span, int area, int blocks) {
    }

    private GateScanner() {
    }

    public static ScanResult scan(Function<Pos, Cell> world, Pos core, Limits limits) {
        if (world.apply(core) != Cell.CORE) {
            return ScanResult.failed(world.apply(core) == Cell.UNLOADED ? Status.UNAVAILABLE : Status.NO_CORE);
        }
        List<ScanResult> found = new ArrayList<>();
        for (Plane plane : Plane.values()) {
            Set<Long> seen = new HashSet<>();
            for (int[] face : FACES) {
                int u = plane.u(core) + face[0];
                int v = plane.v(core) + face[1];
                int w = plane.w(core);
                Cell cell = world.apply(plane.at(u, v, w));
                if (!cell.construction() && !seen.contains(key(u, v))) {
                    found.add(region(world, plane, u, v, w, core, limits, seen));
                }
            }
        }
        List<ScanResult> gates = found.stream().filter(ScanResult::ok).toList();
        if (gates.size() > 1) {
            return ScanResult.failed(Status.AMBIGUOUS);
        }
        if (gates.size() == 1) {
            return gates.getFirst();
        }
        return found.stream().min((a, b) -> a.status().compareTo(b.status()))
                .orElseGet(() -> ScanResult.failed(Status.NOT_CLOSED));
    }

    private static ScanResult region(Function<Pos, Cell> world, Plane plane, int startU, int startV, int w, Pos core,
                                     Limits limits, Set<Long> seen) {
        Set<Long> region = new HashSet<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        List<Pos> foreign = new ArrayList<>();
        queue.add(new int[]{startU, startV});
        seen.add(key(startU, startV));
        region.add(key(startU, startV));
        int uMin = startU;
        int uMax = startU;
        int vMin = startV;
        int vMax = startV;
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            Cell here = world.apply(plane.at(at[0], at[1], w));
            if (here == Cell.UNLOADED) {
                return ScanResult.failed(Status.UNAVAILABLE);
            }
            if (here == Cell.FOREIGN) {
                foreign.add(plane.at(at[0], at[1], w));
            }
            uMin = Math.min(uMin, at[0]);
            uMax = Math.max(uMax, at[0]);
            vMin = Math.min(vMin, at[1]);
            vMax = Math.max(vMax, at[1]);
            if (uMax - uMin >= limits.span() || vMax - vMin >= limits.span()) {
                return ScanResult.failed(Status.NOT_CLOSED);
            }
            for (int[] face : FACES) {
                int u = at[0] + face[0];
                int v = at[1] + face[1];
                if (!region.contains(key(u, v)) && !world.apply(plane.at(u, v, w)).construction()) {
                    region.add(key(u, v));
                    seen.add(key(u, v));
                    queue.add(new int[]{u, v});
                }
            }
        }
        if (region.size() > limits.area()) {
            return ScanResult.failed(Status.TOO_LARGE);
        }

        Set<Long> outside = outside(region, uMin - 1, uMax + 1, vMin - 1, vMax + 1);
        List<Pos> blocks = new ArrayList<>();
        List<Pos> nodes = new ArrayList<>();
        List<Pos> interfaces = new ArrayList<>();
        List<Pos> obstacles = new ArrayList<>(foreign);
        Set<Long> counted = new HashSet<>();
        int cores = 0;
        boolean hasCore = false;
        for (long cell : region) {
            for (int[] face : FACES) {
                int u = (int) (cell >> 32) + face[0];
                int v = (int) cell + face[1];
                if (region.contains(key(u, v)) || !counted.add(key(u, v))) {
                    continue;
                }
                Pos pos = plane.at(u, v, w);
                // An island inside the opening is in the way, it does not close the gate.
                if (!outside.contains(key(u, v))) {
                    obstacles.add(pos);
                    continue;
                }
                blocks.add(pos);
                switch (world.apply(pos)) {
                    case NODE -> nodes.add(pos);
                    case INTERFACE -> interfaces.add(pos);
                    case CORE -> {
                        cores++;
                        hasCore |= pos.equals(core);
                    }
                    default -> {
                    }
                }
            }
        }
        if (!hasCore) {
            return ScanResult.failed(Status.NOT_CLOSED);
        }
        int width = uMax - uMin + 1;
        int height = vMax - vMin + 1;
        BitSet open = new BitSet(width * height);
        for (long cell : region) {
            open.set(((int) cell - vMin) * width + (int) (cell >> 32) - uMin);
        }
        GateShape shape = new GateShape(plane, w, uMin, vMin, width, height, open, core, List.copyOf(blocks),
                List.copyOf(nodes), List.copyOf(interfaces));
        Status status = blocks.size() > limits.blocks() ? Status.TOO_MANY_BLOCKS
                : cores > 1 ? Status.EXTRA_CORE
                : nodes.size() != NODES ? Status.WRONG_NODE_COUNT
                : !obstacles.isEmpty() ? Status.OBSTRUCTED : Status.OK;
        return new ScanResult(status, shape, List.copyOf(obstacles));
    }

    /** The cells of the padded bounding box reachable from its edge without crossing the opening, corners included. */
    private static Set<Long> outside(Set<Long> region, int uMin, int uMax, int vMin, int vMax) {
        Set<Long> outside = new HashSet<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        outside.add(key(uMin, vMin));
        queue.add(new int[]{uMin, vMin});
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            for (int du = -1; du <= 1; du++) {
                for (int dv = -1; dv <= 1; dv++) {
                    int u = at[0] + du;
                    int v = at[1] + dv;
                    if (u >= uMin && u <= uMax && v >= vMin && v <= vMax && !region.contains(key(u, v))
                            && outside.add(key(u, v))) {
                        queue.add(new int[]{u, v});
                    }
                }
            }
        }
        return outside;
    }

    private static long key(int u, int v) {
        return (long) u << 32 | v & 0xffffffffL;
    }
}
