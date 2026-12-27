package com.universium.astrafabrica.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sun.nio.file.ExtendedOpenOption;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

class ReplaceTest {
    @Test
    @EnabledOnOs(OS.WINDOWS)
    void waitsForWhoeverHoldsTheOldFile(@TempDir Path folder) throws IOException, InterruptedException {
        Path file = Files.writeString(folder.resolve("file"), "old");
        Path next = Files.writeString(folder.resolve("next"), "new");
        FileChannel held = FileChannel.open(file, StandardOpenOption.READ, ExtendedOpenOption.NOSHARE_DELETE);
        Thread scanner = new Thread(() -> {
            try {
                Thread.sleep(60);
                held.close();
            } catch (IOException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
        });
        scanner.start();
        Replace.replace(next, file);
        scanner.join();
        assertEquals("new", Files.readString(file));
    }
}
