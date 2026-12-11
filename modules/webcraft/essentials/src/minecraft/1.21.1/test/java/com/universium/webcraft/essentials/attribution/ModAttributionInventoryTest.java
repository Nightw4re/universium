package com.universium.webcraft.essentials.attribution;

import cpw.mods.jarhandling.JarContents;
import net.neoforged.fml.loading.moddiscovery.readers.JarModsDotTomlModFileReader;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.locating.IModFile;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ModAttributionInventoryTest {
    @TempDir Path instance;

    @Test
    void capturesLoaderFieldsAndSeparatesSharedAndAssetNotices() throws Exception {
        var archive = writeJar("two-mods.jar", """
                license = "  Custom license, version 3  "
                issueTrackerURL = "https://projects.example.org/issue-tracker"
                [[mods]]
                modId = "alpha"
                version = "1.2.3"
                displayName = "Alpha"
                authors = ["Alice Example", "Alpha Team"]
                contributors = "A contributor"
                credits = "Thanks to the mod testers."
                copyright = "Copyright 2024 Alpha Foundation"
                displayURL = "https://projects.example.org/alpha"
                documentationURL = "https://docs.example.org/alpha"
                sourceURL = "https://git.example.org/alpha"
                contactEmail = "alpha-support@example.org"
                supportURL = "https://support.example.org/alpha"
                contactURL = "https://secret@projects.example.org/contact"
                [[mods]]
                modId = "beta"
                version = "2"
                authors = "Beta Team"
                contactURL = "http://192.168.1.1/contact"
                supportURL = "https://projects.example.org/contact?token=secret"
                """, Map.of(
                "LICENSE", bytes("Terms found at the artifact root.\n".repeat(1500)),
                "META-INF/NOTICE.txt", bytes("Some bundled files have separate notices."),
                "assets/alpha/textures/LICENSE.txt", bytes("Alpha textures have separate terms."),
                "assets/alpha/textures/LICENSE.png", new byte[]{1, 2, 3},
                "assets/elsewhere/LICENSE", bytes("Unrelated asset namespace."),
                "META-INF/licenses/beta/ATTRIBUTION.md", bytes("Credits for Beta."),
                "META-INF/licenses/beta/EXCEPTION.txt", bytes("  Additional permission.\nNo redistribution of assets.\n"),
                "private.txt", bytes("Never include this file.")));
        var file = read(archive, ModFileDiscoveryAttributes.DEFAULT);
        try (var jar = close(file)) {
            var snapshot = capture(file);
            assertEquals(List.of("alpha", "beta"), snapshot.mods().stream().map(ModAttributionInventory.Mod::modId).toList());
            assertEquals(1, snapshot.artifacts().size());
            var artifact = snapshot.artifacts().getFirst();
            var alpha = snapshot.mods().getFirst();
            var beta = snapshot.mods().getLast();
            assertEquals("Alpha", alpha.displayName());
            assertEquals("1.2.3", alpha.version());
            assertEquals(artifact.artifactId(), alpha.artifactId());
            assertEquals("  Custom license, version 3  ", alpha.metadata().license().declared());
            assertEquals("artifact_metadata", alpha.metadata().license().declarations().getFirst().scope());
            assertEquals("loader_metadata", alpha.identitySource().kind());
            assertEquals(List.of("Alice Example", "Alpha Team"),
                    alpha.metadata().authors().stream().map(AttributionMetadata.Value::value).toList());
            assertEquals("A contributor", alpha.metadata().contributors().getFirst().value());
            assertEquals("Thanks to the mod testers.", alpha.metadata().credits().getFirst().value());
            assertEquals("Copyright 2024 Alpha Foundation", alpha.metadata().copyrightNotices().getFirst().value());
            assertEquals(List.of("website", "documentation", "source"),
                    alpha.metadata().projectLinks().stream().map(AttributionMetadata.Link::kind).toList());
            assertEquals(List.of("support", "email"), alpha.metadata().contacts().stream().map(AttributionMetadata.Link::kind).toList());
            assertEquals("issueTrackerURL", artifact.metadata().projectLinks().getFirst().source().field());
            assertEquals("missing", beta.metadata().contactsStatus());
            assertTrue(beta.metadata().contacts().isEmpty());
            assertTrue(beta.metadata().copyrightNotices().isEmpty());
            assertEquals("notice_found", alpha.assetLicenseStatus());
            assertEquals("unknown", beta.assetLicenseStatus());
            assertEquals(List.of("LICENSE", "META-INF/NOTICE.txt", "META-INF/licenses/beta/ATTRIBUTION.md",
                    "META-INF/licenses/beta/EXCEPTION.txt",
                    "assets/alpha/textures/LICENSE.txt"), artifact.documents().stream().map(doc -> doc.source().entry()).toList());
            assertEquals("Terms found at the artifact root.\n".repeat(1500), artifact.documents().getFirst().text());
            assertEquals("ambiguous", artifact.documents().getFirst().association());
            assertNull(artifact.documents().getFirst().modId());
            assertEquals("beta", artifact.documents().get(2).modId());
            assertEquals("exception", artifact.documents().get(3).kind());
            assertEquals("beta", artifact.documents().get(3).modId());
            assertEquals("  Additional permission.\nNo redistribution of assets.\n", artifact.documents().get(3).text());
            assertEquals("assets", artifact.documents().get(4).scope());
        }
    }

    @Test
    void preservesConflictsAndExplicitPackAttributionWithoutApplyingItToMods() throws Exception {
        Files.writeString(instance.resolve("pack.toml"), """
                name = "Fixture Pack"
                author = "Fixture Pack Team"
                version = "2.0"
                pack-format = "packwiz:1.1.0"
                license = "Pack-only terms"
                """);
        Files.writeString(instance.resolve("manifest.json"), "{broken pack metadata");
        var file = read(writeJar("conflict.jar", """
                license = "All Rights Reserved"
                [[mods]]
                modId = "conflict"
                version = "1"
                license = ["Apache-2.0", "Custom terms"]
                """, Map.of(AttributionDocuments.FORGE_TOML, bytes("""
                license = "All Rights Reserved"
                [[mods]]
                modId = "conflict"
                license = "MIT"
                authors = "Legacy credit"
                """))), ModFileDiscoveryAttributes.DEFAULT);
        try (var jar = close(file)) {
            var snapshot = capture(file);
            var details = snapshot.mods().getFirst().metadata();
            assertEquals("conflicting", details.license().status());
            assertNull(details.license().declared());
            assertEquals(List.of("Apache-2.0", "Custom terms", "MIT", "All Rights Reserved", "All Rights Reserved"),
                    details.license().declarations().stream().map(AttributionMetadata.Value::value).toList());
            assertEquals("All Rights Reserved", snapshot.artifacts().getFirst().metadata().license().declared());
            assertEquals(AttributionDocuments.FORGE_TOML, details.authors().getFirst().source().entry());
            assertEquals("Pack-only terms", snapshot.modpack().declarations().getFirst().metadata().license().declared());
            assertEquals("author", snapshot.modpack().declarations().getFirst().metadata().authors().getFirst().source().field());
            assertEquals("manifest.json", snapshot.modpack().issues().getFirst().entry());
        }
    }

    @Test
    void containsMalformedAndOversizedEntriesAndPreservesMissingStatus() throws Exception {
        var broken = read(writeJar("broken.jar", """
                license = "MIT"
                [[mods]]
                modId = "broken"
                version = "1"
                """, Map.of(AttributionDocuments.FORGE_TOML, bytes("[[mods]"),
                "LICENSE.txt", bytes("!".repeat(257 * 1024)),
                "NOTICE.txt", new byte[]{(byte) 0xC3, 0x28})), ModFileDiscoveryAttributes.DEFAULT);
        var other = read(writeJar("working.jar", """
                license = "All Rights Reserved"
                [[mods]]
                modId = "working"
                version = "1"
                """, Map.of("COPYING", bytes("Copyright information."))), ModFileDiscoveryAttributes.DEFAULT);
        try (var brokenJar = close(broken); var otherJar = close(other)) {
            var snapshot = capture(broken, other);
            assertEquals(List.of("unreadable_metadata", "oversized_entry", "unreadable_document"),
                    snapshot.artifacts().getFirst().issues().stream().map(AttributionDocuments.Issue::code).toList());
            assertTrue(snapshot.artifacts().getFirst().documents().isEmpty());
            assertEquals("Copyright information.", snapshot.artifacts().getLast().documents().getFirst().text());
            assertEquals("All Rights Reserved", snapshot.mods().getLast().metadata().license().declared());
            assertEquals("missing", snapshot.mods().getLast().metadata().authorsStatus());
            assertTrue(snapshot.mods().getLast().metadata().authors().isEmpty());
            var empty = new AttributionMetadata();
            assertEquals("missing", empty.license(null, false).status());
            assertEquals("ambiguous", empty.license(null, true).status());
            assertNull(empty.license(null, true).declared());
            empty.read(field -> field.equals("license") ? List.of("MIT", "Apache-2.0") : null,
                    "loader_metadata", null, "mod_metadata");
            assertEquals("multiple", empty.license(null, false).status());
        }
    }

    @Test
    void neverAssignsAnotherModsLegacyDescriptorOrNestedLicenseToTheParent() throws Exception {
        var bundledBytes = jarBytes("""
                license = "Bundled custom terms"
                [[mods]]
                modId = "bundled_example"
                version = "1"
                """, Map.of("COPYING", bytes("Bundled notice.")));
        var owner = read(writeJar("parent.jar", """
                license = "All Rights Reserved"
                [[mods]]
                modId = "parent_example"
                version = "1"
                """, Map.of("META-INF/jarjar/child.jar", bundledBytes,
                AttributionDocuments.FORGE_TOML, bytes("""
                        license = "Wrong license"
                        [[mods]]
                        modId = "unloaded_mod"
                        authors = "Unrelated author"
                        """))), ModFileDiscoveryAttributes.DEFAULT);
        try (var ownerJar = close(owner)) {
            Path embedded = owner.findResource("META-INF/jarjar/child.jar");
            var uri = URI.create("jij:" + embedded.toUri().getRawSchemeSpecificPart()).normalize();
            try (var fs = FileSystems.newFileSystem(uri, Map.of("packagePath", embedded))) {
                var child = read(fs.getPath("/"), ModFileDiscoveryAttributes.DEFAULT.withParent(owner));
                try (var childJar = close(child)) {
                    var snapshot = capture(owner, child);
                    var childMod = snapshot.mods().getFirst();
                    var parentMod = snapshot.mods().getLast();
                    assertEquals("bundled_mod", childMod.kind());
                    assertEquals("Bundled custom terms", childMod.metadata().license().declared());
                    assertEquals("All Rights Reserved", parentMod.metadata().license().declared());
                    assertFalse(snapshot.artifacts().getLast().bundled());
                    var bundled = snapshot.artifacts().getFirst();
                    assertTrue(bundled.bundled());
                    assertEquals(parentMod.artifactId(), bundled.parentArtifactId());
                    assertTrue(bundled.issues().isEmpty(), bundled.issues()::toString);
                    assertEquals(1, bundled.documents().size());
                    assertEquals("Bundled notice.", bundled.documents().getFirst().text());
                    assertTrue(snapshot.artifacts().getLast().documents().isEmpty());
                }
            }
        }
    }

    private ModAttributionInventory.Snapshot capture(IModFile... files) {
        var mods = new ArrayList<IModInfo>();
        for (var file : files) mods.addAll(file.getModInfos());
        return ModAttributionInventory.capture(mods, instance);
    }

    private Path writeJar(String name, String descriptor, Map<String, byte[]> contents) throws IOException {
        return Files.write(instance.resolve(name), jarBytes(descriptor, contents));
    }

    private static byte[] jarBytes(String descriptor, Map<String, byte[]> contents) throws IOException {
        var output = new ByteArrayOutputStream();
        try (var jar = new ZipOutputStream(output)) {
            addEntry(jar, "META-INF/neoforge.mods.toml", bytes("modLoader = \"javafml\"\nloaderVersion = \"[1,)\"\n" + descriptor));
            for (var entry : contents.entrySet()) addEntry(jar, entry.getKey(), entry.getValue());
        }
        return output.toByteArray();
    }

    private static void addEntry(ZipOutputStream jar, String name, byte[] contents) throws IOException {
        jar.putNextEntry(new ZipEntry(name));
        jar.write(contents);
        jar.closeEntry();
    }

    private static IModFile read(Path path, ModFileDiscoveryAttributes attributes) {
        return JarModsDotTomlModFileReader.createModFile(JarContents.of(path), attributes);
    }

    private static AutoCloseable close(IModFile file) {
        return file.getSecureJar()::close;
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
