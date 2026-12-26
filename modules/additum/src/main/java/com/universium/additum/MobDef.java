package com.universium.additum;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A creature of the world, read from config/additum/entities/*.json. It is server-side only: a client is told
 * just what to draw, never how the creature thinks, what it sells or drops.
 */
public final class MobDef {
    public String id;
    /** By language code; "en_us" or the first one is shown. */
    public Map<String, String> name = new LinkedHashMap<>();
    /** A hostile mob is an enemy of the game: it goes away on peaceful and golems attack it. */
    public boolean hostile;
    public Look look = new Look();
    /** max_health, movement_speed, attack_damage, attack_knockback, armor, follow_range, knockback_resistance. */
    public Map<String, Double> attributes = new LinkedHashMap<>();
    /** Absent: the usual behaviour of a hostile or a friendly mob. */
    public Ai ai;
    public List<Ability> abilities = new ArrayList<>();
    /** Later forms, in the order of falling health. */
    public List<Phase> phases = new ArrayList<>();
    public List<Trade> trades = new ArrayList<>();
    /** Seconds until sold out trades can be bought again. */
    public float restock = 1200;
    public List<Reward> drops = new ArrayList<>();
    public int xp = 5;
    /** white, pink, blue, red, green, yellow or purple; absent: no bar. */
    public String boss_bar;
    /** Seconds without a target after which it heals, returns home and starts over; 0: never. */
    public float reset_after;
    /** false: the game may remove it when no player is near. */
    public boolean persistent = true;
    public boolean fire_immune;
    /** Absent: only spawn eggs and /summon bring it into the world. */
    public Natural natural;
    /** What it holds and wears, by slot: mainhand, offhand, head, chest, legs, feet. It never drops it. */
    public Map<String, Stack> equipment = new LinkedHashMap<>();
    /** Only in what a client is told: the looks of later phases whose models it has to have. */
    public List<Look> more = new ArrayList<>();

    public static final class Look {
        /** The entity whose appearance and size it has. */
        public String entity;
        /** Or a block or item. */
        public String block;
        /** Or the .glb model and animations of an Additum companion, by its id. */
        public String companion;
        /** Or a .glb model of its own, from config/additum/models. */
        public String model;
        /** Of "model": the animations inside it, as for a companion. */
        public Companion.Animations animations;
        /** Of "model": degrees added to the facing, for one that does not look towards +Z. */
        public float yaw;
        /** Of "model": optional parts, a material variant and mirrored sides, as for a companion. */
        public List<String> wear = new ArrayList<>();
        public String variant;
        public List<String> mirror = new ArrayList<>();
        public boolean baby;
        public float scale = 1;

        /** What a client is told to draw. */
        String shown() {
            if (entity != null) return "entity:" + entity;
            if (block != null) return "block:" + block;
            return companion != null ? "companion:" + companion : "model:" + mesh();
        }

        /** The name of the baked "model"; looks that differ only in size share it. */
        String mesh() {
            String baked = new Gson().toJson(new Object[] {model, yaw, animations, wear, variant, mirror});
            return "mob_" + Mirror.hash(baked.getBytes(StandardCharsets.UTF_8)).substring(0, 16);
        }

        /** The "model" as a following pet, which is what bakes and checks it. */
        Companion body() {
            Companion body = new Companion();
            body.id = mesh();
            body.type = "follow";
            body.model = model;
            body.animations = animations;
            body.yaw = yaw;
            body.wear = wear;
            body.variant = variant;
            body.mirror = mirror;
            return body;
        }
    }

    /** Every look this creature can have. */
    List<Look> looks() {
        List<Look> all = new ArrayList<>(List.of(look));
        phases.forEach(phase -> {
            if (phase.look != null) all.add(phase.look);
        });
        all.addAll(more);
        return all;
    }

    public static final class Ai {
        /** none, melee or ranged. */
        public String attack = "none";
        /** "players", "monsters" or an entity id. */
        public List<String> targets = new ArrayList<>();
        /** Fights back when hurt. */
        public boolean retaliate = true;
        /** Others of the same definition help. */
        public boolean alert_allies;
        /** Entity ids, or "players", that it runs from. */
        public List<String> flee = new ArrayList<>();
        /** Follows a player who holds this item. */
        public String follows;
        /** Speed of walking about as a multiple of its movement speed; 0: stays put. */
        public float wander = 1;
        public boolean look_at_players = true;
        public boolean swim = true;
        public boolean panic;
        /** Blocks around the place it first stood that it keeps to; 0: anywhere. */
        public int stay_within;
        public float attack_speed = 1.2f;
        /** Seconds between shots when ranged. */
        public float shot_every = 2;

