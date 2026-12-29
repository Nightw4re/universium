package com.universium.astranavis.ship;

import com.universium.astranavis.core.ShipWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Flies a ship by giving the orders a pilot would: holding speed, heading and height, coming to a place, or setting
 * down. What to order is worked out in {@code rust/src/ship/pilot.rs}; this looks at the world for it, at the blocks of
 * loaded land only.
 */
final class Autopilot {
    enum Mode {
        /** As it was flying when asked. */
        HOLD,
        /** To a place, and down there. */
        COME,
        LAND,
        /** Braking to a standstill; the shipyard takes the speed off, this gives no orders. */
        STOP
    }

    Mode mode;
    private final ShipWorld.Library physics;
    /** The pilot as the physics keeps it; the mode in it is {@link #mode}. */
    private final double[] memory;

    private Autopilot(ShipWorld.Library physics, double[] memory) {
        this.physics = physics;
        this.memory = memory;
        this.mode = Mode.values()[(int) memory[0]];
    }

    static Autopilot hold(ShipWorld.Library physics, ShipWorld.Pose pose, double heading) {
        return new Autopilot(physics, physics.holding(pose, heading));
    }

    static Autopilot stop(ShipWorld.Library physics) {
        return new Autopilot(physics, physics.stopping());
    }

    static Autopilot come(ShipWorld.Library physics, Vec3 target, double heading) {
        return new Autopilot(physics, physics.coming(target.x, target.y, target.z, heading));
    }

    /** Whether the pilot takes over: a key pressed after all had been let go. */
    boolean takenOver(ShipWorld.Input keys) {
        memory[0] = mode.ordinal();
        return physics.takenOver(memory, keys);
    }

    /** The orders for this tick; null when it is done. */
    ShipWorld.Input steer(ServerLevel level, ShipWorld.Pose pose, ShipWorld.Bounds box, double facing, double brakes) {
        memory[0] = mode.ordinal();
        ShipWorld.Input orders = physics.steer(memory, pose, box, facing, brakes, (x, y, z) -> solid(level, x, y, z));
        mode = Mode.values()[(int) memory[0]];
        return orders;
    }

    private static boolean solid(ServerLevel level, double x, double y, double z) {
        BlockPos at = BlockPos.containing(x, y, z);
        // Water and lava count: a ship sets down on them, not on the bed below.
        return level.isLoaded(at) && (!level.getFluidState(at).isEmpty()
                || !level.getBlockState(at).getCollisionShape(level, at).isEmpty());
    }
}
