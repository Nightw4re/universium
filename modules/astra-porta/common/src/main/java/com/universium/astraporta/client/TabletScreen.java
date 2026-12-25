package com.universium.astraporta.client;

import net.minecraft.network.chat.MutableComponent;
import com.universium.astraporta.ui.GateActionPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;

/**
 * The Portal Tablet: dialing, the shield, keys and the address book. It shows what the server sent and asks the
 * server for everything; it decides nothing itself.
 */
public final class TabletScreen extends LayeredScreen {
    private static final int WIDTH = 320;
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
    private int bookPage;

    public TabletScreen(CompoundTag view) {
        super(Component.translatable("astraporta.screen.title", view.getStringOr("address", "")));
        this.view = view;
        this.layout = layout(view);
    }

    void update(CompoundTag next) {
        view = next;
        String changed = layout(next);
        if (!changed.equals(layout)) {
            layout = changed;
            boolean naming = typingText();
            rebuildWidgets();
            if (naming) {
                setFocused(textBox);
            }
        }
    }

    /** What decides which buttons there are and what they say. */
    private static String layout(CompoundTag view) {
        return String.join("|", view.getStringOr("address", ""), view.getBooleanOr("shieldOn", false) + "",
                view.getListOrEmpty("near").toString(), view.getCompoundOrEmpty("book").toString());
    }

    @Override
    protected void init() {
        left = Math.max(width - WIDTH, 0) / 2;
        top = Math.max(height - 230, 0) / 2;
        int x = left + 132;
        int y = top + 14;

        addressBox = box(x, y, 62, "astraporta.screen.address", address, 7);
        addressBox.setResponder(value -> address = value);
        button(x + 64, y, 60, "astraporta.screen.dial", () -> send("dial", address));
        button(x + 126, y, 60, "astraporta.screen.close", () -> send("close", ""));
        y += ROW;
        textBox = box(x, y, 124, "astraporta.screen.text", text, 48);
        textBox.setResponder(value -> text = value);
        button(x + 126, y, 60, "astraporta.screen.unlock", () -> send("unlock", text));
        y += ROW;
        String own = view.getStringOr("address", "");
        if (!own.isEmpty()) {
            addRenderableWidget(AddressLabel.at(font, left, top + 2, own));
        }
        button(x, y, 186, Component.translatable("astraporta.screen.shield_toggle",
                onOff(view.getBooleanOr("shieldOn", false))), () -> send("shield", ""));
        tablet(x, y + ROW + 6);
    }

    private boolean typingText() {
        return textBox != null && textBox.isFocused();
    }

    @Override
    protected void setInitialFocus() {
        if (addressBox != null) {
            setInitialFocus(addressBox);
        }
    }

    /** The keyboard dials, except while the other box is being typed into. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        return !typingText() && addressBox != null
                && AddressInput.keyPressed(this, addressBox, event, () -> send("dial", address))
                || super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return !typingText() || super.charTyped(event);
    }

    /** The gates in range of the tablet, and its address book. */
    private void tablet(int x, int y) {
        button(x, y, 92, "astraporta.screen.save", () -> send("save", padded(address) + text));
        button(x + 94, y, 92, "astraporta.screen.forget", () -> send("forget", padded(address)));
        y += ROW;
        List<String> near = strings("near");
        nearPage = page(nearPage, near.size(), 2);
        for (int i = 0; i < 2 && nearPage * 2 + i < near.size(); i++) {
            String gate = near.get(nearPage * 2 + i);
            button(x + i * 82, y, 80, Component.literal(gate), () -> send(gate, "refresh", ""));
        }
        if (near.size() > 2) {
            button(x + 166, y, 20, Component.literal(">"), () -> {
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
            button(x, y + i * ROW, entries.size() > 3 ? 164 : 186,
                    Component.literal(entry + " " + book.getStringOr(entry, "")),
                    () -> addressBox.setValue(entry));
        }
        if (entries.size() > 3) {
            button(x + 166, y, 20, Component.literal(">"), () -> {
                bookPage++;
                rebuildWidgets();
            });
        }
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
        graphics.fill(left - 6, top - 4, left + WIDTH + 6, top + 232, 0xC0101018);
    }

    @Override
    void foreground(GuiGraphicsExtractor graphics) {
        int y = top + 16;
        int last = top + 214;
        for (Component line : lines()) {
            for (var part : font.split(line, 124)) {
                if (y > last) {
                    break;
                }
                graphics.text(font, part, left, y, 0xFFE0E0E0);
                y += 10;
            }
        }
        String message = view.getStringOr("message", "");
        if (!message.isEmpty()) {
            graphics.text(font, Component.translatable(message), left + 132, top + 220, 0xFFFFB74D);
        }
    }
}
