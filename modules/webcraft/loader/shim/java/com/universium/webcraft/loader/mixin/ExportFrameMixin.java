package com.universium.webcraft.loader.mixin;

import com.universium.webcraft.exporter.WebCraftExporterMod;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class ExportFrameMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void webcraft$exportFrame(CallbackInfo callback) {
        WebCraftExporterMod.exportFrame();
    }
}
