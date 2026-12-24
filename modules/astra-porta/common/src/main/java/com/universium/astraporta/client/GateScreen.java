package com.universium.astraporta.client;

import net.minecraft.network.chat.MutableComponent;
import com.universium.astraporta.ui.GateActionPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;

/**
 * The one screen of a gate, for the Core, a controller and the tablet. It shows what the server sent and asks the
 * server for everything; it decides nothing itself.
 */
public final class GateScreen extends LayeredScreen {
    private static final int[] COLOURS = {0x3F76E4, 0x1ABC9C, 0x2ECC71, 0xF1C40F, 0xE67E22, 0xE74C3C, 0x9B59B6,
            0xECF0F1};
    private static final int WIDTH = 400;
    private static final int ROW = 20;

    private CompoundTag view;
    private String layout;
    private String address = "";
    private String text = "";
    private @org.jspecify.annotations.Nullable EditBox addressBox;
    private @org.jspecify.annotations.Nullable EditBox textBox;
    private int left;
    private int top;
    private int age;
    private int nearPage;
    private boolean lookPage;
    private int bookPage;

    public GateScreen(CompoundTag view) {
        super(Component.translatable("astraporta.screen.title", view.getStringOr("address", "")));
        this.view = view;
        this.layout = layout(view);
    }

    void update(CompoundTag next) {
        view = next;
        String changed = layout(next);
        if (!changed.equals(layout)) {
            layout = changed;
            rebuildWidgets();
        }
    }

    /** What decides which buttons there are and what they say. */
    private static String layout(CompoundTag view) {
        return String.join("|", view.getStringOr("address", ""), view.getBooleanOr("shieldOn", false) + "",
                view.getIntOr("shieldShare", 0) + "", view.getBooleanOr("open", false) + "",
                view.getIntOr("exitSide", 0) + "", view.getIntOr("entrySide", 0) + "",
                view.getListOrEmpty("upgrades").toString(), view.getListOrEmpty("near").toString(),
                view.getCompoundOrEmpty("book").toString(), view.getListOrEmpty("keys").toString());
    }

    @Override
    protected void init() {
        left = Math.max(width - WIDTH, 0) / 2;
        top = Math.max(height - 230, 0) / 2;
        int x = left + 180;
        int y = top + 14;

        addressBox = box(x, y, 90, "astraporta.screen.address", address, 7);
        addressBox.setResponder(value -> address = value);
        button(x + 94, y, 60, "astraporta.screen.dial", () -> send("dial", address));
        button(x + 156, y, 62, "astraporta.screen.close", () -> send("close", ""));
        y += ROW;
        button(x, y + 8 * ROW + 2, 90, Component.translatable(lookPage ? "astraporta.screen.back"
                : "astraporta.screen.look"), () -> {
            lookPage = !lookPage;
            rebuildWidgets();
        });
        if (lookPage) {
            lookButtons(x, y);
            return;
        }
        textBox = box(x, y, 90, "astraporta.screen.text", text, 48);
        textBox.setResponder(value -> text = value);
        button(x + 94, y, 60, "astraporta.screen.unlock", () -> send("unlock", text));
        button(x + 156, y, 62, "astraporta.screen.create_key", () -> send("create_key", text));
        y += ROW;
        button(x, y, 72, "astraporta.screen.allow", () -> send("allow", text));
        button(x + 73, y, 72, "astraporta.screen.deny", () -> send("deny", text));
        button(x + 146, y, 72, "astraporta.screen.revoke", () -> send("revoke_key", text));
        y += ROW;
        button(x, y, 108, Component.translatable("astraporta.screen.shield_toggle",
                onOff(view.getBooleanOr("shieldOn", false))), () -> send("shield", ""));
        button(x + 110, y, 108, Component.translatable("astraporta.screen.shield_share",
                view.getIntOr("shieldShare", 0)), () -> send("shield_share", ""));
        y += ROW;
        button(x, y, 108, Component.translatable("astraporta.screen.open",
                onOff(view.getBooleanOr("open", false))), () -> send("open", ""));
        button(x + 110, y, 108, "astraporta.screen.color", this::nextColour);
        y += ROW;
        button(x, y, 108, Component.translatable("astraporta.screen.exit_side",
                side(view.getIntOr("exitSide", 1))), () -> send("exit_side", ""));
        button(x + 110, y, 108, Component.translatable("astraporta.screen.entry_side",
                side(view.getIntOr("entrySide", 0))), () -> send("entry_side", ""));
        y += ROW;
        // Only with a vision module, and a mod that draws the view: what this gate shows and who may see into it.
        if (view.getBooleanOr("vision", false)) {
            button(x, y, 108, Component.translatable("astraporta.screen.look_through",
                    onOff(view.getBooleanOr("lookThrough", true))), () -> send("look_through", ""));
            button(x + 110, y, 108, Component.translatable("astraporta.screen.viewable",
                    onOff(view.getBooleanOr("viewable", true))), () -> send("viewable", ""));
            y += ROW;
        }
        y += 4;

        // Upgrades: a click takes one out.
        int column = 0;
        for (String id : strings("upgrades")) {
            button(x + column * 110, y, 108, Component.translatable("item.astraporta." + id), () -> send("eject", id));
            if (++column == 2) {
                column = 0;
                y += ROW;
            }
        }
        if (view.getIntOr("source", 0) == 2) {
            tablet();
        }
    }

