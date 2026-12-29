package com.universium.astraporta.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;

/** What the screens of a gate say alike. */
final class Words {
    private Words() {
    }

    static Component name(String group, String value) {
        return Component.translatable("astraporta." + group + "." + value.toLowerCase(Locale.ROOT));
    }

    static Component onOff(boolean on) {
        return Component.translatable(on ? "astraporta.screen.on" : "astraporta.screen.off");
    }

    static List<String> strings(CompoundTag view, String key) {
        ListTag list = view.getListOrEmpty(key);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            out.add(list.getStringOr(i, ""));
        }
        return out;
    }

    static String number(long value) {
        return String.format(Locale.ROOT, "%,d", value).replace(',', ' ');
    }

    /** The state of the connection, as every device shows it. */
    static List<Component> connection(CompoundTag view) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("astraporta.screen.state", name("state", view.getStringOr("state", "idle"))));
        String destination = view.getStringOr("destination", "");
        if (!destination.isEmpty()) {
            // While dialing, only the characters entered so far show.
            int typed = view.getStringOr("state", "").equals("DIALING")
                    ? Math.min(view.getIntOr("typed", 0), destination.length()) : destination.length();
            lines.add(Component.translatable("astraporta.screen.destination",
                    destination.substring(0, typed) + "_".repeat(destination.length() - typed)));
        }
        if (view.contains("ticksLeft")) {
            lines.add(Component.translatable("astraporta.screen.time", view.getLongOr("ticksLeft", 0) / 20));
        }
        return lines;
    }
}
