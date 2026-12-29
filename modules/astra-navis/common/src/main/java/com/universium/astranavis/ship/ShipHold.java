package com.universium.astranavis.ship;

import com.universium.astrafabrica.shield.ShieldBlock;
import com.universium.astranavis.Content;
import com.universium.astranavis.core.ShipWorld;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * A shield aboard that is set to keep creatures or players out does so around the whole ship, on the ball its sparks
 * are drawn on. Who crosses it, on their own feet or because the ship came at them, is thrown back.
 */
final class ShipHold {
    /** Where each one near a ship was a tick ago, as the ship sees it. */
    private final Map<ShipEntity, Map<Entity, Vec3>> were = new WeakHashMap<>();

    private final ShipWorld.Library physics;

    ShipHold(ShipWorld.Library physics) {
        this.physics = physics;
    }

    void tick(ShipEntity ship) {
        boolean players = false;
        boolean creatures = false;
        boolean in = false;
        boolean out = false;
        for (ShipBlocks.Part part : ship.parts()) {
            BlockState state = part.state();
            if (state.is(Content.projector.get())) {
                creatures = in = out = true;
                continue;
            }
            if (!(state.getBlock() instanceof ShieldBlock)
                    || state.getValue(ShieldBlock.KEEPS) == ShieldBlock.Keeps.SHOTS) {
                continue;
            }
            creatures = true;
            players |= state.getValue(ShieldBlock.KEEPS) == ShieldBlock.Keeps.PLAYERS;
            in |= state.getValue(ShieldBlock.STOPS) != ShieldBlock.Stops.OUT;
            out |= state.getValue(ShieldBlock.STOPS) != ShieldBlock.Stops.IN;
        }
        // Spent or without power it lets everything through.
        if (!creatures || ship.shield() <= 0) {
            were.remove(ship);
            return;
        }
        ServerLevel level = (ServerLevel) ship.level();
        double radius = ship.radius() + 1;
        Vec3 middle = ship.middle();
        Map<Entity, Vec3> before = were.computeIfAbsent(ship, key -> new WeakHashMap<>());
        AABB around = new AABB(ship.toWorld(middle, ship.position(), ship.turning()),
                ship.toWorld(middle, ship.position(), ship.turning())).inflate(radius + 8);
        for (Entity entity : level.getEntities(ship, around)) {
            if (!held(entity, players)) {
                continue;
            }
            Vec3 half = new Vec3(0, entity.getBbHeight() / 2, 0);
            Vec3 now = ship.toShip(entity.position().add(half));
            Vec3 last = before.put(entity, now);
            if (last == null || !physics.crossed(numbers(last), numbers(now), numbers(middle), radius, in, out)) {
                continue;
            }
            before.put(entity, last);
            Vec3 back = ship.toWorld(last, ship.position(), ship.turning()).subtract(half);
            Vec3 away = back.subtract(entity.position()).normalize();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, entity.getX(), entity.getY() + half.y,
                    entity.getZ(), 10, 0.2, 0.2, 0.2, 0.1);
            if (entity instanceof ServerPlayer player) {
                player.connection.teleport(back.x, back.y, back.z, player.getYRot(), player.getXRot());
            } else {
                entity.setPos(back.x, back.y, back.z);
                entity.syncPosition = true;
            }
            if (entity instanceof LivingEntity being) {
                being.hurtServer(level, level.damageSources().magic(), 1);
            }
            entity.setDeltaMovement(away.x * 0.9, Math.max(0.35, away.y * 0.9), away.z * 0.9);
            entity.syncVelocity = true;
        }
    }

    private static double[] numbers(Vec3 at) {
        return new double[]{at.x, at.y, at.z};
    }

    /** As on the ground: shots are another matter, and who sits on something goes by what carries them. */
    private static boolean held(Entity entity, boolean players) {
        if (entity instanceof ShipEntity || entity instanceof Projectile || entity.isSpectator()
                || entity.isPassenger() || entity instanceof ArmorStand) {
            return false;
        }
        if (players) {
            return entity instanceof LivingEntity || entity.isPushable();
        }
        return !(entity instanceof Player) && entity instanceof LivingEntity
                && entity.getPassengers().stream().noneMatch(rider -> rider instanceof Player);
    }
}
