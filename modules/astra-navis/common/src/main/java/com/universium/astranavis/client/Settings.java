package com.universium.astranavis.client;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import net.minecraft.client.Minecraft;

/** What a player chose on this computer, kept in {@code config/astranavis-client.properties}. */
public final class Settings {
    /** How the third person view of a pilot turns. */
    public enum CameraMode {
        /** As the mouse turns it. */
        FREE,
        /** Always from behind the ship. */
        BEHIND,
        /** Free, and back behind the ship a while after the mouse rests. */
        RETURN
    }

    private static boolean loaded;
    private static boolean hud = true;
    private static CameraMode camera = CameraMode.RETURN;

    private Settings() {
    }

    public static boolean hud() {
        load();
        return hud;
    }

    public static CameraMode camera() {
        load();
        return camera;
    }

    public static void toggleHud() {
        load();
        hud = !hud;
        save();
    }

    public static CameraMode nextCamera() {
        load();
        camera = CameraMode.values()[(camera.ordinal() + 1) % CameraMode.values().length];
        save();
        return camera;
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/astranavis-client.properties");
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        if (!Files.exists(file())) {
            return;
        }
        Properties read = new Properties();
        try (Reader reader = Files.newBufferedReader(file())) {
            read.load(reader);
            hud = Boolean.parseBoolean(read.getProperty("hud", "true"));
            camera = CameraMode.valueOf(read.getProperty("camera", "RETURN").toUpperCase(Locale.ROOT));
        } catch (IOException | IllegalArgumentException e) {
            // A file that cannot be read leaves the rest at what it was.
        }
    }

    private static void save() {
        Properties kept = new Properties();
        kept.setProperty("hud", Boolean.toString(hud));
        kept.setProperty("camera", camera.name());
        try {
            Files.createDirectories(file().getParent());
            try (Writer writer = Files.newBufferedWriter(file())) {
                kept.store(writer, "Astra Navis");
            }
        } catch (IOException e) {
            // Then it holds only until the game is closed.
        }
    }
}
