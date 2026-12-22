package com.universium.additum;

import java.io.IOException;

/** A plain decorative block, read from config/additum/blocks/*.json. */
public final class BlockDef extends Obtainable {
    public String id;
    public String model;
    public String rarity = "common";

    public BlockDef() {
        icon = "minecraft:item/paper";
    }

    void validate() throws IOException {
        Guard.require(Guard.id(id), "block \"id\" must use a-z, 0-9 and _");
        Guard.require(Guard.fileName(model, ".glb"), id + ": \"model\" is a .glb file name (letters, digits, - and _)");
        if (place == null) place = new Place();
        Emitter.validate(particles, id);
        Place.validate(place, id);
    }
}
