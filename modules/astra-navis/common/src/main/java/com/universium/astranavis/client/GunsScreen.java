package com.universium.astranavis.client;

import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.ShipGuns;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

/** The cannons of the ship, each with the four weapon groups to put it in. */
public final class GunsScreen extends Screen {
    private static final int ROWS = 7;
    private final ShipEntity ship;
    private final Consumer<ShipGuns> send;
    /** The groups as set here; the server's answer takes a moment. */
    private final int[] masks;
    private final List<ShipEntity.Gun> guns;
    private int page;

    public GunsScreen(ShipEntity ship, Consumer<ShipGuns> send) {
        super(Component.translatable("astranavis.guns"));
        this.ship = ship;
        this.send = send;
        this.guns = ship.guns();
        this.masks = guns.stream().mapToInt(ShipEntity.Gun::mask).toArray();
    }

    @Override
    protected void init() {
        for (int row = 0; row < ROWS && page * ROWS + row < guns.size(); row++) {
            int index = page * ROWS + row;
            for (int group = 0; group < ShipGuns.GROUPS; group++) {
                int bit = 1 << group;
                int number = group + 1;
                addRenderableWidget(Button.builder(label(index, bit, number), button -> {
                    masks[index] ^= bit;
                    send.accept(new ShipGuns(guns.get(index).at(), masks[index]));
                    button.setMessage(label(index, bit, number));
                }).bounds(width / 2 + 20 + group * 34, 40 + row * 22, 32, 20).build());
            }
        }
        if (guns.size() > ROWS) {
            addRenderableWidget(Button.builder(Component.literal(">"), button -> {
                page = (page + 1) % ((guns.size() + ROWS - 1) / ROWS);
                rebuildWidgets();
            }).bounds(width / 2 + 106, 40 + ROWS * 22, 50, 20).build());
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(width / 2 - 100, 40 + ROWS * 22 + 26, 200, 20).build());
    }

    private Component label(int index, int bit, int number) {
        return Component.literal((masks[index] & bit) != 0 ? "[" + number + "]" : " - ");
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        super.extractRenderState(graphics, mouseX, mouseY, partial);
        graphics.centeredText(font, title, width / 2, 16, 0xFFFFFFFF);
        if (guns.isEmpty()) {
            graphics.centeredText(font, Component.translatable("astranavis.guns.none"), width / 2, 50, 0xFFFFD040);
        }
        for (int row = 0; row < ROWS && page * ROWS + row < guns.size(); row++) {
            BlockPos at = guns.get(page * ROWS + row).at();
            BlockState state = ship.blocks().get(at);
            if (state != null) {
                // Where it is from the helm, so that one can be told from another.
                graphics.text(font, Component.translatable("astranavis.guns.one", state.getBlock().getName(),
                        at.getX(), at.getY(), at.getZ()), width / 2 - 170, 46 + row * 22, 0xFFFFFFFF);
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
