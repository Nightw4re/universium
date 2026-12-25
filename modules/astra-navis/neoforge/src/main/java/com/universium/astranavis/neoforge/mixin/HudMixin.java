package com.universium.astranavis.neoforge.mixin;

import com.universium.astranavis.client.HelmHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws what a pilot reads about the ship over the game's own display. */
@Mixin(Hud.class)
abstract class HudMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void astranavis$helm(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo info) {
        if (!((Hud) (Object) this).isHidden()) {
            HelmHud.draw(graphics);
        }
    }
}
