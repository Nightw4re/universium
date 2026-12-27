package com.universium.astrafabrica.turret;

import com.universium.astrafabrica.Content;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** A bullet on its way. It is drawn as the item it was; it hurts whom it hits and breaks nothing. */
public class Bullet extends ThrowableItemProjectile {
    private float damage = 8;

    public Bullet(EntityType<? extends Bullet> type, Level level) {
        super(type, level);
    }

    public float damage() {
        return damage;
    }

    void damage(float now) {
        damage = now;
    }

    @Override
    protected Item getDefaultItem() {
        return Content.ironBullet.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.01;
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (level() instanceof ServerLevel server) {
            hit.getEntity().hurtServer(server, damageSources().thrown(this, getOwner()), damage);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 4, 0.05, 0.05, 0.05, 0.01);
            discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putFloat("damage", damage);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        damage = input.getFloatOr("damage", 8);
    }
}
