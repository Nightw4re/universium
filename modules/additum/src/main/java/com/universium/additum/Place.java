package com.universium.additum;

import java.io.IOException;

/** The "place" object of a definition: how the item behaves as a block. */
public final class Place {
    /** Size of the placed model; companions default to their own scale, everything else to 1. */
    public Float scale;
    /** Degrees added to the facing. */
    public float yaw = 0;
    /** Keys needed to set it down, such as "sneak" or "sprint+alt"; absent: any. */
    public String keys;
    /** The older way to say "keys": "sneak". */
    public boolean sneak = false;
    public float hardness = 1.0f;
    /** 0-15 */
    public int light = 0;
    /** false: walk through it */
    public boolean solid = true;
    /** stone, wood, metal, wool, glass or grass */
    public String sound = "stone";

    static void validate(Place place, String id) throws IOException {
        if (place == null) return;
        if (place.keys == null && place.sneak) place.keys = "sneak";
        if (place.keys != null) place.keys = Keys.normal(place.keys, id + ": place.keys");
    }

    boolean wanted(String held) {
        return keys == null || Keys.covers(held, keys);
    }
}
