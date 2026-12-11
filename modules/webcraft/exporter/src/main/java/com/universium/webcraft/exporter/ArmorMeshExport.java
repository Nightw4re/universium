package com.universium.webcraft.exporter;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bakes the resting pose of supported item models into the armor preview's quad format. */
final class ArmorMeshExport {
    private ArmorMeshExport() {}

    private record Face(int[] corners, Vector3f normal) {}

    private static final Map<String, Face> FACES = Map.of(
            "north", face(1, 0, 3, 2, 0, 0, -1), "south", face(4, 5, 6, 7, 0, 0, 1),
            "west", face(0, 4, 7, 3, -1, 0, 0), "east", face(5, 1, 2, 6, 1, 0, 0),
            "up", face(1, 5, 4, 0, 0, 1, 0), "down", face(3, 7, 6, 2, 0, -1, 0));

    private static Face face(int a, int b, int c, int d, int x, int y, int z) {
        return new Face(new int[]{a, b, c, d}, new Vector3f(x, y, z));
    }

    static Map<String, JsonArray> geckoArmor(Reader input) {
        var model = JsonParser.parseReader(input).getAsJsonObject().getAsJsonArray("minecraft:geometry")
                .get(0).getAsJsonObject();
        var description = model.getAsJsonObject("description");
        float width = description.get("texture_width").getAsFloat();
        float height = description.get("texture_height").getAsFloat();
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("Invalid GeckoLib atlas size");
        var groups = new LinkedHashMap<String, String>();
        var poses = new LinkedHashMap<String, Matrix4f>();
        var meshes = new LinkedHashMap<String, JsonArray>();
        for (var element : model.getAsJsonArray("bones")) {
            var bone = element.getAsJsonObject();
            String name = bone.get("name").getAsString();
            String parent = bone.has("parent") ? bone.get("parent").getAsString() : "";
            String slot = switch (name) {
                case "armorHead" -> "head";
                case "armorBody", "armorLeftArm", "armorRightArm" -> "chest";
                case "armorLeftLeg", "armorRightLeg" -> "legs";
                case "armorLeftBoot", "armorRightBoot" -> "feet";
                // Powered HUD and deployable blades are outside the resting pose.
                case "hud", "blade_left", "blade_right" -> null;
                default -> groups.get(parent);
            };
            groups.put(name, slot);
            var pose = new Matrix4f();
            if (poses.containsKey(parent)) pose.set(poses.get(parent));
            if (bone.has("rotation")) {
                var pivot = vector(bone, "pivot");
                var rotation = vector(bone, "rotation").mul((float) (Math.PI / 180));
                pose.translate(pivot).rotateZYX(rotation.z, rotation.y, rotation.x).translate(-pivot.x, -pivot.y, -pivot.z);
            }
            poses.put(name, pose);
            if (slot == null || !bone.has("cubes")) continue;
            var target = meshes.computeIfAbsent(slot, key -> new JsonArray());
            for (var cube : bone.getAsJsonArray("cubes")) {
                bakeCube(target, cube.getAsJsonObject(), width, height, pose);
            }
        }
        return meshes;
    }

    private static void bakeCube(JsonArray data, JsonObject cube, float width, float height, Matrix4f bonePose) {
        var origin = vector(cube, "origin");
        var size = vector(cube, "size");
        var pivot = vector(cube, "pivot");
        var rotation = vector(cube, "rotation").mul((float) (Math.PI / 180));
        var matrix = new Matrix3f().rotationZYX(rotation.z, rotation.y, rotation.x);
        float inflate = cube.has("inflate") ? cube.get("inflate").getAsFloat() : 0;
        var min = new Vector3f(origin).sub(inflate, inflate, inflate);
        var max = new Vector3f(origin).add(size).add(inflate, inflate, inflate);
        var corners = List.of(
                new Vector3f(min.x, max.y, min.z), new Vector3f(max.x, max.y, min.z),
                new Vector3f(max.x, min.y, min.z), new Vector3f(min.x, min.y, min.z),
                new Vector3f(min.x, max.y, max.z), new Vector3f(max.x, max.y, max.z),
                new Vector3f(max.x, min.y, max.z), new Vector3f(min.x, min.y, max.z));
        var uv = cube.get("uv");
        for (String direction : List.of("north", "south", "west", "east", "up", "down")) {
            var face = FACES.get(direction);
            float[] rect;
            if (uv.isJsonObject()) {
                var mapped = uv.getAsJsonObject().getAsJsonObject(direction);
                if (mapped == null) continue;
                var start = mapped.getAsJsonArray("uv");
                var extent = mapped.getAsJsonArray("uv_size");
                if (extent == null) continue;
                rect = new float[]{component(start, 0), component(start, 1), component(extent, 0), component(extent, 1)};
            } else {
                rect = boxUv(direction, uv.getAsJsonArray(), size);
            }
            if (rect[2] == 0 || rect[3] == 0) continue;
            var normal = bonePose.transformDirection(matrix.transform(new Vector3f(face.normal)));
            for (int index = 0; index < 4; index++) {
                var point = matrix.transform(new Vector3f(corners.get(face.corners[index])).sub(pivot)).add(pivot);
                bonePose.transformPosition(point);
                float u = (rect[0] + (index == 0 || index == 3 ? 0 : rect[2])) / width;
                float v = (rect[1] + (index < 2 ? 0 : rect[3])) / height;
                vertex(data, point.x / 16, (24 - point.y) / 16, point.z / 16, u, v, normal.x, -normal.y, normal.z);
            }
        }
    }

