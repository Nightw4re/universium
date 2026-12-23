package com.universium.additum;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * MCglTF draws static scenes only. This poses an animated (and possibly skinned) model itself and writes one plain
 * scene per frame, so the loader never sees a skin or an animation. Scene 0 is the rest pose; the model is centred
 * on it with its feet at y = 0. The input is as untrusted as in {@link GlbSanitizer}.
 */
final class GlbBaker {
    static final int FPS = 20;
    /** A bow has its rest pose and this many stages up to full draw. */
    static final int DRAW_STAGES = 10;
    private static final int MAX_FRAMES = 500;
    private static final int MAX_VERTEX_FRAMES = 1_500_000;
    private static final int MAX_JOINTS = 256;
    private static final float MAX_SECONDS = 20;
    private static final float MAX_VALUE = 10_000;

    /** {@code clips}: animation name to first scene and number of frames. */
    record Result(byte[] glb, Map<String, int[]> clips, float[] size) {}

    private record Primitive(int node, int skin, float[] positions, float[] normals, float[] weights, int[] joints,
            int uvAccessor, int indexAccessor, int[] indices, Integer material) {}

    private record Skin(int[] joints, Matrix4f[] inverse) {}

    private record Channel(int node, int path, float[] times, float[] values, boolean step) {}

    private final GlbSanitizer model;
    private JsonArray nodes;
    private final List<Skin> skins = new ArrayList<>();
    private final List<Primitive> primitives = new ArrayList<>();
    private int vertices;

    private GlbBaker(GlbSanitizer model) {
        this.model = model;
    }

    static Result bake(byte[] glb, List<String> clips) throws IOException {
        return bake(glb, clips, List.of(), null);
    }

    static Result bake(byte[] glb, List<String> clips, List<String> wear, String variant) throws IOException {
        GlbSanitizer model = GlbSanitizer.open(glb);
        try {
            GlbVariant.select(model.source, wear, variant);
            return new GlbBaker(model).run(clips);
        } catch (RuntimeException e) {
            throw new IOException("damaged model", e);
        }
    }

    /**
     * The draw stages of a bow: scene 0 of {@code glb} at rest, scene {@link #DRAW_STAGES} fully drawn. The limbs
     * are bent by their joints and a string of unchanging length is added. The model is not moved: its grip stays at
     * the origin. {@code nock[stage]} is where the string is held, for the arrow the client draws there.
     *
     * <p>The trim is not in {@code glb}. {@code trim[stage]} holds its triangles, six numbers for every corner
     * (position and normal), so that it can be drawn in any colour at no further cost; null if there is no trim.
     */
    record Bow(byte[] glb, float[][] trim, float[][] nock) {}

    static Bow bow(byte[] glb, float bend, String trim, float thickness, String mirror) throws IOException {
        GlbSanitizer model = GlbSanitizer.open(glb);
        try {
            return new GlbBaker(model).draw(bend, trim, thickness, mirror);
        } catch (RuntimeException e) {
            throw new IOException("damaged model", e);
        }
    }

