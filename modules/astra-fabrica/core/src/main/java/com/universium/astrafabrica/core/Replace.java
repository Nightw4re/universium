package com.universium.astrafabrica.core;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Puts a written file in the place of another in one step. */
public final class Replace {
    /** Waiting twice as long after each refusal, about half a second in all. */
    private static final int TRIES = 8;

    private Replace() {
    }

    /** Windows refuses while another program, such as a virus scanner, holds the old file; that passes. */
    public static void replace(Path next, Path file) throws IOException {
        for (int tried = 1, pause = 4; ; tried++, pause *= 2) {
            try {
                Files.move(next, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                return;
            } catch (AccessDeniedException e) {
                if (tried == TRIES) {
                    throw e;
                }
                try {
                    Thread.sleep(pause);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }
}
