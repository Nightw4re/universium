package com.universium.astraporta.gate;

import net.minecraft.nbt.NbtIo;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** What a restart does to the registry: written out and read back. */
public final class GateRegistryReload {
    private GateRegistryReload() {
    }

    public static GateRegistry reload(GateRegistry registry) {
        return GateRegistry.load(registry.save());
    }

    /** As read from a world saved before there was a Zero Point Module. */
    public static GateRegistry withoutZeroPoint(GateRegistry registry) {
        var saved = registry.save();
        saved.getListOrEmpty("gates").forEach(gate -> gate.asCompound().ifPresent(g -> g.remove("zeroPointGiven")));
        return GateRegistry.load(saved);
    }

    /** How large the saved registry is, before the game compresses it. */
    public static int savedBytes(GateRegistry registry) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try {
            NbtIo.write(registry.save(), new DataOutputStream(bytes));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.size();
    }
}
