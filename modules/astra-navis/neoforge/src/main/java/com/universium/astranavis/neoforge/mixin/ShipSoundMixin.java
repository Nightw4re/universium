package com.universium.astranavis.neoforge.mixin;

import com.universium.astranavis.ship.Shipyard;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What a block of a flying ship sounds like is heard at the ship, not in the shipyard. */
@Mixin(ServerLevel.class)
public abstract class ShipSoundMixin {
    @Inject(method = "playSeededSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/Holder;"
            + "Lnet/minecraft/sounds/SoundSource;FFJ)V", at = @At("HEAD"), cancellable = true)
    private void astranavis$aboard(Entity except, double x, double y, double z, Holder<SoundEvent> sound,
                                   SoundSource source, float volume, float pitch, long seed, CallbackInfo info) {
        if (Shipyard.heard((ServerLevel) (Object) this, x, y, z, sound, source, volume, pitch, seed)) {
            info.cancel();
        }
    }
}
