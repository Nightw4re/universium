package com.universium.astranavis.core;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The rules themselves are tested in Rust; this checks that Java reaches them. Run with -PwithNative. */
class ShipSimulationTest {
    private static final int SOUTH = 3;
    private static ShipSimulation.Library library;

    @BeforeAll
    static void load() {
        String file = System.getProperty("astranavis.native");
        Assumptions.assumeTrue(file != null, "the native library is only built with -PwithNative");
        library = new ShipSimulation.Library(Path.of(file));
    }

    private static ShipSimulation deck() {
        ShipSimulation ship = new ShipSimulation(library, 0, 0, 0, 0, 0);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                ship.setBlock(x, 0, z, 1);
            }
        }
        ship.fit(1, new ModuleKind.Power(1000, 1000), 0, 0, 0, 1);
        ship.fit(2, new ModuleKind.Helm(500, 500, 1), 0, 0, 1, SOUTH);
        ship.rebuild();
        return ship;
    }

    @Test
    void thrustMovesTheShip() {
        try (ShipSimulation ship = deck()) {
            ship.fit(3, new ModuleKind.Engine(90, 100, 10), 0, 0, -1, SOUTH);
            for (int tick = 0; tick < 20; tick++) {
                ship.tick(new ShipSimulation.Input(1, 0, 0, 0, false, false));
            }
            assertEquals(10, ship.state().vz(), 0.2);
            assertEquals(9, ship.state().mass(), 1e-9);
        }
    }

    @Test
    void eventsShieldAndRefusalsCross() {
        try (ShipSimulation ship = deck()) {
            ship.fit(3, new ModuleKind.Weapon(1, 10, 9), 0, 0, -1, SOUTH);
            ship.fit(4, new ModuleKind.Shield(50, 10, 5), 1, 0, 0, 1);
            List<ShipSimulation.Event> events = ship.tick(new ShipSimulation.Input(0, 0, 0, 0, true, false));
            assertEquals(1, events.size());
            assertEquals(ShipSimulation.EventType.FIRE, events.getFirst().type());
            assertEquals(1, events.getFirst().dz(), 1e-9);
            assertEquals(29.5, ship.damage(30), 1e-9);
            assertThrows(IllegalArgumentException.class,
                    () -> ship.fit(5, new ModuleKind.Engine(-1, 1, 1), 0, 0, 0, SOUTH));
        }
    }
}
