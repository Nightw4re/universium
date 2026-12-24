package com.universium.astraporta.neoforge;

import com.universium.astraporta.Option;
import com.universium.astraporta.Settings;
import java.util.EnumMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/** The server configuration of the mod. */
final class ServerConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final Map<Option, ModConfigSpec.ConfigValue<? extends Number>> VALUES = new EnumMap<>(Option.class);
    private static final ModConfigSpec.BooleanValue VISION;
    static final ModConfigSpec SPEC;

    static {
        String section = null;
        for (Option option : Option.values()) {
            if (!option.section.equals(section)) {
                if (section != null) {
                    BUILDER.pop();
                }
                section = option.section;
                BUILDER.comment(Option.sectionComment(section)).push(section);
            }
            BUILDER.comment(option.comment);
            VALUES.put(option, switch (option.fallback) {
                case Integer i -> BUILDER.defineInRange(option.key, i, option.min.intValue(), option.max.intValue());
                case Long l -> BUILDER.defineInRange(option.key, l, option.min.longValue(), option.max.longValue());
                default -> BUILDER.defineInRange(option.key, option.fallback.doubleValue(), option.min.doubleValue(),
                        option.max.doubleValue());
            });
        }
        BUILDER.pop();
        VISION = BUILDER
                .comment("Whether destinations may be seen through gates, where a mod that draws it is installed")
                .define("portalView", true);
        SPEC = BUILDER.build();
    }

    static boolean vision() {
        return SPEC.isLoaded() && VISION.get();
    }

    /** The entry of an option with whole numbers, for the game tests that change it. */
    @SuppressWarnings("unchecked")
    static ModConfigSpec.ConfigValue<Integer> integer(Option option) {
        return (ModConfigSpec.ConfigValue<Integer>) VALUES.get(option);
    }

    private ServerConfig() {
    }

    static Settings read() {
        return SPEC.isLoaded() ? Option.settings(option -> VALUES.get(option).get()) : Settings.DEFAULT;
    }
}
