package com.universium.webcraft.exporter;

import com.google.gson.JsonParser;
import com.universium.webcraft.distribution.ModDistributionIndex;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

final class ExportMetadataTest {
    @Test
    void readsCurseForgeIdentityAndOmitsOtherManifestData(@TempDir Path directory) throws IOException {
        Files.writeString(directory.resolve("manifest.json"), """
                {"manifestType":"minecraftModpack","name":"All the Mods 10","version":"8.1","files":[]}
                """);
        assertEquals(JsonParser.parseString("""
                {"version":1,"modpack":{"name":"All the Mods 10","version":"8.1"}}
                """), ExportMetadata.read(directory));
    }

    @Test
    void prefersExplicitIdentityAndFallsBackWhenItIsMalformed(@TempDir Path directory) throws IOException {
        Files.writeString(directory.resolve("manifest.json"), """
                {"manifestType":"minecraftModpack","name":"Installed Pack","version":"2.0"}
                """);
        var override = directory.resolve("webcraft-modpack.json");
        Files.writeString(override, """
                {"name":" Export Profile ","version":"custom-3"}
                """);
        assertEquals("Export Profile", ExportMetadata.read(directory).getAsJsonObject("modpack").get("name").getAsString());

        Files.writeString(override, "{");
        assertEquals("Installed Pack", ExportMetadata.read(directory).getAsJsonObject("modpack").get("name").getAsString());
    }

    @Test
    void exportsOnlyDeclaredModLicensesInModIdOrder() {
        var document = ExportMetadata.modLicenses(List.of(mod("beta", ""), mod("alpha", " MIT ")),
                mod -> mod.getModId().equals("alpha") ? new ModDistributionIndex.Identity("curseforge", "42", "73") : null);
        assertEquals(JsonParser.parseString("""
                {"version":1,"mods":[
                  {"modId":"alpha","displayName":"alpha","version":"1.0","declaredLicense":"MIT",
                   "provider":"curseforge","projectId":"42","fileId":"73"},
                  {"modId":"beta","displayName":"beta","version":"1.0","declaredLicense":null}
                ]}
                """), document);
    }

    private static IModInfo mod(String id, String license) {
        var file = (IModFileInfo) Proxy.newProxyInstance(IModFileInfo.class.getClassLoader(),
                new Class<?>[]{IModFileInfo.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getLicense")) return license;
                    throw new UnsupportedOperationException(method.getName());
                });
        return (IModInfo) Proxy.newProxyInstance(IModInfo.class.getClassLoader(), new Class<?>[]{IModInfo.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getModId", "getDisplayName" -> id;
                    case "getVersion" -> new DefaultArtifactVersion("1.0");
                    case "getOwningFile" -> file;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void omitsUnknownIdentity(@TempDir Path directory) throws IOException {
        assertNull(ExportMetadata.read(directory));
        Files.writeString(directory.resolve("manifest.json"), """
                {"name":"Unrelated Manifest","version":"1.0"}
                """);
        assertNull(ExportMetadata.read(directory));
        Files.writeString(directory.resolve("manifest.json"), """
                {"manifestType":"minecraftModpack","name":"Incomplete","version":" "}
                """);
        assertNull(ExportMetadata.read(directory));
    }
}
