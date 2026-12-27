package com.universium.astranavis.neoforge.mixin;

import com.universium.astranavis.client.Deck;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets the blocks of a flying ship stop the player of this client, after the world has had its say. */
@Mixin(Entity.class)
abstract class DeckMixin {
    @Inject(method = "collide", at = @At("RETURN"), cancellable = true)
    private void astranavis$deck(Vec3 movement, CallbackInfoReturnable<Vec3> result) {
        if ((Object) this instanceof LocalPlayer player) {
            result.setReturnValue(Deck.collide(player, result.getReturnValue()));
        } else if (((Entity) (Object) this).level().isClientSide()) {
            result.setReturnValue(Deck.others((Entity) (Object) this, result.getReturnValue()));
        }
    }
}
