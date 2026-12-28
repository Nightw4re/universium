package com.universium.astrafabrica.client;

import org.jspecify.annotations.Nullable;
import com.universium.astrafabrica.machine.MachineKind;
import net.minecraft.client.gui.components.Button;
import com.universium.astrafabrica.machine.MachineLayout;
import com.universium.astrafabrica.tech.TechnologyCard;
import java.util.Locale;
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
    private static final int TEXT_X = 38;
    private static final int BAR_WIDTH = 34;
    private static final int TANK_WIDTH = 12;
    private static final int TANK_HEIGHT = 52;

    private final List<StringWidget> abouts = new ArrayList<>();
    private @Nullable Button lock;
    private @Nullable Button mode;

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, MachineLayout.WIDTH, MachineLayout.of(menu.kind).height());
    }

    @Override
    protected void written(GuiGraphicsExtractor graphics) {
        line(graphics, title, 8, 7);
        int x = leftPos + BAR_X;
        int y = topPos + menu.layout.outputY() + 5;
        Panel.well(graphics, x, y, BAR_WIDTH, 7);
        if (menu.time() > 0) {
            int full = (int) ((long) (BAR_WIDTH - 2) * menu.done() / menu.time());
            graphics.fill(x + 1, y + 1, x + 1 + full, y + 6, 0xFF3C9A5F);
        }
        for (int i = 0; i < menu.kind.fluidInputs; i++) {
            tank(graphics, menu.tank(i), MachineLayout.TANK_X + i * (TANK_WIDTH + 2));
        }
        for (int i = 0; i < menu.kind.fluidOutputs; i++) {
            tank(graphics, menu.tank(menu.kind.fluidInputs + i), MachineLayout.OUT_TANK_X - i * (TANK_WIDTH + 2));
        }
        line(graphics, energy(menu.stored()), MachineLayout.INPUT_X, menu.layout.textY());
        line(graphics, status(), MachineLayout.TANK_X, menu.layout.textY() + 12);
        if (menu.kind == MachineKind.LABORATORY) {
            line(graphics, menu.shown(0).isEmpty() ? Component.translatable("astrafabrica.research.none")
                    : menu.shown(0).getHoverName(), 44, MachineLayout.NAME_Y + 4);
            if (!menu.shown(0).isEmpty()) {
                line(graphics, odds(menu.chance(), menu.needsPower(), menu.needsTime()), MachineLayout.TANK_X,
                        menu.layout.textY() + 24);
            }
        }
    }

    private Component odds(int chance, int power, int ticks) {
        return Component.translatable("astrafabrica.research.odds", chance, (long) power * ticks, ticks / 1200);
    }

    private Component energy(long stored) {
        return Component.translatable("astrafabrica.machine.energy", stored, menu.kind.energy);
    }

    /** What the machine does or waits for, so that a missing card does not look like a broken machine. */
    private Component status() {
        var status = menu.status();
        String key = "astrafabrica.machine.status." + status.name().toLowerCase(Locale.ROOT);
        if (status != MachineBlockEntity.Status.NO_CARD) {
            return Component.translatable(key);
        }
        var card = menu.missingCard();
        return card == null ? Component.translatable(key + "_other")
                : Component.translatable(key, TechnologyCard.name(card.key()));
    }

    private void tank(GuiGraphicsExtractor graphics, Tanks.Held held, int at) {
        int x = leftPos + at;
        int y = topPos + menu.layout.tankY();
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
        return leftPos >= 0 && topPos >= 0 && leftPos + imageWidth <= width && topPos + imageHeight <= height
                && MachineLayout.INPUT_X + font.width(energy(menu.kind.energy)) <= imageWidth
                && MachineLayout.TANK_X + font.width(status()) <= imageWidth
                && MachineLayout.TANK_X + font.width(odds(menu.chance(), menu.needsPower(), menu.needsTime())) <= imageWidth
                && menu.slots.stream().allMatch(one -> menu.slots.stream().allMatch(other -> one == other
                        || Math.abs(one.x - other.x) >= 18 || Math.abs(one.y - other.y) >= 18))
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
            int x = in < 0 ? MachineLayout.TANK_X + i * (TANK_WIDTH + 2) : MachineLayout.OUT_TANK_X - in * (TANK_WIDTH + 2);
            abouts.add(addRenderableWidget(new StringWidget(leftPos + x, topPos + menu.layout.tankY(), TANK_WIDTH, TANK_HEIGHT,
                    Component.empty(), font)));
        }
        about();
        lock = null;
        mode = null;
        if (menu.kind == MachineKind.LABORATORY) {
            mode();
        }
        if (menu.kind == MachineKind.PRESS || menu.kind == MachineKind.PROCESSOR || menu.kind == MachineKind.FABRICATOR) {
            lock = addRenderableWidget(Button.builder(Component.empty(), pressed -> minecraft.gameMode
                            .handleInventoryButtonClick(menu.containerId, MachineMenu.LOCK_BUTTON))
                    .bounds(leftPos + imageWidth - 20, topPos + 4, 14, 14).build());
            locked();
        }
        if (menu.kind == MachineKind.LABORATORY) {
            for (int step = 0; step < 2; step++) {
                int button = step;
                addRenderableWidget(Button.builder(Component.literal(step == 0 ? "<" : ">"),
                                pressed -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button))
                        .bounds(leftPos + (step == 0 ? 8 : 154), topPos + MachineLayout.NAME_Y + 1, 14, 14).build());
            }
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        about();
        locked();
        mode();
    }

    /** A full diamond while the machine keeps to one recipe. */
    private void locked() {
        if (lock != null) {
            lock.setMessage(Component.literal(menu.locked() ? "\u25c6" : "\u25c7"));
            lock.setTooltip(Tooltip.create(Component.translatable(
                    menu.locked() ? "astrafabrica.machine.locked" : "astrafabrica.machine.lock")));
        }
    }

    /** There only while the field can make prototypes: a card or a thing. */
    private void mode() {
        if (menu.kind != MachineKind.LABORATORY) {
            return;
        }
        if (menu.mode() == 0) {
            if (mode != null) {
                removeWidget(mode);
                mode = null;
            }
            return;
        }
        if (mode == null) {
            mode = addRenderableWidget(Button.builder(Component.empty(), pressed -> minecraft.gameMode
                            .handleInventoryButtonClick(menu.containerId, MachineMenu.MODE_BUTTON))
                    .bounds(leftPos + imageWidth - 20, topPos + 4, 14, 14).build());
        }
        mode.setMessage(Component.literal(menu.mode() == 2 ? "P" : "K"));
        mode.setTooltip(Tooltip.create(Component.translatable(
                menu.mode() == 2 ? "astrafabrica.research.prototype" : "astrafabrica.research.card")));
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
