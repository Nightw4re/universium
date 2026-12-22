package com.universium.additum;

/** The "place" object of a definition: how the item behaves as a block. */
public final class Place {
    /** Size of the placed model; companions default to their own scale, everything else to 1. */
    public Float scale;
    /** Degrees added to the facing. */
    public float yaw = 0;
    /** Place only while sneaking, so that a normal right click keeps its other meaning. */
    public boolean sneak = false;
    public float hardness = 1.0f;
    /** 0-15 */
    public int light = 0;
    /** false: walk through it */
    public boolean solid = true;
    /** stone, wood, metal, wool, glass or grass */
    public String sound = "stone";
}
