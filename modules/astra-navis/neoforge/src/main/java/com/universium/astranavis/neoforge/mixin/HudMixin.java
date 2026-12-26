package com.universium.astranavis.neoforge.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.universium.astranavis.client.HelmHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws what a pilot reads about the ship over the game's own display. */
@Mixin(Hud.class)
abstract class HudMixin {
    // Versions of the game differ in what else the method takes; only the drawing is asked for.
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void astranavis$helm(CallbackInfo info, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
        if (!((Hud) (Object) this).isHidden()) {
            HelmHud.draw(graphics);
        }
    }
}
