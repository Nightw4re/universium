package com.universium.astraporta.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.universium.astraporta.core.geometry.Cell;
import com.universium.astraporta.core.geometry.GateScanner;
import com.universium.astraporta.core.geometry.GateShape;
import com.universium.astraporta.core.geometry.Passage;
import com.universium.astraporta.core.geometry.Plane;
import com.universium.astraporta.core.geometry.Pos;
import com.universium.astraporta.core.geometry.ScanResult;
import com.universium.astraporta.core.geometry.ScanResult.Status;
import com.universium.astraporta.core.geometry.Vec;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GeometryTest {
    private static final GateScanner.Limits LIMITS = new GateScanner.Limits(64, 2048, 512);

    /**
     * A gate drawn from the top row down: C Core, N Node, F frame, I Interface, X foreign block, anything else air.
     * The lower left character is at u 0, v 0, w 0 of the plane.
     */
    private static Map<Pos, Cell> draw(Plane plane, String... rows) {
        Map<Pos, Cell> world = new HashMap<>();
        for (int r = 0; r < rows.length; r++) {
            for (int u = 0; u < rows[r].length(); u++) {
                Cell cell = switch (rows[r].charAt(u)) {
                    case 'C' -> Cell.CORE;
                    case 'N' -> Cell.NODE;
                    case 'F' -> Cell.FRAME;
                    case 'I' -> Cell.INTERFACE;
                    case 'X' -> Cell.FOREIGN;
                    default -> Cell.EMPTY;
                };
                world.put(plane.at(u, rows.length - 1 - r, 0), cell);
            }
        }
        return world;
    }

    private static ScanResult scan(Map<Pos, Cell> world) {
        Pos core = world.entrySet().stream().filter(e -> e.getValue() == Cell.CORE).map(Map.Entry::getKey).findFirst()
                .orElseThrow();
        return GateScanner.scan(pos -> world.getOrDefault(pos, Cell.EMPTY), core, LIMITS);
    }

    private static final String[] RECTANGLE = {
            ".NNN.",
            "N...N",
            "N...N",
            "N...F",
            ".FCF."};

    @Test
    void aRectangleIsAGateInEveryPlaneWithoutCorners() {
        for (Plane plane : Plane.values()) {
            ScanResult result = scan(draw(plane, RECTANGLE));
            assertEquals(Status.OK, result.status(), plane.name());
            assertEquals(plane, result.shape().plane());
            assertEquals(9, result.shape().area());
            assertEquals(12, result.shape().blocks().size());
        }
    }

    @Test
    void aGateOfFiveBySevenHoldsOneCoreEightNodesAndSevenMore() {
        ScanResult result = scan(draw(Plane.XY,
                ".NNN.",
                "N...N",
                "N...N",
                "N...F",
                "F...F",
                "F...I",
                ".FCF."));
        assertEquals(Status.OK, result.status());
        assertEquals(15, result.shape().area());
        assertEquals(16, result.shape().blocks().size());
    }

    @Test
    void cornerBlocksDoNotCount() {
        Map<Pos, Cell> world = draw(Plane.XY,
                "NNNNC",
                "N...N",
                "N...N",
                "N...F",
                "CFCFN");
        // The Core at the bottom middle is the gate; the other blocks stand in corners.
        ScanResult result = GateScanner.scan(pos -> world.getOrDefault(pos, Cell.EMPTY), new Pos(2, 0, 0), LIMITS);
        assertEquals(Status.OK, result.status());
        assertEquals(12, result.shape().blocks().size());
    }

    @Test
    void aDiagonalFrameAndIrregularShapesClose() {
        ScanResult diamond = scan(draw(Plane.XY,
                "...N...",
                "..N.N..",
                ".N...N.",
                "N.....N",
                ".N...N.",
                "..N.F..",
                "...C..."));
        assertEquals(Status.WRONG_NODE_COUNT, diamond.status());
        ScanResult fixed = scan(draw(Plane.XY,
                "...N...",
                "..N.N..",
                ".N...N.",
                "F.....F",
                ".N...N.",
                "..N.F..",
                "...C..."));
        assertEquals(Status.OK, fixed.status());
        assertEquals(13, fixed.shape().area());
    }

    @Test
    void failuresAreToldApart() {
        assertEquals(Status.NOT_CLOSED, scan(draw(Plane.XY, ".NNN.", "N....", "N...N", "N...F", ".FCF.")).status());
        assertEquals(Status.EXTRA_CORE, scan(draw(Plane.XY, ".NNN.", "N...N", "N...N", "N...C", ".FCF.")).status());
        assertEquals(Status.WRONG_NODE_COUNT,
                scan(draw(Plane.XY, ".NNN.", "N...N", "N...N", "N...N", ".FCF.")).status());
        ScanResult blocked = scan(draw(Plane.XY, ".NNN.", "N...N", "N.X.N", "N...F", ".FCF."));
        assertEquals(Status.OBSTRUCTED, blocked.status());
        assertEquals(1, blocked.obstacles().size());
        // A construction block floating in the opening is in the way too.
        ScanResult island = scan(draw(Plane.XY, ".NNN.", "N...N", "N.F.N", "N...F", ".FCF."));
        assertEquals(Status.OBSTRUCTED, island.status());
    }

    @Test
    void limitsAndUnloadedChunks() {
        Map<Pos, Cell> world = draw(Plane.XY, RECTANGLE);
        Pos core = new Pos(2, 0, 0);
        assertEquals(Status.TOO_LARGE, GateScanner.scan(p -> world.getOrDefault(p, Cell.EMPTY), core,
                new GateScanner.Limits(64, 8, 512)).status());
        assertEquals(Status.TOO_MANY_BLOCKS, GateScanner.scan(p -> world.getOrDefault(p, Cell.EMPTY), core,
                new GateScanner.Limits(64, 100, 11)).status());
        world.put(new Pos(2, 2, 0), Cell.UNLOADED);
        assertEquals(Status.UNAVAILABLE, scan(world).status());
    }

    private static GateShape shape(Plane plane) {
        return scan(draw(plane, RECTANGLE)).shape();
    }

    @Test
    void crossingFollowsThePathNotTheOverlap() {
        GateShape gate = shape(Plane.XY);
        // A fast arrow jumps over the plane.
        assertEquals(1, Passage.crossing(gate, new Vec(2.5, 2, -5), new Vec(2.5, 2, 5)).orElseThrow().sign());
        assertEquals(-1, Passage.crossing(gate, new Vec(2.5, 2, 5), new Vec(2.5, 2, -5)).orElseThrow().sign());
        assertTrue(Passage.crossing(gate, new Vec(9, 2, -1), new Vec(9, 2, 2)).isEmpty());
        assertTrue(Passage.crossing(gate, new Vec(2.5, 2, -3), new Vec(2.5, 2, -1)).isEmpty());
    }

    @Test
    void theExitKeepsTheRelativePlaceInASmallerGate() {
        GateShape big = scan(draw(Plane.XY, ".NNNNNNN.", "N.......F", "N.......F", "N.......F", "N.......F",
                "N.......F", "N.......F", "N.......F", "N.......F", ".FFFCFFF.")).shape();
        GateShape small = shape(Plane.XY);
        Passage.Basis basis = Passage.Basis.of(Plane.XY, 1);
        Passage.Relative ground = Passage.relative(big, basis, new Vec(4.5, 1, 0.4), 1.8);
        Vec out = Passage.exit(small, 1, ground, 0.6, 1.8, p -> true).orElseThrow();
        assertEquals(2.5, out.x(), 0.01);
        assertEquals(1, out.y(), 0.01);
        assertTrue(out.z() > 1);
        Vec high = Passage.exit(small, 1, new Passage.Relative(0.5, 1.0), 0.6, 1.8, p -> true).orElseThrow();
        assertEquals(4 - 1.8, high.y(), 0.01);
    }

    @Test
    void anEntityThatDoesNotFitIsRefused() {
        assertTrue(Passage.exit(shape(Plane.XY), 1, new Passage.Relative(0.5, 0), 4, 4, p -> true).isEmpty());
        assertTrue(Passage.exit(shape(Plane.XY), 1, new Passage.Relative(0.5, 0), 0.6, 1.8, p -> false).isEmpty());
    }

    @Test
    void directionTurnsWithTheGates() {
        Passage.Basis south = Passage.Basis.of(Plane.XY, 1);
        Passage.Basis east = Passage.Basis.of(Plane.YZ, 1);
        Passage.Basis down = Passage.Basis.of(Plane.XZ, -1);
        assertEquals(1, south.carry(new Vec(0, 0, 1), east).x(), 1e-9);
        assertEquals(1, down.carry(new Vec(0, -1, 0), south).z(), 1e-9);
        assertEquals(1, south.carry(new Vec(0, 0, 1), Passage.Basis.of(Plane.XZ, 1)).y(), 1e-9);
    }

    @Test
    void aHorizontalGateLetsPlayersOutAboveOrBelow() {
        GateShape floor = shape(Plane.XZ);
        Vec up = Passage.exit(floor, 1, new Passage.Relative(0.5, 0.5), 0.6, 1.8, p -> true).orElseThrow();
        Vec down = Passage.exit(floor, -1, new Passage.Relative(0.5, 0.5), 0.6, 1.8, p -> true).orElseThrow();
        assertTrue(up.y() >= 1);
        assertTrue(down.y() + 1.8 <= 0);
        assertEquals(2.5, up.x(), 0.01);
        assertEquals(2.5, up.z(), 0.01);
    }
}
