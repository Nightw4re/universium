package com.universium.astranavis.core;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rules themselves are tested in Rust; this checks that Java reaches them. Run with -PwithNative. */
class ShipWorldTest {
    private static final int SOUTH = 3;
    private static ShipWorld.Library library;

    @BeforeAll
    static void load() {
        String file = System.getProperty("astranavis.native");
        Assumptions.assumeTrue(file != null, "the native library is only built with -PwithNative");
        library = new ShipWorld.Library(Path.of(file));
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
    void thrustMovesTheShip() {
        try (ShipWorld world = space()) {
            world.fit(7, 3, new ModuleKind.Engine(90, 100, 10), 0, 0, -1, SOUTH);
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
                    () -> world.fit(7, 5, new ModuleKind.Engine(-1, 1, 1), 0, 0, 0, SOUTH));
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
}
