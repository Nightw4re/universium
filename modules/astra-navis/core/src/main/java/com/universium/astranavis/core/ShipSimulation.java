package com.universium.astranavis.core;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_DOUBLE;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;

/**
 * One ship in the native physics. Not thread safe: use it from one thread and close it when the ship is gone.
 * The side of a block is numbered down, up, north, south, west, east, as Minecraft numbers its directions.
 */
public final class ShipSimulation implements AutoCloseable {
    private static final int VERSION = 1;
    private static final int EVENT = 8;

    /** What the pilot asks for, each from -1 to 1. */
    public record Input(double forward, double strafe, double vertical, double turn, boolean fire, boolean travel) {
        public static final Input NONE = new Input(0, 0, 0, 0, false, false);
    }

    public enum EventType { FIRE, TRAVEL, TOO_HEAVY }

    /** For {@link EventType#FIRE} the position and direction are in the world; otherwise they are zero. */
    public record Event(EventType type, int module, double x, double y, double z, double dx, double dy, double dz) {
    }

    public record State(double x, double y, double z, double qx, double qy, double qz, double qw,
                        double vx, double vy, double vz, double spinX, double spinY, double spinZ,
                        double mass, double energy, double shield) {
    }

    /** The loaded library. One is enough for the whole game. */
    public static final class Library {
        private final MethodHandle create;
        private final MethodHandle free;
        private final MethodHandle setBlock;
        private final MethodHandle removeBlock;
        private final MethodHandle fit;
        private final MethodHandle setEnabled;
        private final MethodHandle addTerrain;
        private final MethodHandle rebuild;
        private final MethodHandle tick;
        private final MethodHandle state;
        private final MethodHandle damage;

        public Library(Path file) {
            SymbolLookup symbols = SymbolLookup.libraryLookup(file, Arena.global());
            int version = (int) call(handle(symbols, "an_version", FunctionDescriptor.of(JAVA_INT)));
            if (version != VERSION) {
                throw new IllegalStateException("Native library version " + version + ", expected " + VERSION);
            }
            create = handle(symbols, "an_ship_new", FunctionDescriptor.of(ADDRESS, doubles(5)));
            free = handle(symbols, "an_ship_free", FunctionDescriptor.ofVoid(ADDRESS));
            setBlock = handle(symbols, "an_ship_set_block",
                    FunctionDescriptor.ofVoid(ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_DOUBLE));
            removeBlock = handle(symbols, "an_ship_remove_block",
                    FunctionDescriptor.ofVoid(ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT));
            fit = handle(symbols, "an_ship_fit", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT,
                    JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, ADDRESS, JAVA_LONG));
            setEnabled = handle(symbols, "an_ship_set_enabled", FunctionDescriptor.ofVoid(ADDRESS, JAVA_INT, JAVA_INT));
            addTerrain = handle(symbols, "an_ship_add_terrain", FunctionDescriptor.ofVoid(ADDRESS, JAVA_DOUBLE,
                    JAVA_DOUBLE, JAVA_DOUBLE, JAVA_DOUBLE, JAVA_DOUBLE, JAVA_DOUBLE));
            rebuild = handle(symbols, "an_ship_rebuild", FunctionDescriptor.ofVoid(ADDRESS));
            tick = handle(symbols, "an_ship_tick", FunctionDescriptor.of(JAVA_LONG, ADDRESS, JAVA_DOUBLE, JAVA_DOUBLE,
                    JAVA_DOUBLE, JAVA_DOUBLE, JAVA_INT, ADDRESS, JAVA_LONG));
            state = handle(symbols, "an_ship_state", FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS));
            damage = handle(symbols, "an_ship_damage", FunctionDescriptor.of(JAVA_DOUBLE, ADDRESS, JAVA_DOUBLE));
        }

        private static MemoryLayout[] doubles(int count) {
            MemoryLayout[] layouts = new MemoryLayout[count];
            java.util.Arrays.fill(layouts, JAVA_DOUBLE);
            return layouts;
        }

        private static MethodHandle handle(SymbolLookup symbols, String name, FunctionDescriptor signature) {
            return Linker.nativeLinker().downcallHandle(symbols.findOrThrow(name), signature);
        }
    }

    private static Object call(MethodHandle handle, Object... arguments) {
        try {
            return handle.invokeWithArguments(arguments);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    private final Library library;
    private final Set<Integer> modules = new HashSet<>();
    private MemorySegment ship;

    public ShipSimulation(Library library, double gravity, double drag, double x, double y, double z) {
        this.library = library;
        ship = (MemorySegment) call(library.create, gravity, drag, x, y, z);
        if (ship.equals(MemorySegment.NULL)) {
            throw new IllegalStateException("Could not create a ship");
        }
    }

    private MemorySegment ship() {
        if (ship == null) {
            throw new IllegalStateException("The ship is closed");
        }
        return ship;
    }

    public void setBlock(int x, int y, int z, double mass) {
        call(library.setBlock, ship(), x, y, z, mass);
    }

    /** Takes the block away with its modules. Call {@link #rebuild()} after the last change. */
    public void removeBlock(int x, int y, int z) {
        call(library.removeBlock, ship(), x, y, z);
    }

    public void fit(int id, ModuleKind kind, int x, int y, int z, int side) {
        try (Arena arena = Arena.ofConfined()) {
            double[] values = kind.parameters();
            MemorySegment parameters = arena.allocateFrom(JAVA_DOUBLE, values);
            if ((int) call(library.fit, ship(), id, kind.code(), x, y, z, side, parameters, (long) values.length) == 0) {
                throw new IllegalArgumentException("Refused module " + kind + " on side " + side);
            }
        }
        modules.add(id);
    }

    public void setEnabled(int id, boolean enabled) {
        call(library.setEnabled, ship(), id, enabled ? 1 : 0);
    }

    public void addTerrain(double x0, double y0, double z0, double x1, double y1, double z1) {
        call(library.addTerrain, ship(), x0, y0, z0, x1, y1, z1);
    }

    public void rebuild() {
        call(library.rebuild, ship());
    }

    public List<Event> tick(Input input) {
        try (Arena arena = Arena.ofConfined()) {
            // A module raises at most one event a tick.
            long capacity = Math.max(1, modules.size());
            MemorySegment buffer = arena.allocate(JAVA_DOUBLE, capacity * EVENT);
            int flags = (input.fire() ? 1 : 0) | (input.travel() ? 2 : 0);
            long count = (long) call(library.tick, ship(), input.forward(), input.strafe(), input.vertical(),
                    input.turn(), flags, buffer, capacity);
            List<Event> events = new ArrayList<>();
            for (long i = 0; i < count; i++) {
                double[] v = buffer.asSlice(i * EVENT * Double.BYTES, EVENT * Double.BYTES).toArray(JAVA_DOUBLE);
                events.add(new Event(EventType.values()[(int) v[0]], (int) v[1], v[2], v[3], v[4], v[5], v[6], v[7]));
            }
            return events;
        }
    }

    public State state() {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment buffer = arena.allocate(JAVA_DOUBLE, 16);
            if ((int) call(library.state, ship(), buffer) == 0) {
                throw new IllegalStateException("Could not read the ship");
            }
            double[] v = buffer.toArray(JAVA_DOUBLE);
            return new State(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11], v[12], v[13],
                    v[14], v[15]);
        }
    }

    /** Lets the shields take damage and returns what reaches the hull. */
    public double damage(double amount) {
        return (double) call(library.damage, ship(), amount);
    }

    @Override
    public void close() {
        if (ship != null) {
            call(library.free, ship);
            ship = null;
        }
    }
}
