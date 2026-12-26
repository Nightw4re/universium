package com.universium.additum;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Rarity;

/**
 * A loaded set of definitions. Items and blocks are fixed generic registrations; which concrete thing a stack is
 * comes from here.
 *
 * <p>There are two: {@link #local()}, this installation's own files, which every server-side rule uses and nothing
 * replaces; and {@link #client()}, what is drawn, which a remote server may replace while connected to it.
 */
public final class Definitions {
    /** Names the generic registrations already use. */
    private static final List<String> RESERVED =
            List.of("helmet", "chestplate", "leggings", "boots", "companion", "block", "bow", "placed", "mob_egg");
    private static final int MAX_DEFINITIONS = 128;

    /** One item. {@code kind} is an armor slot, "companion", "block" or "bow". */
    public record Def(String name, String kind, Obtainable source, ArmorSet set) {
        public ArmorSet.Piece piece() {
            return source instanceof ArmorSet.Piece piece ? piece : null;
        }

        public Place place() {
            return source.place;
        }

        public String rarity() {
            return switch (source) {
                case Companion companion -> companion.rarity;
                case BlockDef block -> block.rarity;
                case WeaponDef weapon -> weapon.rarity;
                default -> set.rarity;
            };
        }
    }

    /** A .glb model that walks about: a companion's, or a creature's own. Sizes are in blocks. */
    record Body(String mesh, float yaw, float scale, Companion.Animations animations, Map<String, int[]> clips,
            float width, float height) {
        static Body of(String mesh, float yaw, float scale, Companion.Animations animations,
                Map<String, int[]> clips, float[] size) {
            return new Body(mesh, yaw, scale, animations, clips, side((size[0] + size[2]) / 2 * scale),
                    side(size[1] * scale));
        }

        /** A side of a hitbox, whatever the model or a server says. */
        static float side(float length) {
            return Math.max(0.2f, Math.min(8, length));
        }
    }

    private static final Definitions EMPTY = new Definitions(List.of(), List.of(), 0, null);
    private static volatile Definitions local = EMPTY;
    private static volatile Definitions client = EMPTY;

    public final List<Companion> companions;
    public final List<ArmorSet> sets;
    /** The creatures; only the server's own are ever used. */
    public final Map<String, MobDef> mobs = new LinkedHashMap<>();
    public final Map<String, Def> byName = new LinkedHashMap<>();
    /** Width, height and depth of every placeable model, in model units. */
    final Map<String, float[]> sizes = new LinkedHashMap<>();
    /** What the client draws itself of each bow: the coloured part and where the arrow sits. */
    final Map<String, GlbBaker.Bow> bows = new LinkedHashMap<>();
    /** Animated companions: animation name to first scene and frame count in their model. */
    final Map<String, Map<String, int[]>> clips = new LinkedHashMap<>();
    /** The models that walk about, by what a creature's look says: "companion:<id>" or "model:<mesh>". */
    final Map<String, Body> bodies = new LinkedHashMap<>();
    /** Half the length of each companion in blocks, for keeping it out of the terrain. */
    final Map<String, Float> reach = new LinkedHashMap<>();
    /** Height of each companion in blocks. */
    final Map<String, Float> height = new LinkedHashMap<>();
    /** Changes whenever a definition file changes; stacks stamped with another value are refreshed. */
    public final int revision;
    /** Folder with the generated "resources" and "data" packs. */
    final Path generated;

    private Definitions(List<ArmorSet> sets, List<Companion> companions, int revision, Path generated) {
        this.sets = sets;
        this.companions = companions;
        this.revision = revision;
        this.generated = generated;
    }

    public static Definitions local() {
        return local;
    }

    public static Definitions client() {
        return client;
    }

    public static Definitions of(boolean clientSide) {
        return clientSide ? client : local;
    }

    static void useLocal(Definitions definitions) {
        local = definitions;
        client = definitions;
    }

    static void useForDrawing(Definitions definitions) {
        client = definitions;
    }

    /** The pets the mod brings itself; the game draws them, so they need no files. */
    static final List<String> DEFAULTS = List.of("baby_fox", "baby_rabbit", "phantom", "squid");

    /**
     * Puts {@link #DEFAULTS} into an installation that has no companions yet. Once the folder exists nothing is
     * written again, so deleting or editing a file is respected.
     */
    static void writeDefaults(Path config) throws IOException {
        Path companions = config.resolve("companions");
        if (Files.exists(companions)) return;
        Files.createDirectories(companions);
        for (String id : DEFAULTS) {
            try (var in = Definitions.class.getResourceAsStream("/defaults/companions/" + id + ".json")) {
                if (in == null) throw new IOException("the default definition " + id + " is missing from the mod");
                Files.copy(in, companions.resolve(id + ".json"));
            }
        }
    }

