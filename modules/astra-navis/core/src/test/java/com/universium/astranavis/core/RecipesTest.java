package com.universium.astranavis.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The recipes of the machines against what assignment 0.2 says of each, kept as a table of its own. */
class RecipesTest {
    private static final Path RECIPES = Path.of("../common/src/main/resources/data/astranavis/recipe");
    private static final Pattern AMOUNT = Pattern.compile(
            "\\{\\s*\"(?:item|fluid)\":\\s*\"([^\"]+)\",\\s*\"(?:count|amount)\":\\s*(\\d+)");

    @Test
    void everyRecipeIsAsTheAssignmentSays() throws IOException {
        for (String line : Files.readAllLines(Path.of("src/test/resources/assignment-recipes.txt"))) {
            if (line.startsWith("#")) {
                continue;
            }
            String[] row = line.split("\\|", -1);
            // A recipe asks the shared tag of a fluid; the table names the fluid of ours that is in it.
            String text = Files.readString(RECIPES.resolve(row[0] + ".json"))
                    .replaceAll("(\"fluid\":\\s*)\"#c:(lift_fluid|phase_coolant|void_condensate)\"", "$1\"astranavis:$2\"")
                    .replaceAll("(\"fluid\":\\s*)\"#c:", "$1\"astrafabrica:");
            int made = text.contains("\"fluid_result\"") ? text.indexOf("\"fluid_result\"") : text.indexOf("\"results\"");
            List<String> takes = new ArrayList<>();
            Matcher found = AMOUNT.matcher(text.substring(0, made));
            while (found.find()) {
                takes.add(found.group(1) + "*" + found.group(2));
            }
            Collections.sort(takes);
            String card = first(text, "\"card\":\\s*\"([^\"]+)\"");
            assertEquals(line, String.join("|", row[0], first(text, "\"type\":\\s*\"astrafabrica:([a-z]+)\""),
                    first(text.substring(made), "\"(?:count|amount)\":\\s*(\\d+)"), card,
                    first(text, "\"power\":\\s*(\\d+)"), first(text, "\"time\":\\s*(\\d+)"), String.join(" ", takes)));
        }
    }

    private static String first(String text, String pattern) {
        Matcher found = Pattern.compile(pattern).matcher(text);
        return found.find() ? found.group(1) : "";
    }
}
