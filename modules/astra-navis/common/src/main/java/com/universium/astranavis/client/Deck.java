package com.universium.astranavis.client;

import com.universium.astranavis.ship.Hull;
import com.universium.astranavis.ship.ShipEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Standing and walking on a ship, for the player of this client: the ship takes them along, and its blocks stop them.
 * The collision is worked out in the ship's grid with the player upright in it and gravity straight down the grid,
 * which holds for a deck that is about level.
 */
public final class Deck {
    private static ShipEntity ship;
    private static Vec3 origin;
    private static Quaternionf turn;
    /** Whether the player sat at a helm in the last tick. */
    private static boolean seated;
    /** Where in the grid the player last stood, and whether they sit at a turret since. */
    private static Vec3 stood;
    private static boolean gunning;

    private Deck() {
    }

    private static boolean loose(Player player) {
        return player.isPassenger() || player.isSpectator() || player.noPhysics;
    }

    /** Whether there is a block of a ship in the grid within reach of a player at {@code local}. */
    private static boolean near(ShipEntity found, Vec3 local, int below) {
        BlockPos feet = BlockPos.containing(local);
        for (BlockPos at : BlockPos.betweenClosed(feet.offset(-1, -below, -1), feet.offset(1, 2, 1))) {
            if (found.blocks().containsKey(at)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether the ship takes a player at {@code local} along: one standing or jumping above its deck, one who flies
     * only when just above it.
     */
    private static boolean aboard(ShipEntity found, Player player, Vec3 local) {
        return player.getAbilities().flying ? near(found, local, 1) : found.over(local);
    }

    private static ShipEntity under(Player player) {
        for (ShipEntity found : player.level().getEntitiesOfClass(ShipEntity.class,
                player.getBoundingBox().inflate(96))) {
            if (aboard(found, player, found.toShip(player.position()))) {
                return found;
            }
        }
        // Beside a ship, or under it: not taken along, but its blocks still stop them.
        for (ShipEntity found : player.level().getEntitiesOfClass(ShipEntity.class,
                player.getBoundingBox().inflate(96))) {
            if (near(found, found.toShip(player.position()), 1)) {
                return found;
            }
        }
        return null;
    }

    /** The ship the player of this client stands on or right beside, or null. */
    static ShipEntity aboardShip() {
        return ship;
    }

    /** Where a player is in the grid of the ship they stand on, as it was when they were last carried. */
    public static Vec3 on(Player player) {
        return ship == null ? null : ship.toShip(player.position(), origin, turn);
    }

    /** Before the player moves: whoever stands on a ship goes where the ship went since the last tick. */
    public static void carry(Player player) {
        if (player.getVehicle() instanceof ShipEntity ridden) {
            // Kept track of while seated, so that the ship has them from the moment they stand up.
            ship = ridden;
            origin = ridden.position();
            turn = ridden.turning();
            seated = true;
            return;
        }
        if (player.getRootVehicle() instanceof ShipEntity ridden) {
            // On a cushion: they stand up where it is, and are carried from there.
            ship = ridden;
            origin = ridden.position();
            turn = ridden.turning();
            seated = false;
            gunning = player.getVehicle() instanceof ArmorStand;
            return;
        }
        if (loose(player)) {
            ship = null;
            seated = false;
            return;
        }
        if (seated) {
            seated = false;
            if (ship != null && !ship.isRemoved() && ship.level() == player.level()) {
                // By where this client has the ship: the server, which is ahead, would put them off a fast one.
                Vec3 to = ship.toWorld(ship.standUp(), ship.position(), ship.turning());
                player.setPos(to.x, to.y, to.z);
                player.setDeltaMovement(Vec3.ZERO);
                origin = ship.position();
                turn = ship.turning();
                return;
            }
        }
        if (gunning) {
            gunning = false;
            // Off the turret, back to where they got on, by where this client has the ship.
            if (ship != null && !ship.isRemoved() && ship.level() == player.level() && stood != null
                    && ship.over(stood)) {
                Vec3 to = ship.toWorld(stood, ship.position(), ship.turning());
                player.setPos(to.x, to.y + 0.05, to.z);
                player.setDeltaMovement(Vec3.ZERO);
                origin = ship.position();
                turn = ship.turning();
                return;
            }
        }
        if (ship != null && !ship.isRemoved() && ship.level() == player.level()) {
            Vec3 local = ship.toShip(player.position(), origin, turn);
            if (aboard(ship, player, local)) {
                Vec3 to = ship.toWorld(local, ship.position(), ship.turning());
                player.setPos(to.x, to.y, to.z);
                player.setYRot(player.getYRot() - (float) Math.toDegrees(yaw(ship.turning()) - yaw(turn)));
            }
        }
        ship = under(player);
        if (ship != null) {
            origin = ship.position();
            turn = ship.turning();
            stood = ship.toShip(player.position());
        }
    }

    /** What is left of a movement once the blocks of the ship have stopped it. */
    public static Vec3 collide(Player player, Vec3 movement) {
        return loose(player) || ship == null || ship.isRemoved() ? movement : Hull.collide(ship, player, movement);
    }

    /**
     * The same for what else this client moves, such as items lying on a deck: the server holds them on the ship, so
     * a client that let them fall through would show them jumping up and down.
     */
    public static Vec3 others(Entity entity, Vec3 movement) {
        if (entity instanceof Player || entity instanceof ShipEntity || entity instanceof Projectile
                || entity.isPassenger() || entity.noPhysics) {
            return movement;
        }
        for (ShipEntity found : entity.level().getEntitiesOfClass(ShipEntity.class,
                entity.getBoundingBox().inflate(96))) {
            if (found.position().distanceTo(entity.position()) < found.radius() * 2 + 4) {
                movement = Hull.collide(found, entity, movement);
            }
        }
        return movement;
    }

    /** The angle about the upward axis, from south towards east. */
    private static double yaw(Quaternionf turn) {
        return Hull.yaw(turn);
    }
}
