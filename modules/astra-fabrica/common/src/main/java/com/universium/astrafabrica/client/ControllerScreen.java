package com.universium.astrafabrica.client;

import com.universium.astrafabrica.motion.ControllerMenu;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * The settings screen of a controller. Made of widgets only, as each version of the game draws screens its own way. It
 * sits to the left so that the preview can be seen beside it.
 */
public class ControllerScreen extends BareScreen implements MenuAccess<ControllerMenu> {
    private static final String[] KINDS = {"shift", "hide", "telescope", "rotate", "spin", "aim"};
    private static final int LEFT = 10;
    private static final int ROW = 20;
    private static final int TEXT = 170;
    private static final int WIDE = TEXT + 92;

    private final ControllerMenu menu;
    private final StringWidget[] lines = new StringWidget[11];
    private MultiLineTextWidget state;

    public ControllerScreen(ControllerMenu menu, Inventory inventory, Component title) {
        super(title);
        this.menu = menu;
    }

    @Override
    public ControllerMenu getMenu() {
        return menu;
    }

    @Override
    protected void init() {
        int tall = lines.length * ROW - 2;
        int top = Math.max(Panel.PAD, height / 2 - tall / 2);
        sheet(LEFT - Panel.PAD, top - Panel.PAD, WIDE + 2 * Panel.PAD, tall + 2 * Panel.PAD, false);
        for (int i = 0; i < lines.length; i++) {
            lines[i] = addRenderableWidget(new StringWidget(LEFT, top + i * ROW + 5, i < 9 ? TEXT : WIDE, 10,
                    Component.empty(), font));
        }
        // Why a group cannot move takes a sentence: it has the row's height for two lines.
        state = addRenderableWidget(new MultiLineTextWidget(LEFT, top + 9 * ROW + 1, Component.empty(), font)
                .setMaxWidth(WIDE));
        buttons(top, "<", ControllerMenu.PREVIOUS_GROUP, ">", ControllerMenu.NEXT_GROUP);
        add(LEFT + TEXT + 48, top, "+", ControllerMenu.ADD_GROUP);
        add(LEFT + TEXT + 72, top, "x", ControllerMenu.DELETE_GROUP);
        buttons(top + ROW, "<", ControllerMenu.PREVIOUS_KIND, ">", ControllerMenu.NEXT_KIND);
        add(LEFT + TEXT, top + 2 * ROW, ">", ControllerMenu.NEXT_WAY);
        buttons(top + 3 * ROW, "-", ControllerMenu.LESS_DISTANCE, "+", ControllerMenu.MORE_DISTANCE);
        buttons(top + 4 * ROW, "-", ControllerMenu.LESS_DELAY, "+", ControllerMenu.MORE_DELAY);
        buttons(top + 5 * ROW, "-", ControllerMenu.LESS_SPEED, "+", ControllerMenu.MORE_SPEED);
        buttons(top + 6 * ROW, "-", ControllerMenu.LESS_THICKNESS, "+", ControllerMenu.MORE_THICKNESS);
        add(LEFT + TEXT, top + 7 * ROW, ">", ControllerMenu.SIGNAL);
        add(LEFT + TEXT, top + 8 * ROW, ">", ControllerMenu.TOGGLE_PREVIEW);
        show();
    }

    private void buttons(int y, String less, int first, String more, int second) {
        add(LEFT + TEXT, y, less, first);
        add(LEFT + TEXT + 24, y, more, second);
    }

    private void add(int x, int y, String label, int button) {
        addRenderableWidget(Button.builder(Component.literal(label), pressed -> press(button)).bounds(x, y, 20, 18)
                .build());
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
        int kind = Math.floorMod(menu.get(ControllerMenu.KIND), KINDS.length);
        Component way = Component.translatable("astrafabrica.motion.way."
                + Direction.values()[Math.floorMod(menu.get(ControllerMenu.WAY), 6)].getSerializedName());
        int distance = menu.get(ControllerMenu.DISTANCE);
        set(0, "group", menu.get(ControllerMenu.GROUP) + 1, menu.get(ControllerMenu.GROUPS),
                menu.get(ControllerMenu.BLOCKS));
        set(1, "kind", Component.translatable("astrafabrica.screen.kind." + KINDS[kind]));
        set(2, kind >= 3 ? "axis" : "way", way);
        set(3, kind == 3 ? "angle" : "distance", kind == 3 ? Math.min(distance, 2) * 90 : distance);
        set(4, "delay", seconds(menu.get(ControllerMenu.DELAY)));
        set(5, "speed", menu.get(ControllerMenu.SPEED));
        set(6, "thickness", menu.get(ControllerMenu.THICKNESS));
        set(7, menu.get(ControllerMenu.HELD) == 1 ? "held" : "toggled");
        set(8, menu.get(ControllerMenu.PREVIEW) == 1 ? "preview_on" : "preview_off");
        int reason = menu.get(ControllerMenu.REASON);
        int busy = menu.get(ControllerMenu.BUSY);
        Component why = busy == 2 ? Component.translatable("astrafabrica.screen.spinning")
                : busy == 1 ? Component.translatable("astrafabrica.screen.open")
                : reason > 0 && reason <= ControllerMenu.REASONS.size() ? Component.translatable(
                        "astrafabrica.motion.stopped." + ControllerMenu.REASONS.get(reason - 1))
                : Component.translatable("astrafabrica.screen.ready");
        state.setMessage(Panel.ink(why));
        lines[10].setMessage(Panel.ink(Energy.line(menu.get(ControllerMenu.ENDLESS) == 1,
                menu.wide(ControllerMenu.STORED), menu.wide(ControllerMenu.CAPACITY))));
    }

    private static String seconds(int ticks) {
        return ticks / 20 + "." + ticks % 20 * 5 / 10;
    }

    private void set(int line, String key, Object... values) {
        lines[line].setMessage(Panel.ink(Component.translatable("astrafabrica.screen." + key, values)));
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
