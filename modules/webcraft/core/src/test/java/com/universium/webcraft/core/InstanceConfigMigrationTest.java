package com.universium.webcraft.core;

import com.electronwill.nightconfig.toml.TomlParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class InstanceConfigMigrationTest {
    @TempDir Path root;

    @Test
    void migratesIdentityAndAccessPoliciesWithoutMovingFeatures() throws IOException {
        var config = Files.createDirectory(root.resolve("config"));
        var server = config.resolve(ServerSettings.FILE_NAME);
        Files.writeString(server, """
                listenerEnabled = true
                apiTransport = "BOTH"
                bindAddress = "10.0.0.5"
                port = 9000
                viewerUuid = "00000000-0000-0000-0000-000000000001"
                websocketOrigins = ["https://example.org"]
                accountLinksAllowRemote = true
                playerHistoryLoopbackOnly = true
                onlinePlayersLoopbackOnly = false
                playerRosterLoopbackOnly = false
                advancementsLoopbackOnly = false
                """);
        var info = config.resolve(InstanceConfigMigration.INFO_FILE);
        Files.writeString(info, """
                name = "Example"
                joinAddress = "play.example.org"
                exposure = "INTERNAL"
                loopbackOnly = true
                publishMotd = true
                [modpack]
                publishName = true
                """);
        Files.writeString(config.resolve(InstanceConfigMigration.STATUS_FILE), "exposure = 'PUBLIC'\nloopbackOnly = true\n");
        var settings = new InstanceSettings();
        var world = root.resolve("world/serverconfig");
        InstanceConfigMigration.load(settings, config, world);
        assertEquals(9000, settings.value(settings.port));
        assertEquals("Example", settings.value(settings.serverName));
        assertEquals("play.example.org", settings.value(settings.joinAddress));
        assertEquals("10.0.0.5", settings.listenerHost(true));
        assertEquals("127.0.0.1", settings.listenerHost(false));
        assertEquals(List.of("https://example.org"), settings.value(settings.websocketOrigins));
        assertFalse(settings.value(settings.viewerUuid).isBlank());
        assertTrue(settings.value(settings.accountLinksAllowRemote));
        assertTrue(settings.value(settings.playerHistoryLoopbackOnly));
        assertFalse(settings.value(settings.onlinePlayersLoopbackOnly));
        assertFalse(settings.value(settings.playerRosterLoopbackOnly));
        assertFalse(settings.value(settings.advancementsLoopbackOnly));
        assertEquals(FeedExposure.INTERNAL, settings.value(settings.serverInfoExposure));
        assertEquals(FeedExposure.PUBLIC, settings.value(settings.serverStatusExposure));
        assertTrue(settings.value(settings.serverInfoLoopbackOnly));
        assertTrue(settings.value(settings.serverStatusLoopbackOnly));
        var parser = new TomlParser();
        assertEquals(true, parser.parse(Files.readString(server)).get("listenerEnabled"));
        assertEquals("BOTH", parser.parse(Files.readString(server)).get("apiTransport"));
        assertFalse(parser.parse(Files.readString(server)).contains("port"));
        assertEquals(true, parser.parse(Files.readString(info)).get("modpack.publishName"));
        assertFalse(parser.parse(Files.readString(info)).contains("exposure"));
        var destination = config.resolve(InstanceSettings.FILE_NAME);
        String migrated = Files.readString(destination);
        InstanceConfigMigration.load(settings, config, world);
        assertEquals(migrated, Files.readString(destination));
        assertFalse(Files.exists(world));
    }

    @Test
    void worldMigrationRespectsExistingInstanceValuesAndLegacyFileDefaults() throws IOException {
        var config = Files.createDirectory(root.resolve("config"));
        var world = Files.createDirectory(root.resolve("serverconfig"));
        Files.writeString(config.resolve(ServerSettings.FILE_NAME), "port = 9000\naccountLinksAllowRemote = true\n");
        Files.writeString(config.resolve(InstanceConfigMigration.INFO_FILE), "name = 'Global'\n");
        Files.writeString(world.resolve(ServerSettings.FILE_NAME), "port = 9001\nsingleplayerAllowNetwork = true\n");
        Files.writeString(world.resolve(InstanceSettings.FILE_NAME), "port = 9002\n");
        var settings = new InstanceSettings();
        InstanceConfigMigration.load(settings, config, world);
        assertEquals(9002, settings.value(settings.port));
        assertEquals("Global", settings.value(settings.serverName));
        assertTrue(settings.value(settings.singleplayerAllowNetwork));
        assertFalse(settings.value(settings.accountLinksAllowRemote));
        InstanceConfigMigration.load(settings, config, root.resolve("other-world"));
        assertEquals(9000, settings.value(settings.port));
        assertTrue(settings.value(settings.accountLinksAllowRemote));
    }

    @Test
    void invalidDestinationDoesNotRemoveLegacyRestrictions() throws IOException {
        var source = root.resolve(InstanceConfigMigration.INFO_FILE);
        String legacy = "exposure = 'INTERNAL'\nloopbackOnly = true\n";
        Files.writeString(source, legacy);
        Files.writeString(root.resolve(InstanceSettings.FILE_NAME), "serverInfoLoopbackOnly = 'invalid'\n");
        assertThrows(IOException.class, () -> InstanceConfigMigration.load(new InstanceSettings(), root, root.resolve("world")));
        assertEquals(legacy, Files.readString(source));
    }

    @Test
    void neoforgeCorrectionKeepsLegacyKeysUntilMigration() {
        var builder = new net.neoforged.neoforge.common.ModConfigSpec.Builder();
        builder.define("publishMotd", false);
        var spec = new com.universium.webcraft.api.WebCraftLegacySpec(builder.build(), InstanceConfigMigration.INFO);
        var config = new TomlParser().parse(new StringReader("exposure = 'INTERNAL'\nloopbackOnly = true\nunknown = true\n"));
        spec.correct(config);
        assertTrue(spec.isCorrect(config));
        assertEquals("INTERNAL", config.get("exposure"));
        assertEquals(true, config.get("loopbackOnly"));
        assertFalse(config.contains("unknown"));
        assertTrue(config.contains("publishMotd"));
    }

    @Test
    void appliesLaterWorldFoldersOverEarlierOnes(@TempDir Path root) throws Exception {
        var older = Files.createDirectories(root.resolve("world/serverconfig"));
        var newer = Files.createDirectories(root.resolve("world/syncedconfig"));
        Files.writeString(older.resolve(InstanceSettings.FILE_NAME), "port = 9001\nserverName = 'Older'\n");
        Files.writeString(newer.resolve(InstanceSettings.FILE_NAME), "port = 9002\n");
        var settings = new InstanceSettings();
        InstanceConfigMigration.load(settings, root.resolve("config"), older, newer);
        assertEquals(9002, settings.value(settings.port));
        assertEquals("Older", settings.value(settings.serverName));
    }
}
