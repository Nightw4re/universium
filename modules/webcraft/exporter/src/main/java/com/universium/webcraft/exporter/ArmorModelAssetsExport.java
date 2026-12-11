package com.universium.webcraft.exporter;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class ArmorModelAssetsExport {
    private static final int MODEL_LIMIT = 512 * 1024;
    private static final int MESH_LIMIT = 16_384;
    private static final Map<String, String> QUANTUM_SLOTS = Map.of(
            "quantum_helmet", "head", "quantum_chestplate", "chest", "quantum_leggings", "legs", "quantum_boots", "feet");
    private static final Set<String> FTB_ARMOR_SETS = Set.of("adamantite", "aeternium", "aurichalcum");
    private static final Map<String, String> ARMOR_SLOTS = Map.of(
            "helmet", "head", "chestplate", "chest", "leggings", "legs", "boots", "feet");
    private static final Map<String, String> MEKA_SLOTS = Map.of(
            "mekasuit_helmet", "head", "mekasuit_bodyarmor", "chest", "mekasuit_pants", "legs", "mekasuit_boots", "feet");
    private static final Map<String, String> MEKA_TEXTURES = Map.of(
            "2", "mekasuit_player", "3", "mekasuit_armor_body",
            "4", "mekasuit_armor_helmet", "5", "mekasuit_armor_exoskeleton");
    record Part(String texture, String key, JsonArray mesh) {}
    record Model(String slot, List<Part> parts) {}

    @FunctionalInterface
    interface ResourceLoader {
        InputStream open(String id) throws IOException;
    }

    private final ResourceLoader resources;
    private final Map<String, Map<String, JsonArray>> geckoModels = new HashMap<>();
    private Map<String, Map<String, JsonArray>> meka;

    ArmorModelAssetsExport(ResourceLoader resources) {
        this.resources = resources;
    }

    void addSkinVisibility(JsonObject piece, String id) {
        var regions = ArmorSkinVisibility.read(resources, id);
        if (regions != null) piece.add("hideSkin", regions);
    }

    static boolean supports(String id) {
        int separator = id.indexOf(':');
        if (separator < 0) return false;
        var path = id.substring(separator + 1);
        return switch (id.substring(0, separator)) {
            case "advanced_ae" -> QUANTUM_SLOTS.containsKey(path);
            case "ftbarmory" -> ftbArmorSlot(path) != null;
            case "mekanism" -> MEKA_SLOTS.containsKey(path);
            default -> false;
        };
    }

    Model read(String id) {
        try {
            int separator = id.indexOf(':');
            String namespace = id.substring(0, separator);
            String path = id.substring(separator + 1);
            return switch (namespace) {
                case "advanced_ae" -> gecko(id, namespace, "quantum_armor", QUANTUM_SLOTS.get(path));
                case "ftbarmory" -> gecko(id, namespace, path.substring(0, path.lastIndexOf('_')) + "_armor", ftbArmorSlot(path));
                case "mekanism" -> meka(id, path);
                default -> null;
            };
        } catch (IOException | RuntimeException error) {
            LogUtils.getLogger().warn("Could not export worn armor model for {}", id, error);
            return null;
        }
    }

    private static String ftbArmorSlot(String path) {
        int separator = path.lastIndexOf('_');
        return separator >= 0 && FTB_ARMOR_SETS.contains(path.substring(0, separator))
                ? ARMOR_SLOTS.get(path.substring(separator + 1)) : null;
    }

    private Model gecko(String id, String namespace, String name, String slot) throws IOException {
        if (slot == null) return null;
        String key = namespace + ":" + name;
        var meshes = geckoModels.get(key);
        if (meshes == null) {
            var model = resource(namespace + ":geckolib/models/item/" + name + ".geo.json");
            if (model == null) model = resource(namespace + ":geo/item/" + name + ".geo.json");
            meshes = model == null ? Map.of() : ArmorMeshExport.geckoArmor(model);
            geckoModels.put(key, meshes);
        }
        var mesh = meshes.get(slot);
        if (!valid(mesh)) return null;
        return new Model(slot, List.of(new Part(
                namespace + ":textures/item/" + name + ".png",
                id + "/base", mesh)));
    }

    private Model meka(String id, String path) throws IOException {
        if (meka == null) {
            var model = resource("mekanism:models/entity/mekasuit.obj");
            meka = model == null ? Map.of() : ArmorMeshExport.meka(model);
        }
        String slot = MEKA_SLOTS.get(path);
        var meshes = meka.get(slot);
        if (meshes == null || meshes.isEmpty()) return null;
        var parts = new ArrayList<Part>();
        for (var entry : meshes.entrySet()) {
            var material = MEKA_TEXTURES.get(entry.getKey());
            if (material == null || !valid(entry.getValue())) return null;
            parts.add(new Part("mekanism:textures/entity/armor/" + material + ".png",
                    id + "/" + material, entry.getValue()));
        }
        return new Model(slot, parts);
    }

    private StringReader resource(String path) throws IOException {
        try (var input = resources.open(path)) {
            if (input == null) return null;
            byte[] data = input.readNBytes(MODEL_LIMIT + 1);
            if (data.length > MODEL_LIMIT) throw new IOException("Armor model exceeds the export limit: " + path);
            return new StringReader(new String(data, StandardCharsets.UTF_8));
        }
    }

    private static boolean valid(JsonArray mesh) {
        return mesh != null && !mesh.isEmpty() && mesh.size() <= MESH_LIMIT && mesh.size() % 32 == 0;
    }
}
