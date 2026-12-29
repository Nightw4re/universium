package com.universium.astranavis.core;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;

/** The kinds of ship modules, numbered as in {@code rust/src/ship/modules.rs}. A variant is only numbers. */
public sealed interface ModuleKind {
    int code();

    double[] parameters();

    /** The same module taking {@code share} of the power; itself when the kind takes none. */
    default ModuleKind thrifty(double share) {
        return this;
    }

    /**
     * A module from its data: the name of the kind and its numbers by name. Refuses an unknown kind, a missing or an
     * unknown number and a negative one, so that a mistake in a data file is told and not guessed at.
     */
    static ModuleKind of(String kind, Map<String, Double> numbers) {
        Set<String> left = new HashSet<>(numbers.keySet());
        ToDoubleFunction<String> get = name -> {
            Double value = numbers.get(name);
            if (value == null || !Double.isFinite(value) || value < 0) {
                throw new IllegalArgumentException(kind + " needs a number of 0 or more called " + name);
            }
            left.remove(name);
            return value;
        };
        ModuleKind made = switch (kind) {
            case "power" -> new Power(get.applyAsDouble("output"), get.applyAsDouble("storage"));
            case "helm" -> new Helm(get.applyAsDouble("turn"), get.applyAsDouble("level"), get.applyAsDouble("power"));
            case "engine" -> new Engine(get.applyAsDouble("thrust"), get.applyAsDouble("ramp"),
                    get.applyAsDouble("power"), get.applyAsDouble("hover"), get.applyAsDouble("hover_power"));
            case "shield" -> new Shield(get.applyAsDouble("capacity"), get.applyAsDouble("recharge"),
                    get.applyAsDouble("power"));
            case "weapon" -> new Weapon(get.applyAsDouble("cooldown"), get.applyAsDouble("energy"),
                    get.applyAsDouble("recoil"));
            case "drive" -> new Drive(get.applyAsDouble("charge"), get.applyAsDouble("cooldown"),
                    get.applyAsDouble("power"), get.applyAsDouble("max_mass"));
            case "oxygen" -> new Oxygen(get.applyAsDouble("volume"), get.applyAsDouble("power"));
            case "containment" -> new Containment(get.applyAsDouble("radius"), get.applyAsDouble("power"));
            case "gyroscope" -> new Gyroscope(get.applyAsDouble("torque"), get.applyAsDouble("power"));
            case "stabiliser" -> new Stabiliser(get.applyAsDouble("force"), get.applyAsDouble("power"));
            default -> throw new IllegalArgumentException("Unknown kind of module: " + kind);
        };
        if (!left.isEmpty()) {
            throw new IllegalArgumentException(kind + " has no " + left);
        }
        return made;
    }

    record Gyroscope(double torque, double power) implements ModuleKind {
        @Override
        public ModuleKind thrifty(double share) {
            return new Gyroscope(torque, power * share);
        }

        public int code() {
            return 9;
        }

        public double[] parameters() {
            return new double[]{torque, power};
        }
    }

    record Stabiliser(double force, double power) implements ModuleKind {
        @Override
        public ModuleKind thrifty(double share) {
            return new Stabiliser(force, power * share);
        }

        public int code() {
            return 10;
        }

        public double[] parameters() {
            return new double[]{force, power};
        }
    }

    record Oxygen(double volume, double power) implements ModuleKind {
        public int code() {
            return 7;
        }

        public double[] parameters() {
            return new double[]{volume, power};
        }
    }

    record Containment(double radius, double power) implements ModuleKind {
        public int code() {
            return 8;
        }

        public double[] parameters() {
            return new double[]{radius, power};
        }
    }

    record Power(double output, double storage) implements ModuleKind {
        public int code() {
            return 0;
        }

        public double[] parameters() {
            return new double[]{output, storage};
        }
    }

    record Helm(double turn, double level, double power) implements ModuleKind {
        public int code() {
            return 1;
        }

        public double[] parameters() {
            return new double[]{turn, level, power};
        }
    }

    /** Pushes along the line it faces. Standing upright it holds a ship up, with {@code hover} instead of thrust. */
    record Engine(double thrust, double ramp, double power, double hover, double hoverPower) implements ModuleKind {
        @Override
        public ModuleKind thrifty(double share) {
            return new Engine(thrust, ramp, power * share, hover, hoverPower * share);
        }

        /** What it is when it stands upright. */
        Engine upright() {
            return new Engine(hover, ramp, hoverPower, hover, hoverPower);
        }

        public int code() {
            return 3;
        }

        public double[] parameters() {
            return new double[]{thrust, ramp, power};
        }
    }

    record Shield(double capacity, double recharge, double power) implements ModuleKind {
        public int code() {
            return 4;
        }

        public double[] parameters() {
            return new double[]{capacity, recharge, power};
        }
    }

    record Weapon(double cooldown, double energy, double recoil) implements ModuleKind {
        public int code() {
            return 5;
        }

        public double[] parameters() {
            return new double[]{cooldown, energy, recoil};
        }
    }

    record Drive(double charge, double cooldown, double power, double maxMass) implements ModuleKind {
        @Override
        public ModuleKind thrifty(double share) {
            return new Drive(charge, cooldown, power * share, maxMass);
        }

        public int code() {
            return 6;
        }

        public double[] parameters() {
            return new double[]{charge, cooldown, power, maxMass};
        }
    }
}
