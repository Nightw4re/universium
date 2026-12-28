package com.universium.additum;

import com.mojang.logging.LogUtils;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/** Gives off the particles of definitions. Client only. */
final class Particles {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> UNKNOWN = new HashSet<>();
    private static final double SEEN = 48;
    /** Of all objects together, in one tick. */
    private static final int BUDGET = 200;
    private static int left = BUDGET;

    static void nextTick() {
        left = BUDGET;
    }

    static void emit(List<Emitter> emitters, Vec3 origin, double yaw, boolean moving) {
        if (emitters.isEmpty()) return;
        Minecraft minecraft = Minecraft.getInstance();
        var camera = minecraft.getCameraEntity();
        ParticleStatus setting = minecraft.options.particles().get();
        if (minecraft.level == null || camera == null || setting == ParticleStatus.MINIMAL
                || camera.position().distanceToSqr(origin) > SEEN * SEEN) {
            return;
        }
        float share = setting == ParticleStatus.DECREASED ? 0.5f : 1;
        var random = ThreadLocalRandom.current();
        for (Emitter e : emitters) {
            if (!e.wanted(moving)) continue;
            ParticleOptions options = options(e);
            if (options == null) continue;
            double[] offset = Emitter.turn(e.offset, yaw);
            double[] velocity = Emitter.turn(e.velocity, yaw);
            for (int i = Emitter.due(e.rate * share, minecraft.level.getGameTime()); i > 0 && left > 0; i--, left--) {
                Vec3 at = origin.add(offset[0], offset[1], offset[2]).add(ball(random).scale(e.spread));
                var particle = minecraft.particleEngine.createParticle(options, at.x, at.y, at.z, 0, 0, 0);
                if (particle == null) continue;
                Vec3 out = e.outward == 0 ? Vec3.ZERO : ball(random).normalize().scale(e.outward);
                particle.setParticleSpeed((velocity[0] + out.x) / 20, (velocity[1] + out.y) / 20,
                        (velocity[2] + out.z) / 20);
                if (e.lifetime > 0) particle.setLifetime(Math.max(1, Math.round(e.lifetime * 20)));
                // Dust is made in its colour and size already.
                if (options instanceof DustParticleOptions) continue;
                if (e.size != 1) particle.scale(e.size);
                if (e.color != null && particle instanceof SingleQuadParticle quad) {
                    int rgb = rgb(e.color);
                    quad.setColor((rgb >> 16) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
                }
            }
        }
    }

    /** The particles of a worn piece come from the height of the body part it covers. */
    static void worn(AbstractClientPlayer player, EquipmentSlot slot, List<Emitter> emitters) {
        Minecraft minecraft = Minecraft.getInstance();
        // In front of the own eyes they would only be in the way.
        if (slot == EquipmentSlot.HEAD && player == minecraft.player && minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        double height = switch (slot) {
            case HEAD -> player.getEyeHeight();
            case CHEST -> player.getBbHeight() * 0.65;
            case LEGS -> player.getBbHeight() * 0.4;
            default -> 0.05;
        };
        boolean moving = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo) > 0.02;
        // An entity turns the other way round than a model.
        emit(emitters, player.position().add(0, height, 0), -player.yBodyRot, moving);
    }

    private static ParticleOptions options(Emitter e) {
        if (e.type.equals("minecraft:dust")) {
            return new DustParticleOptions(e.color == null ? 0xffffff : rgb(e.color), e.size);
        }
        var type = BuiltInRegistries.PARTICLE_TYPE.getOptional(Identifier.parse(e.type)).orElse(null);
        // Others need settings of their own, such as a block; those are left out.
        if (type instanceof SimpleParticleType simple) return simple;
        if (UNKNOWN.add(e.type)) LOG.warn("Additum: there is no particle {} that can be used", e.type);
        return null;
    }

    private static int rgb(String color) {
        return Integer.parseInt(color.substring(1), 16);
    }

    /** A random point of the ball with radius 1. */
    private static Vec3 ball(ThreadLocalRandom random) {
        while (true) {
            Vec3 v = new Vec3(random.nextDouble(-1, 1), random.nextDouble(-1, 1), random.nextDouble(-1, 1));
            if (v.lengthSqr() <= 1) return v;
        }
    }
}
