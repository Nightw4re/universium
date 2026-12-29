package com.universium.webcraft.core;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlParser;
import com.electronwill.nightconfig.toml.TomlWriter;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class InstanceConfigMigration {
    static final String INFO_FILE = "webcraft-server-info.toml";
    static final String STATUS_FILE = "webcraft-server-status.toml";
    static final Map<String, String> SERVER = Map.of(
            "bindAddress", "bindAddress", "port", "port", "viewerUuid", "viewerUuid",
            "singleplayerAllowNetwork", "singleplayerAllowNetwork", "websocketOrigins", "websocketOrigins",
            "accountLinksAllowRemote", "accountLinksAllowRemote", "playerHistoryLoopbackOnly", "playerHistoryLoopbackOnly",
            "onlinePlayersLoopbackOnly", "onlinePlayersLoopbackOnly", "playerRosterLoopbackOnly", "playerRosterLoopbackOnly",
            "advancementsLoopbackOnly", "advancementsLoopbackOnly");
    static final Map<String, String> INFO = Map.of("name", "serverName", "joinAddress", "joinAddress",
            "exposure", "serverInfoExposure", "loopbackOnly", "serverInfoLoopbackOnly");
    static final Map<String, String> STATUS = Map.of("exposure", "serverStatusExposure", "loopbackOnly", "serverStatusLoopbackOnly");

    private InstanceConfigMigration() {}

    /** World folders are applied in order, so a setting from a later one wins. */
    static void load(InstanceSettings settings, Path configDir, Path... worldConfigDirs) throws IOException {
        settings.config = null;
        var base = migrate(configDir, settings.spec, false);
        var effective = CommentedConfig.copy(base);
        for (Path worldConfigDir : worldConfigDirs) {
            migrate(worldConfigDir, settings.spec, true).entrySet()
                    .forEach(entry -> effective.set(entry.getKey(), entry.getValue()));
        }
        settings.spec.correct(effective);
        settings.config = effective;
    }

    private static CommentedConfig migrate(Path directory, ModConfigSpec spec, boolean world) throws IOException {
        Path destination = directory.resolve(InstanceSettings.FILE_NAME);
        var instance = read(destination);
        Map<Path, CommentedConfig> cleanup = new LinkedHashMap<>();
        move(directory.resolve(ServerSettings.FILE_NAME), SERVER, instance, cleanup, spec, world);
        move(directory.resolve(INFO_FILE), INFO, instance, cleanup, spec, world);
        move(directory.resolve(STATUS_FILE), STATUS, instance, cleanup, spec, world);
        validate(instance, spec, destination);
        boolean generate = !world && Files.notExists(destination);
        if (generate) {
            spec.correct(instance);
        }
        if (generate || !cleanup.isEmpty()) {
            Files.createDirectories(directory);
            write(destination, instance);
            cleanup.forEach(InstanceConfigMigration::write);
        }
        return instance;
    }

    private static void move(Path source, Map<String, String> keys, CommentedConfig instance,
                             Map<Path, CommentedConfig> cleanup, ModConfigSpec spec, boolean world) throws IOException {
        var legacy = read(source);
        if (keys.keySet().stream().noneMatch(legacy::contains)) return;

        keys.forEach((oldKey, newKey) -> {
            if (!instance.contains(newKey)) {
                ModConfigSpec.ValueSpec valueSpec = spec.getSpec().get(newKey);
                Object value = legacy.get(oldKey);
                if (legacy.contains(oldKey)) {
                    Object corrected = valueSpec.test(value) ? value : valueSpec.correct(value);
                    instance.set(newKey, serialized(corrected));
                    String comment = legacy.getComment(oldKey);
                    if (comment != null) instance.setComment(newKey, comment);
                } else if (world) {
                    // A legacy world file replaced the corresponding global file, including its defaults.
                    instance.set(newKey, serialized(valueSpec.getDefault()));
                }
            }
            legacy.remove(oldKey);
            legacy.removeComment(oldKey);
        });
        cleanup.put(source, legacy);
    }

    private static Object serialized(Object value) {
        return value instanceof Enum<?> option ? option.name() : value;
    }

    private static void validate(CommentedConfig instance, ModConfigSpec spec, Path path) throws IOException {
        for (var entry : instance.entrySet()) {
            ModConfigSpec.ValueSpec valueSpec = spec.getSpec().get(List.of(entry.getKey()));
            if (valueSpec != null && !valueSpec.test(entry.getValue())) {
                throw new IOException("Invalid WebCraft instance setting " + entry.getKey() + " in " + path);
            }
        }
    }

    private static CommentedConfig read(Path path) throws IOException {
        if (Files.notExists(path)) return CommentedConfig.inMemory();
        try (var reader = Files.newBufferedReader(path)) {
            return new TomlParser().parse(reader);
        }
    }

    private static void write(Path path, CommentedConfig config) {
        new TomlWriter().write(config, path, WritingMode.REPLACE_ATOMIC);
    }

}
