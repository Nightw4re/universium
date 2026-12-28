package com.universium.astrafabrica.tech;

import com.universium.astrafabrica.Content;
import net.minecraft.resources.Identifier;

import java.util.Locale;

/**
 * The technologies of the assignment's register, A to T. A card carries the key of one as plain text, so a card of a
 * key this mod does not know stays what it is. Which of them open anything depends on the recipes that are loaded.
 */
public enum Technology {
    A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R, S, T;

    public Identifier key() {
        return Content.id(name().toLowerCase(Locale.ROOT));
    }

    /** The one of a key, or null for a key of somebody else. */
    public static @org.jspecify.annotations.Nullable Technology of(Identifier key) {
        for (Technology technology : values()) {
            if (technology.key().equals(key)) {
                return technology;
            }
        }
        return null;
    }
}
