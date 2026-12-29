package com.universium.astraporta.client;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

/**
 * A slot that only shows which block a part of the gate looks like. A block put on it stays where it was: on the
 * cursor, or in the list of another mod it was dragged from.
 */
public final class SkinSlot extends TextButton {
    private final String block;
    private final Consumer<String> choose;

    SkinSlot(int x, int y, String part, String block, Consumer<String> choose) {
        super(x, y, 18, 18, Component.translatable("astraporta.screen.skin." + part),
                button -> ((SkinSlot) button).offer(Minecraft.getInstance().player.containerMenu.getCarried()));
        this.block = block;
        this.choose = choose;
        setTooltip(Tooltip.create(Component.translatable("astraporta.screen.skin." + part)));
    }

    /** A block sets the look, nothing clears it, anything else does nothing. */
    public void offer(ItemStack stack) {
        if (stack.isEmpty()) {
            choose.accept("");
        } else if (stack.getItem() instanceof BlockItem item) {
            choose.accept(BuiltInRegistries.BLOCK.getKey(item.getBlock()).toString());
        }
    }

    @Override
    void draw(GuiGraphicsExtractor graphics) {
        graphics.fill(getX(), getY(), getX() + 18, getY() + 18, isHovered() ? 0xFF8A8AA0 : 0xFF5A5A6A);
        graphics.fill(getX() + 1, getY() + 1, getX() + 17, getY() + 17, 0xFF2A2A34);
        Identifier id = Identifier.tryParse(block);
        if (!block.isEmpty() && id != null) {
            graphics.item(new ItemStack(BuiltInRegistries.BLOCK.getValue(id)), getX() + 1, getY() + 1);
        }
    }
}
