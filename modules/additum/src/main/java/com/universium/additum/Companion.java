package com.universium.additum;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/** A decorative model that accompanies a player, read from config/additum/companions/*.json. */
public final class Companion extends Obtainable {
    public String id;
    public String model;
    /** Instead of a model: the look of an entity of the game or of another mod. */
    public String entity;
    /** Instead of a model: the look of a block (or item) of the game or of another mod. */
    public String block;
    /** Keys: {@link #EVENTS} or the name of one of the animations. */
    public Map<String, Sound> sounds = new LinkedHashMap<>();
    /** orbit or follow */
    public String type;
    /** When it appears: inventory (carried), hand (held in either hand) or always (no item needed). */
    public String show = "inventory";
    public String rarity = "rare";
    public float scale = 1.0f;
    /** Degrees added to the facing, for models that do not look towards +Z. */
    public float yaw = 0;
    public Orbit orbit = new Orbit();
    /** A coloured glow around it; absent: none. */
    public Glow glow;
    /** For an entity look: show it as the young one, where the entity has one. */
    public boolean baby;
    /** Light it gives off like a torch, 0 to 15; 0: none. */
    public int light;
    /** For an entity look: the entity's own animations, played now and then while the pet stands. */
    public List<Gesture> gestures = new ArrayList<>();
    public Follow follow = new Follow();
    /** What the owner can do while the item is in the inventory: ender_chest, crafting. */
    public List<String> abilities = new ArrayList<>();
    /** Status effects the owner has while the companion is with them. */
    public List<Bonus> bonus = new ArrayList<>();
    /** For an animated model of a following companion; absent: the model is drawn as it is. */
    public Animations animations;

    /** What a right click with an empty hand does; absent: it commands the pet as usual. */
    public Click click;

    public static final class Click {
        /** give, effect or ender_chest. */
        public String action;
        /** For "give". */
        public String item;
        public int count = 1;
        /** For "effect". */
        public String effect;
        public float seconds = 3;
        public int amplifier;
        /** Seconds before the same player may do it again, with any pet of this kind. */
        public float cooldown;
        /** Other players may click it too. */
        public boolean anyone;
    }

    /** on, off, stay, follow and ability are things the owner does; ambient and walk happen by themselves. */
    static final List<String> EVENTS = List.of("on", "off", "stay", "follow", "ability", "ambient", "walk");

    public static final class Glow {
        /** As #rrggbb. */
        public String color = "#ffffff";
        /** Diameter in blocks. */
        public float size = 1;
        public float strength = 0.6f;
        /** Seconds for one slow pulse; 0: steady. */
        public float pulse;
        /** The object itself is drawn at full brightness. */
        public boolean bright = true;
    }

    public static final class Gesture {
        /** "sniff" plays the entity's sniffAnimationState. */
        public String animation;
        public float every = 15;
        /** Seconds it is left running. */
        public float lasts = 4;
    }

    public static final class Sound {
        /** A sound id such as minecraft:entity.cat.ambient. */
        public String sound;
        public float volume = 1;
        public float pitch = 1;
        /** Seconds between repeats; for "walk" blocks between steps. 0: the usual, and animations play once. */
        public float every;
    }

    public static final class Bonus {
        public String effect;
        public int amplifier;
        /** Night vision only: how bright, from 0.05 to 1 (a potion). */
        public float strength = 1;
    }

    /** Names of animations inside the model. All are optional. */
    public static final class Animations {
        /** Played again and again while standing, with a short pause. */
        public String idle;
        /** Played in step with the distance covered. */
        public String walk;
        /** Played once now and then while standing. */
        public String extra;
        public float extra_every = 15;
        /** Speed in blocks per second at which "walk" runs at its recorded pace. */
        public float walk_speed = 1.5f;
        /** "walk" never runs faster than this many times its recorded pace. */
        public float walk_max = 3;
        /** Stages of settling down, in the order they happen. */
        public List<Rest> rest = new ArrayList<>();

        List<String> names() {
            List<String> names = new ArrayList<>(Arrays.asList(idle, walk, extra));
            rest.forEach(stage -> names.add(stage.animation));
            return names.stream().filter(Objects::nonNull).distinct().toList();
        }
    }

    /** Played once and then held in its last frame. */
    public static final class Rest {
        public String animation;
        /** Seconds of standing still before it starts. */
        public float after;
        /** Seconds into the animation to start at, when the previous stage already ends in that pose. */
        public float from;
    }