    /**
     * Reads and checks the definitions in {@code config} and generates their packs into {@code generated}.
     * Nothing is activated. With {@code data} false, no recipes are written: that is for a server's definitions,
     * whose recipes belong to the server.
     */
    static Definitions load(Path config, Path generated, boolean data) throws IOException {
        List<String> texts = new ArrayList<>();
        List<ArmorSet> sets = new ArrayList<>();
        for (byte[] file : files(config, "sets", texts)) sets.add(parse(file, ArmorSet.class));
        List<Companion> companions = new ArrayList<>();
        for (byte[] file : files(config, "companions", texts)) companions.add(parse(file, Companion.class));
        List<BlockDef> blocks = new ArrayList<>();
        for (byte[] file : files(config, "blocks", texts)) blocks.add(parse(file, BlockDef.class));
        List<WeaponDef> weapons = new ArrayList<>();
        for (byte[] file : files(config, "weapons", texts)) weapons.add(parse(file, WeaponDef.class));

        Definitions definitions =
                new Definitions(sets, companions, String.join("\n", texts).hashCode(), generated);
        Set<String> setIds = new HashSet<>();
        for (ArmorSet set : sets) {
            set.validate();
            Guard.require(setIds.add(set.id), "two sets have the id " + set.id);
            for (var entry : set.pieces.entrySet()) {
                definitions.add(set.id + "_" + entry.getKey(), entry.getKey(), entry.getValue(), set);
            }
        }
        for (Companion companion : companions) {
            companion.validate();
            definitions.add(companion.id, "companion", companion, null);
        }
        for (BlockDef block : blocks) {
            block.validate();
            definitions.add(block.id, "block", block, null);
        }
        for (WeaponDef weapon : weapons) {
            weapon.validate();
            definitions.add(weapon.id, "bow", weapon, null);
        }
        // Not part of the revision, which restamps items; a creature is not one.
        for (byte[] file : files(config, "entities", new ArrayList<>())) {
            MobDef mob = parse(file, MobDef.class);
            mob.validate();
            Guard.require(!definitions.byName.containsKey(mob.id) && definitions.mobs.put(mob.id, mob) == null,
                    "the name \"" + mob.id + "\" is used twice");
            Guard.require(definitions.mobs.size() <= MAX_DEFINITIONS, "more than " + MAX_DEFINITIONS + " mobs");
        }
        PackGenerator.generate(config, definitions, blocks, data);
        return definitions;
    }

    private static List<byte[]> files(Path config, String folder, List<String> texts) throws IOException {
        Path dir = config.resolve(folder);
        Files.createDirectories(dir);
        List<byte[]> contents = new ArrayList<>();
        try (Stream<Path> stream = Files.list(dir)) {
            for (Path file : stream.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                String name = file.getFileName().toString();
                Guard.require(Guard.fileName(name, ".json"),
                        "definition file names use letters, digits, - and _: " + name);
                Guard.require(Files.size(file) <= Guard.MAX_DEFINITION, "definition file is too large: " + name);
                byte[] bytes = Files.readAllBytes(file);
                contents.add(bytes);
                texts.add(name + new String(bytes, StandardCharsets.UTF_8));
            }
        }
        return contents;
    }

    private static <T> T parse(byte[] bytes, Class<T> type) throws IOException {
        var json = Guard.json(bytes, Guard.MAX_DEFINITION);
        try {
            return new Gson().fromJson(json, type);
        } catch (RuntimeException e) {
            throw new IOException("a definition has a value of the wrong type", e);
        }
    }

    private void add(String name, String kind, Obtainable source, ArmorSet set) throws IOException {
        Def def = new Def(name, kind, source, set);
        check(def);
        Guard.require(!RESERVED.contains(name) && byName.put(name, def) == null,
                "the name \"" + name + "\" is reserved or used twice");
        Guard.require(byName.size() <= MAX_DEFINITIONS, "more than " + MAX_DEFINITIONS + " definitions");
    }

    /** What every definition shares. */
    private static void check(Def def) throws IOException {
        Obtainable source = def.source();
        String name = def.name();
        Guard.require(source.name.size() <= 64, name + ": too many names");
        for (var entry : source.name.entrySet()) {
            Guard.require(Guard.language(entry.getKey()), name + ": not a language code: " + entry.getKey());
            Guard.require(entry.getValue() != null && entry.getValue().length() <= 128, name + ": name is too long");
        }
        Guard.require(source.icon.endsWith(".png") ? Guard.fileName(source.icon, ".png") : identifier(source.icon),
                name + ": \"icon\" is a PNG file name or a texture id");
        Guard.require(source.recipes.size() <= 16 && source.loot.size() <= 32 && source.drops.size() <= 32,
                name + ": too many recipes, loot or drops");
        for (var loot : source.loot) {
            Guard.require(identifier(loot.table), name + ": invalid loot table");
            Guard.range(loot.chance, 0, 1, name + ": loot chance");
        }
        for (var drop : source.drops) {
            Guard.require(identifier(drop.entity), name + ": invalid entity");
            Guard.range(drop.chance, 0, 1, name + ": drop chance");
        }
        try {
            Rarity.valueOf(def.rarity().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IOException(name + ": unknown rarity " + def.rarity());
        }
        Place place = source.place;
        if (place != null) {
            if (place.scale != null) Guard.range(place.scale, 0.01f, 16, name + ": place.scale");
            Guard.range(place.yaw, -3600, 3600, name + ": place.yaw");
            Guard.range(place.hardness, -1, 1000, name + ": place.hardness");
            Guard.require(place.sound != null, name + ": place.sound");
        }
    }

    static boolean identifier(String text) {
        return text != null && text.length() <= 256 && Identifier.tryParse(text) != null;
    }
}
