package com.universium.astraporta.forge;

import com.universium.astraporta.Option;
import com.universium.astraporta.Settings;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.EnumMap;
import java.util.Map;

/** The server settings file of Forge. */
final class ServerConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    private static final Map<Option, ForgeConfigSpec.ConfigValue<? extends Number>> VALUES =
            new EnumMap<>(Option.class);
    static final ForgeConfigSpec SPEC;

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
        SPEC = BUILDER.build();
    }

    @SuppressWarnings("unchecked")
    static ForgeConfigSpec.ConfigValue<Integer> integer(Option option) {
        return (ForgeConfigSpec.ConfigValue<Integer>) VALUES.get(option);
    }

    static Settings read() {
        return SPEC.isLoaded() ? Option.settings(option -> VALUES.get(option).get()) : Settings.DEFAULT;
    }

    private ServerConfig() {
    }
}
