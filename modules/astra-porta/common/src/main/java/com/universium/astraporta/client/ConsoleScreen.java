package com.universium.astraporta.client;

import static com.universium.astraporta.client.Words.strings;

import com.universium.astraporta.core.address.Addresses;
import com.universium.astraporta.ui.GateActionPayload;
import com.universium.astraporta.ui.GateControl;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/**
 * The Dialing Console: an address by keypad, computer keyboard or clipboard, dial, close, and how far the dialing is. With a memory
 * module in the Core, the last destinations once more.
 */
public final class ConsoleScreen extends LayeredScreen {
    private static final int WIDE = 200;
    private static final int TALL = 228;
    private static final int COLUMNS = 9;

    private CompoundTag view;
    private List<String> recent;
    private String address = "";
    private @org.jspecify.annotations.Nullable EditBox addressBox;
    private int left;
    private int top;
    private int age;

    public ConsoleScreen(CompoundTag view) {
        super(Component.translatable("astraporta.screen.title", view.getStringOr("address", "")));
        this.view = view;
        this.recent = strings(view, "recent");
    }

    void update(CompoundTag next) {
        view = next;
        if (!strings(next, "recent").equals(recent)) {
            recent = strings(next, "recent");
            rebuildWidgets();
        }
    }

    @Override
    protected void init() {
        left = Math.max(width - WIDE, 0) / 2;
        top = Math.max(height - TALL, 0) / 2;
        addressBox = new EditBox(font, left + 50, top + 18, 100, 18,
                Component.translatable("astraporta.screen.address"));
        addressBox.setMaxLength(Addresses.LENGTH);
        addressBox.setValue(address);
        addressBox.setHint(Component.translatable("astraporta.screen.address"));
        addressBox.setResponder(value -> address = value);
        addRenderableWidget(addressBox);
        String own = view.getStringOr("address", "");
        if (!own.isEmpty()) {
            addRenderableWidget(AddressLabel.at(font, left + 10, top + 6, own));
        }
        String keys = Addresses.ALPHABET;
        for (int i = 0; i < keys.length(); i++) {
            String key = keys.substring(i, i + 1);
            button(10 + i % COLUMNS * 20, 40 + i / COLUMNS * 20, 19, Component.literal(key), () -> type(key));
        }
        button(10, 122, 40, Component.literal("<-"), () -> {
            if (!address.isEmpty()) {
                addressBox.setValue(address.substring(0, address.length() - 1));
            }
        });
        button(52, 122, 68, Component.translatable("astraporta.screen.dial"), () -> send("dial", address));
        button(122, 122, 68, Component.translatable("astraporta.screen.close"), () -> send("close", ""));
        for (int i = 0; i < Math.min(recent.size(), 6); i++) {
            String to = recent.get(i);
            button(10 + i % 3 * 61, 144 + i / 3 * 20, 58, Component.literal(to), () -> send("dial", to));
        }
    }

    @Override
    protected void setInitialFocus() {
        if (addressBox != null) {
            setInitialFocus(addressBox);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return addressBox != null && AddressInput.keyPressed(this, addressBox, event, () -> send("dial", address))
                || super.keyPressed(event);
    }

    /** {@link AddressInput} has already written the key. */
    @Override
    public boolean charTyped(CharacterEvent event) {
        return true;
    }

    private void type(String key) {
        if (address.length() < Addresses.LENGTH && addressBox != null) {
            addressBox.setValue(address + key.toUpperCase(Locale.ROOT));
        }
    }

    private void button(int x, int y, int width, Component label, Runnable action) {
        addRenderableWidget(Button.builder(label, pressed -> action.run()).bounds(left + x, top + y, width, 18)
                .build());
    }

    private void send(String action, String argument) {
        ClientGates.toServer.accept(new GateActionPayload(GateControl.Source.CONSOLE.ordinal(),
                BlockPos.of(view.getLongOr("pos", 0)), view.getStringOr("address", ""), action, argument));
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

    @Override
    void backdrop(GuiGraphicsExtractor graphics) {
        graphics.fill(left, top, left + WIDE, top + TALL, 0xC0101018);
    }

    @Override
    void foreground(GuiGraphicsExtractor graphics) {
        int y = top + 186;
        for (Component line : Words.connection(view)) {
            graphics.text(font, line, left + 10, y, 0xFFE0E0E0);
            y += 10;
        }
        String message = view.getStringOr("message", "");
        if (!message.isEmpty()) {
            graphics.text(font, Component.translatable(message), left + 10, top + 217, 0xFFFFB74D);
        }
    }
}
