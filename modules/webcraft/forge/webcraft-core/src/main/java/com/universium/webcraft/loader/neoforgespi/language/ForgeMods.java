package com.universium.webcraft.loader.neoforgespi.language;

import com.universium.webcraft.loader.neoforgespi.locating.IModFile;
import org.apache.maven.artifact.versioning.ArtifactVersion;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Forge's mods, read the way WebCraft reads mods. */
public final class ForgeMods {
    private ForgeMods() {}

    public static List<IModInfo> all() {
        var files = new LinkedHashMap<net.minecraftforge.forgespi.locating.IModFile, IModFile>();
        return net.minecraftforge.fml.ModList.getMods().stream().map(mod -> info(mod, files)).toList();
    }

    private static IModInfo info(net.minecraftforge.forgespi.language.IModInfo mod,
                                 Map<net.minecraftforge.forgespi.locating.IModFile, IModFile> files) {
        var owningFile = mod.getOwningFile();
        IModFile file = files.computeIfAbsent(owningFile.getFile(), found -> {
            Path path = found.getFilePath();
            return () -> path;
        });
        IModFileInfo owner = new IModFileInfo() {
            @Override
            public IModFile getFile() {
                return file;
            }

            @Override
            public String getLicense() {
                return owningFile.getLicense();
            }

            @Override
            public IConfigurable getConfig() {
                return configurable(owningFile.getConfig());
            }
        };
        return new IModInfo() {
            @Override
            public String getModId() {
                return mod.getModId();
            }

            @Override
            public String getDisplayName() {
                return mod.getDisplayName();
            }

            @Override
            public ArtifactVersion getVersion() {
                return mod.getVersion();
            }

            @Override
            public IModFileInfo getOwningFile() {
                return owner;
            }

            @Override
            public IConfigurable getConfig() {
                return configurable(mod.getConfig());
            }
        };
    }

    private static IConfigurable configurable(net.minecraftforge.forgespi.language.IConfigurable values) {
        return new IConfigurable() {
            @Override
            public <T> Optional<T> getConfigElement(String... key) {
                return values.getConfigElement(key);
            }
        };
    }
}
