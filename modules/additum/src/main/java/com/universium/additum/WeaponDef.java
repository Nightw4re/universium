package com.universium.additum;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A weapon that behaves like the game's own, read from config/additum/weapons/*.json. So far a bow: drawn, loosed,
 * worn out and enchanted as usual, only drawn from a model. It is never set down as a block.
 */
public final class WeaponDef extends Obtainable {
    public String id;
    /** bow */
    public String type = "bow";
    /**
     * A skinned .glb: limbs along X with joints named Limb_Left... and Limb_Right..., the string side towards +Y,
     * the grip at the origin and the nodes StringAnchor_Left and StringAnchor_Right at the tips.
     */
    public String model;
    public String rarity = "rare";
    /** Uses before it breaks; the game's bow has 384. */
    public int durability = 384;
    /** Degrees each limb bends over its whole length at full draw. */
    public float bend = 32;

    /** How large the model is held, seen by others and by the archer. */
    public float scale = 1.8f;
    public float first_person_scale = 1.2f;
    /** Added all around the model, in its own units, to give a slender one more body; 0: as modelled. */
    public float thickness;
    /**
     * For a model made of one half, or with one good side: sides such as "+z" that are shown reflected on the other
     * side of the model's origin too, at most one per axis.
     */
    public List<String> mirror = new ArrayList<>();
    /** The part of the model, by node name, that a smithing table recolours. A model without it has no trim. */
    public String trim = "Trim";
    /** What recolours it, as an item id, and the colour that gives. No smithing template is needed. */
    public Map<String, String> trims = vanillaTrims();
    /** The colour of a bow nobody has recoloured: one of the keys of {@link #trims}. */
    public String trim_default = "minecraft:amethyst_shard";
    /** A PNG in config/additum/icons with only the trim, white, laid over the icon and tinted. */
    public String trim_icon;

    /** The materials of the game's armor trims and their colours. */
    private static Map<String, String> vanillaTrims() {
        Map<String, String> trims = new LinkedHashMap<>();
        trims.put("minecraft:amethyst_shard", "#9A5CC6");
        trims.put("minecraft:iron_ingot", "#ECECEC");
        trims.put("minecraft:gold_ingot", "#DEB12D");
        trims.put("minecraft:copper_ingot", "#B4684D");
        trims.put("minecraft:diamond", "#6EECD2");
        trims.put("minecraft:emerald", "#11A036");
        trims.put("minecraft:lapis_lazuli", "#416E97");
        trims.put("minecraft:redstone", "#971607");
        trims.put("minecraft:quartz", "#E3D4C4");
        trims.put("minecraft:netherite_ingot", "#625859");
        trims.put("minecraft:resin_brick", "#FC7812");
        return trims;
    }

    public WeaponDef() {
        icon = "minecraft:item/bow";
    }

    void validate() throws IOException {
        Guard.require(Guard.id(id), "weapon \"id\" must use a-z, 0-9 and _");
        Guard.require("bow".equals(type), id + ": \"type\" is bow");
        Guard.require(Guard.fileName(model, ".glb"), id + ": \"model\" is a .glb file name (letters, digits, - and _)");
        Guard.require(durability >= 1 && durability <= 100_000, id + ": \"durability\" is 1 to 100000");
        Guard.range(bend, 0, 60, id + ": bend");
        Guard.range(thickness, 0, 0.05f, id + ": thickness");
        GlbMirror.check(mirror, id);
        Guard.range(scale, 0.05f, 4, id + ": scale");
        Guard.range(first_person_scale, 0.05f, 4, id + ": first_person_scale");
        Guard.require(place == null, id + ": a weapon cannot be set down; it goes on an armor stand like any other");
        Guard.require(trim != null && trim.length() <= 128, id + ": \"trim\" is a node name of the model");
        Guard.require(trims != null && !trims.isEmpty() && trims.size() <= 16, id + ": \"trims\" has 1 to 16 materials");
        for (var entry : trims.entrySet()) {
            Guard.require(Definitions.identifier(entry.getKey()) && entry.getKey().contains(":"),
                    id + ": a trim material is an item id like minecraft:diamond");
            Guard.require(entry.getValue() != null && entry.getValue().matches("#[0-9a-fA-F]{6}"),
                    id + ": a trim colour looks like #RRGGBB");
        }
        Guard.require(trims.containsKey(trim_default), id + ": \"trim_default\" is one of \"trims\"");
        Guard.require(trim_icon == null || Guard.fileName(trim_icon, ".png"), id + ": \"trim_icon\" is a PNG file name");
        Emitter.validate(particles, id);
    }
}
