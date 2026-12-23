package com.universium.additum;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4f;

/**
 * Rebuilds a .glb from the parts this mod needs: static triangle meshes, simple materials and embedded images.
 * Nothing of the original file is passed on, so external references, extensions and unknown fields cannot reach
 * the model loader, and every index and length in the result has been checked.
 */
final class GlbSanitizer {
    private static final int MAGIC = 0x46546C67;
    private static final int JSON_CHUNK = 0x4E4F534A;
    private static final int BIN_CHUNK = 0x004E4942;

    static final int MAX_FILE = 16 << 20;
    private static final int MAX_JSON = 1 << 20;
    private static final int MAX_BIN = 32 << 20;
    static final int MAX_VERTICES = 300_000;
    static final int MAX_TRIANGLES = 100_000;
    private static final int MAX_NODES = 256;
    private static final int MAX_NODE_DEPTH = 32;
    private static final int MAX_IMAGE_SIDE = 4096;
    private static final float MAX_VALUE = 10_000;

    final JsonObject source;
    private byte[] bin;
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final JsonArray views = new JsonArray();
    private final JsonArray accessors = new JsonArray();
    /** Source accessor and use to rebuilt accessor. */
    private final Map<String, Integer> copied = new HashMap<>();

    private GlbSanitizer(JsonObject source, byte[] bin) {
        this.source = source;
        this.bin = bin;
    }

    static byte[] clean(byte[] glb) throws IOException {
        return clean(glb, List.of(), null);
    }

    static byte[] clean(byte[] glb, List<String> wear, String variant) throws IOException {
        return clean(glb, wear, variant, List.of());
    }

    static byte[] clean(byte[] glb, List<String> wear, String variant, List<String> mirror) throws IOException {
        GlbSanitizer model = open(glb);
        try {
            GlbVariant.select(model.source, wear, variant);
            GlbMirror.apply(model, mirror);
            return model.rebuild();
        } catch (RuntimeException e) {
            // A wrong type or a missing member.
            throw new IOException("damaged model", e);
        }
    }

