package com.universium.webcraft.exporter.mixin;

import net.minecraft.client.gui.render.GuiItemAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

// The exporter reads drawn icons back, which the GPU allows only for textures marked as a copy source.
@Mixin(GuiItemAtlas.class)
abstract class ItemAtlasCopySourceMixin {
    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 13))
    private int webcraft$allowReadback(int usage) {
        return usage | com.mojang.renderpearl.api.textures.GpuTexture.USAGE_COPY_SRC;
    }
}
