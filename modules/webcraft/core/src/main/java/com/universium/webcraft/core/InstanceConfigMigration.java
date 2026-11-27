package com.universium.webcraft.core;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableCommentedConfig;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlParser;
import com.electronwill.nightconfig.toml.TomlWriter;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class InstanceConfigMigration {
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

    static void load(InstanceSettings settings, Path configDir, Path worldConfigDir) throws IOException {
        settings.config = null;
        var base = migrate(configDir, settings.spec, false);
        var world = migrate(worldConfigDir, settings.spec, true);
        var effective = CommentedConfig.copy(base);
        world.entrySet().forEach(entry -> effective.set(entry.getKey(), entry.getValue()));
        settings.spec.correct(effective);
        settings.config = effective;
    }

    private static CommentedConfig migrate(Path directory, ModConfigSpec spec, boolean world) throws IOException {
        Path destination = directory.resolve(InstanceSettings.FILE_NAME);
        var instance = read(destination);
        Map<Path, CommentedConfig> cleanup = new LinkedHashMap<>();
        move(directory.resolve(ServerSettings.FILE_NAME), SERVER, instance, cleanup, spec, world);
        move(directory.resolve(ServerInfoSettings.FILE_NAME), INFO, instance, cleanup, spec, world);
        move(directory.resolve(ServerStatusSettings.FILE_NAME), STATUS, instance, cleanup, spec, world);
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

    // NeoForge corrects unknown keys before server startup. Keep only known legacy keys until migration commits.
    record LegacySpec(ModConfigSpec delegate, Map<String, String> keys) implements IConfigSpec {
        @Override
        public boolean isEmpty() { return delegate.isEmpty(); }

        @Override
        public void validateSpec(ModConfig config) { delegate.validateSpec(config); }

        @Override
        public boolean isCorrect(UnmodifiableCommentedConfig config) {
            return delegate.isCorrect(features(config));
        }

        @Override
        public void correct(CommentedConfig config) {
            var corrected = features(config);
            delegate.correct(corrected);
            keys.keySet().forEach(key -> {
                if (config.contains(key)) corrected.set(key, config.get(key));
                String comment = config.getComment(key);
                if (comment != null) corrected.setComment(key, comment);
            });
            config.clear();
            config.clearComments();
            config.putAll(corrected);
            config.putAllComments(corrected);
        }

        @Override
        public void acceptConfig(ILoadedConfig loaded) {
            if (loaded == null) {
                delegate.acceptConfig(null);
                return;
            }
            var config = loaded.config();
            var legacy = CommentedConfig.inMemory();
            keys.keySet().forEach(key -> {
                if (config.contains(key)) legacy.set(key, config.remove(key));
                String comment = config.removeComment(key);
                if (comment != null) legacy.setComment(key, comment);
            });
            try {
                delegate.acceptConfig(loaded);
            } finally {
                config.putAll(legacy);
                config.putAllComments(legacy);
            }
        }

        private CommentedConfig features(UnmodifiableCommentedConfig config) {
            var features = CommentedConfig.copy(config);
            keys.keySet().forEach(key -> {
                features.remove(key);
                features.removeComment(key);
            });
            return features;
        }
    }
}