package com.universium.additum;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.List;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Lets an author model one half, or one good side. A mirrored side such as {@code "+z"} is kept, what reaches past
 * the plane through the origin of the model is flattened onto it, and everything is shown a second time, reflected.
 * A bow has its plane in z through the string instead.
 * Like {@link GlbVariant} it rewrites the parsed source, before the sanitizer or the baker read and check it.
 */
final class GlbMirror {
    private static final List<String> SIDES = List.of("+x", "-x", "+y", "-y", "+z", "-z");
    private static final List<String> ATTRIBUTES =
            List.of("POSITION", "NORMAL", "TEXCOORD_0", "TEXCOORD_1", "COLOR_0", "JOINTS_0", "WEIGHTS_0");

    /** At most one side of each axis. */
    static void check(List<String> mirror, String id) throws IOException {
        Guard.require(mirror != null && mirror.size() <= 3 && mirror.stream().allMatch(s -> s != null
                && SIDES.contains(s)), id + ": \"mirror\" lists sides out of " + SIDES);
        Guard.require(mirror.stream().map(s -> s.charAt(1)).distinct().count() == mirror.size(),
                id + ": \"mirror\" names an axis twice");
    }

    /** One primitive while it is being doubled: tightly packed bytes per attribute, and the corners. */
    private static final class Part {
        final JsonObject[] accessors = new JsonObject[ATTRIBUTES.size()];
        final byte[][] data = new byte[ATTRIBUTES.size()][];
        int vertices;
        int[] indices;
    }

    private final GlbSanitizer model;
    private final ByteArrayOutputStream added = new ByteArrayOutputStream();
    private final int start;
    /** The same limits the model has to keep anyway, counted before anything is allocated. */
    private long vertices;
    private long corners;

    /** The node whose z is the middle of the model, or null for the origin. */
    private final String centre;
    private final Vector3f middle = new Vector3f();

    private GlbMirror(GlbSanitizer model, String centre) {
        this.model = model;
        this.centre = centre;
        this.start = model.binaryLength();
    }

    static void apply(GlbSanitizer model, List<String> sides) throws IOException {
        apply(model, sides, null);
    }

    static void apply(GlbSanitizer model, List<String> sides, String centre) throws IOException {
        if (sides.isEmpty()) return;
        check(sides, "model");
        new GlbMirror(model, centre).run(sides);
    }

    private void run(List<String> sides) throws IOException {
        JsonObject source = model.source;
        JsonArray nodes = GlbSanitizer.limited(source, "nodes", 256);
        JsonArray meshes = GlbSanitizer.limited(source, "meshes", 128);
        Matrix4f[] world = new Matrix4f[nodes.size()];
        boolean[] child = new boolean[nodes.size()];
        for (JsonElement node : nodes) {
            for (JsonElement index : GlbSanitizer.array(node.getAsJsonObject(), "children")) {
                child[GlbSanitizer.index(index, nodes.size())] = true;
            }
        }
        for (int i = 0; i < nodes.size(); i++) {
            if (!child[i]) place(nodes, i, new Matrix4f(), world, 0);
        }

        for (int i = 0; i < nodes.size(); i++) {
            JsonObject node = nodes.get(i).getAsJsonObject();
            if (centre != null && world[i] != null && node.has("name")
                    && node.get("name").getAsString().equals(centre)) {
                float z = world[i].m32();
                Guard.require(Float.isFinite(z), "the middle of the model is nowhere");
                middle.z = z;
            }
        }

        // A mesh used by several nodes is reflected differently by each, so every node gets its own.
        JsonArray rebuilt = new JsonArray();
        for (int i = 0; i < nodes.size(); i++) {
            JsonObject node = nodes.get(i).getAsJsonObject();
            if (!node.has("mesh")) continue;
            JsonObject mesh = meshes.get(GlbSanitizer.index(node.get("mesh"), meshes.size())).getAsJsonObject();
            // Skinned vertices are written where they rest; the others relative to their node.
            Matrix4f out = node.has("skin") || world[i] == null ? new Matrix4f() : world[i];
            JsonArray primitives = new JsonArray();
            for (JsonElement entry : GlbSanitizer.limited(mesh, "primitives", 256)) {
                JsonObject primitive = doubled(entry.getAsJsonObject(), out, sides);
                if (primitive != null) primitives.add(primitive);
            }
            if (primitives.isEmpty()) {
                // All of it was on the other side.
                node.remove("mesh");
                node.remove("skin");
                continue;
            }
            JsonObject copy = new JsonObject();
            copy.add("primitives", primitives);
            node.addProperty("mesh", rebuilt.size());
            rebuilt.add(copy);
            Guard.require(rebuilt.size() <= 128, "too many parts to mirror");
        }
        source.add("meshes", rebuilt);
        model.extend(added.toByteArray());
    }

