package com.universium.astrafabrica.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The guide is many short pages; only a client with GuideME would tell that one of them leads nowhere. */
class GuideTest {
    private static final Path GUIDE = Path.of("../common/src/main/resources/assets/astrafabrica/guides/astrafabrica/guide");
    private static final Pattern NAMED = Pattern.compile("\\]\\(([a-z0-9-]+\\.md)\\)|parent: ([a-z0-9-]+\\.md)");

    private static Set<String> pages(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            Set<String> names = new TreeSet<>();
            files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith(".md")).forEach(names::add);
            return names;
        }
    }

    @Test
    void everyLinkAndParentIsAPageAndBothLanguagesHaveThemAll() throws IOException {
        Set<String> pages = pages(GUIDE);
        assertEquals(pages, pages(GUIDE.resolve("_cs_cz")));
        List<String> nowhere = new ArrayList<>();
        for (String folder : List.of("", "_cs_cz")) {
            for (String page : pages) {
                Matcher named = NAMED.matcher(Files.readString(GUIDE.resolve(folder).resolve(page)));
                while (named.find()) {
                    String target = named.group(1) != null ? named.group(1) : named.group(2);
                    if (!pages.contains(target)) {
                        nowhere.add(folder + "/" + page + " -> " + target);
                    }
                }
            }
        }
        assertTrue(nowhere.isEmpty(), nowhere.toString());
    }
}
