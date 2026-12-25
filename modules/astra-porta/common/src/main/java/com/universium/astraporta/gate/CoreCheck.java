package com.universium.astraporta.gate;

import com.universium.astraporta.block.CoreEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Compares the registry with what really stands in the world. It never loads a chunk. */
public final class CoreCheck {
    private CoreCheck() {
    }

    public static @Nullable ServerLevel level(MinecraftServer server, String dimension) {
        Identifier id = Identifier.tryParse(dimension);
        ResourceKey<Level> key = id == null ? null : ResourceKey.create(Registries.DIMENSION, id);
        return key == null ? null : server.getLevel(key);
    }

    /** Whether the valid Core of this gate stands there; the place must be loaded. */
    public static boolean holds(ServerLevel level, GateRecord.Place place, GateRecord record) {
        return level.getBlockEntity(place.pos()) instanceof CoreEntity core && core.is(record);
    }

    /**
     * Makes the record agree with the world, whose chunks at the place of the gate and at a pending one the caller has
     * loaded: a pending Core is either the gate that moved or a copy, a gate whose Core is gone is unavailable, and one
     * believed carried stands again when its Core is still where it was. False while one of the places is not loaded.
     */
    public static boolean settle(MinecraftServer server, GateRecord record) {
        if (record.state() == GateRecord.State.RESERVED) {
            return true;
        }
        GateRecord.Place home = new GateRecord.Place(record.dimension(), record.pos());
        GateRecord.Place pending = record.pending();
        ServerLevel there = level(server, home.dimension());
        ServerLevel next = pending == null ? null : level(server, pending.dimension());
        boolean placed = record.state() == GateRecord.State.PLACED;
        if (there != null && !there.isLoaded(home.pos()) || next != null && !next.isLoaded(pending.pos())) {
            return false;
        }
        if (there != null && holds(there, home, record)) {
            if (placed) {
                record.pending(null);
            } else {
                record.place(home.dimension(), home.pos());
            }
        } else if (next != null && holds(next, pending, record)) {
            record.place(pending.dimension(), pending.pos());
        } else {
            record.pending(null);
            if (placed) {
                record.state(GateRecord.State.CARRIED);
            }
        }
        return true;
    }
}
