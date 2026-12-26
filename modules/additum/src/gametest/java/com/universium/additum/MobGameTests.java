package com.universium.additum;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Runs the creatures on a game test server, with the examples of the repository as their definitions. */
@Mod(AdditumMod.ID)
public final class MobGameTests {
    private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

    static {
        TESTS.put("examples_load_and_resolve", MobGameTests::examples);
        TESTS.put("a_trader_takes_only_the_named_definition", MobGameTests::trade);
        TESTS.put("a_hostile_mob_hunts_what_it_is_told_to", MobGameTests::hunts);
        TESTS.put("a_boss_changes_phase_and_is_shielded", MobGameTests::phases);
        TESTS.put("a_saved_boss_comes_back_as_it_was", MobGameTests::saved);
        TESTS.put("a_broken_off_fight_starts_over", MobGameTests::reset);
        TESTS.put("summoned_helpers_are_capped", MobGameTests::summons);
        TESTS.put("a_mob_drops_what_its_file_says", MobGameTests::drops);
        TESTS.put("a_mob_without_its_file_is_kept", MobGameTests::orphan);
        TESTS.put("a_hit_trader_still_trades_and_rewards", MobGameTests::hitTrader);
        TESTS.put("natural_places_have_a_floor", MobGameTests::floors);
        TESTS.put("a_summoned_mob_is_of_the_kind_of_its_file", MobGameTests::summonedKind);
        TESTS.put("a_mob_holds_what_its_file_says_and_keeps_it", MobGameTests::equipment);
    }

