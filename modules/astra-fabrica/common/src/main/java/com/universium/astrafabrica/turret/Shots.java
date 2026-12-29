package com.universium.astrafabrica.turret;

import com.universium.astrafabrica.Content;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import java.util.List;

/**
 * What a cannon shoots, of a turret or of a ship: a fireball for a firework rocket or a fire charge, a bullet for a
 * bullet, an arrow for an arrow.
 */
public final class Shots {
    /** A fire charge hits harder than the longest rocket. */
    private static final int CHARGE = 5;
    /** However long a row, a blast is no wider than this. */
    private static final int STRONGEST = 32;

    /** Blocks a tick a bullet flies. */
    private static final float SPEED = 4;

    private Shots() {
    }

    /** How strong the blast of a rocket is: flight 1 to 3 gives 2 to 4. */
    public static int power(ItemStack rocket) {
        if (rocket.is(Items.FIRE_CHARGE)) {
            return CHARGE;
        }
        Fireworks fireworks = rocket.getOrDefault(DataComponents.FIREWORKS, new Fireworks(1, List.of()));
        return 1 + Math.max(1, Math.min(3, fireworks.flightDuration()));
    }

    /**
     * The projectile of one piece of ammunition, on its way from a place but not yet in the level. {@code way} is of
     * length one; who fired, if anybody, owns it.
     */
    public static Projectile make(ServerLevel level, @Nullable Player by, ItemStack one, Vec3 from, Vec3 way) {
        return make(level, by, one, from, way, 1);
    }

    /** The same of a row of cannons: {@code times} as strong. */
    public static Projectile make(ServerLevel level, @Nullable Player by, ItemStack one, Vec3 from, Vec3 way,
                                  int times) {
        if (one.is(Items.FIREWORK_ROCKET) || one.is(Items.FIRE_CHARGE)) {
            LargeFireball ball = by == null ? new LargeFireball(EntityTypes.FIREBALL, level)
                    : new LargeFireball(level, by, way, Math.min(STRONGEST, power(one) * times));
            ball.setPos(from);
            ball.setDeltaMovement(way.scale(0.5));
            level.playSound(null, from.x, from.y, from.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 2.0F, 0.8F);
            return ball;
        }
        if (one.getItem() instanceof BulletItem round) {
            Bullet bullet = new Bullet(Content.bullet.get(), level);
            bullet.setItem(one.copyWithCount(1));
            bullet.damage(round.damage() * times);
            bullet.setPos(from);
            bullet.shoot(way.x, way.y, way.z, SPEED, 0);
            if (by != null) {
                bullet.setOwner(by);
            }
            level.playSound(null, from.x, from.y, from.z, Content.bulletShot.get(), SoundSource.BLOCKS, 3.0F,
                    0.95F + level.getRandom().nextFloat() * 0.1F);
            return bullet;
        }
        Projectile arrow = ((ProjectileItem) one.getItem()).asProjectile(level, from, one,
                Direction.getApproximateNearest(way));
        // Shooting it also turns it the way it flies; setting its movement alone would leave it lying sideways.
        arrow.shoot(way.x, way.y, way.z, 3, 0);
        if (arrow instanceof AbstractArrow flying) {
            flying.pickup = AbstractArrow.Pickup.ALLOWED;
            flying.setBaseDamage(2.0 * times);
        }
        if (by != null) {
            arrow.setOwner(by);
        }
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ARROW_SHOOT, SoundSource.BLOCKS, 2.0F, 1.0F);
        return arrow;
    }
}
