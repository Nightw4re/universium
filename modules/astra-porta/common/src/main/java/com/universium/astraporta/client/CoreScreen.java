package com.universium.astraporta.client;

import static com.universium.astraporta.client.Words.name;
import static com.universium.astraporta.client.Words.number;
import static com.universium.astraporta.client.Words.onOff;
import static com.universium.astraporta.client.Words.strings;

import com.universium.astraporta.ui.CoreMenu;
import com.universium.astraporta.ui.GateActionPayload;
import com.universium.astraporta.ui.GateControl;
import com.universium.astraporta.ui.GateSkins;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The Core of a gate, which only configures: its modules as an inventory, and pages for how it looks, who may use it
 * and how it is. It shows what the server sent and asks the server for everything.
 */
public final class CoreScreen extends LayeredContainerScreen<CoreMenu> {
    private static final int[] COLOURS = {0x3F76E4, 0x1ABC9C, 0x2ECC71, 0xF1C40F, 0xE67E22, 0xE74C3C, 0x9B59B6,
            0xECF0F1};
    private static final String[] PAGES = {"modules", "look", "access", "info"};
    private static final int WIDE = 176;

    private CompoundTag view = new CompoundTag();
    private String layout = "";
    private String text = "";
    private final List<SkinSlot> skins = new ArrayList<>();
    private int page;
    private int age;
    private @org.jspecify.annotations.Nullable EditBox textBox;

