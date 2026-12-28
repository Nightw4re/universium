package com.universium.astrafabrica.client;

import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import java.util.ArrayList;
import java.util.List;
import com.universium.astrafabrica.fluid.AstraFluid;
import com.universium.astrafabrica.fluid.ReservoirBlock;
import com.universium.astrafabrica.fluid.Tanks;
import com.universium.astrafabrica.machine.MachineBlockEntity;
import com.universium.astrafabrica.machine.MachineMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** The window of a machine: tanks, slots, a bar of how far the batch is and the energy. */
public class MachineScreen extends OpenSheet<MachineMenu> {
    private static final int BAR_X = 96;
    private static final int BAR_WIDTH = 34;
    private static final int TANK_Y = 18;
    private static final int TANK_WIDTH = 12;
    private static final int TANK_HEIGHT = 52;

    private final List<StringWidget> abouts = new ArrayList<>();

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, MachineMenu.WIDTH, MachineMenu.HEIGHT);
    }

    @Override
    protected void written(GuiGraphicsExtractor graphics) {
        line(graphics, title, 8, 7);
        int x = leftPos + BAR_X;
        int y = topPos + MachineMenu.SLOTS_Y + 5;
        Panel.well(graphics, x, y, BAR_WIDTH, 7);
        if (menu.time() > 0) {
            int full = (BAR_WIDTH - 2) * menu.done() / menu.time();
            graphics.fill(x + 1, y + 1, x + 1 + full, y + 6, 0xFF3C9A5F);
        }
        for (int i = 0; i < menu.kind.fluidInputs; i++) {
            tank(graphics, menu.tank(i), MachineMenu.TANK_X + i * (TANK_WIDTH + 2));
        }
        for (int i = 0; i < menu.kind.fluidOutputs; i++) {
            tank(graphics, menu.tank(menu.kind.fluidInputs + i), MachineMenu.OUT_TANK_X - i * (TANK_WIDTH + 2));
        }
        line(graphics, Component.translatable("astrafabrica.machine.energy", menu.stored(), menu.kind.energy),
                MachineMenu.INPUT_X, 58);
    }

    private void tank(GuiGraphicsExtractor graphics, Tanks.Held held, int at) {
        int x = leftPos + at;
        int y = topPos + TANK_Y;
        Panel.well(graphics, x, y, TANK_WIDTH, TANK_HEIGHT);
        if (!held.isEmpty()) {
            int full = Math.max(1, (TANK_HEIGHT - 2) * held.amount() / MachineBlockEntity.TANK);
            graphics.fill(x + 1, y + TANK_HEIGHT - 1 - full, x + TANK_WIDTH - 1, y + TANK_HEIGHT - 1,
                    colour(held.fluid()));
        }
    }

    /** What a tank of the fluid is drawn with; a fluid of another mod that is none of these is grey-blue. */
    private static int colour(Fluid fluid) {
        if (fluid instanceof AstraFluid own) {
            return 0xFF000000 | own.kind.colour;
        }
        return fluid == Fluids.WATER ? 0xFF3F76E4 : fluid == Fluids.LAVA ? 0xFFE25A12 : 0xFF8890B0;
    }

    /** Whether the window is on the screen, its slots and tanks on the window and its energy line within it. */
    public boolean framed() {
        Component energy = Component.translatable("astrafabrica.machine.energy", menu.kind.energy, menu.kind.energy);
        return leftPos >= 0 && topPos >= 0 && leftPos + imageWidth <= width && topPos + imageHeight <= height
                && MachineMenu.INPUT_X + font.width(energy) <= imageWidth
                && menu.slots.stream().allMatch(slot -> slot.x > 0 && slot.y > 0 && slot.x + 17 < imageWidth
                        && slot.y + 17 < imageHeight)
                && abouts.stream().allMatch(tank -> tank.getX() > leftPos
                        && tank.getX() + tank.getWidth() < leftPos + imageWidth);
    }

    /** Over each tank lies an empty line of text, for the game to tell what is in it. */
    @Override
    protected void init() {
        super.init();
        abouts.clear();
        for (int i = 0; i < menu.kind.fluidInputs + menu.kind.fluidOutputs; i++) {
            int in = i - menu.kind.fluidInputs;
            int x = in < 0 ? MachineMenu.TANK_X + i * (TANK_WIDTH + 2) : MachineMenu.OUT_TANK_X - in * (TANK_WIDTH + 2);
            abouts.add(addRenderableWidget(new StringWidget(leftPos + x, topPos + TANK_Y, TANK_WIDTH, TANK_HEIGHT,
                    Component.empty(), font)));
        }
        about();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        about();
    }

    private void about() {
        for (int i = 0; i < abouts.size(); i++) {
            Tanks.Held held = menu.tank(i);
            abouts.get(i).setTooltip(Tooltip.create(held.isEmpty()
                    ? Component.translatable("astrafabrica.reservoir.nothing")
                    : Component.translatable("astrafabrica.machine.tank", ReservoirBlock.name(held.fluid()),
                            held.amount())));
        }
    }
}
