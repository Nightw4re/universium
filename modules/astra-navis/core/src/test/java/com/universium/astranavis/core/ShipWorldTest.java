package com.universium.astranavis.core;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rules themselves are tested in Rust; this checks that Java reaches them. */
class ShipWorldTest {
    private static final int SOUTH = 3;
    private static ShipWorld.Library library;

    @BeforeAll
    static void load() {
        // The same way the game does it: from the resources, which the build fills.
        library = ShipWorld.Library.load();
    }

    private static ShipWorld space() {
        ShipWorld world = new ShipWorld(library, 0, 0);
        world.addShip(7, 0, 0, 0);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                world.setBlock(7, x, 0, z, 1);
            }
        }
        world.fit(7, 1, new ModuleKind.Power(1000, 1000), 0, 0, 0, 1);
        world.fit(7, 2, new ModuleKind.Helm(500, 500, 1), 0, 0, 1, SOUTH);
        world.rebuild(7);
        return world;
    }

    @Test
    void theRulesOfPilotAndShieldCross() {
        ShipWorld.Pose pose = new ShipWorld.Pose(0, 101, 0, 0, 0, 0, 1, 0, 0, 8, 0, 0, 0);
        ShipWorld.Bounds box = new ShipWorld.Bounds(-2, 100, -2, 2, 103, 2);
        double[] pilot = library.holding(pose, 0);
        ShipWorld.Input orders = library.steer(pilot, pose, box, 0, 5, (x, y, z) -> y < 50 || z > 4);
        assertEquals(-1, orders.forward(), 1e-9);
        assertEquals(1, orders.vertical(), 1e-9);
        assertFalse(library.takenOver(pilot, ShipWorld.Input.NONE));
        assertTrue(library.takenOver(pilot, new ShipWorld.Input(1, 0, 0, 0, false, false)));
        assertTrue(library.crossed(new double[]{6, 0, 0}, new double[]{3, 0, 0}, new double[3], 5, true, false));
    }

    @Test
    void theRulesOfDamageCross() {
        try (ShipWorld world = space()) {
            assertEquals(List.of(new ShipWorld.Cell(1, 0, 0)), world.blast(7, 2.5, 0.5, 0.5, 1.2, false));
            assertEquals(3, world.crash(7, 18, 1, 0, 0).size());
            assertTrue(world.strike(7));
            // Powered, but with no engine: nothing holds it up or drives it.
            assertEquals(8 | 64, world.warnings(7, false, false) & (1 | 8 | 64));
        }
    }

    @Test
    void thrustMovesTheShip() {
        try (ShipWorld world = space()) {
            world.fit(7, 3, new ModuleKind.Engine(90, 100, 10, 500, 10), 0, 0, -1, SOUTH);
            world.setInput(7, new ShipWorld.Input(1, 0, 0, 0, false, false));
            for (int tick = 0; tick < 20; tick++) {
                world.tick();
            }
            assertEquals(10, world.state(7).pose().vz(), 0.2);
            assertEquals(9, world.state(7).mass(), 1e-9);
        }
    }

    @Test
    void eventsShieldAndRefusalsCross() {
        try (ShipWorld world = space()) {
            world.fit(7, 3, new ModuleKind.Weapon(1, 10, 9), 0, 0, -1, SOUTH);
            world.fit(7, 4, new ModuleKind.Shield(50, 10, 5), 1, 0, 0, 1);
            world.setInput(7, new ShipWorld.Input(0, 0, 0, 0, true, false));
            List<ShipWorld.Event> events = world.tick();
            assertEquals(1, events.size());
            assertEquals(7, events.getFirst().ship());
            assertEquals(ShipWorld.EventType.FIRE, events.getFirst().type());
            assertEquals(1, events.getFirst().dz(), 1e-9);
            assertEquals(29.5, world.damage(7, 30), 1e-9);
            assertThrows(IllegalArgumentException.class,
                    () -> world.fit(7, 5, new ModuleKind.Engine(-1, 1, 1, 1, 1), 0, 0, 0, SOUTH));
            assertThrows(IllegalArgumentException.class, () -> world.state(8));
        }
    }

    @Test
    void aShipMovesToAPlanetAndFalls() {
        try (ShipWorld space = space(); ShipWorld planet = new ShipWorld(library, 9.81, 0)) {
            assertTrue(space.transfer(7, planet, ShipWorld.Pose.at(0, 100, 0)));
            planet.tick();
            assertTrue(planet.state(7).pose().vy() < -0.4);
            assertThrows(IllegalArgumentException.class, () -> space.state(7));
        }
    }

    @Test
    void savingBoundsAndAirCross() {
        try (ShipWorld world = space(); ShipWorld other = space()) {
            world.fit(7, 3, new ModuleKind.Oxygen(100, 20), 1, 0, 0, 1);
            world.tick();
            assertTrue(world.powered(7, 3));
            assertEquals(3, world.bounds(7).orElseThrow().maxX() - world.bounds(7).orElseThrow().minX(), 1e-9);
            byte[] saved = world.save(7);
            assertFalse(other.load(7, saved), "the number is taken");
            other.removeShip(7);
            assertTrue(other.load(7, saved));
            assertArrayEquals(saved, other.save(7));
            assertFalse(other.load(8, new byte[]{1, 2, 3}));
        }
    }

    @Test
    void fillingAsksJava() {
        var line = library.connected(0, 0, 0, 10, (x, y, z) -> y == 0 && z == 0 && x >= 0 && x < 4);
        assertEquals(4, line.size());
        assertTrue(library.connected(0, 0, 0, 3, (x, y, z) -> y == 0 && z == 0 && x >= 0 && x < 4).isEmpty());
        assertThrows(IllegalStateException.class, () -> library.connected(0, 0, 0, 10, (x, y, z) -> {
            throw new IllegalStateException("from the game");
        }));
    }

    @Test
    void modulesComeFromData() {
        assertEquals(new ModuleKind.Engine(90, 1, 10, 500, 5),
                ModuleKind.of("engine", Map.of("thrust", 90.0, "ramp", 1.0, "power", 10.0, "hover", 500.0,
                "hover_power", 5.0)));
        assertThrows(IllegalArgumentException.class, () -> ModuleKind.of("engine", Map.of("thrust", 90.0)));
        assertThrows(IllegalArgumentException.class,
                () -> ModuleKind.of("stabiliser", Map.of("force", 1.0, "power", 1.0, "colour", 1.0)));
        assertThrows(IllegalArgumentException.class, () -> ModuleKind.of("teapot", Map.of()));
    }
}
