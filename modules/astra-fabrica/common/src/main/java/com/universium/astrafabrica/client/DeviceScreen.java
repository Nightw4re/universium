package com.universium.astrafabrica.client;

import com.universium.astrafabrica.screen.DeviceMenu;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** The window of a shield or of an oxygen generator. Made of widgets only, as the one of the controller is. */
public class DeviceScreen extends BareScreen implements MenuAccess<DeviceMenu> {
    private static final String[] STOPS = {"in", "out", "both"};
    private static final String[] SIGNALS = {"stops", "starts", "ignored"};
    private static final String[] STATES = {"working", "switched_off", "no_power", "cooling", "leaking"};
    private static final int ROW = 20;
    private static final int TEXT = 210;
    private static final int WIDE = TEXT + 44;

    private final DeviceMenu menu;
    private StringWidget heading;
    private final StringWidget[] lines = new StringWidget[8];
    private Button less;
    private Button more;
    private Button stops;
    private Button signal;
    private Button entities;

    public DeviceScreen(DeviceMenu menu, Inventory inventory, Component title) {
        super(title);
        this.menu = menu;
    }

    @Override
    public DeviceMenu getMenu() {
        return menu;
    }

    @Override
    protected void init() {
        int left = width / 2 - WIDE / 2;
        heading = addRenderableWidget(new StringWidget(left, 0, WIDE, 10, Panel.ink(title), font));
        for (int i = 0; i < lines.length; i++) {
            // The rows with a button beside them are the narrower ones.
            lines[i] = addRenderableWidget(new StringWidget(left, 0, i < 3 || i == 7 ? TEXT : WIDE, 10,
                    Component.empty(), font));
        }
        less = add(left + TEXT, 0, "-", DeviceMenu.LESS_RADIUS);
        more = add(left + TEXT + 24, 0, "+", DeviceMenu.MORE_RADIUS);
        stops = add(left + TEXT, 0, ">", DeviceMenu.NEXT_STOPS);
        signal = add(left + TEXT, 0, ">", DeviceMenu.NEXT_SIGNAL);
        entities = add(left + TEXT, 0, ">", DeviceMenu.TOGGLE_ENTITIES);
        show();
    }

    private Button add(int x, int y, String label, int button) {
        return addRenderableWidget(Button.builder(Component.literal(label), pressed -> press(button))
                .bounds(x, y, 20, 18).build());
    }

    /** Asks the server for a change; what comes of it arrives in the data slots. */
    public void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    @Override
    public void tick() {
        super.tick();
        show();
    }

    private void show() {
        boolean shield = menu.get(DeviceMenu.KIND) == DeviceMenu.SHIELD;
        for (Button button : new Button[] {less, more, stops, entities}) {
            only(button, shield);
        }
        arrange(shield);
        line(7, shield ? say(menu.get(DeviceMenu.ENTITIES) == 1 ? "entities.stopped" : "entities.pass")
                : Component.empty());
        line(0, shield ? say("radius", menu.get(DeviceMenu.RADIUS)) : Component.empty());
        line(1, shield ? Component.translatable("astrafabrica.shield.stops."
                + STOPS[Math.floorMod(menu.get(DeviceMenu.STOPS), 3)]) : Component.empty());
        line(2, say("signal." + SIGNALS[Math.floorMod(menu.get(DeviceMenu.SIGNAL), 3)]));
        line(3, say("blocks." + (menu.get(DeviceMenu.KIND) == DeviceMenu.OXYGEN ? "room" : "shield"),
                menu.get(DeviceMenu.BLOCKS)));
        line(4, say("use", menu.wide(DeviceMenu.USE)));
        line(5, Energy.line(menu.get(DeviceMenu.ENDLESS) == 1, menu.wide(DeviceMenu.STORED),
                menu.wide(DeviceMenu.CAPACITY)));
        line(6, say("state." + STATES[Math.floorMod(menu.get(DeviceMenu.STATE), STATES.length)],
                menu.get(DeviceMenu.SECONDS)));
    }

    private void line(int line, Component message) {
        lines[line].setMessage(Panel.ink(message));
    }

    /** Closes the rows up to those the block has, and lays the sheet under them. */
    private void arrange(boolean shield) {
        int rows = shield ? 8 : 5;
        int tall = rows * ROW + 18;
        int top = height / 2 - tall / 2;
        heading.setY(top);
        int row = 0;
        for (int i = 0; i < lines.length; i++) {
            boolean there = shield || i >= 2 && i <= 6;
            lines[i].setY(there ? top + ++row * ROW + 5 : top);
        }
        less.setY(lines[0].getY() - 5);
        more.setY(lines[0].getY() - 5);
        stops.setY(lines[1].getY() - 5);
        signal.setY(lines[2].getY() - 5);
        entities.setY(lines[7].getY() - 5);
        sheet(width / 2 - WIDE / 2 - Panel.PAD, top - Panel.PAD, WIDE + 2 * Panel.PAD, tall + 2 * Panel.PAD, true);
    }

    /** Keeps a button on the screen only while it applies; versions of the game hide widgets in different ways. */
    private void only(Button button, boolean wanted) {
        if (children().contains(button) != wanted) {
            if (wanted) {
                addRenderableWidget(button);
            } else {
                removeWidget(button);
            }
        }
    }

    /** The line of text a key stands for. */
    private static Component say(String key, Object... values) {
        return Component.translatable("astrafabrica.screen." + key, values);
    }

    @Override
    public void onClose() {
        minecraft.player.closeContainer();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
