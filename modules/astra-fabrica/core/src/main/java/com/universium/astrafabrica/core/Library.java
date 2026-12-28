package com.universium.astrafabrica.core;

import java.io.IOException;
import java.io.InputStream;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.Arena;
import java.lang.invoke.MethodHandle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_BYTE;
import static java.lang.foreign.ValueLayout.JAVA_DOUBLE;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;

/** The rules in Rust, which the Horizon mod compiles too: the functions of the library in the jar. */
final class Library {
    private static final int VERSION = 1;
    private static final SymbolLookup SYMBOLS = SymbolLookup.libraryLookup(unpack(), Arena.global());

    static final MethodHandle TINT = find("af_tint", FunctionDescriptor.of(JAVA_INT, JAVA_LONG, JAVA_LONG));
    static final MethodHandle RAISED = find("af_raised",
            FunctionDescriptor.of(JAVA_LONG, JAVA_LONG, JAVA_LONG, JAVA_INT));
    static final MethodHandle FILLED = find("af_filled",
            FunctionDescriptor.of(JAVA_LONG, JAVA_LONG, JAVA_LONG, JAVA_LONG, JAVA_LONG, JAVA_LONG));
    static final MethodHandle SURFACE = find("af_surface", FunctionDescriptor.of(JAVA_LONG, JAVA_DOUBLE));
    static final MethodHandle PASSIVE = find("af_passive",
            FunctionDescriptor.of(JAVA_LONG, JAVA_LONG, JAVA_INT, JAVA_DOUBLE));
    static final MethodHandle FIREBALL = find("af_fireball", FunctionDescriptor.of(JAVA_LONG, JAVA_INT, JAVA_DOUBLE));
    static final MethodHandle BULLET = find("af_bullet", FunctionDescriptor.of(JAVA_LONG, JAVA_DOUBLE));
    static final MethodHandle ARROW = find("af_arrow", FunctionDescriptor.of(JAVA_LONG, JAVA_DOUBLE));
    static final MethodHandle CROSSING = find("af_crossing",
            FunctionDescriptor.of(JAVA_DOUBLE, ADDRESS, ADDRESS, JAVA_INT, JAVA_BYTE, JAVA_BYTE));

    static {
        try {
            int built = (int) find("af_version", FunctionDescriptor.of(JAVA_INT)).invokeExact();
            if (built != VERSION) {
                throw new IllegalStateException("The rules library is version " + built + ", not " + VERSION);
            }
        } catch (Throwable e) {
            throw failed(e);
        }
    }

    private Library() {
    }

    private static MethodHandle find(String name, FunctionDescriptor shape) {
        return Linker.nativeLinker().downcallHandle(SYMBOLS.find(name).orElseThrow(), shape);
    }

    /** None of the functions throws; this is for what the signature of a call says it may. */
    static RuntimeException failed(Throwable thrown) {
        if (thrown instanceof Error error) {
            throw error;
        }
        return thrown instanceof RuntimeException runtime ? runtime : new IllegalStateException(thrown);
    }

    /** Takes the library out of the jar, because the system can only load it from a file. */
    private static Path unpack() {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch");
        String platform = (os.startsWith("windows") ? "windows" : os.startsWith("mac") ? "macos" : "linux") + "-"
                + (arch.equals("amd64") ? "x86_64" : arch);
        String name = System.mapLibraryName("astrafabrica_native");
        try (InputStream in = Library.class.getResourceAsStream("/astrafabrica/native/" + platform + "/" + name)) {
            if (in == null) {
                throw new UnsupportedOperationException("This build of Astra Fabrica has no rules library for "
                        + platform);
            }
            // A folder of its own each time: an update never meets the old file.
            Path file = Files.createTempDirectory("astrafabrica").resolve(name);
            Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            // Windows keeps a loaded library open, so these may stay behind in the temporary folder there.
            file.getParent().toFile().deleteOnExit();
            file.toFile().deleteOnExit();
            return file;
        } catch (IOException e) {
            throw new IllegalStateException("Could not unpack the rules library", e);
        }
    }
}
