package com.universium.additum;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.ModList;
import java.util.stream.Stream;

/** Turns the set definitions into an ordinary resource pack and datapack on every start. */
final class PackGenerator {
    static final String MOD = AdditumMod.ID;
    /** Pack formats of Minecraft 26.3. */
    private static final int RESOURCE_FORMAT = 97;
    private static final int DATA_FORMAT = 121;
    /** Largest placed or worn model, in blocks. */
    private static final float MAX_SIZE = 256;
    /** Limits for everything together: a server may send many definitions that each pass on their own. */
    private static final long MAX_TRIANGLES = 1_000_000;
    private static final long MAX_PIXELS = 128L << 20;

    private static final class Budget {
        long triangles;
        long pixels;

        void add(long moreTriangles, long morePixels) throws IOException {
            triangles += moreTriangles;
            pixels += morePixels;
            Guard.require(triangles <= MAX_TRIANGLES, "all models together have too many triangles");
            Guard.require(pixels <= MAX_PIXELS, "all textures and icons together are too large");
        }
    }

    static void generate(Path config, Definitions definitions, List<BlockDef> blocks, boolean withData)
            throws IOException {
        Path generated = definitions.generated;
        delete(generated);
        Path resources = generated.resolve("resources");
        Path data = withData ? generated.resolve("data") : null;
        meta(resources, resources, RESOURCE_FORMAT);
        if (data != null) meta(data, data, DATA_FORMAT);

        Map<String, JsonObject> languages = new LinkedHashMap<>();
        Path assets = resources.resolve("assets/" + MOD);
        Budget budget = new Budget();

        for (ArmorSet set : definitions.sets) {
            byte[] glb = set.model == null ? null : model(config, set.model, List.of(), null, set.mirror);
            if (glb != null) model(assets, budget, "set_" + set.id, GlbSplitter.split(glb, set));

            for (var entry : set.pieces.entrySet()) {
                String slot = entry.getKey();
                ArmorSet.Piece piece = entry.getValue();
                String item = set.id + "_" + slot;
                item(config, assets, data, budget, languages, item, slot, piece);
                if (set.look != null) look(assets, data, set.look, item, slot, piece);
            }
        }
        for (Companion companion : definitions.companions) {
            if (companion.model == null) {
                // Drawn from the game's own registries; an entity's size is only known once it exists.
                if (companion.block != null) reach(definitions, companion, new float[] {1, 1, 1});
                if (companion.hasItem()) {
                    item(config, assets, data, budget, languages, companion.id, "companion", companion);
                }
                // Set down it needs a name; the game draws it.
                if (companion.place != null) blockName(languages, companion.id, companion);
                continue;
            }
            float[] size = new float[3];
            Map<String, int[]> clips = new LinkedHashMap<>();
            byte[] glb = bake(config, assets, budget, "companion_" + companion.id, companion.id, companion,
                    companion.scale, size, clips);
            reach(definitions, companion, size);
            if (companion.animations != null) definitions.clips.put(companion.id, clips);
            definitions.bodies.put("companion:" + companion.id, Definitions.Body.of("companion_" + companion.id,
                    companion.yaw, companion.scale, companion.animations, definitions.clips.get(companion.id), size));
            if (companion.hasItem()) {
                item(config, assets, data, budget, languages, companion.id, "companion", companion);
            }
            if (companion.place != null) placed(definitions, assets, budget, languages, companion.id, companion, glb);
        }
        for (BlockDef block : blocks) {
            item(config, assets, data, budget, languages, block.id, "block", block);
            placed(definitions, assets, budget, languages, block.id, block, model(config, block.model, List.of(), null, block.mirror));
        }
        for (Definitions.Def def : definitions.byName.values()) {
            if (def.source() instanceof WeaponDef weapon) {
                weapon(config, definitions, assets, data, budget, languages, weapon);
            }
        }
        for (MobDef mob : definitions.mobs.values()) {
            for (MobDef.Look look : mob.looks()) {
                if (look.model == null || definitions.bodies.containsKey(look.shown())) continue;
                float[] size = new float[3];
                Map<String, int[]> clips = new LinkedHashMap<>();
                bake(config, assets, budget, look.mesh(), mob.id, look.body(), look.scale, size, clips);
                definitions.bodies.put(look.shown(), Definitions.Body.of(look.mesh(), look.yaw, 1, look.animations,
                        look.animations == null ? null : clips, size));
            }
            mob.name.forEach((language, text) -> languages
                    .computeIfAbsent(language, key -> new JsonObject())
                    .addProperty("entity." + MOD + "." + mob.id, text));
        }
        for (var entry : languages.entrySet()) {
            write(assets, assets.resolve("lang/" + entry.getKey() + ".json"), entry.getValue().toString());
        }
    }

