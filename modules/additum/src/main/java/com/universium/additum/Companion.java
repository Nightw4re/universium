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
    /** Optional parts of the model to show (nodes named Opt_...); all others stay off. */
    public List<String> wear = new ArrayList<>();
    /** A material variant of the model (KHR_materials_variants), such as a second skin. */
    public String variant;
    /**
     * For a model made of one half, or with one good side: sides such as "+z" that are shown reflected on the other
     * side of the model's origin too, at most one per axis.
     */
    public List<String> mirror = new ArrayList<>();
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
    /** false: its owner does not see it, nor its particles, while looking through their own eyes. */
    public boolean first_person = true;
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

    /** What a right click on the pet does, by the keys held with it ("plain", "sneak", "sneak+alt"). */
    public Map<String, Click> clicks = new LinkedHashMap<>();
    /** What a right click with its item in hand does: toggle, ender_chest, crafting or none. */
    public Map<String, String> uses = new LinkedHashMap<>();

    public static final class Click {
        /** stay, pose, none, give, effect, ender_chest or crafting. */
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

        /** Gives the clicking player something; the server does it. The other actions only move the pet. */
        boolean reward() {
            return REWARDS.contains(action);
        }

        private static Click of(String action) {
            Click click = new Click();
            click.action = action;
            return click;
        }
    }

    private static final List<String> REWARDS = List.of("give", "effect", "ender_chest", "crafting");
    private static final Click STAY_CLICK = Click.of("stay");
    private static final Click POSE_CLICK = Click.of("pose");

    Click onClick(String held) {
        return Keys.pick(clicks, held, STAY_CLICK, POSE_CLICK);
    }

    String onUse(String held) {
        return Keys.pick(uses, held, "toggle", abilities.isEmpty() ? "toggle" : abilities.get(0));
    }

    /** False when no click lets the owner move it. */
    boolean commandable() {
        return !(onClick(Keys.PLAIN).action.equals("none") && onClick("sneak").action.equals("none")
                && clicks.values().stream().allMatch(c -> c.action.equals("none")));
    }

    private void validate(Click set, String name) throws IOException {
        if (set == null) return;
        String where = id + ": " + name;
        Guard.require(type.equals("follow") && needsItem(), where + " needs a following pet with an item");
        Guard.require(set.action != null && (set.reward() || List.of("stay", "pose", "none").contains(set.action)),
                where + ".action is stay, pose, none, give, effect, ender_chest or crafting");
        Guard.require(!set.anyone || set.reward(), where + ": only the owner can move a pet");
        Guard.range(set.cooldown, 0, 86400, where + ".cooldown");
        if (set.action.equals("give")) {
            Guard.require(resource(set.item), where + ".item is an id like minecraft:carrot");
            Guard.range(set.count, 1, 64, where + ".count");
            Guard.range(set.cooldown, 1, 86400, where + ".cooldown of \"give\"");
        }
        if (set.action.equals("effect")) {
            Guard.require(resource(set.effect), where + ".effect is an id like minecraft:darkness");
            Guard.range(set.seconds, 1, 60, where + ".seconds");
            Guard.range(set.amplifier, 0, 4, where + ".amplifier");
        }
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
        /** Degrees per second around the two level axes: tumbling head over heels, and rolling sideways. */
        public float spin_x, spin_z;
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
        /** How far it drifts up and down from there, in blocks, and how many seconds one rise and fall takes. */
        public float bob;
        public float bob_period = 4;

        /** How high above its place on the ground it is drawn at this moment. */
        double lift(double seconds) {
            return hover + bob * Math.sin(seconds / bob_period * Math.PI * 2);
        }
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
        long bodies = Stream.of(model, entity, block).filter(Objects::nonNull).count();
        Guard.require(bodies <= 1, id + ": only one of \"model\", \"entity\" and \"block\"");
        Guard.require(bodies == 1 || glow != null || particles != null && !particles.isEmpty(),
                id + ": without \"model\", \"entity\" or \"block\" it needs \"glow\" or \"particles\" to be seen");
        Guard.require(bodies == 1 || place == null, id + ": there is nothing to set down, so no \"place\"");
        Guard.require(model == null || Guard.fileName(model, ".glb"),
                id + ": \"model\" is a .glb file name (letters, digits, - and _)");
        Guard.require(wear != null && wear.size() <= 32
                        && wear.stream().allMatch(part -> part != null && part.length() <= 128),
                id + ": \"wear\" lists at most 32 part names of the model");
        Guard.require(variant == null || variant.length() <= 128, id + ": \"variant\" is too long");
        GlbMirror.check(mirror, id);
        Guard.require(model != null || wear.isEmpty() && variant == null && mirror.isEmpty(),
                id + ": \"wear\", \"variant\" and \"mirror\" need a \"model\"");
        Guard.require(entity == null || resource(entity), id + ": \"entity\" is an id like minecraft:warden");
        Guard.require(block == null || resource(block), id + ": \"block\" is an id like minecraft:grass_block");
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
        for (float value : new float[] {orbit.spin, orbit.spin_x, orbit.spin_z}) {
            Guard.range(value, -3600, 3600, id + ": orbit.spin");
        }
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
        Guard.range(follow.bob, 0, 1, id + ": follow.bob");
        Guard.range(follow.bob_period, 1, 60, id + ": follow.bob_period");
        Emitter.validate(particles, id);
        clicks = Keys.normal(clicks, id + ": clicks");
        for (var entry : clicks.entrySet()) validate(entry.getValue(), "clicks." + entry.getKey());
        uses = Keys.normal(uses, id + ": uses");
        Place.validate(place, id);
        if (place != null) {
            if (place.scale == null) place.scale = scale;
            // What shines while carried along shines when set down too.
            if (place.light == 0) place.light = light;
            // A model of its own is measured; a look of the game is not, so its size is bounded here.
            if (model == null) Guard.range(place.scale, 0.01f, 4, id + ": place.scale of a look of the game");
        }
        Guard.require(bonus.size() <= 4, id + ": at most 4 bonuses");
        Guard.require(abilities.size() <= Abilities.ALL.size() && Abilities.ALL.containsAll(abilities),
                id + ": abilities are " + Abilities.ALL);
        Guard.require(abilities.isEmpty() || needsItem(), id + ": abilities need an item, so \"show\" is not always");
        for (String set : uses.values()) {
            Guard.require(needsItem() && (set.equals("toggle") || set.equals("none") || abilities.contains(set)),
                    id + ": uses are toggle, none or one of its \"abilities\"");
        }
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
