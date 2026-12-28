package com.universium.webcraft.loader.neoforgespi.language;

import com.universium.webcraft.loader.neoforgespi.locating.IModFile;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.fabricmc.loader.api.metadata.Person;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

/** Fabric's mod containers, read the way WebCraft reads mods. */
public final class FabricMods {
    private FabricMods() {}

    public static List<IModInfo> all() {
        var files = new LinkedHashMap<String, IModFile>();
        var mods = new ArrayList<IModInfo>();
        for (var mod : FabricLoader.getInstance().getAllMods()) {
            // "java" stands for the Java runtime, whose directory is not an artifact of the instance.
            if (mod.getMetadata().getId().equals("java")) continue;
            mods.add(info(mod, file(mod, files)));
        }
        return List.copyOf(mods);
    }

    private static IModFile file(net.fabricmc.loader.api.ModContainer mod, Map<String, IModFile> files) {
        String id = mod.getMetadata().getId();
        var known = files.get(id);
        if (known != null) return known;
        var parent = mod.getContainingMod().map(containing -> file(containing, files)).orElse(null);
        var origin = mod.getOrigin();
        // A bundled mod has no file of its own; its root lies inside the archive that carries it.
        Path path = origin.getKind() == ModOrigin.Kind.PATH ? origin.getPaths().getFirst() : mod.getRootPaths().getFirst();
        IModFile file = new IModFile() {
            @Override
            public Path getFilePath() {
                return path;
            }

            @Override
            public Discovery getDiscoveryAttributes() {
                return () -> parent;
            }
        };
        files.put(id, file);
        return file;
    }

    private static IModInfo info(net.fabricmc.loader.api.ModContainer mod, IModFile file) {
        var metadata = mod.getMetadata();
        IConfigurable values = configurable(metadata);
        IModFileInfo owner = new IModFileInfo() {
            @Override
            public IModFile getFile() {
                return file;
            }

            @Override
            public String getLicense() {
                return String.join(", ", metadata.getLicense());
            }

            @Override
            public IConfigurable getConfig() {
                return values;
            }
        };
        var version = new DefaultArtifactVersion(metadata.getVersion().getFriendlyString());
        return new IModInfo() {
            @Override
            public String getModId() {
                return metadata.getId();
            }

            @Override
            public String getDisplayName() {
                return metadata.getName();
            }

            @Override
            public ArtifactVersion getVersion() {
                return version;
            }

            @Override
            public IModFileInfo getOwningFile() {
                return owner;
            }

            @Override
            public IConfigurable getConfig() {
                return values;
            }
        };
    }

    private static IConfigurable configurable(ModMetadata metadata) {
        return new IConfigurable() {
            @Override
            @SuppressWarnings("unchecked")
            public <T> Optional<T> getConfigElement(String... key) {
                Object value = switch (String.join(".", key)) {
                    case "license" -> String.join(", ", metadata.getLicense());
                    case "authors" -> metadata.getAuthors().stream().map(Person::getName).toList();
                    case "contributors" -> metadata.getContributors().stream().map(Person::getName).toList();
                    case "contact.homepage" -> metadata.getContact().get("homepage").orElse(null);
                    case "contact.docs" -> metadata.getContact().get("docs").orElse(null);
                    case "contact.sources" -> metadata.getContact().get("sources").orElse(null);
                    case "contact.issues" -> metadata.getContact().get("issues").orElse(null);
                    case "contact.email" -> metadata.getContact().get("email").orElse(null);
                    case "description" -> metadata.getDescription();
                    default -> null;
                };
                if (value instanceof List<?> list && list.isEmpty()) value = null;
                return Optional.ofNullable((T) value);
            }
        };
    }
}
