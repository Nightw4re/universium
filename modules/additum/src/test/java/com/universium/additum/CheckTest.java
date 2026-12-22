package com.universium.additum;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
        Path copy = config.resolve("companions/baby_fox.json");
        try (var fox = Definitions.class.getResourceAsStream("/defaults/companions/baby_fox.json")) {
            Files.copy(fox, copy);
        }
        assertTrue(Definitions.load(config, work.resolve("out"), true).byName.containsKey("baby_fox"));
        Files.writeString(copy, Files.readString(copy).replace("\"entity\"", "\"block\""));
        assertThrows(IOException.class, () -> Definitions.load(config, work.resolve("refused"), true));
    }

    @Test
    void anEntityPetSitsThenSleepsAndGetsUp() {
        var settings = new Companion.Animations();
        for (String pose : new String[] {"sit", "sleep"}) {
            var stage = new Companion.Rest();
            stage.animation = pose;
            stage.after = settings.rest.size() * 30;
            settings.rest.add(stage);
        }
        var pet = new PetAnimator(settings, PetAnimator.POSES);
        pet.waitTick(-1);
        assertEquals("sit", pet.clip());
        for (int tick = 0; tick < 20 * 31; tick++) pet.waitTick(-1);
        assertEquals("sleep", pet.clip());
        pet.tick(true, 0.1f);
        assertNull(pet.clip());
    }

    @Test
    void writesTheDefaultOnceAndRespectsItsRemoval() throws IOException {
        Path config = work.resolve("fresh");
        Definitions.writeDefaults(config);
        var loaded = Definitions.load(config, work.resolve("out"), true);
        var fox = loaded.companions.get(0);
        assertTrue(fox.recipes.isEmpty() && fox.loot.size() == 16);
        Files.delete(config.resolve("companions/baby_fox.json"));
        Definitions.writeDefaults(config);
        assertTrue(Definitions.load(config, work.resolve("again"), true).byName.isEmpty());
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
