package com.universium.astranavis.core;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_BYTE;
import static java.lang.foreign.ValueLayout.JAVA_DOUBLE;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;

/**
 * One world of ships in the native physics, such as a planet or a stretch of space. Not thread safe: use it from one
 * thread and close it when it is gone. Ships and modules are named by numbers the caller picks.
 * The side of a block is numbered down, up, north, south, west, east, as Minecraft numbers its directions.
 */
public final class ShipWorld implements AutoCloseable {
    private static final int VERSION = 5;
    private static final int EVENT = 9;

    /** What the pilot asks for, each from -1 to 1. It holds until it is changed. */
    public record Input(double forward, double strafe, double vertical, double turn, boolean fire, boolean travel) {
        public static final Input NONE = new Input(0, 0, 0, 0, false, false);
    }

    public enum EventType { FIRE, TRAVEL, TOO_HEAVY, IMPACT }

    /**
     * For {@link EventType#FIRE} the position and direction are in the world. For {@link EventType#IMPACT} the speed
     * lost is in {@code x} and the direction is where the ship hit. Otherwise they are zero.
     */
    public record Event(int ship, EventType type, int module, double x, double y, double z,
                        double dx, double dy, double dz) {
    }

    /** Where a ship is and how it moves. The rotation is a quaternion. */
    public record Pose(double x, double y, double z, double qx, double qy, double qz, double qw,
                       double vx, double vy, double vz, double spinX, double spinY, double spinZ) {
        /** Standing still and level. */
        public static Pose at(double x, double y, double z) {
            return new Pose(x, y, z, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0);
        }

        private double[] values() {
            return new double[]{x, y, z, qx, qy, qz, qw, vx, vy, vz, spinX, spinY, spinZ};
        }
    }

    public record State(Pose pose, double mass, double energy, double shield) {
    }

    /** A ship as its pilot would read it: power by the second, strength in newtons, charge from 0 to 1. */
    public record Report(double mass, double energy, double storage, double made, double used, double supply,
                         double need, double upright, double lift, double drive, boolean uprightOneSided,
                         boolean driveOneSided, double shield, double shieldCapacity, double charge) {
    }

    /** The place of a block. */
    public record Cell(int x, int y, int z) {
    }

    /** The box around a ship as it is turned, in the world. */
    public record Bounds(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
    }

    /** Carries an exception over the native call, which it must not cross. */
    private static final class Answer {
        private final Library.Cells cells;
        private RuntimeException failed;

        Answer(Library.Cells cells) {
            this.cells = cells;
        }

        @SuppressWarnings("unused") // called from native code
        public int ask(int x, int y, int z) {
            try {
                return failed == null && cells.takes(x, y, z) ? 1 : 0;
            } catch (RuntimeException e) {
                failed = e;
                return 0;
            }
        }

        void rethrow() {
            if (failed != null) {
                throw failed;
            }
        }
    }

    /** The loaded library. One is enough for the whole game. */
    public static final class Library {
        private final MethodHandle create;
        private final MethodHandle free;
        private final MethodHandle setEnvironment;
        private final MethodHandle add;
        private final MethodHandle remove;
        private final MethodHandle setBlock;
        private final MethodHandle removeBlock;
        private final MethodHandle fit;
        private final MethodHandle setEnabled;
        private final MethodHandle setTopSpeed;
        private final MethodHandle rebuild;
        private final MethodHandle setInput;
        private final MethodHandle setPose;
        private final MethodHandle transfer;
        private final MethodHandle addTerrain;
        private final MethodHandle removeTerrain;
        private final MethodHandle moduleCount;
        private final MethodHandle tick;
        private final MethodHandle state;
        private final MethodHandle report;
        private final MethodHandle damage;
        private final MethodHandle powered;
        private final MethodHandle charge;
        private final MethodHandle draw;
        private final MethodHandle bounds;
        private final MethodHandle save;
        private final MethodHandle load;
        private final MethodHandle connected;

