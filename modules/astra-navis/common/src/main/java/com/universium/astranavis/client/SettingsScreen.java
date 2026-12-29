package com.universium.astranavis.client;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** The choices of {@link Settings}, each a button that goes to the next. */
public final class SettingsScreen extends Screen {
    public SettingsScreen() {
        super(Component.translatable("astranavis.settings"));
    }

    @Override
    protected void init() {
        row(0, () -> text("hud", Settings.hud() ? "on" : "off"), Settings::toggleHud);
        row(1, () -> text("camera", name(Settings.camera())), Settings::nextCamera);
        row(2, () -> text("exhaust", name(Settings.exhaust())), Settings::nextExhaust);
        row(3, () -> text("shields", name(Settings.shields())), Settings::nextShields);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(width / 2 - 100, height / 4 + 120, 200, 20).build());
    }

    private void row(int row, Supplier<Component> label, Runnable next) {
        addRenderableWidget(Button.builder(label.get(), button -> {
            next.run();
            button.setMessage(label.get());
        }).bounds(width / 2 - 150, height / 4 + row * 24, 300, 20).build());
    }

    private static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private static Component text(String what, String value) {
        return Component.translatable("astranavis.settings." + what,
                Component.translatable("astranavis.settings." + what + "." + value));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
