package com.universium.astrafabrica.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

class AimTest {
    /** The rest yaws with the way each faces. */
    private static final double[][] RESTS = {{0, 0, 1}, {90, -1, 0}, {180, 0, -1}, {-90, 1, 0}};

    @Test
    void whatFacedTheRestYawFacesWhereOneLooks() {
        for (double[] rest : RESTS) {
            for (float yaw : new float[] {0, 30, 90, 180, -135}) {
                for (float pitch : new float[] {0, -40, 40}) {
                    double p = Math.toRadians(pitch);
                    double y = Math.toRadians(yaw);
                    assertArrayEquals(new double[] {-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p)},
                            Aim.turn(rest[1], 0, rest[2], (float) rest[0], yaw, pitch), 1.0E-6);
                }
            }
        }
    }

    @Test
    void itTiltsOnlySoFar() {
        assertArrayEquals(Aim.turn(0, 0, 1, 0, 0, Aim.UP), Aim.turn(0, 0, 1, 0, 0, -90), 1.0E-9);
    }
}
