package com.universium.astraporta.connection;

import com.universium.astraporta.Content;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** The chunks connections keep loaded. The tickets are not saved, so none outlives the server. */
final class Tickets {
    record Held(ServerLevel level, ChunkPos center, int radius) {
        /** What the ticket keeps loaded: two more than asked, so that entities in the whole radius keep ticking. */
        int chunks() {
            return (2 * radius + 5) * (2 * radius + 5);
        }

        boolean loaded() {
            for (int x = center.x() - radius; x <= center.x() + radius; x++) {
                for (int z = center.z() - radius; z <= center.z() + radius; z++) {
                    if (level.getChunkSource().getChunkNow(x, z) == null) {
                        return false;
                    }
                }
            }
            return true;
        }
    }

    private final Map<Held, Integer> users = new HashMap<>();
    private int chunks;

    /** Null when that would keep more chunks loaded than the server allows. */
    Held add(ServerLevel level, ChunkPos center, int radius, int most) {
        Held held = new Held(level, center, radius);
        Integer count = users.get(held);
        if (count == null) {
            if (chunks + held.chunks() > most) {
                return null;
            }
            chunks += held.chunks();
            level.getChunkSource().addTicketWithRadius(Content.ticket.get(), center, radius + 2);
        }
        users.merge(held, 1, Integer::sum);
        return held;
    }

    void remove(Held held) {
        if (users.merge(held, -1, Integer::sum) <= 0) {
            users.remove(held);
            chunks -= held.chunks();
            held.level().getChunkSource().removeTicketWithRadius(Content.ticket.get(), held.center(),
                    held.radius() + 2);
        }
    }

    int chunks() {
        return chunks;
    }
}
