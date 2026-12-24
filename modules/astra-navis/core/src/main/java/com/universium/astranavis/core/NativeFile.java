package com.universium.astranavis.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/** Takes the physics library out of the jar, because the system can only load it from a file. */
final class NativeFile {
    private NativeFile() {
    }

    /** The folder in the jar for this system, such as {@code windows-x86_64}. */
    static String platform(String os, String arch) {
        String system = os.toLowerCase(Locale.ROOT);
        system = system.startsWith("windows") ? "windows" : system.startsWith("mac") ? "macos" : "linux";
        String machine = arch.equals("amd64") || arch.equals("x86_64") ? "x86_64" : arch;
        return system + "-" + machine;
    }

    static Path unpack() {
        String platform = platform(System.getProperty("os.name"), System.getProperty("os.arch"));
        String name = System.mapLibraryName("astranavis_native");
        String resource = "/astranavis/native/" + platform + "/" + name;
        try (InputStream in = NativeFile.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new UnsupportedOperationException("This build of Astra Navis has no physics library for "
                        + platform);
            }
            Path file = Files.createTempDirectory("astranavis").resolve(name);
            Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            // Windows keeps a loaded library open, so these may stay behind in the temporary folder there.
            file.toFile().deleteOnExit();
            file.getParent().toFile().deleteOnExit();
            return file;
        } catch (IOException e) {
            throw new IllegalStateException("Could not unpack the physics library", e);
        }
    }
}
