package com.universium.astraporta.gate;

import net.minecraft.nbt.CompoundTag;
import org.jspecify.annotations.Nullable;

/**
 * How a connected gate looks. {@code opacity} is the percent of the surface, {@code speed} and {@code ripples} run from
 * 0 (still, flat) to 3. {@code tint} colours the lit blocks, or is -1. A glowing block only looks lit; {@code light} is
 * the light it really gives off.
 */
public record Appearance(int opacity, int speed, int ripples, boolean emissive, int tint, boolean glow, int light,
                         boolean particles) {
    public static final Appearance DEFAULT = new Appearance(70, 1, 1, true, -1, false, 10, false);

    /** Whether the lit blocks themselves need anything drawn or emitted. */
    public boolean dressesBlocks() {
        return tint >= 0 || glow || particles;
    }

    /** The next value of a setting, or the same appearance for an unknown one. */
    public Appearance next(String setting) {
        return switch (setting) {
            case "opacity" -> new Appearance(opacity >= 100 ? 10 : opacity + 15, speed, ripples, emissive, tint, glow,
                    light, particles);
            case "speed" -> new Appearance(opacity, (speed + 1) % 4, ripples, emissive, tint, glow, light, particles);
            case "ripples" -> new Appearance(opacity, speed, (ripples + 1) % 4, emissive, tint, glow, light, particles);
            case "emissive" -> new Appearance(opacity, speed, ripples, !emissive, tint, glow, light, particles);
            case "glow" -> new Appearance(opacity, speed, ripples, emissive, tint, !glow, light, particles);
            case "light" -> new Appearance(opacity, speed, ripples, emissive, tint, glow,
                    light >= 15 ? 0 : light + 5, particles);
            case "particles" -> new Appearance(opacity, speed, ripples, emissive, tint, glow, light, !particles);
            default -> this;
        };
    }

    public Appearance tinted(int colour) {
        return new Appearance(opacity, speed, ripples, emissive, colour, glow, light, particles);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("opacity", opacity);
        tag.putInt("speed", speed);
        tag.putInt("ripples", ripples);
        tag.putBoolean("emissive", emissive);
        tag.putInt("tint", tint);
        tag.putBoolean("glow", glow);
        tag.putInt("light", light);
        tag.putBoolean("particles", particles);
        return tag;
    }

    public static Appearance load(@Nullable CompoundTag tag) {
        if (tag == null || tag.isEmpty()) {
            return DEFAULT;
        }
        return new Appearance(Math.clamp(tag.getIntOr("opacity", DEFAULT.opacity), 10, 100),
                Math.clamp(tag.getIntOr("speed", 1), 0, 3), Math.clamp(tag.getIntOr("ripples", 1), 0, 3),
                tag.getBooleanOr("emissive", true), Math.clamp(tag.getIntOr("tint", -1), -1, 0xFFFFFF),
                tag.getBooleanOr("glow", false), Math.clamp(tag.getIntOr("light", DEFAULT.light), 0, 15),
                tag.getBooleanOr("particles", false));
    }
}
