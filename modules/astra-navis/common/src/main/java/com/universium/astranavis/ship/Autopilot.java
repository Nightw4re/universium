package com.universium.astranavis.ship;

import com.universium.astranavis.core.ShipWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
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

    /** How far down the ground is looked for. */
    private static final int DEEP = 96;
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
        double below = DEEP;
        double near = 0;
        // Standing by, it has no need to look around.
        if (mode != Mode.STOP) {
            below = clearance(level, box);
            double reach = Math.max(box.maxX() - box.minX(), box.maxZ() - box.minZ()) / 2;
            near = nearest(level, box, (box.minX() + box.maxX()) / 2, (box.minZ() + box.maxZ()) / 2, facing, reach,
                    physics.far(memory, pose, box, facing, brakes));
        }
        ShipWorld.Input orders = physics.steer(memory, pose, box, facing, brakes, below, near);
        mode = Mode.values()[(int) memory[0]];
        return orders;
    }

    private static double nearest(ServerLevel level, ShipWorld.Bounds box, double x, double z, double facing,
                                  double reach, double far) {
        double fx = Math.sin(facing);
        double fz = Math.cos(facing);
        for (double out = reach + 1; out < far; out += 1) {
            for (double side = -1; side <= 1; side++) {
                for (double y : new double[] {box.minY() + 0.5, (box.minY() + box.maxY()) / 2, box.maxY() - 0.5}) {
                    if (solid(level, x + fx * out - fz * side * reach * 0.7, y, z + fz * out + fx * side * reach * 0.7)) {
                        return out;
                    }
                }
            }
        }
        return far;
    }

    /** How much air is under the ship, at most {@link #DEEP}. */
    private static double clearance(ServerLevel level, ShipWorld.Bounds box) {
        double best = DEEP;
        for (double fx = 0; fx <= 1; fx += 0.5) {
            for (double fz = 0; fz <= 1; fz += 0.5) {
                double x = Mth.lerp(fx, box.minX() + 0.3, box.maxX() - 0.3);
                double z = Mth.lerp(fz, box.minZ() + 0.3, box.maxZ() - 0.3);
                for (int down = 0; down < best; down++) {
                    if (solid(level, x, box.minY() - 0.1 - down, z)) {
                        best = down;
                        break;
                    }
                }
            }
        }
        return best;
    }

    private static boolean solid(ServerLevel level, double x, double y, double z) {
        BlockPos at = BlockPos.containing(x, y, z);
        // Water and lava count: a ship sets down on them, not on the bed below.
        return level.isLoaded(at) && (!level.getFluidState(at).isEmpty()
                || !level.getBlockState(at).getCollisionShape(level, at).isEmpty());
    }
}
