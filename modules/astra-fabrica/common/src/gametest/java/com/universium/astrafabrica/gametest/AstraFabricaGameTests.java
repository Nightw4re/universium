package com.universium.astrafabrica.gametest;

import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import com.universium.astrafabrica.drill.Drill;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import com.universium.astrafabrica.motion.Movable;
import com.universium.astrafabrica.motion.Selection;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** What the blocks do standing in the world, with no other mod of the family there. */
public final class AstraFabricaGameTests {
    private static final Map<String, Consumer<GameTestHelper>> BODIES = new LinkedHashMap<>();

    static {
        BODIES.put("air_is_held_by_rooms_and_shields", AstraFabricaGameTests::air);
        BODIES.put("a_biome_can_be_airless_and_cold", AstraFabricaGameTests::climate);
        BODIES.put("an_air_holder_draws_on_an_energy_interface", AstraFabricaGameTests::drawn);
        BODIES.put("a_cable_only_fills_an_energy_interface", AstraFabricaGameTests::cabled);
        BODIES.put("the_creative_source_fills_what_takes_power", AstraFabricaGameTests::feeds);
        BODIES.put("the_settings_of_astra_navis_are_taken_over", AstraFabricaGameTests::takeover);
        BODIES.put("the_drill_picks_the_blocks_of_a_controller", AstraFabricaGameTests::picks);
        BODIES.put("the_blocks_can_be_crafted", AstraFabricaGameTests::recipes);
        BODIES.put("what_was_of_astra_navis_is_found_under_its_old_id", AstraFabricaGameTests::oldIds);
    }

    /** Off where the loader knows no aliases and moves old ids only as it reads a saved world (Forge). */
    public static boolean aliases = true;

    /** Reaches a block the way cables of the loader do; each loader sets its own. */
    public interface Cable {
        /** What a side takes of {@code amount}. Without {@code commit} the cable only asks, or takes it back. */
        long push(ServerLevel level, BlockPos pos, Direction side, int amount, boolean commit);

        long pull(ServerLevel level, BlockPos pos, Direction side, int amount);
    }

