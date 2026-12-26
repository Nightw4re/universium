package com.universium.astrafabrica.gametest;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.block.AirBlock;
import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import com.universium.astrafabrica.block.FacingBlock;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/** What the blocks do standing in the world, with no other mod of the family there. */
public final class AstraFabricaGameTests {
    private static final Map<String, Consumer<GameTestHelper>> BODIES = new LinkedHashMap<>();

    static {
        BODIES.put("air_is_held_by_rooms_and_shields", AstraFabricaGameTests::air);
        BODIES.put("a_biome_can_be_airless_and_cold", AstraFabricaGameTests::climate);
        BODIES.put("an_air_holder_draws_on_an_energy_interface", AstraFabricaGameTests::drawn);
        BODIES.put("what_was_of_astra_navis_is_found_under_its_old_id", AstraFabricaGameTests::oldIds);
    }

    /** Off where the loader knows no aliases and moves old ids only as it reads a saved world (Forge). */
    public static boolean aliases = true;

    private AstraFabricaGameTests() {
    }

    public static Map<String, Consumer<GameTestHelper>> bodies() {
        return BODIES;
    }

    public static void instances(Holder<TestEnvironmentDefinition<?>> environment,
                                 BiConsumer<Identifier, GameTestInstance> register) {
        BODIES.keySet().forEach(name -> {
            Identifier id = Content.id(name);
            register.accept(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id),
                    new TestData<>(environment, Level.OVERWORLD, Identifier.withDefaultNamespace("empty"), 900, 0,
                            true, Rotation.NONE, false, 1, 1, false, 48)));
        });
    }

    private static void check(GameTestHelper helper, boolean holds, String what) {
        helper.assertTrue(holds, Component.literal(what));
    }

    private static Block block(String name) {
        return BuiltInRegistries.BLOCK.getValue(Content.id(name));
    }

    private static BlockState module(String name, Direction facing) {
        return block(name).defaultBlockState().setValue(FacingBlock.FACING, facing);
    }

    private static ServerLevel vacuum(ServerLevel any, int chunk) {
        ServerLevel level = any.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Content.id("vacuum")));
        for (int x = chunk - 2; x <= chunk + 2; x++) {
            for (int z = -2; z <= 2; z++) {
                level.setChunkForced(x, z, true);
            }
        }
        return level;
    }

    /** A hollow box of stone with a generator in its floor and a reactor under it. */
    private static void room(ServerLevel level, BlockPos generator) {
        for (int x = -3; x <= 3; x++) {
            for (int y = 0; y <= 5; y++) {
                for (int z = -3; z <= 3; z++) {
                    boolean wall = Math.abs(x) == 3 || y == 0 || y == 5 || Math.abs(z) == 3;
                    level.setBlockAndUpdate(generator.offset(x, y, z),
                            wall ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }
        level.setBlockAndUpdate(generator.below(), module("creative_energy_source", Direction.UP));
        level.setBlockAndUpdate(generator, module("oxygen_generator", Direction.UP));
    }

    private static Pig pig(ServerLevel level, double x, double y, double z) {
        Pig pig = new Pig(EntityTypes.PIG, level);
        pig.setPos(x, y, z);
        pig.setNoAi(true);
        pig.setNoGravity(true);
        level.addFreshEntity(pig);
        return pig;
    }

    private static void air(GameTestHelper helper) {
        ServerLevel level = vacuum(helper.getLevel(), 0);
        BlockPos generator = new BlockPos(8, 60, 8);
        room(level, generator);
        BlockPos shield = new BlockPos(30, 60, 8);
        level.setBlockAndUpdate(shield.below(), module("creative_energy_source", Direction.UP));
        level.setBlockAndUpdate(shield, module("containment_shield", Direction.UP));
        Pig inside = pig(level, 9.5, 61, 9.5);
        Pig outside = pig(level, 8.5, 70, 8.5);
        Pig covered = pig(level, 33.5, 61, 8.5);
        Breathing breathing = Breathing.of(level.getServer());
        List<Pig> pigs = List.of(inside, outside, covered);
        float healthy = inside.getHealth();
        helper.onEachTick(() -> pigs.stream().filter(Pig::isAlive).forEach(breathing::breathe));
        float[] then = new float[3];
        helper.startSequence()
                .thenIdle(Breathing.BREATH + 50)
                .thenExecute(() -> {
                    check(helper, inside.getHealth() == healthy, "a sealed room holds air: " + inside.getHealth());
                    check(helper, covered.getHealth() == healthy, "a shield holds air without walls");
                    check(helper, outside.getHealth() < healthy, "no air outside: " + outside.getHealth());
                    // A hole in the wall, and no more power for the shield.
                    level.setBlockAndUpdate(generator.offset(3, 2, 0), Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(shield.below(), Blocks.AIR.defaultBlockState());
                    then[0] = inside.getHealth();
                    then[2] = covered.getHealth();
                })
                .thenIdle(Breathing.BREATH + 100)
                .thenExecute(() -> {
                    check(helper, inside.getHealth() < then[0], "the air leaked: " + inside.getHealth());
                    check(helper, covered.getHealth() < then[2], "the shield is off: " + covered.getHealth());
                    // Under water the ball of air is breathed from as well.
                    level.setBlockAndUpdate(shield.below(), module("creative_energy_source", Direction.UP));
                    for (int x = 2; x <= 4; x++) {
                        for (int y = 0; y <= 3; y++) {
                            for (int z = -1; z <= 1; z++) {
                                level.setBlock(shield.offset(x, y, z), Blocks.WATER.defaultBlockState(),
                                        Block.UPDATE_CLIENTS);
                            }
                        }
                    }
                })
                .thenIdle(AirBlock.PERIOD + 20)
                .thenExecute(() -> {
                    covered.setAirSupply(5);
                    check(helper, covered.isEyeInFluid(FluidTags.WATER), "the pig is under water");
                    breathing.breathe(covered);
                    check(helper, covered.getAirSupply() == covered.getMaxAirSupply(), "it breathes under water");
                    pigs.forEach(Pig::discard);
                })
                .thenSucceed();
    }

    /** The config file gives a biome no air and cold, which a player would run out of and freeze in. */
    private static void climate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        Breathing breathing = Breathing.of(server);
        BlockPos floor = helper.absolutePos(new BlockPos(0, 30, 0));
        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        Pig pig = pig(level, floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5);
        String biome = level.getBiome(floor).unwrapKey().orElseThrow().identifier().toString();
        Path file = server.getServerDirectory().resolve("config").resolve("astrafabrica.json");
        String before;
        try {
            breathing.reread();
            before = Files.readString(file);
            check(helper, !breathing.airless(level, floor) && !breathing.cold(level, floor), "mild by default");
            Files.writeString(file, "{\"dimensions\": {\"" + level.dimension().identifier()
                    + "\": {\"air\": true, \"cold\": false}}, \"biomes\": {\"" + biome
                    + "\": {\"air\": false, \"cold\": true}}}");
            breathing.reread();
            check(helper, breathing.airless(level, floor) && breathing.cold(level, floor), "the biome goes first");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        float healthy = pig.getHealth();
        helper.onEachTick(() -> {
            if (pig.isAlive()) {
                breathing.breathe(pig);
            }
        });
        helper.startSequence()
                .thenIdle(Breathing.BREATH + 50)
                .thenExecute(() -> {
                    check(helper, pig.getAirSupply() == 0, "out of air: " + pig.getAirSupply());
                    check(helper, pig.isFullyFrozen(), "frozen through: " + pig.getTicksFrozen());
                    check(helper, pig.getHealth() < healthy, "and it hurts: " + pig.getHealth());
                    pig.discard();
                    try {
                        Files.writeString(file, before);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    breathing.reread();
                })
                .thenSucceed();
    }

    private static void drawn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos port = helper.absolutePos(new BlockPos(0, 40, 0));
        level.setBlockAndUpdate(port, module("energy_interface", Direction.UP));
        level.setBlockAndUpdate(port.above(), module("containment_shield", Direction.UP));
        EnergyInterfaceBlockEntity store = (EnergyInterfaceBlockEntity) level.getBlockEntity(port);
        check(helper, store.insert(1_000_000) == EnergyInterfaceBlockEntity.CAPACITY, "filled");
        helper.startSequence()
                .thenIdle(AirBlock.PERIOD * 2)
                .thenExecute(() -> check(helper, store.stored() < EnergyInterfaceBlockEntity.CAPACITY,
                        "the shield drew on it: " + store.stored()))
                .thenSucceed();
    }

    private static void oldIds(GameTestHelper helper) {
        if (!aliases) {
            helper.succeed();
            return;
        }
        Content.FROM_NAVIS.forEach((old, now) -> {
            check(helper, BuiltInRegistries.BLOCK.getValue(Content.navisId(old)) == block(now), "block " + old);
            check(helper, BuiltInRegistries.ITEM.getValue(Content.navisId(old)) == block(now).asItem(), "item " + old);
        });
        check(helper, BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(Content.navisId("energy_interface"))
                == Content.energyInterface.get(), "the block entity");
        helper.succeed();
    }
}
