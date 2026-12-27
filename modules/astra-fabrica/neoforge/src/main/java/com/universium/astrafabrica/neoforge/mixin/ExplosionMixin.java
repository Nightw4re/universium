package com.universium.astrafabrica.neoforge.mixin;

import com.universium.astrafabrica.shield.Blast;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets energy shields keep explosions off what they cover. */
@Mixin(ServerExplosion.class)
abstract class ExplosionMixin {
    @Shadow
    @Final
    private ServerLevel level;
    @Shadow
    @Final
    private Vec3 center;

    @Inject(method = "calculateExplodedPositions", at = @At("RETURN"))
    private void astrafabrica$blocks(CallbackInfoReturnable<List<BlockPos>> result) {
        Blast.blocks(level, center, result.getReturnValue());
    }

    @Redirect(method = "hurtEntities(Ljava/util/List;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;ignoreExplosion(Lnet/minecraft/world/level/Explosion;)Z"))
    private boolean astrafabrica$entities(Entity entity, Explosion explosion) {
        return entity.ignoreExplosion(explosion) || Blast.spares(level, center, entity);
    }
}
