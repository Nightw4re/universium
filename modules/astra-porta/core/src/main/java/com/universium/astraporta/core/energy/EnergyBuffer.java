package com.universium.astraporta.core.energy;

/** A 64-bit energy storage. Nothing takes energy out of it but the gate itself. */
public final class EnergyBuffer {
    private long amount;
    private long capacity;

    public EnergyBuffer(long capacity) {
        this.capacity = Math.max(capacity, 0);
    }

    public long amount() {
        return amount;
    }

    public long capacity() {
        return capacity;
    }

    /** Sets the stored energy, when loading or rolling back. */
    public void set(long value) {
        amount = Math.max(value, 0);
    }

    /** Refuses a capacity that would lose stored energy. */
    public boolean resize(long value) {
        if (value < amount) {
            return false;
        }
        capacity = value;
        return true;
    }

    /** The part that fitted. */
    public long add(long energy) {
        long added = Math.clamp(energy, 0, Math.max(capacity - amount, 0));
        amount += added;
        return added;
    }

    /** Takes all of it or nothing. */
    public boolean take(long energy) {
        if (energy < 0 || energy > amount) {
            return false;
        }
        amount -= energy;
        return true;
    }
}
