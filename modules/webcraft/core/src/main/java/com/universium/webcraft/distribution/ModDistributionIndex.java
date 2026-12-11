package com.universium.webcraft.distribution;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Resolves platform identities from local installation records and the exact installed JAR. */
public final class ModDistributionIndex {
    private static final int MAX_METADATA_BYTES = 16 * 1024 * 1024;
    private static final Pattern SHA1 = Pattern.compile("[0-9a-fA-F]{40}");
    private static final Pattern MODRINTH_CDN = Pattern.compile(
            "https://cdn\\.modrinth\\.com/data/([A-Za-z0-9]{8})/versions/([A-Za-z0-9]{8})/[^/?#]+");

    public record Identity(String provider, String projectId, String fileId) {
        public void addTo(JsonObject mod) {
            mod.addProperty("provider", provider);
            mod.addProperty("projectId", projectId);
            mod.addProperty("fileId", fileId);
        }
    }

    private record Candidate(Identity identity, String sha1, long size) {}

    private final Path modsDirectory;
    private final Map<String, List<Candidate>> candidates = new HashMap<>();

    private ModDistributionIndex(Path gameDirectory) {
        modsDirectory = gameDirectory.toAbsolutePath().normalize().resolve("mods");
    }

    public static ModDistributionIndex read(Path gameDirectory, Path metadataDirectory) {
        var index = new ModDistributionIndex(gameDirectory);
        index.readCurseForge(readJson(metadataDirectory.resolve("minecraftinstance.json")));
        index.readModrinth(readJson(metadataDirectory.resolve("modrinth.index.json")));
        return index;
    }

    public Identity identify(Path jar) {
        if (jar == null || candidates.isEmpty() || !jar.getFileSystem().equals(modsDirectory.getFileSystem())) return null;
        Path path = jar.toAbsolutePath().normalize();
        if (!modsDirectory.equals(path.getParent())) return null;
        var matches = candidates.get(path.getFileName().toString());
        if (matches == null || !Files.isRegularFile(path, NOFOLLOW_LINKS)) return null;
        try {
            long size = Files.size(path);
            if (matches.stream().noneMatch(candidate -> candidate.size() == size)) return null;
            String sha1 = sha1(path, size);
            var verified = matches.stream().filter(candidate -> candidate.size() == size && candidate.sha1().equals(sha1))
                    .map(Candidate::identity).distinct().limit(2).toList();
            return verified.size() == 1 ? verified.getFirst() : null;
        } catch (IOException ignored) {
            return null;
        }
    }

    private void readCurseForge(JsonObject instance) {
        for (var element : array(instance, "installedAddons")) {
            if (!(element instanceof JsonObject addon) || !"0".equals(number(addon, "modSource"))) continue;
            var file = object(addon, "installedFile");
            String projectId = number(addon, "addonID");
            String fileId = number(file, "id");
            String name = string(addon, "fileNameOnDisk");
            if (projectId == null || projectId.equals("0") || !projectId.equals(number(file, "projectId"))
                    || fileId == null || fileId.equals("0")
                    || !Objects.equals(name, string(file, "fileNameOnDisk"))) continue;
            for (var value : array(file, "hashes")) {
                if (value instanceof JsonObject hash && "1".equals(number(hash, "type"))) {
                    add(name, new Identity("curseforge", projectId, fileId), string(hash, "value"), number(file, "fileLength"));
                }
            }
        }
    }

    private void readModrinth(JsonObject index) {
        if (!"1".equals(number(index, "formatVersion")) || !"minecraft".equals(string(index, "game"))) return;
        for (var element : array(index, "files")) {
            if (!(element instanceof JsonObject file)) continue;
            String path = string(file, "path");
            if (path == null || !path.startsWith("mods/")) continue;
            String sha1 = string(object(file, "hashes"), "sha1");
            for (var url : array(file, "downloads")) {
                if (!url.isJsonPrimitive() || !url.getAsJsonPrimitive().isString()) continue;
                var match = MODRINTH_CDN.matcher(url.getAsString());
                if (match.matches()) {
                    add(path.substring(5), new Identity("modrinth", match.group(1), match.group(2)), sha1,
                            number(file, "fileSize"));
                }
            }
        }
    }

    private void add(String name, Identity identity, String hash, String size) {
        if (name == null || !name.endsWith(".jar") || name.contains("/") || name.contains("\\")
                || hash == null || !SHA1.matcher(hash).matches() || size == null) return;
        candidates.computeIfAbsent(name, ignored -> new ArrayList<>())
                .add(new Candidate(identity, hash.toLowerCase(Locale.ROOT), Long.parseLong(size)));
    }

    private static String sha1(Path path, long expectedSize) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
        try (var input = new DigestInputStream(Files.newInputStream(path), digest)) {
            var buffer = new byte[65536];
            long remaining = expectedSize;
            while (remaining > 0) {
                int read = input.read(buffer, 0, (int) Math.min(buffer.length, remaining));
                if (read < 0) return "";
                remaining -= read;
            }
            return input.read() == -1 ? HexFormat.of().formatHex(digest.digest()) : "";
        }
    }

    private static JsonObject readJson(Path path) {
        if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) return new JsonObject();
        try (var input = Files.newInputStream(path)) {
            byte[] data = input.readNBytes(MAX_METADATA_BYTES + 1);
            if (data.length <= MAX_METADATA_BYTES && JsonParser.parseString(new String(data, StandardCharsets.UTF_8))
                    instanceof JsonObject object) return object;
        } catch (IOException | RuntimeException ignored) {
            // Incomplete or stale launcher metadata does not prevent the inventory from being exported.
        }
        return new JsonObject();
    }

    private static JsonArray array(JsonObject parent, String key) {
        return parent.get(key) instanceof JsonArray values ? values : new JsonArray();
    }

    private static JsonObject object(JsonObject parent, String key) {
        return parent.get(key) instanceof JsonObject value ? value : new JsonObject();
    }

    private static String string(JsonObject parent, String key) {
        JsonElement value = parent.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : null;
    }

    private static String number(JsonObject parent, String key) {
        JsonElement value = parent.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) return null;
        String text = value.getAsString();
        return text.matches("0|[1-9][0-9]{0,17}") ? text : null;
    }
}