    /** The original file never reaches the model loader, only what the sanitizer rebuilt from it. */
    private static byte[] model(Path config, String name, List<String> wear, String variant, List<String> mirror)
            throws IOException {
        Path file = config.resolve("models").resolve(name);
        Guard.require(Files.size(file) <= GlbSanitizer.MAX_FILE, "model is larger than 16 MB: " + name);
        try {
            return GlbSanitizer.clean(Files.readAllBytes(file), wear, variant, mirror);
        } catch (IOException e) {
            throw new IOException(name + ": " + e.getMessage(), e);
        }
    }

    /**
     * Puts a model that stands or walks about into the pack as {@code mesh} and fills in its size and clips. Returns
     * its shape at rest, for one that is set down.
     */
    private static byte[] bake(Path config, Path assets, Budget budget, String mesh, String id, Companion companion,
            float scale, float[] size, Map<String, int[]> clips) throws IOException {
        if (companion.animations == null) {
            byte[] glb = model(config, companion.model, companion.wear, companion.variant, companion.mirror);
            byte[] anchored = GlbSplitter.anchor(glb, companion.type.equals("follow"), size);
            bounded(id, size, scale);
            model(assets, budget, mesh, anchored);
            return glb;
        }
        GlbBaker.Result baked = baked(config, companion, companion.animations.names());
        System.arraycopy(baked.size(), 0, size, 0, size.length);
        bounded(id, size, scale);
        model(assets, budget, mesh, baked.glb());
        clips.putAll(baked.clips());
        // Set down, it stands still.
        return baked(config, companion, List.of()).glb();
    }

    private static void reach(Definitions definitions, Companion companion, float[] size) {
        definitions.reach.put(companion.id, Math.min(1.0f, Math.max(size[0], size[2]) * companion.scale / 2));
        definitions.height.put(companion.id, size[1] * companion.scale);
    }

    private static GlbBaker.Result baked(Path config, Companion companion, List<String> clips) throws IOException {
        String name = companion.model;
        Path file = config.resolve("models").resolve(name);
        Guard.require(Files.size(file) <= GlbSanitizer.MAX_FILE, "model is larger than 16 MB: " + name);
        try {
            return GlbBaker.bake(Files.readAllBytes(file), clips, companion.wear, companion.variant,
                    companion.mirror);
        } catch (IOException e) {
            throw new IOException(name + ": " + e.getMessage(), e);
        }
    }

    private static void weapon(Path config, Definitions definitions, Path assets, Path data, Budget budget,
            Map<String, JsonObject> languages, WeaponDef weapon) throws IOException {
        String id = weapon.id;
        item(config, assets, data, budget, languages, id, "bow", weapon);
        Path file = config.resolve("models").resolve(weapon.model);
        Guard.require(Files.size(file) <= GlbSanitizer.MAX_FILE, "model is larger than 16 MB: " + weapon.model);
        GlbBaker.Bow baked;
        try {
            // Baked even where nothing draws it, so that the server refuses a broken model itself.
            baked = GlbBaker.bow(Files.readAllBytes(file), weapon.bend, weapon.trim, weapon.thickness, weapon.mirror);
        } catch (IOException e) {
            throw new IOException(weapon.model + ": " + e.getMessage(), e);
        }
        model(assets, budget, "weapon_" + id, baked.glb());
        definitions.bows.put(id, baked);
        if (baked.trim() != null) {
            for (float[] stage : baked.trim()) budget.add(stage.length / 18, 0);
            if (data != null) trimRecipes(data, weapon);
        }
        if (weapon.trim_icon != null) {
            Path icon = config.resolve("icons").resolve(weapon.trim_icon);
            Guard.require(Files.size(icon) <= 1 << 20, "icon is larger than 1 MB: " + weapon.trim_icon);
            Guard.Image image = Guard.png(Files.readAllBytes(icon), 512);
            budget.add(0, image.pixels());
            write(assets, assets.resolve("textures/item/" + id + "_trim.png"), image.data());
            JsonObject textures = new JsonObject();
            textures.addProperty("layer0",
                    weapon.icon.endsWith(".png") ? MOD + ":item/" + id : weapon.icon);
            textures.addProperty("layer1", MOD + ":item/" + id + "_trim");
            JsonObject flat = new JsonObject();
            flat.addProperty("parent", "minecraft:item/generated");
            flat.add("textures", textures);
            write(assets, assets.resolve("models/item/" + id + ".json"), flat.toString());
        }
        // Without MCglTF only the icon is shown.
        write(assets, assets.resolve("items/" + id + ".json"),
                bowItem(weapon, baked.trim() != null, ModList.get().isLoaded("mcgltf")).toString());
    }

