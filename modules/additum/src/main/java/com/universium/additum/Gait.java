package com.universium.additum;

/**
 * Moves a follower over the terrain without letting it pass through a step: it first rises in front of a higher
 * block and only then goes on, and on the way down it stays up until its rear has left the edge. One call is one
 * game tick. No Minecraft classes, so it can be tested alone.
 */
final class Gait {
    /** Highest ledge it can get onto, in blocks. */
    private static final double CLIMB = 1.25;
    private static final double RISE = 0.3;
    private static final double FALL = 0.35;

    @FunctionalInterface
    interface Ground {
        /** Height of the first floor at {@code x, z} looking down from {@code from}, or NaN if there is none near. */
        double at(double x, double z, double from);
    }

    record Position(double x, double y, double z) {}

    /**
     * @param dirX      unit vector of travel, with {@code dirZ}
     * @param step      distance wanted this tick
     * @param half      distance from the middle of the body to its nose
     * @param otherwise height to move to where there is no floor at all
     */
    static Position advance(Position position, double dirX, double dirZ, double step, double half, Ground ground,
            double otherwise) {
        double x = position.x;
        double y = position.y;
        double z = position.z;
        double from = y + CLIMB + 0.05;
        if (step > 0) {
            double ahead = reachable(ground, x + dirX * (step + half), z + dirZ * (step + half), from, y);
            if (ahead - y > 0.1) {
                return new Position(x, Math.min(ahead, y + RISE), z);
            }
            x += dirX * step;
            z += dirZ * step;
        }
        double floor = Double.NaN;
        for (double offset : new double[] {0, half, -(half + step)}) {
            double at = reachable(ground, x + dirX * offset, z + dirZ * offset, from, y);
            if (!Double.isNaN(at) && !(floor >= at)) floor = at;
        }
        if (Double.isNaN(floor)) floor = otherwise;
        y = floor > y ? Math.min(floor, y + RISE) : Math.max(floor, y - FALL);
        return new Position(x, y, z);
    }

    /** The floor there, or NaN if it is a wall too high to get onto. */
    private static double reachable(Ground ground, double x, double z, double from, double y) {
        double at = ground.at(x, z, from);
        return at - y > CLIMB ? Double.NaN : at;
    }
}
