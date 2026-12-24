package com.universium.additum;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * Particles an object gives off, as a definition describes them. The limits are here because a server sends the
 * definitions and every client has to draw what they say. No Minecraft classes, so it can be tested alone.
 */
public final class Emitter {
    /** A particle id such as minecraft:flame, or minecraft:dust. */
    public String type;
    /** As #rrggbb; absent: the particle's own colour. */
    public String color;
    /** Particles per second. */
    public float rate = 5;
    /** Where they start: to the object's left, up, forward. */
    public float[] offset = {0, 0, 0};
    /** Where they go, in blocks per second, along the same directions. */
    public float[] velocity = {0, 0, 0};
    /** Speed in a random direction, in blocks per second. */
    public float outward;
    /** They start anywhere within this many blocks of the offset. */
    public float spread;
    public float size = 1;
    /** Seconds; 0: as long as the particle usually lives. */
    public float lifetime;
    /** always, moving or standing. */
    public String when = "always";

    static final int MOST = 4;
    /** These cover the screen, flash, or make further particles that nothing here could count. */
    private static final Set<String> REFUSED = Set.of("minecraft:elder_guardian", "minecraft:flash",
            "minecraft:explosion_emitter", "minecraft:gust_emitter_large", "minecraft:gust_emitter_small");

    static void validate(List<Emitter> emitters, String id) throws IOException {
        Guard.require(emitters != null && emitters.size() <= MOST, id + ": at most " + MOST + " \"particles\"");
        for (Emitter e : emitters) {
            Guard.require(e != null && e.type != null && e.type.length() <= 128
                    && e.type.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"), id + ": particles.type is an id like minecraft:flame");
            Guard.require(!REFUSED.contains(e.type), id + ": particles of type " + e.type + " are not allowed");
            Guard.require(e.color == null || e.color.matches("#[0-9a-fA-F]{6}"), id + ": particles.color is #rrggbb");
            Guard.range(e.rate, 0.1f, 40, id + ": particles.rate");
            vector(e.offset, 8, id + ": particles.offset");
            vector(e.velocity, 20, id + ": particles.velocity");
            Guard.range(e.outward, 0, 20, id + ": particles.outward");
            Guard.range(e.spread, 0, 4, id + ": particles.spread");
            Guard.range(e.size, 0.1f, 4, id + ": particles.size");
            if (e.lifetime != 0) Guard.range(e.lifetime, 0.05f, 10, id + ": particles.lifetime");
            Guard.require(e.when != null && List.of("always", "moving", "standing").contains(e.when),
                    id + ": particles.when is always, moving or standing");
        }
    }

    private static void vector(float[] value, float most, String what) throws IOException {
        Guard.require(value != null && value.length == 3, what + " is [left, up, forward]");
        for (float part : value) Guard.range(part, -most, most, what);
    }

    /** How many to give off in this tick, so that {@code rate} a second come out evenly. */
    static int due(float rate, long tick) {
        double perTick = rate / 20.0;
        return (int) ((long) Math.floor((tick + 1) * perTick) - (long) Math.floor(tick * perTick));
    }

    boolean wanted(boolean moving) {
        return when.equals("always") || moving == when.equals("moving");
    }

    /** Turns a vector given relative to the object into the world, {@code yaw} as its model is turned. */
    static double[] turn(float[] v, double yaw) {
        double a = Math.toRadians(yaw);
        return new double[] {v[0] * Math.cos(a) + v[2] * Math.sin(a), v[1], v[2] * Math.cos(a) - v[0] * Math.sin(a)};
    }
}
