package com.universium.additum;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Copies a server's definition files to a client. The manifest lists every file with its size and hash; files are
 * cached by hash. All of it is untrusted on the receiving side. No Minecraft classes, so it can be tested alone.
 */
final class Mirror {
    static final int CHUNK = 256 * 1024;
    private static final long MAX_TOTAL = 64L << 20;
    private static final long MAX_CACHE = 256L << 20;
    private static final int MAX_FILES = 200;
    record Entry(int size, String hash) {}

    // ---- server side

    /** Every file the definitions in {@code config} need, with its location. */
    static Map<String, Path> files(Path config) throws IOException {
        Map<String, Path> files = new LinkedHashMap<>();
        for (String folder : List.of("sets", "companions", "blocks", "weapons", "entities")) {
            if (!Files.isDirectory(config.resolve(folder))) continue;
            try (Stream<Path> stream = Files.list(config.resolve(folder))) {
                for (Path file : stream.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                    files.put(folder + "/" + file.getFileName(), file);
                    references(config, JsonParser.parseString(Files.readString(file)).getAsJsonObject(), files);
                }
            }
        }
        return files;
    }

    private static void references(Path config, JsonObject object, Map<String, Path> files) {
        if (object.has("model")) {
            String model = object.get("model").getAsString();
            files.put("models/" + model, config.resolve("models").resolve(model));
        }
        if (object.has("icon") && object.get("icon").getAsString().endsWith(".png")) {
            String icon = object.get("icon").getAsString();
            files.put("icons/" + icon, config.resolve("icons").resolve(icon));
        }
        if (object.has("trim_icon")) {
            String icon = object.get("trim_icon").getAsString();
            files.put("icons/" + icon, config.resolve("icons").resolve(icon));
        }
        // Of a creature: its look and those of its phases.
        if (object.has("look") && object.get("look").isJsonObject()) {
            references(config, object.getAsJsonObject("look"), files);
        }
        if (object.has("phases")) {
            for (var phase : object.getAsJsonArray("phases")) references(config, phase.getAsJsonObject(), files);
        }
        if (object.has("pieces")) {
            for (var piece : object.getAsJsonObject("pieces").entrySet()) {
                references(config, piece.getValue().getAsJsonObject(), files);
            }
        }
    }

    static String manifest(Map<String, Path> files) throws IOException {
        JsonObject manifest = new JsonObject();
        for (var file : files.entrySet()) {
            byte[] bytes = shared(file.getKey(), file.getValue());
            JsonObject entry = new JsonObject();
            entry.addProperty("size", bytes.length);
            entry.addProperty("hash", hash(bytes));
            manifest.add(file.getKey(), entry);
        }
        return manifest.toString();
    }

    /** Largest accepted size of a file, or -1 if the server may not send a file of that name at all. */
    private static long limit(String path) {
        int slash = path.indexOf('/');
        if (slash < 0) return -1;
        String name = path.substring(slash + 1);
        return switch (path.substring(0, slash)) {
            case "sets", "companions", "blocks", "weapons", "entities" -> Guard.fileName(name, ".json") ? Guard.MAX_DEFINITION : -1;
            case "models" -> Guard.fileName(name, ".glb") ? GlbSanitizer.MAX_FILE : -1;
            case "icons" -> Guard.fileName(name, ".png") ? 1 << 20 : -1;
            default -> -1;
        };
    }

