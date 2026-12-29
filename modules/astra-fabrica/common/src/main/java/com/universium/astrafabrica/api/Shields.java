package com.universium.astrafabrica.api;

import com.universium.astrafabrica.shield.ShieldBlock;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** What other mods ask the energy shields about the things they move themselves, on the server. */
public final class Shields {
    private Shields() {
    }

    /**
     * Whether a shield set to keep mobs or players out stops a step of something large, say a flying ship. Ask before
     * or right after the step, once a tick; when true, keep it where it was and take its speed away. A shield that
     * says so pays for it in energy, and one that cannot pay goes down and lets it through. Something the surface
     * already runs through is let go either way.
     *
     * @param before places of its outside now, a few blocks apart at most and at its corners
     * @param after  the same places after the step, in the same order
     */
    public static boolean stops(ServerLevel level, List<Vec3> before, List<Vec3> after) {
        return ShieldBlock.stops(level, before, after);
    }
}