    public static Cable cable;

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
                .thenExecute(() -> {
                    check(helper, store.stored() < EnergyInterfaceBlockEntity.CAPACITY,
                            "the shield drew on it: " + store.stored());
                    check(helper, Breathing.of(level.getServer()).holds(level, port.above()), "the shield holds air");
                    level.setBlockAndUpdate(port.above(), Blocks.AIR.defaultBlockState());
                })
                .thenWaitUntil(() -> {
                    ServerLevel any = helper.getLevel();
                    check(helper, !Breathing.of(any.getServer()).holds(any, port.above()), "a broken shield is forgotten");
                })
                .thenSucceed();
    }

    private static void cabled(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 50, 0));
        level.setBlockAndUpdate(at, module("energy_interface", Direction.UP));
        EnergyInterfaceBlockEntity store = (EnergyInterfaceBlockEntity) level.getBlockEntity(at);
        for (Direction side : Direction.values()) {
            check(helper, cable.push(level, at, side, 100, true) == 100, "takes power on " + side);
        }
        check(helper, store.stored() == 600, "kept: " + store.stored());
        check(helper, cable.push(level, at, Direction.UP, 100, false) == 100, "would take it");
        check(helper, store.stored() == 600, "but nothing without a commit: " + store.stored());
        check(helper, cable.pull(level, at, Direction.UP, 100) == 0 && store.stored() == 600, "gives nothing back");
        long rest = EnergyInterfaceBlockEntity.CAPACITY - 600;
        check(helper, cable.push(level, at, Direction.UP, 1_000_000, true) == rest, "takes what fits");
        check(helper, cable.push(level, at, Direction.UP, 1, true) == 0, "full");
        helper.succeed();
    }

    private static void feeds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 60, 0));
        level.setBlockAndUpdate(at, module("energy_interface", Direction.UP));
        level.setBlockAndUpdate(at.east(), module("creative_energy_source", Direction.UP));
        EnergyInterfaceBlockEntity store = (EnergyInterfaceBlockEntity) level.getBlockEntity(at);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> check(helper, store.stored() == EnergyInterfaceBlockEntity.CAPACITY,
                        "filled: " + store.stored()))
                .thenSucceed();
    }

    /** All in one tick, so that tests that use the file at the same time do not see it. */
    private static void takeover(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Breathing breathing = Breathing.of(level.getServer());
        Path config = level.getServer().getServerDirectory().resolve("config");
        Path file = config.resolve("astrafabrica.json");
        Path old = config.resolve("astranavis.json");
        BlockPos at = helper.absolutePos(BlockPos.ZERO);
        String dimension = level.dimension().identifier().toString();
        String harsh = "{\"dimensions\": {\"" + dimension + "\": {\"air\": false, \"cold\": true}}}";
        String mild = "{\"dimensions\": {\"" + dimension + "\": {\"air\": true, \"cold\": false}}}";
        try {
            breathing.reread();
            String mine = Files.readString(file);
            String theirs = Files.exists(old) ? Files.readString(old) : null;
            try {
                Files.delete(file);
                Files.writeString(old, harsh);
                breathing.reread();
                check(helper, Files.readString(file).equals(harsh), "copied under the new name");
                check(helper, breathing.airless(level, at) && breathing.cold(level, at), "and in force");
                Files.writeString(file, mild);
                breathing.reread();
                check(helper, !breathing.airless(level, at), "a file of its own goes before the old one");
            } finally {
                Files.writeString(file, mine);
                if (theirs == null) {
                    Files.deleteIfExists(old);
                } else {
                    Files.writeString(old, theirs);
                }
                breathing.reread();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        helper.succeed();
    }

    private static void picks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(at, block("motion_controller").defaultBlockState());
        ControllerBlockEntity controller = (ControllerBlockEntity) level.getBlockEntity(at);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer other = helper.makeMockServerPlayerInLevel();
        ItemStack drill = new ItemStack(Content.drill.get());
        owner.setItemInHand(InteractionHand.MAIN_HAND, drill);
        other.setItemInHand(InteractionHand.MAIN_HAND, drill.copy());
        block("motion_controller").setPlacedBy(level, at, level.getBlockState(at), owner, ItemStack.EMPTY);

        use(other, at);
        check(helper, !Selection.chosen(other), "another player cannot choose it");
        use(owner, at);
        check(helper, Selection.chosen(owner), "its owner can");

        BlockPos stone = at.offset(1, 0, 0);
        level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
        use(owner, stone);
        check(helper, controller.group().blocks().equals(Set.of(controller.local(stone))), "a use adds");
        use(owner, stone);
        check(helper, controller.group().blocks().isEmpty(), "and takes out again");

        owner.setShiftKeyDown(true);
        use(owner, stone);
        owner.setShiftKeyDown(false);
        check(helper, controller.group().storage().size() == 1, "sneaking marks where to hide");
        use(owner, stone);
        check(helper, controller.group().blocks().isEmpty(), "which then does not move");
        owner.setShiftKeyDown(true);
        use(owner, stone);
        owner.setShiftKeyDown(false);

        BlockPos tried = at.offset(2, 0, 0);
        level.setBlockAndUpdate(tried.below(), Blocks.STONE.defaultBlockState());
        for (var refused : Map.of("data", Blocks.CHEST, "unbreakable", Blocks.BEDROCK, "fluid", Blocks.WATER,
                "falls", Blocks.SAND, "half", Blocks.OAK_DOOR, "attached", Blocks.TORCH, "forbidden", Blocks.LADDER,
                "controller", block("motion_controller")).entrySet()) {
            level.setBlock(tried, refused.getValue().defaultBlockState(), Block.UPDATE_CLIENTS);
            String why = Movable.refusal(level.getBlockState(tried), level, tried);
            check(helper, refused.getKey().equals(why), refused.getValue() + " is refused as " + why);
            // A use on a controller chooses it instead of adding it.
            if (!refused.getKey().equals("controller")) {
                use(owner, tried);
                check(helper, controller.group().blocks().isEmpty(), "and is not added: " + refused.getKey());
            }
        }
        for (BlockState hangs : List.of(Blocks.COCOA.defaultBlockState(), Blocks.CHORUS_FLOWER.defaultBlockState(),
                Blocks.AZALEA.defaultBlockState(),
                Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.EXTENDED, true))) {
            check(helper, "forbidden".equals(Movable.refusal(hangs, level, tried)), hangs + " is refused");
        }
        for (BlockState allowed : List.of(Blocks.STONE_BUTTON.defaultBlockState(), Blocks.LEVER.defaultBlockState(),
                Blocks.OAK_STAIRS.defaultBlockState(), Blocks.OAK_SLAB.defaultBlockState(),
                Blocks.PISTON.defaultBlockState(), Blocks.OAK_FENCE_GATE.defaultBlockState(),
                Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.OPEN, true))) {
            check(helper, Movable.refusal(allowed, level, tried) == null, allowed + " may move");
        }

        // A box by two corners, with one block in it that cannot move.
        BlockPos from = at.offset(0, 2, 0);
        for (BlockPos pos : BlockPos.betweenClosed(from, from.offset(2, 1, 0))) {
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(from, Blocks.CHEST.defaultBlockState());
        owner.setShiftKeyDown(true);
        drill.getItem().use(level, owner, InteractionHand.MAIN_HAND);
        owner.setShiftKeyDown(false);
        check(helper, Selection.boxes(owner), "sneaking in the air picks boxes");
        use(owner, from);
        use(owner, from.offset(2, 1, 0));
        check(helper, controller.group().blocks().size() == 5, "a box: " + controller.group().blocks().size());

        // Kept when saved and read back, and turned with the controller.
        BlockEntity read = BlockEntity.loadStatic(at, level.getBlockState(at),
                controller.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        check(helper, read instanceof ControllerBlockEntity kept && owner.getUUID().equals(kept.owner())
                && kept.group().blocks().equals(controller.group().blocks())
                && kept.group().storage().equals(controller.group().storage()), "saved");
        BlockPos local = controller.local(stone);
        level.setBlockAndUpdate(at, level.getBlockState(at).rotate(Rotation.CLOCKWISE_90));
        controller = (ControllerBlockEntity) level.getBlockEntity(at);
        check(helper, controller.world(local).equals(at.offset(0, 0, 1)), "turned: " + controller.world(local));
        check(helper, controller.local(controller.world(local)).equals(local), "and back");

        // Turned, the picked blocks count as being to the south, where the box now has to be.
        owner.setShiftKeyDown(true);
        use(owner, from);
        use(owner, from.offset(0, 1, 2));
        owner.setShiftKeyDown(false);
        check(helper, controller.group().blocks().isEmpty(), "taken out where they now count as being");

        var largest = Selection.largest;
        Selection.largest = server -> 5;
        use(owner, from);
        use(owner, from.offset(2, 1, 0));
        check(helper, controller.group().blocks().size() == 5, "a box that fits");
        BlockPos more = from.offset(3, 0, 0);
        level.setBlockAndUpdate(more, Blocks.STONE.defaultBlockState());
        use(owner, more);
        use(owner, more);
        Selection.largest = largest;
        check(helper, controller.group().blocks().size() == 5, "no more than the group may hold");

        use(owner, at);
        check(helper, !Selection.chosen(owner), "a second use lets it go");
        helper.succeed();
    }

    private static void use(ServerPlayer player, BlockPos pos) {
        Drill.onBlock(player, InteractionHand.MAIN_HAND, pos);
    }

    private static void recipes(GameTestHelper helper) {
        for (String name : List.of("energy_interface", "oxygen_generator", "containment_shield", "motion_controller",
                "assembly_drill")) {
            check(helper, helper.getLevel().getServer().getRecipeManager()
                    .byKey(ResourceKey.create(Registries.RECIPE, Content.id(name))).isPresent(), "a recipe of " + name);
        }
        helper.succeed();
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
        Content.ITEMS_FROM_NAVIS.forEach((old, now) -> check(helper,
                BuiltInRegistries.ITEM.getValue(Content.navisId(old)) == BuiltInRegistries.ITEM.getValue(Content.id(now)),
                "item " + old));
        check(helper, BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(Content.navisId("energy_interface"))
                == Content.energyInterface.get(), "the block entity");
        // What a saved world holds is read through codecs, not by asking the registry.
        var registries = helper.getLevel().registryAccess();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        CompoundTag stack = new CompoundTag();
        stack.putString("id", Content.navisId("creative_reactor").toString());
        stack.putInt("count", 3);
        ItemStack kept = ItemStack.CODEC.parse(ops, stack).getOrThrow();
        check(helper, kept.getItem() == block("creative_energy_source").asItem() && kept.getCount() == 3, "a stack");
        CompoundTag saved = new CompoundTag();
        saved.putString("id", Content.navisId("reactor").toString());
        check(helper, BlockState.CODEC.parse(ops, saved).getOrThrow().is(block("energy_interface")), "a placed block");
        CompoundTag entity = new CompoundTag();
        entity.putString("id", Content.navisId("energy_interface").toString());
        entity.putLong("energy", 500);
        BlockEntity loaded = BlockEntity.loadStatic(BlockPos.ZERO, block("energy_interface").defaultBlockState(), entity,
                registries);
        check(helper, loaded instanceof EnergyInterfaceBlockEntity port && port.stored() == 500, "its power");
        helper.succeed();
    }
}
