package com.universium.astrafabrica.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Only a client would tell that a model names a texture that is not there, and only in its log. */
class TexturesTest {
    private static final Path ASSETS = Path.of("../common/src/main/resources/assets/astrafabrica");

    @Test
    void everyTextureAModelNamesIsThere() throws IOException {
        Pattern named = Pattern.compile("\"astrafabrica:((?:block|item)/[a-z0-9_/]+)\"");
        List<String> missing = new ArrayList<>();
        try (Stream<Path> models = Files.walk(ASSETS.resolve("models"))) {
            for (Path model : models.filter(Files::isRegularFile).toList()) {
                String text = Files.readString(model);
                if (!text.contains("\"textures\"")) {
                    continue;
                }
                Matcher found = named.matcher(text.substring(text.indexOf("\"textures\"")));
                while (found.find()) {
                    if (Files.notExists(ASSETS.resolve("textures/" + found.group(1) + ".png"))) {
                        missing.add(model.getFileName() + ": " + found.group(1));
                    }
                }
            }
        }
        assertEquals(List.of(), missing);
    }

    /** Shaders take a texture that ends so for the normals or the shine of another, and it is gone from the game. */
    @Test
    void noTextureIsNamedAsAMapOfShaders() throws IOException {
        try (Stream<Path> textures = Files.walk(ASSETS.resolve("textures"))) {
            assertEquals(List.of(), textures.map(texture -> texture.getFileName().toString())
                    .filter(name -> name.endsWith("_n.png") || name.endsWith("_s.png")).toList());
        }
    }
}