    /** Recolouring at a smithing table: no template, the bow keeps its enchantments and wear. */
    private static void trimRecipes(Path data, WeaponDef weapon) throws IOException {
        int index = 0;
        for (var trim : weapon.trims.entrySet()) {
            JsonObject definition = new JsonObject();
            definition.addProperty(MOD + ":definition", weapon.id);
            JsonObject base = new JsonObject();
            base.addProperty("neoforge:ingredient_type", "neoforge:components");
            base.addProperty("items", MOD + ":bow");
            base.add("components", definition);
            JsonObject name = new JsonObject();
            String item = trim.getKey();
            name.addProperty("translate", "item." + item.replace(':', '.'));
            name.addProperty("fallback", item);
            name.addProperty("color", trim.getValue());
            name.addProperty("italic", false);
            JsonArray lore = new JsonArray();
            lore.add(name);
            JsonObject components = new JsonObject();
            components.addProperty(MOD + ":trim", item);
            components.add("minecraft:lore", lore);
            JsonObject result = new JsonObject();
            result.addProperty("id", MOD + ":bow");
            result.add("components", components);
            JsonObject recipe = new JsonObject();
            recipe.addProperty("type", "minecraft:smithing_transform");
            recipe.add("base", base);
            recipe.addProperty("addition", item);
            recipe.add("result", result);
            write(data, data.resolve("data/" + MOD + "/recipe/" + weapon.id + "_trim_" + index++ + ".json"),
                    recipe.toString());
        }
    }

    /**
     * How the game shows its own bow, with a draw stage of the model in place of each sprite: the flat icon in
     * inventories and on the ground, the model in the hand. One such tree for every trim colour.
     */
    static JsonObject bowItem(WeaponDef weapon, boolean trimmed, boolean in3d) {
        List<String> materials = List.copyOf(weapon.trims.keySet());
        List<Integer> colours = weapon.trims.values().stream()
                .map(colour -> 0xFF000000 | Integer.parseInt(colour.substring(1), 16)).toList();
        int usual = materials.indexOf(weapon.trim_default);
        JsonArray cases = new JsonArray();
        for (int i = 0; i < materials.size(); i++) {
            if (i == usual) continue;
            JsonObject one = new JsonObject();
            one.addProperty("when", materials.get(i));
            one.add("model", bowTree(weapon, trimmed, colours.get(i), in3d));
            cases.add(one);
        }
        JsonObject model = bowTree(weapon, trimmed, colours.get(usual), in3d);
        if (!cases.isEmpty()) {
            JsonObject select = new JsonObject();
            select.addProperty("type", "minecraft:select");
            select.addProperty("property", "minecraft:component");
            select.addProperty("component", MOD + ":trim");
            select.add("cases", cases);
            select.add("fallback", model);
            model = select;
        }
        JsonObject definition = new JsonObject();
        definition.add("model", model);
        return definition;
    }

    private static JsonObject bowTree(WeaponDef weapon, boolean trimmed, int colour, boolean in3d) {
        JsonObject icon = new JsonObject();
        icon.addProperty("type", "minecraft:model");
        icon.addProperty("model", MOD + ":item/" + weapon.id);
        if (weapon.trim_icon != null) {
            JsonArray tints = new JsonArray();
            for (int tint : new int[] {-1, colour}) {
                JsonObject constant = new JsonObject();
                constant.addProperty("type", "minecraft:constant");
                constant.addProperty("value", tint);
                tints.add(constant);
            }
            icon.add("tints", tints);
        }
        if (!in3d) return icon;

        JsonObject select = new JsonObject();
        select.addProperty("type", "minecraft:select");
        select.addProperty("property", "minecraft:display_context");
        JsonArray cases = new JsonArray();
        int tint = trimmed ? colour : 0;
        // Like the game's bow, the one in the hotbar shows the draw: the model itself, which lies as the sprite
        // does, at a size that stays inside the slot.
        cases.add(shownIn(drawn(weapon.id, tint, 1.0f, icon), "gui"));
        cases.add(shownIn(icon, "ground", "fixed", "on_shelf"));
        cases.add(shownIn(drawn(weapon.id, tint, weapon.first_person_scale,
                        stage(weapon.id, 0, tint, weapon.first_person_scale)),
                "firstperson_righthand", "firstperson_lefthand"));
        select.add("cases", cases);
        select.add("fallback", drawn(weapon.id, tint, weapon.scale, stage(weapon.id, 0, tint, weapon.scale)));
        return select;
    }

