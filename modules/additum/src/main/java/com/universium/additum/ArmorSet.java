package com.universium.additum;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One armor set, read from config/additum/sets/*.json. */
public final class ArmorSet {
    private static final List<String> BONES =
            List.of("head", "body", "left_arm", "right_arm", "left_leg", "right_leg");

    public String id;
    public String model;
    public boolean fire_resistant = false;
    public String rarity = "common";
    public Material material = new Material();
    public List<String> repair = new ArrayList<>();
    /**
     * Instead of a model: an armor look the game already has, such as minecraft:leather (which can be dyed). It is
     * drawn by the game itself and needs neither a .glb nor MCglTF.
     */
    public String look;
    public Transform transform = new Transform();
    /**
     * Thickness of a body part that a worn piece hides but cannot hide yet, because another piece of the set that
     * belongs there is missing. 1 leaves it as it is.
     */
    public float shrink = 0.7f;
    /** Keys: helmet, chestplate, leggings, boots. Any subset is allowed. */
    public Map<String, Piece> pieces = new LinkedHashMap<>();

    public static final class Material {
        public int durability = 37;
        public int enchantability = 15;
        public float toughness = 3.0f;
        public float knockback_resistance = 0.1f;
        public String equip_sound = "minecraft:item.armor.equip_netherite";
    }

    /** Offset is in blocks, in model (glTF) axes: +X wearer's left, +Y up, +Z forward. */
    public static class Transform {
        public float scale = 1.0f;
        /** Degrees around the bone pivot: X (pitch), Y (yaw), Z (roll). */
        public float[] rotation = {0, 0, 0};
        public float[] offset = {0, 0, 0};
    }

    public static final class Part extends Transform {
        public String node;
        /** head, body, left_arm, right_arm, left_leg or right_leg */
        public String bone;
        public transient int scene;
    }

    public static final class Piece extends Obtainable {
        public int defense;
        /** Light the worn piece gives off, 0 to 15; 0: none. */
        public int light;
        public List<Part> parts = new ArrayList<>();
        /** Bones of the wearer's body that are not drawn while this piece is worn. */
        public List<String> hide = new ArrayList<>();
    }

    /**
     * For a model made of one half, or with one good side: sides such as "+z" that are shown reflected on the other
     * side of the model's origin too, at most one per axis.
     */
    public List<String> mirror = new ArrayList<>();

    void validate() throws IOException {
        Guard.require(Guard.id(id), "set \"id\" must use a-z, 0-9 and _");
        // Without a model the armor cannot be seen on the wearer; only its icons, stats and light remain.
        Guard.require(model == null || Guard.fileName(model, ".glb"),
                id + ": \"model\" is a .glb file name (letters, digits, - and _)");
        Guard.require(look == null || model == null && Definitions.identifier(look),
                id + ": \"look\" is an armor look such as minecraft:leather and replaces \"model\"");
        GlbMirror.check(mirror, id);
        Guard.require(!pieces.isEmpty(), id + ": \"pieces\" is empty");
        Guard.range(material.durability, 1, 100_000, id + ": durability");
        Guard.range(material.enchantability, 1, 1000, id + ": enchantability");
        Guard.range(material.toughness, 0, 1000, id + ": toughness");
        Guard.range(material.knockback_resistance, 0, 1, id + ": knockback_resistance");
        Guard.require(Definitions.identifier(material.equip_sound), id + ": invalid equip_sound");
        Guard.require(repair.size() <= 32, id + ": too many repair items");
        for (String item : repair) Guard.require(Definitions.identifier(item), id + ": invalid repair item");
        check(transform);
        Guard.range(shrink, 0.1f, 1, id + ": shrink");
        for (var entry : pieces.entrySet()) {
            if (entry.getValue() != null) Emitter.validate(entry.getValue().particles, id + ": " + entry.getKey());
            Guard.require(List.of("helmet", "chestplate", "leggings", "boots").contains(entry.getKey()),
                    id + ": unknown piece " + entry.getKey());
            Piece piece = entry.getValue();
            Guard.range(piece.defense, 0, 1000, id + ": defense");
            // Equipment behaves as in the game: into the world only on an armor stand or another mod's display.
            Guard.require(piece.place == null, id + ": armor cannot have \"place\"; remove it from " + entry.getKey());
            Guard.range(piece.light, 0, 15, id + ": light");
            if (model == null) {
                Guard.require(piece.parts.isEmpty() && piece.hide.isEmpty(),
                        id + ": a set without a model has no \"parts\" or \"hide\"");
            } else {
                Guard.require(!piece.parts.isEmpty() && piece.parts.size() <= 16 && piece.hide.size() <= 16,
                        id + ": a piece has 1 to 16 parts");
            }
            for (String bone : piece.hide) Guard.require(BONES.contains(bone), id + ": unknown bone " + bone);
            for (Part part : piece.parts) {
                Guard.require(part.node != null, id + ": a part has no \"node\"");
                Guard.require(part.bone != null && BONES.contains(part.bone), id + ": unknown bone " + part.bone);
                check(part);
            }
        }
    }

    private void check(Transform t) throws IOException {
        Guard.range(t.scale, 0.01f, 16, id + ": scale");
        Guard.require(t.rotation.length == 3 && t.offset.length == 3, id + ": rotation and offset have 3 values");
        for (float value : t.rotation) Guard.range(value, -3600, 3600, id + ": rotation");
        for (float value : t.offset) Guard.range(value, -16, 16, id + ": offset");
    }
}
