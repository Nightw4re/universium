package com.universium.additum;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One file, several looks. Parts named {@code Opt_...} (or with {@code "defaultVisible": false} in their extras) are
 * drawn only when asked for, and {@code KHR_materials_variants} swaps materials. The choice is made on the parsed
 * source before the sanitizer or the baker read it; what nothing uses any more is left out.
 */
final class GlbVariant {
    private static final String VARIANTS = "KHR_materials_variants";

    static void select(JsonObject source, List<String> wear, String variant) throws IOException {
        JsonArray nodes = GlbSanitizer.limited(source, "nodes", 256);
        Set<String> missing = new HashSet<>(wear);
        boolean optional = false;
        boolean[] hidden = new boolean[nodes.size()];
        for (int i = 0; i < nodes.size(); i++) {
            JsonObject node = nodes.get(i).getAsJsonObject();
            if (!optional(node)) continue;
            optional = true;
            String name = node.has("name") ? node.get("name").getAsString() : "";
            if (wear.contains(name)) missing.remove(name);
            else hide(nodes, i, hidden, 0);
        }
        Guard.require(missing.isEmpty(), "the model has no optional part named " + missing);

        JsonObject extensions = source.has("extensions") ? source.getAsJsonObject("extensions") : new JsonObject();
        int chosen = -1;
        if (variant != null) {
            JsonArray names = extensions.has(VARIANTS)
                    ? GlbSanitizer.limited(extensions.getAsJsonObject(VARIANTS), "variants", 64) : new JsonArray();
            for (int i = 0; i < names.size(); i++) {
                if (names.get(i).getAsJsonObject().get("name").getAsString().equals(variant)) chosen = i;
            }
            Guard.require(chosen >= 0, "the model has no variant named " + variant);
        }
        if (!optional && !extensions.has(VARIANTS)) return;

        JsonArray meshes = GlbSanitizer.limited(source, "meshes", 128);
        Set<Integer> drawn = new HashSet<>();
        for (JsonElement node : nodes) {
            JsonElement mesh = node.getAsJsonObject().get("mesh");
            if (mesh != null) drawn.add(GlbSanitizer.index(mesh, meshes.size()));
        }
        List<JsonObject> primitives = new ArrayList<>();
        for (int i = 0; i < meshes.size(); i++) {
            for (JsonElement entry : GlbSanitizer.limited(meshes.get(i).getAsJsonObject(), "primitives", 256)) {
                JsonObject primitive = entry.getAsJsonObject();
                if (!drawn.contains(i)) primitive.remove("material");
                else if (chosen >= 0) swap(primitive, chosen);
                primitives.add(primitive);
            }
        }
        prune(source, primitives);
    }

    private static boolean optional(JsonObject node) {
        if (node.has("name") && node.get("name").getAsString().regionMatches(true, 0, "opt_", 0, 4)) return true;
        if (!node.has("extras") || !node.get("extras").isJsonObject()) return false;
        JsonElement visible = node.getAsJsonObject("extras").get("defaultVisible");
        return visible != null && visible.isJsonPrimitive() && !visible.getAsBoolean();
    }

    /**
     * A part takes everything below it along. The tree has not been checked yet, so every node is visited once:
     * nodes listed as the child of many others would otherwise multiply the work beyond any end.
     */
    private static void hide(JsonArray nodes, int index, boolean[] hidden, int depth) throws IOException {
        Guard.require(depth <= 32, "node tree is too deep");
        if (hidden[index]) return;
        hidden[index] = true;
        JsonObject node = nodes.get(index).getAsJsonObject();
        node.remove("mesh");
        for (JsonElement child : GlbSanitizer.array(node, "children")) {
            hide(nodes, GlbSanitizer.index(child, nodes.size()), hidden, depth + 1);
        }
    }

    private static void swap(JsonObject primitive, int variant) throws IOException {
        if (!primitive.has("extensions")) return;
        JsonObject extensions = primitive.getAsJsonObject("extensions");
        if (!extensions.has(VARIANTS)) return;
        for (JsonElement entry : GlbSanitizer.limited(extensions.getAsJsonObject(VARIANTS), "mappings", 64)) {
            JsonObject mapping = entry.getAsJsonObject();
            for (JsonElement index : GlbSanitizer.limited(mapping, "variants", 64)) {
                if (index.getAsInt() == variant) primitive.add("material", mapping.get("material"));
            }
        }
    }

    /** Keeps the materials the primitives use, their textures and those textures' images, and renumbers them. */
    private static void prune(JsonObject source, List<JsonObject> primitives) throws IOException {
        Kept materials = new Kept(source, "materials");
        Kept textures = new Kept(source, "textures");
        Kept images = new Kept(source, "images");
        for (JsonObject primitive : primitives) materials.renumber(primitive, "material");
        for (JsonObject material : materials.result()) {
            if (material.has("pbrMetallicRoughness")) {
                JsonObject pbr = material.getAsJsonObject("pbrMetallicRoughness");
                for (String key : List.of("baseColorTexture", "metallicRoughnessTexture")) {
                    if (pbr.has(key)) textures.renumber(pbr.getAsJsonObject(key), "index");
                }
            }
            for (String key : List.of("normalTexture", "occlusionTexture", "emissiveTexture")) {
                if (material.has(key)) textures.renumber(material.getAsJsonObject(key), "index");
            }
        }
        for (JsonObject texture : textures.result()) images.renumber(texture, "source");
        for (Kept kept : List.of(materials, textures, images)) kept.store(source);
    }

    /** The entries of one list that something points at. Each is copied, so shared objects are renumbered once. */
    private static final class Kept {
        private final String key;
        private final JsonArray all;
        private final Map<Integer, JsonObject> used = new LinkedHashMap<>();
        private final Map<Integer, Integer> numbers = new LinkedHashMap<>();

        Kept(JsonObject source, String key) {
            this.key = key;
            this.all = GlbSanitizer.array(source, key);
        }

        void renumber(JsonObject reference, String member) throws IOException {
            if (!reference.has(member)) return;
            int old = GlbSanitizer.index(reference.get(member), all.size());
            if (!numbers.containsKey(old)) {
                numbers.put(old, numbers.size());
                used.put(old, all.get(old).getAsJsonObject().deepCopy());
            }
            reference.addProperty(member, numbers.get(old));
        }

        Iterable<JsonObject> result() {
            return used.values();
        }

        void store(JsonObject source) {
            JsonArray kept = new JsonArray();
            used.values().forEach(kept::add);
            if (kept.isEmpty()) source.remove(key);
            else source.add(key, kept);
        }
    }
}
