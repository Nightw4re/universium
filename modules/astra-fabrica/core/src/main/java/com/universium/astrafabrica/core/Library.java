package com.universium.astrafabrica.core;

import com.universium.astrafabrica.core.wasm.Rules;
import com.universium.astrafabrica.shadow.chicory.runtime.ExportFunction;
import com.universium.astrafabrica.shadow.chicory.runtime.Instance;
import com.universium.astrafabrica.shadow.chicory.runtime.Memory;

import java.util.List;

/**
 * The rules in Rust, which the Horizon mod compiles too, as WebAssembly translated into Java classes. One instance has
 * one memory and one stack, so the calls wait for each other; each takes about a microsecond or less.
 */
final class Library {
    private static final Instance INSTANCE = Instance.builder(Rules.load()).withMachineFactory(Rules::create).build();
    private static final Memory MEMORY = INSTANCE.memory();
    private static final ExportFunction ARRAYS = INSTANCE.export("af_arrays");
    private static final ExportFunction TINT = INSTANCE.export("af_tint");
    private static final ExportFunction RAISED = INSTANCE.export("af_raised");
    private static final ExportFunction FILLED = INSTANCE.export("af_filled");
    private static final ExportFunction SURFACE = INSTANCE.export("af_surface");
    private static final ExportFunction PASSIVE = INSTANCE.export("af_passive");
    private static final ExportFunction FIREBALL = INSTANCE.export("af_fireball");
    private static final ExportFunction BULLET = INSTANCE.export("af_bullet");
    private static final ExportFunction ARROW = INSTANCE.export("af_arrow");
    private static final ExportFunction CROSSING = INSTANCE.export("af_crossing");

    private Library() {
    }

    static synchronized int tint(long charge, long capacity) {
        return (int) TINT.apply(charge, capacity)[0];
    }

    static synchronized long raised(long base, long perCard, int cards) {
        return RAISED.apply(base, perCard, cards)[0];
    }

    static synchronized long filled(long charge, long capacity, long rate, long energy, long reserve) {
        return FILLED.apply(charge, capacity, rate, energy, reserve)[0];
    }

    static synchronized long surface(double radius) {
        return SURFACE.apply(bits(radius))[0];
    }

    static synchronized long passive(long blocks, int ticks, double perBlock) {
        return PASSIVE.apply(blocks, ticks, bits(perBlock))[0];
    }

    static synchronized long fireball(int power, double perBlock) {
        return FIREBALL.apply(power, bits(perBlock))[0];
    }

    static synchronized long bullet(double damage) {
        return BULLET.apply(bits(damage))[0];
    }

    static synchronized long arrow(double damage) {
        return ARROW.apply(bits(damage))[0];
    }

    static synchronized double crossing(Barrier.Ball own, List<Barrier.Ball> others, double[] from, double[] to,
                                        boolean in, boolean out) {
        int count = others.size() + 1;
        int way = (int) ARRAYS.apply(6 + 4L * count)[0];
        int balls = way + 6 * Double.BYTES;
        for (int axis = 0; axis < 3; axis++) {
            MEMORY.writeF64(way + axis * Double.BYTES, from[axis]);
            MEMORY.writeF64(way + (3 + axis) * Double.BYTES, to[axis]);
        }
        write(balls, own);
        for (int i = 1; i < count; i++) {
            write(balls + 4 * i * Double.BYTES, others.get(i - 1));
        }
        return Double.longBitsToDouble(CROSSING.apply(way, balls, count, in ? 1 : 0, out ? 1 : 0)[0]);
    }

    private static void write(int at, Barrier.Ball ball) {
        MEMORY.writeF64(at, ball.x());
        MEMORY.writeF64(at + Double.BYTES, ball.y());
        MEMORY.writeF64(at + 2 * Double.BYTES, ball.z());
        MEMORY.writeF64(at + 3 * Double.BYTES, ball.radius());
    }

    private static long bits(double value) {
        return Double.doubleToRawLongBits(value);
    }
}
