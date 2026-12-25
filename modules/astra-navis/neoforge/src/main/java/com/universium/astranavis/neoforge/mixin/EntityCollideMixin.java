package com.universium.astranavis.neoforge.mixin;

import com.universium.astranavis.ship.Shipyard;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets the blocks of a flying ship stop what a server moves, after the world has had its say. */
@Mixin(Entity.class)
abstract class EntityCollideMixin {
    @Inject(method = "collide", at = @At("RETURN"), cancellable = true)
    private void astranavis$hull(Vec3 movement, CallbackInfoReturnable<Vec3> result) {
        Entity self = (Entity) (Object) this;
        if (!self.level().isClientSide()) {
            result.setReturnValue(Shipyard.collide(self, result.getReturnValue()));
        }
    }
}
