package com.universium.astranavis.neoforge.mixin;

import com.universium.astranavis.client.Deck;
import com.universium.astranavis.ship.Shipyard;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets the blocks of a flying ship stop what moves, after the world has had its say. */
@Mixin(Entity.class)
abstract class EntityCollideMixin {
    @Inject(method = "collide", at = @At("RETURN"), cancellable = true)
    private void astranavis$deck(Vec3 movement, CallbackInfoReturnable<Vec3> result) {
        Entity self = (Entity) (Object) this;
        if (self.level().isClientSide()) {
            if (self instanceof LocalPlayer player) {
                result.setReturnValue(Deck.collide(player, result.getReturnValue()));
            }
        } else {
            result.setReturnValue(Shipyard.collide(self, result.getReturnValue()));
        }
    }
}