        public Library(Path file) {
            SymbolLookup symbols = SymbolLookup.libraryLookup(file, Arena.global());
            int version = (int) call(handle(symbols, "an_version", FunctionDescriptor.of(JAVA_INT)));
            if (version != VERSION) {
                throw new IllegalStateException("Native library version " + version + ", expected " + VERSION);
            }
            create = handle(symbols, "an_world_new", FunctionDescriptor.of(ADDRESS, JAVA_DOUBLE, JAVA_DOUBLE));
            free = handle(symbols, "an_world_free", FunctionDescriptor.ofVoid(ADDRESS));
            setEnvironment = handle(symbols, "an_world_set_environment", FunctionDescriptor.ofVoid(ADDRESS, JAVA_DOUBLE, JAVA_DOUBLE));
            add = handle(symbols, "an_ship_add", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_DOUBLE, JAVA_DOUBLE, JAVA_DOUBLE));
            remove = handle(symbols, "an_ship_remove", FunctionDescriptor.ofVoid(ADDRESS, JAVA_INT));
            setBlock = handle(symbols, "an_ship_set_block", FunctionDescriptor.ofVoid(ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_DOUBLE));
            removeBlock = handle(symbols, "an_ship_remove_block", FunctionDescriptor.ofVoid(ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT));
            fit = handle(symbols, "an_ship_fit", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT,
                    JAVA_INT, JAVA_INT, JAVA_INT, ADDRESS, JAVA_LONG));
            setTopSpeed = handle(symbols, "an_ship_set_top_speed", FunctionDescriptor.ofVoid(ADDRESS, JAVA_INT, JAVA_DOUBLE));
            setEnabled = handle(symbols, "an_ship_set_enabled", FunctionDescriptor.ofVoid(ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT));
            rebuild = handle(symbols, "an_ship_rebuild", FunctionDescriptor.ofVoid(ADDRESS, JAVA_INT));
            setInput = handle(symbols, "an_ship_set_input", FunctionDescriptor.ofVoid(ADDRESS, JAVA_INT, JAVA_DOUBLE, JAVA_DOUBLE, JAVA_DOUBLE,
                    JAVA_DOUBLE, JAVA_INT));
            setPose = handle(symbols, "an_ship_set_pose", FunctionDescriptor.ofVoid(ADDRESS, JAVA_INT, ADDRESS));
            transfer = handle(symbols, "an_ship_transfer", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, ADDRESS));
            addTerrain = handle(symbols, "an_terrain_add", FunctionDescriptor.ofVoid(ADDRESS, JAVA_LONG, JAVA_DOUBLE, JAVA_DOUBLE,
                    JAVA_DOUBLE, JAVA_DOUBLE, JAVA_DOUBLE, JAVA_DOUBLE));
            removeTerrain = handle(symbols, "an_terrain_remove", FunctionDescriptor.ofVoid(ADDRESS, JAVA_LONG));
            moduleCount = handle(symbols, "an_module_count", FunctionDescriptor.of(JAVA_LONG, ADDRESS));
            tick = handle(symbols, "an_world_tick", FunctionDescriptor.of(JAVA_LONG, ADDRESS, ADDRESS, JAVA_LONG));
            state = handle(symbols, "an_ship_state", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, ADDRESS));
            report = handle(symbols, "an_ship_report", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, ADDRESS));
            damage = handle(symbols, "an_ship_damage", FunctionDescriptor.of(JAVA_DOUBLE, ADDRESS, JAVA_INT, JAVA_DOUBLE));
            charge = handle(symbols, "an_ship_charge", FunctionDescriptor.of(JAVA_DOUBLE, ADDRESS, JAVA_INT, JAVA_DOUBLE));
            draw = handle(symbols, "an_ship_draw", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_DOUBLE));
            powered = handle(symbols, "an_ship_powered", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT));
            bounds = handle(symbols, "an_ship_bounds", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, ADDRESS));
            save = handle(symbols, "an_ship_save",
                    FunctionDescriptor.of(JAVA_LONG, ADDRESS, JAVA_INT, ADDRESS, JAVA_LONG));
            load = handle(symbols, "an_ship_load",
                    FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_LONG));
            FunctionDescriptor fill = FunctionDescriptor.of(JAVA_LONG, JAVA_INT, JAVA_INT, JAVA_INT, ADDRESS, ADDRESS,
                    JAVA_LONG);
            connected = handle(symbols, "an_fill_connected", fill);
        }

        /** The library packed in the jar, unpacked once. */
        public static synchronized Library bundled() {
            if (bundled == null) {
                bundled = new Library(NativeFile.unpack());
            }
            return bundled;
        }

        private static Library bundled;

        /** Whether a block at a place is taken. */
        @FunctionalInterface
        public interface Cells {
            boolean takes(int x, int y, int z);
        }

        /**
         * The blocks that make up a ship from the start on: those taken that touch by a face. Empty when the start is
         * not one of them or there are more than {@code limit}.
         */
        public List<Cell> connected(int x, int y, int z, int limit, Cells takes) {
            return fill(connected, x, y, z, limit, takes);
        }

        private List<Cell> fill(MethodHandle handle, int x, int y, int z, int limit, Cells cells) {
            if (limit <= 0) {
                return List.of();
            }
            try (Arena arena = Arena.ofConfined()) {
                Answer answer = new Answer(cells);
                MethodHandle target = MethodHandles.lookup().findVirtual(Answer.class, "ask",
                        MethodType.methodType(int.class, int.class, int.class, int.class)).bindTo(answer);
                MemorySegment callback = Linker.nativeLinker().upcallStub(target,
                        FunctionDescriptor.of(JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT), arena);
                MemorySegment out = arena.allocate(JAVA_INT, limit * 3L);
                long count = (long) call(handle, x, y, z, callback, out, (long) limit);
                answer.rethrow();
                List<Cell> found = new ArrayList<>();
                for (long i = 0; i < count; i++) {
                    found.add(new Cell(out.getAtIndex(JAVA_INT, i * 3), out.getAtIndex(JAVA_INT, i * 3 + 1),
                            out.getAtIndex(JAVA_INT, i * 3 + 2)));
                }
                return found;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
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
    private MemorySegment world;

    public ShipWorld(Library library, double gravity, double drag) {
        this.library = library;
        world = (MemorySegment) call(library.create, gravity, drag);
        if (world.equals(MemorySegment.NULL)) {
            throw new IllegalStateException("Could not create a world");
        }
    }

    private MemorySegment world() {
        if (world == null) {
            throw new IllegalStateException("The world is closed");
        }
        return world;
    }

    public void setEnvironment(double gravity, double drag) {
        call(library.setEnvironment, world(), gravity, drag);
    }

    /** An empty ship with its grid's origin there. It has no shape until {@link #rebuild}. */
    public void addShip(int ship, double x, double y, double z) {
        if ((int) call(library.add, world(), ship, x, y, z) == 0) {
            throw new IllegalArgumentException("Ship " + ship + " is already here");
        }
    }

    public void removeShip(int ship) {
        call(library.remove, world(), ship);
    }

    public void setBlock(int ship, int x, int y, int z, double mass) {
        call(library.setBlock, world(), ship, x, y, z, mass);
    }

    /** Takes the block away with its modules. Call {@link #rebuild} after the last change. */
    public void removeBlock(int ship, int x, int y, int z) {
        call(library.removeBlock, world(), ship, x, y, z);
    }

    public void fit(int ship, int module, ModuleKind kind, int x, int y, int z, int side) {
        // The first two sides are down and up.
        ModuleKind fitted = side < 2 && kind instanceof ModuleKind.Engine engine ? engine.upright() : kind;
        try (Arena arena = Arena.ofConfined()) {
            double[] values = fitted.parameters();
            MemorySegment parameters = arena.allocateFrom(JAVA_DOUBLE, values);
            if ((int) call(library.fit, world(), ship, module, fitted.code(), x, y, z, side, parameters,
                    (long) values.length) == 0) {
                throw new IllegalArgumentException("Refused module " + kind + " on side " + side);
            }
        }
    }

    public void setEnabled(int ship, int module, boolean enabled) {
        call(library.setEnabled, world(), ship, module, enabled ? 1 : 0);
    }

    /** Lets a ship fly up to {@code top} blocks a second; it has to be told again after a ship is loaded. */
    public void setTopSpeed(int ship, double top) {
        call(library.setTopSpeed, world(), ship, top);
    }

    public void rebuild(int ship) {
        call(library.rebuild, world(), ship);
    }

    public void setInput(int ship, Input input) {
        int flags = (input.fire() ? 1 : 0) | (input.travel() ? 2 : 0);
        call(library.setInput, world(), ship, input.forward(), input.strafe(), input.vertical(), input.turn(), flags);
    }

    public void setPose(int ship, Pose pose) {
        try (Arena arena = Arena.ofConfined()) {
            call(library.setPose, world(), ship, arena.allocateFrom(JAVA_DOUBLE, pose.values()));
        }
    }

    /** Moves a ship to another world with everything its modules keep. False when that cannot be done. */
    public boolean transfer(int ship, ShipWorld to, Pose pose) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment values = arena.allocateFrom(JAVA_DOUBLE, pose.values());
            return (int) call(library.transfer, world(), ship, to.world(), values) != 0;
        }
    }

    /** Ground or a building, under a key of the caller's; one box for each key. */
    public void addTerrain(long key, double x0, double y0, double z0, double x1, double y1, double z1) {
        call(library.addTerrain, world(), key, x0, y0, z0, x1, y1, z1);
    }

    public void removeTerrain(long key) {
        call(library.removeTerrain, world(), key);
    }

    public List<Event> tick() {
        try (Arena arena = Arena.ofConfined()) {
            // A module raises at most one event a tick.
            long capacity = Math.max(1, (long) call(library.moduleCount, world()));
            MemorySegment buffer = arena.allocate(JAVA_DOUBLE, capacity * EVENT);
            long count = (long) call(library.tick, world(), buffer, capacity);
            List<Event> events = new ArrayList<>();
            for (long i = 0; i < count; i++) {
                double[] v = buffer.asSlice(i * EVENT * Double.BYTES, EVENT * Double.BYTES).toArray(JAVA_DOUBLE);
                events.add(new Event((int) v[8], EventType.values()[(int) v[0]], (int) v[1],
                        v[2], v[3], v[4], v[5], v[6], v[7]));
            }
            return events;
        }
    }

    public Report report(int ship) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment buffer = arena.allocate(JAVA_DOUBLE, 16);
            if ((int) call(library.report, world(), ship, buffer) == 0) {
                throw new IllegalArgumentException("No ship " + ship);
            }
            double[] v = buffer.toArray(JAVA_DOUBLE);
            return new Report(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10] != 0, v[11] != 0,
                    v[12], v[13], v[14]);
        }
    }

    public State state(int ship) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment buffer = arena.allocate(JAVA_DOUBLE, 16);
            if ((int) call(library.state, world(), ship, buffer) == 0) {
                throw new IllegalArgumentException("No ship " + ship);
            }
            double[] v = buffer.toArray(JAVA_DOUBLE);
            Pose pose = new Pose(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11], v[12]);
            return new State(pose, v[13], v[14], v[15]);
        }
    }

    /** Lets a ship's shields take damage and returns what reaches its hull. */
    public double damage(int ship, double amount) {
        return (double) call(library.damage, world(), ship, amount);
    }

    /** Puts energy into the store of a ship and returns how much of it fitted. */
    public double charge(int ship, double amount) {
        return (double) call(library.charge, world(), ship, amount);
    }

    /** Takes energy from the store of a ship, all of it or nothing. */
    public boolean draw(int ship, double amount) {
        return (int) call(library.draw, world(), ship, amount) != 0;
    }

    /** Whether a module that holds air has the power to do it. */
    public boolean powered(int ship, int module) {
        return (int) call(library.powered, world(), ship, module) != 0;
    }

    /** Empty for a ship without blocks. */
    public Optional<Bounds> bounds(int ship) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment buffer = arena.allocate(JAVA_DOUBLE, 6);
            if ((int) call(library.bounds, world(), ship, buffer) == 0) {
                return Optional.empty();
            }
            double[] v = buffer.toArray(JAVA_DOUBLE);
            return Optional.of(new Bounds(v[0], v[1], v[2], v[3], v[4], v[5]));
        }
    }

    /** The whole ship as bytes, to be given to {@link #load}. */
    public byte[] save(int ship) {
        try (Arena arena = Arena.ofConfined()) {
            long length = (long) call(library.save, world(), ship, MemorySegment.NULL, 0L);
            if (length == 0) {
                throw new IllegalArgumentException("No ship " + ship);
            }
            MemorySegment buffer = arena.allocate(length);
            call(library.save, world(), ship, buffer, length);
            return buffer.toArray(JAVA_BYTE);
        }
    }

    /** False, and nothing changes, when the bytes are not a whole ship or the number is taken. */
    public boolean load(int ship, byte[] saved) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment buffer = arena.allocateFrom(JAVA_BYTE, saved);
            return (int) call(library.load, world(), ship, buffer, (long) saved.length) != 0;
        }
    }

    @Override
    public void close() {
        if (world != null) {
            call(library.free, world);
            world = null;
        }
    }
}