    private static float[] boxUv(String direction, JsonArray uv, Vector3f size) {
        float u = component(uv, 0);
        float v = component(uv, 1);
        float x = size.x, y = size.y, z = size.z;
        return switch (direction) {
            case "west" -> new float[]{u, v + z, z, y};
            case "north" -> new float[]{u + z, v + z, x, y};
            case "east" -> new float[]{u + z + x, v + z, z, y};
            case "south" -> new float[]{u + z * 2 + x, v + z, x, y};
            case "up" -> new float[]{u + z, v, x, z};
            default -> new float[]{u + z + x, v + z, x, -z};
        };
    }

    static Map<String, Map<String, JsonArray>> meka(Reader source) throws IOException {
        var positions = new ArrayList<float[]>();
        var coords = new ArrayList<float[]>();
        var normals = new ArrayList<float[]>();
        var meshes = new LinkedHashMap<String, Map<String, JsonArray>>();
        String group = "";
        String material = "";
        var input = new BufferedReader(source);
        for (String line; (line = input.readLine()) != null;) {
            var words = line.strip().split("\\s+");
            switch (words[0]) {
                case "o", "g" -> group = words[1];
                case "usemtl" -> material = words[1];
                case "v" -> positions.add(numbers(words, 3));
                case "vt" -> coords.add(numbers(words, 2));
                case "vn" -> normals.add(numbers(words, 3));
                case "f" -> {
                    var slots = mekaSlots(group);
                    if (words.length != 5 || slots.isEmpty() || !List.of("2", "3", "4", "5").contains(material)) continue;
                    for (String slot : slots) {
                        var output = meshes.computeIfAbsent(slot, key -> new LinkedHashMap<>())
                                .computeIfAbsent(material, key -> new JsonArray());
                        for (int index = 1; index < words.length; index++) {
                            var ref = words[index].split("/");
                            var p = positions.get(objIndex(ref[0], positions.size()));
                            var uv = coords.get(objIndex(ref[1], coords.size()));
                            var n = normals.get(objIndex(ref[2], normals.size()));
                            // Mekanism rotates the authored model 180 degrees around Z into the humanoid pose.
                            vertex(output, -p[0], 1.5f - p[1], p[2], uv[0], 1 - uv[1], -n[0], -n[1], n[2]);
                        }
                    }
                }
                default -> {}
            }
        }
        return meshes;
    }

    private static List<String> mekaSlots(String group) {
        if (group.startsWith("helmet_")) return List.of("head");
        if (group.startsWith("chest_")) return List.of("chest");
        if (group.startsWith("leggings_")) return List.of("legs");
        if (group.startsWith("boots_")) return List.of("feet");
        if (group.startsWith("shared_chest_leggings_")) return List.of("chest", "legs");
        if (group.startsWith("shared_boots_leggings_")) return List.of("feet", "legs");
        return List.of();
    }

    private static int objIndex(String raw, int size) {
        int value = Integer.parseInt(raw);
        return value < 0 ? size + value : value - 1;
    }

    private static float[] numbers(String[] words, int size) {
        var result = new float[size];
        for (int index = 0; index < size; index++) result[index] = Float.parseFloat(words[index + 1]);
        return result;
    }

    private static Vector3f vector(JsonObject value, String name) {
        var array = value.getAsJsonArray(name);
        return array == null ? new Vector3f() : new Vector3f(component(array, 0), component(array, 1), component(array, 2));
    }

    private static float component(JsonArray values, int index) {
        return values.get(index).getAsFloat();
    }

    private static void vertex(JsonArray data, float... values) {
        for (float value : values) {
            if (!Float.isFinite(value)) throw new IllegalArgumentException("Non-finite armor vertex");
            data.add(Math.round(value * 100000f) / 100000f);
        }
    }
}
