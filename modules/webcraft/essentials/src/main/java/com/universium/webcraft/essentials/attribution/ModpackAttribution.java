package com.universium.webcraft.essentials.attribution;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

final class ModpackAttribution {
    private static final int MAX_FILE_BYTES = 256 * 1024;
    private static final String METADATA_FILE = "config/metadata.json";
    private final Path instance;

    ModpackAttribution(Path instance) {
        this.instance = instance;
    }

    record Attribution(List<PackDeclaration> declarations, List<AttributionDocuments.Issue> issues) {}

    record PackDeclaration(String name, String version, AttributionMetadata.Source source,
                           AttributionMetadata.Details metadata) {}

    Attribution readAttribution() {
        var declarations = new ArrayList<PackDeclaration>();
        var issues = new ArrayList<AttributionDocuments.Issue>();
        for (String file : List.of("pack.toml", METADATA_FILE, "manifest.json")) {
            try {
                if (file.equals("pack.toml")) {
                    var config = toml(file);
                    if (config.get("pack-format") instanceof String format && format.startsWith("packwiz:")) {
                        addPackDeclaration(declarations, file, string(config.get("name")), string(config.get("version")),
                                config::get);
                    }
                } else {
                    var config = json(file);
                    boolean metadata = file.equals(METADATA_FILE);
                    if (metadata || "minecraftModpack".equals(jsonString(config, "manifestType"))) {
                        addPackDeclaration(declarations, file, jsonString(config, "name"),
                                jsonString(config, metadata ? "version.name" : "version"),
                                field -> attributionValue(config, field));
                    }
                }
            } catch (NoSuchFileException ignored) {
                // Pack metadata is optional.
            } catch (IOException | RuntimeException | StackOverflowError exception) {
                issues.add(new AttributionDocuments.Issue("unreadable_pack_metadata", file));
            }
        }
        return new Attribution(List.copyOf(declarations), List.copyOf(issues));
    }

    private static void addPackDeclaration(List<PackDeclaration> declarations, String file, String name, String version,
                                           Function<String, Object> values) {
        var metadata = new AttributionMetadata();
        metadata.read(values, "local_metadata", file, "modpack");
        var details = metadata.details(null, false);
        if (name != null || version != null || !details.license().declarations().isEmpty() || !details.authors().isEmpty()
                || !details.contributors().isEmpty() || !details.credits().isEmpty() || !details.copyrightNotices().isEmpty()
                || !details.contacts().isEmpty() || !details.projectLinks().isEmpty()) {
            declarations.add(new PackDeclaration(name, version,
                    new AttributionMetadata.Source("local_metadata", file, null), details));
        }
    }

    private static Object attributionValue(JsonElement config, String field) {
        var value = jsonValue(config, field);
        if (value != null && value.isJsonArray()) {
            var array = value.getAsJsonArray();
            var values = new ArrayList<String>();
            for (int i = 0; i < Math.min(array.size(), 16); i++) {
                var item = array.get(i);
                if (item.isJsonPrimitive() && item.getAsJsonPrimitive().isString()) values.add(item.getAsString());
            }
            return values;
        }
        return jsonString(config, field);
    }

    private JsonElement json(String file) throws IOException {
        return JsonParser.parseString(readFile(file));
    }

    private Config toml(String file) throws IOException {
        return new TomlParser().parse(new StringReader(readFile(file)));
    }

    private String readFile(String file) throws IOException {
        Path relative = Path.of(file);
        if (file.isBlank() || relative.isAbsolute() || relative.getRoot() != null || relative.normalize().startsWith("..")) {
            throw new IllegalArgumentException("Expected a path within the Minecraft instance");
        }
        Path root = instance.toRealPath();
        Path resolved = root.resolve(relative.normalize()).toRealPath();
        if (!resolved.startsWith(root) || !Files.isRegularFile(resolved)) {
            throw new IOException("Expected a regular file within the Minecraft instance");
        }
        try (var input = Files.newInputStream(resolved)) {
            byte[] bytes = input.readNBytes(MAX_FILE_BYTES + 1);
            if (bytes.length > MAX_FILE_BYTES) {
                throw new IOException("Modpack metadata file exceeds the size limit");
            }
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }

    private static String string(Object value) {
        return value instanceof String text ? text : null;
    }

    private static String jsonString(JsonElement root, String path) {
        JsonElement value = jsonValue(root, path);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                ? value.getAsString() : null;
    }

    private static JsonElement jsonValue(JsonElement root, String path) {
        JsonElement value = root;
        for (String key : path.split("\\.", -1)) {
            if (key.isEmpty() || value == null || !value.isJsonObject()) {
                return null;
            }
            value = value.getAsJsonObject().get(key);
        }
        return value;
    }

}
