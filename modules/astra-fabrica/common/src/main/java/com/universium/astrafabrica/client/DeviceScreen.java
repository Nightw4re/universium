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

    private final DeviceMenu menu;
    private final StringWidget[] lines = new StringWidget[8];
    private Button less;
    private Button more;
    private Button stops;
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
        int left = Math.max(4, width / 2 - (TEXT + 48) / 2);
        int top = Math.max(4, height / 2 - 9 * ROW / 2);
        addRenderableWidget(new StringWidget(left, top, TEXT, 10, title, font));
        for (int i = 0; i < lines.length; i++) {
            lines[i] = addRenderableWidget(new StringWidget(left, top + (i + 1) * ROW + 5, TEXT, 10,
                    Component.empty(), font));
        }
        less = add(left + TEXT, top + ROW, "-", DeviceMenu.LESS_RADIUS);
        more = add(left + TEXT + 24, top + ROW, "+", DeviceMenu.MORE_RADIUS);
        stops = add(left + TEXT, top + 2 * ROW, ">", DeviceMenu.NEXT_STOPS);
        add(left + TEXT, top + 3 * ROW, ">", DeviceMenu.NEXT_SIGNAL);
        entities = add(left + TEXT, top + 8 * ROW, ">", DeviceMenu.TOGGLE_ENTITIES);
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
        lines[7].setMessage(shield ? say(menu.get(DeviceMenu.ENTITIES) == 1 ? "entities.stopped" : "entities.pass")
                : Component.empty());
        lines[0].setMessage(shield ? say("radius", menu.get(DeviceMenu.RADIUS)) : Component.empty());
        lines[1].setMessage(shield ? Component.translatable("astrafabrica.shield.stops."
                + STOPS[Math.floorMod(menu.get(DeviceMenu.STOPS), 3)]) : Component.empty());
        lines[2].setMessage(say("signal." + SIGNALS[Math.floorMod(menu.get(DeviceMenu.SIGNAL), 3)]));
        lines[3].setMessage(say("blocks." + (menu.get(DeviceMenu.KIND) == DeviceMenu.OXYGEN ? "room" : "shield"),
                menu.get(DeviceMenu.BLOCKS)));
        lines[4].setMessage(say("use", menu.wide(DeviceMenu.USE)));
        lines[5].setMessage(Energy.line(menu.get(DeviceMenu.ENDLESS) == 1, menu.wide(DeviceMenu.STORED),
                menu.wide(DeviceMenu.CAPACITY)));
        lines[6].setMessage(say("state." + STATES[Math.floorMod(menu.get(DeviceMenu.STATE), STATES.length)],
                menu.get(DeviceMenu.SECONDS)));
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
