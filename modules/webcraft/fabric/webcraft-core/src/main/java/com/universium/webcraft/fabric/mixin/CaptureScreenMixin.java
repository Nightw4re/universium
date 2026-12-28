package com.universium.webcraft.fabric.mixin;

import com.universium.webcraft.exporter.WebCraftExporterMod;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class CaptureScreenMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void webcraft$keepCaptureScreen(Screen screen, CallbackInfo callback) {
        if (WebCraftExporterMod.protectsScreen(screen)) callback.cancel();
    }
}
