package com.universium.astrafabrica.client;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.core.Load;
import com.universium.astrafabrica.screen.ShieldMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The window of an energy shield: the charge as a bar, what that charge still stops as the things themselves, the
 * settings, and the places for its cards.
 */
public class ShieldScreen extends SheetContainerScreen<ShieldMenu> {
    private static final String[] STOPS = {"in", "out", "both"};
    private static final String[] KEEPS = {"shots", "mobs", "players"};
    private static final String[] SIGNALS = {"stops", "starts", "ignored"};
    private static final String[] STATES = {"working", "switched_off", "no_power", "cooling", "leaking"};
    private static final int EDGE = 8;
    /** The room for a line of text. */
    static final int LINE = ShieldMenu.WIDTH - 2 * EDGE;
    private static final int BAR_Y = 19;
    private static final int BAR_HEIGHT = 14;
    private static final int HALF = 118;

    private Button radius;
    private Button stops;
    private Button signal;
    private Button keeps;
    private Button shown;
    private Button row;
    /** The cannons of a row the counts are told for; only this window keeps it. */
    private int inRow = 1;
    private boolean overflowed;

    public ShieldScreen(ShieldMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ShieldMenu.WIDTH, ShieldMenu.HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        int left = leftPos + EDGE;
        int right = leftPos + imageWidth - EDGE - HALF;
        add(left, topPos + 68, 18, Component.literal("-"), ShieldMenu.LESS_RADIUS);
        // The radius itself is only told: the two beside it change it.
        radius = addRenderableWidget(Button.builder(Component.empty(), pressed -> { })
                .bounds(left + 20, topPos + 68, HALF - 40, 16).build());
        radius.active = false;
        add(left + HALF - 18, topPos + 68, 18, Component.literal("+"), ShieldMenu.MORE_RADIUS);
        stops = add(right, topPos + 68, HALF, Component.empty(), ShieldMenu.NEXT_STOPS);
        signal = add(left, topPos + 86, HALF, Component.empty(), ShieldMenu.NEXT_SIGNAL);
        keeps = add(right, topPos + 86, HALF, Component.empty(), ShieldMenu.NEXT_KEEPS);
        // Beside the places of the cards.
        shown = add(right, topPos + ShieldMenu.CARDS_Y, HALF, Component.empty(), ShieldMenu.TOGGLE_SHOWN);
        row = addRenderableWidget(Button.builder(Component.empty(), pressed -> {
            inRow = inRow % 4 + 1;
            label();
        }).bounds(leftPos + imageWidth - EDGE - 56, topPos + 48, 56, 16).build());
        label();
    }

    private Button add(int x, int y, int width, Component label, int button) {
        return addRenderableWidget(Button.builder(label, pressed -> press(button)).bounds(x, y, width, 16).build());
    }

