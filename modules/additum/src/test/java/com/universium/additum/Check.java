package com.universium.additum;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.javagl.jgltf.model.io.GltfModelReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/** Headless check: the real config passes and syncs; hostile files are refused and write nothing outside. */
class Check {
    static int failures;
    static int passed;

    interface Run {
        void run() throws Exception;
    }

    static void ok(boolean condition, String what) {
        if (condition) {
            passed++;
        } else {
            failures++;
            System.out.println("FAIL " + what);
        }
    }

    /** Refused means an IOException: anything else would be an unplanned crash. */
    static void refused(String what, Run run) {
        try {
            run.run();
            ok(false, "accepted: " + what);
        } catch (IOException e) {
            passed++;
            System.out.println("refused " + what + ": " + e.getMessage());
        } catch (Throwable e) {
            ok(false, what + " crashed with " + e);
        }
    }

    static void run(Path config, Path work, Path pets) throws Exception {
        delete(work);
        Files.createDirectories(work);
        Definitions local = Definitions.load(config, work.resolve("local"), true);
        models(work.resolve("local"));
        sync(config, work, local);
        definitions(config, work);
        if (pets != null) pet(pets, work);
    }

    static void models(Path generated) throws IOException {
        try (var files = Files.list(generated.resolve("resources/assets/additum/models"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".glb")).sorted().toList()) {
                var model = new GltfModelReader().readWithoutReferences(new ByteArrayInputStream(Files.readAllBytes(file)));
                ok(!model.getSceneModels().isEmpty() && !model.getMeshModels().isEmpty()
                        && !model.getImageModels().isEmpty(), "model loads: " + file.getFileName());
            }
        }
    }

    static Mirror.Download transfer(Path config, Path cache) throws IOException {
        var offered = Mirror.files(config);
        var download = new Mirror.Download(Mirror.parse(Mirror.manifest(offered)), cache);
        for (String hash : download.missing()) {
            for (Path file : offered.values()) {
                byte[] bytes = Files.readAllBytes(file);
                if (!Mirror.hash(bytes).equals(hash)) continue;
                for (int at = 0; at < bytes.length; at += Mirror.CHUNK) {
                    download.receive(hash, at, Arrays.copyOfRange(bytes, at, Math.min(bytes.length, at + Mirror.CHUNK)));
                }
                break;
            }
        }
        return download;
    }

    static void sync(Path config, Path work, Definitions local) throws IOException {
        Path cache = work.resolve("cache");
        transfer(config, cache).assemble(work.resolve("view"));
        Definitions remote = Definitions.load(work.resolve("view"), work.resolve("remote"), false);
        ok(remote.byName.keySet().equals(local.byName.keySet()), "same definitions after transfer");
        ok(remote.revision == local.revision, "same revision after transfer");
        ok(!Files.exists(work.resolve("remote/data")), "no server recipes or tags are written");
        models(work.resolve("remote"));
        var entries = Mirror.parse(Mirror.manifest(Mirror.files(config)));
        ok(new Mirror.Download(entries, cache).missing().isEmpty(), "second connection needs nothing");
        String hash = entries.values().iterator().next().hash();
        byte[] damaged = Files.readAllBytes(cache.resolve(hash));
        damaged[0] ^= 1;
        Files.write(cache.resolve(hash), damaged);
        ok(new Mirror.Download(entries, cache).missing().equals(List.of(hash)), "tampered cache file is fetched again");
    }

    static void definitions(Path config, Path work) throws Exception {
        hostile(config, work, "language key with path", "sets/void.json", json -> json.getAsJsonObject("pieces")
                .getAsJsonObject("helmet").getAsJsonObject("name").addProperty("../../../../../escaped", "x"));
        hostile(config, work, "model with path", "blocks/mossy_rock.json",
                json -> json.addProperty("model", "../models/boulder.glb"));
        hostile(config, work, "model with drive", "blocks/mossy_rock.json", json -> json.addProperty("model", "C:x.glb"));
        hostile(config, work, "device name as id", "blocks/mossy_rock.json", json -> json.addProperty("id", "con"));
        hostile(config, work, "path as id", "blocks/mossy_rock.json", json -> json.addProperty("id", "../x"));
        hostile(config, work, "icon with path", "blocks/mossy_rock.json", json -> json.addProperty("icon", "../../x.png"));
        hostile(config, work, "null object", "companions/dog.json",
                json -> json.add("follow", com.google.gson.JsonNull.INSTANCE));
        hostile(config, work, "NaN as text", "companions/dog.json", json -> json.addProperty("scale", "NaN"));
        hostile(config, work, "huge number", "companions/dog.json", json -> json.addProperty("scale", 1e300));
        hostile(config, work, "short rotation", "sets/void.json", json -> json.getAsJsonObject("transform")
                .add("rotation", JsonParser.parseString("[1]")));
        hostile(config, work, "wrong type", "sets/void.json", json -> json.addProperty("pieces", 5));
        hostile(config, work, "unknown rarity", "blocks/mossy_rock.json", json -> json.addProperty("rarity", "godly"));
        hostile(config, work, "deep nesting", "blocks/mossy_rock.json", json -> json.add("x",
                JsonParser.parseString("[".repeat(40) + "]".repeat(40))));
        hostile(config, work, "giant icon", "icons/dog.png", null);
        hostile(config, work, "piece without parts", "sets/void.json", json -> json.getAsJsonObject("pieces")
                .getAsJsonObject("helmet").add("parts", new com.google.gson.JsonArray()));
        damaged(config, work, "corrupt icon", "icons/dog.png", bytes -> {
            bytes[bytes.length - 20] ^= 1;
            return bytes;
        });
        damaged(config, work, "truncated icon", "icons/dog.png", bytes -> Arrays.copyOf(bytes, bytes.length - 30));
        damaged(config, work, "overflowing node scales", "models/dog.glb", bytes -> withNodes(bytes,
                "[{\"children\":[1],\"scale\":[10000,10000,10000]},{\"children\":[2],\"scale\":[10000,10000,10000]},"
                        + "{\"mesh\":0}]"));
        damaged(config, work, "one mesh used 250 times", "models/dog.glb", bytes -> {
            StringBuilder nodes = new StringBuilder("[{\"children\":[1");
            for (int i = 2; i <= 250; i++) nodes.append(',').append(i);
            nodes.append("]}").append(",{\"mesh\":0}".repeat(250)).append(']');
            return withNodes(bytes, nodes.toString());
        });
        Path many = work.resolve("many");
        for (Path source : Mirror.files(config).values()) {
            Path target = many.resolve(config.relativize(source));
            Files.createDirectories(target.getParent());
            Files.copy(source, target);
        }
        String rock = Files.readString(many.resolve("blocks/mossy_rock.json"));
        for (int i = 0; i < 40; i++) {
            Files.writeString(many.resolve("blocks/r" + i + ".json"),
                    rock.replace("\"mossy_rock\"", "\"r" + i + "\""));
        }
        refused("all textures together", () -> Definitions.load(many, work.resolve("many_out"), false));
        damaged(config, work, "duplicate set id", "sets/void.json", bytes -> bytes, "sets/void2.json");
    }

    /** Copies the config, damages one file and expects the whole load to be refused. */
    static void hostile(Path config, Path work, String what, String file, Consumer<JsonObject> change) throws Exception {
        Path root = work.resolve("hostile");
        delete(root);
        Path copy = root.resolve("config");
        for (Path source : Mirror.files(config).values()) {
            Path target = copy.resolve(config.relativize(source));
            Files.createDirectories(target.getParent());
            Files.copy(source, target);
        }
        if (change == null) {
            byte[] png = Files.readAllBytes(copy.resolve(file));
            ByteBuffer.wrap(png).putInt(16, 30000).putInt(20, 30000);
            var crc = new java.util.zip.CRC32();
            crc.update(png, 12, 17);
            ByteBuffer.wrap(png).putInt(29, (int) crc.getValue());
            Files.write(copy.resolve(file), png);
        } else {
            JsonObject json = JsonParser.parseString(Files.readString(copy.resolve(file))).getAsJsonObject();
            change.accept(json);
            Files.writeString(copy.resolve(file), json.toString());
        }
        refused(what, () -> Definitions.load(copy, root.resolve("out"), false));
        try (var walk = Files.walk(root)) {
            ok(walk.allMatch(p -> p.equals(root) || p.startsWith(copy) || p.startsWith(root.resolve("out"))),
                    what + " wrote outside its folder");
        }
    }

    interface Damage {
        byte[] apply(byte[] bytes) throws IOException;
    }

    static void damaged(Path config, Path work, String what, String file, Damage damage, String... also)
            throws Exception {
        Path root = work.resolve("hostile");
        delete(root);
        Path copy = root.resolve("config");
        for (Path source : Mirror.files(config).values()) {
            Path target = copy.resolve(config.relativize(source));
            Files.createDirectories(target.getParent());
            Files.copy(source, target);
        }
        Files.write(copy.resolve(file), damage.apply(Files.readAllBytes(copy.resolve(file))));
        for (String extra : also) Files.copy(copy.resolve(file), copy.resolve(extra));
        refused(what, () -> Definitions.load(copy, root.resolve("out"), false));
    }

    /** The same model with another node tree. */
    static byte[] withNodes(byte[] glb, String nodes) throws IOException {
        ByteBuffer in = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN);
        int length = in.getInt(12);
        JsonObject json = parse(new String(glb, 20, length, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        json.add("nodes", parse(nodes));
        json.add("scenes", parse("[{\"nodes\":[0]}]"));
        return GlbSanitizer.write(json, Arrays.copyOfRange(glb, 28 + length, glb.length));
    }

    // ---- the animated pet

    static float[] positions(byte[] glb, int scene) throws IOException {
        ByteBuffer in = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN);
        int length = in.getInt(12);
        JsonObject json = parse(new String(glb, 20, length, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        var result = new java.util.ArrayList<Float>();
        for (var primitive : json.getAsJsonArray("meshes").get(scene).getAsJsonObject().getAsJsonArray("primitives")) {
            var accessor = json.getAsJsonArray("accessors").get(primitive.getAsJsonObject().getAsJsonObject("attributes")
                    .get("POSITION").getAsInt()).getAsJsonObject();
            var view = json.getAsJsonArray("bufferViews").get(accessor.get("bufferView").getAsInt()).getAsJsonObject();
            int start = 28 + length + view.get("byteOffset").getAsInt();
            for (int i = 0; i < accessor.get("count").getAsInt() * 3; i++) result.add(in.getFloat(start + i * 4));
        }
        float[] values = new float[result.size()];
        for (int i = 0; i < values.length; i++) values[i] = result.get(i);
        return values;
    }

    static float distance(float[] a, float[] b) {
        float max = 0;
        for (int i = 0; i < a.length; i++) max = Math.max(max, Math.abs(a[i] - b[i]));
        return max;
    }

    static void pet(Path config, Path work) throws Exception {
        Definitions defs = Definitions.load(config, work.resolve("pet"), true);
        models(work.resolve("pet"));
        var clips = defs.clips.get("kapybara");
        clips.forEach((name, frames) -> System.out.println("clip " + name + " frames=" + frames[1]));
        byte[] file = Files.readAllBytes(config.resolve("models/kapybara.glb"));
        var baked = GlbBaker.bake(file, List.copyOf(clips.keySet()));
        System.out.println("baked " + baked.glb().length + " bytes, size=" + Arrays.toString(baked.size())
                + " " + GlbSanitizer.measure(baked.glb()));
        float[] rest = positions(baked.glb(), 0);
        var walk = baked.clips().get("Walk");
        var sleep = baked.clips().get("Sleep");
        var lie = baked.clips().get("Lie Down");
        float step = 0;
        for (int i = 1; i < walk[1]; i++) {
            step = Math.max(step, distance(positions(baked.glb(), walk[0] + i - 1), positions(baked.glb(), walk[0] + i)));
        }
        float seam = distance(positions(baked.glb(), walk[0] + walk[1] - 1), positions(baked.glb(), walk[0]));
        ok(seam <= step * 1.2f, "Walk loops: seam " + seam + ", largest step " + step);
        ok(distance(rest, positions(baked.glb(), walk[0] + walk[1] / 3)) > 0.05f, "legs move while walking");
        ok(distance(rest, positions(baked.glb(), sleep[0] + sleep[1] - 1)) > 0.2f, "Sleep ends lying");
        float height = 0;
        for (int i = 1; i < rest.length; i += 3) height = Math.max(height, rest[i]);
        float low = Float.MAX_VALUE;
        for (int i = 1; i < rest.length; i += 3) low = Math.min(low, rest[i]);
        ok(Math.abs(low) < 0.001f && height > 0.8f && height < 2.5f, "feet on the ground, height " + height);
        System.out.println("lie->sleep jump=" + distance(positions(baked.glb(), lie[0] + lie[1] - 1),
                positions(baked.glb(), sleep[0])));
        ok(distance(positions(baked.glb(), lie[0] + lie[1] - 1), positions(baked.glb(), sleep[0])) < 0.5f,
                "Sleep continues where Lie Down ends");
        animator(defs, clips);
        var kapybara = defs.companions.stream().filter(c -> c.id.equals("kapybara")).findFirst().orElseThrow();
        ok(kapybara.bonus.size() == 1 && kapybara.bonus.get(0).strength == 0.3f, "night vision bonus is read");
        walkRate(kapybara.animations, clips);
        waiting(kapybara.animations, clips);
        voice(kapybara.animations, clips);
        orbits();
        hostile(config, work, "a look and a model at once", "sets/void.json",
                json -> json.addProperty("look", "minecraft:leather"));
        hostile(config, work, "invisible armor with parts", "sets/holy.json",
                json -> json.getAsJsonObject("pieces").getAsJsonObject("boots")
                        .add("parts", parse("[{\"node\":\"LeftBoot\",\"bone\":\"left_leg\"}]")));
        hostile(config, work, "light brighter than the sun", "companions/kapybara.json",
                json -> json.addProperty("light", 99));
        hostile(config, work, "glow colour that is no colour", "companions/kapybara.json",
                json -> json.add("glow", parse("{\"color\":\"red\"}")));
        hostile(config, work, "flashing glow", "companions/kapybara.json",
                json -> json.add("glow", parse("{\"pulse\":0.05}")));
        hostile(config, work, "gestures without an entity", "companions/kapybara.json",
                json -> json.add("gestures", parse("[{\"animation\":\"roar\"}]")));
        hostile(config, work, "model and entity at once", "companions/kapybara.json",
                json -> json.addProperty("entity", "minecraft:warden"));
        hostile(config, work, "no look at all", "companions/kapybara.json", json -> json.remove("model"));
        hostile(config, work, "animations on an entity", "companions/kapybara.json", json -> {
            json.remove("model");
            json.remove("place");
            json.addProperty("entity", "minecraft:warden");
        });
        hostile(config, work, "sound too loud", "companions/kapybara.json", json -> json.add("sounds",
                parse("{\"ambient\":{\"sound\":\"minecraft:entity.cat.ambient\",\"volume\":50}}")));
        hostile(config, work, "sound for an unknown event", "companions/kapybara.json", json -> json.add("sounds",
                parse("{\"Fly\":{\"sound\":\"minecraft:entity.cat.ambient\"}}")));
        hostile(config, work, "sound that is a path", "companions/kapybara.json", json -> json.add("sounds",
                parse("{\"ambient\":{\"sound\":\"../x.ogg\"}}")));
        ok(kapybara.abilities.equals(List.of("ender_chest")), "ability is read");
        hostile(config, work, "unknown ability", "companions/kapybara.json",
                json -> json.add("abilities", parse("[\"op\"]")));
        steps(defs.reach.get("kapybara"));
        hostilePet(file);
    }

    static void walkRate(Companion.Animations settings, java.util.Map<String, int[]> clips) {
        var pet = new PetAnimator(settings, clips);
        var walk = clips.get("Walk");
        pet.tick(true, 0.2f);
        int before = pet.scene();
        pet.tick(true, 0.2f);
        int moved = Math.floorMod(pet.scene() - before, walk[1]);
        ok(moved >= 3 && moved <= 5, "a walking player's pet plays about 4x, frames per tick " + moved);
    }

    /** Up a one block step and down again: the nose and the tail never sink into the higher ground. */
    static void steps(float half) {
        for (boolean up : new boolean[] {true, false}) {
            java.util.function.DoubleUnaryOperator floor = x -> (x >= 3) == up ? 1 : 0;
            Gait.Ground ground = (x, z, from) -> floor.applyAsDouble(x) <= from ? floor.applyAsDouble(x) : Double.NaN;
            var at = new Gait.Position(0, floor.applyAsDouble(0), 0);
            double sunk = 0;
            for (int tick = 0; tick < 60 && at.x() < 6; tick++) {
                var next = Gait.advance(at, 1, 0, 0.32, half, ground, 0);
                for (int part = 0; part <= 4; part++) {
                    double x = at.x() + (next.x() - at.x()) * part / 4;
                    double y = at.y() + (next.y() - at.y()) * part / 4;
                    for (double offset : new double[] {0, half * 0.9, -half * 0.9}) {
                        sunk = Math.max(sunk, floor.applyAsDouble(x + offset) - y);
                    }
                }
                at = next;
            }
            ok(at.x() >= 6 && Math.abs(at.y() - floor.applyAsDouble(6)) < 0.01, "arrives " + (up ? "up" : "down"));
            ok(sunk <= 0.11, "stays out of the step going " + (up ? "up" : "down") + ": " + sunk);
        }
    }

    static void orbits() {
        var paths = new java.util.ArrayList<Companion.Orbit>();
        float[][] settings = {{1.0f, 30, 0, 4}, {1.5f, -25, 60, 6}, {2.0f, 15, 120, 9}};
        for (float[] s : settings) {
            var orbit = new Companion.Orbit();
            orbit.shape = "circle";
            orbit.radius = s[0];
            orbit.tilt = s[1];
            orbit.turn = s[2];
            orbit.period = s[3];
            orbit.bob = 0;
            paths.add(orbit);
        }
        double nearest = 100;
        double lowest = 100;
        for (double t = 0; t < 360; t += 0.05) {
            for (int i = 0; i < 3; i++) {
                double[] a = paths.get(i).at(t);
                lowest = Math.min(lowest, a[1]);
                for (int j = i + 1; j < 3; j++) {
                    double[] b = paths.get(j).at(t);
                    nearest = Math.min(nearest, Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2)
                            + Math.pow(a[2] - b[2], 2)));
                }
            }
        }
        ok(nearest > 0.45 && lowest > 0.3, "three orbs keep apart: " + nearest + ", lowest " + lowest);
        var gestures = new Gestures();
        var sniff = new Companion.Gesture();
        sniff.animation = "sniff";
        sniff.every = 5;
        sniff.lasts = 2;
        int shown = 0;
        for (int tick = 0; tick < 20 * 23; tick++) {
            if (gestures.tick(List.of(sniff), false) != null) shown++;
        }
        ok(shown >= 150 && shown <= 170, "a gesture runs for its time, every so often: " + shown);
        ok(gestures.tick(List.of(sniff), true) == null, "no gesture while walking");
    }

    static void voice(Companion.Animations settings, java.util.Map<String, int[]> clips) {
        var sounds = new java.util.LinkedHashMap<String, Companion.Sound>();
        for (String key : List.of("walk", "Sleep", "Eat")) sounds.put(key, new Companion.Sound());
        sounds.get("Sleep").every = 4;
        var voice = new PetVoice();
        var pet = new PetAnimator(settings, clips);
        var heard = new java.util.HashMap<String, Integer>();
        for (int tick = 0; tick < 20 * 60; tick++) {
            pet.waitTick(2);
            for (String key : voice.tick(sounds, pet.clip(), 0, true)) heard.merge(key, 1, Integer::sum);
        }
        ok(heard.getOrDefault("Sleep", 0) >= 14 && heard.getOrDefault("Sleep", 0) <= 16 && !heard.containsKey("walk"),
                "snores every four seconds while asleep: " + heard);
        heard.clear();
        var walking = new PetVoice();
        for (int tick = 0; tick < 100; tick++) {
            for (String key : walking.tick(sounds, "Eat", 0.1f, false)) heard.merge(key, 1, Integer::sum);
        }
        ok(heard.get("Eat") == 1 && heard.get("walk") >= 9 && heard.get("walk") <= 11,
                "an animation sounds once, steps follow the distance: " + heard);
    }

    static void waiting(Companion.Animations settings, java.util.Map<String, int[]> clips) {
        var pet = new PetAnimator(settings, clips);
        pet.waitTick(-1);
        ok(pet.stage() == 0 && pet.down() == false, "told to stay it starts sitting at once");
        for (int tick = 0; tick < 100; tick++) pet.waitTick(-1);
        ok(pet.stage() == 0 && pet.down(), "sits");
        for (int tick = 0; tick < 20 * 15; tick++) pet.waitTick(-1);
        ok(pet.stage() == 1, "lies down later, stage " + pet.stage());
        for (int tick = 0; tick < 20 * 30; tick++) pet.waitTick(-1);
        ok(pet.stage() == 2, "sleeps in the end");
        for (int tick = 0; tick < 100; tick++) pet.waitTick(0);
        ok(pet.stage() == 0, "can be made to sit up again");
        var fresh = new PetAnimator(settings, clips);
        fresh.waitTick(2);
        ok(fresh.stage() == 2 && fresh.scene() == clips.get("Sleep")[0], "asked to sleep from standing it starts standing");
        int ticks = 0;
        for (int tick = 0; tick < 60; tick++) fresh.waitTick(2);
        while (fresh.down() && ticks++ < 100) fresh.tick(true, 0);
        ok(!fresh.down(), "gets up when called");
        var again = new PetAnimator(settings, clips);
        for (int tick = 0; tick < 20 * 45; tick++) again.waitTick(-1);
        for (int tick = 0; tick < 100; tick++) again.tick(true, 0.1f);
        for (int tick = 0; tick < 5; tick++) again.waitTick(-1);
        ok(again.stage() == 0, "a new order starts by sitting again, stage " + again.stage());
    }

    static void animator(Definitions defs, java.util.Map<String, int[]> clips) {
        var settings = defs.companions.stream().filter(c -> c.id.equals("kapybara")).findFirst().orElseThrow().animations;
        var pet = new PetAnimator(settings, clips);
        java.util.function.Function<Integer, String> name = scene -> clips.entrySet().stream()
                .filter(e -> scene >= e.getValue()[0] && scene < e.getValue()[0] + e.getValue()[1])
                .map(java.util.Map.Entry::getKey).findFirst().orElse("rest");
        StringBuilder story = new StringBuilder();
        String last = "";
        boolean downSeen = false;
        for (int tick = 0; tick < 20 * 60; tick++) {
            pet.tick(false, 0);
            String now = name.apply(pet.scene());
            if (!now.equals(last)) story.append(tick / 20).append("s ").append(last = now).append(", ");
            downSeen |= pet.down();
        }
        System.out.println("standing: " + story);
        ok(downSeen && name.apply(pet.scene()).equals("Sleep"), "falls asleep after a minute");
        int ticks = 0;
        while (pet.down() && ticks < 100) {
            pet.tick(true, 0);
            ticks++;
        }
        ok(!pet.down() && ticks > 5 && ticks < 40, "gets up in " + ticks + " ticks");
        var seen = new java.util.HashSet<Integer>();
        for (int tick = 0; tick < 40; tick++) {
            pet.tick(true, 0.25f);
            seen.add(pet.scene());
            ok(name.apply(pet.scene()).equals("Walk"), "walks");
        }
        ok(seen.size() >= 5, "walk frames advance");
    }

    static void badPet(String what, byte[] file, Consumer<JsonObject> change) {
        ByteBuffer in = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
        int length = in.getInt(12);
        JsonObject json = parse(new String(file, 20, length, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        change.accept(json);
        byte[] glb = GlbSanitizer.write(json, Arrays.copyOfRange(file, 28 + length, file.length));
        refused(what, () -> GlbBaker.bake(glb, List.of("Walk")));
    }

    static void hostilePet(byte[] file) {
        badPet("joint node missing", file, j -> first(j, "skins").add("joints", parse("[999]")));
        badPet("joint index beyond skin", file, j -> {
            first(j, "skins").add("joints", parse("[1]"));
            first(j, "skins").remove("inverseBindMatrices");
        });
        badPet("too many joints", file, j -> first(j, "skins").add("joints", parse("[" + "1,".repeat(200) + "1]")));
        badPet("missing weights", file, j -> first(j, "meshes").getAsJsonArray("primitives").get(0).getAsJsonObject()
                .getAsJsonObject("attributes").remove("WEIGHTS_0"));
        badPet("skin cycle", file, j -> j.getAsJsonArray("nodes").get(2).getAsJsonObject().add("children", parse("[1]")));
        badPet("cubic spline", file, j -> j.getAsJsonArray("animations").forEach(a -> a.getAsJsonObject()
                .getAsJsonArray("samplers").forEach(x -> x.getAsJsonObject().addProperty("interpolation", "CUBICSPLINE"))));
        badPet("animation of nothing", file, j -> j.getAsJsonArray("animations").forEach(a -> first(
                a.getAsJsonObject(), "channels").getAsJsonObject("target").addProperty("node", 500)));
        badPet("times not rising", file, j -> j.getAsJsonArray("animations").forEach(a -> a.getAsJsonObject()
                .getAsJsonArray("samplers").forEach(x -> x.getAsJsonObject().add("input",
                        x.getAsJsonObject().get("output")))));
        badPet("billion keys", file, j -> j.getAsJsonArray("accessors").forEach(a -> a.getAsJsonObject()
                .addProperty("count", 1_000_000_000)));
        refused("unknown animation name", () -> GlbBaker.bake(file, List.of("Fly")));
        refused("animated model without animations setting", () -> GlbSanitizer.clean(file));
    }

    // ---- models

    static final String TRIANGLE = """
            {"asset":{"version":"2.0"},"scene":0,"scenes":[{"nodes":[0]}],"nodes":[{"mesh":0,"name":"a"}],
             "meshes":[{"primitives":[{"attributes":{"POSITION":0},"indices":1}]}],
             "accessors":[{"bufferView":0,"componentType":5126,"count":3,"type":"VEC3"},
                          {"bufferView":1,"componentType":5125,"count":3,"type":"SCALAR"}],
             "bufferViews":[{"buffer":0,"byteOffset":0,"byteLength":36},{"buffer":0,"byteOffset":36,"byteLength":12}],
             "buffers":[{"byteLength":48}]}""";

    static byte[] binary(float first, int lastIndex) {
        ByteBuffer out = ByteBuffer.allocate(48).order(ByteOrder.LITTLE_ENDIAN);
        for (float value : new float[] {first, 0, 0, 1, 0, 0, 0, 1, 0}) out.putFloat(value);
        out.putInt(0).putInt(1).putInt(lastIndex);
        return out.array();
    }

    static void bad(String what, Consumer<JsonObject> change) {
        JsonObject json = JsonParser.parseString(TRIANGLE).getAsJsonObject();
        change.accept(json);
        refused(what, () -> GlbSanitizer.clean(GlbSanitizer.write(json, binary(0, 2))));
    }

    static JsonObject first(JsonObject json, String array) {
        return json.getAsJsonArray(array).get(0).getAsJsonObject();
    }

    static com.google.gson.JsonElement parse(String text) {
        return JsonParser.parseString(text);
    }

    static void glb() throws IOException {
        JsonObject good = parse(TRIANGLE).getAsJsonObject();
        good.add("extensionsUsed", parse("[\"KHR_x\"]"));
        first(good, "nodes").add("extras", parse("{\"secret\":1}"));
        String cleaned = new String(GlbSanitizer.clean(GlbSanitizer.write(good, binary(0, 2))),
                java.nio.charset.StandardCharsets.ISO_8859_1);
        ok(!cleaned.contains("secret") && !cleaned.contains("KHR_x"), "unknown fields are dropped");

        bad("external buffer", j -> first(j, "buffers").addProperty("uri", "file:///C:/Windows/win.ini"));
        bad("network image", j -> j.add("images", parse("[{\"uri\":\"//attacker/share/a.png\"}]")));
        bad("second buffer", j -> first(j, "bufferViews").addProperty("buffer", 1));
        bad("required extension", j -> j.add("extensionsRequired", parse("[\"KHR_draco_mesh_compression\"]")));
        bad("skin", j -> j.add("skins", parse("[{}]")));
        bad("self cycle", j -> first(j, "nodes").add("children", parse("[0]")));
        bad("two node cycle", j -> j.add("nodes", parse("[{\"mesh\":0},{\"children\":[2]},{\"children\":[1]}]")));
        bad("shared child", j -> j.add("nodes", parse("[{\"children\":[1,1]},{}]")));
        bad("very deep tree", j -> {
            var nodes = new com.google.gson.JsonArray();
            for (int i = 0; i < 100; i++) nodes.add(parse(i < 99 ? "{\"children\":[" + (i + 1) + "]}" : "{}"));
            j.add("nodes", nodes);
        });
        bad("accessor count", j -> first(j, "accessors").addProperty("count", Integer.MAX_VALUE));
        bad("accessor past view", j -> first(j, "accessors").addProperty("count", 4));
        bad("accessor offset", j -> first(j, "accessors").addProperty("byteOffset", Integer.MAX_VALUE));
        bad("view past file", j -> first(j, "bufferViews").addProperty("byteLength", 4000));
        bad("sparse accessor", j -> first(j, "accessors").add("sparse", parse("{}")));
        bad("lines", j -> first(j, "meshes").getAsJsonArray("primitives").get(0).getAsJsonObject().addProperty("mode", 1));
        bad("dangling mesh", j -> first(j, "nodes").addProperty("mesh", 7));
        bad("dangling root", j -> first(j, "scenes").add("nodes", parse("[9]")));
        bad("wrong type", j -> j.addProperty("nodes", 4));
        refused("index outside vertices", () -> GlbSanitizer.clean(GlbSanitizer.write(parse(TRIANGLE).getAsJsonObject(), binary(0, 3))));
        refused("NaN vertex", () -> GlbSanitizer.clean(GlbSanitizer.write(parse(TRIANGLE).getAsJsonObject(), binary(Float.NaN, 2))));
        byte[] truncated = GlbSanitizer.write(parse(TRIANGLE).getAsJsonObject(), binary(0, 2));
        refused("truncated file", () -> GlbSanitizer.clean(Arrays.copyOf(truncated, truncated.length - 20)));
        byte[] lying = truncated.clone();
        ByteBuffer.wrap(lying).order(ByteOrder.LITTLE_ENDIAN).putInt(12, Integer.MAX_VALUE);
        refused("lying chunk length", () -> GlbSanitizer.clean(lying));
    }

    static void manifests(Path work) throws IOException {
        Path big = work.resolve("big");
        for (String folder : List.of("sets", "companions", "blocks", "models")) Files.createDirectories(big.resolve(folder));
        Files.writeString(big.resolve("blocks/a.json"), "{\"id\":\"a\",\"model\":\"a b.glb\"}");
        Files.write(big.resolve("models/a b.glb"), new byte[1]);
        refused("invalid offer", () -> Mirror.offer(big));
        refused("invalid offer again", () -> Mirror.offer(big));
        String hash = "0".repeat(64);
        List<String> paths = new ArrayList<>(List.of("../x.json", "sets/../../x.json", "models/nul.glb", "icons/a.exe",
                "mods/a.jar", "/sets/a.json", "sets\\a.json", "models/a.glb:stream"));
        for (String path : paths) {
            JsonObject manifest = new JsonObject();
            manifest.add(path, parse("{\"size\":1,\"hash\":\"" + hash + "\"}"));
            refused("manifest path " + path, () -> Mirror.parse(manifest.toString()));
        }
        refused("oversized file", () -> Mirror.parse("{\"models/a.glb\":{\"size\":100000000,\"hash\":\"" + hash + "\"}}"));
        refused("hash with path", () -> Mirror.parse("{\"models/a.glb\":{\"size\":1,\"hash\":\"../../x\"}}"));
        var entries = Mirror.parse("{\"models/a.glb\":{\"size\":3,\"hash\":\"" + hash + "\"}}");
        refused("wrong content", () -> new Mirror.Download(entries, work.resolve("c1")).receive(hash, 0, new byte[3]));
        refused("too much data", () -> new Mirror.Download(entries, work.resolve("c2")).receive(hash, 0, new byte[4]));
        refused("wrong offset", () -> new Mirror.Download(entries, work.resolve("c3")).receive(hash, 1, new byte[1]));
        refused("unasked file", () -> new Mirror.Download(entries, work.resolve("c4")).receive("1".repeat(64), 0, new byte[1]));
    }

    static void delete(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (var walk = Files.walk(root)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }
}
