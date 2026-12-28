package com.universium.additum;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * MCglTF draws a whole scene at once, so each wearable part gets a scene of its own,
 * expressed relative to the pivot of the player bone it follows. Geometry is not touched.
 */
final class GlbSplitter {
    private static final int MAGIC = 0x46546C67;
    private static final int JSON_CHUNK = 0x4E4F534A;

    /** Vanilla bone pivots in glTF axes, feet at the origin. */
    static Vector3f pivot(String bone) {
        return switch (bone) {
            case "head", "body" -> new Vector3f(0, 1.5f, 0);
            case "left_arm" -> new Vector3f(0.3125f, 1.375f, 0);
            case "right_arm" -> new Vector3f(-0.3125f, 1.375f, 0);
            case "left_leg" -> new Vector3f(0.11875f, 0.75f, 0);
            case "right_leg" -> new Vector3f(-0.11875f, 0.75f, 0);
            default -> throw new IllegalArgumentException("unknown bone " + bone);
        };
    }

    static byte[] split(byte[] glb, ArmorSet set) throws IOException {
        return split(glb, set, null);
    }

    /** With {@code only}, puts that piece together as worn, in a single scene. */
    static byte[] split(byte[] glb, ArmorSet set, ArmorSet.Piece only) throws IOException {
        ByteBuffer in = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN);
        if (glb.length < 20 || in.getInt(0) != MAGIC || in.getInt(16) != JSON_CHUNK) {
            throw new IOException(set.model + " is not a binary glTF (.glb) file");
        }
        int jsonLength = in.getInt(12);
        JsonObject root = JsonParser.parseString(new String(glb, 20, jsonLength, StandardCharsets.UTF_8)).getAsJsonObject();
        if (root.has("skins")) throw new IOException(set.model + ": skinned models are not supported");

        JsonArray source = root.getAsJsonArray("nodes");
        Matrix4f[] world = new Matrix4f[source.size()];
        boolean[] child = new boolean[source.size()];
        for (var node : source) {
            if (node.getAsJsonObject().has("children")) {
                for (var index : node.getAsJsonObject().getAsJsonArray("children")) child[index.getAsInt()] = true;
            }
        }
        for (int i = 0; i < source.size(); i++) {
            if (!child[i]) place(source, i, new Matrix4f(), world);
        }

        JsonArray nodes = new JsonArray();
        JsonArray scenes = new JsonArray();
        JsonArray assembled = new JsonArray();
        for (ArmorSet.Piece piece : set.pieces.values()) {
            if (only != null && piece != only) continue;
            for (ArmorSet.Part part : piece.parts) {
                int index = find(source, part.node, set.model);
                Vector3f pivot = pivot(part.bone);
                float scale = set.transform.scale * part.scale;
                Matrix4f matrix = new Matrix4f()
                        .translate(set.transform.offset[0] + part.offset[0],
                                set.transform.offset[1] + part.offset[1],
                                set.transform.offset[2] + part.offset[2])
                        .rotateY((float) Math.toRadians(set.transform.rotation[1] + part.rotation[1]))
                        .rotateX((float) Math.toRadians(set.transform.rotation[0] + part.rotation[0]))
                        .rotateZ((float) Math.toRadians(set.transform.rotation[2] + part.rotation[2]))
                        .scale(scale)
                        .translate(-pivot.x, -pivot.y, -pivot.z)
                        .mul(world[index]);
                JsonObject copy = source.get(index).getAsJsonObject().deepCopy();
                copy.remove("translation");
                copy.remove("rotation");
                copy.remove("scale");
                copy.remove("children");
                copy.add("matrix", array(matrix.get(new float[16])));
                if (only != null) {
                    matrix = new Matrix4f().translate(pivot).mul(matrix);
                    copy.add("matrix", array(matrix.get(new float[16])));
                }
                int added = append(source, nodes, copy, index);
                if (only != null) {
                    assembled.add(added);
                    continue;
                }

                JsonArray sceneNodes = new JsonArray();
                sceneNodes.add(added);
                JsonObject scene = new JsonObject();
                scene.add("nodes", sceneNodes);
                part.scene = scenes.size();
                scenes.add(scene);
            }
        }
        if (only != null) {
            JsonObject scene = new JsonObject();
            scene.add("nodes", assembled);
            scenes.add(scene);
        }
        root.add("nodes", nodes);
        root.add("scenes", scenes);
        root.addProperty("scene", 0);
        root.remove("animations");