    private static void place(JsonArray nodes, int index, Matrix4f parent, Matrix4f[] world, int depth)
            throws IOException {
        Guard.require(depth <= 32, "node tree is too deep");
        if (world[index] != null) return;
        JsonObject node = nodes.get(index).getAsJsonObject();
        world[index] = new Matrix4f(parent).mul(GlbSplitter.local(node));
        for (JsonElement child : GlbSanitizer.array(node, "children")) {
            place(nodes, GlbSanitizer.index(child, nodes.size()), world[index], world, depth + 1);
        }
    }

    private JsonObject doubled(JsonObject primitive, Matrix4f out, List<String> sides) throws IOException {
        Guard.require(GlbSanitizer.whole(primitive, "mode", 4) == 4, "only triangles are supported");
        JsonObject attributes = primitive.getAsJsonObject("attributes");
        Part part = read(attributes, primitive);
        Matrix4f back = new Matrix4f(out).invert();
        Guard.require(back.isFinite(), "a mirrored part has no size");
        for (String side : sides) {
            reflect(part, side.charAt(1) - 'x', side.charAt(0) == '+' ? 1 : -1, out, back);
            if (part.indices.length == 0) return null;
        }

        JsonObject copy = primitive.deepCopy();
        JsonObject kept = new JsonObject();
        for (int a = 0; a < ATTRIBUTES.size(); a++) {
            if (part.data[a] == null) continue;
            JsonObject accessor = part.accessors[a];
            kept.addProperty(ATTRIBUTES.get(a), store(part.data[a], 34962, accessor.get("componentType").getAsInt(),
                    part.vertices, accessor.get("type").getAsString(), accessor.get("normalized")));
        }
        // Tangents would point the wrong way in the reflected half; they are left out.
        copy.add("attributes", kept);
        ByteBuffer indices = ByteBuffer.allocate(part.indices.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int index : part.indices) indices.putInt(index);
        copy.addProperty("indices", store(indices.array(), 34963, 5125, part.indices.length, "SCALAR", null));
        return copy;
    }

    private Part read(JsonObject attributes, JsonObject primitive) throws IOException {
        Part part = new Part();
        for (int a = 0; a < ATTRIBUTES.size(); a++) {
            String name = ATTRIBUTES.get(a);
            if (!attributes.has(name)) continue;
            JsonArray accessors = GlbSanitizer.array(model.source, "accessors");
            GlbSanitizer.Data data = model.data(GlbSanitizer.index(attributes.get(name), accessors.size()));
            if (a == 0) part.vertices = data.count();
            Guard.require(data.count() == part.vertices, "attributes of different length");
            if (a < 2) {
                Guard.require(data.component() == 5126 && data.type().equals("VEC3"), name + " must be float VEC3");
            }
            part.accessors[a] = data.accessor();
            part.data[a] = data.bytes();
        }
        Guard.require(part.data[0] != null, "a mesh without positions");
        if (primitive.has("indices")) {
            JsonArray accessors = GlbSanitizer.array(model.source, "accessors");
            GlbSanitizer.Data data = model.data(GlbSanitizer.index(primitive.get("indices"), accessors.size()));
            Guard.require(data.type().equals("SCALAR") && data.component() != 5126, "indices are whole numbers");
            ByteBuffer in = ByteBuffer.wrap(data.bytes()).order(ByteOrder.LITTLE_ENDIAN);
            part.indices = new int[data.count()];
            for (int i = 0; i < part.indices.length; i++) {
                int value = switch (data.component()) {
                    case 5121 -> in.get() & 0xFF;
                    case 5123 -> in.getShort() & 0xFFFF;
                    default -> in.getInt();
                };
                Guard.require(value >= 0 && value < part.vertices, "index points outside");
                part.indices[i] = value;
            }
        } else {
            part.indices = new int[part.vertices];
            for (int i = 0; i < part.vertices; i++) part.indices[i] = i;
        }
        Guard.require(part.indices.length % 3 == 0, "incomplete triangle");
        return part;
    }

