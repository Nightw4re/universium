package com.universium.astraporta.connection;

import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Settings;
import com.universium.astraporta.core.geometry.GateShape;
import com.universium.astraporta.core.geometry.Passage;
import com.universium.astraporta.core.geometry.Vec;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRegistry;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What goes through the origin opening, or bounces off the shield in front of it. */
final class Transit {
    /** Further than anything moves in one tick. */
    private static final int REACH = 10;
    private static final int IMPACT_PAUSE = 10;
    /** Datapacks list here what may not pass a gate. */
    private static final TagKey<EntityType<?>> NO_TRAVEL = TagKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "no_travel"));

    private Transit() {
    }

    static void tick(Connections connections, Session session, GateRecord origin, GateRecord destination,
                     ServerLevel from, ServerLevel to, long now) {
        GateShape shape = session.originShape;
        var low = shape.plane().vec(shape.uMin(), shape.vMin(), shape.w());
        var high = shape.plane().vec(shape.uMin() + shape.width(), shape.vMin() + shape.height(), shape.w() + 1);
        AABB near = new AABB(low.x(), low.y(), low.z(), high.x(), high.y(), high.z()).inflate(REACH);
        List<Entity> entities = from.getEntities((Entity) null, near, Transit::travels);
        Set<UUID> present = new HashSet<>();
        for (Entity entity : entities) {
            // An earlier one may have taken it along.
            if (entity.isRemoved() || entity.isPassenger() || entity.level() != from) {
                continue;
            }
            present.add(entity.getUUID());
            Vec current = vec(entity.getBoundingBox().getCenter());
            Vec previous = session.last.put(entity.getUUID(), current);
            if (previous == null) {
                previous = current.add(lastStep(entity));
            }
            Optional<Passage.Crossing> crossing = Passage.crossing(shape, previous, current);
            if (crossing.isEmpty() || origin.entrySide != 0 && origin.entrySide != crossing.get().sign()) {
                continue;
            }
            session.last.remove(entity.getUUID());
            if (connections.shieldRaised(session)) {
                impact(session, destination, from, entity, previous, current, crossing.get(), now);
            } else if (!teleport(session, destination, from, to, entity, previous, current, crossing.get(), now)) {
                push(entity, previous, current, shape, crossing.get().sign(), 0.3);
                message(entity, "astraporta.fail.no_room");
            }
        }
        session.last.keySet().retainAll(present);
    }

    /**
     * From the current position back to the one before the last tick. An entity that has not ticked yet has no old
     * position, only zeros, which would draw a path from the middle of the world.
     */
    private static Vec lastStep(Entity entity) {
        Vec step = new Vec(entity.xOld - entity.getX(), entity.yOld - entity.getY(), entity.zOld - entity.getZ());
        return entity.tickCount == 0 || step.dot(step) > REACH * REACH ? new Vec(0, 0, 0) : step;
    }

    private static boolean travels(Entity entity) {
        return !entity.isSpectator() && !entity.isPassenger() && entity.isAlive()
                && !(entity instanceof Display) && !(entity instanceof Marker) && !(entity instanceof Interaction)
                && !(entity instanceof HangingEntity)
                // The dragon must not leave its fight, and a part of it alone would become a second dragon.
                && !(entity instanceof EnderDragon) && !(entity instanceof EnderDragonPart) && !entity.getType().builtInRegistryHolder().is(NO_TRAVEL)
                && AstraPorta.platform().mayTravel(entity);
    }

    /** The velocity of a player is known to the client alone, so it is taken from the path. */
    private static Vec velocity(Entity entity, Vec previous, Vec current) {
        return entity instanceof ServerPlayer || entity.getFirstPassenger() instanceof ServerPlayer
                ? current.add(previous.scale(-1)) : vec(entity.getDeltaMovement());
    }

    private static boolean teleport(Session session, GateRecord destination, ServerLevel from, ServerLevel to,
                                    Entity entity, Vec previous, Vec current, Passage.Crossing crossing, long now) {
        List<Entity> group = Stream.concat(Stream.of(entity),
                java.util.stream.StreamSupport.stream(entity.getIndirectPassengers().spliterator(), false)).toList();
        // The box, not the nominal size: a craft of another mod may have a hull far larger than its type says. Riders
        // count by their width alone, because they follow their vehicle only on its next tick.
        AABB body = entity.getBoundingBox();
        double half = Math.max(Math.max(body.maxX - entity.getX(), entity.getX() - body.minX),
                Math.max(body.maxZ - entity.getZ(), entity.getZ() - body.minZ));
        double width = Math.max(2 * half, group.stream().mapToDouble(Entity::getBbWidth).max().orElse(0));
        double height = group.stream().mapToDouble(e -> e.getBoundingBox().maxY).max().orElse(0) - body.minY;
        // How far the body reaches under the position, as a hull reaches under its helm.
        double below = entity.getY() - body.minY;
        GateShape in = session.originShape;
        GateShape out = session.destinationShape;
        Passage.Basis enter = Passage.Basis.of(in.plane(), crossing.sign());
        Passage.Basis leave = Passage.Basis.of(out.plane(), destination.exitSide);
        Vec feet = crossing.point().add(vec(entity.position()).add(current.scale(-1))).add(new Vec(0, -below, 0));
        Optional<Vec> exit = Passage.exit(out, destination.exitSide, Passage.relative(in, enter, feet, height),
                width, height, at -> {
                    AABB box = new AABB(at.x() - width / 2, at.y(), at.z() - width / 2,
                            at.x() + width / 2, at.y() + height, at.z() + width / 2);
                    return to.noCollision((Entity) null, box) && to.getWorldBorder().isWithinBounds(box);
                });
        if (exit.isEmpty()) {
            return false;
        }
        Vec velocity = enter.carry(velocity(entity, previous, current), leave);
        Vec look = enter.carry(vec(entity.getLookAngle()), leave);
        float yaw = Math.abs(look.x()) + Math.abs(look.z()) < 1.0E-4 ? entity.getYRot()
                : (float) Math.toDegrees(Math.atan2(-look.x(), look.z()));
        float pitch = (float) -Math.toDegrees(Math.asin(Math.clamp(look.y(), -1, 1)));
        boolean real = group.stream()
                .anyMatch(e -> e instanceof ServerPlayer player && AstraPorta.platform().isRealPlayer(player));
        Entity arrived = entity.teleport(new TeleportTransition(to, vec3(exit.get().add(new Vec(0, below, 0))), vec3(velocity), yaw, pitch,
                TeleportTransition.DO_NOTHING));
        if (arrived == null) {
            return false;
        }
        arrived.needsSync = true;
        arrived.syncVelocity = true;
        session.link.transit(now, real);
        for (Entity traveller : group) {
            if (traveller instanceof ServerPlayer player && AstraPorta.platform().isRealPlayer(player)) {
                GateRegistry.get(to.getServer()).remember(player.getUUID(), session.origin);
            }
        }
        from.playSound(null, vec3(crossing.point()).x, crossing.point().y(), crossing.point().z(),
                SoundEvents.PORTAL_TRAVEL, SoundSource.BLOCKS, 0.2F, 2.0F);
        return true;
    }

    private static void impact(Session session, GateRecord destination, ServerLevel level, Entity entity,
                               Vec previous, Vec current, Passage.Crossing crossing, long now) {
        Settings settings = AstraPorta.settings();
        Vec velocity = velocity(entity, previous, current);
        Long last = session.impacts.get(entity.getUUID());
        if (last == null || now - last >= IMPACT_PAUSE) {
            session.impacts.put(entity.getUUID(), now);
            AABB box = entity.getBoundingBox();
            double weight = (1 + box.getXsize() * box.getYsize() * box.getZsize()) * (1 + velocity.length());
            if (!destination.shield.take(Math.round(settings.shieldImpact() * weight))) {
                destination.shield.set(0);
            }
            destination.changed();
            Vec at = crossing.point();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x(), at.y(), at.z(), 30, 0.3, 0.3, 0.3, 0.4);
            wave(level, at, session.originShape);
            level.playSound(null, at.x(), at.y(), at.z(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS,
                    1.0F, 0.5F);
        }
        push(entity, previous, current, session.originShape, crossing.sign(), settings.repelStrength());
    }

    /** A ring of sparks running outwards in the plane of the gate from where it was hit. */
    private static void wave(ServerLevel level, Vec at, GateShape gate) {
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * i / 12;
            Vec out = gate.plane().vec(Math.cos(angle), Math.sin(angle), 0);
            // A count of zero makes one particle that flies the given way.
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x(), at.y(), at.z(), 0, out.x(), out.y(), out.z(), 0.8);
        }
    }

    /** Puts the entity back before the plane and sends it away from it. It takes no damage. */
    private static void push(Entity entity, Vec previous, Vec current, GateShape gate, int sign, double strength) {
        Vec velocity = velocity(entity, previous, current);
        Vec normal = gate.plane().vec(0, 0, sign);
        Vec back = velocity.add(normal.scale(-2 * Math.max(velocity.dot(normal), 0))).scale(strength)
                .add(normal.scale(-strength / 2));
        Vec feet = previous.add(vec(entity.position()).add(current.scale(-1)));
        entity.teleportTo(feet.x(), feet.y(), feet.z());
        entity.setDeltaMovement(vec3(back));
        entity.needsSync = true;
        // Sent to the entity's own client too; a player moves by their own velocity.
        entity.syncVelocity = true;
    }

    private static void message(Entity entity, String key) {
        if (entity instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable(key));
        }
    }

    private static Vec vec(Vec3 v) {
        return new Vec(v.x, v.y, v.z);
    }

    private static Vec3 vec3(Vec v) {
        return new Vec3(v.x(), v.y(), v.z());
    }
}
