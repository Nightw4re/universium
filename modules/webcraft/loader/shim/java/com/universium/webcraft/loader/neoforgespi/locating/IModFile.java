package com.universium.webcraft.loader.neoforgespi.locating;

import java.nio.file.Path;

/** The JAR or directory a mod was loaded from. */
public interface IModFile {
    Path getFilePath();

    default Contents getContents() {
        return this::getFilePath;
    }

    default Discovery getDiscoveryAttributes() {
        return () -> null;
    }

    interface Contents {
        Path getPrimaryPath();
    }

    interface Discovery {
        /** The mod file this one is bundled in, or {@code null}. */
        IModFile parent();
    }
}
