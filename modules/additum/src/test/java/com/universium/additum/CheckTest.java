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
        assertEquals(Definitions.DEFAULTS.size(), loaded.companions.size());
        for (Companion pet : loaded.companions) {
            assertTrue(pet.recipes.isEmpty() && pet.loot.size() == 16, pet.id);
            assertEquals("alt", pet.place.keys, pet.id);
        }
        Files.delete(config.resolve("companions/baby_fox.json"));
        Definitions.writeDefaults(config);
        assertTrue(!Files.exists(config.resolve("companions/baby_fox.json")));
    }

    @Test
    void refusesAClickThatCouldBeAbused() throws IOException {
        Path config = work.resolve("clicks");
        Files.createDirectories(config.resolve("companions"));
        String pet = "{\"id\":\"a\",\"entity\":\"minecraft:fox\",\"type\":\"follow\",\"clicks\":{\"plain\":%s}}";
        String[] refused = {"{\"action\":\"command\"}",
                "{\"action\":\"give\",\"item\":\"minecraft:diamond\"}",
                "{\"action\":\"give\",\"item\":\"minecraft:diamond\",\"count\":1000,\"cooldown\":60}",
                "{\"action\":\"effect\",\"effect\":\"minecraft:darkness\",\"seconds\":100000}"};
        for (String click : refused) {
            Files.writeString(config.resolve("companions/a.json"), pet.formatted(click));
            assertThrows(IOException.class, () -> Definitions.load(config, work.resolve("no"), true), click);
        }
    }

    @Test
    void aServerCannotFillTheClientWithOwners() {
        PetState.forget();
        for (int i = 0; i < 2000; i++) {
            PetState.remember(new PetState(java.util.UUID.randomUUID(), java.util.List.of()), 0);
        }
        assertEquals(512, PetState.remembered());
        // Old reports are dropped, not only ignored.
        PetState.remember(new PetState(java.util.UUID.randomUUID(), java.util.List.of()), 10_000_000_000L);
        assertEquals(1, PetState.remembered());
        PetState.forget();
    }

    @Test
    void particlesStayWithinLimits() throws IOException {
        Path config = work.resolve("sparks");
        Files.createDirectories(config.resolve("companions"));
        String orb = "{\"id\":\"a\",\"block\":\"minecraft:stone\",\"type\":\"orbit\",\"particles\":[%s]}";
        Path file = config.resolve("companions/a.json");
        Files.writeString(file, orb.formatted("{\"type\":\"minecraft:dust\",\"color\":\"#ff0000\",\"rate\":8,"
                + "\"velocity\":[0,1,0]}"));
        assertEquals(1, Definitions.load(config, work.resolve("ok"), true).companions.get(0).particles.size());
        for (String refused : new String[] {"{\"type\":\"minecraft:elder_guardian\"}",
                "{\"type\":\"minecraft:flame\",\"rate\":100000}",
                "{\"type\":\"minecraft:flame\",\"velocity\":[0,1]}",
                "{\"type\":\"minecraft:flame\",\"color\":\"red\"}", "null",
                "{\"type\":\"minecraft:flame\"},".repeat(4) + "{\"type\":\"minecraft:flame\"}"}) {
            Files.writeString(file, orb.formatted(refused));
            assertThrows(IOException.class, () -> Definitions.load(config, work.resolve("no"), true), refused);
        }
        int second = 0;
        for (long tick = 1000; tick < 1020; tick++) second += Emitter.due(7, tick);
        assertEquals(7, second);
        double[] ahead = Emitter.turn(new float[] {0, 0, 1}, 90);
        assertEquals(1, ahead[0], 1e-6);
        assertEquals(0, ahead[2], 1e-6);
    }

    @Test
    void theCacheDropsWhatWasUnusedLongest() throws IOException {
        Path cache = work.resolve("lru");
        Files.createDirectories(cache);
        for (String name : new String[] {"old", "wanted", "recent"}) {
            Files.write(cache.resolve(name), new byte[10]);
        }
        long now = System.currentTimeMillis();
        cache.resolve("wanted").toFile().setLastModified(now - 300_000);
        cache.resolve("old").toFile().setLastModified(now - 200_000);
        Mirror.trim(cache, java.util.Set.of("wanted"), 20);
        assertTrue(Files.exists(cache.resolve("wanted")) && Files.exists(cache.resolve("recent")));
        assertTrue(!Files.exists(cache.resolve("old")));
    }

    @Test
    void downloadsKeepToTheLimits() throws IOException {
        Path config = work.resolve("limits");
        var settings = Throttle.Settings.load(config);
        assertTrue(Files.exists(config.resolve("download.json")));
        settings.chunk_kb = 16;
        settings.player_kb_per_second = 160;
        settings.total_kb_per_second = 240;
        var throttle = new Throttle(settings);
        var first = new Counter();
        var second = new Counter();
        assertTrue(throttle.offer("a", "x", new byte[1 << 20], first));
        assertTrue(!throttle.offer("a", "y", new byte[1], first));
        assertTrue(throttle.offer("b", "x", new byte[1 << 20], second));
        for (int i = 0; i < 20; i++) throttle.pump(50, 20);
        // One second: at most 240 kB for both, shared, and never more than 160 kB for one.
        assertTrue(first.bytes + second.bytes <= 256 * 1024 && first.bytes + second.bytes >= 200 * 1024);
        assertTrue(Math.abs(first.bytes - second.bytes) <= 32 * 1024);
        int before = first.bytes + second.bytes;
        for (int i = 0; i < 20; i++) throttle.pump(50, 80);
        assertTrue(first.bytes + second.bytes - before <= 80 * 1024);
        first.open = false;
        second.open = false;
        throttle.pump(50, 20);
        assertTrue(!throttle.pending("a") && !throttle.pending("b"));
        var small = new Counter();
        assertTrue(throttle.offer("c", "z", new byte[5], small));
        throttle.pump(50, 20);
        assertTrue(small.bytes == 5 && !throttle.pending("c"));
        Files.writeString(config.resolve("download.json"), "{\"player_kb_per_second\": 0}");
        assertThrows(IOException.class, () -> Throttle.Settings.load(config));
    }

    @Test
    void filesArriveOneByOneAndASlowPlayerHoldsUpNobody() throws IOException {
        Path config = work.resolve("source");
        Files.createDirectories(config.resolve("sets"));
        Files.createDirectories(config.resolve("blocks"));
        Definitions.writeDefaults(config);
        var offer = Mirror.offer(config);
        var download = new Mirror.Download(Mirror.parse(offer.manifest()), work.resolve("fetched"));
        var throttle = new Throttle(Throttle.Settings.load(config));
        var sink = new Counter() {
            boolean complete;

            @Override
            public void send(String hash, int offset, byte[] data) {
                super.send(hash, offset, data);
                try {
                    complete = download.receive(hash, offset, data);
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }
        };
        var slow = new Counter();
        slow.ready = false;
        throttle.offer("slow", "x", new byte[1000], slow);
        for (int files = 0; !sink.complete; files++) {
            assertTrue(files < 10);
            String next = download.missing().get(0);
            assertTrue(throttle.offer("fast", next, offer.files().get(next), sink));
            throttle.pump(50, 20);
            assertTrue(!throttle.pending("fast"));
        }
        download.assemble(work.resolve("assembled"));
        assertTrue(new Mirror.Download(download.entries, work.resolve("fetched")).missing().isEmpty());
        assertEquals(0, slow.bytes);
        slow.ready = true;
        throttle.pump(50, 20);
        assertEquals(1000, slow.bytes);
        var broken = new Counter() {
            @Override
            public void send(String hash, int offset, byte[] data) {
                throw new IllegalStateException();
            }
        };
        var other = new Counter();
        throttle.offer("broken", "x", new byte[10], broken);
        throttle.offer("other", "x", new byte[10], other);
        throttle.pump(50, 20);
        assertTrue(!throttle.pending("broken"));
        assertEquals(10, other.bytes);
        Files.writeString(config.resolve("download.json"), "{\"chunk_kb\": \"abc\"}");
        assertThrows(IOException.class, () -> Throttle.Settings.load(config));
    }

    private static class Counter implements Throttle.Sink {
        int bytes;
        boolean open = true;
        boolean ready = true;

        @Override
        public boolean ready() {
            return ready;
        }

        @Override
        public void send(String hash, int offset, byte[] data) {
            bytes += data.length;
        }

        @Override
        public boolean open() {
            return open;
        }
    }

    @Test
    void everyRightClickCanBeSetAndDefaultsStayAsBefore() throws IOException {
        Path config = work.resolve("actions");
        Files.createDirectories(config.resolve("companions"));
        Path file = config.resolve("companions/a.json");
        String pet = "{\"id\":\"a\",\"entity\":\"minecraft:fox\",\"type\":\"follow\"%s}";
        Files.writeString(file, pet.formatted(""));
        var plain = Definitions.load(config, work.resolve("one"), true).companions.get(0);
        assertEquals("stay", plain.onClick("plain").action);
        assertEquals("pose", plain.onClick("sneak").action);
        // Sprinting or holding alt changes nothing unless it was set.
        assertEquals("stay", plain.onClick("sprint+alt").action);
        assertEquals("toggle", plain.onUse("sneak"));
        Files.writeString(file, pet.formatted(",\"abilities\":[\"crafting\"],\"clicks\":{\"plain\":{\"action\":\"none\"},"
                + "\"alt+sneak\":{\"action\":\"crafting\",\"anyone\":true}},\"uses\":{\"sprint\":\"none\"}"));
        var set = Definitions.load(config, work.resolve("two"), true).companions.get(0);
        assertEquals("crafting", set.onClick("sneak+alt").action);
        assertEquals("pose", set.onClick("sneak").action);
        assertEquals("none", set.onUse("sprint"));
        assertEquals("crafting", set.onUse("sneak"));
        for (String refused : new String[] {",\"clicks\":{\"sneak\":{\"action\":\"stay\",\"anyone\":true}}",
                ",\"clicks\":{\"sneak\":{\"action\":\"op\"}}", ",\"clicks\":{\"tab\":{\"action\":\"stay\"}}",
                ",\"clicks\":{\"plain\":null}", ",\"uses\":{\"plain\":\"ender_chest\"}"}) {
            Files.writeString(file, pet.formatted(refused));
            assertThrows(IOException.class, () -> Definitions.load(config, work.resolve("no"), true), refused);
        }
        var place = new Place();
        place.keys = "alt+sprint";
        Place.validate(place, "a");
        assertTrue(place.wanted("sneak+sprint+alt") && !place.wanted("sprint") && !place.wanted("plain"));
    }

    @Test
    void looksOfTheGameCanBeSetDown() throws IOException {
        Path config = work.resolve("down");
        Files.createDirectories(config.resolve("companions"));
        Path file = config.resolve("companions/a.json");
        String thing = "{\"id\":\"a\",%s,\"type\":\"orbit\",\"light\":6,\"place\":{%s}}";
        for (String look : new String[] {"\"entity\":\"minecraft:fox\"", "\"block\":\"minecraft:stone\""}) {
            Files.writeString(file, thing.formatted(look, ""));
            var set = Definitions.load(config, work.resolve("set"), true).companions.get(0);
            assertEquals(6, set.place.light);
            Files.writeString(file, thing.formatted(look, "\"scale\":10"));
            assertThrows(IOException.class, () -> Definitions.load(config, work.resolve("no"), true));
        }
    }

    @Test
    void anOrbitingThingTurnsAroundEveryAxis() throws IOException {
        Path config = work.resolve("tumble");
        Files.createDirectories(config.resolve("companions"));
        Path file = config.resolve("companions/a.json");
        String orb = "{\"id\":\"a\",\"block\":\"minecraft:stone\",\"type\":\"orbit\",\"orbit\":{%s}}";
        Files.writeString(file, orb.formatted("\"spin\":10,\"spin_x\":20,\"spin_z\":-30"));
        var loaded = Definitions.load(config, work.resolve("ok"), true).companions.get(0);
        assertEquals(-30, loaded.orbit.spin_z);
        Files.writeString(file, orb.formatted("\"spin_x\":100000"));
        assertThrows(IOException.class, () -> Definitions.load(config, work.resolve("no"), true));
    }

    @Test
    void aFloatingPetDriftsAroundItsHeight() {
        var follow = new Companion.Follow();
        follow.hover = 1;
        follow.bob = 0.25f;
        assertEquals(1, follow.lift(0), 1e-6);
        assertEquals(1.25, follow.lift(1), 1e-6);
        assertEquals(0.75, follow.lift(3), 1e-6);
    }

    @Test
    void aCreatureMayHaveAModelOfItsOwn() throws IOException {
        Path config = work.resolve("config");
        Files.createDirectories(config.resolve("entities"));
        Files.createDirectories(config.resolve("models"));
        Files.write(config.resolve("models/a.glb"), dressed());
        Files.write(config.resolve("models/b.glb"), dressed());
        Files.writeString(config.resolve("entities/thing.json"), """
                {"id": "thing", "look": {"model": "a.glb", "scale": 2}, "phases": [
                  {"below": 0.5, "look": {"model": "b.glb", "yaw": 180}},
                  {"below": 0.2, "look": {"model": "a.glb"}}]}
                """);
        Definitions loaded = Definitions.load(config, work.resolve("out"), true);
        MobDef thing = loaded.mobs.get("thing");
        String first = thing.look.shown();
        assertTrue(first.startsWith("model:mob_"), first);
        assertEquals(first, thing.phases.get(1).look.shown(), "size alone does not bake another model");
        assertEquals(2, loaded.bodies.size());
        Definitions.Body body = loaded.bodies.get(first);
        assertTrue(Files.exists(work.resolve("out/resources/assets/additum/models/" + body.mesh() + ".glb")));
        assertTrue(body.width() >= 0.2f && body.height() >= 0.2f && body.clips() == null);

        // A player is sent both models and the looks, and bakes them under the same names.
        var offer = Mirror.offer(config);
        assertEquals(java.util.Set.of("entities/thing.json", "models/a.glb", "models/b.glb"), Mirror.files(config).keySet());
        Path view = Files.createDirectories(work.resolve("view/entities")).getParent();
        Files.createDirectories(view.resolve("models"));
        Files.write(view.resolve("models/a.glb"), dressed());
        Files.write(view.resolve("models/b.glb"), dressed());
        String told = offer.files().values().stream()
                .map(bytes -> new String(bytes, java.nio.charset.StandardCharsets.UTF_8))
                .filter(text -> text.contains("\"thing\"")).findFirst().orElseThrow();
        assertTrue(!told.contains("below"), told);
        Files.writeString(view.resolve("entities/thing.json"), told);
        assertEquals(loaded.bodies.keySet(), Definitions.load(view, work.resolve("seen"), false).bodies.keySet());
    }

    @Test
    void aModelOfACreatureIsChecked() {
        for (String bad : new String[] {"{\"model\": \"../a.glb\"}", "{\"model\": \"a.glb\", \"yaw\": 1e9}",
                "{\"entity\": \"minecraft:pig\", \"yaw\": 90}", "{\"model\": \"a.glb\", \"entity\": \"minecraft:pig\"}",
                "{\"model\": \"a.glb\", \"animations\": {\"walk_speed\": 0}}"}) {
            MobDef def = new com.google.gson.Gson().fromJson("{\"id\": \"m\", \"look\": " + bad + "}", MobDef.class);
            assertThrows(IOException.class, def::validate, bad);
        }
    }

    /** A body with a second skin and two optional parts, one triangle each, none with normals. */
    private static byte[] dressed() {
        String json = """
                {"asset":{"version":"2.0"},"scene":0,"scenes":[{"nodes":[0]}],
                "nodes":[{"name":"Body","mesh":0,"children":[1,2]},{"name":"Opt_Hat","mesh":1},
                  {"name":"Scarf","mesh":1,"extras":{"defaultVisible":false}}],
                "meshes":[{"primitives":[{"attributes":{"POSITION":0},"material":0,"extensions":
                    {"KHR_materials_variants":{"mappings":[{"material":1,"variants":[0]}]}}}]},
                  {"primitives":[{"attributes":{"POSITION":0},"material":2}]}],
                "materials":[{"pbrMetallicRoughness":{"roughnessFactor":0.1}},
                  {"pbrMetallicRoughness":{"roughnessFactor":0.2}},{"pbrMetallicRoughness":{"roughnessFactor":0.3}}],
                "extensions":{"KHR_materials_variants":{"variants":[{"name":"Winter"}]}},
                "accessors":[{"bufferView":0,"componentType":5126,"count":3,"type":"VEC3"}],
                "bufferViews":[{"buffer":0,"byteLength":36}],"buffers":[{"byteLength":36}]}
                """;
        var bin = java.nio.ByteBuffer.allocate(36).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        for (float value : new float[] {0, 0, 0, 1, 0, 0, 0, 1, 0}) bin.putFloat(value);
        return GlbSanitizer.write(Check.parse(json).getAsJsonObject(), bin.array());
    }

    /** The roughness of the material of every drawn part, in order. */
    private static java.util.List<Float> drawn(byte[] glb) {
        int length = java.nio.ByteBuffer.wrap(glb).order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt(12);
        var root = Check.parse(new String(glb, 20, length, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        var result = new java.util.ArrayList<Float>();
        for (var part : root.getAsJsonArray("meshes").get(0).getAsJsonObject().getAsJsonArray("primitives")) {
            assertTrue(part.getAsJsonObject().getAsJsonObject("attributes").has("NORMAL"));
            result.add(root.getAsJsonArray("materials").get(part.getAsJsonObject().get("material").getAsInt())
                    .getAsJsonObject().getAsJsonObject("pbrMetallicRoughness").get("roughnessFactor").getAsFloat());
        }
        assertEquals(result.size(), root.getAsJsonArray("materials").size(), "unused materials stay out");
        return result;
    }

    @Test
    void onePartOrSkinAtATimeFromOneModel() throws IOException {
        var none = java.util.List.<String>of();
        assertEquals(java.util.List.of(0.1f), drawn(GlbBaker.bake(dressed(), none, none, null).glb()));
        assertEquals(java.util.List.of(0.1f, 0.3f),
                drawn(GlbBaker.bake(dressed(), none, java.util.List.of("Scarf"), null).glb()));
        assertEquals(java.util.List.of(0.2f, 0.3f),
                drawn(GlbBaker.bake(dressed(), none, java.util.List.of("Opt_Hat"), "Winter").glb()));
        assertThrows(IOException.class, () -> GlbBaker.bake(dressed(), none, java.util.List.of("Body"), null));
        assertThrows(IOException.class, () -> GlbBaker.bake(dressed(), none, none, "Summer"));
        GlbSanitizer.measure(GlbSanitizer.clean(dressed(), java.util.List.of("Opt_Hat"), "Winter"));
    }

    @Test
    void sharedPartsCannotStallTheClient() {
        var nodes = new StringBuilder("{\"name\":\"Opt_0\",\"children\":[1,1]}");
        for (int i = 1; i < 30; i++) nodes.append(",{\"children\":[").append(i + 1).append(',').append(i + 1).append("]}");
        String json = "{\"asset\":{\"version\":\"2.0\"},\"scenes\":[{\"nodes\":[0]}],\"nodes\":[" + nodes + ",{}]}";
        byte[] glb = GlbSanitizer.write(Check.parse(json).getAsJsonObject(), new byte[4]);
        var none = java.util.List.<String>of();
        org.junit.jupiter.api.Assertions.assertTimeoutPreemptively(java.time.Duration.ofSeconds(5), () -> {
            assertThrows(IOException.class, () -> GlbSanitizer.clean(glb));
            assertThrows(IOException.class, () -> GlbBaker.bake(glb, none));
        });
    }

    /** Two limbs of one joint each, a string anchor at both tips, a body triangle and a trim triangle. */
    private static byte[] bowModel() {
        String json = """
                {"asset":{"version":"2.0"},"scenes":[{"nodes":[0,5,6]}],
                "nodes":[{"name":"Grip","children":[1,3]},{"name":"Limb_Left_01","children":[2]},
                  {"name":"StringAnchor_Left","translation":[-0.5,0.2,-0.1]},{"name":"Limb_Right_01","children":[4]},
                  {"name":"StringAnchor_Right","translation":[0.5,0.2,-0.1]},{"name":"Base","mesh":0},{"name":"Trim","mesh":0}],
                "meshes":[{"primitives":[{"attributes":{"POSITION":0}}]}],
                "accessors":[{"bufferView":0,"componentType":5126,"count":3,"type":"VEC3"}],
                "bufferViews":[{"buffer":0,"byteLength":36}],"buffers":[{"byteLength":36}]}
                """;
        var bin = java.nio.ByteBuffer.allocate(36).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        for (float value : new float[] {0, 0, 0, 1, 0, 0, 0, 1, 0}) bin.putFloat(value);
        return GlbSanitizer.write(Check.parse(json).getAsJsonObject(), bin.array());
    }

    /** The far end of the first piece of string in a scene: where the arrow is nocked. */
    private static float[] nock(byte[] glb, int scene) throws IOException {
        float[] string = Check.positions(glb, scene);
        // After the body triangle come the rods; a rod is 4 sides of 6 corners, the third of them at its end.
        float[] end = new float[3];
        for (int side = 0; side < 4; side++) {
            for (int axis = 0; axis < 3; axis++) end[axis] += string[9 + (side * 6 + 2) * 3 + axis] / 4;
        }
        return end;
    }

    @Test
    void aBowBendsDrawsItsStringAndKeepsTheTrimApart() throws Exception {
        GlbBaker.Bow bow = GlbBaker.bow(bowModel(), 40, "Trim", 0, java.util.List.of());
        assertEquals(GlbBaker.DRAW_STAGES + 1, bow.trim().length);
        assertEquals(18, bow.trim()[0].length);
        float[] rest = nock(bow.glb(), 0);
        float[] drawn = nock(bow.glb(), GlbBaker.DRAW_STAGES);
        assertEquals(0.2f, rest[1], 0.01f);
        // The arrow sits where the string is held.
        assertEquals(drawn[1], bow.nock()[GlbBaker.DRAW_STAGES][1], 0.01f);
        // The tips come towards the archer and the string, as long as before, further still.
        float tip = (float) (0.5 * Math.sin(Math.toRadians(40)) + 0.2 * Math.cos(Math.toRadians(40)));
        float across = (float) (0.5 * Math.cos(Math.toRadians(40)) - 0.2 * Math.sin(Math.toRadians(40)));
        assertEquals(tip + (float) Math.sqrt(0.25 - across * across), drawn[1], 0.01f);
        // Mirrored, the trim is there twice: as it was and turned over, its face looking the other way.
        float[] both = GlbBaker.bow(bowModel(), 40, "Trim", 0, java.util.List.of("+z")).trim()[0];
        assertEquals(36, both.length);
        assertEquals(1, both[5], 1e-4f);
        assertEquals(-1, both[23], 1e-4f);
        // The string is the middle: whatever is mirrored lies as far on one side of it as on the other.
        float string = GlbBaker.bow(bowModel(), 40, "Trim", 0, java.util.List.of()).nock()[0][2];
        float low = Float.MAX_VALUE;
        float high = -Float.MAX_VALUE;
        for (int i = 2; i < both.length; i += 6) {
            low = Math.min(low, both[i]);
            high = Math.max(high, both[i]);
        }
        assertEquals(string, (low + high) / 2, 1e-4f);
        // Body: the trim triangle grows away from its face, which looks towards +Z.
        assertEquals(0.02f, GlbBaker.bow(bowModel(), 40, "Trim", 0.02f, java.util.List.of()).trim()[0][2], 1e-4f);
        assertNull(GlbBaker.bow(bowModel(), 40, "Gem", 0, java.util.List.of()).trim());
        assertThrows(IOException.class, () -> GlbBaker.bow(dressed(), 40, "Trim", 0, java.util.List.of()));
    }

    /** The item definitions are read by the client only, so nothing else would notice a mistake in them. */
    @SuppressWarnings("unchecked")
    private static void gameReads(WeaponDef weapon) throws ReflectiveOperationException {
        net.minecraft.client.renderer.item.ItemModels.bootstrap();
        net.minecraft.client.renderer.special.SpecialModelRenderers.bootstrap();
        net.minecraft.client.renderer.item.properties.select.SelectItemModelProperties.bootstrap();
        net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperties.bootstrap();
        net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperties.bootstrap();
        net.minecraft.client.color.item.ItemTintSources.bootstrap();
        // NeoForge adds the mod's own renderer when the client starts, which a test does not do.
        var renderers = net.minecraft.client.renderer.special.SpecialModelRenderers.class.getDeclaredField("ID_MAPPER");
        renderers.setAccessible(true);
        ((net.minecraft.util.ExtraCodecs.LateBoundIdMapper<net.minecraft.resources.Identifier,
                com.mojang.serialization.MapCodec<? extends net.minecraft.client.renderer.special.SpecialModelRenderer.Unbaked<?>>>)
                renderers.get(null)).put(net.minecraft.resources.Identifier.fromNamespaceAndPath("additum", "glb"),
                BowRenderer.Unbaked.MAP_CODEC);
        for (boolean in3d : new boolean[] {true, false}) {
            var read = net.minecraft.client.renderer.item.ClientItem.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,
                    PackGenerator.bowItem(weapon, true, in3d));
            assertTrue(read.result().isPresent(), () -> read.error().orElseThrow().message());
        }
    }

    @Test
    void aBowIsAWeaponAndNotABlock() throws Exception {
        Path config = work.resolve("bows");
        Files.createDirectories(config.resolve("weapons"));
        Files.createDirectories(config.resolve("models"));
        Files.write(config.resolve("models/b.glb"), bowModel());
        Path file = config.resolve("weapons/b.json");
        Files.writeString(file, "{\"id\":\"b\",\"model\":\"b.glb\"}");
        var loaded = Definitions.load(config, work.resolve("bow_out"), true);
        assertEquals("bow", loaded.byName.get("b").kind());
        assertEquals(11, loaded.bows.get("b").trim().length);
        Path recipes = work.resolve("bow_out/data/data/additum/recipe");
        try (var found = Files.list(recipes)) {
            assertEquals(11, found.filter(p -> p.getFileName().toString().startsWith("b_trim_")).count());
        }
        assertTrue(Mirror.files(config).containsKey("weapons/b.json"));
        assertTrue(Mirror.files(config).containsKey("models/b.glb"));
        var shown = PackGenerator.bowItem((WeaponDef) loaded.byName.get("b").source(), true, true).toString();
        assertTrue(shown.contains("minecraft:use_duration") && shown.contains("additum:trim"));
        // Every texture the renderer names has to come with the mod, or the part is drawn black.
        for (String texture : new String[] {"trim_metal", "trim_glint"}) {
            assertTrue(Definitions.class.getResource("/assets/additum/textures/misc/" + texture + ".png") != null);
        }
        gameReads((WeaponDef) loaded.byName.get("b").source());
        Files.writeString(file, "{\"id\":\"b\",\"model\":\"b.glb\",\"place\":{}}");
        assertThrows(IOException.class, () -> Definitions.load(config, work.resolve("bow_no"), true));
    }

    @Test
    void theWaitBelongsToTheClickingPlayer() {
        var cooldowns = new Cooldowns();
        var first = java.util.UUID.randomUUID();
        var second = java.util.UUID.randomUUID();
        cooldowns.start(first, "phantom", 100, 60);
        // Whoever's phantom it is, the same player waits; another player does not.
        assertEquals(1200, cooldowns.left(first, "phantom", 100));
        assertEquals(0, cooldowns.left(second, "phantom", 100));
        assertEquals(0, cooldowns.left(first, "baby_rabbit", 100));
        assertEquals(0, cooldowns.left(first, "phantom", 1300));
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

    @Test
    void halfAModelIsMirroredIntoAWhole() throws Exception {
        byte[] glb = dressed();
        var none = java.util.List.<String>of();
        long whole = GlbSanitizer.measure(GlbSanitizer.clean(glb)).triangles();
        for (var sides : java.util.List.of(java.util.List.of("+z"), java.util.List.of("+x", "+z"))) {
            var cost = GlbSanitizer.measure(GlbSanitizer.clean(glb, java.util.List.of("Opt_Hat"), null, sides));
            var baked = GlbSanitizer.measure(GlbBaker.bake(glb, none, java.util.List.of("Opt_Hat"), null, sides).glb());
            assertTrue(cost.triangles() > 0 && baked.triangles() > 0);
        }
        // Every axis doubles what lies on the kept side.
        assertEquals(2 * whole,
                GlbSanitizer.measure(GlbSanitizer.clean(glb, none, null, java.util.List.of("+z"))).triangles());
        assertThrows(IOException.class, () -> GlbMirror.check(java.util.List.of("+z", "-z"), "a"));
        assertThrows(IOException.class, () -> GlbMirror.check(java.util.List.of("front"), "a"));
    }

    @Test
    void somethingMayBeOnlyItsGlow() throws Exception {
        var wisp = new Companion();
        wisp.id = "wisp";
        wisp.type = "orbit";
        assertThrows(IOException.class, wisp::validate);
        wisp.glow = new Companion.Glow();
        wisp.validate();
        wisp.place = new Place();
        assertThrows(IOException.class, wisp::validate);
    }
}