    /** Checks the container and parses it; nothing of the content has been checked yet. */
    static GlbSanitizer open(byte[] glb) throws IOException {
        Guard.require(glb.length >= 28 && glb.length <= MAX_FILE, "model is empty or larger than 16 MB");
        ByteBuffer in = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN);
        Guard.require(in.getInt(0) == MAGIC && in.getInt(4) == 2 && in.getInt(16) == JSON_CHUNK,
                "not a binary glTF 2 (.glb) file");
        long jsonLength = in.getInt(12);
        Guard.require(jsonLength > 0 && 20 + jsonLength + 8 <= glb.length, "damaged model");
        int binHeader = 20 + (int) jsonLength;
        long binLength = in.getInt(binHeader);
        Guard.require(in.getInt(binHeader + 4) == BIN_CHUNK && binLength >= 0
                && binHeader + 8 + binLength <= glb.length, "damaged model");
        JsonObject root = Guard.json(Arrays.copyOfRange(glb, 20, binHeader), MAX_JSON);
        return new GlbSanitizer(root, Arrays.copyOfRange(glb, binHeader + 8, binHeader + 8 + (int) binLength));
    }

    int binaryLength() {
        return bin.length;
    }

    /** Puts more bytes behind the source buffer, for what {@link GlbMirror} adds to the source. */
    void extend(byte[] more) {
        int length = bin.length;
        bin = Arrays.copyOf(bin, length + more.length);
        System.arraycopy(more, 0, bin, length, more.length);
    }

    private byte[] rebuild() throws IOException {
        Guard.require(!source.has("skins"), "skinned models work only for companions with \"animations\"");
        Guard.require(array(source, "extensionsRequired").isEmpty(), "model requires glTF extensions");

        JsonArray images = images();
        JsonArray samplers = samplers();
        JsonArray textures = textures(images.size(), samplers.size());
        JsonArray materials = materials(textures.size());
        JsonArray meshes = meshes(materials.size());
        JsonArray nodes = new JsonArray();
        JsonArray scenes = new JsonArray();
        nodes(meshes.size(), nodes, scenes);

        JsonObject root = new JsonObject();
        root.addProperty("scene", source.has("scene") ? index(source.get("scene"), scenes.size()) : 0);
        put(root, "scenes", scenes);
        put(root, "nodes", nodes);
        put(root, "meshes", meshes);
        put(root, "materials", materials);
        put(root, "textures", textures);
        put(root, "images", images);
        put(root, "samplers", samplers);
        return finish(root);
    }

    /** Adds the accessors and the buffer written so far and packs the result. */
    byte[] finish(JsonObject root) {
        JsonObject asset = new JsonObject();
        asset.addProperty("version", "2.0");
        root.add("asset", asset);
        put(root, "accessors", accessors);
        put(root, "bufferViews", views);
        JsonObject buffer = new JsonObject();
        buffer.addProperty("byteLength", out.size());
        JsonArray buffers = new JsonArray();
        buffers.add(buffer);
        root.add("buffers", buffers);
        return write(root, out.toByteArray());
    }

    /** Appends float data as a new accessor. */
    int store(float[] values, String type, boolean bounds) throws IOException {
        int width = type.equals("VEC3") ? 3 : 2;
        ByteBuffer data = ByteBuffer.allocate(values.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (float value : values) data.putFloat(value);
        JsonObject accessor = new JsonObject();
        accessor.addProperty("bufferView", append(data.array(), 34962));
        accessor.addProperty("componentType", 5126);
        accessor.addProperty("count", values.length / width);
        accessor.addProperty("type", type);
        if (bounds) {
            float[] min = new float[width];
            float[] max = new float[width];
            Arrays.fill(min, Float.MAX_VALUE);
            Arrays.fill(max, -Float.MAX_VALUE);
            for (int i = 0; i < values.length; i++) {
                min[i % width] = Math.min(min[i % width], values[i]);
                max[i % width] = Math.max(max[i % width], values[i]);
            }
            accessor.add("min", array(min));
            accessor.add("max", array(max));
        }
        accessors.add(accessor);
        return accessors.size() - 1;
    }

    int storeIndices(int[] values) throws IOException {
        ByteBuffer data = ByteBuffer.allocate(values.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int value : values) data.putInt(value);
        JsonObject accessor = new JsonObject();
        accessor.addProperty("bufferView", append(data.array(), 34963));
        accessor.addProperty("componentType", 5125);
        accessor.addProperty("count", values.length);
        accessor.addProperty("type", "SCALAR");
        accessors.add(accessor);
        return accessors.size() - 1;
    }

    static byte[] write(JsonObject root, byte[] binary) {
        byte[] json = root.toString().getBytes(StandardCharsets.UTF_8);
        int jsonPadded = (json.length + 3) & ~3;
        int binPadded = (binary.length + 3) & ~3;
        ByteBuffer result = ByteBuffer.allocate(28 + jsonPadded + binPadded).order(ByteOrder.LITTLE_ENDIAN);
        result.putInt(MAGIC).putInt(2).putInt(result.capacity()).putInt(jsonPadded).putInt(JSON_CHUNK).put(json);
        for (int i = json.length; i < jsonPadded; i++) result.put((byte) ' ');
        result.putInt(binPadded).putInt(BIN_CHUNK).put(binary);
        return result.array();
    }

    /** Triangles drawn (every use of a mesh counts) and texture pixels of a model this class or the splitter wrote. */
    record Cost(long triangles, long pixels) {}

    static Cost measure(byte[] glb) throws IOException {
        ByteBuffer in = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN);
        int jsonLength = in.getInt(12);
        JsonObject root = JsonParser.parseString(new String(glb, 20, jsonLength, StandardCharsets.UTF_8))
                .getAsJsonObject();
        JsonArray accessors = root.getAsJsonArray("accessors");
        JsonArray meshes = root.getAsJsonArray("meshes");
        long[] mesh = new long[meshes == null ? 0 : meshes.size()];
        for (int i = 0; i < mesh.length; i++) {
            for (JsonElement entry : meshes.get(i).getAsJsonObject().getAsJsonArray("primitives")) {
                JsonObject primitive = entry.getAsJsonObject();
                int corners = (primitive.has("indices") ? primitive.get("indices")
                        : primitive.getAsJsonObject("attributes").get("POSITION")).getAsInt();
                mesh[i] += accessors.get(corners).getAsJsonObject().get("count").getAsInt() / 3;
            }
        }
        long triangles = 0;
        Guard.require(root.getAsJsonArray("scenes").size() > 0, "model has nothing to draw");
        for (JsonElement scene : root.getAsJsonArray("scenes")) {
            for (JsonElement node : scene.getAsJsonObject().getAsJsonArray("nodes")) {
                triangles += walk(root.getAsJsonArray("nodes"), node.getAsInt(), new Matrix4f(), mesh);
            }
        }
        long pixels = 0;
        int binStart = 28 + jsonLength;
        for (JsonElement image : array(root, "images")) {
            JsonObject view = root.getAsJsonArray("bufferViews")
                    .get(image.getAsJsonObject().get("bufferView").getAsInt()).getAsJsonObject();
            int header = binStart + view.get("byteOffset").getAsInt();
            pixels += (long) in.order(ByteOrder.BIG_ENDIAN).getInt(header + 16) * in.getInt(header + 20);
            in.order(ByteOrder.LITTLE_ENDIAN);
        }
        return new Cost(triangles, pixels);
    }

    private static long walk(JsonArray nodes, int index, Matrix4f parent, long[] meshes) throws IOException {
        JsonObject node = nodes.get(index).getAsJsonObject();
        Matrix4f world = new Matrix4f(parent).mul(GlbSplitter.local(node));
        for (float value : world.get(new float[16])) {
            Guard.range(value, -MAX_VALUE, MAX_VALUE, "combined node transform");
        }
        long triangles = node.has("mesh") ? meshes[node.get("mesh").getAsInt()] : 0;
        for (JsonElement child : array(node, "children")) {
            triangles += walk(nodes, child.getAsInt(), world, meshes);
        }
        return triangles;
    }

    // ---- images, textures, materials

    JsonArray images() throws IOException {
        JsonArray result = new JsonArray();
        for (JsonElement element : limited(source, "images", 16)) {
            JsonObject image = element.getAsJsonObject();
            Guard.require(!image.has("uri"), "images must be embedded in the model");
            JsonObject view = view(image.get("bufferView"));
            int offset = whole(view, "byteOffset", 0);
            byte[] data = Arrays.copyOfRange(bin, offset, offset + whole(view, "byteLength", -1));
            String type = image.get("mimeType").getAsString();
            Guard.require(type.equals("image/png"), "only PNG textures are supported");
            data = Guard.png(data, MAX_IMAGE_SIDE).data();
            JsonObject copy = new JsonObject();
            copy.addProperty("mimeType", type);
            copy.addProperty("bufferView", append(data, 0));
            result.add(copy);
        }
        return result;
    }

    JsonArray samplers() throws IOException {
        JsonArray result = new JsonArray();
        for (JsonElement element : limited(source, "samplers", 16)) {
            JsonObject sampler = element.getAsJsonObject();
            JsonObject copy = new JsonObject();
            choose(sampler, copy, "magFilter", List.of(9728, 9729));
            choose(sampler, copy, "minFilter", List.of(9728, 9729, 9984, 9985, 9986, 9987));
            choose(sampler, copy, "wrapS", List.of(33071, 33648, 10497));
            choose(sampler, copy, "wrapT", List.of(33071, 33648, 10497));
            result.add(copy);
        }
        return result;
    }

    private static void choose(JsonObject from, JsonObject to, String key, List<Integer> allowed) throws IOException {
        if (!from.has(key)) return;
        int value = whole(from, key, -1);
        Guard.require(allowed.contains(value), "unknown sampler " + key);
        to.addProperty(key, value);
    }

    JsonArray textures(int images, int samplers) throws IOException {
        JsonArray result = new JsonArray();
        for (JsonElement element : limited(source, "textures", 32)) {
            JsonObject texture = element.getAsJsonObject();
            JsonObject copy = new JsonObject();
            copy.addProperty("source", index(texture.get("source"), images));
            if (texture.has("sampler")) copy.addProperty("sampler", index(texture.get("sampler"), samplers));
            result.add(copy);
        }
        return result;
    }

    JsonArray materials(int textures) throws IOException {
        JsonArray result = new JsonArray();
        for (JsonElement element : limited(source, "materials", 64)) {
            JsonObject material = element.getAsJsonObject();
            JsonObject copy = new JsonObject();
            if (material.has("pbrMetallicRoughness")) {
                JsonObject pbr = material.getAsJsonObject("pbrMetallicRoughness");
                JsonObject kept = new JsonObject();
                factors(pbr, kept, "baseColorFactor", 4);
                factor(pbr, kept, "metallicFactor");
                factor(pbr, kept, "roughnessFactor");
                texture(pbr, kept, "baseColorTexture", textures);
                texture(pbr, kept, "metallicRoughnessTexture", textures);
                copy.add("pbrMetallicRoughness", kept);
            }
            texture(material, copy, "normalTexture", textures);
            texture(material, copy, "occlusionTexture", textures);
            texture(material, copy, "emissiveTexture", textures);
            factors(material, copy, "emissiveFactor", 3);
            factor(material, copy, "alphaCutoff");
            if (material.has("alphaMode")) {
                String mode = material.get("alphaMode").getAsString();
                Guard.require(List.of("OPAQUE", "MASK", "BLEND").contains(mode), "unknown alphaMode");
                copy.addProperty("alphaMode", mode);
            }
            if (material.has("doubleSided")) {
                copy.addProperty("doubleSided", material.get("doubleSided").getAsBoolean());
            }
            result.add(copy);
        }
        return result;
    }

    private static void texture(JsonObject from, JsonObject to, String key, int textures) throws IOException {
        if (!from.has(key)) return;
        JsonObject info = from.getAsJsonObject(key);
        JsonObject copy = new JsonObject();
        copy.addProperty("index", index(info.get("index"), textures));
        int coordinates = whole(info, "texCoord", 0);
        Guard.require(coordinates <= 1, "unknown texture coordinates");
        if (coordinates != 0) copy.addProperty("texCoord", coordinates);
        to.add(key, copy);
    }

    private static void factor(JsonObject from, JsonObject to, String key) throws IOException {
        if (!from.has(key)) return;
        float value = from.get(key).getAsFloat();
        Guard.range(value, 0, 1, key);
        to.addProperty(key, value);
    }

    private static void factors(JsonObject from, JsonObject to, String key, int length) throws IOException {
        if (!from.has(key)) return;
        to.add(key, numbers(from, key, length, 0, 1));
    }

    // ---- geometry

    private JsonArray meshes(int materials) throws IOException {
        JsonArray result = new JsonArray();
        int primitives = 0;
        long triangles = 0;
        for (JsonElement element : limited(source, "meshes", 128)) {
            JsonArray kept = new JsonArray();
            for (JsonElement entry : array(element.getAsJsonObject(), "primitives")) {
                Guard.require(++primitives <= 256, "too many primitives");
                JsonObject primitive = entry.getAsJsonObject();
                Guard.require(whole(primitive, "mode", 4) == 4, "only triangles are supported");
                JsonObject attributes = primitive.getAsJsonObject("attributes");
                JsonObject copy = new JsonObject();
                JsonObject keptAttributes = new JsonObject();
                int position = attribute(attributes.get("POSITION"), "VEC3");
                keptAttributes.addProperty("POSITION", position);
                int vertices = count(position);
                for (String name : List.of("NORMAL", "TANGENT", "TEXCOORD_0", "TEXCOORD_1", "COLOR_0")) {
                    if (!attributes.has(name)) continue;
                    String type = switch (name) {
                        case "NORMAL" -> "VEC3";
                        case "TANGENT" -> "VEC4";
                        case "COLOR_0" -> "COLOR";
                        default -> "VEC2";
                    };
                    int accessor = attribute(attributes.get(name), type);
                    Guard.require(count(accessor) == vertices, "attributes of different length");
                    keptAttributes.addProperty(name, accessor);
                }
                copy.add("attributes", keptAttributes);
                int corners = vertices;
                if (primitive.has("indices")) {
                    int indices = indices(primitive.get("indices"), vertices);
                    copy.addProperty("indices", indices);
                    corners = count(indices);
                }
                Guard.require(corners % 3 == 0, "incomplete triangle");
                triangles += corners / 3;
                Guard.require(triangles <= MAX_TRIANGLES, "model has more than " + MAX_TRIANGLES + " triangles");
                if (primitive.has("material")) {
                    copy.addProperty("material", index(primitive.get("material"), materials));
                }
                kept.add(copy);
            }
            Guard.require(!kept.isEmpty(), "mesh without primitives");
            JsonObject mesh = new JsonObject();
            mesh.add("primitives", kept);
            result.add(mesh);
        }
        return result;
    }

    private int count(int accessor) {
        return accessors.get(accessor).getAsJsonObject().get("count").getAsInt();
    }

    /** The bytes of a source accessor, tightly packed. */
    record Data(JsonObject accessor, int component, String type, int count, int width, byte[] bytes) {}

    Data data(int index) throws IOException {
        JsonObject accessor = array(source, "accessors").get(index).getAsJsonObject();
        Guard.require(!accessor.has("sparse"), "sparse accessors are not supported");
        int component = whole(accessor, "componentType", -1);
        int size = switch (component) {
            case 5121 -> 1;
            case 5123 -> 2;
            case 5125, 5126 -> 4;
            default -> throw new IOException("unsupported component type");
        };
        String type = accessor.get("type").getAsString();
        int parts = switch (type) {
            case "SCALAR" -> 1;
            case "VEC2" -> 2;
            case "VEC3" -> 3;
            case "VEC4" -> 4;
            case "MAT4" -> 16;
            default -> throw new IOException("unsupported accessor type");
        };
        int count = whole(accessor, "count", -1);
        Guard.require(count > 0 && count <= MAX_VERTICES * 3, "accessor is empty or too long");
        int width = size * parts;
        JsonObject view = view(accessor.get("bufferView"));
        long stride = whole(view, "byteStride", width);
        Guard.require(stride >= width && stride <= 252, "unsupported stride");
        long start = whole(accessor, "byteOffset", 0);
        Guard.require(start + stride * (count - 1) + width <= whole(view, "byteLength", -1),
                "accessor reaches outside its data");
        long offset = whole(view, "byteOffset", 0) + start;
        byte[] bytes = new byte[count * width];
        for (int i = 0; i < count; i++) {
            System.arraycopy(bin, (int) (offset + stride * i), bytes, i * width, width);
        }
        return new Data(accessor, component, type, count, width, bytes);
    }

    private JsonObject view(JsonElement reference) throws IOException {
        JsonArray all = array(source, "bufferViews");
        JsonObject view = all.get(index(reference, all.size())).getAsJsonObject();
        Guard.require(whole(view, "buffer", -1) == 0, "only the embedded buffer is allowed");
        for (JsonElement buffer : array(source, "buffers")) {
            Guard.require(!buffer.getAsJsonObject().has("uri"), "buffers must be embedded in the model");
        }
        long offset = whole(view, "byteOffset", 0);
        long length = whole(view, "byteLength", -1);
        Guard.require(length > 0 && offset + length <= bin.length, "buffer view reaches outside the file");
        return view;
    }

    private int attribute(JsonElement reference, String expected) throws IOException {
        int source_ = index(reference, array(source, "accessors").size());
        String key = expected + ":" + source_;
        Integer known = copied.get(key);
        if (known != null) return known;
        Data data = data(source_);
        boolean type = expected.equals("COLOR")
                ? data.type.equals("VEC3") || data.type.equals("VEC4")
                : data.type.equals(expected);
        boolean normalized = data.accessor.has("normalized") && data.accessor.get("normalized").getAsBoolean();
        boolean integers = normalized && (data.component == 5121 || data.component == 5123)
                && (expected.equals("COLOR") || expected.equals("VEC2"));
        Guard.require(type && data.count <= MAX_VERTICES && (data.component == 5126 || integers),
                "unsupported vertex data");

        float[] min = null;
        float[] max = null;
        if (data.component == 5126) {
            ByteBuffer floats = ByteBuffer.wrap(data.bytes).order(ByteOrder.LITTLE_ENDIAN);
            int parts = data.width / 4;
            min = new float[parts];
            max = new float[parts];
            Arrays.fill(min, Float.MAX_VALUE);
            Arrays.fill(max, -Float.MAX_VALUE);
            for (int i = 0; i < data.count * parts; i++) {
                float value = floats.getFloat();
                Guard.range(value, -MAX_VALUE, MAX_VALUE, "vertex value");
                min[i % parts] = Math.min(min[i % parts], value);
                max[i % parts] = Math.max(max[i % parts], value);
            }
        }
        // Vertex elements must stay aligned to four bytes.
        byte[] bytes = data.bytes;
        int stride = (data.width + 3) & ~3;
        if (stride != data.width) {
            bytes = new byte[stride * data.count];
            for (int i = 0; i < data.count; i++) {
                System.arraycopy(data.bytes, i * data.width, bytes, i * stride, data.width);
            }
        }
        JsonObject copy = accessor(data, append(bytes, 34962, stride == data.width ? 0 : stride));
        if (normalized) copy.addProperty("normalized", true);
        if (expected.equals("VEC3") && min != null) {
            copy.add("min", array(min));
            copy.add("max", array(max));
        }
        copied.put(key, accessors.size());
        accessors.add(copy);
        return accessors.size() - 1;
    }

    private int indices(JsonElement reference, int vertices) throws IOException {
        int source_ = index(reference, array(source, "accessors").size());
        Data data = data(source_);
        Guard.require(data.type.equals("SCALAR") && data.component != 5126, "unsupported indices");
        ByteBuffer values = ByteBuffer.wrap(data.bytes).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < data.count; i++) {
            long value = switch (data.component) {
                case 5121 -> values.get() & 0xFF;
                case 5123 -> values.getShort() & 0xFFFF;
                default -> values.getInt() & 0xFFFFFFFFL;
            };
            Guard.require(value < vertices, "index points outside the vertices");
        }
        String key = "indices:" + source_;
        Integer known = copied.get(key);
        if (known != null) return known;
        copied.put(key, accessors.size());
        accessors.add(accessor(data, append(data.bytes, 34963)));
        return accessors.size() - 1;
    }

    private static JsonObject accessor(Data data, int view) {
        JsonObject copy = new JsonObject();
        copy.addProperty("bufferView", view);
        copy.addProperty("componentType", data.component);
        copy.addProperty("count", data.count);
        copy.addProperty("type", data.type);
        return copy;
    }

    private int append(byte[] data, int target) throws IOException {
        return append(data, target, 0);
    }

    private int append(byte[] data, int target, int stride) throws IOException {
        Guard.require((long) out.size() + data.length <= MAX_BIN, "model data is too large");
        JsonObject view = new JsonObject();
        view.addProperty("buffer", 0);
        view.addProperty("byteOffset", out.size());
        view.addProperty("byteLength", data.length);
        if (target != 0) view.addProperty("target", target);
        if (stride != 0) view.addProperty("byteStride", stride);
        out.writeBytes(data);
        while (out.size() % 4 != 0) out.write(0);
        views.add(view);
        return views.size() - 1;
    }

    // ---- node tree

    void nodes(int meshes, JsonArray nodes, JsonArray scenes) throws IOException {
        JsonArray all = limited(source, "nodes", MAX_NODES);
        boolean[] child = new boolean[all.size()];
        for (JsonElement element : all) {
            JsonObject node = element.getAsJsonObject();
            JsonObject copy = new JsonObject();
            if (node.has("name")) {
                String name = node.get("name").getAsString();
                Guard.require(name.length() <= 128, "node name is too long");
                copy.addProperty("name", name);
            }
            if (node.has("mesh")) copy.addProperty("mesh", index(node.get("mesh"), meshes));
            if (node.has("matrix")) copy.add("matrix", numbers(node, "matrix", 16, -MAX_VALUE, MAX_VALUE));
            else {
                if (node.has("translation")) {
                    copy.add("translation", numbers(node, "translation", 3, -MAX_VALUE, MAX_VALUE));
                }
                if (node.has("rotation")) copy.add("rotation", numbers(node, "rotation", 4, -1.001f, 1.001f));
                if (node.has("scale")) copy.add("scale", numbers(node, "scale", 3, -MAX_VALUE, MAX_VALUE));
            }
            if (node.has("children")) {
                JsonArray children = new JsonArray();
                for (JsonElement reference : array(node, "children")) {
                    int target = index(reference, all.size());
                    // One parent each: no node can be shared, which would multiply the work below.
                    Guard.require(!child[target], "a node has two parents");
                    child[target] = true;
                    children.add(target);
                }
                if (!children.isEmpty()) copy.add("children", children);
            }
            nodes.add(copy);
        }
        // With single parents, whatever cannot be reached from a root is part of a cycle.
        int reached = 0;
        for (int i = 0; i < child.length; i++) {
            if (!child[i]) reached += depth(nodes, i, 1);
        }
        Guard.require(reached == child.length, "node tree has a cycle");

        for (JsonElement element : limited(source, "scenes", 16)) {
            JsonArray roots = new JsonArray();
            boolean[] used = new boolean[child.length];
            for (JsonElement reference : array(element.getAsJsonObject(), "nodes")) {
                int root = index(reference, child.length);
                Guard.require(!child[root] && !used[root], "a scene root is not a root");
                used[root] = true;
                roots.add(root);
            }
            Guard.require(!roots.isEmpty(), "scene without nodes");
            JsonObject scene = new JsonObject();
            scene.add("nodes", roots);
            scenes.add(scene);
        }
        Guard.require(!scenes.isEmpty(), "model has no scene");
    }

    private static int depth(JsonArray nodes, int index, int depth) throws IOException {
        Guard.require(depth <= MAX_NODE_DEPTH, "node tree is too deep");
        int count = 1;
        for (JsonElement child : array(nodes.get(index).getAsJsonObject(), "children")) {
            count += depth(nodes, child.getAsInt(), depth + 1);
        }
        return count;
    }

    // ---- JSON helpers

    static JsonArray array(JsonObject object, String key) {
        return object.has(key) ? object.getAsJsonArray(key) : new JsonArray();
    }

    static JsonArray limited(JsonObject object, String key, int max) throws IOException {
        JsonArray array = array(object, key);
        Guard.require(array.size() <= max, "model has too many " + key);
        return array;
    }

    static void put(JsonObject object, String key, JsonArray value) {
        if (!value.isEmpty()) object.add(key, value);
    }

    /** A whole number of at least 0; {@code fallback} when absent, unless that is negative. */
    static int whole(JsonObject object, String key, int fallback) throws IOException {
        if (!object.has(key) && fallback >= 0) return fallback;
        return number(object.get(key));
    }

    private static int number(JsonElement element) throws IOException {
        Guard.require(element != null && element.isJsonPrimitive(), "missing number in model");
        double value = element.getAsDouble();
        Guard.require(value >= 0 && value <= Integer.MAX_VALUE && value == Math.rint(value), "invalid number in model");
        return (int) value;
    }

    static int index(JsonElement element, int size) throws IOException {
        int value = number(element);
        Guard.require(value < size, "reference points nowhere");
        return value;
    }

    private static JsonArray numbers(JsonObject object, String key, int length, float min, float max)
            throws IOException {
        JsonArray array = object.getAsJsonArray(key);
        Guard.require(array.size() == length, key + " has the wrong length");
        float[] values = new float[length];
        for (int i = 0; i < length; i++) {
            values[i] = array.get(i).getAsFloat();
            Guard.range(values[i], min, max, key);
        }
        return array(values);
    }

    private static JsonArray array(float[] values) {
        JsonArray array = new JsonArray();
        for (float value : values) array.add(value);
        return array;
    }
}
