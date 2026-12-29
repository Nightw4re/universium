package com.universium.astrafabrica.core;

/**
 * How a turret is turned so that what faced its rest yaw faces where somebody looks. Angles are the game's: in degrees,
 * yaw 0 to the south and 90 to the west, pitch positive downwards.
 */
public final class Aim {
    /** A turret does not tilt further up or down than this, so that it stays clear of what it stands on. */
    public static final float UP = -70;
    public static final float DOWN = 45;

    private Aim() {
    }

    public static float tilt(float pitch) {
        return Math.clamp(pitch, UP, DOWN);
    }

    /** An arm of the turret at rest, turned: first to the south, then tilted, then to the yaw. */
    public static double[] turn(double x, double y, double z, float rest, float yaw, float pitch) {
        double[] south = aboutY(x, y, z, Math.toRadians(rest));
        double tilt = Math.toRadians(tilt(pitch));
        return aboutY(south[0], south[1] * Math.cos(tilt) - south[2] * Math.sin(tilt),
                south[1] * Math.sin(tilt) + south[2] * Math.cos(tilt), -Math.toRadians(yaw));
    }

    private static double[] aboutY(double x, double y, double z, double angle) {
        return new double[] {x * Math.cos(angle) + z * Math.sin(angle), y,
                z * Math.cos(angle) - x * Math.sin(angle)};
    }
}