    /** Keeps the side of one axis and adds its reflection. */
    private void reflect(Part part, int axis, int side, Matrix4f out, Matrix4f back) throws IOException {
        int count = part.vertices;
        vertices += 2L * count;
        corners += 2L * part.indices.length;
        Guard.require(vertices <= GlbSanitizer.MAX_VERTICES && corners <= 3L * GlbSanitizer.MAX_TRIANGLES,
                "the mirrored model is too large");
        ByteBuffer positions = ByteBuffer.wrap(part.data[0]).order(ByteOrder.LITTLE_ENDIAN);
        Vector3f[] placed = new Vector3f[count];
        boolean[] beyond = new boolean[count];
        for (int v = 0; v < count; v++) {
            Vector3f point = out.transformPosition(read(positions, v));
            beyond[v] = (point.get(axis) - middle.get(axis)) * side < 0;
            placed[v] = point;
        }
        // A face that only made up the other side is left out.
        int[] facing = new int[part.indices.length];
        int used = 0;
        Vector3f across = new Vector3f();
        for (int i = 0; i < part.indices.length; i += 3) {
            int a = part.indices[i];
            int b = part.indices[i + 1];
            int c = part.indices[i + 2];
            if (beyond[a] && beyond[b] && beyond[c]) {
                new Vector3f(placed[b]).sub(placed[a]).cross(new Vector3f(placed[c]).sub(placed[a]), across);
                if (across.get(axis) * side * Math.signum(out.determinant3x3()) <= 0) continue;
            }
            facing[used++] = a;
            facing[used++] = b;
            facing[used++] = c;
        }
        int[] indices = Arrays.copyOf(facing, 2 * used);
        for (int i = 0; i < used; i += 3) {
            // A reflection turns every triangle over.
            indices[used + i] = facing[i] + count;
            indices[used + i + 1] = facing[i + 2] + count;
            indices[used + i + 2] = facing[i + 1] + count;
        }

        for (int a = 0; a < part.data.length; a++) {
            if (part.data[a] == null) continue;
            byte[] twice = Arrays.copyOf(part.data[a], part.data[a].length * 2);
            System.arraycopy(part.data[a], 0, twice, part.data[a].length, part.data[a].length);
            part.data[a] = twice;
        }
        ByteBuffer moved = ByteBuffer.wrap(part.data[0]).order(ByteOrder.LITTLE_ENDIAN);
        for (int v = 0; v < count; v++) {
            Vector3f point = placed[v];
            if (beyond[v]) point.setComponent(axis, middle.get(axis));
            write(moved, v, back.transformPosition(point, new Vector3f()));
            point.setComponent(axis, 2 * middle.get(axis) - point.get(axis));
            write(moved, count + v, back.transformPosition(point, new Vector3f()));
        }
        if (part.data[1] != null) {
            ByteBuffer normals = ByteBuffer.wrap(part.data[1]).order(ByteOrder.LITTLE_ENDIAN);
            Matrix3f turn = out.normal(new Matrix3f());
            Matrix3f turnBack = back.normal(new Matrix3f());
            for (int v = 0; v < count; v++) {
                Vector3f normal = turn.transform(read(normals, v));
                normal.setComponent(axis, -normal.get(axis));
                turnBack.transform(normal);
                // A model may carry empty normals; they have no direction to keep.
                if (normal.lengthSquared() > 1e-12f) normal.normalize();
                write(normals, count + v, normal);
            }
        }
        part.vertices = 2 * count;
        part.indices = indices;
    }

    private static Vector3f read(ByteBuffer data, int vertex) {
        return new Vector3f(data.getFloat(vertex * 12), data.getFloat(vertex * 12 + 4), data.getFloat(vertex * 12 + 8));
    }

    private static void write(ByteBuffer data, int vertex, Vector3f value) {
        data.putFloat(vertex * 12, value.x).putFloat(vertex * 12 + 4, value.y).putFloat(vertex * 12 + 8, value.z);
    }

    private int store(byte[] bytes, int target, int component, int count, String type, JsonElement normalized) {
        while (added.size() % 4 != 0) added.write(0);
        JsonObject view = new JsonObject();
        view.addProperty("buffer", 0);
        view.addProperty("byteOffset", start + added.size());
        view.addProperty("byteLength", bytes.length);
        view.addProperty("target", target);
        added.writeBytes(bytes);
        JsonArray views = model.source.getAsJsonArray("bufferViews");
        views.add(view);
        JsonObject accessor = new JsonObject();
        accessor.addProperty("bufferView", views.size() - 1);
        accessor.addProperty("componentType", component);
        accessor.addProperty("count", count);
        accessor.addProperty("type", type);
        if (normalized != null) accessor.add("normalized", normalized);
        JsonArray accessors = model.source.getAsJsonArray("accessors");
        accessors.add(accessor);
        return accessors.size() - 1;
    }
}