    public static final class Orbit {
        /** figure8, figure8_flat or circle */
        public String shape = "figure8";
        /** Distance from the player (half width of figure8_flat) in blocks. */
        public float radius = 1.6f;
        /** Half depth of figure8_flat in blocks. */
        public float depth = 0.8f;
        /** Height above the player's feet. */
        public float height = 1.2f;
        /** How far figure8 rises and falls around that height. */
        public float wave = 0.5f;
        public float bob = 0.1f;
        /** Seconds for one lap. */
        public float period = 6.0f;
        /** Degrees per second around the model's own vertical axis. */
        public float spin = 45.0f;
        /** Leans the whole path, in degrees. */
        public float tilt;
        /** Turns the leaning path around the player, in degrees. */
        public float turn;
        /** Where on the path it starts, as a part of a lap (0 to 1). */
        public float phase;
        public boolean reverse;

        /** Offset from the player's feet after that many seconds: {x, y, z}. */
        double[] at(double seconds) {
            double t = ((reverse ? -seconds : seconds) / period + phase) * Math.PI * 2;
            double x;
            double y;
            double z;
            switch (shape) {
                case "circle" -> {
                    x = radius * Math.cos(t);
                    y = bob * Math.sin(3 * t);
                    z = radius * Math.sin(t);
                }
                // A flat figure eight that crosses above the head.
                case "figure8_flat" -> {
                    x = radius * Math.sin(t);
                    y = bob * Math.sin(3 * t);
                    z = depth * Math.sin(2 * t);
                }
                // Around the body, rising and falling twice a lap: a figure eight seen from the side.
                default -> {
                    x = radius * Math.cos(t);
                    y = wave * Math.sin(2 * t);
                    z = radius * Math.sin(t);
                }
            }
            double lean = Math.toRadians(tilt);
            double leanedY = y * Math.cos(lean) - z * Math.sin(lean);
            double leanedZ = y * Math.sin(lean) + z * Math.cos(lean);
            double around = Math.toRadians(turn);
            return new double[] {x * Math.cos(around) + leanedZ * Math.sin(around), height + leanedY,
                    leanedZ * Math.cos(around) - x * Math.sin(around)};
        }
    }

    public static final class Follow {
        /** How close it comes before stopping, in blocks. */
        public float distance = 1.8f;
        /** Fastest step in blocks per tick (the player sprints at about 0.28). */
        public float speed = 0.35f;
        /** Jumps to the player when farther than this. */
        public float teleport = 14.0f;
        /** Height of the little hop while moving. */
        public float hop = 0.12f;
        /** How high above the ground it floats, in blocks. */
        public float hover;
    }

    private static boolean resource(String id) {
        return id != null && id.length() <= 128 && id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+");
    }

    boolean needsItem() {
        return !show.equals("always");
    }

    boolean hasItem() {
        return needsItem() || place != null;
    }

