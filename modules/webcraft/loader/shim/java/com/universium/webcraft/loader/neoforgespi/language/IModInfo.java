package com.universium.webcraft.loader.neoforgespi.language;

import org.apache.maven.artifact.versioning.ArtifactVersion;

public interface IModInfo {
    String getModId();

    String getDisplayName();

    ArtifactVersion getVersion();

    IModFileInfo getOwningFile();

    IConfigurable getConfig();
}
