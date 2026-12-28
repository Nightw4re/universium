package com.universium.additum;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MobDefTest {
    private static MobDef mob(String rest) {
        return new Gson().fromJson("{\"id\": \"m\", \"look\": {\"entity\": \"minecraft:pig\"}" + rest + "}",
                MobDef.class);
    }

    @Test
    void theExamplesAreValid() throws IOException {
        try (var files = Files.list(Path.of(System.getProperty("additum.examples"), "entities"))) {
            for (Path file : files.toList()) {
                MobDef def = new Gson().fromJson(Files.readString(file), MobDef.class);
                assertDoesNotThrow(def::validate, file.toString());
            }
        }
    }

    @Test
    void refusesWhatTheGameWouldSilentlyChange() {
        for (String bad : new String[] {
                ", \"attributes\": {\"max_health\": 5000}",
                ", \"attributes\": {\"mana\": 5}",
                ", \"ai\": {\"attack\": \"bite\"}",
                ", \"phases\": [{\"below\": 0.3}, {\"below\": 0.6}]",
                ", \"abilities\": [{\"type\": \"summon\"}]",
                ", \"trades\": [{\"sell\": {\"item\": \"minecraft:dirt\"}}]",
                ", \"drops\": [{\"item\": \"minecraft:dirt\", \"definition\": \"x\"}]",
                ", \"boss_bar\": \"black\""}) {
            assertThrows(IOException.class, mob(bad)::validate, bad);
        }
    }

    @Test
    void aLookNamesExactlyOneThing() {
        Gson gson = new Gson();
        assertDoesNotThrow(gson.fromJson("{\"id\": \"m\", \"look\": {\"companion\": \"kapybara\"}}",
                MobDef.class)::validate);
        for (String look : new String[] {"{}", "{\"entity\": \"minecraft:pig\", \"companion\": \"kapybara\"}",
                "{\"companion\": \"../x\"}"}) {
            assertThrows(IOException.class,
                    gson.fromJson("{\"id\": \"m\", \"look\": " + look + "}", MobDef.class)::validate, look);
        }
    }

    @Test
    void aPhaseReplacesTheWholeEquipmentOrKeepsIt() throws IOException {
        MobDef def = mob(", \"equipment\": {\"mainhand\": {\"item\": \"minecraft:bow\"}}, \"phases\": ["
                + "{\"below\": 0.6}, {\"below\": 0.3, \"equipment\": {}}]");
        def.validate();
        assertTrue(def.equips());
        assertEquals("minecraft:bow", def.equipmentIn(1).get("mainhand").item);
        assertTrue(def.equipmentIn(2).isEmpty());
        assertFalse(mob("").equips());
        for (String bad : new String[] {
                ", \"equipment\": {\"tail\": {\"item\": \"minecraft:bow\"}}",
                ", \"equipment\": {\"head\": {}}",
                ", \"equipment\": {\"head\": {\"item\": \"minecraft:stone\", \"count\": 100}}",
                ", \"phases\": [{\"below\": 0.5, \"equipment\": {\"mainhand\": null}}]"}) {
            assertThrows(IOException.class, mob(bad)::validate, bad);
        }
    }

    @Test
    void phasesOnlyAdvanceAndOneBlowMayCrossSeveral() throws IOException {
        MobDef def = mob(", \"attributes\": {\"armor\": 2, \"attack_damage\": 4}, \"phases\": ["
                + "{\"below\": 0.66, \"attributes\": {\"attack_damage\": 8}}, {\"below\": 0.33}]");
        def.validate();
        assertEquals(0, def.phaseAt(1, 0));
        assertEquals(1, def.phaseAt(0.66f, 0));
        assertEquals(2, def.phaseAt(0.1f, 0));
        assertEquals(2, def.phaseAt(1, 2), "healing does not bring an earlier phase back");
        assertEquals(8.0, def.attributesIn(2).get("attack_damage"));
        assertEquals(2.0, def.attributesIn(2).get("armor"));
        assertEquals(4.0, def.attributesIn(0).get("attack_damage"));
    }

    @Test
    void friendlyAndHostileHaveTheirOwnUsualMind() {
        assertEquals("none", mob("").aiIn(0).attack);
        MobDef hostile = mob(", \"hostile\": true");
        assertEquals("melee", hostile.aiIn(0).attack);
        assertTrue(hostile.aiIn(0).targets.contains("players"));
    }

    @Test
    void clientsAreToldOnlyNameAndLookOfACreature(@TempDir Path config) throws IOException {
        Files.createDirectories(config.resolve("entities"));
        Files.copy(Path.of(System.getProperty("additum.examples"), "entities", "storm_warden.json"),
                config.resolve("entities/storm_warden.json"));
        var offer = Mirror.offer(config);
        assertEquals(1, offer.files().size());
        String sent = new String(offer.files().values().iterator().next(), java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(java.util.Set.of("id", "name", "look"),
                com.google.gson.JsonParser.parseString(sent).getAsJsonObject().keySet());
        assertFalse(sent.contains("abilities"));
        assertDoesNotThrow(new Gson().fromJson(sent, MobDef.class)::validate);
    }
}
