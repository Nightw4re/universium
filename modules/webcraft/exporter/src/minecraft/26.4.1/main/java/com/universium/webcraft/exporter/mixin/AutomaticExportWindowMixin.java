package com.universium.webcraft.exporter.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The window is created hidden and shown once loading starts; an automatic export never shows it.
@Mixin(Window.class)
abstract class AutomaticExportWindowMixin {
    @Inject(method = "show", at = @At("HEAD"), cancellable = true)
    private void webcraft$keepAutomaticExportWindowHidden(CallbackInfo callback) {
        if (Boolean.getBoolean("webcraft.automaticExport")) callback.cancel();
    }
}
