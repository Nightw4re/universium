package com.universium.astraporta.fabric;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Option;
import com.universium.astraporta.Settings;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** The settings file of Fabric servers, {@code config/astraporta.properties}; read whenever a server starts. */
final class FabricSettings {
    private final Map<Option, Number> overrides = new EnumMap<>(Option.class);
    private volatile Settings settings = Settings.DEFAULT;
    private volatile boolean vision = true;

    Settings get() {
        return settings;
    }

    void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("astraporta.properties");
        Properties properties = new Properties();
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, template());
            }
            try (Reader reader = Files.newBufferedReader(file)) {
                properties.load(reader);
            }
        } catch (IOException e) {
            AstraPorta.LOGGER.warn("Using default settings, {} cannot be used", file, e);
        }
        vision = !"false".equals(properties.getProperty("vision.portalView", "true").trim());
        overrides.clear();
        for (Option option : Option.values()) {
            String text = properties.getProperty(option.section + "." + option.key);
            if (text != null) {
                Number value = parse(option, text.trim());
                if (value == null) {
                    AstraPorta.LOGGER.warn("{}: {}.{} = {} is not a number from {} to {}", file, option.section,
                            option.key, text, option.min, option.max);
                } else {
                    overrides.put(option, value);
                }
            }
        }
        apply();
    }

    /** Whether gates that allow it are seen through, when the library that draws the view is installed. */
    boolean vision() {
        return vision;
    }

    /** Changes one value until the next start; null takes the change back. For the game tests. */
    void set(Option option, Number value) {
        if (value == null) {
            overrides.remove(option);
        } else {
            overrides.put(option, value);
        }
        apply();
    }

    Number value(Option option) {
        return overrides.getOrDefault(option, option.fallback);
    }

    private void apply() {
        settings = Option.settings(this::value);
    }

    private static Number parse(Option option, String text) {
        try {
            Number value = switch (option.fallback) {
                case Integer i -> Integer.valueOf(text);
                case Long l -> Long.valueOf(text);
                default -> Double.valueOf(text);
            };
            double number = value.doubleValue();
            return number >= option.min.doubleValue() && number <= option.max.doubleValue() ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String template() {
        StringBuilder text = new StringBuilder("# Astra Porta. Remove the # in front of a line to change it.\n");
        String section = "";
        for (Option option : Option.values()) {
            if (!option.section.equals(section)) {
                section = option.section;
                text.append("\n# ").append(Option.sectionComment(section)).append('\n');
            }
            text.append("# ").append(option.comment).append("\n#").append(option.section).append('.')
                    .append(option.key).append('=').append(option.fallback).append('\n');
        }
        text.append("\n# Views through gates, drawn by Immersive Portals if it is installed.\n#vision.portalView=true\n");
        return text.toString();
    }
}
