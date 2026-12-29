package com.universium.astranavis.neoforge.mixin;

import com.universium.astranavis.ship.Shipyard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets explosions reach the blocks of flying ships, which are not in the world. */
@Mixin(ServerExplosion.class)
abstract class ExplosionMixin {
    @Shadow
    @Final
    private ServerLevel level;
    @Shadow
    @Final
    private Vec3 center;
    @Shadow
    @Final
    private float radius;

    @Inject(method = "explode", at = @At("HEAD"))
    private void astranavis$ships(CallbackInfoReturnable<Integer> result) {
        Shipyard.explosion(level, center, radius);
    }
}
