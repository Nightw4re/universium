package com.universium.astranavis.client;

import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.ShipGuns;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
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
        text(width / 2 - 100, 12, 200, title);
        if (guns.isEmpty()) {
            text(width / 2 - 150, 46, 300, Component.translatable("astranavis.guns.none"));
        }
        for (int row = 0; row < ROWS && page * ROWS + row < guns.size(); row++) {
            int index = page * ROWS + row;
            BlockPos at = guns.get(index).at();
            BlockState state = ship.blocks().get(at);
            if (state != null) {
                // Where it is from the helm, so that one can be told from another.
                text(width / 2 - 170, 40 + row * 22, 185, Component.translatable("astranavis.guns.one",
                        state.getBlock().getName(), at.getX(), at.getY(), at.getZ()));
            }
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

    private void text(int x, int y, int wide, Component said) {
        addRenderableWidget(new StringWidget(x, y, wide, 20, said, font));
    }

    private Component label(int index, int bit, int number) {
        return Component.literal((masks[index] & bit) != 0 ? "[" + number + "]" : " - ");
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
