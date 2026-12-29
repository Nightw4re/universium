package com.universium.astraporta.core.energy;

/**
 * What a connection costs. Distance decides; the size of the opening only adds a little. The upkeep per second is a
 * part of the activation cost, so that an empty destination gate gathers enough for the way back.
 */
public record Costs(long base, long perBlock, long perDimensionUnit, long betweenGalaxies, double sizeWeight,
                    long upkeepSeconds) {
    public static final Costs DEFAULT = new Costs(2_000_000L, 100L, 1_000_000L, 1_000_000_000L, 0.02, 20);

    /** Where a dimension lies in the virtual universe. */
    public record Point(String galaxy, double x, double y, double z) {
    }

    /** Between two gates of one dimension, in blocks. */
    public long sameDimension(double blocks, int area, int efficiency) {
        return adjust(base + blocks * perBlock, area, efficiency);
    }

    public long betweenDimensions(Point from, Point to, int area, int efficiency) {
        double dx = from.x() - to.x();
        double dy = from.y() - to.y();
        double dz = from.z() - to.z();
        double units = Math.sqrt(dx * dx + dy * dy + dz * dz);
        long galaxy = from.galaxy().equals(to.galaxy()) ? 0 : betweenGalaxies;
        return adjust(base + units * perDimensionUnit + galaxy, area, efficiency);
    }

    public long upkeepPerSecond(long activation) {
        return Math.max(1, activation / Math.max(1, upkeepSeconds));
    }

    private long adjust(double cost, int area, int efficiency) {
        double size = 1 + sizeWeight * Math.sqrt(area);
        double saved = 1 - Math.clamp(efficiency, 0, 50) / 100.0;
        // A double beyond the range of long becomes Long.MAX_VALUE, which no storage can pay.
        return Math.max(1, Math.round(cost * size * saved));
    }
}
