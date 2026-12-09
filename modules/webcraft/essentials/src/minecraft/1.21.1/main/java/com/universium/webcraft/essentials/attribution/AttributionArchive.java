package com.universium.webcraft.essentials.attribution;

import com.google.common.io.ByteStreams;
import net.neoforged.jarjar.nio.pathfs.PathFileSystem;
import net.neoforged.neoforgespi.locating.IModFile;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

final class AttributionArchive implements AutoCloseable {
    private static final int MAX_NESTING = 4;
    private static final long MAX_SEARCH_BYTES = 8L * 1024 * 1024;
    private static final long MAX_COMPRESSED_TEXT_BYTES = 128L * 1024;
    private static final int MAX_SEARCH_ENTRIES = 4_096;

    private final Path directory;
    private final ZipFile zip;
    private final List<String> nestedEntries;

    private AttributionArchive(Path directory, ZipFile zip, List<String> nestedEntries) {
        this.directory = directory;
        this.zip = zip;
        this.nestedEntries = nestedEntries;
    }

    static AttributionArchive open(IModFile file) throws IOException {
        var chain = new ArrayList<String>();
        var primary = file.getSecureJar().getPrimaryPath();
        while (primary.getFileSystem() instanceof PathFileSystem nested) {
            var parent = file.getDiscoveryAttributes().parent();
            if (parent == null || chain.size() >= MAX_NESTING) throw new IOException("Unresolved nested archive");
            var target = nested.getTarget().toAbsolutePath().normalize();
            var parentRoot = parent.getSecureJar().getRootPath().toAbsolutePath().normalize();
            if (!target.startsWith(parentRoot)) throw new IOException("Unresolved nested entry");
            chain.add(parentRoot.relativize(target).toString().replace('\\', '/'));
            file = parent;
            primary = file.getSecureJar().getPrimaryPath();
        }
        if (primary.getFileSystem() != FileSystems.getDefault()) {
            throw new IOException("Unsupported archive filesystem");
        }
        if (Files.isDirectory(primary) && chain.isEmpty()) return new AttributionArchive(primary, null, List.of());
        return new AttributionArchive(null, new ZipFile(primary.toFile()), List.copyOf(chain.reversed()));
    }

    InputStream openEntry(String entry, AttributionDocuments.Budget budget) throws IOException {
        if (directory != null) {
            var root = directory.toRealPath();
            var path = root.resolve(entry).toRealPath();
            if (!path.startsWith(root) || !Files.isRegularFile(path)) throw new IOException("Unavailable entry");
            return Files.newInputStream(path);
        }
        if (nestedEntries.isEmpty()) return zipEntry(entry, MAX_COMPRESSED_TEXT_BYTES);
        InputStream input = zipEntry(nestedEntries.getFirst(), MAX_SEARCH_BYTES);
        try {
            for (String child : nestedEntries.subList(1, nestedEntries.size())) {
                input = nestedEntry(input, child, budget);
            }
            return nestedEntry(input, entry, budget);
        } catch (IOException | RuntimeException exception) {
            input.close();
            throw exception;
        }
    }

    private InputStream zipEntry(String name, long compressedLimit) throws IOException {
        var entry = zip.getEntry(name);
        if (entry == null || entry.isDirectory()) throw new IOException("Unavailable entry");
        if (entry.getCompressedSize() > compressedLimit) throw new IOException("Compressed entry exceeds the read limit");
        return zip.getInputStream(entry);
    }

    private static InputStream nestedEntry(InputStream input, String name, AttributionDocuments.Budget budget)
            throws IOException {
        // The loader's union filesystem opens ZIP entries through a byte channel that inflates the
        // whole entry. Use streaming ZIP reads and bound the work spent skipping unrelated entries.
        var nested = new ZipInputStream(new FilterInputStream(ByteStreams.limit(input, MAX_SEARCH_BYTES)) {
            @Override
            public int read(byte[] buffer, int offset, int length) throws IOException {
                int count = super.read(buffer, offset, length);
                if (count > 0 && !budget.reserveNested(count)) throw new IOException("Nested archive search limit");
                return count;
            }

            @Override
            public int read() throws IOException {
                int value = super.read();
                if (value >= 0 && !budget.reserveNested(1)) throw new IOException("Nested archive search limit");
                return value;
            }
        });
        try {
            byte[] buffer = new byte[8_192];
            long skipped = 0;
            for (int i = 0; i < MAX_SEARCH_ENTRIES; i++) {
                var entry = nested.getNextEntry();
                if (entry == null) break;
                if (!entry.isDirectory() && entry.getName().equals(name)) return nested;
                int count;
                while ((count = nested.read(buffer)) != -1) {
                    skipped += count;
                    if (skipped > MAX_SEARCH_BYTES || !budget.reserveNested(count)) {
                        throw new IOException("Nested archive search limit");
                    }
                }
            }
            throw new IOException("Unavailable nested entry");
        } catch (IOException | RuntimeException exception) {
            nested.close();
            throw exception;
        }
    }

    @Override
    public void close() throws IOException {
        if (zip != null) zip.close();
    }
}
