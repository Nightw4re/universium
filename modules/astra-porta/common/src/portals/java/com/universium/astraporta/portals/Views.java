package com.universium.astraporta.portals;

import com.universium.astraporta.gate.GateRecord;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/**
 * The portal entities that make up views, known by the mark in their id, so nothing here needs the mod that draws them.
 */
public final class Views {
    /** The id of the mod that draws them, on every loader. */
    public static final String LIBRARY = "immersive_portals";
    /** The upper half of the id of every portal that is one of our views. */
    private static final long MARK = 0x4153_5452_4150_4F52L;
    /** The views of this run; one that is not among them came from a save and is left over. */
    static final Set<UUID> OPEN = new HashSet<>();

    private Views() {
    }

    /** Views belong to one run of a server. */
    public static void stopped() {
        OPEN.clear();
    }

    public static boolean ours(Entity entity) {
        return entity.getUUID().getMostSignificantBits() == MARK;
    }

    static UUID id(GateRecord gate, int side) {
        return new UUID(MARK, gate.id.getLeastSignificantBits() ^ (side > 0 ? 0 : 1));
    }

    public static void close(MinecraftServer server, GateRecord from) {
        ServerLevel level = server.getLevel(
                ResourceKey.create(Registries.DIMENSION, Identifier.parse(from.dimension())));
        for (int side : new int[]{1, -1}) {
            UUID id = id(from, side);
            OPEN.remove(id);
            Entity portal = level == null ? null : level.getEntity(id);
            if (portal != null) {
                portal.discard();
            }
        }
    }

    public static void loaded(Entity entity, ServerLevel level) {
        if (ours(entity) && !OPEN.contains(entity.getUUID())) {
            // Not while the level is still taking it in.
            level.getServer().execute(entity::discard);
        }
    }
}