    /** The gates in range of the tablet, and its address book. */
    private void tablet() {
        int x = left;
        int y = top + 140;
        button(x, y, 84, "astraporta.screen.save", () -> send("save", padded(address) + text));
        button(x + 86, y, 84, "astraporta.screen.forget", () -> send("forget", padded(address)));
        y += ROW;
        List<String> near = strings("near");
        nearPage = page(nearPage, near.size(), 2);
        for (int i = 0; i < 2 && nearPage * 2 + i < near.size(); i++) {
            String gate = near.get(nearPage * 2 + i);
            button(x + i * 75, y, 73, Component.literal(gate), () -> send(gate, "refresh", ""));
        }
        if (near.size() > 2) {
            button(x + 150, y, 20, Component.literal(">"), () -> {
                nearPage++;
                rebuildWidgets();
            });
        }
        y += ROW;
        CompoundTag book = view.getCompoundOrEmpty("book");
        List<String> entries = book.keySet().stream().sorted().toList();
        bookPage = page(bookPage, entries.size(), 3);
        for (int i = 0; i < 3 && bookPage * 3 + i < entries.size(); i++) {
            String entry = entries.get(bookPage * 3 + i);
            button(x, y + i * ROW, entries.size() > 3 ? 148 : 170,
                    Component.literal(entry + " " + book.getStringOr(entry, "")),
                    () -> addressBox.setValue(entry));
        }
        if (entries.size() > 3) {
            button(x + 150, y, 20, Component.literal(">"), () -> {
                bookPage++;
                rebuildWidgets();
            });
        }
    }

    /** One button per setting; each press takes the next value. */
    private void lookButtons(int x, int y) {
        CompoundTag look = view.getCompoundOrEmpty("appearance");
        String[] settings = {"opacity", "speed", "ripples", "emissive", "glow", "light", "particles"};
        for (int i = 0; i < settings.length; i++) {
            String setting = settings[i];
            boolean flag = setting.equals("emissive") || setting.equals("glow") || setting.equals("particles");
            Component value = flag ? onOff(look.getBooleanOr(setting, false))
                    : Component.literal(Integer.toString(look.getIntOr(setting, 0)));
            button(x + i % 2 * 110, y + i / 2 * ROW, 108,
                    Component.translatable("astraporta.screen.look." + setting, value), () -> send("look", setting));
        }
        textBox = box(x, y + 4 * ROW, 90, "astraporta.screen.text", text, 48);
        textBox.setResponder(value -> text = value);
        button(x + 94, y + 4 * ROW, 124, "astraporta.screen.look.tint", () -> send("look",
                text.isBlank() ? "tint" : "tint " + text.strip()));
    }

    /** The page shown, starting over past the last one. */
    private static int page(int page, int entries, int size) {
        return page * size < entries ? page : 0;
    }

    private static String padded(String value) {
        return value.length() >= 7 ? value.substring(0, 7) : value;
    }

    private EditBox box(int x, int y, int width, String hint, String value, int length) {
        EditBox box = new EditBox(font, x, y, width, 18, Component.translatable(hint));
        box.setMaxLength(length);
        box.setValue(value);
        box.setHint(Component.translatable(hint));
        return addRenderableWidget(box);
    }

    private void button(int x, int y, int width, String key, Runnable action) {
        button(x, y, width, Component.translatable(key), action);
    }