    private Bow draw(float bend, String trim, float thickness, String mirror) throws IOException {
        JsonObject source = model.source;
        Guard.require(GlbSanitizer.array(source, "extensionsRequired").isEmpty(), "model requires glTF extensions");
        JsonArray images = model.images();
        JsonArray samplers = model.samplers();
        JsonArray textures = model.textures(images.size(), samplers.size());
        JsonArray materials = model.materials(textures.size());
        nodes = new JsonArray();
        model.nodes(GlbSanitizer.array(source, "meshes").size(), nodes, new JsonArray());
        skins();
        primitives(materials.size());

        List<Integer> left = new ArrayList<>();
        List<Integer> right = new ArrayList<>();
        int[] anchors = {-1, -1};
        for (int i = 0; i < nodes.size(); i++) {
            String name = name(i);
            if (name.equals("StringAnchor_Left")) anchors[0] = i;
            if (name.equals("StringAnchor_Right")) anchors[1] = i;
            if (name.startsWith("Limb_Left")) left.add(i);
            if (name.startsWith("Limb_Right")) right.add(i);
        }
        Guard.require(anchors[0] >= 0 && anchors[1] >= 0, "a bow needs StringAnchor_Left and StringAnchor_Right");
        // The string marks the middle of the bow.
        if (!mirror.isEmpty()) mirror(mirror.equals("+z") ? 1 : -1, origin(world(List.of(), 0)[anchors[0]]).z);
        if (thickness > 0) inflate(thickness);
        Guard.require((long) vertices * (DRAW_STAGES + 1) <= MAX_VERTEX_FRAMES, "model is too large to bake");
        List<Primitive> coloured = primitives.stream().filter(part -> name(part.node).equals(trim)).toList();
        primitives.removeAll(coloured);
        Guard.require(!primitives.isEmpty(), "a bow is more than its trim");

        int string = materials.size();
        materials.add(plain(new float[] {0.75f, 0.72f, 0.8f}));
        Matrix4f[] rest = world(List.of(), 0);
        float half = origin(rest[anchors[0]]).distance(origin(rest[anchors[1]])) / 2;
        Guard.require(half > 0.01f, "the string anchors of a bow lie apart");

        JsonArray meshes = new JsonArray();
        JsonArray outNodes = new JsonArray();
        JsonArray scenes = new JsonArray();
        float[][] trimmed = coloured.isEmpty() ? null : new float[DRAW_STAGES + 1][];
        float[][] nocks = new float[DRAW_STAGES + 1][];
        for (int stage = 0; stage <= DRAW_STAGES; stage++) {
            float drawn = (float) stage / DRAW_STAGES;
            List<Channel> channels = new ArrayList<>();
            // Towards +Y: a limb that reaches to -X turns one way around Z, its partner the other.
            bend(channels, left, -bend * drawn);
            bend(channels, right, bend * drawn);
            frame(channels, 0, new float[3], null, meshes, outNodes, scenes);

            Matrix4f[] world = world(channels, 0);
            if (trimmed != null) trimmed[stage] = corners(coloured, world);
            Vector3f a = origin(world[anchors[0]]);
            Vector3f b = origin(world[anchors[1]]);
            Vector3f nock = new Vector3f(a).add(b).mul(0.5f);
            float across = a.distance(b) / 2;
            nock.y += (float) Math.sqrt(Math.max(0, half * half - across * across));
            JsonArray parts = meshes.get(stage).getAsJsonObject().getAsJsonArray("primitives");
            rod(parts, a, nock, 0.004f, string);
            rod(parts, nock, b, 0.004f, string);
            nocks[stage] = new float[] {nock.x, nock.y, nock.z};
        }

        JsonObject root = new JsonObject();
        root.addProperty("scene", 0);
        GlbSanitizer.put(root, "scenes", scenes);
        GlbSanitizer.put(root, "nodes", outNodes);
        GlbSanitizer.put(root, "meshes", meshes);
        GlbSanitizer.put(root, "materials", materials);
        GlbSanitizer.put(root, "textures", textures);
        GlbSanitizer.put(root, "images", images);
        GlbSanitizer.put(root, "samplers", samplers);
        return new Bow(model.finish(root), trimmed, nocks);
    }

    /**
     * Makes both sides of the plane z = {@code middle} look like the one {@code side} points to: what reaches beyond
     * the plane is flattened onto it and everything is shown a second time, reflected. The faces that only made up
     * the other side are left out.
     */
    private void mirror(int side, float middle) throws IOException {
        Matrix4f[] rest = world(List.of(), 0);
        List<Primitive> result = new ArrayList<>();
        Vector3f point = new Vector3f();
        for (Primitive part : primitives) {
            // Skinned vertices are written where they rest; the others relative to their node.
            Matrix4f out = part.skin >= 0 ? new Matrix4f() : new Matrix4f(rest[part.node]);
            Matrix4f back = new Matrix4f(out).invert();
            Matrix3f turn = out.normal(new Matrix3f());
            Matrix3f turnBack = back.normal(new Matrix3f());
            float[] kept = part.positions.clone();
            float[] reflected = part.positions.clone();
            float[] normals = part.normals.clone();
            boolean[] beyond = new boolean[kept.length / 3];
            boolean[] away = new boolean[kept.length / 3];
            for (int v = 0; v < kept.length / 3; v++) {
                out.transformPosition(point.set(part.positions, v * 3));
                float from = (point.z - middle) * side;
                beyond[v] = from < 0;
                point.z = middle + side * Math.max(0, from);
                back.transformPosition(point).get(kept, v * 3);
                out.transformPosition(point.set(kept, v * 3));
                point.z = 2 * middle - point.z;
                back.transformPosition(point).get(reflected, v * 3);
                turn.transform(point.set(part.normals, v * 3));
                away[v] = point.z * side < 0;
                point.z = -point.z;
                turnBack.transform(point);
                // A model may carry empty normals; they have no direction to keep.
                if (point.lengthSquared() > 1e-12f) point.normalize();
                point.get(normals, v * 3);
            }
            int[] facing = new int[part.indices.length];
            int count = 0;
            for (int i = 0; i < part.indices.length; i += 3) {
                int a = part.indices[i];
                int b = part.indices[i + 1];
                int c = part.indices[i + 2];
                if (beyond[a] && beyond[b] && beyond[c] && away[a] && away[b] && away[c]) continue;
                facing[count++] = a;
                facing[count++] = b;
                facing[count++] = c;
            }
            int[] indices = Arrays.copyOf(facing, count);
            // A reflection turns every triangle over.
            int[] turned = indices.clone();
            for (int i = 0; i < count; i += 3) {
                turned[i + 1] = indices[i + 2];
                turned[i + 2] = indices[i + 1];
            }
            if (count == 0) continue;
            vertices += kept.length / 3;
            Guard.require(vertices <= MAX_VERTEX_FRAMES, "model has too many vertices");
            result.add(new Primitive(part.node, part.skin, kept, part.normals, part.weights, part.joints,
                    part.uvAccessor, model.storeIndices(indices), indices, part.material));
            result.add(new Primitive(part.node, part.skin, reflected, normals, part.weights, part.joints,
                    part.uvAccessor, model.storeIndices(turned), turned, part.material));
        }
        primitives.clear();
        primitives.addAll(result);
    }

