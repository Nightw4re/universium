package com.universium.webcraft.loader.neoforge.common;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;

/** Saving a file so that a crash leaves either the old or the new content. */
public final class IOUtilities {
    private static final String TEMP = ".webcraft-tmp";

    private IOUtilities() {}

    public static void writeNbtCompressed(CompoundTag tag, Path path) throws IOException {
        var temporary = Files.createTempFile(path.getParent(), path.getFileName().toString(), TEMP);
        try {
            NbtIo.writeCompressed(tag, temporary);
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public static void tryCleanupTempFiles(Path directory, String name) {
        try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, name + "*" + TEMP)) {
            for (Path file : files) Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // A leftover temporary file does no harm.
        }
    }
}