    public MobGameTests(IEventBus modBus) {
        DeferredRegister<Consumer<GameTestHelper>> functions =
                DeferredRegister.create(Registries.TEST_FUNCTION, AdditumMod.ID);
        TESTS.forEach((name, body) -> functions.register(name, () -> body));
        functions.register(modBus);
        modBus.addListener(RegisterGameTestsEvent.class, event -> {
            var environment = event.registerEnvironment(Identifier.fromNamespaceAndPath(AdditumMod.ID, "mobs"),
                    new TestEnvironmentDefinition.AllOf(List.of()));
            for (String name : TESTS.keySet()) {
                Identifier id = Identifier.fromNamespaceAndPath(AdditumMod.ID, name);
                event.registerTest(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id),
                        new TestData<>(environment, Level.OVERWORLD, Identifier.withDefaultNamespace("empty"),
                                300, 0, true, Rotation.NONE, false, 1, 1, false, 24)));
            }
        });
    }

    static void defineCube() throws IOException {
        add("""
                {"id": "test_cube", "look": {"block": "minecraft:grass_block", "scale": 1.5}}
                """);
    }

    static void define() {
        var mobs = Definitions.local().mobs;
        if (mobs.containsKey("storm_warden")) return;
        try (var files = Files.list(Path.of(System.getProperty("additum.examples"), "entities"))) {
            for (Path file : files.sorted().toList()) add(Files.readString(file));
            add("""
                    {"id": "test_hunter", "hostile": true, "look": {"entity": "minecraft:zombie"},
                     "attributes": {"attack_damage": 4}, "ai": {"attack": "melee", "targets": ["minecraft:pig"]}}
                    """);
            add("""
                    {"id": "test_caller", "hostile": true, "look": {"entity": "minecraft:zombie"},
                     "ai": {"targets": ["minecraft:pig"], "wander": 0},
                     "abilities": [{"type": "summon", "summon": "minecraft:silverfish", "every": 0.5, "count": 3, "max": 4}]}
                    """);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void add(String json) throws IOException {
        MobDef def = new Gson().fromJson(json, MobDef.class);
        def.validate();
        Definitions.local().mobs.put(def.id, def);
    }

    private static AdditumMob spawn(GameTestHelper helper, String id, int x, int z) {
        define();
        keepTicking(helper, x, z);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) helper.setBlock(new BlockPos(x + dx, 0, z + dz), Blocks.STONE);
        }
        Vec3 at = helper.absoluteVec(new Vec3(x + 0.5, 1, z + 0.5));
        AdditumMob mob = Mobs.spawn(helper.getLevel(), id, at, EntitySpawnReason.COMMAND);
        helper.assertTrue(mob != null, id + " did not spawn");
        return mob;
    }

    /** The test area is tiny; what stands beside it must still tick. */
    private static void keepTicking(GameTestHelper helper, int x, int z) {
        for (int dx = -16; dx <= 16; dx += 16) {
            for (int dz = -16; dz <= 16; dz += 16) {
                BlockPos near = helper.absolutePos(new BlockPos(x + dx, 0, z + dz));
                helper.getLevel().setChunkForced(near.getX() >> 4, near.getZ() >> 4, true);
            }
        }
    }

    private static void examples(GameTestHelper helper) {
        define();
        var mobs = Definitions.local().mobs;
        helper.assertTrue(mobs.containsKey("wandering_keeper") && mobs.containsKey("grave_brute"), "examples");
        AdditumMob mob = spawn(helper, "grave_brute", 2, 2);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(mob.look().equals("entity:minecraft:husk"), "look " + mob.look());
            helper.assertTrue(mob.getHealth() == 40 && mob.getMaxHealth() == 40, "health " + mob.getHealth());
            helper.assertTrue(mob.getType() == Mobs.HOSTILE.get(), "the hostile type");
            helper.assertTrue(mob.getBbHeight() > 2.4f, "height " + mob.getBbHeight());
            mob.discard();
            helper.succeed();
        });
    }

    private static void trade(GameTestHelper helper) {
        AdditumMob keeper = spawn(helper, "wandering_keeper", 2, 2);
        helper.runAfterDelay(10, () -> {
            var offers = keeper.getOffers();
            helper.assertTrue(offers.size() == 3, "offers " + offers.size());
            MerchantOffer buysFox = offers.get(1);
            var registries = helper.getLevel().registryAccess();
            ItemStack fox = Stamp.stack(Definitions.local(), "baby_fox", registries);
            ItemStack squid = Stamp.stack(Definitions.local(), "squid", registries);
            helper.assertTrue(buysFox.satisfiedBy(fox, ItemStack.EMPTY), "the fox is taken");
            helper.assertTrue(!buysFox.satisfiedBy(squid, ItemStack.EMPTY), "another companion is not");
            helper.assertTrue(offers.get(0).getResult().get(AdditumMod.DEFINITION.get()).equals("baby_fox"), "sold");
            keeper.discard();
            helper.succeed();
        });
    }

    private static void hunts(GameTestHelper helper) {
        AdditumMob hunter = spawn(helper, "test_hunter", 2, 2);
        var pig = helper.spawn(EntityTypes.PIG, new BlockPos(4, 1, 2));
        // It must not wander off the platform.
        pig.setNoAi(true);
        helper.succeedWhen(() -> helper.assertTrue(pig.getHealth() < pig.getMaxHealth(),
                "target " + hunter.getTarget()));
    }

    private static void phases(GameTestHelper helper) {
        AdditumMob boss = spawn(helper, "storm_warden", 2, 2);
        var level = helper.getLevel();
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(boss.phase() == 0 && boss.getHealth() == 300, "start " + boss.getHealth());
            boss.hurtServer(level, level.damageSources().generic(), 250);
        });
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(boss.phase() == 2, "one blow crosses two phases, not " + boss.phase());
            helper.assertTrue(boss.look().equals("entity:minecraft:wither_skeleton"), "look " + boss.look());
            float health = boss.getHealth();
            boss.hurtServer(level, level.damageSources().generic(), 20);
            helper.assertTrue(boss.getHealth() == health, "shielded while it changes");
            boss.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
            helper.assertTrue(!boss.isAlive(), "/kill gets through");
            boss.discard();
            helper.succeed();
        });
    }

    private static void saved(GameTestHelper helper) {
        AdditumMob boss = spawn(helper, "storm_warden", 2, 2);
        var level = helper.getLevel();
        helper.runAfterDelay(10, () -> boss.hurtServer(level, level.damageSources().generic(), 120));
        helper.runAfterDelay(15, () -> {
            var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            boss.saveWithoutId(out);
            float health = boss.getHealth();
            boss.discard();
            AdditumMob again = Mobs.HOSTILE.get().create(level, EntitySpawnReason.LOAD);
            again.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
            helper.assertTrue(again.definition().equals("storm_warden") && again.phase() == 1,
                    "definition and phase " + again.definition() + " " + again.phase());
            helper.assertTrue(again.getHealth() == health, "health " + again.getHealth() + " was " + health);
            helper.succeed();
        });
    }

    private static void reset(GameTestHelper helper) {
        AdditumMob boss = spawn(helper, "storm_warden", 2, 2);
        var level = helper.getLevel();
        Definitions.local().mobs.get("storm_warden").reset_after = 1;
        // Its first ticks may come late, so each step waits for them.
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(boss.tickCount > 2, "not ticking"))
                .thenExecute(() -> {
                    boss.hurtServer(level, level.damageSources().generic(), 120);
                    helper.assertTrue(boss.getHealth() == 180, "health " + boss.getHealth());
                })
                .thenWaitUntil(() -> helper.assertTrue(boss.phase() == 0 && boss.getHealth() == 300,
                        "phase " + boss.phase() + " health " + boss.getHealth()))
                .thenExecute(boss::discard)
                .thenSucceed();
    }

    private static void summons(GameTestHelper helper) {
        AdditumMob caller = spawn(helper, "test_caller", 2, 2);
        var pig = helper.spawn(EntityTypes.PIG, new BlockPos(4, 1, 2));
        // It must not wander off the platform.
        pig.setNoAi(true);
        pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        pig.setHealth(1000);
        java.util.function.IntSupplier count = () -> helper.getLevel()
                .getEntitiesOfClass(net.minecraft.world.entity.monster.Silverfish.class,
                        caller.getBoundingBox().inflate(16)).size();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(count.getAsInt() >= 4, "summoned " + count.getAsInt()))
                // Longer than it takes to call again.
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(count.getAsInt() == 4, "summoned " + count.getAsInt());
                    caller.discard();
                })
                .thenSucceed();
    }

    private static void drops(GameTestHelper helper) {
        AdditumMob brute = spawn(helper, "grave_brute", 2, 2);
        var level = helper.getLevel();
        helper.runAfterDelay(10, () -> brute.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE));
        helper.succeedWhen(() -> helper.assertItemEntityPresent(Items.BONE, new BlockPos(2, 1, 2), 4));
    }

    private static void hitTrader(GameTestHelper helper) {
        define();
        try {
            if (!Definitions.local().mobs.containsKey("test_farmer")) {
                add("""
                        {"id": "test_farmer", "look": {"entity": "minecraft:villager"}, "ai": {"wander": 0},
                         "trades": [{"buy": {"item": "minecraft:emerald"}, "sell": {"item": "minecraft:bread"},
                                     "uses": 1, "xp": 5}]}
                        """);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        AdditumMob farmer = spawn(helper, "test_farmer", 2, 2);
        var level = helper.getLevel();
        // Not put into the world: a player far off would change what the other tests' mobs do.
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        helper.runAfterDelay(10, () -> farmer.hurtServer(level, level.damageSources().playerAttack(player), 2));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(farmer.getTarget() == null, "turned on " + farmer.getTarget());
            MerchantOffer offer = farmer.getOffers().get(0);
            farmer.notifyTrade(offer);
            helper.assertTrue(offer.isOutOfStock(), "the stock is used up");
            helper.assertTrue(!level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class,
                    farmer.getBoundingBox().inflate(4)).isEmpty(), "experience");
            farmer.discard();
            helper.succeed();
        });
    }

    private static void equipment(GameTestHelper helper) {
        AdditumMob boss = spawn(helper, "storm_warden", 2, 2);
        var level = helper.getLevel();
        var pig = helper.spawn(EntityTypes.PIG, new BlockPos(4, 1, 2));
        pig.setNoAi(true);
        pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        pig.setHealth(1000);
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(boss.getMainHandItem().is(Items.BOW), "holds " + boss.getMainHandItem());
                    boss.setTarget(pig);
                })
                // Only once it ticks does it raise the bow.
                .thenWaitUntil(() -> helper.assertTrue(boss.isAggressive(), "aims the bow"))
                .thenExecute(() -> boss.hurtServer(level, level.damageSources().generic(), 250))
                .thenExecuteAfter(7, () -> {
                    helper.assertTrue(boss.getMainHandItem().is(Items.STONE_SWORD), "holds " + boss.getMainHandItem());
                    // What it holds adds to what the file gives it.
                    double damage = boss.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                    helper.assertTrue(damage > 12, "attack damage " + damage);
                    boss.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
                })
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            boss.getBoundingBox().inflate(8), item -> item.getItem().is(Items.STONE_SWORD)).isEmpty(),
                            "its sword is not dropped");
                    pig.discard();
                    boss.discard();
                })
                .thenSucceed();
    }

    private static void summonedKind(GameTestHelper helper) {
        define();
        keepTicking(helper, 2, 2);
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        }
        var level = helper.getLevel();
        // As /summon does: the command names the type, the data names the file.
        AdditumMob wrong = Mobs.FRIENDLY.get().create(level, EntitySpawnReason.COMMAND);
        wrong.define("grave_brute");
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 1, 2.5));
        wrong.snapTo(at.x, at.y, at.z, 0, 0);
        level.addFreshEntity(wrong);
        var id = wrong.getUUID();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.getEntity(id) instanceof AdditumMob.Hostile,
                        "still " + level.getEntity(id)))
                .thenExecute(() -> {
                    AdditumMob right = (AdditumMob) level.getEntity(id);
                    helper.assertTrue(wrong.isRemoved() && right.definition().equals("grave_brute"), "replaced");
                    helper.assertTrue(right.getHealth() == 40, "health " + right.getHealth());
                    right.discard();
                })
                .thenSucceed();
    }

    private static void floors(GameTestHelper helper) {
        define();
        MobDef brute = Definitions.local().mobs.get("grave_brute");
        var level = helper.getLevel();
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 6, z), Blocks.STONE);
            }
        }
        BlockPos near = helper.absolutePos(new BlockPos(2, 3, 2));
        BlockPos under = Mobs.floor(level, brute, near, true);
        helper.assertTrue(under != null && under.getY() == near.getY() - 2, "under a ceiling " + under);
        BlockPos open = Mobs.floor(level, brute, near, false);
        helper.assertTrue(open != null && open.getY() > near.getY() + 3, "in the open " + open);
        helper.succeed();
    }

    private static void orphan(GameTestHelper helper) {
        define();
        AdditumMob mob = Mobs.FRIENDLY.get().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        mob.define("gone");
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 1, 2.5));
        mob.snapTo(at.x, at.y, at.z, 0, 0);
        mob.setNoGravity(true);
        helper.getLevel().addFreshEntity(mob);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(mob.isAlive() && mob.definition().equals("gone") && mob.look().isEmpty(), "kept");
            var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
            mob.saveWithoutId(out);
            helper.assertTrue(out.buildResult().getStringOr("definition", "").equals("gone"), "saved");
            mob.discard();
            helper.succeed();
        });
    }
}