    /**
     * Moves every vertex outwards. Corners that lie on each other go the same way, the average of their normals, so
     * faces with normals of their own stay joined.
     */
    private void inflate(float distance) {
        Map<List<Float>, Vector3f> outwards = new LinkedHashMap<>();
        for (Primitive part : primitives) {
            for (int i = 0; i + 3 <= part.positions.length; i += 3) {
                outwards.computeIfAbsent(at(part.positions, i), key -> new Vector3f())
                        .add(part.normals[i], part.normals[i + 1], part.normals[i + 2]);
            }
        }
        for (Primitive part : primitives) {
            for (int i = 0; i + 3 <= part.positions.length; i += 3) {
                Vector3f way = new Vector3f(outwards.get(at(part.positions, i)));
                if (way.lengthSquared() < 1e-12f) continue;
                way.normalize().mul(distance);
                part.positions[i] += way.x;
                part.positions[i + 1] += way.y;
                part.positions[i + 2] += way.z;
            }
        }
    }

    private static List<Float> at(float[] values, int from) {
        return List.of(values[from], values[from + 1], values[from + 2]);
    }

    private String name(int node) {
        JsonObject object = nodes.get(node).getAsJsonObject();
        return object.has("name") ? object.get("name").getAsString() : "";
    }

    private float[] corners(List<Primitive> parts, Matrix4f[] world) throws IOException {
        int total = 0;
        for (Primitive part : parts) total += part.indices.length;
        float[] result = new float[total * 6];
        int at = 0;
        for (Primitive part : parts) {
            float[] positions = new float[part.positions.length];
            float[] normals = new float[part.positions.length];
            pose(part, world, positions, normals);
            for (float value : positions) Guard.range(value, -MAX_VALUE, MAX_VALUE, "posed vertex");
            for (int index : part.indices) {
                System.arraycopy(positions, index * 3, result, at, 3);
                System.arraycopy(normals, index * 3, result, at + 3, 3);
                at += 6;
            }
        }
        return result;
    }

    /** Spreads {@code degrees} around Z evenly over the joints of one limb. */
    private void bend(List<Channel> channels, List<Integer> joints, float degrees) {
        for (int joint : joints) {
            float[] at = values(nodes.get(joint).getAsJsonObject(), "rotation", 0, 0, 0, 1);
            Quaternionf turn = new Quaternionf(at[0], at[1], at[2], at[3]).normalize()
                    .rotateZ((float) Math.toRadians(degrees / joints.size()));
            channels.add(new Channel(joint, 1, new float[] {0}, new float[] {turn.x, turn.y, turn.z, turn.w}, true));
        }
    }

    private static Vector3f origin(Matrix4f world) {
        return world.getTranslation(new Vector3f());
    }

    private static JsonObject plain(float[] colour) {
        JsonArray factor = new JsonArray();
        for (float channel : colour) factor.add(channel);
        factor.add(1);
        JsonObject pbr = new JsonObject();
        pbr.add("baseColorFactor", factor);
        pbr.addProperty("metallicFactor", 0);
        JsonObject material = new JsonObject();
        material.add("pbrMetallicRoughness", pbr);
        material.addProperty("doubleSided", true);
        return material;
    }