        static Ai usual(boolean hostile) {
            Ai ai = new Ai();
            if (hostile) {
                ai.attack = "melee";
                ai.targets = new ArrayList<>(List.of("players"));
            } else {
                ai.retaliate = false;
            }
            return ai;
        }
    }

    public static final class Ability {
        /** area, shoot, dash, effect, summon or heal. */
        public String type;
        /** Seconds between uses. */
        public float every = 10;
        /** Used only with a target this close. */
        public float range = 16;
        public float damage = 4;
        /** Of "effect": an effect id, how long and how strong. */
        public String effect;
        public float seconds = 5;
        public int amplifier;
        /** Of "summon": an entity id, or the id of one of these mobs. */
        public String summon;
        public int count = 1;
        /** At most this many of its summoned ones alive at once. */
        public int max = 4;
        /** Of "shoot": arrow or fireball. */
        public String projectile = "arrow";
        /** Health given back by "heal". */
        public float amount = 10;
    }

    public static final class Phase {
        /** It begins when health falls to this part of the maximum, such as 0.5. */
        public float below;
        public Look look;
        /** Only what differs from the mob's own. */
        public Map<String, Double> attributes = new LinkedHashMap<>();
        public Ai ai;
        public List<Ability> abilities;
        /** Replaces the whole of what it holds and wears; absent: as before. */
        public Map<String, Stack> equipment;
        /** Seconds it cannot be hurt while changing. */
        public float invulnerable;
        /** Shown to players near it. */
        public String message;
        public String sound;
    }

    public static final class Stack {
        /** An item id; not needed with a definition. */
        public String item;
        /** The name of an Additum definition. */
        public String definition;
        public int count = 1;
    }

    public static final class Trade {
        public Stack buy;
        public Stack buy2;
        public Stack sell;
        public int uses = 12;
        public int xp;
    }

    public static final class Reward {
        public String item;
        public String definition;
        public int min = 1;
        public int max = 1;
        public float chance = 1;
    }

    public static final class Natural {
        /** Biome ids; empty: any biome. */
        public List<String> biomes = new ArrayList<>();
        /** Chance for each player, every ten seconds, that one appears near them. */
        public float chance = 0.05f;
        /** No more appear while this many are within 64 blocks. */
        public int max_nearby = 2;
        /** Only where it is dark. */
        public boolean dark;
    }

    static final List<String> ATTRIBUTES = List.of("max_health", "movement_speed", "attack_damage",
            "attack_knockback", "armor", "follow_range", "knockback_resistance");
    private static final Map<String, double[]> LIMITS = Map.of(
            "max_health", new double[] {1, 1024},
            "movement_speed", new double[] {0, 1},
            "attack_damage", new double[] {0, 2048},
            "attack_knockback", new double[] {0, 5},
            "armor", new double[] {0, 30},
            "follow_range", new double[] {0, 128},
            "knockback_resistance", new double[] {0, 1});
    static final List<String> SLOTS = List.of("mainhand", "offhand", "head", "chest", "legs", "feet");
    private static final List<String> COLORS =
            List.of("white", "pink", "blue", "red", "green", "yellow", "purple");

    /** The shown name. */
    String title() {
        String english = name.get("en_us");
        if (english != null) return english;
        return name.isEmpty() ? id : name.values().iterator().next();
    }

    /** How many phases have begun at this part of full health; never fewer than {@code reached}. */
    int phaseAt(float health, int reached) {
        int phase = reached;
        while (phase < phases.size() && health <= phases.get(phase).below) phase++;
        return phase;
    }

    Look lookIn(int phase) {
        for (int i = phase; i > 0; i--) {
            if (phases.get(i - 1).look != null) return phases.get(i - 1).look;
        }
        return look;
    }

    Ai aiIn(int phase) {
        for (int i = phase; i > 0; i--) {
            if (phases.get(i - 1).ai != null) return phases.get(i - 1).ai;
        }
        return ai != null ? ai : Ai.usual(hostile);
    }

    List<Ability> abilitiesIn(int phase) {
        for (int i = phase; i > 0; i--) {
            if (phases.get(i - 1).abilities != null) return phases.get(i - 1).abilities;
        }
        return abilities;
    }

    Map<String, Stack> equipmentIn(int phase) {
        for (int i = phase; i > 0; i--) {
            if (phases.get(i - 1).equipment != null) return phases.get(i - 1).equipment;
        }
        return equipment;
    }

