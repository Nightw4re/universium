package com.universium.astrafabrica.client;

import com.universium.astrafabrica.screen.DeviceMenu;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** The window of a containment shield or of an oxygen generator. Made of widgets only, as the controller's is. */
public class DeviceScreen extends BareScreen implements MenuAccess<DeviceMenu> {
    private static final String[] SIGNALS = {"stops", "starts", "ignored"};
    private static final String[] STATES = {"working", "switched_off", "no_power", "cooling", "leaking"};
    private static final int ROW = 20;
    private static final int TEXT = 210;
    private static final int WIDE = TEXT + 44;

    private final DeviceMenu menu;
    private final StringWidget[] lines = new StringWidget[5];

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
        int tall = lines.length * ROW + 18;
        int top = height / 2 - tall / 2;
        sheet(left - Panel.PAD, top - Panel.PAD, WIDE + 2 * Panel.PAD, tall + 2 * Panel.PAD, true);
        addRenderableWidget(new StringWidget(left, top, WIDE, 10, Panel.ink(title), font));
        for (int i = 0; i < lines.length; i++) {
            // The row with the button beside it is the narrower one.
            lines[i] = addRenderableWidget(new StringWidget(left, top + (i + 1) * ROW + 5, i == 0 ? TEXT : WIDE, 10,
                    Component.empty(), font));
        }
        add(left + TEXT, top + ROW, ">", DeviceMenu.NEXT_SIGNAL);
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
        line(0, say("signal." + SIGNALS[Math.floorMod(menu.get(DeviceMenu.SIGNAL), 3)]));
        line(1, say("blocks." + (menu.get(DeviceMenu.KIND) == DeviceMenu.OXYGEN ? "room" : "shield"),
                menu.get(DeviceMenu.BLOCKS)));
        line(2, say("use", menu.wide(DeviceMenu.USE)));
        line(3, Energy.line(menu.get(DeviceMenu.ENDLESS) == 1, menu.wide(DeviceMenu.STORED),
                menu.wide(DeviceMenu.CAPACITY)));
        line(4, say("state." + STATES[Math.floorMod(menu.get(DeviceMenu.STATE), STATES.length)], 0));
    }

    private void line(int line, Component message) {
        lines[line].setMessage(Panel.ink(message));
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
