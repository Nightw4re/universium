package com.universium.astranavis.core;

import com.universium.astranavis.core.wasm.Rules;
import com.universium.astranavis.shadow.chicory.runtime.ExportFunction;
import com.universium.astranavis.shadow.chicory.runtime.HostFunction;
import com.universium.astranavis.shadow.chicory.runtime.ImportValues;
import com.universium.astranavis.shadow.chicory.runtime.Instance;
import com.universium.astranavis.shadow.chicory.runtime.Memory;
import com.universium.astranavis.shadow.chicory.wasm.types.FunctionType;
import com.universium.astranavis.shadow.chicory.wasm.types.ValType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * One world of ships in the physics of rust/src/ship, such as a planet or a stretch of space. Not thread safe: use it from one
 * thread and close it when it is gone. Ships and modules are named by numbers the caller picks.
 * The side of a block is numbered down, up, north, south, west, east, as Minecraft numbers its directions.
 */
public final class ShipWorld implements AutoCloseable {
    private static final int EVENT = 9;
    private static final int PILOT = 11;
    private static final int FLIGHT = PILOT + 13 + 6 + 2;
    private static final int HOLD = 0;
    private static final int COME = 1;
    private static final int STOP = 3;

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

    /**
     * The physics, as WebAssembly translated into Java classes: one memory and one stack, so the worlds made with it
     * are used from one thread at a time. One for each game that runs. After a trap it answers nothing more.
     */
    public static final class Library {
        private final Instance instance;
        private final Memory memory;
        private final ExportFunction arrays;
        private final ExportFunction fill;
        private final ExportFunction found;
        private final Map<String, ExportFunction> exports = new HashMap<>();
        private Cells asked;
        private Solid solid;
        private RuntimeException refused;
        private Throwable dead;

        private Library() {
            FunctionType question = FunctionType.of(List.of(ValType.I32, ValType.I32, ValType.I32),
                    List.of(ValType.I32));
            HostFunction takes = new HostFunction("astranavis", "takes", question,
                    (caller, a) -> new long[]{answer((int) a[0], (int) a[1], (int) a[2])});
            FunctionType place = FunctionType.of(List.of(ValType.F64, ValType.F64, ValType.F64), List.of(ValType.I32));
            HostFunction solid = new HostFunction("astranavis", "solid", place,
                    (caller, a) -> new long[]{probe(Double.longBitsToDouble(a[0]), Double.longBitsToDouble(a[1]),
                            Double.longBitsToDouble(a[2]))});
            instance = Instance.builder(Rules.load())
                    .withImportValues(ImportValues.builder().addFunction(takes, solid).build())
                    .withMachineFactory(Rules::create)
                    .build();
            memory = instance.memory();
            arrays = instance.export("an_arrays");
            fill = instance.export("an_fill_connected");
            found = instance.export("an_found");
        }

        /** A fresh one, with worlds of its own. */
        public static Library load() {
            return new Library();
        }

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
            if (limit <= 0) {
                return List.of();
            }
            asked = takes;
            refused = null;
            int count;
            try {
                count = (int) apply(fill, x, y, z, limit);
            } finally {
                asked = null;
            }
            if (refused != null) {
                throw refused;
            }
            if (count <= 0) {
                return List.of();
            }
            return cells(count);
        }