    /** Whether the file ever says what it holds; if not, its slots are left alone. */
    boolean equips() {
        return !equipment.isEmpty() || phases.stream().anyMatch(phase -> phase.equipment != null);
    }

    /** The mob's attributes with those of every phase reached laid over them. */
    Map<String, Double> attributesIn(int phase) {
        Map<String, Double> values = new LinkedHashMap<>(attributes);
        for (int i = 0; i < phase; i++) values.putAll(phases.get(i).attributes);
        return values;
    }

    void validate() throws IOException {
        Guard.require(id != null && id.matches("[a-z0-9_]{1,64}"), "a mob needs an \"id\" of a-z, 0-9 and _");
        Guard.require(name != null && name.size() <= 64, id + ": name");
        for (var entry : name.entrySet()) {
            Guard.require(Guard.language(entry.getKey()) && entry.getValue() != null
                    && entry.getValue().length() <= 128, id + ": name " + entry.getKey());
        }
        validate(look, "look");
        Guard.require(more != null && more.size() <= 16, id + ": at most 16 more looks");
        for (Look other : more) validate(other, "more looks");
        validate(attributes, "attributes");
        if (ai != null) validate(ai, "ai");
        validate(abilities, "abilities");
        validateEquipment(equipment, "equipment");
        Guard.require(phases != null && phases.size() <= 16, id + ": at most 16 phases");
        float before = 1;
        for (Phase phase : phases) {
            Guard.require(phase != null && phase.below > 0 && phase.below < before,
                    id + ": phases need \"below\" between 0 and 1, each lower than the one before");
            before = phase.below;
            if (phase.look != null) validate(phase.look, "phase look");
            validate(phase.attributes, "phase attributes");
            if (phase.ai != null) validate(phase.ai, "phase ai");
            if (phase.abilities != null) validate(phase.abilities, "phase abilities");
            if (phase.equipment != null) validateEquipment(phase.equipment, "phase equipment");
            Guard.range(phase.invulnerable, 0, 60, id + ": phase invulnerable");
            Guard.require(phase.message == null || phase.message.length() <= 256, id + ": phase message");
            Guard.require(phase.sound == null || Definitions.identifier(phase.sound), id + ": phase sound");
        }
        Guard.require(trades != null && trades.size() <= 64, id + ": at most 64 trades");
        for (Trade trade : trades) {
            Guard.require(trade != null, id + ": empty trade");
            validate(trade.buy, "buy");
            if (trade.buy2 != null) validate(trade.buy2, "buy2");
            validate(trade.sell, "sell");
            Guard.range(trade.uses, 1, 9999, id + ": trade uses");
            Guard.range(trade.xp, 0, 1000, id + ": trade xp");
        }
        Guard.range(restock, 1, 1_000_000, id + ": restock");
        Guard.require(drops != null && drops.size() <= 32, id + ": at most 32 drops");
        for (Reward reward : drops) {
            Guard.require(reward != null && (reward.item == null) != (reward.definition == null),
                    id + ": a drop names an \"item\" or a \"definition\"");
            Guard.require(reward.item == null || Definitions.identifier(reward.item), id + ": drop item");
            Guard.range(reward.min, 0, 64, id + ": drop min");
            Guard.range(reward.max, Math.max(1, reward.min), 64, id + ": drop max");
            Guard.range(reward.chance, 0, 1, id + ": drop chance");
        }
        Guard.range(xp, 0, 100_000, id + ": xp");
        Guard.require(boss_bar == null || COLORS.contains(boss_bar), id + ": boss_bar is one of " + COLORS);
        Guard.range(reset_after, 0, 3600, id + ": reset_after");
        if (natural != null) {
            Guard.require(natural.biomes != null && natural.biomes.size() <= 64
                    && natural.biomes.stream().allMatch(Definitions::identifier), id + ": natural.biomes");
            Guard.range(natural.chance, 0, 1, id + ": natural.chance");
            Guard.range(natural.max_nearby, 1, 32, id + ": natural.max_nearby");
        }
    }

