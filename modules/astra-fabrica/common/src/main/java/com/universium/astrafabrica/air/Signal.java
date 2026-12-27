package com.universium.astrafabrica.air;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** What a redstone signal does to a block that holds air or a shield. */
public enum Signal implements StringRepresentable {
    /** Works without a signal and stops with one. */
    STOPS,
    /** Works only with a signal. */
    STARTS,
    IGNORED;

    public static final EnumProperty<Signal> PROPERTY = EnumProperty.create("signal", Signal.class);

    public boolean works(boolean signal) {
        return this == IGNORED || signal == (this == STARTS);
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