        return write(root, glb, jsonLength);
    }

    /** Puts the changed JSON back in front of the untouched binary chunk. */
    private static byte[] write(JsonObject root, byte[] glb, int jsonLength) {
        byte[] json = root.toString().getBytes(StandardCharsets.UTF_8);
        int padded = (json.length + 3) & ~3;
        byte[] rest = Arrays.copyOfRange(glb, 20 + jsonLength, glb.length);
        ByteBuffer out = ByteBuffer.allocate(20 + padded + rest.length).order(ByteOrder.LITTLE_ENDIAN);
        out.putInt(MAGIC).putInt(2).putInt(out.capacity()).putInt(padded).putInt(JSON_CHUNK).put(json);
        for (int i = json.length; i < padded; i++) out.put((byte) ' ');
        out.put(rest);
        return out.array();
    }

    /**
     * Wraps the scene so that the model is centred on the origin; with {@code feet} its lowest point is at y = 0.
     * Position, size and facing are then applied while drawing.
     */
    static byte[] anchor(byte[] glb, boolean feet, float[] size) throws IOException {
        ByteBuffer in = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN);
        if (glb.length < 20 || in.getInt(0) != MAGIC || in.getInt(16) != JSON_CHUNK) {
            throw new IOException("not a binary glTF (.glb) file");
        }
        int jsonLength = in.getInt(12);
        JsonObject root = JsonParser.parseString(new String(glb, 20, jsonLength, StandardCharsets.UTF_8)).getAsJsonObject();
        if (root.has("skins")) throw new IOException("skinned models are not supported");

        JsonArray nodes = root.getAsJsonArray("nodes");
        Matrix4f[] world = new Matrix4f[nodes.size()];
        JsonArray roots = root.getAsJsonArray("scenes")
                .get(root.has("scene") ? root.get("scene").getAsInt() : 0).getAsJsonObject().getAsJsonArray("nodes");
        for (var index : roots) place(nodes, index.getAsInt(), new Matrix4f(), world);

        Vector3f min = new Vector3f(Float.MAX_VALUE);
        Vector3f max = new Vector3f(-Float.MAX_VALUE);
        for (int i = 0; i < nodes.size(); i++) {
            JsonObject node = nodes.get(i).getAsJsonObject();
            if (world[i] == null || !node.has("mesh")) continue;
            for (var primitive : root.getAsJsonArray("meshes").get(node.get("mesh").getAsInt())
                    .getAsJsonObject().getAsJsonArray("primitives")) {
                JsonObject accessor = root.getAsJsonArray("accessors")
                        .get(primitive.getAsJsonObject().getAsJsonObject("attributes").get("POSITION").getAsInt())
                        .getAsJsonObject();
                float[] low = floats(accessor, "min", null);
                float[] high = floats(accessor, "max", null);
                for (int corner = 0; corner < 8; corner++) {
                    Vector3f point = world[i].transformPosition(new Vector3f(
                            (corner & 1) == 0 ? low[0] : high[0],
                            (corner & 2) == 0 ? low[1] : high[1],
                            (corner & 4) == 0 ? low[2] : high[2]));
                    min.min(point);
                    max.max(point);
                }
            }
        }

        if (size != null) {
            size[0] = max.x - min.x;
            size[1] = max.y - min.y;
            size[2] = max.z - min.z;
        }
        JsonObject wrapper = new JsonObject();
        wrapper.add("children", roots.deepCopy());
        wrapper.add("translation", array(new float[] {
                -(min.x + max.x) / 2, feet ? -min.y : -(min.y + max.y) / 2, -(min.z + max.z) / 2}));
        JsonArray sceneNodes = new JsonArray();
        sceneNodes.add(nodes.size());
        nodes.add(wrapper);
        JsonObject scene = new JsonObject();
        scene.add("nodes", sceneNodes);
        JsonArray scenes = new JsonArray();
        scenes.add(scene);
        root.add("scenes", scenes);
        root.addProperty("scene", 0);
        root.remove("animations");
        return write(root, glb, jsonLength);
    }

    /** Appends a node followed by copies of its children, keeping every node single-parented. */
    private static int append(JsonArray source, JsonArray target, JsonObject copy, int original) {
        int added = target.size();
        target.add(copy);
        JsonObject node = source.get(original).getAsJsonObject();
        if (node.has("children")) {
            JsonArray children = new JsonArray();
            for (var index : node.getAsJsonArray("children")) {
                int i = index.getAsInt();
                children.add(append(source, target, source.get(i).getAsJsonObject().deepCopy(), i));
            }
            copy.add("children", children);
        }
        return added;
    }

    private static void place(JsonArray nodes, int index, Matrix4f parent, Matrix4f[] world) {
        JsonObject node = nodes.get(index).getAsJsonObject();
        world[index] = new Matrix4f(parent).mul(local(node));
        if (node.has("children")) {
            for (var i : node.getAsJsonArray("children")) place(nodes, i.getAsInt(), world[index], world);
        }
    }

    static Matrix4f local(JsonObject node) {
        if (node.has("matrix")) return new Matrix4f().set(floats(node, "matrix", null));
        float[] t = floats(node, "translation", new float[] {0, 0, 0});
        float[] r = floats(node, "rotation", new float[] {0, 0, 0, 1});
        float[] s = floats(node, "scale", new float[] {1, 1, 1});
        return new Matrix4f().translationRotateScale(new Vector3f(t[0], t[1], t[2]),
                new Quaternionf(r[0], r[1], r[2], r[3]), new Vector3f(s[0], s[1], s[2]));
    }

    private static int find(JsonArray nodes, String name, String model) throws IOException {
        for (int i = 0; i < nodes.size(); i++) {
            JsonObject node = nodes.get(i).getAsJsonObject();
            if (node.has("name") && node.get("name").getAsString().equals(name)) return i;
        }
        throw new IOException(model + " has no node named " + name);
    }

    private static float[] floats(JsonObject node, String key, float[] fallback) {
        if (!node.has(key)) return fallback;
        JsonArray array = node.getAsJsonArray(key);
        float[] values = new float[array.size()];
        for (int i = 0; i < values.length; i++) values[i] = array.get(i).getAsFloat();
        return values;
    }

    private static JsonArray array(float[] values) {
        JsonArray array = new JsonArray();
        for (float value : values) array.add(value);
        return array;
    }
}
