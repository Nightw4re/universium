package com.universium.astranavis.ship;

import com.universium.astranavis.block.AmmoStoreBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;

/**
 * What the cannons of the ships shoot: a cannon sends a fireball for a firework rocket, an arrow cannon an arrow.
 * Both are the game's own projectiles, taken from the ammunition stores of the ship.
 */
final class Guns {
    /** Marks a shot with the ship it came from, which it passes unharmed. */
    static final String FROM = "astranavis_from_";
    /** Marks a fireball with the strength of its blast. */
    static final String BLAST = "astranavis_blast_";

    /** A fireball whose rocket had stars: they are shown where it ends. */
    private record Starred(LargeFireball ball, List<Integer> colors) {
    }

    private final List<Starred> starred = new ArrayList<>();

    /** The first ammunition of this kind aboard, or null. */
    static ItemStack ammunition(ServerLevel shipyard, BlockPos plot, List<BlockPos> cells, boolean arrows) {
        for (BlockPos local : cells) {
            if (shipyard.getBlockEntity(plot.offset(local)) instanceof AmmoStoreBlockEntity store) {
                for (int slot = 0; slot < store.getContainerSize(); slot++) {
                    ItemStack stack = store.getItem(slot);
                    if (arrows ? stack.is(ItemTags.ARROWS) : stack.is(Items.FIREWORK_ROCKET)) {
                        store.setChanged();
                        return stack;
                    }
                }
            }
        }
        return null;
    }

    /** How much is aboard: rockets of flight 1, 2 and 3 or more, then arrows. */
    static int[] stock(ServerLevel shipyard, BlockPos plot, List<BlockPos> cells) {
        int[] stock = new int[4];
        for (BlockPos local : cells) {
            if (shipyard.getBlockEntity(plot.offset(local)) instanceof AmmoStoreBlockEntity store) {
                for (int slot = 0; slot < store.getContainerSize(); slot++) {
                    ItemStack stack = store.getItem(slot);
                    if (stack.is(ItemTags.ARROWS)) {
                        stock[3] += stack.getCount();
                    } else if (stack.is(Items.FIREWORK_ROCKET)) {
                        stock[flight(stack) - 1] += stack.getCount();
                    }
                }
            }
        }
        return stock;
    }

    private static int flight(ItemStack rocket) {
        return Math.max(1, Math.min(3,
                rocket.getOrDefault(DataComponents.FIREWORKS, new Fireworks(1, List.of())).flightDuration()));
    }

    /**
     * Shoots one of {@code ammunition}, taking it, from {@code from} towards {@code way}. The speed of the ship, in
     * blocks a tick, goes into the shot.
     */
    void shoot(ServerLevel level, int ship, ServerPlayer pilot, ItemStack ammunition, Vec3 from, Vec3 way,
               Vec3 speed) {
        ItemStack one = ammunition.split(1);
        Projectile shot;
        if (one.is(Items.FIREWORK_ROCKET)) {
            Fireworks rocket = one.getOrDefault(DataComponents.FIREWORKS, new Fireworks(1, List.of()));
            // Flight 1 to 3 is a blast of 2 to 4.
            int power = 1 + Math.max(1, Math.min(3, rocket.flightDuration()));
            LargeFireball ball = pilot == null ? new LargeFireball(
                    net.minecraft.world.entity.EntityTypes.FIREBALL, level)
                    : new LargeFireball(level, pilot, way, power);
            ball.setPos(from);
            ball.setDeltaMovement(way.scale(0.5).add(speed));
            ball.addTag(BLAST + power);
            List<Integer> colors = rocket.explosions().stream()
                    .flatMap(star -> star.colors().intStream().boxed()).toList();
            if (!colors.isEmpty()) {
                starred.add(new Starred(ball, colors));
            }
            shot = ball;
            level.playSound(null, from.x, from.y, from.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 2.0F, 0.8F);
        } else {
            Projectile arrow = ((ProjectileItem) one.getItem()).asProjectile(level, from, one, Direction.getApproximateNearest(way));
            arrow.setDeltaMovement(way.scale(3).add(speed));
            if (arrow instanceof AbstractArrow flying) {
                flying.pickup = AbstractArrow.Pickup.ALLOWED;
            }
            if (pilot != null) {
                arrow.setOwner(pilot);
            }
            shot = arrow;
            level.playSound(null, from.x, from.y, from.z, SoundEvents.ARROW_SHOOT, SoundSource.BLOCKS, 2.0F, 1.0F);
        }
        shot.addTag(FROM + ship);
        level.addFreshEntity(shot);
    }

    /** The number behind a mark of a shot, or {@code none}. */
    static int marked(Projectile shot, String mark, int none) {
        return shot.entityTags().stream().filter(tag -> tag.startsWith(mark))
                .mapToInt(tag -> Integer.parseInt(tag.substring(mark.length()))).findFirst().orElse(none);
    }

    void tick() {
        starred.removeIf(one -> {
            if (!one.ball().isRemoved()) {
                return false;
            }
            ServerLevel level = (ServerLevel) one.ball().level();
            for (int color : one.colors()) {
                level.sendParticles(new DustParticleOptions(color, 2.0F), one.ball().getX(), one.ball().getY(),
                        one.ball().getZ(), 40, 1.5, 1.5, 1.5, 0);
            }
            return true;
        });
    }
}