    private static JsonObject shownIn(JsonObject model, String... contexts) {
        JsonArray when = new JsonArray();
        for (String context : contexts) when.add(context);
        JsonObject one = new JsonObject();
        one.add("when", when);
        one.add("model", model);
        return one;
    }

    /** {@code rest}, or while the bow is drawn the stage that fits how long it has been. */
    private static JsonObject drawn(String id, int colour, float size, JsonObject rest) {
        JsonArray entries = new JsonArray();
        for (int stage = 1; stage <= GlbBaker.DRAW_STAGES; stage++) {
            JsonObject entry = new JsonObject();
            entry.addProperty("threshold", (float) stage / GlbBaker.DRAW_STAGES);
            entry.add("model", stage(id, stage, colour, size));
            entries.add(entry);
        }
        JsonObject drawing = new JsonObject();
        drawing.addProperty("type", "minecraft:range_dispatch");
        drawing.addProperty("property", "minecraft:use_duration");
        // Ticks to the share of the game's full draw of one second.
        drawing.addProperty("scale", 0.05f);
        drawing.add("fallback", stage(id, 0, colour, size));
        drawing.add("entries", entries);
        JsonObject held = new JsonObject();
        held.addProperty("type", "minecraft:condition");
        held.addProperty("property", "minecraft:using_item");
        held.add("on_false", rest);
        held.add("on_true", drawing);
        return held;
    }

    private static JsonObject stage(String id, int scene, int colour, float size) {
        JsonObject renderer = new JsonObject();
        renderer.addProperty("type", MOD + ":glb");
        renderer.addProperty("name", "weapon_" + id);
        renderer.addProperty("scene", scene);
        // 0: no trim to draw.
        renderer.addProperty("color", colour);
        renderer.addProperty("size", size);
        JsonObject model = new JsonObject();
        model.addProperty("type", "minecraft:special");
        // Its hand positions; its picture is not drawn.
        model.addProperty("base", "minecraft:item/bow");
        model.add("model", renderer);
        return model;
    }

    private static void model(Path assets, Budget budget, String name, byte[] glb) throws IOException {
        GlbSanitizer.Cost cost = GlbSanitizer.measure(glb);
        budget.add(cost.triangles(), cost.pixels());
        write(assets, assets.resolve("models/" + name + ".glb"), glb);
    }

    private static void bounded(String name, float[] size, float scale) throws IOException {
        for (float side : size) Guard.range(side * scale, 0, MAX_SIZE, name + ": model size in blocks");
    }

    /** The game's own icon for a set that borrows its look, and dyeing for leather. */
    private static void look(Path assets, Path data, String look, String item, String slot, Obtainable piece)
            throws IOException {
        boolean leather = look.equals("minecraft:leather");
        if (look.startsWith("minecraft:") && piece.icon.equals(new Obtainable().icon)) {
            String material = look.equals("minecraft:gold") ? "golden" : look.substring("minecraft:".length());
            JsonObject model = new JsonObject();
            model.addProperty("type", "minecraft:model");
            model.addProperty("model", "minecraft:item/" + material + "_" + slot);
            if (leather) {
                JsonObject tint = new JsonObject();
                tint.addProperty("type", "minecraft:dye");
                tint.addProperty("default", -6265536);
                JsonArray tints = new JsonArray();
                tints.add(tint);
                model.add("tints", tints);
            }
            JsonObject definition = new JsonObject();
            definition.add("model", model);
            write(assets, assets.resolve("items/" + item + ".json"), definition.toString());
        }
        if (data == null || !leather) return;
        JsonObject components = new JsonObject();
        components.addProperty(MOD + ":definition", item);
        JsonObject target = new JsonObject();
        target.addProperty("neoforge:ingredient_type", "neoforge:components");
        target.addProperty("items", MOD + ":" + slot);
        target.add("components", components);
        JsonObject result = new JsonObject();
        result.addProperty("id", MOD + ":" + slot);
        JsonObject recipe = new JsonObject();
        recipe.addProperty("type", "minecraft:crafting_dye");
        recipe.addProperty("dye", "#minecraft:dyes");
        recipe.addProperty("group", "dyed_armor");
        recipe.add("target", target);
        recipe.add("result", result);
        write(data, data.resolve("data/" + MOD + "/recipe/" + item + "_dyed.json"), recipe.toString());
    }