    private void validate(Look shown, String where) throws IOException {
        Guard.require(shown != null && (shown.entity != null ? 1 : 0) + (shown.block != null ? 1 : 0)
                        + (shown.companion != null ? 1 : 0) + (shown.model != null ? 1 : 0) == 1,
                id + ": " + where + " names an \"entity\", a \"block\", a \"companion\" or a \"model\"");
        Guard.range(shown.scale, 0.0625f, 16, id + ": " + where + ".scale");
        if (shown.model != null) {
            try {
                shown.body().validate();
            } catch (IOException e) {
                throw new IOException(id + ": " + where + ": " + e.getMessage().replace(shown.mesh() + ": ", ""), e);
            }
            return;
        }
        Guard.require(shown.animations == null && shown.yaw == 0 && shown.variant == null
                        && (shown.wear == null || shown.wear.isEmpty())
                        && (shown.mirror == null || shown.mirror.isEmpty()),
                id + ": " + where + ": \"animations\", \"yaw\", \"wear\", \"variant\" and \"mirror\" need a \"model\"");
        Guard.require(shown.companion != null ? shown.companion.matches("[a-z0-9_]{1,64}")
                : Definitions.identifier(shown.entity != null ? shown.entity : shown.block), id + ": " + where);
    }

    private void validate(Map<String, Double> values, String where) throws IOException {
        Guard.require(values != null, id + ": " + where);
        for (var entry : values.entrySet()) {
            double[] limit = LIMITS.get(entry.getKey());
            Guard.require(limit != null, id + ": " + where + " knows " + ATTRIBUTES + ", not " + entry.getKey());
            Guard.require(entry.getValue() != null, id + ": " + where + "." + entry.getKey());
            Guard.range(entry.getValue().floatValue(), (float) limit[0], (float) limit[1], id + ": " + where + "." + entry.getKey());
        }
    }

    private void validate(Ai mind, String where) throws IOException {
        String at = id + ": " + where;
        Guard.require(mind.attack != null && List.of("none", "melee", "ranged").contains(mind.attack),
                at + ".attack is none, melee or ranged");
        Guard.require(mind.targets != null && mind.targets.size() <= 16 && mind.targets.stream()
                .allMatch(t -> "players".equals(t) || "monsters".equals(t) || Definitions.identifier(t)),
                at + ".targets are \"players\", \"monsters\" or entity ids");
        Guard.require(mind.flee != null && mind.flee.size() <= 16 && mind.flee.stream()
                .allMatch(t -> "players".equals(t) || Definitions.identifier(t)),
                at + ".flee are \"players\" or entity ids");
        Guard.require(mind.follows == null || Definitions.identifier(mind.follows), at + ".follows");
        Guard.range(mind.wander, 0, 3, at + ".wander");
        Guard.range(mind.stay_within, 0, 256, at + ".stay_within");
        Guard.range(mind.attack_speed, 0.1f, 3, at + ".attack_speed");
        Guard.range(mind.shot_every, 0.25f, 60, at + ".shot_every");
    }

    private void validate(List<Ability> list, String where) throws IOException {
        String at = id + ": " + where;
        Guard.require(list != null && list.size() <= 16, at + ": at most 16");
        for (Ability ability : list) {
            Guard.require(ability != null && ability.type != null
                    && List.of("area", "shoot", "dash", "effect", "summon", "heal").contains(ability.type),
                    at + ": type is area, shoot, dash, effect, summon or heal");
            Guard.range(ability.every, 0.5f, 3600, at + ".every");
            Guard.range(ability.range, 1, 64, at + ".range");
            Guard.range(ability.damage, 0, 2048, at + ".damage");
            Guard.range(ability.seconds, 0.5f, 600, at + ".seconds");
            Guard.range(ability.amplifier, 0, 9, at + ".amplifier");
            Guard.range(ability.count, 1, 8, at + ".count");
            Guard.range(ability.max, 1, 32, at + ".max");
            Guard.range(ability.amount, 0, 1024, at + ".amount");
            Guard.require(List.of("arrow", "fireball").contains(ability.projectile), at + ".projectile");
            if (ability.type.equals("effect")) {
                Guard.require(Definitions.identifier(ability.effect), at + ": \"effect\" needs an effect id");
            }
            if (ability.type.equals("summon")) {
                Guard.require(Definitions.identifier(ability.summon), at + ": \"summon\" needs an id");
            }
        }
    }

    private void validateEquipment(Map<String, Stack> worn, String where) throws IOException {
        Guard.require(worn != null, id + ": " + where);
        for (var entry : worn.entrySet()) {
            Guard.require(SLOTS.contains(entry.getKey()), id + ": " + where + " knows " + SLOTS + ", not " + entry.getKey());
            validate(entry.getValue(), where + "." + entry.getKey());
        }
    }

    private void validate(Stack stack, String where) throws IOException {
        Guard.require(stack != null && (stack.item != null || stack.definition != null),
                id + ": \"" + where + "\" needs an \"item\" or a \"definition\"");
        Guard.require(stack.item == null || Definitions.identifier(stack.item), id + ": " + where + ".item");
        Guard.range(stack.count, 1, 99, id + ": " + where + ".count");
    }
}