    void validate() throws IOException {
        Guard.require(Guard.id(id), "companion \"id\" must use a-z, 0-9 and _");
        Guard.require(Stream.of(model, entity, block).filter(Objects::nonNull).count() == 1,
                id + ": exactly one of \"model\", \"entity\" and \"block\"");
        Guard.require(model == null || Guard.fileName(model, ".glb"),
                id + ": \"model\" is a .glb file name (letters, digits, - and _)");
        Guard.require(entity == null || resource(entity), id + ": \"entity\" is an id like minecraft:warden");
        Guard.require(block == null || resource(block), id + ": \"block\" is an id like minecraft:grass_block");
        Guard.require(model != null || place == null, id + ": \"place\" needs a \"model\"");
        Guard.require(model != null || animations == null || entity != null && animations.idle == null
                        && animations.walk == null && animations.extra == null
                        && animations.rest.stream().allMatch(r -> PetAnimator.POSES.containsKey(r.animation)),
                id + ": \"animations\" need a \"model\"; an \"entity\" has only \"rest\" with "
                        + PetAnimator.POSES.keySet());
        Guard.require(type != null && List.of("orbit", "follow").contains(type), id + ": \"type\" is orbit or follow");
        Guard.require(List.of("inventory", "hand", "always").contains(show),
                id + ": \"show\" is inventory, hand or always");
        Guard.require(List.of("figure8", "figure8_flat", "circle").contains(orbit.shape), id + ": unknown orbit.shape");
        Guard.range(scale, 0.01f, 16, id + ": scale");
        Guard.range(yaw, -3600, 3600, id + ": yaw");
        for (float value : new float[] {orbit.radius, orbit.depth, orbit.height, orbit.wave, orbit.bob}) {
            Guard.range(value, -16, 16, id + ": orbit");
        }
        Guard.range(orbit.period, 0.1f, 3600, id + ": orbit.period");
        Guard.range(orbit.spin, -3600, 3600, id + ": orbit.spin");
        Guard.range(orbit.tilt, -90, 90, id + ": orbit.tilt");
        Guard.range(orbit.turn, -360, 360, id + ": orbit.turn");
        Guard.range(orbit.phase, 0, 1, id + ": orbit.phase");
        Guard.range(light, 0, 15, id + ": light");
        Guard.require(!baby || entity != null, id + ": \"baby\" needs an \"entity\"");
        if (glow != null) {
            Guard.require(glow.color != null && glow.color.matches("#[0-9a-fA-F]{6}"), id + ": glow.color is #rrggbb");
            Guard.range(glow.size, 0.05f, 4, id + ": glow.size");
            Guard.range(glow.strength, 0.05f, 1, id + ": glow.strength");
            // Never a fast flash.
            if (glow.pulse != 0) Guard.range(glow.pulse, 1, 60, id + ": glow.pulse");
        }
        Guard.require(gestures.isEmpty() || entity != null, id + ": \"gestures\" need an \"entity\"");
        Guard.require(gestures.size() <= 8, id + ": at most 8 gestures");
        for (Gesture g : gestures) {
            Guard.require(g.animation != null && g.animation.matches("[A-Za-z0-9_]{1,48}"),
                    id + ": gestures.animation is a name such as sniff");
            Guard.range(g.every, 1, 3600, id + ": gestures.every");
            Guard.range(g.lasts, 0.5f, 30, id + ": gestures.lasts");
        }
        Guard.range(follow.distance, 0, 32, id + ": follow.distance");
        Guard.range(follow.speed, 0, 2, id + ": follow.speed");
        Guard.range(follow.teleport, 1, 128, id + ": follow.teleport");
        Guard.range(follow.hop, 0, 4, id + ": follow.hop");
        Guard.range(follow.hover, 0, 4, id + ": follow.hover");
        Emitter.validate(particles, id);
        if (click != null) {
            Guard.require(type.equals("follow") && needsItem(), id + ": \"click\" needs a following pet with an item");
            Guard.require(click.action != null && List.of("give", "effect", "ender_chest").contains(click.action),
                    id + ": click.action is give, effect or ender_chest");
            Guard.range(click.cooldown, 0, 86400, id + ": click.cooldown");
            if (click.action.equals("give")) {
                Guard.require(resource(click.item), id + ": click.item is an id like minecraft:carrot");
                Guard.range(click.count, 1, 64, id + ": click.count");
                Guard.range(click.cooldown, 1, 86400, id + ": click.cooldown of \"give\"");
            }
            if (click.action.equals("effect")) {
                Guard.require(resource(click.effect), id + ": click.effect is an id like minecraft:darkness");
                Guard.range(click.seconds, 1, 60, id + ": click.seconds");
                Guard.range(click.amplifier, 0, 4, id + ": click.amplifier");
            }
        }
        if (place != null && place.scale == null) place.scale = scale;
        Guard.require(bonus.size() <= 4, id + ": at most 4 bonuses");
        Guard.require(abilities.size() <= Abilities.ALL.size() && Abilities.ALL.containsAll(abilities),
                id + ": abilities are " + Abilities.ALL);
        Guard.require(abilities.isEmpty() || needsItem(), id + ": abilities need an item, so \"show\" is not always");
        for (Bonus b : bonus) {
            Guard.require(resource(b.effect), id + ": bonus.effect is an id like minecraft:speed");
            Guard.range(b.amplifier, 0, 4, id + ": bonus.amplifier");
            Guard.range(b.strength, 0.05f, 1, id + ": bonus.strength");
        }
        Guard.require(sounds.size() <= 16, id + ": at most 16 sounds");
        for (var entry : sounds.entrySet()) {
            String key = entry.getKey();
            Sound s = entry.getValue();
            Guard.require(EVENTS.contains(key) || animations != null && animations.names().contains(key)
                            || gestures.stream().anyMatch(g -> g.animation.equals(key)),
                    id + ": sounds are " + EVENTS + " or an animation of this companion");
            Guard.require(resource(s.sound), id + ": sounds." + key + ".sound is an id like minecraft:entity.cat.ambient");
            Guard.range(s.volume, 0, 1, id + ": sounds.volume");
            Guard.range(s.pitch, 0.5f, 2, id + ": sounds.pitch");
            if (s.every != 0) Guard.range(s.every, key.equals("walk") ? 0.25f : 1, 3600, id + ": sounds.every");
        }
        if (animations == null) return;
        Guard.require(type.equals("follow"), id + ": \"animations\" need \"type\": \"follow\"");
        Guard.range(animations.extra_every, 1, 3600, id + ": animations.extra_every");
        Guard.range(animations.walk_speed, 0.05f, 20, id + ": animations.walk_speed");
        Guard.range(animations.walk_max, 0.5f, 8, id + ": animations.walk_max");
        Guard.require(animations.rest.size() <= 8, id + ": too many rest stages");
        float after = 0;
        for (Rest stage : animations.rest) {
            Guard.require(stage.animation != null, id + ": a rest stage has no \"animation\"");
            Guard.range(stage.after, after, 3600, id + ": rest stages are ordered by \"after\"");
            Guard.range(stage.from, 0, 20, id + ": rest.from");
            after = stage.after;
        }
        for (String name : animations.names()) {
            Guard.require(name.length() <= 64, id + ": animation name is too long");
        }
    }
}