    private void button(int x, int y, int width, Component label, Runnable action) {
        addRenderableWidget(Button.builder(label, pressed -> action.run()).bounds(x, y, width, 18).build());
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

    private void send(String action, String argument) {
        send(view.getStringOr("address", ""), action, argument);
    }

    private void send(String gate, String action, String argument) {
        ClientGates.toServer.accept(new GateActionPayload(view.getIntOr("source", 0),
                BlockPos.of(view.getLongOr("pos", 0)), gate, action, argument));
    }

    @Override
    public void tick() {
        super.tick();
        if (++age % 20 == 0) {
            send("refresh", "");
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static Component onOff(boolean on) {
        return Component.translatable(on ? "astraporta.screen.on" : "astraporta.screen.off");
    }

    private static Component side(int side) {
        return side == 0 ? Component.translatable("astraporta.screen.both")
                : Component.literal(side > 0 ? "+" : "-");
    }

    private List<String> strings(String key) {
        ListTag list = view.getListOrEmpty(key);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            out.add(list.getStringOr(i, ""));
        }
        return out;
    }

    private static String number(long value) {
        return String.format(Locale.ROOT, "%,d", value).replace(',', ' ');
    }

    private static Component name(String group, String value) {
        return Component.translatable("astraporta." + group + "." + value.toLowerCase(Locale.ROOT));
    }

    private List<Component> lines() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("astraporta.screen.state", name("state", view.getStringOr("state", "idle"))));
        lines.add(Component.translatable("astraporta.screen.structure",
                name("structure", view.getStringOr("structure", "ok"))));
        lines.add(Component.translatable("astraporta.screen.energy", number(view.getLongOr("energy", 0)), ""));
        lines.add(Component.literal("  / " + number(view.getLongOr("capacity", 0))));
        if (view.getLongOr("shieldCapacity", 0) > 0) {
            lines.add(Component.translatable("astraporta.screen.shield", number(view.getLongOr("shield", 0))));
            lines.add(Component.literal("  / " + number(view.getLongOr("shieldCapacity", 0))));
        }
        String destination = view.getStringOr("destination", "");
        if (!destination.isEmpty()) {
            // While dialing, only the characters entered so far show.
            int typed = view.getStringOr("state", "").equals("DIALING")
                    ? Math.min(view.getIntOr("typed", 0), destination.length()) : destination.length();
            lines.add(Component.translatable("astraporta.screen.destination",
                    destination.substring(0, typed) + "_".repeat(destination.length() - typed)));
        }
        if (view.getLongOr("upkeep", 0) > 0) {
            lines.add(Component.translatable("astraporta.screen.upkeep", number(view.getLongOr("upkeep", 0))));
        }
        if (view.contains("ticksLeft")) {
            lines.add(Component.translatable("astraporta.screen.time", view.getLongOr("ticksLeft", 0) / 20));
        }
        if (view.getBooleanOr("shielded", false)) {
            lines.add(Component.translatable("astraporta.screen.shielded"));
        }
        List<String> log = strings("log");
        for (int i = Math.max(0, log.size() - 3); i < log.size(); i++) {
            lines.add(Component.literal(log.get(i)));
        }
        List<String> dangers = strings("dangers");
        if (!dangers.isEmpty()) {
            MutableComponent joined = Component.empty();
            for (int i = 0; i < dangers.size(); i++) {
                joined.append(i == 0 ? "" : ", ").append(name("danger", dangers.get(i)));
            }
            lines.add(Component.translatable("astraporta.screen.danger", joined));
        }
        List<String> keys = strings("keys");
        if (!keys.isEmpty()) {
            lines.add(Component.translatable("astraporta.screen.keys", String.join(", ", keys)));
        }
        return lines;
    }

    @Override
    void backdrop(GuiGraphicsExtractor graphics) {
        graphics.fill(left - 6, top - 4, left + WIDTH + 2, top + 232, 0xC0101018);
    }

    @Override
    void foreground(GuiGraphicsExtractor graphics) {
        // From the view, not the title of the screen: a tablet switches between gates.
        graphics.text(font, Component.translatable("astraporta.screen.title", view.getStringOr("address", "")),
                left, top + 2, 0xFF5ADCFF);
        int y = top + 16;
        // Above the buttons of a tablet there is room for fewer lines.
        int last = view.getIntOr("source", 0) == 2 ? top + 128 : top + 210;
        for (Component line : lines()) {
            for (var part : font.split(line, 174)) {
                if (y > last) {
                    break;
                }
                graphics.text(font, part, left, y, 0xFFE0E0E0);
                y += 10;
            }
        }
        String message = view.getStringOr("message", "");
        if (!message.isEmpty()) {
            graphics.text(font, Component.translatable(message), left + 180, top + 220, 0xFFFFB74D);
        }
    }
}