    public CoreScreen(CoreMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDE, 222);
    }

    void update(CompoundTag next) {
        view = next;
        String changed = layout(next);
        if (!changed.equals(layout)) {
            layout = changed;
            rebuildWidgets();
        }
    }

    private static String layout(CompoundTag view) {
        return String.join("|", view.getIntOr("shieldShare", 0) + "", view.getBooleanOr("open", false) + "",
                view.getIntOr("exitSide", 0) + "", view.getIntOr("entrySide", 0) + "",
                view.getBooleanOr("lookThrough", true) + "", view.getBooleanOr("viewable", true) + "",
                view.getBooleanOr("vision", false) + "", view.getCompoundOrEmpty("appearance").toString(),
                view.getListOrEmpty("upgrades").toString(), view.getStringOr("skin_frame", ""),
                view.getStringOr("skin_node", ""), view.getStringOr("skin_node_lit", ""), view.getStringOr("address", ""));
    }

    @Override
    protected void init() {
        super.init();
        textBox = null;
        skins.clear();
        menu.shown = page == 0;
        for (int i = 0; i < PAGES.length; i++) {
            int at = i;
            Button tab = button(8 + i * 41, 16, 39, Component.translatable("astraporta.screen.page." + PAGES[i]),
                    () -> {
                        page = at;
                        rebuildWidgets();
                    });
            tab.active = i != page;
        }
        switch (page) {
            case 0 -> modules();
            case 1 -> look();
            case 2 -> access();
            default -> addressLine(view.getStringOr("address", ""));
        }
    }

    /** The address of this gate, above the other information. */
    private void addressLine(String address) {
        if (!address.isEmpty()) {
            addRenderableWidget(AddressLabel.at(font, leftPos + 8, topPos + 36, address));
        }
    }

    /** The settings of the modules that are in, under their slots. */
    private void modules() {
        int y = 74;
        if (strings(view, "upgrades").contains("shield_module")) {
            button(8, y, 160, Component.translatable("astraporta.screen.shield_share",
                    view.getIntOr("shieldShare", 0)), () -> send("shield_share", ""));
            y += 17;
        }
        if (view.getBooleanOr("vision", false)) {
            button(8, y, 160, Component.translatable("astraporta.screen.look_through",
                    onOff(view.getBooleanOr("lookThrough", true))), () -> send("look_through", ""));
            button(8, y + 17, 160, Component.translatable("astraporta.screen.viewable",
                    onOff(view.getBooleanOr("viewable", true))), () -> send("viewable", ""));
        }
    }

    private void look() {
        CompoundTag look = view.getCompoundOrEmpty("appearance");
        String[] settings = {"opacity", "speed", "ripples", "emissive", "glow", "light", "particles"};
        for (int i = 0; i < settings.length; i++) {
            String setting = settings[i];
            boolean flag = setting.equals("emissive") || setting.equals("glow") || setting.equals("particles");
            Component value = flag ? onOff(look.getBooleanOr(setting, false))
                    : Component.literal(Integer.toString(look.getIntOr(setting, 0)));
            button(8 + i % 2 * 81, 34 + i / 2 * 18, 79,
                    Component.translatable("astraporta.screen.look." + setting, value), () -> send("look", setting));
        }
        button(89, 34 + 3 * 18, 79, Component.translatable("astraporta.screen.color"), this::nextColour);
        skins.clear();
        for (int i = 0; i < GateSkins.PARTS.size(); i++) {
            String part = GateSkins.PARTS.get(i);
            skins.add(addRenderableWidget(new SkinSlot(leftPos + 8 + i * 19, topPos + 106, part,
                    view.getStringOr("skin_" + part, ""),
                    block -> send("skin", block.isEmpty() ? part : part + " " + block))));
        }
        textBox = box(68, 107, 56, "astraporta.screen.tint_text");
        button(126, 107, 42, Component.translatable("astraporta.screen.look.tint"), () -> send("look",
                text.isBlank() ? "tint" : "tint " + text.strip()));
    }

    private void access() {
        button(8, 34, 160, Component.translatable("astraporta.screen.open",
                onOff(view.getBooleanOr("open", false))), () -> send("open", ""));
        textBox = box(8, 52, 160, "astraporta.screen.name_text");
        String[] actions = {"allow", "deny", "create_key", "revoke_key"};
        String[] words = {"allow", "deny", "create_key", "revoke"};
        for (int i = 0; i < actions.length; i++) {
            String action = actions[i];
            button(8 + i * 40, 71, 39, Component.translatable("astraporta.screen." + words[i]),
                    () -> send(action, text));
        }
        button(8, 89, 79, Component.translatable("astraporta.screen.exit_side", side(view.getIntOr("exitSide", 1))),
                () -> send("exit_side", ""));
        button(89, 89, 79, Component.translatable("astraporta.screen.entry_side",
                side(view.getIntOr("entrySide", 0))), () -> send("entry_side", ""));
    }

    private static Component side(int side) {
        return side == 0 ? Component.translatable("astraporta.screen.both")
                : Component.literal(side > 0 ? "+" : "-");
    }

    private void nextColour() {
        int now = view.getIntOr("color", COLOURS[0]);
        int next = 0;
        for (int i = 0; i < COLOURS.length; i++) {
            if (COLOURS[i] == now) {
                next = (i + 1) % COLOURS.length;
            }
        }
        send("color", String.format(Locale.ROOT, "%06X", COLOURS[next]));
    }

    private Button button(int x, int y, int width, Component label, Runnable action) {
        return addRenderableWidget(Button.builder(label, pressed -> action.run())
                .bounds(leftPos + x, topPos + y, width, 16).build());
    }

    private EditBox box(int x, int y, int width, String hint) {
        EditBox box = new EditBox(font, leftPos + x, topPos + y, width, 16, Component.translatable(hint));
        box.setMaxLength(48);
        box.setValue(text);
        box.setHint(Component.translatable(hint));
        box.setResponder(value -> text = value);
        return addRenderableWidget(box);
    }

    private void send(String action, String argument) {
        ClientGates.toServer.accept(new GateActionPayload(GateControl.Source.CORE.ordinal(),
                BlockPos.of(view.getLongOr("pos", 0)), view.getStringOr("address", ""), action, argument));
    }

    /** Where a block can be dropped to set a look; for mods that drag from their item lists. */
    public List<SkinSlot> skinSlots() {
        return List.copyOf(skins);
    }

    /** A block dragged from the inventory is dropped by letting go of the button. */
    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (!menu.getCarried().isEmpty()) {
            skins.stream().filter(slot -> slot.isMouseOver(event.x(), event.y())).findFirst()
                    .ifPresent(slot -> slot.offer(menu.getCarried()));
        }
        return super.mouseReleased(event);
    }

    /** While a box is being typed into, the inventory key is a letter like any other. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (textBox != null && textBox.isFocused() && !event.isEscape()) {
            textBox.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (++age % 20 == 0 && view.contains("address")) {
            send("refresh", "");
        }
    }

    @Override
    void backdrop(GuiGraphicsExtractor graphics) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xE0101018);
        for (Slot slot : menu.slots) {
            if (slot.isActive()) {
                int x = leftPos + slot.x;
                int y = topPos + slot.y;
                graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF5A5A6A);
                graphics.fill(x, y, x + 16, y + 16, 0xFF2A2A34);
            }
        }
    }

    @Override
    void labels(GuiGraphicsExtractor graphics) {
        graphics.text(font, title, 8, 5, 0xFF5ADCFF);
        if (page == 3) {
            int y = 47;
            for (Component line : info()) {
                for (var part : font.split(line, 160)) {
                    if (y <= 116) {
                        graphics.text(font, part, 8, y, 0xFFE0E0E0);
                        y += 10;
                    }
                }
            }
        } else if (page == 2) {
            List<String> keys = strings(view, "keys");
            if (!keys.isEmpty()) {
                var parts = font.split(Component.translatable("astraporta.screen.keys", String.join(", ", keys)), 160);
                for (int i = 0; i < Math.min(2, parts.size()); i++) {
                    graphics.text(font, parts.get(i), 8, 108 + i * 10, 0xFFE0E0E0);
                }
            }
        }
        String message = view.getStringOr("message", "");
        Component status = message.isEmpty()
                ? Component.translatable("astraporta.screen.energy", number(view.getLongOr("energy", 0)),
                        "/ " + number(view.getLongOr("capacity", 0)))
                : Component.translatable(message);
        graphics.text(font, status, 8, 128, message.isEmpty() ? 0xFFB0B0C0 : 0xFFFFB74D);
    }

    private List<Component> info() {
        List<Component> lines = new ArrayList<>(Words.connection(view));
        lines.add(Component.translatable("astraporta.screen.structure",
                name("structure", view.getStringOr("structure", "ok"))));
        if (view.getLongOr("shieldCapacity", 0) > 0) {
            lines.add(Component.translatable("astraporta.screen.shield", number(view.getLongOr("shield", 0))));
        }
        List<String> dangers = strings(view, "dangers");
        dangers.forEach(danger -> lines.add(Component.translatable("astraporta.screen.danger", name("danger", danger))));
        List<String> log = strings(view, "log");
        for (int i = Math.max(0, log.size() - 4); i < log.size(); i++) {
            lines.add(Component.literal(log.get(i)));
        }
        return lines;
    }
}
