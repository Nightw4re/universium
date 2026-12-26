package com.universium.astrafabrica.air;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Air that something else holds, such as the ships of another mod. */
@FunctionalInterface
public interface AirSupply {
    /** Whether the point is in held air: of a ball, which keeps water away too, or else of a closed room. */
    boolean holds(ServerLevel level, Vec3 at, boolean ball);
}