    /** Asks the server for a change; what comes of it arrives in the data slots. */
    public void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        label();
    }

    private void label() {
        row.setMessage(say("shield.row", inRow));
        radius.setMessage(say("radius", menu.get(ShieldMenu.RADIUS)));
        stops.setMessage(say("shield.stops." + STOPS[Math.floorMod(menu.get(ShieldMenu.STOPS), 3)]));
        signal.setMessage(say("shield.signal." + SIGNALS[Math.floorMod(menu.get(ShieldMenu.SIGNAL), 3)]));
        keeps.setMessage(say("shield.keeps." + KEEPS[Math.floorMod(menu.get(ShieldMenu.KEEPS), 3)]));
        shown.setMessage(say("shield.shown." + (menu.get(ShieldMenu.SHOWN) == 1 ? "always" : "hit")));
    }

    @Override
    void sheet(GuiGraphicsExtractor graphics) {
        int x = leftPos;
        int y = topPos;
        Panel.draw(graphics, x, y, imageWidth, imageHeight);
        overflowed = false;
        write(graphics, title, EDGE, 7, LINE);
        bar(graphics);
        write(graphics, say("shield.flow", menu.wide(ShieldMenu.RATE), menu.wide(ShieldMenu.USE)), EDGE, 37, LINE);
        if (menu.wide(ShieldMenu.PER_BLAST) > 0) {
            stands(graphics);
        }
        write(graphics, say("state." + STATES[Math.floorMod(menu.get(ShieldMenu.STATE), STATES.length)],
                menu.get(ShieldMenu.SECONDS)), EDGE, 107, LINE);
        write(graphics, Energy.line(menu.get(ShieldMenu.ENDLESS) == 1, menu.wide(ShieldMenu.STORED),
                menu.wide(ShieldMenu.CAPACITY)), EDGE, 118, LINE);
        write(graphics, say("shield.cards"), EDGE, ShieldMenu.CARDS_Y + 4, ShieldMenu.CARDS_X - EDGE - 4);
        for (Slot slot : menu.slots) {
            Panel.well(graphics, x + slot.x - 1, y + slot.y - 1, 18, 18);
        }
    }

    /** The charge, as far along as it is full. */
    private void bar(GuiGraphicsExtractor graphics) {
        long charge = menu.wide(ShieldMenu.CHARGE);
        long room = menu.wide(ShieldMenu.ROOM);
        int x = leftPos + EDGE;
        int y = topPos + BAR_Y;
        Panel.well(graphics, x, y, LINE, BAR_HEIGHT);
        int full = room == 0 ? 0 : (int) ((LINE - 2) * Math.min(charge, room) / room);
        if (full > 0) {
            graphics.fill(x + 1, y + 1, x + 1 + full, y + BAR_HEIGHT - 1, 0xFF1E8FB5);
            graphics.fill(x + 1, y + 1, x + 1 + full, y + 3, 0xFF7FE0F2);
            graphics.fill(x + 1, y + BAR_HEIGHT - 3, x + 1 + full, y + BAR_HEIGHT - 1, 0xFF12607F);
        }
        Component amount = say("shield.charge", charge, room);
        fits(amount, LINE);
        graphics.centeredText(font, amount, x + LINE / 2, y + 3, 0xFFFFFFFF);
    }

    /**
     * How many shots of each kind the charge stops, from a row of as many cannons as the button tells: a row fires as
     * one, that many times as strong.
     */
    private void stands(GuiGraphicsExtractor graphics) {
        long charge = menu.wide(ShieldMenu.CHARGE);
        double perBlast = menu.wide(ShieldMenu.PER_BLAST);
        stands(graphics, new ItemStack(Content.ironBullet.get()), charge / Load.bullet(8 * inRow), 0);
        stands(graphics, new ItemStack(Items.ARROW), charge / Load.arrow(2 * inRow), 1);
        // The shortest rocket blows with strength 2, a fire charge with 5.
        stands(graphics, new ItemStack(Items.FIREWORK_ROCKET), charge / Load.fireball(2 * inRow, perBlast), 2);
        stands(graphics, new ItemStack(Items.FIRE_CHARGE), charge / Load.fireball(5 * inRow, perBlast), 3);
    }

    private void stands(GuiGraphicsExtractor graphics, ItemStack thing, long count, int place) {
        int at = EDGE + place * 46;
        graphics.item(thing, leftPos + at, topPos + 48);
        write(graphics, Component.literal("\u00d7" + count), at + 17, 52, 28);
    }

    private void write(GuiGraphicsExtractor graphics, Component text, int x, int y, int room) {
        fits(text, room);
        graphics.text(font, Panel.ink(text), leftPos + x, topPos + y, 0xFF404040, false);
    }

    private void fits(Component text, int room) {
        overflowed |= font.width(text) > room;
    }

    /** Whether the window is on the screen and everything, with its whole text, on the window. */
    public boolean framed() {
        return leftPos >= 0 && topPos >= 0 && leftPos + imageWidth <= width && topPos + imageHeight <= height
                && !overflowed
                && menu.slots.stream().allMatch(slot -> slot.x > 0 && slot.y > 0 && slot.x + 17 < imageWidth
                        && slot.y + 17 < imageHeight)
                && children().stream().allMatch(child -> !(child instanceof Button widget)
                        || widget.getX() >= leftPos && widget.getY() >= topPos
                        && widget.getX() + widget.getWidth() <= leftPos + imageWidth
                        && widget.getY() + widget.getHeight() <= topPos + imageHeight
                        && font.width(widget.getMessage()) <= widget.getWidth() - 4);
    }

    private static Component say(String key, Object... values) {
        return Component.translatable("astrafabrica.screen." + key, values);
    }
}
