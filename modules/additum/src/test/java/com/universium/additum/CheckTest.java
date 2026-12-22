package com.universium.additum;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckTest {
    @TempDir
    Path work;

    @BeforeEach
    void reset() {
        Check.passed = 0;
        Check.failures = 0;
    }

    private static void allPassed() {
        assertEquals(0, Check.failures, "see the FAIL lines in the test output");
        assertTrue(Check.passed > 0);
    }

    @Test
    void refusesHostileModels() throws Exception {
        Check.glb();
        allPassed();
    }

    @Test
    void refusesHostileManifests() throws Exception {
        Check.manifests(work);
        allPassed();
    }

    @Test
    void orbitsKeepApartAndGesturesTakeTurns() {
        Check.orbits();
        allPassed();
    }

    @Test
    void petsDoNotSinkIntoSteps() {
        Check.steps(0.3f);
        allPassed();
    }

    @Test
    void acceptsArmorWithoutAModel() throws IOException {
        Path config = work.resolve("config");
        for (String folder : new String[] {"sets", "companions", "blocks", "icons"}) {
            Files.createDirectories(config.resolve(folder));
        }
        Path examples = Path.of(System.getProperty("user.dir")).resolve("examples/config");
        if (!Files.isDirectory(examples)) examples = Path.of("../../examples/config");
        for (String name : new String[] {"sets/holy.json", "sets/hide.json"}) {
            Files.copy(examples.resolve(name), config.resolve(name));
        }
        for (String slot : new String[] {"helmet", "chestplate", "leggings", "boots"}) {
            String icon = "icons/holy_" + slot + ".png";
            Files.copy(examples.resolve(icon), config.resolve(icon));
        }
        Definitions loaded = Definitions.load(config, work.resolve("out"), true);
        assertEquals(8, loaded.byName.size());
    }

    @Test
    void acceptsAPetThatLooksLikeAGameEntity() throws IOException {
        Path config = work.resolve("config");
        Files.createDirectories(config.resolve("companions"));
        Path fox = Path.of("../../examples/config/companions/baby_fox.json");
        if (!Files.exists(fox)) fox = Path.of("examples/config/companions/baby_fox.json");
        Path copy = config.resolve("companions/baby_fox.json");
        Files.copy(fox, copy);
        assertTrue(Definitions.load(config, work.resolve("out"), true).byName.containsKey("baby_fox"));
        Files.writeString(copy, Files.readString(copy).replace("\"entity\"", "\"block\""));
        assertThrows(IOException.class, () -> Definitions.load(config, work.resolve("refused"), true));
    }

    /** Needs a complete config with models: -PadditumConfig=... and optionally -PadditumPetConfig=... */
    @Test
    void realConfig() throws Exception {
        String config = System.getProperty("additumConfig");
        assumeTrue(config != null, "no config with models given");
        String pets = System.getProperty("additumPetConfig");
        Check.run(Path.of(config), work.resolve("real"), pets == null ? null : Path.of(pets));
        allPassed();
    }
}
