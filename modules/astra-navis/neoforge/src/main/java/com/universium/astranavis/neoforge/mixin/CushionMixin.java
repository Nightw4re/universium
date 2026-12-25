package com.universium.astranavis.neoforge.mixin;

import com.universium.astranavis.ship.ShipEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.Cushion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A cushion on a flying ship needs no block under it. */
@Mixin(Cushion.class)
abstract class CushionMixin {
    @Inject(method = "survives", at = @At("HEAD"), cancellable = true)
    private void astranavis$aboard(CallbackInfoReturnable<Boolean> result) {
        if (((Entity) (Object) this).getVehicle() instanceof ShipEntity) {
            result.setReturnValue(true);
        }
    }
}
