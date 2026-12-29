package com.universium.webcraft.essentials.attribution;

import net.neoforged.neoforgespi.locating.IModFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;

final class AttributionArchive implements AutoCloseable {
    private static final long MAX_COMPRESSED_TEXT_BYTES = 128L * 1024;

    private final Path root;
    private final FileSystem zipPaths;
    private final ZipFile zip;

    private AttributionArchive(Path root, FileSystem zipPaths, ZipFile zip) {
        this.root = root;
        this.zipPaths = zipPaths;
        this.zip = zip;
    }

    static AttributionArchive open(IModFile file) throws IOException {
        // FML 11 extracts nested artifacts to its cache before creating their JarContents.
        Path primary = file.getContents().getPrimaryPath();
        // A directory can be read in place, also the root of an archive nested in another one.
        if (Files.isDirectory(primary)) return new AttributionArchive(primary, null, null);
        if (primary.getFileSystem() != FileSystems.getDefault()) throw new IOException("Unsupported archive filesystem");
        var zip = new ZipFile(primary.toFile());
        try {
            var paths = FileSystems.newFileSystem(primary);
            return new AttributionArchive(paths.getPath("/"), paths, zip);
        } catch (IOException | RuntimeException exception) {
            zip.close();
            throw exception;
        }
    }

    Path root() {
        return root;
    }

    InputStream openEntry(String name) throws IOException {
        if (zip == null) {
            var base = root.toRealPath();
            var path = base.resolve(name).toRealPath();
            if (!path.startsWith(base) || !Files.isRegularFile(path)) throw new IOException("Unavailable entry");
            return Files.newInputStream(path);
        }
        var entry = zip.getEntry(name);
        if (entry == null || entry.isDirectory()) throw new IOException("Unavailable entry");
        if (entry.getCompressedSize() > MAX_COMPRESSED_TEXT_BYTES) {
            throw new IOException("Compressed entry exceeds the read limit");
        }
        return zip.getInputStream(entry);
    }

    @Override
    public void close() throws IOException {
        if (zip == null) return;
        try (zipPaths; zip) {
            // Close both views of the same installed archive.
        }
    }
}
