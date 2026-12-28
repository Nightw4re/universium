package com.universium.additum;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** A plain decorative block, read from config/additum/blocks/*.json. */
public final class BlockDef extends Obtainable {
    public String id;
    public String model;
    /**
     * For a model made of one half, or with one good side: sides such as "+z" that are shown reflected on the other
     * side of the model's origin too, at most one per axis.
     */
    public List<String> mirror = new ArrayList<>();
    public String rarity = "common";

    public BlockDef() {
        icon = "minecraft:item/paper";
    }

    void validate() throws IOException {
        Guard.require(Guard.id(id), "block \"id\" must use a-z, 0-9 and _");
        Guard.require(Guard.fileName(model, ".glb"), id + ": \"model\" is a .glb file name (letters, digits, - and _)");
        GlbMirror.check(mirror, id);
        if (place == null) place = new Place();
        Emitter.validate(particles, id);
        Place.validate(place, id);
    }
}