    /**
     * What a player is sent of a file. Of a creature only its name and look: how it thinks, what it sells and drops
     * and where it appears stay on the server.
     */
    private static byte[] shared(String path, Path file) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        if (!path.startsWith("entities/")) return bytes;
        JsonObject whole = Guard.json(bytes, Guard.MAX_DEFINITION);
        JsonObject told = new JsonObject();
        for (String key : List.of("id", "name", "look")) {
            if (whole.has(key)) told.add(key, whole.get(key));
        }
        // A later phase may have a model of its own; only its look is told, not when or why it takes it.
        JsonArray more = new JsonArray();
        if (whole.has("phases")) {
            for (var phase : whole.getAsJsonArray("phases")) {
                var look = phase.getAsJsonObject().get("look");
                if (look != null && look.isJsonObject() && look.getAsJsonObject().has("model")) more.add(look);
            }
        }
        if (!more.isEmpty()) told.add("more", more);
        return told.toString().getBytes(StandardCharsets.UTF_8);
    }

    record Offer(String manifest, Map<String, byte[]> files) {}

    /** Reads every file once; what is offered later cannot differ from what was checked. */
    static Offer offer(Path config) throws IOException {
        Map<String, byte[]> contents = new LinkedHashMap<>();
        JsonObject manifest = new JsonObject();
        for (var file : files(config).entrySet()) {
            byte[] bytes = shared(file.getKey(), file.getValue());
            String hash = hash(bytes);
            JsonObject entry = new JsonObject();
            entry.addProperty("size", bytes.length);
            entry.addProperty("hash", hash);
            manifest.add(file.getKey(), entry);
            contents.put(hash, bytes);
        }
        // The limits every client applies: better to fail here than at each of them.
        parse(manifest.toString());
        return new Offer(manifest.toString(), contents);
    }

    // ---- client side

    static Map<String, Entry> parse(String manifest) throws IOException {
        Map<String, Entry> entries = new LinkedHashMap<>();
        long total = 0;
        JsonObject listed = Guard.json(manifest.getBytes(StandardCharsets.UTF_8), 1 << 20);
        for (var file : listed.entrySet()) {
            Entry entry;
            try {
                JsonObject object = file.getValue().getAsJsonObject();
                entry = new Entry(object.get("size").getAsInt(), object.get("hash").getAsString());
            } catch (RuntimeException e) {
                throw new IOException("damaged manifest from server", e);
            }
            total += entry.size;
            if (entry.size < 0 || entry.size > limit(file.getKey()) || !entry.hash.matches("[0-9a-f]{64}")) {
                throw new IOException("refused file from server: " + file.getKey());
            }
            entries.put(file.getKey(), entry);
        }
        if (total > MAX_TOTAL || entries.size() > MAX_FILES) throw new IOException("server data is too large");
        return entries;
    }

    /**
     * Throws out the files unused for the longest until the others fit into {@code room}. Files of the server being
     * joined are kept.
     */
    static void trim(Path cache, Set<String> wanted, long room) throws IOException {
        List<Path> files;
        try (Stream<Path> stream = Files.list(cache)) {
            files = stream.filter(Files::isRegularFile)
                    .sorted(Comparator.comparingLong((Path p) -> p.toFile().lastModified())).toList();
        }
        long total = 0;
        for (Path file : files) total += Files.size(file);
        for (Path file : files) {
            if (total <= room) return;
            if (wanted.contains(file.getFileName().toString())) continue;
            total -= Files.size(file);
            Files.delete(file);
        }
    }

    /** Collects one server's files: ask for {@link #missing}, feed {@link #receive}, then {@link #assemble}. */
    static final class Download {
        final Map<String, Entry> entries;
        private final Path cache;
        private final Map<String, Integer> pending = new LinkedHashMap<>();
        private final Map<String, ByteArrayOutputStream> parts = new LinkedHashMap<>();

        Download(Map<String, Entry> entries, Path cache) throws IOException {
            this.entries = entries;
            this.cache = cache;
            Files.createDirectories(cache);
            Set<String> wanted = new HashSet<>();
            long incoming = 0;
            for (Entry entry : entries.values()) {
                if (wanted.add(entry.hash)) incoming += entry.size;
            }
            trim(cache, wanted, MAX_CACHE - incoming);
            for (Entry entry : entries.values()) {
                Path cached = cache.resolve(entry.hash);
                // The content is checked again: a cached file is only as good as its hash.
                if (!Files.exists(cached) || Files.size(cached) != entry.size
                        || !Mirror.hash(Files.readAllBytes(cached)).equals(entry.hash)) {
                    pending.put(entry.hash, entry.size);
                } else {
                    // Used now, so among the last to be thrown out.
                    Files.setLastModifiedTime(cached, FileTime.fromMillis(System.currentTimeMillis()));
                }
            }
        }

        List<String> missing() {
            return new ArrayList<>(pending.keySet());
        }

        /** @return true once nothing is left to receive */
        boolean receive(String hash, int offset, byte[] data) throws IOException {
            Integer size = pending.get(hash);
            ByteArrayOutputStream part = parts.computeIfAbsent(hash, key -> new ByteArrayOutputStream());
            if (size == null || offset != part.size() || part.size() + data.length > size) {
                throw new IOException("unexpected data from server");
            }
            part.writeBytes(data);
            if (part.size() == size) {
                byte[] bytes = part.toByteArray();
                if (!Mirror.hash(bytes).equals(hash)) throw new IOException("damaged file from server");
                Files.write(cache.resolve(hash), bytes);
                pending.remove(hash);
                parts.remove(hash);
            }
            return pending.isEmpty();
        }

        /** Lays the cached files out like a config folder. */
        void assemble(Path view) throws IOException {
            if (Files.exists(view)) {
                try (Stream<Path> stream = Files.walk(view)) {
                    for (Path path : stream.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
                }
            }
            for (String folder : List.of("sets", "companions", "blocks", "weapons", "entities", "models", "icons")) {
                Files.createDirectories(view.resolve(folder));
            }
            for (var entry : entries.entrySet()) {
                Files.copy(cache.resolve(entry.getValue().hash), view.resolve(entry.getKey()),
                        StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    static String hash(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
