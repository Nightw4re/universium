package com.universium.astrafabrica.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The game passes over a key it does not know in a loot table without a word, and the block drops as if unasked. */
class LootTablesTest {
    private static final Path TABLES = Path.of("../common/src/main/resources/data/astrafabrica/loot_table");
    /** What the keys were called before 26.3. */
    private static final Pattern OLD = Pattern.compile("\"(conditions|functions)\"\\s*:");

    @Test
    void noTableUsesAKeyTheGameNoLongerReads() throws IOException {
        try (Stream<Path> tables = Files.walk(TABLES)) {
            List<String> old = tables.filter(Files::isRegularFile)
                    .filter(table -> {
                        try {
                            return OLD.matcher(Files.readString(table)).find();
                        } catch (IOException e) {
                            throw new java.io.UncheckedIOException(e);
                        }
                    })
                    .map(table -> table.getFileName().toString())
                    .toList();
            assertEquals(List.of(), old);
        }
    }
}
