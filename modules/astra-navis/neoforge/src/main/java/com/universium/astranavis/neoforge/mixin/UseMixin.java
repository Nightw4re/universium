package com.universium.astranavis.neoforge.mixin;

import com.universium.astranavis.client.ShipAim;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets a block of a flying ship be used, which the game itself does not see. */
@Mixin(Minecraft.class)
abstract class UseMixin {
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void astranavis$use(CallbackInfo info) {
        if (ShipAim.use((Minecraft) (Object) this)) {
            info.cancel();
        }
    }
}
