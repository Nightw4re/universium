package com.universium.astraporta.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** The address of a gate as a line of text that a click copies to the clipboard. */
final class AddressLabel extends TextButton {
    private static final long SHOWN_MILLIS = 1500;

    private final Font font;
    private final String address;
    private long copiedUntil;

    private AddressLabel(Font font, int x, int y, String address, Component text) {
        super(x, y, font.width(text), 9, text, button -> ((AddressLabel) button).copy());
        this.font = font;
        this.address = address;
        setTooltip(Tooltip.create(Component.translatable("astraporta.screen.copy")));
    }

    static AddressLabel at(Font font, int x, int y, String address) {
        return new AddressLabel(font, x, y, address, Component.translatable("astraporta.screen.title", address));
    }

    private void copy() {
        Minecraft.getInstance().keyboardHandler.setClipboard(address);
        copiedUntil = System.currentTimeMillis() + SHOWN_MILLIS;
    }

    @Override
    void draw(GuiGraphicsExtractor graphics) {
        Component text = System.currentTimeMillis() < copiedUntil
                ? Component.translatable("astraporta.screen.copied")
                : isHovered() ? getMessage().copy().withStyle(ChatFormatting.UNDERLINE) : getMessage();
        graphics.text(font, text, getX(), getY(), 0xFF5ADCFF);
    }
}