    /** A square rod between two points. */
    private void rod(JsonArray parts, Vector3f from, Vector3f to, float half, int material) throws IOException {
        Vector3f along = new Vector3f(to).sub(from);
        if (along.lengthSquared() < 1e-10f) return;
        along.normalize();
        Vector3f side = along.cross(Math.abs(along.x) < 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 0, 1),
                new Vector3f()).normalize().mul(half);
        Vector3f other = along.cross(side, new Vector3f());
        Vector3f[] ring = {new Vector3f(side).add(other), new Vector3f(other).sub(side),
                new Vector3f(side).add(other).negate(), new Vector3f(side).sub(other)};
        float[] positions = new float[4 * 6 * 3];
        int at = 0;
        for (int face = 0; face < 4; face++) {
            Vector3f a = new Vector3f(from).add(ring[face]);
            Vector3f b = new Vector3f(from).add(ring[(face + 1) % 4]);
            Vector3f c = new Vector3f(to).add(ring[(face + 1) % 4]);
            Vector3f d = new Vector3f(to).add(ring[face]);
            for (Vector3f corner : new Vector3f[] {a, b, c, a, c, d}) {
                corner.get(positions, at);
                at += 3;
            }
        }
        int[] indices = new int[at / 3];
        for (int i = 0; i < indices.length; i++) indices[i] = i;
        JsonObject attributes = new JsonObject();
        attributes.addProperty("POSITION", model.store(positions, "VEC3", true));
        attributes.addProperty("NORMAL", model.store(flat(positions), "VEC3", false));
        JsonObject part = new JsonObject();
        part.add("attributes", attributes);
        part.addProperty("indices", model.storeIndices(indices));
        part.addProperty("material", material);
        parts.add(part);
    }

    private Result run(List<String> clips) throws IOException {
        JsonObject source = model.source;
        Guard.require(GlbSanitizer.array(source, "extensionsRequired").isEmpty(), "model requires glTF extensions");
        JsonArray images = model.images();
        JsonArray samplers = model.samplers();
        JsonArray textures = model.textures(images.size(), samplers.size());
        JsonArray materials = model.materials(textures.size());

        nodes = new JsonArray();
        JsonArray roots = new JsonArray();
        model.nodes(GlbSanitizer.array(source, "meshes").size(), nodes, roots);
        skins();
        primitives(materials.size());

        Map<String, List<Channel>> animations = new LinkedHashMap<>();
        Map<String, int[]> table = new LinkedHashMap<>();
        int frames = 1;
        for (String name : clips) {
            List<Channel> channels = channels(name);
            float seconds = 0;
            for (Channel channel : channels) seconds = Math.max(seconds, channel.times[channel.times.length - 1]);
            int count = (int) Math.floor(seconds * FPS + 0.001f) + 1;
            table.put(name, new int[] {frames, count});
            animations.put(name, channels);
            frames += count;
            Guard.require(frames <= MAX_FRAMES, "animations are longer than " + MAX_FRAMES + " frames");
        }
        Guard.require((long) vertices * frames <= MAX_VERTEX_FRAMES, "model and animations are too large to bake");

        JsonArray meshes = new JsonArray();
        JsonArray outNodes = new JsonArray();
        JsonArray scenes = new JsonArray();
        float[] shift = new float[3];
        float[] size = new float[3];
        frame(List.of(), 0, shift, size, meshes, outNodes, scenes);
        for (var animation : animations.entrySet()) {
            int count = table.get(animation.getKey())[1];
            for (int i = 0; i < count; i++) {
                frame(animation.getValue(), (float) i / FPS, shift, null, meshes, outNodes, scenes);
            }
        }

        JsonObject root = new JsonObject();
        root.addProperty("scene", 0);
        GlbSanitizer.put(root, "scenes", scenes);
        GlbSanitizer.put(root, "nodes", outNodes);
        GlbSanitizer.put(root, "meshes", meshes);
        GlbSanitizer.put(root, "materials", materials);
        GlbSanitizer.put(root, "textures", textures);
        GlbSanitizer.put(root, "images", images);
        GlbSanitizer.put(root, "samplers", samplers);
        return new Result(model.finish(root), table, size);
    }

    // ---- input

    private void skins() throws IOException {
        for (JsonElement element : GlbSanitizer.limited(model.source, "skins", 8)) {
            JsonObject skin = element.getAsJsonObject();
            JsonArray list = skin.getAsJsonArray("joints");
            Guard.require(!list.isEmpty() && list.size() <= MAX_JOINTS, "a skin has 1 to " + MAX_JOINTS + " joints");
            int[] joints = new int[list.size()];
            Matrix4f[] inverse = new Matrix4f[joints.length];
            float[] matrices = null;
            if (skin.has("inverseBindMatrices")) {
                matrices = floats(skin.get("inverseBindMatrices"), "MAT4");
                Guard.require(matrices.length == joints.length * 16, "bind matrices do not match the joints");
            }
            for (int i = 0; i < joints.length; i++) {
                joints[i] = GlbSanitizer.index(list.get(i), nodes.size());
                inverse[i] = matrices == null ? new Matrix4f() : new Matrix4f().set(matrices, i * 16);
            }
            skins.add(new Skin(joints, inverse));
        }
    }

    private void primitives(int materials) throws IOException {
        JsonArray meshes = GlbSanitizer.limited(model.source, "meshes", 128);
        JsonArray sourceNodes = GlbSanitizer.array(model.source, "nodes");
        long triangles = 0;
        for (int node = 0; node < sourceNodes.size(); node++) {
            JsonObject object = sourceNodes.get(node).getAsJsonObject();
            if (!object.has("mesh")) continue;
            int skin = object.has("skin") ? GlbSanitizer.index(object.get("skin"), skins.size()) : -1;
            JsonObject mesh = meshes.get(GlbSanitizer.index(object.get("mesh"), meshes.size())).getAsJsonObject();
            for (JsonElement entry : GlbSanitizer.array(mesh, "primitives")) {
                Guard.require(primitives.size() < 64, "too many primitives");
                JsonObject primitive = entry.getAsJsonObject();
                Guard.require(GlbSanitizer.whole(primitive, "mode", 4) == 4, "only triangles are supported");
                JsonObject attributes = primitive.getAsJsonObject("attributes");
                float[] positions = floats(attributes.get("POSITION"), "VEC3");
                int count = positions.length / 3;
                vertices += count;
                Guard.require(vertices <= MAX_VERTEX_FRAMES, "model has too many vertices");
                float[] normals = null;
                if (attributes.has("NORMAL")) {
                    normals = floats(attributes.get("NORMAL"), "VEC3");
                    Guard.require(normals.length == positions.length, "attributes of different length");
                }
                float[] weights = null;
                int[] joints = null;
                if (skin >= 0) {
                    weights = floats(attributes.get("WEIGHTS_0"), "VEC4");
                    joints = integers(attributes.get("JOINTS_0"), "VEC4");
                    Guard.require(weights.length == count * 4 && joints.length == count * 4,
                            "attributes of different length");
                    for (int i = 0; i < count * 4; i += 4) {
                        float sum = 0;
                        for (int k = 0; k < 4; k++) {
                            Guard.require(weights[i + k] >= 0, "negative joint weight");
                            Guard.require(joints[i + k] < skins.get(skin).joints.length, "joint does not exist");
                            sum += weights[i + k];
                        }
                        Guard.require(sum > 0.0001f, "vertex without a joint");
                        for (int k = 0; k < 4; k++) weights[i + k] /= sum;
                    }
                }
                float[] coordinates = null;
                if (attributes.has("TEXCOORD_0")) {
                    coordinates = floats(attributes.get("TEXCOORD_0"), "VEC2");
                    Guard.require(coordinates.length == count * 2, "attributes of different length");
                }
                int[] indices;
                if (primitive.has("indices")) {
                    indices = integers(primitive.get("indices"), "SCALAR");
                    for (int value : indices) Guard.require(value >= 0 && value < count, "index points outside");
                } else {
                    indices = new int[count];
                    for (int i = 0; i < count; i++) indices[i] = i;
                }
                Guard.require(indices.length % 3 == 0, "incomplete triangle");
                triangles += indices.length / 3;
                Guard.require(triangles <= GlbSanitizer.MAX_TRIANGLES, "model has too many triangles");
                if (normals == null) {
                    // Flat faces, as glTF asks for without normals: every corner gets a vertex of its own.
                    Guard.require(vertices - count + indices.length <= MAX_VERTEX_FRAMES, "model has too many vertices");
                    vertices += indices.length - count;
                    positions = corners(positions, indices, 3);
                    normals = flat(positions);
                    if (coordinates != null) coordinates = corners(coordinates, indices, 2);
                    if (weights != null) {
                        weights = corners(weights, indices, 4);
                        int[] each = new int[indices.length * 4];
                        for (int i = 0; i < each.length; i++) each[i] = joints[indices[i / 4] * 4 + i % 4];
                        joints = each;
                    }
                    for (int i = 0; i < indices.length; i++) indices[i] = i;
                }
                int uv = coordinates == null ? -1 : model.store(coordinates, "VEC2", false);
                Integer material = primitive.has("material")
                        ? GlbSanitizer.index(primitive.get("material"), materials) : null;
                primitives.add(new Primitive(node, skin, positions, normals, weights, joints, uv,
                        model.storeIndices(indices), indices, material));
            }
        }
        Guard.require(!primitives.isEmpty(), "model has nothing to draw");
    }

    private static float[] corners(float[] values, int[] indices, int width) {
        float[] result = new float[indices.length * width];
        for (int i = 0; i < indices.length; i++) {
            System.arraycopy(values, indices[i] * width, result, i * width, width);
        }
        return result;
    }

    private static float[] flat(float[] positions) {
        float[] normals = new float[positions.length];
        Vector3f a = new Vector3f();
        Vector3f b = new Vector3f();
        Vector3f c = new Vector3f();
        for (int i = 0; i + 9 <= positions.length; i += 9) {
            a.set(positions, i);
            b.set(positions, i + 3).sub(a);
            c.set(positions, i + 6).sub(a);
            b.cross(c);
            if (b.lengthSquared() > 0) b.normalize();
            for (int corner = 0; corner < 3; corner++) b.get(normals, i + corner * 3);
        }
        return normals;
    }

    private List<Channel> channels(String name) throws IOException {
        JsonObject animation = null;
        for (JsonElement element : GlbSanitizer.limited(model.source, "animations", 64)) {
            JsonObject candidate = element.getAsJsonObject();
            if (candidate.has("name") && candidate.get("name").getAsString().equals(name)) animation = candidate;
        }
        Guard.require(animation != null, "model has no animation named " + name);
        JsonArray samplers = animation.getAsJsonArray("samplers");
        List<Channel> channels = new ArrayList<>();
        for (JsonElement element : GlbSanitizer.limited(animation, "channels", 512)) {
            JsonObject channel = element.getAsJsonObject();
            JsonObject target = channel.getAsJsonObject("target");
            int node = GlbSanitizer.index(target.get("node"), nodes.size());
            Guard.require(!nodes.get(node).getAsJsonObject().has("matrix"), "an animated node uses a matrix");
            int path = switch (target.get("path").getAsString()) {
                case "translation" -> 0;
                case "rotation" -> 1;
                case "scale" -> 2;
                default -> throw new IOException("unsupported animation target");
            };
            JsonObject sampler = samplers.get(GlbSanitizer.index(channel.get("sampler"), samplers.size()))
                    .getAsJsonObject();
            String interpolation = sampler.has("interpolation") ? sampler.get("interpolation").getAsString() : "LINEAR";
            Guard.require(interpolation.equals("LINEAR") || interpolation.equals("STEP"),
                    "only LINEAR and STEP animations are supported");
            float[] times = floats(sampler.get("input"), "SCALAR");
            float[] values = floats(sampler.get("output"), path == 1 ? "VEC4" : "VEC3");
            int width = path == 1 ? 4 : 3;
            Guard.require(values.length == times.length * width, "animation keys do not match");
            for (int i = 0; i < times.length; i++) {
                Guard.require(times[i] >= 0 && times[i] <= MAX_SECONDS && (i == 0 || times[i] > times[i - 1]),
                        "animation times must rise and stay under " + MAX_SECONDS + " seconds");
            }
            if (path == 1) {
                for (int i = 0; i < values.length; i += 4) {
                    float length = values[i] * values[i] + values[i + 1] * values[i + 1]
                            + values[i + 2] * values[i + 2] + values[i + 3] * values[i + 3];
                    Guard.require(length > 0.25f && length < 4, "invalid rotation in an animation");
                }
            }
            channels.add(new Channel(node, path, times, values, interpolation.equals("STEP")));
        }
        Guard.require(!channels.isEmpty(), "empty animation " + name);
        return channels;
    }

    /** A float accessor, or normalized integers turned into floats; every value finite and bounded. */
    private float[] floats(JsonElement reference, String type) throws IOException {
        JsonArray all = GlbSanitizer.array(model.source, "accessors");
        GlbSanitizer.Data data = model.data(GlbSanitizer.index(reference, all.size()));
        Guard.require(data.type().equals(type), "unsupported accessor type");
        ByteBuffer in = ByteBuffer.wrap(data.bytes()).order(ByteOrder.LITTLE_ENDIAN);
        int component = data.component();
        if (component != 5126) {
            boolean normalized = data.accessor().has("normalized") && data.accessor().get("normalized").getAsBoolean();
            Guard.require(normalized && (component == 5121 || component == 5123), "unsupported vertex data");
        }
        float[] values = new float[data.bytes().length / (component == 5126 ? 4 : component == 5123 ? 2 : 1)];
        for (int i = 0; i < values.length; i++) {
            values[i] = switch (component) {
                case 5126 -> in.getFloat();
                case 5123 -> (in.getShort() & 0xFFFF) / 65535f;
                default -> (in.get() & 0xFF) / 255f;
            };
            Guard.range(values[i], -MAX_VALUE, MAX_VALUE, "model value");
        }
        return values;
    }

    private int[] integers(JsonElement reference, String type) throws IOException {
        JsonArray all = GlbSanitizer.array(model.source, "accessors");
        GlbSanitizer.Data data = model.data(GlbSanitizer.index(reference, all.size()));
        int component = data.component();
        Guard.require(data.type().equals(type) && component != 5126, "unsupported accessor type");
        ByteBuffer in = ByteBuffer.wrap(data.bytes()).order(ByteOrder.LITTLE_ENDIAN);
        int[] values = new int[data.bytes().length / (component == 5125 ? 4 : component == 5123 ? 2 : 1)];
        for (int i = 0; i < values.length; i++) {
            values[i] = switch (component) {
                case 5125 -> in.getInt();
                case 5123 -> in.getShort() & 0xFFFF;
                default -> in.get() & 0xFF;
            };
            Guard.require(values[i] >= 0, "number out of range");
        }
        return values;
    }

    // ---- posing

    /** Writes one scene showing the model at {@code time}. The first call also sets {@code shift} and {@code size}. */
    private void frame(List<Channel> channels, float time, float[] shift, float[] size, JsonArray meshes,
            JsonArray outNodes, JsonArray scenes) throws IOException {
        Matrix4f[] world = world(channels, time);
        List<float[]> positions = new ArrayList<>();
        List<float[]> normals = new ArrayList<>();
        Vector3f point = new Vector3f();
        for (Primitive primitive : primitives) {
            float[] outPositions = new float[primitive.positions.length];
            float[] outNormals = primitive.normals == null ? null : new float[primitive.normals.length];
            pose(primitive, world, outPositions, outNormals);
            positions.add(outPositions);
            normals.add(outNormals);
        }

        if (size != null) {
            Vector3f min = new Vector3f(Float.MAX_VALUE);
            Vector3f max = new Vector3f(-Float.MAX_VALUE);
            for (float[] array : positions) {
                for (int i = 0; i < array.length; i += 3) {
                    point.set(array, i);
                    min.min(point);
                    max.max(point);
                }
            }
            shift[0] = -(min.x + max.x) / 2;
            shift[1] = -min.y;
            shift[2] = -(min.z + max.z) / 2;
            size[0] = max.x - min.x;
            size[1] = max.y - min.y;
            size[2] = max.z - min.z;
        }

        JsonArray parts = new JsonArray();
        for (int p = 0; p < primitives.size(); p++) {
            Primitive primitive = primitives.get(p);
            float[] array = positions.get(p);
            for (int i = 0; i < array.length; i++) {
                array[i] += shift[i % 3];
                Guard.range(array[i], -MAX_VALUE, MAX_VALUE, "posed vertex");
            }
            JsonObject attributes = new JsonObject();
            attributes.addProperty("POSITION", model.store(array, "VEC3", true));
            if (normals.get(p) != null) attributes.addProperty("NORMAL", model.store(normals.get(p), "VEC3", false));
            if (primitive.uvAccessor >= 0) attributes.addProperty("TEXCOORD_0", primitive.uvAccessor);
            JsonObject part = new JsonObject();
            part.add("attributes", attributes);
            part.addProperty("indices", primitive.indexAccessor);
            if (primitive.material != null) part.addProperty("material", primitive.material);
            parts.add(part);
        }
        JsonObject mesh = new JsonObject();
        mesh.add("primitives", parts);
        JsonObject node = new JsonObject();
        node.addProperty("mesh", meshes.size());
        meshes.add(mesh);
        JsonArray sceneNodes = new JsonArray();
        sceneNodes.add(outNodes.size());
        outNodes.add(node);
        JsonObject scene = new JsonObject();
        scene.add("nodes", sceneNodes);
        scenes.add(scene);
    }

    /** Where the vertices of one primitive are with the nodes placed as in {@code world}. */
    private void pose(Primitive primitive, Matrix4f[] world, float[] outPositions, float[] outNormals) {
        Vector3f point = new Vector3f();
        Matrix4f[] joints = null;
        if (primitive.skin >= 0) {
            Skin skin = skins.get(primitive.skin);
            joints = new Matrix4f[skin.joints.length];
            for (int j = 0; j < joints.length; j++) {
                joints[j] = new Matrix4f(world[skin.joints[j]]).mul(skin.inverse[j]);
            }
        }
        Matrix4f blend = new Matrix4f();
        Matrix3f turn = new Matrix3f();
        float[] sum = new float[16];
        float[] one = new float[16];
        for (int v = 0; v < primitive.positions.length / 3; v++) {
            if (joints == null) {
                blend.set(world[primitive.node]);
            } else {
                Arrays.fill(sum, 0);
                for (int k = 0; k < 4; k++) {
                    float weight = primitive.weights[v * 4 + k];
                    if (weight == 0) continue;
                    joints[primitive.joints[v * 4 + k]].get(one);
                    for (int m = 0; m < 16; m++) sum[m] += weight * one[m];
                }
                blend.set(sum);
            }
            blend.transformPosition(point.set(primitive.positions, v * 3)).get(outPositions, v * 3);
            if (outNormals != null) {
                blend.get3x3(turn).transform(point.set(primitive.normals, v * 3));
                if (point.lengthSquared() > 1e-12f) point.normalize();
                point.get(outNormals, v * 3);
            }
        }
    }

    /** World transform of every node with the channels applied at {@code time}. */
    private Matrix4f[] world(List<Channel> channels, float time) {
        int count = nodes.size();
        float[][][] local = new float[count][][];
        for (Channel channel : channels) {
            if (local[channel.node] == null) local[channel.node] = new float[3][];
            local[channel.node][channel.path] = sample(channel, time);
        }
        Matrix4f[] world = new Matrix4f[count];
        boolean[] child = new boolean[count];
        for (JsonElement node : nodes) {
            for (JsonElement index : GlbSanitizer.array(node.getAsJsonObject(), "children")) {
                child[index.getAsInt()] = true;
            }
        }
        for (int i = 0; i < count; i++) {
            if (!child[i]) place(i, new Matrix4f(), local, world);
        }
        return world;
    }

    private void place(int index, Matrix4f parent, float[][][] local, Matrix4f[] world) {
        JsonObject node = nodes.get(index).getAsJsonObject();
        Matrix4f own;
        if (local[index] == null) {
            own = GlbSplitter.local(node);
        } else {
            float[] t = local[index][0] != null ? local[index][0] : values(node, "translation", 0, 0, 0);
            float[] r = local[index][1] != null ? local[index][1] : values(node, "rotation", 0, 0, 0, 1);
            float[] s = local[index][2] != null ? local[index][2] : values(node, "scale", 1, 1, 1);
            own = new Matrix4f().translationRotateScale(new Vector3f(t[0], t[1], t[2]),
                    new Quaternionf(r[0], r[1], r[2], r[3]).normalize(), new Vector3f(s[0], s[1], s[2]));
        }
        world[index] = new Matrix4f(parent).mul(own);
        for (JsonElement child : GlbSanitizer.array(node, "children")) {
            place(child.getAsInt(), world[index], local, world);
        }
    }

    private static float[] values(JsonObject node, String key, float... fallback) {
        if (!node.has(key)) return fallback;
        JsonArray array = node.getAsJsonArray(key);
        for (int i = 0; i < fallback.length; i++) fallback[i] = array.get(i).getAsFloat();
        return fallback;
    }

    private static float[] sample(Channel channel, float time) {
        float[] times = channel.times;
        int width = channel.path == 1 ? 4 : 3;
        int next = 0;
        while (next < times.length && times[next] <= time) next++;
        int before = Math.max(0, next - 1);
        float[] result = Arrays.copyOfRange(channel.values, before * width, before * width + width);
        if (channel.step || next == 0 || next >= times.length) return result;
        float mix = (time - times[before]) / (times[next] - times[before]);
        if (channel.path == 1) {
            Quaternionf from = new Quaternionf(result[0], result[1], result[2], result[3]);
            int at = next * 4;
            from.slerp(new Quaternionf(channel.values[at], channel.values[at + 1], channel.values[at + 2],
                    channel.values[at + 3]), mix);
            return new float[] {from.x, from.y, from.z, from.w};
        }
        for (int i = 0; i < width; i++) result[i] += (channel.values[next * width + i] - result[i]) * mix;
        return result;
    }
}
