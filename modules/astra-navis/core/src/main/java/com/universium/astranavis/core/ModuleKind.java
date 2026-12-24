package com.universium.astranavis.core;

/** The kinds of ship modules, numbered as in {@code rust/src/ship/modules.rs}. A variant is only numbers. */
public sealed interface ModuleKind {
    int code();

    double[] parameters();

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

    record Lift(double force, double power) implements ModuleKind {
        public int code() {
            return 2;
        }

        public double[] parameters() {
            return new double[]{force, power};
        }
    }

    record Engine(double thrust, double ramp, double power) implements ModuleKind {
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
        public int code() {
            return 6;
        }

        public double[] parameters() {
            return new double[]{charge, cooldown, power, maxMass};
        }
    }
}