    /** Name, icon and recipes of one item. */
    private static void item(Path config, Path assets, Path data, Budget budget,
            Map<String, JsonObject> languages, String item,
            String kind, Obtainable source) throws IOException {
        icon(config, assets, budget, item, source.icon);
        source.name.forEach((language, name) -> languages
                .computeIfAbsent(language, key -> new JsonObject())
                .addProperty("item." + MOD + "." + item, name));
        if (data == null) return;
        int index = 0;
        for (JsonObject recipe : source.recipes) {
            JsonObject copy = recipe.deepCopy();
            JsonObject result = new JsonObject();
            result.addProperty("id", MOD + ":" + kind);
            // Only what the recipe book and the preview show; the rest is stamped onto the crafted stack.
            JsonObject components = new JsonObject();
            components.addProperty(MOD + ":definition", item);
            components.addProperty("minecraft:item_model", MOD + ":" + item);
            JsonObject title = new JsonObject();
            title.addProperty("translate", "item." + MOD + "." + item);
            components.add("minecraft:item_name", title);
            result.add("components", components);
            copy.add("result", result);
            write(data, data.resolve("data/" + MOD + "/recipe/" + item + "_" + index++ + ".json"), copy.toString());
        }
    }

    /** Standing model, block state and names of a placeable item. */
    private static void placed(Definitions definitions, Path assets, Budget budget,
            Map<String, JsonObject> languages, String name, Obtainable source,
            byte[] glb) throws IOException {
        float[] size = new float[3];
        byte[] anchored = GlbSplitter.anchor(glb, true, size);
        bounded(name, size, source.place.scale == null ? 1.0f : source.place.scale);
        model(assets, budget, "placed_" + name, anchored);
        definitions.sizes.put(name, size);
        blockName(languages, name, source);
    }

    private static void blockName(Map<String, JsonObject> languages, String name, Obtainable source) {
        source.name.forEach((language, text) -> languages
                .computeIfAbsent(language, key -> new JsonObject())
                .addProperty("block." + MOD + "." + name, text));
    }

    private static void icon(Path config, Path assets, Budget budget, String item, String icon) throws IOException {
        String texture = icon;
        if (icon.endsWith(".png")) {
            texture = MOD + ":item/" + item;
            Path file = config.resolve("icons").resolve(icon);
            Guard.require(Files.size(file) <= 1 << 20, "icon is larger than 1 MB: " + icon);
            Guard.Image image = Guard.png(Files.readAllBytes(file), 512);
            budget.add(0, image.pixels());
            write(assets, assets.resolve("textures/item/" + item + ".png"), image.data());
        }
        JsonObject textures = new JsonObject();
        textures.addProperty("layer0", texture);
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:item/generated");
        model.add("textures", textures);
        write(assets, assets.resolve("models/item/" + item + ".json"), model.toString());

        JsonObject reference = new JsonObject();
        reference.addProperty("type", "minecraft:model");
        reference.addProperty("model", MOD + ":item/" + item);
        JsonObject definition = new JsonObject();
        definition.add("model", reference);
        write(assets, assets.resolve("items/" + item + ".json"), definition.toString());
    }

    private static void meta(Path root, Path folder, int format) throws IOException {
        write(root, folder.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"Additum (generated)\",\"min_format\":"
                + format + ",\"max_format\":" + format + "}}");
    }

    private static void write(Path root, Path file, String text) throws IOException {
        write(root, file, text.getBytes(StandardCharsets.UTF_8));
    }

    /** Names are checked before this; the root check is a second barrier. */
    private static void write(Path root, Path file, byte[] bytes) throws IOException {
        Path target = file.toAbsolutePath().normalize();
        Guard.require(target.startsWith(root.toAbsolutePath().normalize()), "refusing to write outside " + root);
        Files.createDirectories(target.getParent());
        Files.write(target, bytes);
    }

    private static void delete(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (Stream<Path> stream = Files.walk(root)) {
            for (Path path : stream.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }
}
