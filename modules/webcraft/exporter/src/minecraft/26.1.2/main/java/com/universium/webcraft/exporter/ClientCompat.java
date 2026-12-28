package com.universium.webcraft.exporter;

import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.item.ItemStack;

/** Client calls that changed between the 26.x versions. */
final class ClientCompat {
    private ClientCompat() {}

    static Screen screen(Minecraft client) {
        return client.screen;
    }

    static void open(Minecraft client, Screen screen) {
        client.setScreen(screen);
    }

    static boolean loading(Minecraft client) {
        return client.getOverlay() != null;
    }

    static void visible(AbstractWidget widget, boolean visible) {
        widget.visible = visible;
    }

    static boolean visible(AbstractWidget widget) {
        return widget.visible;
    }

    static java.util.Collection<AdvancementNode> advancements(ClientAdvancements advancements) {
        return advancements.getTree().nodes();
    }

    static boolean hidden(DisplayInfo display) {
        return display.isHidden();
    }

    static ItemStack icon(DisplayInfo display) {
        return display.getIcon().create();
    }

    /** A sprite pixel in the order the exporter's tinting and PNG writing take. */
    static int spritePixel(TextureAtlasSprite sprite, int frame, int x, int y) {
        return net.minecraft.util.ARGB.toABGR(sprite.getPixelRGBA(frame, x, y));
    }
}