        /** The last cells or points the module found. */
        private List<Cell> cells(int count) {
            int at = (int) apply(found);
            List<Cell> cells = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                cells.add(new Cell(memory.readInt(at + i * 12), memory.readInt(at + i * 12 + 4),
                        memory.readInt(at + i * 12 + 8)));
            }
            return cells;
        }

        /** The answer to the physics. An exception must not cross it, so it is kept for afterwards. */
        private int answer(int x, int y, int z) {
            try {
                return refused == null && asked.takes(x, y, z) ? 1 : 0;
            } catch (RuntimeException e) {
                refused = e;
                return 0;
            }
        }

        /** A pilot that holds the height, heading and speed of this pose. */
        public double[] holding(Pose pose, double heading) {
            return pilot(HOLD, pose.values(), heading);
        }

        /** A pilot that comes to a place and lands beside it. */
        public double[] coming(double x, double y, double z, double heading) {
            return pilot(COME, Pose.at(x, y, z).values(), heading);
        }

        /** A pilot that waits for the ship to stand. */
        public double[] stopping() {
            return pilot(STOP, Pose.at(0, 0, 0).values(), 0);
        }

        private double[] pilot(int kind, double[] values, double heading) {
            int at = put(values);
            call("an_pilot_new", kind, at, bits(heading));
            return take(at, PILOT);
        }

        /** Whether these keys take the ship from the pilot, which remembers that they were let go. */
        public boolean takenOver(double[] pilot, Input keys) {
            int at = put(pilot);
            boolean taken = call("an_pilot_taken", at, bits(keys.forward()), bits(keys.turn()),
                    bits(keys.vertical())) != 0;
            System.arraycopy(take(at, PILOT), 0, pilot, 0, PILOT);
            return taken;
        }

        /** Whether something solid is at a place of the world. */
        @FunctionalInterface
        public interface Solid {
            boolean at(double x, double y, double z);
        }

        /** The orders of a pilot for this tick, null when it is done. The pilot is changed. */
        public Input steer(double[] pilot, Pose pose, Bounds box, double facing, double brakes, Solid world) {
            double[] values = new double[FLIGHT + 3];
            System.arraycopy(pilot, 0, values, 0, PILOT);
            System.arraycopy(pose.values(), 0, values, PILOT, 13);
            System.arraycopy(new double[]{box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ(),
                    facing, brakes}, 0, values, PILOT + 13, 8);
            int at = put(values);
            solid = world;
            refused = null;
            boolean goes;
            try {
                goes = call("an_pilot_steer", at) != 0;
            } finally {
                solid = null;
            }
            if (refused != null) {
                throw refused;
            }
            System.arraycopy(take(at, PILOT), 0, pilot, 0, PILOT);
            if (!goes) {
                return null;
            }
            double[] orders = take(at + FLIGHT * Double.BYTES, 3);
            return new Input(orders[0], 0, orders[1], orders[2], false, false);
        }

        /** What a solid place of the world answers the pilot; kept from crossing it like {@link #answer}. */
        private int probe(double x, double y, double z) {
            try {
                return refused == null && solid.at(x, y, z) ? 1 : 0;
            } catch (RuntimeException e) {
                refused = e;
                return 0;
            }
        }

        /** Whether a step goes through a ball, the ways asked about; a teleport does not. */
        public boolean crossed(double[] last, double[] now, double[] middle, double radius, boolean inwards,
                               boolean outwards) {
            return call("an_crossed", bits(last[0]), bits(last[1]), bits(last[2]), bits(now[0]), bits(now[1]),
                    bits(now[2]), bits(middle[0]), bits(middle[1]), bits(middle[2]), bits(radius),
                    (inwards ? 1 : 0) | (outwards ? 2 : 0)) != 0;
        }

        private ExportFunction export(String name) {
            return exports.computeIfAbsent(name, instance::export);
        }

        /** Calls a function and returns what it answers, 0 for one that answers nothing. */
        private long call(String name, long... arguments) {
            return apply(export(name), arguments);
        }

        private long apply(ExportFunction function, long... arguments) {
            if (dead != null) {
                throw new IllegalStateException("The physics has failed before", dead);
            }
            try {
                long[] answer = function.apply(arguments);
                return answer == null || answer.length == 0 ? 0 : answer[0];
            } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) {
                // Its memory and stack are left as the failure found them.
                dead = e;
                throw new IllegalStateException("The physics failed", e);
            }
        }

        /** Room for that many numbers in the memory of the module; good until more is asked for. */
        private int room(long numbers) {
            return (int) apply(arrays, numbers);
        }

        /** Writes numbers into that room and says where it is. */
        private int put(double[] values) {
            int at = room(values.length);
            for (int i = 0; i < values.length; i++) {
                memory.writeF64(at + i * 8, values[i]);
            }
            return at;
        }

        private double[] take(int at, int length) {
            double[] values = new double[length];
            for (int i = 0; i < length; i++) {
                values[i] = memory.readDouble(at + i * 8);
            }
            return values;
        }
    }

    private static long bits(double value) {
        return Double.doubleToRawLongBits(value);
    }

    private final Library library;
    /** Where the world is in the memory of the library; 0 once closed. */
    private int world;

    public ShipWorld(Library library, double gravity, double drag) {
        this.library = library;
        world = (int) library.call("an_world_new", bits(gravity), bits(drag));
        if (world == 0) {
            throw new IllegalStateException("Could not create a world");
        }
    }

    private int world() {
        if (world == 0) {
            throw new IllegalStateException("The world is closed");
        }
        return world;
    }

    /** A shot that meets the hull: true when it gets through the shields and the block is to break. */
    public boolean strike(int ship) {
        return library.call("an_ship_strike", world(), ship) != 0;
    }

    /**
     * The blocks a blast breaks, after the shields took what they could: its middle is in the ship's grid. A charge of
     * the ship's own takes {@code all} within reach, another blast the nearest few.
     */
    public List<Cell> blast(int ship, double x, double y, double z, double radius, boolean all) {
        return library.cells((int) library.call("an_ship_blast", world(), ship, bits(x), bits(y), bits(z),
                bits(radius), all ? 1 : 0));
    }

    /** The blocks that break when a ship runs into something at this speed, on the side given in its grid. */
    public List<Cell> crash(int ship, double speed, double x, double y, double z) {
        return library.cells((int) library.call("an_ship_crash", world(), ship, bits(speed), bits(x), bits(y),
                bits(z)));
    }

    /** Takes off the speed of a ship what is over {@code top} blocks a second. */
    public void limitSpeed(int ship, double top) {
        library.call("an_ship_limit_speed", world(), ship, bits(top));
    }

    /** What is wrong with a ship, in the bits of {@code rust/src/ship/warnings.rs}. */
    public int warnings(int ship, boolean ports, boolean empty) {
        return (int) library.call("an_ship_warnings", world(), ship, ports ? 1 : 0, empty ? 1 : 0);
    }

    /** Takes speed off a ship for one tick. False when it has no power or no engine to brake with. */
    public boolean brake(int ship, double most) {
        return library.call("an_ship_brake", world(), ship, bits(most)) != 0;
    }

    public void setEnvironment(double gravity, double drag) {
        library.call("an_world_set_environment", world(), bits(gravity), bits(drag));
    }

    /** An empty ship with its grid's origin there. It has no shape until {@link #rebuild}. */
    public void addShip(int ship, double x, double y, double z) {
        if (library.call("an_ship_add", world(), ship, bits(x), bits(y), bits(z)) == 0) {
            throw new IllegalArgumentException("Ship " + ship + " is already here");
        }
    }

    public void removeShip(int ship) {
        library.call("an_ship_remove", world(), ship);
    }

    public void setBlock(int ship, int x, int y, int z, double mass) {
        library.call("an_ship_set_block", world(), ship, x, y, z, bits(mass));
    }

    /** Takes the block away with its modules. Call {@link #rebuild} after the last change. */
    public void removeBlock(int ship, int x, int y, int z) {
        library.call("an_ship_remove_block", world(), ship, x, y, z);
    }

    public void fit(int ship, int module, ModuleKind kind, int x, int y, int z, int side) {
        // The first two sides are down and up.
        ModuleKind fitted = side < 2 && kind instanceof ModuleKind.Engine engine ? engine.upright() : kind;
        double[] values = fitted.parameters();
        int world = world();
        if (library.call("an_ship_fit", world, ship, module, fitted.code(), x, y, z, side, library.put(values),
                values.length) == 0) {
            throw new IllegalArgumentException("Refused module " + kind + " on side " + side);
        }
    }

    public void setEnabled(int ship, int module, boolean enabled) {
        library.call("an_ship_set_enabled", world(), ship, module, enabled ? 1 : 0);
    }

    /** Lets a ship fly up to {@code top} blocks a second; it has to be told again after a ship is loaded. */
    public void setTopSpeed(int ship, double top) {
        library.call("an_ship_set_top_speed", world(), ship, bits(top));
    }

    public void rebuild(int ship) {
        library.call("an_ship_rebuild", world(), ship);
    }

    public void setInput(int ship, Input input) {
        int flags = (input.fire() ? 1 : 0) | (input.travel() ? 2 : 0);
        library.call("an_ship_set_input", world(), ship, bits(input.forward()), bits(input.strafe()),
                bits(input.vertical()), bits(input.turn()), flags);
    }

    public void setPose(int ship, Pose pose) {
        library.call("an_ship_set_pose", world(), ship, library.put(pose.values()));
    }

    /** Moves a ship to another world with everything its modules keep. False when that cannot be done. */
    public boolean transfer(int ship, ShipWorld to, Pose pose) {
        if (to.library != library) {
            throw new IllegalArgumentException("The worlds are of two libraries");
        }
        int from = world();
        int other = to.world();
        return library.call("an_ship_transfer", from, ship, other, library.put(pose.values())) != 0;
    }

    /** Ground or a building, under a key of the caller's; one box for each key. */
    public void addTerrain(long key, double x0, double y0, double z0, double x1, double y1, double z1) {
        library.call("an_terrain_add", world(), key, bits(x0), bits(y0), bits(z0), bits(x1), bits(y1), bits(z1));
    }

    public void removeTerrain(long key) {
        library.call("an_terrain_remove", world(), key);
    }

    public List<Event> tick() {
        // A module raises at most one event a tick.
        int capacity = (int) Math.max(1, library.call("an_module_count", world()));
        int at = library.room((long) capacity * EVENT);
        int count = (int) library.call("an_world_tick", world(), at, capacity);
        List<Event> events = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double[] v = library.take(at + i * EVENT * Double.BYTES, EVENT);
            events.add(new Event((int) v[8], EventType.values()[(int) v[0]], (int) v[1],
                    v[2], v[3], v[4], v[5], v[6], v[7]));
        }
        return events;
    }

    public Report report(int ship) {
        int at = library.room(16);
        if (library.call("an_ship_report", world(), ship, at) == 0) {
            throw new IllegalArgumentException("No ship " + ship);
        }
        double[] v = library.take(at, 16);
        return new Report(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10] != 0, v[11] != 0,
                v[12], v[13], v[14]);
    }

    public State state(int ship) {
        int at = library.room(16);
        if (library.call("an_ship_state", world(), ship, at) == 0) {
            throw new IllegalArgumentException("No ship " + ship);
        }
        double[] v = library.take(at, 16);
        Pose pose = new Pose(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11], v[12]);
        return new State(pose, v[13], v[14], v[15]);
    }

    /** Lets a ship's shields take damage and returns what reaches its hull. */
    public double damage(int ship, double amount) {
        return Double.longBitsToDouble(library.call("an_ship_damage", world(), ship, bits(amount)));
    }

    /** Puts energy into the store of a ship and returns how much of it fitted. */
    public double charge(int ship, double amount) {
        return Double.longBitsToDouble(library.call("an_ship_charge", world(), ship, bits(amount)));
    }

    /** Takes energy from the store of a ship, all of it or nothing. */
    public boolean draw(int ship, double amount) {
        return library.call("an_ship_draw", world(), ship, bits(amount)) != 0;
    }

    /** Whether a module that holds air has the power to do it. */
    public boolean powered(int ship, int module) {
        return library.call("an_ship_powered", world(), ship, module) != 0;
    }

    /** Empty for a ship without blocks. */
    public Optional<Bounds> bounds(int ship) {
        int at = library.room(6);
        if (library.call("an_ship_bounds", world(), ship, at) == 0) {
            return Optional.empty();
        }
        double[] v = library.take(at, 6);
        return Optional.of(new Bounds(v[0], v[1], v[2], v[3], v[4], v[5]));
    }

    /** The whole ship as bytes, to be given to {@link #load}. */
    public byte[] save(int ship) {
        int length = (int) library.call("an_ship_save", world(), ship);
        if (length == 0) {
            throw new IllegalArgumentException("No ship " + ship);
        }
        return library.memory.readBytes((int) library.call("an_saved"), length);
    }

    /** False, and nothing changes, when the bytes are not a whole ship or the number is taken. */
    public boolean load(int ship, byte[] saved) {
        int world = world();
        int at = library.room((saved.length + 7L) / 8);
        library.memory.write(at, saved);
        return library.call("an_ship_load", world, ship, at, saved.length) != 0;
    }

    @Override
    public void close() {
        if (world != 0) {
            // A library that failed frees nothing more; its memory goes with it.
            if (library.dead == null) {
                library.call("an_world_free", world);
            }
            world = 0;
        }
    }
}
