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
