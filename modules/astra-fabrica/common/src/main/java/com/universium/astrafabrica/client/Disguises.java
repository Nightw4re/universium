package com.universium.astrafabrica.client;

import com.universium.astrafabrica.camo.CamoLooks;
import com.universium.astrafabrica.camo.Camouflage;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

/** Takes what the server tells of disguised places, and has the chunks of those that changed drawn again. */
public final class Disguises {
    /** How many blocks chunks were built with a borrowed look; the client smoke test watches it. */
    public static volatile int built;

    private Disguises() {
    }

    public static void receive(CamoLooks message) {
        Map<Long, CamoLooks.Place> before = Camouflage.told;
        Map<Long, CamoLooks.Place> now = new HashMap<>();
        message.places().forEach(place -> now.put(place.pos(), place));
        Camouflage.told = Map.copyOf(now);
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Stream.concat(before.keySet().stream(), now.keySet().stream()).distinct()
                .filter(pos -> !Objects.equals(before.get(pos), now.get(pos)))
                .map(BlockPos::of)
                .forEach(pos -> level.sendBlockUpdated(pos, level.getBlockState(pos), level.getBlockState(pos), 8));
    }
}
