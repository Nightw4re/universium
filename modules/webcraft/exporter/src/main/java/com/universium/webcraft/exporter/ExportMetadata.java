package com.universium.webcraft.exporter;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.universium.webcraft.distribution.ModDistributionIndex;

import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.locating.IModFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

final class ExportMetadata {
    private static final int MAX_MANIFEST_BYTES = 1024 * 1024;

    private ExportMetadata() {}

    static JsonObject read(Path gameDirectory) {
        var modpack = readModpack(gameDirectory.resolve("webcraft-modpack.json"), false);
        if (modpack == null) {
            modpack = readModpack(gameDirectory.resolve("manifest.json"), true);
        }
        if (modpack == null) {
            return null;
        }
        var metadata = new JsonObject();
        metadata.addProperty("version", 1);
        metadata.add("modpack", modpack);
        return metadata;
    }

    static void writeModLicenses(ExportArchive.EntryWriter writer, Path gameDirectory) throws IOException {
        String source = System.getProperty("webcraft.export.installationMetadata");
        var index = ModDistributionIndex.read(gameDirectory, source == null ? gameDirectory : Path.of(source));
        var identities = new IdentityHashMap<IModFile, Optional<ModDistributionIndex.Identity>>();
        var document = modLicenses(ModList.get().getMods(), mod -> {
            var file = mod.getOwningFile().getFile();
            return identities.computeIfAbsent(file, key -> Optional.ofNullable(key.getDiscoveryAttributes().parent()
                    == null ? index.identify(key.getFilePath()) : null)).orElse(null);
        });
        writer.write("mod-licenses.json", document.toString().getBytes(StandardCharsets.UTF_8));
    }

    static JsonObject modLicenses(List<IModInfo> mods, Function<IModInfo, ModDistributionIndex.Identity> identify) {
        var entries = new JsonArray();
        mods.stream().sorted(Comparator.comparing(IModInfo::getModId)).forEach(mod -> {
            var entry = new JsonObject();
            entry.addProperty("modId", mod.getModId());
            entry.addProperty("displayName", mod.getDisplayName());
            entry.addProperty("version", mod.getVersion().toString());
            String license = mod.getOwningFile().getLicense();
            if (license == null || license.isBlank()) {
                entry.add("declaredLicense", JsonNull.INSTANCE);
            } else {
                entry.addProperty("declaredLicense", license.strip());
            }
            var identity = identify.apply(mod);
            if (identity != null) identity.addTo(entry);
            entries.add(entry);
        });
        var document = new JsonObject();
        document.addProperty("version", 1);
        document.add("mods", entries);
        return document;
    }

    private static JsonObject readModpack(Path path, boolean curseForge) {
        if (!Files.isRegularFile(path)) {
            return null;
        }
        try (var input = Files.newInputStream(path)) {
            byte[] bytes = input.readNBytes(MAX_MANIFEST_BYTES + 1);
            if (bytes.length > MAX_MANIFEST_BYTES
                    || !(JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8).replaceFirst("^\uFEFF", ""))
                    instanceof JsonObject manifest)
                    || curseForge && !"minecraftModpack".equals(readText(manifest, "manifestType"))) {
                return null;
            }
            String name = readText(manifest, "name");
            String version = readText(manifest, "version");
            if (name == null || version == null) {
                return null;
            }
            var modpack = new JsonObject();
            modpack.addProperty("name", name);
            modpack.addProperty("version", version);
            return modpack;
        } catch (IOException | JsonParseException ignored) {
            return null;
        }
    }

    private static String readText(JsonObject manifest, String key) {
        var value = manifest.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            return null;
        }
        String text = value.getAsString().strip();
        return text.isEmpty() || text.length() > 256 ? null : text;
    }
}
