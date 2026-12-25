package com.universium.astranavis.ship;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The blocks of a flying ship as something that stops what moves. The collision is worked out in the ship's grid with
 * the mover upright in it and gravity straight down the grid, which holds for a deck that is about level.
 */
public final class Hull {
    private static final double STEP = 0.6;
    /**
     * The mover is this much narrower here. Turning into the grid and back leaves them a hair inside a wall they
     * stopped at, and a shape already overlapped stops nothing.
     */
    private static final double SLACK = 1.0E-3;

    private Hull() {
    }

    /** The angle about the upward axis, from south towards east. */
    public static double yaw(Quaternionf turn) {
        Vector3f ahead = turn.transform(new Vector3f(0, 0, 1));
        return Math.atan2(ahead.x, ahead.z);
    }

    /** What is left of a movement once the blocks of the ship have stopped it. */
    public static Vec3 collide(ShipEntity ship, Entity player, Vec3 movement) {
        Quaternionf now = ship.turning();
        Vec3 feet = ship.toShip(player.position(), ship.position(), now);
        double half = player.getBbWidth() / 2.0 - SLACK;
        AABB box = new AABB(feet.x - half, feet.y, feet.z - half, feet.x + half, feet.y + player.getBbHeight(),
                feet.z + half);
        // Movement turns with the ship only about the upward axis. Down stays down: tilted into the grid, the pull of
        // gravity would slide whoever stands on a deck that is not quite level, which no floor of the game does.
        Quaterniond into = new Quaterniond().rotationY(yaw(now));
        Vector3d turned = into.conjugate(new Quaterniond()).transform(new Vector3d(movement.x, movement.y, movement.z));
        Vec3 wanted = new Vec3(turned.x, turned.y, turned.z);
        List<VoxelShape> shapes = shapes(ship, box.expandTowards(wanted).inflate(1));
        if (shapes.isEmpty()) {
            return movement;
        }
        // Sunk a little into the deck, such as when a ship comes up under the feet: stand on it.
        double lift = 0;
        // Also by a hair, as rounding leaves it on a ship that climbs: a shape already overlapped stops nothing.
        for (VoxelShape shape : shapes) {
            AABB solid = shape.bounds();
            if (solid.intersects(box.deflate(1.0E-4, 0.0, 1.0E-4)) && solid.maxY - box.minY <= STEP) {
                lift = Math.max(lift, solid.maxY - box.minY);
            }
        }
        box = box.move(0, lift, 0);
        Vec3 done = stopped(wanted, box, shapes);
        boolean blocked = Math.abs(done.x - wanted.x) > 1.0E-6 || Math.abs(done.z - wanted.z) > 1.0E-6;
        if (blocked && (player.onGround() || (wanted.y < 0 && done.y != wanted.y))) {
            Vec3 up = stopped(new Vec3(0, STEP, 0), box, shapes);
            Vec3 along = stopped(new Vec3(wanted.x, 0, wanted.z), box.move(up), shapes);
            Vec3 down = stopped(new Vec3(0, -up.y, 0), box.move(up).move(along), shapes);
            if (along.horizontalDistanceSqr() > done.horizontalDistanceSqr() + 1.0E-7) {
                done = new Vec3(along.x, up.y + down.y, along.z);
            }
        }
        done = done.add(0, lift, 0);
        if (lift == 0 && done.distanceToSqr(wanted) < 1.0E-10) {
            // Untouched: given back as it came, so that turning it twice does not read as having hit something.
            return movement;
        }
        Vector3d back = into.transform(new Vector3d(done.x, done.y, done.z));
        return new Vec3(back.x, back.y, back.z);
    }

    private static List<VoxelShape> shapes(ShipEntity ship, AABB around) {
        List<VoxelShape> shapes = new ArrayList<>();
        BlockPos.betweenClosed(BlockPos.containing(around.minX, around.minY, around.minZ),
                BlockPos.containing(around.maxX, around.maxY, around.maxZ)).forEach(at -> {
            BlockState state = ship.blocks().get(at);
            if (state != null) {
                VoxelShape shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                if (!shape.isEmpty()) {
                    shape.toAabbs().forEach(part -> shapes.add(Shapes.create(part.move(at))));
                }
            }
        });
        return shapes;
    }

    /** Up and down first, then along, as the game does it. */
    private static Vec3 stopped(Vec3 movement, AABB box, List<VoxelShape> shapes) {
        double y = Shapes.collide(net.minecraft.core.Direction.Axis.Y, box, shapes, movement.y);
        box = box.move(0, y, 0);
        double x = Shapes.collide(net.minecraft.core.Direction.Axis.X, box, shapes, movement.x);
        box = box.move(x, 0, 0);
        double z = Shapes.collide(net.minecraft.core.Direction.Axis.Z, box, shapes, movement.z);
        return new Vec3(x, y, z);
    }
}
