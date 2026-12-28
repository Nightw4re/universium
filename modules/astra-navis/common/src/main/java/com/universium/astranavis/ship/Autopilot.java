package com.universium.astranavis.ship;

import com.universium.astranavis.core.ShipWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Flies a ship by giving the orders a pilot would: holding speed, heading and height, coming to a place, or setting
 * down. It sees the blocks of loaded land only.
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
    private final double height;
    private final double heading;
    private final double speed;
    private final Vec3 target;
    /** The pilot's keys have all been up, so that the next press is meant to take over. */
    private boolean released;
    private int still;
    /** The height that cleared what was last seen ahead, how far it has flown, and how far it keeps that height. */
    private double over = -Double.MAX_VALUE;
    private double flown;
    private double until;

    private Autopilot(Mode mode, double height, double heading, double speed, Vec3 target) {
        this.mode = mode;
        this.height = height;
        this.heading = heading;
        this.speed = speed;
        this.target = target;
    }

    static Autopilot hold(ShipWorld.Pose pose, double heading) {
        return new Autopilot(Mode.HOLD, pose.y(), heading, pose.vx() * Math.sin(heading) + pose.vz() * Math.cos(heading),
                null);
    }

    static Autopilot stop() {
        return new Autopilot(Mode.STOP, 0, 0, 0, null);
    }

    static Autopilot come(Vec3 target, double heading) {
        return new Autopilot(Mode.COME, target.y + 16, heading, 0, target);
    }

    /** Whether the pilot takes over: a key pressed after all had been let go. */
    boolean takenOver(ShipWorld.Input keys) {
        boolean any = keys.forward() != 0 || keys.turn() != 0 || keys.vertical() != 0;
        released |= !any;
        return released && any;
    }

    /** The orders for this tick; null when it is done. */
    ShipWorld.Input steer(ServerLevel level, ShipWorld.Pose pose, ShipWorld.Bounds box, double facing, double brakes) {
        if (mode == Mode.STOP) {
            // Standing for a while: engines that are still running down would push it on again.
            boolean slow = Math.hypot(Math.hypot(pose.vx(), pose.vz()), pose.vy()) < 1
                    && Math.hypot(Math.hypot(pose.spinX(), pose.spinZ()), pose.spinY()) < 0.05;
            still = slow ? still + 1 : 0;
            return still > 40 ? null : ShipWorld.Input.NONE;
        }
        double ahead = pose.vx() * Math.sin(facing) + pose.vz() * Math.cos(facing);
        double reach = Math.max(box.maxX() - box.minX(), box.maxZ() - box.minZ()) / 2;
        double middleX = (box.minX() + box.maxX()) / 2;
        double middleZ = (box.minZ() + box.maxZ()) / 2;
        double below = clearance(level, box);
        if (mode == Mode.LAND) {
            double fall = -Math.clamp(below / 10, 0.15, 0.8);
            still = below < 1.5 && Math.abs(pose.vy()) < 0.2 ? still + 1 : 0;
            return still > 20 ? null : new ShipWorld.Input(Math.clamp(-ahead * 0.5, -1, 1), 0, fall, 0, false, false);
        }
        double course = heading;
        double wanted = speed;
        double level_ = height;
        if (mode == Mode.COME) {
            double dx = target.x - middleX;
            double dz = target.z - middleZ;
            // Down beside who called, not on them.
            double left = Math.hypot(dx, dz) - reach - 4;
            if (left < 2) {
                mode = Mode.LAND;
            }
            course = Math.atan2(dx, dz);
            wanted = Math.clamp(left / 4, 0, 12);
        }
        double off = Math.IEEEremainder(course - facing, Math.PI * 2);
        if (mode == Mode.COME && Math.abs(off) > 0.5) {
            // Turning first: going on would take it away from where it is called.
            wanted = 0;
        }
        flown += Math.hypot(pose.vx(), pose.vz()) / 20;
        if (flown > until) {
            over = -Double.MAX_VALUE;
        }
        double climb = Math.clamp((Math.max(level_, over) - pose.y()) * 0.3, -1, 1);
        double push = Math.clamp((wanted - ahead) * 0.5, -1, 1);
        if (mode == Mode.COME && below < 4) {
            climb = 1;
        }
        // Over a rise higher than the height held, it stays up until the ground drops away again.
        if (below < 4 + Math.max(0, -pose.vy()) * 2) {
            climb = Math.max(climb, 0);
        }
        // What lies ahead, at the bottom, middle and top of the ship, over its width. A heavy ship with weak engines
        // needs a long way to stop, so it looks and brakes from farther.
        double speedAhead = Math.max(0, ahead);
        double stopping = speedAhead * speedAhead / (2 * brakes);
        double far = reach + 6 + Math.max(speedAhead * 3, stopping + speedAhead);
        double near = nearest(level, box, middleX, middleZ, facing, reach, far);
        if (near < far && (wanted > 0 || ahead > 0.5)) {
            climb = 1;
            // Once above it, it is no longer seen but still ahead.
            over = Math.max(over, pose.y() + 1.5);
            until = Math.max(until, flown + near + reach + 4);
            if (near < reach + 3 + Math.max(speedAhead * 1.5, stopping + speedAhead * 0.5)) {
                push = Math.clamp(-ahead, -1, 1);
            }
        }
        return new ShipWorld.Input(push, 0, climb, Math.clamp(off * 1.5, -1, 1), false, false);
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
