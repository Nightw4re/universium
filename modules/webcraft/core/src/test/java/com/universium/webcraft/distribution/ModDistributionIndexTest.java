package com.universium.webcraft.distribution;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

final class ModDistributionIndexTest {
    private static final String HASH = "a9993e364706816aba3e25717850c26c9cd0d89d";
    @TempDir Path root;

    @Test
    void matchesInstalledCurseForgeFileAcrossIsolatedDirectories() throws IOException {
        var jar = jar("fixture.jar");
        var profile = Files.createDirectory(root.resolve("original-profile"));
        writeCurseForge(profile, 84);
        var index = ModDistributionIndex.read(root, profile);
        assertEquals(new ModDistributionIndex.Identity("curseforge", "42", "84"), index.identify(jar));
        assertNull(index.identify(Files.writeString(root.resolve("fixture.jar"), "abc")));
        Files.writeString(jar, "abd");
        assertNull(index.identify(jar));
    }

    @Test
    void skipsUnmappableManifestAndMalformedMetadata() throws IOException {
        var jar = jar("fixture.jar");
        Files.writeString(root.resolve("manifest.json"), """
                {"manifestType":"minecraftModpack","files":[{"projectID":42,"fileID":84}]}
                """);
        Files.writeString(root.resolve("minecraftinstance.json"), "{bad");
        assertNull(ModDistributionIndex.read(root, root).identify(jar));
    }

    @Test
    void requiresAnUnambiguousHashVerifiedModrinthIdentity() throws IOException {
        var jar = jar("fixture.jar");
        var index = root.resolve("modrinth.index.json");
        var body = """
                {"formatVersion":1,"game":"minecraft","files":[{
                  "path":"mods/fixture.jar","fileSize":3,"hashes":{"sha1":"%s"},
                  "downloads":["%s"]
                }]}
                """;
        Files.writeString(index, body.formatted(HASH, "https://cdn.modrinth.com.evil.example/data/abcdefgh/versions/12345678/fixture.jar"));
        assertNull(ModDistributionIndex.read(root, root).identify(jar));
        Files.writeString(index, body.formatted(HASH, "https://cdn.modrinth.com/data/abcdefgh/versions/12345678/fixture.jar"));
        assertEquals(new ModDistributionIndex.Identity("modrinth", "abcdefgh", "12345678"),
                ModDistributionIndex.read(root, root).identify(jar));
        writeCurseForge(root, 84);
        assertNull(ModDistributionIndex.read(root, root).identify(jar));
    }

    private Path jar(String name) throws IOException {
        return Files.writeString(Files.createDirectory(root.resolve("mods")).resolve(name), "abc");
    }

    private static void writeCurseForge(Path profile, int fileId) throws IOException {
        Files.writeString(profile.resolve("minecraftinstance.json"), """
                {"installedAddons":[{
                  "modSource":0,"addonID":42,"fileNameOnDisk":"fixture.jar",
                  "installedFile":{"id":%d,"projectId":42,"fileNameOnDisk":"fixture.jar","fileLength":3,
                    "hashes":[{"type":1,"value":"%s"}]},
                  "latestFile":{"id":999}
                }]}
                """.formatted(fileId, HASH));
    }
}
