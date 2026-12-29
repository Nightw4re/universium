package com.universium.astrafabrica.gametest;

import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.util.ProblemReporter;
import com.universium.astrafabrica.machine.Face;
import com.universium.astrafabrica.api.PlayerProperties;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.item.Item;
import com.universium.astrafabrica.stellar.StellarGeneratorBlockEntity;
import com.universium.astrafabrica.suit.SuitItem;
import com.universium.astrafabrica.suit.Suits;
import net.minecraft.world.entity.EquipmentSlot;
import com.universium.astrafabrica.archive.ArchiveBlockEntity;
import com.universium.astrafabrica.archive.Owner;
import com.universium.astrafabrica.archive.Sharing;
import com.universium.astrafabrica.research.ResearchBlockEntity;
import com.universium.astrafabrica.tech.Technology;
import com.universium.astrafabrica.tech.TechnologyCard;
import com.universium.astrafabrica.machine.MachineRecipe;
import com.universium.astrafabrica.machine.MachineKind;
import java.util.stream.IntStream;
import com.mojang.serialization.JsonOps;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.Fluid;
import com.universium.astrafabrica.fluid.ReservoirBlockEntity;
import com.universium.astrafabrica.fluid.FluidKind;
import com.universium.astrafabrica.fluid.Tanks;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.tags.TagKey;
import com.universium.astrafabrica.block.RegrowingBlock;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import com.universium.astrafabrica.Source;
import com.universium.astrafabrica.Storage;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.item.enchantment.Enchantments;
import java.util.Arrays;
import com.universium.astrafabrica.machine.MachineBlockEntity;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import com.universium.astrafabrica.camo.CamoLooks;
import com.universium.astrafabrica.camo.Camouflage;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import com.universium.astrafabrica.AstraFabrica;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.CraftingInput;
import java.nio.charset.StandardCharsets;
import java.io.InputStreamReader;
import com.google.gson.JsonParser;
import com.google.gson.JsonObject;
import com.universium.astrafabrica.api.Shields;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.core.component.DataComponents;
import com.universium.astrafabrica.turret.Shots;
import com.universium.astrafabrica.turret.Bullet;
import com.universium.astrafabrica.air.Signal;
import com.universium.astrafabrica.screen.ShieldMenu;
import com.universium.astrafabrica.shield.ShieldBlock;
import com.universium.astrafabrica.shield.ShieldBlockEntity;
import com.universium.astrafabrica.shield.Shaping;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import com.universium.astrafabrica.motion.Turret;
import com.universium.astrafabrica.block.AmmoStoreBlockEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Items;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.players.PlayerList;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;
import java.util.Queue;
import com.universium.astrafabrica.api.Movers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.SlabBlock;
import java.util.ArrayList;
import java.util.Optional;
import com.universium.astrafabrica.motion.ControllerMenu;
import com.universium.astrafabrica.motion.View;
import com.universium.astrafabrica.motion.Moving;
import com.universium.astrafabrica.motion.Change;
import com.universium.astrafabrica.motion.MovingBlock;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.StairBlock;
import com.universium.astrafabrica.motion.Journal;
import com.universium.astrafabrica.motion.Motion;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import com.universium.astrafabrica.drill.Drill;
import net.minecraft.world.entity.player.Player;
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
import com.universium.astrafabrica.block.ThermalDynamoBlockEntity;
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
        BODIES.put("a_thermal_dynamo_burns_its_fuel_into_power", AstraFabricaGameTests::burns);
        BODIES.put("the_settings_of_astra_navis_are_taken_over", AstraFabricaGameTests::takeover);
        BODIES.put("the_drill_picks_the_blocks_of_a_controller", AstraFabricaGameTests::picks);
        BODIES.put("a_group_moves_and_comes_back", AstraFabricaGameTests::moves);
        BODIES.put("cannons_in_a_row_fire_as_one", AstraFabricaGameTests::row);
        BODIES.put("a_turret_seats_who_steers_it", AstraFabricaGameTests::seat);
        BODIES.put("an_ammunition_store_can_be_part_of_a_turret", AstraFabricaGameTests::stored);
        BODIES.put("a_shield_takes_its_shape_from_blocks", AstraFabricaGameTests::shaped);
        BODIES.put("a_shield_on_a_turret_is_fed_by_it", AstraFabricaGameTests::carried);
        BODIES.put("an_energy_shield_stops_shots", AstraFabricaGameTests::shield);
        BODIES.put("a_shield_catches_a_skull_shot_close_to_it", AstraFabricaGameTests::skull);
        BODIES.put("a_tagged_block_borrows_a_look", AstraFabricaGameTests::disguises);
        BODIES.put("a_shield_wards_off_spells", AstraFabricaGameTests::spells);
        BODIES.put("redstone_switches_a_shield_and_air", AstraFabricaGameTests::switched);
        BODIES.put("a_shield_pays_by_the_block_and_the_window_shows_it", AstraFabricaGameTests::paid);
        BODIES.put("a_shield_keeps_off_a_blast", AstraFabricaGameTests::blast);
        BODIES.put("cards_raise_what_a_shield_takes_in", AstraFabricaGameTests::cards);
        BODIES.put("a_shield_can_keep_entities_out", AstraFabricaGameTests::kept);
        BODIES.put("the_drill_runs_on_energy", AstraFabricaGameTests::drillEnergy);
        BODIES.put("the_drill_shows_what_is_disguised", AstraFabricaGameTests::drillReveals);
        BODIES.put("a_bullet_hurts_as_its_metal_says", AstraFabricaGameTests::bullets);
        BODIES.put("a_turret_shoots_where_it_is_looked", AstraFabricaGameTests::turret);
        BODIES.put("a_movement_cut_by_a_crash_is_repaired", AstraFabricaGameTests::repaired);
        BODIES.put("a_saved_movement_is_not_replayed", AstraFabricaGameTests::old);
        BODIES.put("a_group_moves_a_hundred_times", AstraFabricaGameTests::hundred);
        BODIES.put("a_carried_lamp_hears_of_its_new_place", AstraFabricaGameTests::lamp);
        BODIES.put("a_group_takes_its_time_and_can_turn_back", AstraFabricaGameTests::onTheWay);
        BODIES.put("a_held_place_traps_nobody", AstraFabricaGameTests::traps);
        BODIES.put("a_copied_controller_makes_no_blocks", AstraFabricaGameTests::copied);
        BODIES.put("the_latest_movement_of_a_place_counts", AstraFabricaGameTests::latest);
        BODIES.put("a_door_hides_in_the_floor_and_returns", AstraFabricaGameTests::hides);
        BODIES.put("an_open_door_survives_crashes", AstraFabricaGameTests::hiddenCrash);
        BODIES.put("a_crash_after_breaking_an_open_controller_loses_nothing", AstraFabricaGameTests::brokenCrash);
        BODIES.put("a_crash_on_the_way_into_a_floor_can_be_closed", AstraFabricaGameTests::hidingCrash);
        BODIES.put("a_broken_controller_gives_back_what_it_holds", AstraFabricaGameTests::broken);
        BODIES.put("a_door_waits_for_its_floor_and_its_way", AstraFabricaGameTests::waitsForFloor);
        BODIES.put("a_copy_of_an_open_controller_makes_nothing", AstraFabricaGameTests::openCopy);
        BODIES.put("only_what_was_marked_gives_way", AstraFabricaGameTests::replaces);
        BODIES.put("the_largest_group_fits_what_clients_are_told", AstraFabricaGameTests::fits);
        BODIES.put("a_double_door_opens_both_halves", AstraFabricaGameTests::doubleDoor);
        BODIES.put("groups_follow_one_another_and_close_in_turn", AstraFabricaGameTests::inTurn);
        BODIES.put("groups_move_all_or_not_at_all", AstraFabricaGameTests::allOrNone);
        BODIES.put("groups_keep_together_through_a_crash_and_a_breaking", AstraFabricaGameTests::groupsCut);
        BODIES.put("a_save_of_one_group_loads", AstraFabricaGameTests::oneGroupSave);
        BODIES.put("the_drill_goes_from_group_to_group", AstraFabricaGameTests::nextGroup);
        BODIES.put("a_telescope_slides_into_one_row_and_back", AstraFabricaGameTests::telescope);
        BODIES.put("a_telescope_of_thick_slats_and_gaps", AstraFabricaGameTests::slats);
        BODIES.put("a_telescope_lets_go_of_buttons_and_stays_clear", AstraFabricaGameTests::telescopeButton);
        BODIES.put("a_telescope_goes_into_a_floor", AstraFabricaGameTests::telescopeFloor);
        BODIES.put("a_telescope_survives_crashes_and_breakings", AstraFabricaGameTests::telescopeCut);
        BODIES.put("a_wing_turns_in_its_frame_and_back", AstraFabricaGameTests::wing);
        BODIES.put("a_wing_turns_with_its_controller", AstraFabricaGameTests::turnedWing);
        BODIES.put("the_settings_change_a_controller", AstraFabricaGameTests::settings);
        BODIES.put("a_held_group_is_open_while_signalled", AstraFabricaGameTests::held);
        BODIES.put("other_mods_open_and_close_and_ask", AstraFabricaGameTests::api);
        BODIES.put("claimed_land_stays_as_it_is", AstraFabricaGameTests::claims);
        BODIES.put("asking_claims_leaves_the_owner_theirs", AstraFabricaGameTests::claimsKeepAdvancements);
        BODIES.put("a_command_drops_a_waiting_retry", AstraFabricaGameTests::retry);
        BODIES.put("a_preview_changes_nothing", AstraFabricaGameTests::preview);
        BODIES.put("a_group_spins_while_signalled", AstraFabricaGameTests::spinning);
        BODIES.put("a_door_and_a_spinner_share_a_controller", AstraFabricaGameTests::spinningBeside);
        BODIES.put("a_group_mined_away_can_still_be_closed", AstraFabricaGameTests::minedAway);
        BODIES.put("wings_turn_halfway_round_and_mirrored", AstraFabricaGameTests::wings);
        BODIES.put("a_turn_stops_at_what_is_in_its_way", AstraFabricaGameTests::turnBlocked);
        BODIES.put("a_turn_survives_crashes_and_breakings", AstraFabricaGameTests::turnCut);
        BODIES.put("a_ramp_turns_about_a_level_axis", AstraFabricaGameTests::ramp);
        BODIES.put("the_blocks_can_be_crafted", AstraFabricaGameTests::recipes);
        BODIES.put("a_press_works_one_batch_at_a_time", AstraFabricaGameTests::pressing);
        BODIES.put("a_processor_makes_fluids_from_fluids", AstraFabricaGameTests::processing);
        BODIES.put("a_mined_reservoir_keeps_its_fluid", AstraFabricaGameTests::reservoir);
        BODIES.put("the_fabricator_needs_the_card_only_to_start", AstraFabricaGameTests::fabricating);
        BODIES.put("a_scanner_writes_a_card_and_keeps_the_template", AstraFabricaGameTests::scanning);
        BODIES.put("an_experiment_is_drawn_once_and_kept", AstraFabricaGameTests::research);
        BODIES.put("an_archive_serves_machines_through_repeaters", AstraFabricaGameTests::archive);
        BODIES.put("suits_give_air_and_warmth", AstraFabricaGameTests::suits);
        BODIES.put("pipes_go_by_the_sides_and_the_lock", AstraFabricaGameTests::pipes);
        BODIES.put("an_energy_interface_passes_by_its_sides", AstraFabricaGameTests::ways);
        BODIES.put("a_rule_asks_for_a_property", AstraFabricaGameTests::properties);
        BODIES.put("two_fabricators_work_from_one_archived_card", AstraFabricaGameTests::parallel);
        BODIES.put("a_laboratory_makes_a_prototype", AstraFabricaGameTests::prototypes);
        BODIES.put("a_stellar_generator_burns_a_bucket", AstraFabricaGameTests::stellar);
        BODIES.put("the_ores_grow_and_drop_their_raw_metal", AstraFabricaGameTests::ores);
        BODIES.put("the_sources_grow_and_give_their_material", AstraFabricaGameTests::sources);
        BODIES.put("a_picked_bulb_gives_again_later", AstraFabricaGameTests::regrowing);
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

    /** Reaches the items and fluids of a block the way pipes of the loader do; each loader sets its own. */
    public interface Pipe {
        /** How many of the stack a side takes. Without {@code commit} the pipe only asks, or takes it back. */
        int put(ServerLevel level, BlockPos pos, Direction side, ItemStack stack, boolean commit);

        int take(ServerLevel level, BlockPos pos, Direction side, Item item, int most);

        /** How many of the loader's units of fluid make a thousandth of a bucket. */
        long units();

        long fill(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long units, boolean commit);

        long drain(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long units);
    }

    public static Pipe pipe;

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

    private static void disguises(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos plain = at.east(2);
        level.setBlockAndUpdate(at, block("motion_receiver").defaultBlockState());
        level.setBlockAndUpdate(plain, Blocks.STONE.defaultBlockState());
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 2.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOOKSHELF, 3));
        check(helper, Camouflage.onBlock(player, InteractionHand.MAIN_HAND, plain) == null,
                "a block without the tag takes a block placed on it as ever");
        check(helper, Camouflage.onBlock(player, InteractionHand.MAIN_HAND, at) != null
                && Camouflage.look(level, at) == Blocks.BOOKSHELF.defaultBlockState(), "the look is borrowed");
        check(helper, level.getBlockState(at).is(block("motion_receiver"))
                && player.getMainHandItem().getCount() == 3, "and nothing else changes or is used up");
        check(helper, Movable.refusal(level.getBlockState(at), level, at) == null,
                "a disguised block can still be picked, as a turret moves none");
        check(helper, Camouflage.reread(level).get(at.asLong()).look() == Blocks.BOOKSHELF.defaultBlockState(),
                "the look is saved");
        var sent = new CamoLooks(List.copyOf(Camouflage.reread(level).values()));
        var buffer = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
        CamoLooks.CODEC.encode(buffer, sent);
        check(helper, CamoLooks.CODEC.decode(buffer).equals(sent), "and told to players as it is");
        BlockPos control = at.north(3);
        level.setBlockAndUpdate(control, block("motion_controller").defaultBlockState());
        ControllerBlockEntity controller = (ControllerBlockEntity) level.getBlockEntity(control);
        controller.group().blocks().add(controller.local(at));
        controller.moves(Direction.UP, 1);
        check(helper, "disguised".equals(Motion.move(level, controller))
                && level.getBlockState(at).is(block("motion_receiver")), "a disguised block is not moved");
        player.setShiftKeyDown(true);
        check(helper, Camouflage.onBlock(player, InteractionHand.MAIN_HAND, at) == null,
                "sneaking with a block places it");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        Camouflage.onBlock(player, InteractionHand.MAIN_HAND, at);
        check(helper, Camouflage.look(level, at) == null, "sneaking with empty hands takes it off");
        player.setShiftKeyDown(false);
        check(helper, !Camouflage.set(level, plain, Blocks.BOOKSHELF.defaultBlockState()), "only tagged blocks");
        check(helper, !Camouflage.lends(Blocks.OAK_STAIRS.defaultBlockState())
                && Camouflage.lends(Blocks.GLASS.defaultBlockState()), "only full blocks lend their look");
        Camouflage.set(level, at, Blocks.GLASS.defaultBlockState());
        level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        helper.runAfterDelay(2, () -> {
            level.setBlockAndUpdate(at, block("motion_receiver").defaultBlockState());
            check(helper, Camouflage.look(level, at) == null, "a look goes with its block");
            helper.succeed();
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

    private static void burns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 70, 0));
        level.setBlockAndUpdate(at, module("thermal_dynamo", Direction.UP));
        ThermalDynamoBlockEntity dynamo = (ThermalDynamoBlockEntity) level.getBlockEntity(at);
        ItemStack coal = new ItemStack(Items.COAL, 3);
        dynamo.feed(coal);
        check(helper, coal.isEmpty() && dynamo.getItem(0).getCount() == 3, "takes the fuel");
        check(helper, !dynamo.canPlaceItem(0, new ItemStack(Items.STONE)), "and nothing that does not burn");
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> {
                    check(helper, dynamo.getItem(0).getCount() == 2, "one is burning: " + dynamo.getItem(0));
                    check(helper, dynamo.stored() >= 18 * ThermalDynamoBlockEntity.RATE
                            && dynamo.stored() <= 22 * ThermalDynamoBlockEntity.RATE, "40 a tick: " + dynamo.stored());
                    level.setBlockAndUpdate(at.east(), module("energy_interface", Direction.UP));
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    EnergyInterfaceBlockEntity port = (EnergyInterfaceBlockEntity) level.getBlockEntity(at.east());
                    check(helper, port.stored() > 0 && dynamo.stored() == 0, "handed on: " + port.stored());
                })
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
        check(helper, controller.group().marks().size() == 1, "sneaking marks where to hide");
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
        for (Block guarded : List.of(Blocks.REINFORCED_DEEPSLATE, Blocks.END_PORTAL_FRAME, Blocks.BARRIER)) {
            level.setBlock(tried, guarded.defaultBlockState(), Block.UPDATE_CLIENTS);
            check(helper, "unbreakable".equals(Movable.refusal(level.getBlockState(tried), level, tried)),
                    guarded + " stays where it is");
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
        check(helper, controller.group().blocks().isEmpty(), "a box that stands apart is not picked");
        // A receiver beside it holds what it touches, and what leads from there.
        level.setBlockAndUpdate(from.offset(1, -1, 0), block("motion_receiver").defaultBlockState());
        use(owner, from);
        use(owner, from.offset(2, 1, 0));
        check(helper, controller.group().blocks().size() == 5, "a box: " + controller.group().blocks().size());

        // Kept when saved and read back, and turned with the controller.
        BlockEntity read = BlockEntity.loadStatic(at, level.getBlockState(at),
                controller.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        check(helper, read instanceof ControllerBlockEntity kept && owner.getUUID().equals(kept.owner())
                && kept.group().blocks().equals(controller.group().blocks())
                && kept.group().marks().equals(controller.group().marks()), "saved");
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

    /** A controller at {@code at} whose group is the blocks given, going {@code way} by {@code distance}. */
    private static void turret(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 260, 1));
        BlockPos pivot = at.east(3);
        BlockPos gun = pivot.above();
        level.setBlockAndUpdate(pivot, Blocks.IRON_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(gun, module("arrow_cannon", Direction.EAST));
        ControllerBlockEntity controller = controller(level, at, Direction.DOWN, 1, pivot, gun);
        controller.kind(ControllerBlockEntity.Kind.AIM);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ServerPlayer other = helper.makeMockServerPlayerInLevel();
        player.snapTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
        check(helper, "no_hinge".equals(Turret.take(level, player, controller)), "needs a hinge");
        controller.group().marks().put(controller.local(pivot), level.getBlockState(pivot));
        level.setBlockAndUpdate(at.below(), block("ammunition_store").defaultBlockState());
        AmmoStoreBlockEntity store = (AmmoStoreBlockEntity) level.getBlockEntity(at.below());
        check(helper, Turret.take(level, player, controller) == null && controller.busy()
                && player.getUUID().equals(controller.pilot()), "taken");
        check(helper, "busy".equals(Turret.take(level, other, controller)), "by one at a time");
        var view = com.universium.astrafabrica.motion.View.of(null, null, Turret.aimed(level, controller));
        check(helper, view.spins().getFirst().pilot().isPresent() && view.spins().getFirst().rest() == 270,
                "drawn after whoever steers it, from the east");
        var read = (ControllerBlockEntity) BlockEntity.loadStatic(at, level.getBlockState(at),
                controller.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        check(helper, read.pilot() == null, "nobody steers a loaded one");
        // To the north, level; nothing in the store yet.
        player.setYRot(180);
        player.setXRot(0);
        check(helper, Turret.fire(level, player, controller) == 0, "no ammunition, no shot");
        store.setItem(0, new ItemStack(Content.ironBullet.get(), 5));
        check(helper, Turret.fire(level, player, controller) == 0 && store.getItem(0).getCount() == 5,
                "no power, no shot");
        level.setBlockAndUpdate(at.south(), block("creative_energy_source").defaultBlockState());
        level.setBlockAndUpdate(gun.north(), Blocks.STONE.defaultBlockState());
        check(helper, Turret.fire(level, player, controller) == 0 && store.getItem(0).getCount() == 5,
                "not into a wall at the muzzle");
        level.setBlockAndUpdate(gun.north(), Blocks.AIR.defaultBlockState());
        AABB around = new AABB(pivot).inflate(30);
        check(helper, Turret.fire(level, player, controller) == 1 && store.getItem(0).getCount() == 4, "shoots");
        var arrows = level.getEntitiesOfClass(Bullet.class, around);
        check(helper, arrows.size() == 1 && arrows.getFirst().getDeltaMovement().z < -2
                && Math.abs(arrows.getFirst().getDeltaMovement().x) < 0.1
                && arrows.getFirst().getOwner() == player, "where it is looked, owned by who fired");
        arrows.forEach(arrow -> arrow.discard());
        // Back through where the barrel stands at rest: the shot starts beyond its own blocks.
        player.setYRot(90);
        check(helper, Turret.fire(level, player, controller) == 1, "past itself");
        level.getEntitiesOfClass(Bullet.class, around).forEach(arrow -> arrow.discard());
        // Space fires, not faster than once a second; Shift lets go.
        player.setLastClientInput(new Input(false, false, false, false, true, false, false));
        helper.runAfterDelay(10, () -> {
            check(helper, store.getItem(0).getCount() == 2, "one shot so far " + store.getItem(0).getCount());
        });
        helper.runAfterDelay(30, () -> {
            check(helper, store.getItem(0).getCount() == 1, "and another " + store.getItem(0).getCount());
            player.setLastClientInput(new Input(false, false, false, false, false, true, false));
        });
        helper.runAfterDelay(33, () -> {
            check(helper, controller.pilot() == null && !controller.busy(), "let go");
            level.getEntitiesOfClass(Bullet.class, around).forEach(arrow -> arrow.discard());
            helper.succeed();
        });
    }

    /** Two rows of two cannons: each fires once, from its front, twice as strong, and the shots fly on. */
    private static void row(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 64, 1));
        BlockPos left = at.offset(2, 2, 0);
        List<BlockPos> guns = List.of(left, left.south(), left.east(2), left.east(2).south());
        for (BlockPos pos : guns) {
            level.setBlockAndUpdate(pos, module("cannon", Direction.NORTH));
        }
        ControllerBlockEntity controller = controller(level, at, Direction.DOWN, 1, guns.toArray(BlockPos[]::new));
        controller.kind(ControllerBlockEntity.Kind.AIM);
        controller.group().marks().put(controller.local(left), level.getBlockState(left));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.snapTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 1.5);
        level.setBlockAndUpdate(at.below(), block("ammunition_store").defaultBlockState());
        AmmoStoreBlockEntity store = (AmmoStoreBlockEntity) level.getBlockEntity(at.below());
        store.setItem(0, new ItemStack(Items.FIREWORK_ROCKET, 64));
        level.setBlockAndUpdate(at.south(), block("creative_energy_source").defaultBlockState());
        check(helper, Turret.take(level, player, controller) == null, "taken");
        // Chunks only just forced do not tick at once.
        entities(level, at);
        helper.runAfterDelay(20, () -> {
            AABB around = new AABB(at).inflate(40);
            player.setYRot(150);
            player.setXRot(-10);
            int shots = Turret.fire(level, player, controller);
            var balls = level.getEntitiesOfClass(LargeFireball.class, around);
            check(helper, shots == 2 && balls.size() == 2 && store.getItem(0).getCount() == 60,
                    "one shot a row, all its rockets " + shots + " " + store.getItem(0).getCount());
            Vec3 from = Vec3.atCenterOf(left);
            helper.runAfterDelay(8, () -> {
                check(helper, balls.stream().allMatch(ball -> !ball.isRemoved() && ball.position().distanceTo(from) > 1.8),
                        "they fly on " + balls.stream().map(ball -> ball.isRemoved() + " "
                                + ball.position().distanceTo(from)).toList());
                balls.forEach(ball -> ball.discard());
                helper.succeed();
            });
        });
    }

    /** A controller that touches its turret seats the pilot and lets them off where they got in. */
    private static void seat(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 120, 1));
        BlockPos pivot = at.north();
        level.setBlockAndUpdate(pivot, Blocks.IRON_BLOCK.defaultBlockState());
        ControllerBlockEntity controller = controller(level, at, Direction.DOWN, 1, pivot);
        controller.kind(ControllerBlockEntity.Kind.AIM);
        controller.group().marks().put(controller.local(pivot), level.getBlockState(pivot));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 2.5);
        Vec3 before = player.position();
        check(helper, Turret.take(level, player, controller) == null && player.getVehicle() != null, "seated");
        Entity stand = player.getVehicle();
        check(helper, level.getBlockState(at).getValue(com.universium.astrafabrica.motion.ControllerBlock.MANNED),
                "the controller is taken along");
        helper.runAfterDelay(3, () -> {
            check(helper, controller.pilot() != null && player.getVehicle() == stand, "stays seated");
            double south = stand.getZ();
            player.setYRot(0);
            helper.runAfterDelay(3, () -> {
                check(helper, stand.getZ() < south - 1, "turned about the pivot " + south + " " + stand.getZ());
                player.setLastClientInput(new Input(false, false, false, false, false, true, false));
                helper.runAfterDelay(3, () -> {
                    check(helper, controller.pilot() == null && player.getVehicle() == null && stand.isRemoved()
                            && player.position().distanceTo(before) < 0.5, "off, where they got in from");
                    check(helper, !level.getBlockState(at)
                            .getValue(com.universium.astrafabrica.motion.ControllerBlock.MANNED), "as before");
                    helper.succeed();
                });
            });
        });
    }

    /** A shield among the blocks of a turret, with power only beside the controller. */
    private static void carried(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 140, 1));
        BlockPos pivot = at.north();
        BlockPos emitter = pivot.above();
        level.setBlockAndUpdate(pivot, Blocks.IRON_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(emitter, block("energy_shield").defaultBlockState()
                .setValue(com.universium.astrafabrica.shield.ShieldBlock.RADIUS, 3));
        ControllerBlockEntity controller = controller(level, at, Direction.DOWN, 1, pivot, emitter);
        controller.kind(ControllerBlockEntity.Kind.AIM);
        controller.group().marks().put(controller.local(pivot), level.getBlockState(pivot));
        level.setBlockAndUpdate(at.south(), block("creative_energy_source").defaultBlockState());
        entities(level, at);
        Vec3 middle = Vec3.atCenterOf(emitter);
        ShieldBlockEntity carriedOne = (ShieldBlockEntity) level.getBlockEntity(emitter);
        carriedOne.cards().setItem(0, new ItemStack(Content.capacityCard.get()));
        helper.runAfterDelay(20, () -> {
            check(helper, Turret.mounted(level, emitter) != null, "part of the turret");
            check(helper, level.getBlockEntity(emitter) == carriedOne && !carriedOne.cards().getItem(0).isEmpty()
                    && level.getEntitiesOfClass(ItemEntity.class, new AABB(emitter).inflate(4)).isEmpty(),
                    "its card is in it and nowhere else");
            charge(level, emitter, 2000);
            Arrow coming = new Arrow(level, middle.x + 4, middle.y + 1, middle.z, new ItemStack(Items.ARROW), null);
            coming.setNoGravity(true);
            coming.setDeltaMovement(-1.5, 0, 0);
            level.addFreshEntity(coming);
            helper.runAfterDelay(6, () -> {
                check(helper, coming.isRemoved(), "fed from the controller, it stops shots");
                ShieldMenu window = new ShieldMenu(1, helper.makeMockServerPlayerInLevel().getInventory(), level,
                        emitter, level.getBlockState(emitter).getBlock());
                window.broadcastChanges();
                check(helper, window.get(ShieldMenu.ENDLESS) == 1, "its window shows what feeds the controller");
                helper.succeed();
            });
        });
    }

    /** Keeps what flies about a place ticking: a test may stand at the edge of the chunks that do. */
    private static void entities(ServerLevel level, BlockPos at) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, true);
            }
        }
    }

    /** A wall of glass with a hole, taken as the shape; it keeps the shape when broken and rests after running out. */
    private static void shaped(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 160, 1));
        level.setBlockAndUpdate(at, block("energy_shield").defaultBlockState());
        BlockPos source = at.below();
        level.setBlockAndUpdate(source, block("creative_energy_source").defaultBlockState());
        entities(level, at);
        BlockPos wall = at.east(3);
        List<BlockPos> glass = List.of(wall, wall.above().south(), wall.above(2));
        glass.forEach(pos -> level.setBlockAndUpdate(pos, Blocks.GLASS.defaultBlockState()));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        // As a player does it, with a controller still chosen: sneaking and the drill on the emitter, then a block.
        BlockPos other = at.north(3);
        controller(level, other, Direction.DOWN, 1).own(player.getUUID());
        player.snapTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 1.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Content.drill.get()));
        Drill.onBlock(player, InteractionHand.MAIN_HAND, other);
        player.setShiftKeyDown(true);
        Drill.onBlock(player, InteractionHand.MAIN_HAND, at);
        player.setShiftKeyDown(false);
        Drill.onBlock(player, InteractionHand.MAIN_HAND, wall);
        ShieldBlockEntity emitter = (ShieldBlockEntity) level.getBlockEntity(at);
        check(helper, emitter.shape().size() == 3 && glass.stream().allMatch(pos -> level.getBlockState(pos).isAir()),
                "what touches by a corner too " + emitter.shape().size());
        // Broken and put back, it is what it was.
        level.destroyBlock(at, true);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2));
        check(helper, drops.size() == 1, "drops itself " + drops.size());
        ItemStack kept = drops.getFirst().getItem();
        drops.getFirst().discard();
        level.setBlockAndUpdate(at, block("energy_shield").defaultBlockState());
        emitter = (ShieldBlockEntity) level.getBlockEntity(at);
        check(helper, emitter.shape().isEmpty(), "a new one has no shape");
        emitter.applyComponentsFromItemStack(kept);
        check(helper, emitter.shape().size() == 3, "the shape came with the item " + emitter.shape().size());
        java.util.function.BiFunction<Double, Double, Arrow> arrow = (y, z) -> {
            Arrow made = new Arrow(level, wall.getX() + 2.0, y, z, new ItemStack(Items.ARROW), null);
            made.setNoGravity(true);
            made.setDeltaMovement(-1.5, 0, 0);
            level.addFreshEntity(made);
            return made;
        };
        helper.runAfterDelay(20, () -> {
            charge(level, at, 2000);
            Arrow onto = arrow.apply(wall.getY() + 0.5, wall.getZ() + 0.5);
            Arrow through = arrow.apply(wall.getY() + 1.5, wall.getZ() + 0.5);
            helper.runAfterDelay(4, () -> {
                check(helper, onto.isRemoved(), "stopped by a block of the shape");
                check(helper, !through.isRemoved(), "a gap stays a gap");
                through.discard();
                level.setBlockAndUpdate(source, Blocks.AIR.defaultBlockState());
                helper.runAfterDelay(45, () -> {
                    level.setBlockAndUpdate(source, block("creative_energy_source").defaultBlockState());
                    helper.runAfterDelay(5, () -> {
                        Arrow late = arrow.apply(wall.getY() + 0.5, wall.getZ() + 0.5);
                        helper.runAfterDelay(4, () -> {
                            check(helper, !late.isRemoved(), "down for a while after it ran out");
                            late.discard();
                            Shaping.choose(level, player, at);
                            check(helper, glass.stream().allMatch(pos -> level.getBlockState(pos).is(Blocks.GLASS)),
                                    "and gives the blocks back");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** A store two blocks away from the controller, picked with the drill into the turret, feeds it. */
    private static void stored(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 180, 1));
        BlockPos pivot = at.north();
        BlockPos gun = pivot.above();
        BlockPos box = pivot.north();
        level.setBlockAndUpdate(pivot, Blocks.IRON_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(gun, module("arrow_cannon", Direction.NORTH));
        level.setBlockAndUpdate(box, block("ammunition_store").defaultBlockState());
        level.setBlockAndUpdate(at.south(), block("creative_energy_source").defaultBlockState());
        ControllerBlockEntity controller = controller(level, at, Direction.DOWN, 1, pivot, gun);
        controller.kind(ControllerBlockEntity.Kind.AIM);
        controller.group().marks().put(controller.local(pivot), level.getBlockState(pivot));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.snapTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 1.5);
        controller.own(player.getUUID());
        Selection.choose(level, player, at);
        Selection.block(level, player, box);
        check(helper, controller.group().blocks().contains(controller.local(box)), "the drill takes the store");
        AmmoStoreBlockEntity store = (AmmoStoreBlockEntity) level.getBlockEntity(box);
        store.setItem(0, new ItemStack(Content.ironBullet.get(), 3));
        check(helper, Turret.take(level, player, controller) == null, "taken");
        check(helper, Turret.fire(level, player, controller) == 1 && store.getItem(0).getCount() == 2,
                "fed from within");
        // Ships of Astra Navis still shoot arrows through the same: they must point the way they fly.
        var flying = (AbstractArrow) Shots.make(level, player, new ItemStack(Items.ARROW), Vec3.atCenterOf(at.above(8)),
                new Vec3(1, 0, 0));
        check(helper, Math.abs(net.minecraft.util.Mth.wrapDegrees(flying.getYRot() - 90)) < 1,
                "the arrow lies along its way: " + flying.getYRot());
        level.getEntitiesOfClass(Bullet.class, new AABB(at).inflate(30)).forEach(arrow -> arrow.discard());
        helper.succeed();
    }

    private static void shield(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 100, 1));
        level.setBlockAndUpdate(at, block("energy_shield").defaultBlockState()
                .setValue(com.universium.astrafabrica.shield.ShieldBlock.RADIUS, 3));
        level.setBlockAndUpdate(at.below(), block("creative_energy_source").defaultBlockState());
        entities(level, at);
        Vec3 middle = Vec3.atCenterOf(at);
        java.util.function.BiFunction<Double, Double, Projectile> arrow = (from, speed) -> {
            Arrow made = new Arrow(level, middle.x + from, middle.y + 1, middle.z,
                    new ItemStack(Items.ARROW), null);
            made.setNoGravity(true);
            made.setDeltaMovement(speed, 0, 0);
            level.addFreshEntity(made);
            return made;
        };
        helper.runAfterDelay(20, () -> {
            charge(level, at, 2000);
            Projectile coming = arrow.apply(4.0, -1.5);
            Projectile going = arrow.apply(1.0, 1.5);
            helper.runAfterDelay(6, () -> {
                check(helper, coming.isRemoved(), "a shot from outside is stopped");
                check(helper, !going.isRemoved() && going.getX() > middle.x + 3, "one from inside goes out");
                going.discard();
                helper.succeed();
            });
        });
    }

    private static void switched(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 200, 1));
        BlockPos air = at.south(6);
        level.setBlockAndUpdate(at.below(), block("creative_energy_source").defaultBlockState());
        level.setBlockAndUpdate(air.below(), block("creative_energy_source").defaultBlockState());
        level.setBlockAndUpdate(at.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(at, block("energy_shield").defaultBlockState()
                .setValue(com.universium.astrafabrica.shield.ShieldBlock.RADIUS, 3));
        level.setBlockAndUpdate(air, module("containment_shield", Direction.UP));
        entities(level, at);
        Vec3 middle = Vec3.atCenterOf(at);
        java.util.function.Supplier<Arrow> arrow = () -> {
            Arrow made = new Arrow(level, middle.x + 4, middle.y + 1, middle.z, new ItemStack(Items.ARROW), null);
            made.setNoGravity(true);
            made.setDeltaMovement(-1.5, 0, 0);
            level.addFreshEntity(made);
            return made;
        };
        Breathing breathing = Breathing.of(level.getServer());
        helper.runAfterDelay(20, () -> {
            charge(level, at, 2000);
            check(helper, breathing.holds(level, air), "air without a signal");
            level.setBlockAndUpdate(air.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            check(helper, !breathing.holds(level, air), "a signal switches it off at once");
            level.setBlockAndUpdate(air.west(), Blocks.AIR.defaultBlockState());
            check(helper, breathing.holds(level, air), "and back on");
            Arrow through = arrow.get();
            helper.runAfterDelay(3, () -> {
                check(helper, !through.isRemoved(), "a shield with a signal is off");
                through.discard();
                level.setBlockAndUpdate(at.west(), Blocks.AIR.defaultBlockState());
                helper.runAfterDelay(2, () -> {
                    Arrow stopped = arrow.get();
                    helper.runAfterDelay(4, () -> {
                        check(helper, stopped.isRemoved(), "switched on it works at once, with no resting");
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** A ball of radius 3 has a surface of 113 blocks, one of FE each a tick. */
    private static void paid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos port = helper.absolutePos(new BlockPos(1, 220, 1));
        BlockPos at = port.above();
        level.setBlockAndUpdate(port, module("energy_interface", Direction.UP));
        level.setBlockAndUpdate(at, block("energy_shield").defaultBlockState()
                .setValue(com.universium.astrafabrica.shield.ShieldBlock.RADIUS, 3));
        EnergyInterfaceBlockEntity store = (EnergyInterfaceBlockEntity) level.getBlockEntity(port);
        store.insert(EnergyInterfaceBlockEntity.CAPACITY);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 2.5);
        long[] then = new long[1];
        // Full: nothing goes into the charge, only into standing.
        charge(level, at, 2000);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> then[0] = store.stored())
                .thenIdle(10)
                .thenExecute(() -> {
                    check(helper, then[0] - store.stored() == 1130, "by the block: " + (then[0] - store.stored()));
                    ShieldMenu window = new ShieldMenu(1, player.getInventory(), level, at,
                            level.getBlockState(at).getBlock());
                    window.broadcastChanges();
                    check(helper, window.wide(ShieldMenu.STORED) == store.stored()
                            && window.wide(ShieldMenu.CAPACITY) == EnergyInterfaceBlockEntity.CAPACITY
                            && window.wide(ShieldMenu.USE) == 113
                            && window.wide(ShieldMenu.CHARGE) == 2000 && window.wide(ShieldMenu.ROOM) == 2000
                            && window.wide(ShieldMenu.RATE) == 5, "the window: " + window.wide(ShieldMenu.STORED));
                    check(helper, window.get(ShieldMenu.STATE) == ShieldBlock.State.WORKING.ordinal()
                            && window.get(ShieldMenu.BLOCKS) == 113, "working");
                    check(helper, window.clickMenuButton(player, ShieldMenu.MORE_RADIUS)
                            && level.getBlockState(at).getValue(ShieldBlock.RADIUS) == 4, "wider");
                    check(helper, window.clickMenuButton(player, ShieldMenu.NEXT_SIGNAL)
                            && level.getBlockState(at).getValue(Signal.PROPERTY) == Signal.STARTS, "the signal");
                    window.broadcastChanges();
                    check(helper, window.get(ShieldMenu.STATE) == ShieldBlock.State.SWITCHED_OFF.ordinal(),
                            "waits for a signal");
                })
                .thenSucceed();
    }

    private static void blast(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 240, 1));
        BlockPos port = at.below();
        level.setBlockAndUpdate(port, module("energy_interface", Direction.UP));
        level.setBlockAndUpdate(at, block("energy_shield").defaultBlockState()
                .setValue(com.universium.astrafabrica.shield.ShieldBlock.RADIUS, 3));
        EnergyInterfaceBlockEntity store = (EnergyInterfaceBlockEntity) level.getBlockEntity(port);
        store.insert(EnergyInterfaceBlockEntity.CAPACITY);
        BlockPos inside = at.east(2);
        BlockPos outside = at.east(4);
        Vec3 bang = Vec3.atCenterOf(at.east(5));
        level.setBlockAndUpdate(inside, Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(outside, Blocks.DIRT.defaultBlockState());
        entities(level, at);
        Pig pig = pig(level, at.getX() - 0.5, at.getY(), at.getZ() + 0.5);
        Runnable explode = () -> level.explode(null, bang.x, bang.y, bang.z, 5.0F, Level.ExplosionInteraction.TNT);
        helper.runAfterDelay(20, () -> {
            charge(level, at, 2000);
            ShieldBlockEntity emitter = (ShieldBlockEntity) level.getBlockEntity(at);
            float healthy = pig.getHealth();
            explode.run();
            check(helper, is(level, inside, Blocks.DIRT), "kept off what is behind it");
            check(helper, level.getBlockState(outside).isAir(), "not what is before it");
            check(helper, pig.getHealth() == healthy, "nor the pig: " + pig.getHealth());
            check(helper, emitter.charge() < 2000 && (2000 - emitter.charge()) % 5 == 0,
                    "out of its charge: " + emitter.charge());
            emitter.charge(1);
            explode.run();
            check(helper, level.getBlockState(inside).isAir(), "beyond its charge it breaks through");
            check(helper, emitter.charge() == 0, "and empties it");
            pig.discard();
            helper.succeed();
        });
    }

    private static void kept(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 260, 1));
        level.setBlockAndUpdate(at.below(), block("creative_energy_source").defaultBlockState());
        level.setBlockAndUpdate(at, block("energy_shield").defaultBlockState()
                .setValue(ShieldBlock.RADIUS, 3).setValue(ShieldBlock.KEEPS, ShieldBlock.Keeps.MOBS));
        entities(level, at);
        Vec3 middle = Vec3.atCenterOf(at);
        Pig coming = pig(level, middle.x + 4, at.getY(), middle.z);
        Pig going = pig(level, middle.x + 1, at.getY(), middle.z);
        ServerPlayer walker = helper.makeMockServerPlayerInLevel();
        walker.snapTo(middle.x, at.getY(), middle.z + 4);
        helper.runAfterDelay(10, () -> {
            // Another mod's ship: two places of its hull, stepping in from outside.
            Vec3 bow = new Vec3(middle.x - 4, at.getY() + 1, middle.z);
            Vec3 stern = bow.add(-1, 0, 0);
            Vec3 step = new Vec3(2, 0, 0);
            check(helper, Shields.stops(level, List.of(bow, stern), List.of(bow.add(step), stern.add(step))),
                    "a ship is held");
            check(helper, !Shields.stops(level, List.of(bow, stern), List.of(bow, stern)), "standing it is let be");
            // Cut through by the surface already, it may go.
            Vec3 half = bow.add(step);
            Vec3 further = new Vec3(3, 0, 0);
            check(helper, !Shields.stops(level, List.of(half, stern), List.of(half.add(further), stern.add(further))),
                    "one cut through is let go");
            coming.setPos(middle.x + 2, at.getY(), middle.z);
            going.setPos(middle.x + 4, at.getY(), middle.z);
            // Thrown back and stung; whoever the throw leaves inside is put back after ten ticks.
            helper.runAfterDelay(15, () -> {
                check(helper, coming.getHealth() == coming.getMaxHealth() - 2, "stung: " + coming.getHealth());
                check(helper, coming.getX() > middle.x + 3, "put back out: " + (coming.getX() - middle.x));
                check(helper, going.getX() > middle.x + 3, "but let out: " + (going.getX() - middle.x));
                going.discard();
                // Switched off by redstone it lets in, and switched on again it leaves them there.
                level.setBlockAndUpdate(at.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                helper.runAfterDelay(3, () -> {
                    coming.setPos(middle.x + 2, at.getY(), middle.z);
                    level.setBlockAndUpdate(at.west(), Blocks.AIR.defaultBlockState());
                    helper.runAfterDelay(4, () -> {
                        check(helper, coming.getX() < middle.x + 2.5, "stays in: " + (coming.getX() - middle.x));
                        coming.discard();
                        // Mobs only: a player walks in. Set to players too, the same step is taken back.
                        walker.setPos(middle.x, at.getY(), middle.z + 2);
                        helper.runAfterDelay(3, () -> {
                            check(helper, walker.getZ() < middle.z + 2.5, "a player passes: " + walker.getZ());
                            walker.setPos(middle.x, at.getY(), middle.z + 4);
                            level.setBlockAndUpdate(at, level.getBlockState(at)
                                    .setValue(ShieldBlock.KEEPS, ShieldBlock.Keeps.PLAYERS));
                            helper.runAfterDelay(3, () -> {
                                helper.runAfterDelay(70, () -> {
                                    walker.setGameMode(GameType.SURVIVAL);
                                walker.setHealth(walker.getMaxHealth());
                                walker.setPos(middle.x, at.getY(), middle.z + 2);
                                helper.runAfterDelay(3, () -> check(helper,
                                        walker.getDeltaMovement().z > 0.3, "thrown back: " + walker.getDeltaMovement()));
                                helper.runAfterDelay(15, () -> {
                                    check(helper, walker.getHealth() == walker.getMaxHealth() - 2,
                                            "stung: " + walker.getHealth());
                                    check(helper, walker.getZ() > middle.z + 3, "and is put back: "
                                            + (walker.getZ() - middle.z));
                                    helper.succeed();
                                });
                                });
                            });
                        });
                    });
                });
            });
        });
    }

    /** Laid out as its file says, each thing is what comes out: nothing is unreadable or taken by another recipe. */
    private static void recipes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int crafted = 0;
        for (var item : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals(AstraFabrica.MOD_ID) || id.getPath().equals("creative_energy_source")
                    // Dug out of the ground, not crafted.
                    || id.getPath().endsWith("_ore") || id.getPath().startsWith("raw_") || found(id.getPath()) || id.getPath().endsWith("_bucket") || id.getPath().equals("technology_card")) {
                continue;
            }
            JsonObject recipe;
            try (var in = AstraFabricaGameTests.class.getResourceAsStream(
                    "/data/astrafabrica/recipe/" + id.getPath() + ".json")) {
                check(helper, in != null, "no recipe for " + id);
                recipe = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            if (recipe.get("type").getAsString().startsWith("astrafabrica:")) {
                // A recipe of a machine: the game has to have read it.
                check(helper, level.getServer().getRecipeManager()
                        .byKey(ResourceKey.create(Registries.RECIPE, id)) != null, "not read: " + id);
                crafted++;
                continue;
            }
            var rows = recipe.getAsJsonArray("pattern");
            int width = rows == null ? 3 : rows.get(0).getAsString().length();
            List<ItemStack> grid = new ArrayList<>();
            if (rows == null) {
                for (var one : recipe.getAsJsonArray("ingredients")) {
                    grid.add(stack(one.getAsString()));
                }
                while (grid.size() % width != 0) {
                    grid.add(ItemStack.EMPTY);
                }
            } else {
                for (var row : rows) {
                    for (char c : row.getAsString().toCharArray()) {
                        grid.add(c == ' ' ? ItemStack.EMPTY
                                : stack(recipe.getAsJsonObject("key").get(String.valueOf(c)).getAsString()));
                    }
                }
            }
            CraftingInput input = CraftingInput.of(width, grid.size() / width, grid);
            var found = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
            check(helper, found.isPresent() && found.get().id().identifier().equals(id),
                    id + " crafts " + found.map(one -> one.id().identifier().toString()).orElse("nothing"));
            crafted++;
        }
        for (Storage storage : Storage.ALL) {
            CraftingInput one = CraftingInput.of(1, 1, List.of(stack("astrafabrica:" + storage.block())));
            var back = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, one, level)
                    .map(found -> found.value().assemble(one)).orElse(ItemStack.EMPTY);
            check(helper, back.getCount() == 9 && back.is(stack("astrafabrica:" + storage.item()).getItem()),
                    storage.block() + " gives back " + back);
        }
        check(helper, crafted > 20, "recipes: " + crafted);
        helper.succeed();
    }

    private static void ores(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var plains = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS).value();
        for (String metal : List.of("ferrite", "trinium")) {
            var placed = ResourceKey.create(Registries.PLACED_FEATURE, Content.id("ore_" + metal));
            check(helper, plains.getGenerationSettings().features().stream()
                    .anyMatch(step -> step.stream().anyMatch(one -> one.is(placed))), metal + " grows in the plains");
            for (String name : List.of(metal + "_ore", "deepslate_" + metal + "_ore")) {
                BlockState ore = block(name).defaultBlockState();
                BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
                check(helper, !new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(ore), "iron is not enough");
                ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
                check(helper, pickaxe.isCorrectToolForDrops(ore), "diamond mines " + name);
                List<ItemStack> drops = Block.getDrops(ore, level, at, null, null, pickaxe);
                check(helper, drops.size() == 1 && BuiltInRegistries.ITEM.getKey(drops.get(0).getItem())
                        .equals(Content.id("raw_" + metal)), name + " drops " + drops);
            }
        }
        helper.succeed();
    }

    private static void pressing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 80, 0));
        level.setBlockAndUpdate(at, module("alloy_press", Direction.UP));
        MachineBlockEntity press = (MachineBlockEntity) level.getBlockEntity(at);
        press.setItem(0, new ItemStack(Items.IRON_INGOT, 2));
        press.setItem(1, stack("astrafabrica:raw_ferrite").copyWithCount(2));
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, press.time() == 60 && press.done() == 0, "waits for energy: " + press.done());
                    check(helper, press.getItem(0).getCount() == 1 && press.getItem(1).getCount() == 1,
                            "one batch is taken: " + press.getItem(0) + press.getItem(1));
                    press.insert(20 * 40);
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    check(helper, press.done() == 20 && press.stored() == 0, "as far as the energy goes: " + press.done());
                    // Saved and read back, the batch is where it was, though its inputs are gone from the machine.
                    press.clearContent();
                    CompoundTag saved = press.saveWithFullMetadata(level.registryAccess());
                    var loaded = (MachineBlockEntity) BlockEntity.loadStatic(at, press.getBlockState(), saved,
                            level.registryAccess());
                    check(helper, loaded.done() == 20 && loaded.time() == 60, "kept: " + loaded.done());
                    level.setBlockAndUpdate(at.east(), module("creative_energy_source", Direction.UP));
                })
                .thenWaitUntil(() -> check(helper, !press.getItem(3).isEmpty(), "made"))
                .thenExecute(() -> {
                    check(helper, press.getItem(3).is(stack("astrafabrica:ferrite_ingot").getItem())
                            && press.getItem(3).getCount() == 2, "two ingots: " + press.getItem(3));
                    press.setItem(3, stack("astrafabrica:ferrite_ingot").copyWithCount(63));
                    press.setItem(0, new ItemStack(Items.IRON_INGOT));
                    press.setItem(1, stack("astrafabrica:raw_ferrite"));
                })
                .thenIdle(5)
                .thenExecute(() -> check(helper, press.getItem(0).getCount() == 1 && press.time() == 0,
                        "no room for two, so nothing is taken"))
                .thenExecute(() -> {
                    level.removeBlock(at.east(), false);
                    press.store(0);
                    press.setItem(3, ItemStack.EMPTY);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, press.time() == 60 && press.getItem(0).isEmpty(), "a second batch under way");
                    level.removeBlock(at, false);
                    var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2));
                    check(helper, dropped.stream().anyMatch(item -> item.getItem().is(Items.IRON_INGOT)),
                            "broken mid-batch it gives back what it took");
                    dropped.forEach(ItemEntity::discard);
                })
                .thenSucceed();
    }

    /** Whether a name is of what lies in the world and so has no recipe. */
    private static boolean found(String name) {
        return Arrays.stream(Source.values())
                .anyMatch(source -> source.item.equals(name) || source.blocks().contains(name));
    }

    private static void sources(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 90, 0));
        ItemStack pick = new ItemStack(Items.NETHERITE_PICKAXE);
        for (Source source : Source.values()) {
            var placed = level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE)
                    .get(ResourceKey.create(Registries.PLACED_FEATURE, Content.id("source_" + source.key)));
            check(helper, placed.isPresent(), "no feature for " + source.key);
            var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME)
                    .get(TagKey.create(Registries.BIOME, Content.id("has_" + source.key)));
            check(helper, biomes.isPresent() && biomes.get().size() > 0, "nowhere to grow: " + source.key);
            var grows = ResourceKey.create(Registries.PLACED_FEATURE, Content.id("source_" + source.key));
            check(helper, biomes.get().stream().anyMatch(biome -> biome.value().getGenerationSettings().features()
                    .stream().anyMatch(step -> step.stream().anyMatch(one -> one.is(grows)))),
                    "no biome was given " + source.key);
            if (source.form == Source.Form.REGROWS) {
                grown(helper, level, placed.get().value(), source);
            }
            if (source.form == Source.Form.CRYSTAL) {
                crystal(helper, level, placed.get().value(), source);
                continue;
            }
            for (String name : source.blocks()) {
                level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.getValue(Content.id(name)).defaultBlockState());
                var drops = Block.getDrops(level.getBlockState(at), level, at, null, null, pick);
                check(helper, drops.size() == 1 && drops.get(0).is(stack("astrafabrica:" + source.item).getItem()),
                        name + " drops " + drops);
            }
        }
        level.removeBlock(at, false);
        helper.succeed();
    }

    /**
     * Its feature lays a budding block in rock with something on it, which grows to the cluster; what each gives.
     */
    private static void crystal(GameTestHelper helper, ServerLevel level, PlacedFeature placed, Source source) {
        BlockPos at = helper.absolutePos(new BlockPos(0, 100, 0));
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 2, 2))) {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        }
        check(helper, placed.feature().value().place(level, level.getChunkSource().getGenerator(),
                RandomSource.create(1), at), "nothing placed for " + source.key);
        Block budding = block(source.budding());
        List<Block> stages = source.stages().stream().map(AstraFabricaGameTests::block).toList();
        check(helper, level.getBlockState(at).is(budding), "no budding block for " + source.key);
        check(helper, Arrays.stream(Direction.values())
                        .anyMatch(side -> stages.contains(level.getBlockState(at.relative(side)).getBlock())),
                "nothing grows on " + source.key);
        for (Direction side : Direction.values()) {
            level.setBlock(at.relative(side), Blocks.AIR.defaultBlockState(), 2);
        }
        RandomSource chance = RandomSource.create(2);
        for (int tick = 0; tick < 2000; tick++) {
            level.getBlockState(at).randomTick(level, at, chance);
        }
        for (Direction side : Direction.values()) {
            BlockState grown = level.getBlockState(at.relative(side));
            check(helper, grown.is(stages.get(3)) && grown.getValue(AmethystClusterBlock.FACING) == side,
                    "a cluster on every side: " + grown);
        }
        check(helper, level.getBlockState(at).is(budding), "the budding block stays");

        ItemStack pick = new ItemStack(Items.NETHERITE_PICKAXE);
        ItemStack silk = pick.copy();
        silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH), 1);
        check(helper, Block.getDrops(level.getBlockState(at), level, at, null, null, pick).isEmpty(),
                "a budding block gives nothing to a plain pickaxe");
        var whole = Block.getDrops(level.getBlockState(at), level, at, null, null, silk);
        check(helper, whole.size() == 1 && whole.get(0).is(budding.asItem()), "silk takes it: " + whole);
        for (Block stage : stages) {
            BlockState state = stage.defaultBlockState();
            var drops = Block.getDrops(state, level, at, null, null, silk);
            check(helper, drops.size() == 1 && drops.get(0).is(stage.asItem()), "silk takes a stage: " + drops);
            drops = Block.getDrops(state, level, at, null, null, pick);
            check(helper, stage == stages.get(3)
                    ? drops.size() == 1 && drops.get(0).is(stack("astrafabrica:" + source.item).getItem())
                            && drops.get(0).getCount() == 4
                    : drops.isEmpty(), "what a pickaxe gets of " + stage + ": " + drops);
        }
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 2, 2))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** The placement itself finds ground for the block: a tag that names nothing would leave the world bare. */
    private static void grown(GameTestHelper helper, ServerLevel level, PlacedFeature feature, Source source) {
        BlockPos floor = helper.absolutePos(new BlockPos(0, 120, 0));
        for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-24, 0, -24), floor.offset(24, 0, 24))) {
            level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
        Block grows = BuiltInRegistries.BLOCK.getValue(Content.id(source.block));
        // The test world's biome is not one of the source's, so the look at the biome is left out.
        PlacedFeature anywhere = new PlacedFeature(feature.feature(), feature.placement().stream()
                .filter(modifier -> !(modifier instanceof BiomeFilter)).toList());
        boolean any = false;
        // One source of chance for all: the first numbers of seeds beside each other are nearly the same.
        RandomSource chance = RandomSource.create(1);
        // The first modifier lets one call in many through, so there are many calls.
        for (int i = 0; i < 400 && !any; i++) {
            anywhere.place(level, level.getChunkSource().getGenerator(), chance, floor);
            any = BlockPos.betweenClosedStream(floor.offset(-24, 1, -24), floor.offset(24, 3, 24))
                    .anyMatch(pos -> level.getBlockState(pos).is(grows));
        }
        for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-24, 0, -24), floor.offset(24, 3, 24))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        check(helper, any, source.block + " found no ground");
    }

    private static void regrowing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 90, 0));
        level.setBlockAndUpdate(at.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.getValue(Content.id("resin_bulb")).defaultBlockState()
                .setValue(RegrowingBlock.RIPE, false));
        check(helper, Block.getDrops(level.getBlockState(at), level, at, null, null, ItemStack.EMPTY).isEmpty(),
                "a picked bulb broken gives nothing");
        level.scheduleTick(at, level.getBlockState(at).getBlock(), 5);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, level.getBlockState(at).getValue(RegrowingBlock.RIPE), "ripe again"))
                .thenExecute(() -> level.removeBlock(at, false))
                .thenSucceed();
    }

    private static void processing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 100, 0));
        level.setBlockAndUpdate(at, module("fluid_processor", Direction.UP));
        MachineBlockEntity processor = (MachineBlockEntity) level.getBlockEntity(at);
        Tanks tanks = processor.tanks();
        check(helper, tanks.fill(Fluids.WATER, 1500, false) == 1500, "water goes in");
        check(helper, tanks.insert(1, Fluids.WATER, 1000, true) == 0, "one fluid fills one tank only");
        check(helper, tanks.fill(Fluids.LAVA, 100, false) == 100 && tanks.held(1).fluid() == Fluids.LAVA,
                "another fluid takes the other");
        check(helper, tanks.extract(0, Fluids.WATER, 100, true) == 0, "a filled tank is not emptied from outside");
        processor.setItem(0, stack("astrafabrica:halite").copyWithCount(5));
        level.setBlockAndUpdate(at.east(), module("creative_energy_source", Direction.UP));
        Fluid brine = Content.fluids.get(FluidKind.BRINE).get();
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    check(helper, tanks.held(0).amount() == 500 && processor.getItem(0).getCount() == 3,
                            "one batch is taken once: " + tanks.held(0) + processor.getItem(0));
                    CompoundTag saved = processor.saveWithFullMetadata(level.registryAccess());
                    var loaded = (MachineBlockEntity) BlockEntity.loadStatic(at, processor.getBlockState(), saved,
                            level.registryAccess());
                    check(helper, loaded.time() == 50 && loaded.tanks().held(0).amount() == 500, "kept when saved");
                })
                .thenWaitUntil(() -> check(helper, tanks.held(2).amount() == 1000, "made: " + tanks.held(2)))
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, tanks.held(2).fluid() == brine, "brine: " + tanks.held(2));
                    check(helper, processor.time() == 0, "no water for another batch");
                    check(helper, tanks.extract(2, brine, 400, false) == 400, "what is made is taken out");
                    tanks.set(2, new Tanks.Held(brine, 7500));
                    tanks.fill(Fluids.WATER, 1000, false);
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    check(helper, processor.time() == 0 && tanks.held(0).amount() == 1500,
                            "no room for what would be made, so nothing is taken");
                    level.removeBlock(at.east(), false);
                    level.removeBlock(at, false);
                })
                .thenSucceed();
    }

    private static void reservoir(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 100, 0));
        level.setBlockAndUpdate(at, block("fluid_reservoir").defaultBlockState());
        var reservoir = (ReservoirBlockEntity) level.getBlockEntity(at);
        Fluid cryogel = Content.fluids.get(FluidKind.CRYOGEL).get();
        check(helper, reservoir.tanks().fill(cryogel, 40_000, false) == 32_000, "holds 32 buckets");
        reservoir.tanks().only(cryogel);
        check(helper, reservoir.tanks().extract(0, cryogel, 2000, false) == 2000, "and gives them back");
        var drops = Block.getDrops(level.getBlockState(at), level, at, reservoir, null, ItemStack.EMPTY);
        check(helper, drops.size() == 1, "one reservoir: " + drops);
        var contents = drops.get(0).get(Content.reservoirContents.get());
        check(helper, contents != null && contents.held().amount() == 30_000 && contents.only() == cryogel,
                "with what was in it: " + contents);
        level.removeBlock(at, false);
        level.setBlockAndUpdate(at, block("fluid_reservoir").defaultBlockState());
        var placed = (ReservoirBlockEntity) level.getBlockEntity(at);
        placed.applyComponentsFromItemStack(drops.get(0));
        check(helper, placed.tanks().held(0).fluid() == cryogel && placed.tanks().held(0).amount() == 30_000,
                "placed again it holds it: " + placed.tanks().held(0));
        check(helper, placed.tanks().fill(Fluids.WATER, 10, true) == 0, "and takes nothing else");
        level.removeBlock(at, false);
        helper.succeed();
    }

    private static void fabricating(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 110, 0));
        level.setBlockAndUpdate(at, module("molecular_fabricator", Direction.UP));
        MachineBlockEntity machine = (MachineBlockEntity) level.getBlockEntity(at);
        // p27: card A, a power cell, a ferrite ingot and a copper coil.
        machine.setItem(0, stack("astrafabrica:power_cell"));
        machine.setItem(1, stack("astrafabrica:ferrite_ingot"));
        machine.setItem(2, stack("astrafabrica:copper_coil"));
        machine.cards().setItem(0, TechnologyCard.of(Technology.B.key()));
        Identifier strange = Identifier.fromNamespaceAndPath("somebody", "else");
        machine.cards().setItem(1, TechnologyCard.of(strange));
        level.setBlockAndUpdate(at.east(), module("creative_energy_source", Direction.UP));
        check(helper, IntStream.range(0, machine.getContainerSize())
                .noneMatch(slot -> TechnologyCard.keyOf(machine.getItem(slot)) != null), "cards are not among the things");
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, machine.time() == 0 && !machine.getItem(0).isEmpty(), "the wrong card starts nothing");
                    check(helper, machine.status() == MachineBlockEntity.Status.NO_CARD
                            && Technology.A.key().equals(machine.missingCard()), "and it says which: " + machine.status());
                    machine.cards().setItem(2, TechnologyCard.of(Technology.A.key()));
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, machine.time() == 80 && machine.getItem(0).isEmpty(), "with the card it starts");
                    machine.cards().setItem(2, ItemStack.EMPTY);
                    CompoundTag saved = machine.saveWithFullMetadata(level.registryAccess());
                    var loaded = (MachineBlockEntity) BlockEntity.loadStatic(at, machine.getBlockState(), saved,
                            level.registryAccess());
                    check(helper, loaded.time() == 80, "the batch is kept without the card");
                    check(helper, loaded.knows(strange), "and a card of somebody else stays what it is");
                })
                .thenWaitUntil(() -> check(helper, machine.getItem(9).is(stack("astrafabrica:power_relay").getItem())
                        && machine.getItem(9).getCount() == 2, "two relays: " + machine.getItem(9)))
                .thenExecute(() -> {
                    var recipe = level.getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE,
                            Content.id("power_relay")));
                    check(helper, recipe.isPresent(), "read");
                    level.removeBlock(at.east(), false);
                    level.removeBlock(at, false);
                    var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2));
                    check(helper, dropped.stream().filter(one -> TechnologyCard.keyOf(one.getItem()) != null).count() == 2,
                            "a broken machine gives the cards back");
                    dropped.forEach(ItemEntity::discard);
                    // A recipe may ask for a fluid by tag.
                    var tagged = MachineRecipe.serializer(MachineKind.PROCESSOR).codec().codec().parse(
                            level.registryAccess().createSerializationContext(JsonOps.INSTANCE),
                            JsonParser.parseString("{\"fluids\":[{\"fluid\":\"#minecraft:water\",\"amount\":10}],"
                                    + "\"fluid_result\":{\"fluid\":\"minecraft:lava\",\"amount\":1},"
                                    + "\"power\":1,\"time\":1}"));
                    check(helper, tagged.result().isPresent()
                            && tagged.result().get().fluids().get(0).test(Fluids.WATER)
                            && !tagged.result().get().fluids().get(0).test(Fluids.LAVA), "a tag of fluids: " + tagged);
                })
                .thenSucceed();
    }

    private static void scanning(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 130, 0));
        level.setBlockAndUpdate(at, module("data_scanner", Direction.UP));
        MachineBlockEntity scanner = (MachineBlockEntity) level.getBlockEntity(at);
        scanner.setItem(0, new ItemStack(Items.SPYGLASS));
        scanner.setItem(1, stack("astrafabrica:blank_data_card").copyWithCount(3));
        level.setBlockAndUpdate(at.east(), module("creative_energy_source", Direction.UP));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, !scanner.getItem(2).isEmpty(), "card D"))
                .thenExecute(() -> {
                    check(helper, Technology.D.key().equals(TechnologyCard.keyOf(scanner.getItem(2))),
                            "of a spyglass: " + scanner.getItem(2));
                    check(helper, scanner.getItem(0).is(Items.SPYGLASS), "the template stays");
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    check(helper, scanner.status() == MachineBlockEntity.Status.NO_ROOM
                            && scanner.getItem(1).getCount() == 2, "a full output takes no card: " + scanner.status());
                    // The card as the template of a copy, of a technology of another mod.
                    scanner.setItem(2, ItemStack.EMPTY);
                    scanner.setItem(0, TechnologyCard.of(Identifier.fromNamespaceAndPath("somebody", "else")));
                })
                .thenWaitUntil(() -> check(helper, !scanner.getItem(2).isEmpty(), "a copy"))
                .thenExecute(() -> {
                    check(helper, TechnologyCard.keyOf(scanner.getItem(2)).equals(TechnologyCard.keyOf(scanner.getItem(0))),
                            "of the same key: " + scanner.getItem(2));
                    level.removeBlock(at.east(), false);
                    level.removeBlock(at, false);
                    level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2)).forEach(ItemEntity::discard);
                })
                .thenSucceed();
    }

    private static void research(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 150, 0));
        level.setBlockAndUpdate(at, module("research_laboratory", Direction.UP));
        ResearchBlockEntity lab = (ResearchBlockEntity) level.getBlockEntity(at);
        for (ItemStack stack : new ItemStack[]{stack("astrafabrica:lab_sample").copyWithCount(8),
                stack("astrafabrica:blank_data_card").copyWithCount(8),
                stack("astrafabrica:ferrite_ingot").copyWithCount(16),
                stack("astrafabrica:prism_quartz").copyWithCount(8)}) {
            lab.setItem(lab.isEmpty() ? 0 : (int) IntStream.range(0, 6).filter(i -> !lab.getItem(i).isEmpty()).count(),
                    stack);
        }
        lab.rolls = () -> 0.99;
        check(helper, lab.status() == MachineBlockEntity.Status.IDLE, "quiet before the first look");
        lab.choose(Content.id("research_service"));
        level.setBlockAndUpdate(at.east(), module("creative_energy_source", Direction.UP));
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    check(helper, lab.time() == 4800 && lab.getItem(0).getCount() == 7
                            && lab.getItem(2).getCount() == 14, "one attempt takes its inputs: " + lab.status());
                    // Without energy it waits.
                    level.removeBlock(at.east(), false);
                    lab.store(0);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    int done = lab.done();
                    lab.choose(1);
                    check(helper, Content.id("research_service").equals(lab.field()), "the field is locked");
                    check(helper, lab.status() == MachineBlockEntity.Status.NO_POWER, "paused: " + lab.status());
                    // Mined, it takes the attempt along and drops no samples of it.
                    level.destroyBlock(at, true);
                    var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3));
                    ItemStack item = dropped.stream().map(ItemEntity::getItem)
                            .filter(one -> one.is(stack("astrafabrica:research_laboratory").getItem())).findFirst()
                            .orElse(ItemStack.EMPTY);
                    check(helper, item.get(Content.research.get()) != null, "the item remembers");
                    int samples = dropped.stream().map(ItemEntity::getItem)
                            .filter(one -> one.is(stack("astrafabrica:lab_sample").getItem()))
                            .mapToInt(ItemStack::getCount).sum();
                    check(helper, samples == 7, "only what lay in it drops: " + samples);
                    dropped.forEach(ItemEntity::discard);
                    level.setBlockAndUpdate(at, module("research_laboratory", Direction.UP));
                    ResearchBlockEntity placed = (ResearchBlockEntity) level.getBlockEntity(at);
                    placed.applyComponentsFromItemStack(item);
                    check(helper, placed.time() == 4800 && placed.done() == done, "goes on: " + placed.done());
                    // Three failures, a reload and then a certain fourth.
                    ResearchBlockEntity now = placed;
                    now.rolls = () -> 0.99;
                    now.setItem(0, stack("astrafabrica:lab_sample").copyWithCount(8));
                    now.setItem(1, stack("astrafabrica:blank_data_card").copyWithCount(8));
                    now.setItem(2, stack("astrafabrica:ferrite_ingot").copyWithCount(16));
                    now.setItem(3, stack("astrafabrica:prism_quartz").copyWithCount(8));
                })
                .thenExecute(() -> {
                    ResearchBlockEntity now = (ResearchBlockEntity) level.getBlockEntity(at);
                    for (int attempt = 0; attempt < 3; attempt++) {
                        runOut(helper, level, at);
                        now = (ResearchBlockEntity) level.getBlockEntity(at);
                        check(helper, now.getItem(6).is(Content.blankCard.get()), "a failure returns the card: "
                                + now.getItem(6) + " " + now.status());
                        check(helper, now.failures() == attempt + 1, "and is counted: " + now.failures());
                        now.setItem(6, ItemStack.EMPTY);
                    }
                    CompoundTag saved = now.saveWithFullMetadata(level.registryAccess());
                    var loaded = (ResearchBlockEntity) BlockEntity.loadStatic(at, now.getBlockState(), saved,
                            level.registryAccess());
                    level.setBlockEntity(loaded);
                    loaded.rolls = () -> 0.99;
                    runOut(helper, level, at);
                    check(helper, Technology.B.key().equals(TechnologyCard.keyOf(loaded.getItem(6)))
                            || Technology.A.key().equals(TechnologyCard.keyOf(loaded.getItem(6))),
                            "the fourth succeeds: " + loaded.getItem(6));
                    check(helper, loaded.failures() == 0 && loaded.found(TechnologyCard.keyOf(loaded.getItem(6))),
                            "and counts anew");
                    level.removeBlock(at.east(), false);
                    level.removeBlock(at, false);
                    level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3)).forEach(ItemEntity::discard);
                })
                .thenSucceed();
    }

    /** Lets a laboratory beside a source start and work its attempt to the end at once. */
    private static void runOut(GameTestHelper helper, ServerLevel level, BlockPos at) {
        level.setBlockAndUpdate(at.east(), module("creative_energy_source", Direction.UP));
        MachineBlockEntity machine = (MachineBlockEntity) level.getBlockEntity(at);
        machine.setChanged();
        int ticks = 0;
        do {
            machine.tick();
        } while (machine.time() > 0 && ++ticks < 40_000);
        check(helper, machine.time() == 0, "ran out: " + machine.status() + " " + machine.done());
    }

    private static void archive(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Above one another: the tests beside this one must not be in reach of anything it shares.
        BlockPos at = helper.absolutePos(new BlockPos(0, 170, 0));
        level.setBlockAndUpdate(at, module("molecular_fabricator", Direction.UP));
        level.setBlockAndUpdate(at.above(50), module("blueprint_archive", Direction.UP));
        MachineBlockEntity machine = (MachineBlockEntity) level.getBlockEntity(at);
        ArchiveBlockEntity archive = (ArchiveBlockEntity) level.getBlockEntity(at.above(50));
        Owner one = new Owner(new UUID(1, 2), "one");
        Owner other = new Owner(new UUID(3, 4), "other");
        archive.own(one);
        archive.cards().setItem(40, TechnologyCard.of(Technology.A.key()));
        machine.own(one);
        check(helper, !machine.knows(Technology.A.key()), "50 blocks are too far");
        level.setBlockAndUpdate(at.above(25), module("archive_repeater", Direction.UP));
        check(helper, machine.knows(Technology.A.key()), "a repeater carries it");
        check(helper, !machine.knows(Technology.B.key()), "only what is there");
        machine.own(other);
        check(helper, !machine.knows(Technology.A.key()), "a private archive serves its owner alone");
        var scoreboard = level.getScoreboard();
        var team = scoreboard.addPlayerTeam("astrafabrica_archive");
        scoreboard.addPlayerToTeam("one", team);
        scoreboard.addPlayerToTeam("other", team);
        archive.share(Sharing.TEAM);
        check(helper, machine.knows(Technology.A.key()), "and its team when shared with it");
        scoreboard.removePlayerTeam(team);
        check(helper, !machine.knows(Technology.A.key()), "no longer");
        archive.share(Sharing.PUBLIC);
        check(helper, machine.knows(Technology.A.key()), "a public one serves everyone");
        archive.share(Sharing.PRIVATE);
        CompoundTag saved = archive.saveWithFullMetadata(level.registryAccess());
        var loaded = (ArchiveBlockEntity) BlockEntity.loadStatic(at.above(50), archive.getBlockState(), saved,
                level.registryAccess());
        check(helper, loaded.technologies().contains(Technology.A.key()) && loaded.sharing() == Sharing.PRIVATE
                && loaded.owner().equals(one), "kept");
        level.removeBlock(at.above(25), false);
        machine.own(one);
        check(helper, !machine.knows(Technology.A.key()), "without the repeater it is too far again");
        level.removeBlock(at.above(50), false);
        var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(at.above(50)).inflate(3));
        check(helper, dropped.stream().anyMatch(item -> TechnologyCard.keyOf(item.getItem()) != null),
                "a broken archive drops its cards");
        dropped.forEach(ItemEntity::discard);
        level.removeBlock(at, false);
        helper.succeed();
    }

    private static void suits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(0, 190, 0));
        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        Pig pig = pig(level, floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5);
        ItemStack mask = stack("astrafabrica:portable_respirator");
        ItemStack expedition = stack("astrafabrica:expedition_suit");
        ItemAttributeModifiers armour = expedition.get(DataComponents.ATTRIBUTE_MODIFIERS);
        check(helper, armour != null && armour.compute(Attributes.ARMOR, 0, EquipmentSlot.CHEST) == 7
                && armour.compute(Attributes.ARMOR, 0, EquipmentSlot.HEAD) == 0 && !expedition.isDamageableItem(),
                "a suit is armour on the chest and does not wear out: " + armour);
        SuitItem respirator = (SuitItem) mask.getItem();
        SuitItem suit = (SuitItem) expedition.getItem();
        check(helper, respirator.air(mask) == 12_000 && !mask.isBarVisible(), "new and full");
        pig.setItemSlot(EquipmentSlot.HEAD, mask);
        check(helper, Suits.breathe(pig, false) && respirator.air(mask) == 11_999, "a tick of air");
        check(helper, !Suits.breathe(pig, true), "not in a vacuum");
        check(helper, !Suits.warm(pig), "a mask keeps nothing warm");
        pig.setItemSlot(EquipmentSlot.CHEST, expedition);
        check(helper, Suits.breathe(pig, true) && suit.air(expedition) == 35_999, "the sealed suit does");
        check(helper, respirator.air(mask) == 11_999, "one piece at a time");
        check(helper, Suits.warm(pig) && suit.energy(expedition) == 359_990, "warmth takes energy");
        check(helper, expedition.isBarVisible() || expedition.getBarWidth() == 13, "and the bar tells");
        Suits.refill(pig);
        check(helper, suit.air(expedition) == 36_000 && respirator.air(mask) == 12_000, "good air fills both");
        expedition.set(Content.suitEnergy.get(), 0);
        check(helper, !Suits.warm(pig), "empty, it warms no more");
        pig.discard();
        level.removeBlock(floor, false);
        helper.succeed();
    }

    private static void stellar(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 200, 0));
        level.setBlockAndUpdate(at, module("stellar_generator", Direction.UP));
        StellarGeneratorBlockEntity generator = (StellarGeneratorBlockEntity) level.getBlockEntity(at);
        generator.tanks().set(0, new Tanks.Held(BuiltInRegistries.FLUID.getValue(Content.id("resonant_fluid")), 1500));
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, generator.tanks().held(0).amount() == 500 && generator.burning() > 190,
                            "a bucket at a time: " + generator.tanks().held(0));
                    check(helper, generator.stored() >= 8000 && generator.stored() % 2000 == 0,
                            "2000 FE a tick: " + generator.stored());
                    // Full, it waits and loses nothing.
                    generator.store(StellarGeneratorBlockEntity.BUFFER);
                    int left = generator.burning();
                    level.setBlockAndUpdate(at.east(), module("energy_interface", Direction.UP));
                    generator.store(StellarGeneratorBlockEntity.BUFFER);
                    check(helper, generator.burning() == left, "waits");
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    var port = (EnergyInterfaceBlockEntity) level.getBlockEntity(at.east());
                    check(helper, port.stored() > 0, "and gives to what stands beside it: " + port.stored());
                    level.removeBlock(at.east(), false);
                    level.removeBlock(at, false);
                })
                .thenSucceed();
    }

    private static void pipes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 210, 0));
        level.setBlockAndUpdate(at, module("alloy_press", Direction.UP));
        MachineBlockEntity press = (MachineBlockEntity) level.getBlockEntity(at);
        Direction side = Direction.NORTH;
        ItemStack iron = new ItemStack(Items.IRON_INGOT, 5);
        check(helper, pipe.put(level, at, side, iron.copy(), false) == 5 && press.isEmpty(), "only asked");
        check(helper, pipe.put(level, at, side, iron.copy(), true) == 5 && press.getItem(0).getCount() == 5, "put in");
        check(helper, pipe.put(level, at, null, iron.copy(), false) == 5, "and without naming a face");
        press.face(side, Face.OFF);
        check(helper, pipe.put(level, at, side, iron.copy(), true) == 0, "a closed face takes nothing");
        press.setItem(3, stack("astrafabrica:ferrite_ingot"));
        Item ingot = stack("astrafabrica:ferrite_ingot").getItem();
        check(helper, pipe.take(level, at, side, ingot, 1) == 0, "nor gives");
        press.face(side, Face.IN);
        check(helper, pipe.take(level, at, side, ingot, 1) == 0, "an input face gives nothing");
        press.face(side, Face.OUT);
        check(helper, pipe.put(level, at, side, iron.copy(), true) == 0, "an output face takes nothing");
        check(helper, pipe.take(level, at, side, ingot, 1) == 1, "and gives the product");
        press.face(side, Face.BOTH);
        press.clearContent();

        Fluid brine = BuiltInRegistries.FLUID.getValue(Content.id("brine"));
        BlockPos processor = at.above(3);
        level.setBlockAndUpdate(processor, module("fluid_processor", Direction.UP));
        MachineBlockEntity chemical = (MachineBlockEntity) level.getBlockEntity(processor);
        long units = pipe.units();
        check(helper, pipe.fill(level, processor, side, brine, 1000 * units, false) == 1000 * units
                && chemical.tanks().held(0).isEmpty(), "only asked, the tank stays empty");
        if (units > 1) {
            check(helper, pipe.fill(level, processor, side, brine, 80, true) == 0, "less than a thousandth stays");
            check(helper, pipe.fill(level, processor, side, brine, 100, false) == units, "a whole one goes");
            check(helper, chemical.tanks().held(0).isEmpty(), "and an abort changes nothing");
            check(helper, pipe.fill(level, processor, side, brine, 100, true) == units, "no more than whole ones");
        } else {
            check(helper, pipe.fill(level, processor, side, brine, 1, true) == 1, "one");
        }
        check(helper, chemical.tanks().held(0).amount() == 1, "one thousandth: " + chemical.tanks().held(0));
        chemical.face(side, Face.OFF);
        check(helper, pipe.fill(level, processor, side, brine, 1000 * units, true) == 0
                && pipe.drain(level, processor, side, brine, 1000 * units) == 0, "a closed face for fluids too");
        chemical.face(side, Face.BOTH);
        chemical.tanks().set(0, Tanks.Held.NOTHING);
        var brineBatch = List.of(new Tanks.Held(brine, 1000));
        check(helper, !chemical.deliver(side, List.of(stack("astrafabrica:resonium")), brineBatch)
                && chemical.isEmpty() && chemical.tanks().held(0).isEmpty(), "half a batch is not taken");
        check(helper, chemical.deliver(side, List.of(stack("astrafabrica:resonium").copyWithCount(2)), brineBatch)
                && chemical.getItem(0).getCount() == 2 && chemical.tanks().held(0).amount() == 1000, "a whole one is");
        check(helper, !chemical.deliver(side, List.of(stack("astrafabrica:resonium").copyWithCount(2)), brineBatch),
                "and no second on top of it");
        chemical.clearContent();
        chemical.tanks().set(0, Tanks.Held.NOTHING);
        // What a batch made goes back the way it came, the fluid too.
        BlockPos hand = at.above(12);
        level.setBlockAndUpdate(hand, module("fluid_processor", Direction.UP));
        level.setBlockAndUpdate(hand.relative(side), block("fluid_reservoir").defaultBlockState());
        var back = (ReservoirBlockEntity) level.getBlockEntity(hand.relative(side));
        var worker = (MachineBlockEntity) level.getBlockEntity(hand);
        worker.insert(worker.capacity());
        check(helper, worker.deliver(side, List.of(stack("astrafabrica:resonium").copyWithCount(2)), brineBatch),
                "handed over");
        level.removeBlock(processor, false);

        BlockPos dynamo = at.above(6);
        level.setBlockAndUpdate(dynamo, block("thermal_dynamo").defaultBlockState());
        ((EnergyInterfaceBlockEntity) level.getBlockEntity(dynamo)).store(100);
        check(helper, cable.push(level, dynamo, side, 10, true) == 0, "nothing goes into a generator");
        check(helper, cable.pull(level, dynamo, side, 60) == 60, "a cable draws from it");
        level.removeBlock(dynamo, false);

        BlockPos fabricator = at.above(9);
        level.setBlockAndUpdate(fabricator, module("molecular_fabricator", Direction.UP));
        var maker = (MachineBlockEntity) level.getBlockEntity(fabricator);
        var relay = List.of(stack("astrafabrica:power_cell"), stack("astrafabrica:ferrite_ingot"),
                stack("astrafabrica:copper_coil"));
        check(helper, !maker.deliver(side, relay, List.of()) && maker.isEmpty(), "not without the card");
        maker.cards().setItem(0, TechnologyCard.of(Technology.A.key()));
        check(helper, maker.deliver(side, relay, List.of()), "with it");
        maker.clearContent();
        maker.cards().clearContent();
        level.removeBlock(fabricator, false);

        press.insert(press.capacity());
        press.setItem(0, new ItemStack(Items.IRON_INGOT));
        press.setItem(1, stack("astrafabrica:raw_ferrite"));
        level.setBlockAndUpdate(at.east(), Blocks.CHEST.defaultBlockState());
        press.face(Direction.EAST, Face.OUT);
        var chest = (ChestBlockEntity) level.getBlockEntity(at.east());
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, back.tanks().held(0).amount() == 1000,
                        "the fluid came back: " + back.tanks().held(0)))
                .thenExecute(() -> {
                    level.removeBlock(hand.relative(side), false);
                    level.removeBlock(hand, false);
                })
                .thenWaitUntil(() -> check(helper, chest.countItem(ingot) == 2 && press.getItem(3).isEmpty(),
                        "the products are pushed out: " + chest.countItem(ingot)))
                .thenExecute(() -> {
                    check(helper, press.toggleLock() && press.locked() != null, "locked to what it made");
                    ItemStack sand = new ItemStack(Items.SAND);
                    check(helper, pipe.put(level, at, side, sand, true) == 0, "only what the recipe takes");
                    check(helper, pipe.put(level, at, side, new ItemStack(Items.IRON_INGOT, 64), true) == 64,
                            "one place full");
                    check(helper, pipe.put(level, at, side, new ItemStack(Items.IRON_INGOT, 64), true) == 0,
                            "and not a second");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, press.time() == 0 && press.getItem(0).getCount() == 64, "half a delivery starts nothing");
                    check(helper, pipe.put(level, at, side, stack("astrafabrica:raw_ferrite"), true) == 1, "the rest");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, press.time() > 0, "and it starts");
                    CompoundTag saved = press.saveWithFullMetadata(level.registryAccess());
                    var loaded = (MachineBlockEntity) BlockEntity.loadStatic(at, press.getBlockState(), saved,
                            level.registryAccess());
                    check(helper, loaded.face(Direction.EAST) == Face.OUT && loaded.face(side) == Face.BOTH
                            && loaded.locked().equals(press.locked()), "faces and the lock are kept");
                    // A recipe that is gone stops the machine, and no other takes its place.
                    saved.putString("locked", "somebody:gone");
                    saved.remove("time");
                    saved.remove("left");
                    saved.remove("taken");
                    saved.remove("making");
                    level.removeBlock(at, false);
                    level.setBlockAndUpdate(at, module("alloy_press", Direction.UP));
                    var gone = (MachineBlockEntity) level.getBlockEntity(at);
                    gone.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(),
                            saved));
                    gone.clearContent();
                    gone.setItem(0, new ItemStack(Items.IRON_INGOT));
                    gone.setItem(1, stack("astrafabrica:raw_ferrite"));
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    var gone = (MachineBlockEntity) level.getBlockEntity(at);
                    check(helper, gone.status() == MachineBlockEntity.Status.RECIPE_GONE && gone.time() == 0
                            && !gone.getItem(0).isEmpty(), "the locked recipe is gone: " + gone.status());
                    gone.clearContent();
                    level.removeBlock(at.east(), false);
                    press.clearContent();
                    level.removeBlock(at, false);
                })
                .thenSucceed();
    }

    private static void properties(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 220, 0));
        level.setBlockAndUpdate(at, module("alloy_press", Direction.UP));
        MachineBlockEntity press = (MachineBlockEntity) level.getBlockEntity(at);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Identifier property = Identifier.fromNamespaceAndPath("somebody", "steady_hand");
        var rules = new JsonObject();
        var use = new JsonObject();
        use.addProperty("astrafabrica:alloy_press", property.toString());
        rules.add("use_machine", use);
        var product = new JsonObject();
        product.addProperty("minecraft:stick", property.toString());
        rules.add("use_product", product);
        var files = Map.of(Content.id("property_rules/test.json"), rules);
        // All within one tick, and the rules are gone again at its end.
        var wrong = PlayerProperties.take(files);
        check(helper, wrong.size() == 2 && wrong.get(0).contains("steady_hand") && wrong.get(0).contains("test.json"),
                "a property nobody gives is named with its file: " + wrong);
        check(helper, !PlayerProperties.mayUseMachine(player, block("alloy_press")), "and nobody has it");
        check(helper, PlayerProperties.mayUseMachine(player, block("fluid_processor")), "no rule, no limit");
        var menu = press.menus().createMenu(1, player.getInventory(), player);
        check(helper, !menu.getSlot(0).mayPlace(new ItemStack(Items.IRON_INGOT)), "nothing is put in");
        check(helper, !PlayerProperties.mayUse(player, new ItemStack(Items.STICK)), "nor the product used");
        var gives = new PlayerProperties.Provider() {
            @Override
            public boolean knows(Identifier asked) {
                return asked.equals(property);
            }

            @Override
            public boolean has(ServerPlayer who, Identifier asked) {
                return who == player;
            }
        };
        PlayerProperties.provide(gives);
        check(helper, PlayerProperties.take(files).isEmpty(), "now somebody gives it");
        check(helper, PlayerProperties.mayUseMachine(player, block("alloy_press"))
                && PlayerProperties.mayUse(player, new ItemStack(Items.STICK)), "and who has it may");
        PlayerProperties.withdraw(gives);
        var broken = new JsonObject();
        broken.addProperty("use_machine", "not an object");
        var said = PlayerProperties.take(Map.of(Content.id("property_rules/broken.json"), broken));
        check(helper, said.size() == 1 && said.get(0).contains("broken.json"), "a broken file is named: " + said);
        PlayerProperties.take(Map.of());
        level.removeBlock(at, false);
        helper.succeed();
    }

    private static void parallel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 240, 0));
        level.setBlockAndUpdate(at.above(3), module("blueprint_archive", Direction.UP));
        ArchiveBlockEntity archive = (ArchiveBlockEntity) level.getBlockEntity(at.above(3));
        archive.share(Sharing.PUBLIC);
        archive.cards().setItem(0, TechnologyCard.of(Technology.A.key()));
        List<BlockPos> places = List.of(at, at.east(2));
        for (BlockPos place : places) {
            level.setBlockAndUpdate(place, module("molecular_fabricator", Direction.UP));
            MachineBlockEntity machine = (MachineBlockEntity) level.getBlockEntity(place);
            machine.insert(machine.capacity());
            machine.setItem(0, stack("astrafabrica:power_cell"));
            machine.setItem(1, stack("astrafabrica:ferrite_ingot"));
            machine.setItem(2, stack("astrafabrica:copper_coil"));
        }
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    for (BlockPos place : places) {
                        check(helper, ((MachineBlockEntity) level.getBlockEntity(place)).time() == 80,
                                "both work from the one card");
                    }
                    archive.cards().setItem(0, ItemStack.EMPTY);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    for (BlockPos place : places) {
                        check(helper, ((MachineBlockEntity) level.getBlockEntity(place)).done() > 5,
                                "and go on when it is taken away");
                        level.removeBlock(place, false);
                    }
                    level.removeBlock(at.above(3), false);
                })
                .thenSucceed();
    }

    private static void ways(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 230, 0));
        level.setBlockAndUpdate(at, module("energy_interface", Direction.UP));
        level.setBlockAndUpdate(at.east(), module("energy_interface", Direction.UP));
        var port = (EnergyInterfaceBlockEntity) level.getBlockEntity(at);
        var next = (EnergyInterfaceBlockEntity) level.getBlockEntity(at.east());
        check(helper, cable.push(level, at, Direction.EAST, 10, false) == 10
                && cable.pull(level, at, Direction.EAST, 10) == 0, "a side takes in as it starts");
        port.way(Direction.EAST, EnergyInterfaceBlockEntity.Way.OFF);
        check(helper, cable.push(level, at, Direction.EAST, 10, true) == 0, "a closed one does not");
        port.way(Direction.EAST, EnergyInterfaceBlockEntity.Way.OUT);
        port.store(20_000);
        check(helper, cable.push(level, at, Direction.EAST, 10, true) == 0
                && cable.pull(level, at, Direction.EAST, 100) == 100, "an output gives");
        CompoundTag saved = port.saveWithFullMetadata(level.registryAccess());
        var loaded = (EnergyInterfaceBlockEntity) BlockEntity.loadStatic(at, port.getBlockState(), saved,
                level.registryAccess());
        check(helper, loaded.way(Direction.EAST) == EnergyInterfaceBlockEntity.Way.OUT, "kept");
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, next.stored() == 19_900 && port.stored() == 0,
                        "and passes on: " + next.stored()))
                .thenExecute(() -> {
                    level.removeBlock(at.east(), false);
                    level.removeBlock(at, false);
                })
                .thenSucceed();
    }

    private static void prototypes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 250, 0));
        level.setBlockAndUpdate(at, module("research_laboratory", Direction.UP));
        ResearchBlockEntity laboratory = (ResearchBlockEntity) level.getBlockEntity(at);
        laboratory.choose(Content.id("research_service"));
        check(helper, !laboratory.switchMode(), "a field without a list has no prototypes");
        laboratory.choose(Content.id("research_flight"));
        check(helper, laboratory.switchMode() && laboratory.prototype(), "flight has");
        check(helper, laboratory.prototypes().size() == 1, "of what is installed");
        laboratory.rolls = () -> 0;
        laboratory.setItem(0, stack("astrafabrica:asterium_ingot").copyWithCount(2));
        laboratory.setItem(1, stack("astrafabrica:ion_nozzle"));
        laboratory.setItem(2, stack("astrafabrica:lab_sample"));
        laboratory.insert(laboratory.capacity());
        level.setBlockAndUpdate(at.east(), module("creative_energy_source", Direction.UP));
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, laboratory.time() > 0, "starts without a blank card: " + laboratory.status());
                    check(helper, !laboratory.switchMode(), "the attempt keeps its mode");
                    CompoundTag saved = laboratory.saveWithFullMetadata(level.registryAccess());
                    var loaded = (ResearchBlockEntity) BlockEntity.loadStatic(at, laboratory.getBlockState(), saved,
                            level.registryAccess());
                    check(helper, loaded.prototype() && loaded.time() == laboratory.time(), "kept");
                    level.removeBlock(at.east(), false);
                    level.removeBlock(at, false);
                })
                .thenSucceed();
    }

    private static ItemStack stack(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
    }

    private static void drillEnergy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos port = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos controller = port.east(2);
        level.setBlockAndUpdate(port, block("energy_interface").defaultBlockState());
        level.setBlockAndUpdate(controller, block("motion_controller").defaultBlockState());
        var source = (EnergyInterfaceBlockEntity) level.getBlockEntity(port);
        source.store(10_150);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack drill = new ItemStack(Content.drill.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, drill);
        use(player, controller);
        check(helper, Drill.stored(drill) == 0 && !Selection.chosen(player), "an empty drill picks nothing");
        use(player, port);
        check(helper, Drill.stored(drill) == 10_000 && source.stored() == 150, "charged: " + Drill.stored(drill)
                + " left " + source.stored());
        use(player, controller);
        check(helper, Drill.stored(drill) == 9_900 && Selection.chosen(player), "a use costs: " + Drill.stored(drill));
        helper.succeed();
    }

    private static void drillReveals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack drill = new ItemStack(Content.drill.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, drill);
        check(helper, Drill.reveals(drill), "a new drill shows the own looks");
        player.setShiftKeyDown(true);
        drill.getItem().use(level, player, InteractionHand.MAIN_HAND);
        check(helper, !Drill.reveals(drill), "sneaking in the air hides them");
        Drill.store(drill, 500);
        check(helper, !Drill.reveals(drill), "which energy does not change");
        drill.getItem().use(level, player, InteractionHand.MAIN_HAND);
        check(helper, Drill.reveals(drill) && Drill.stored(drill) == 500, "and shows them again, for nothing");

        // With a corner set, sneaking in the air only forgets it.
        Drill.Joining before = Drill.joining;
        Drill.joining = new Drill.Joining() {
            @Override
            public boolean leaves(Player one, BlockPos pos, boolean cornerSet) {
                return false;
            }

            @Override
            public void box(ServerLevel in, ServerPlayer one, BlockPos from, BlockPos to, boolean out) {
            }
        };
        try {
            player.setShiftKeyDown(false);
            drill.getItem().use(level, player, InteractionHand.MAIN_HAND);
            check(helper, Drill.corner(player) != null, "a corner is set");
            player.setShiftKeyDown(true);
            drill.getItem().use(level, player, InteractionHand.MAIN_HAND);
            check(helper, Drill.corner(player) == null && Drill.reveals(drill), "and forgotten, nothing more");
        } finally {
            Drill.joining = before;
        }
        helper.succeed();
    }

    /** A skull speeds up before its first step: shot close to the surface it must not get over it unseen. */
    private static void skull(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 100, 1));
        level.setBlockAndUpdate(at, block("energy_shield").defaultBlockState()
                .setValue(com.universium.astrafabrica.shield.ShieldBlock.RADIUS, 3));
        level.setBlockAndUpdate(at.below(), block("creative_energy_source").defaultBlockState());
        entities(level, at);
        Vec3 middle = Vec3.atCenterOf(at);
        helper.runAfterDelay(20, () -> {
            charge(level, at, 2000);
            WitherSkull skull = new WitherSkull(EntityTypes.WITHER_SKULL, level);
            skull.setPos(middle.x + 3.15, middle.y, middle.z);
            skull.setDeltaMovement(-0.1, 0, 0);
            level.addFreshEntity(skull);
            helper.runAfterDelay(4, () -> {
                check(helper, skull.isRemoved() && skull.getX() > middle.x + 2.9,
                        "stopped at the surface: " + (skull.getX() - middle.x) + " " + skull.isRemoved());
                helper.succeed();
            });
        });
    }

    private static void spells(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 100, 1));
        level.setBlockAndUpdate(at, block("energy_shield").defaultBlockState()
                .setValue(com.universium.astrafabrica.shield.ShieldBlock.RADIUS, 3));
        level.setBlockAndUpdate(at.below(), block("creative_energy_source").defaultBlockState());
        entities(level, at);
        Vec3 middle = Vec3.atCenterOf(at);
        Pig inside = pig(level, middle.x + 1, at.getY(), middle.z);
        Pig caster = pig(level, middle.x + 5, at.getY(), middle.z);
        Pig near = pig(level, middle.x - 1, at.getY(), middle.z);
        helper.runAfterDelay(20, () -> {
            charge(level, at, 2000);
            float whole = inside.getHealth();
            var emitter = (ShieldBlockEntity) level.getBlockEntity(at);
            // Without the card a spell goes through.
            inside.hurtServer(level, level.damageSources().indirectMagic(caster, caster), 1);
            check(helper, inside.getHealth() < whole && emitter.charge() == 2000, "no card, no ward");
            emitter.cards().setItem(2, new ItemStack(item("warding_card")));
            inside.setHealth(whole);
            inside.hurtServer(level, level.damageSources().sonicBoom(caster), 4);
            inside.hurtServer(level, level.damageSources().indirectMagic(caster, caster), 4);
            check(helper, inside.getHealth() == whole, "spells are warded off: " + inside.getHealth());
            Guardian guardian = new Guardian(EntityTypes.GUARDIAN, level);
            guardian.setPos(caster.position());
            inside.hurtServer(level, level.damageSources().mobAttack(guardian), 4);
            check(helper, inside.getHealth() == whole, "and the blow of a guardian's beam");
            check(helper, emitter.charge() == 1300, "and paid for: " + emitter.charge());
            inside.hurtServer(level, level.damageSources().indirectMagic(near, near), 4);
            check(helper, inside.getHealth() < whole, "cast within, a spell lands");
            helper.succeed();
        });
    }

    private static void charge(ServerLevel level, BlockPos at, long charge) {
        ((ShieldBlockEntity) level.getBlockEntity(at)).charge(charge);
    }

    private static net.minecraft.world.item.Item item(String path) {
        return BuiltInRegistries.ITEM.getValue(Content.id(path));
    }

    private static void cards(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos port = helper.absolutePos(new BlockPos(1, 60, 1));
        BlockPos at = port.above();
        level.setBlockAndUpdate(port, module("energy_interface", Direction.UP));
        level.setBlockAndUpdate(at, block("energy_shield").defaultBlockState().setValue(ShieldBlock.RADIUS, 3));
        EnergyInterfaceBlockEntity store = (EnergyInterfaceBlockEntity) level.getBlockEntity(port);
        ShieldBlockEntity emitter = (ShieldBlockEntity) level.getBlockEntity(at);
        entities(level, at);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 2.5);
        Breathing breathing = Breathing.of(level.getServer());
        check(helper, emitter.charge() == 0 && emitter.capacity(breathing) == 2000
                && emitter.recharge(breathing) == 5, "a new one is empty, with no cards");
        ShieldMenu window = new ShieldMenu(1, player.getInventory(), level, at, level.getBlockState(at).getBlock());
        player.getInventory().setItem(9, new ItemStack(item("advanced_capacity_card"), 1));
        player.getInventory().setItem(10, new ItemStack(item("elite_recharge_card")));
        player.getInventory().setItem(11, new ItemStack(Items.DIRT));
        // The places of the cards come first, then the player's things, row by row.
        window.quickMoveStack(player, 3);
        window.quickMoveStack(player, 4);
        window.quickMoveStack(player, 5);
        check(helper, emitter.cards().countItem(item("advanced_capacity_card")) == 1
                && emitter.cards().countItem(item("elite_recharge_card")) == 1
                && emitter.cards().countItem(Items.DIRT) == 0 && player.getInventory().getItem(9).isEmpty() && player.getInventory().getItem(10).isEmpty(),
                "only cards go in, one to a slot");
        check(helper, !window.slots.get(0).mayPlace(new ItemStack(item("recharge_card")))
                && window.slots.get(0).mayPlace(new ItemStack(item("netherite_capacity_card")))
                && !window.slots.get(1).mayPlace(new ItemStack(item("capacity_card"))), "each slot takes its kind");
        check(helper, emitter.capacity(breathing) == 6000 && emitter.recharge(breathing) == 65, "cards add");
        long[] then = new long[1];
        helper.startSequence()
                .thenExecute(() -> store.insert(EnergyInterfaceBlockEntity.CAPACITY))
                .thenIdle(5)
                .thenExecute(() -> then[0] = emitter.charge())
                .thenIdle(10)
                .thenExecute(() -> {
                    check(helper, emitter.charge() - then[0] == 650, "fills at its rate: " + (emitter.charge() - then[0]));
                    // Only what standing does not need goes into the charge.
                    then[0] = emitter.charge();
                    store.store(231);
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    
                    check(helper, store.stored() == 113, "the next tick's 113 stay: " + store.stored());
                    check(helper, emitter.charge() - then[0] == 5, "only the rest: " + (emitter.charge() - then[0]));
                    then[0] = emitter.charge();
                    store.insert(EnergyInterfaceBlockEntity.CAPACITY);
                    var saved = emitter.saveWithFullMetadata(level.registryAccess());
                    var copy = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(at,
                            level.getBlockState(at), saved, level.registryAccess());
                    check(helper, copy instanceof ShieldBlockEntity loaded && loaded.charge() == then[0]
                            && loaded.cards().countItem(item("advanced_capacity_card")) == 1
                            && loaded.cards().countItem(item("elite_recharge_card")) == 1, "kept over a save");
                    emitter.cards().setItem(0, ItemStack.EMPTY);
                    emitter.charge(5000);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    check(helper, emitter.charge() == 2000, "a card out takes its room: " + emitter.charge());
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    emitter.charge(1);
                    Vec3 middle = Vec3.atCenterOf(at);
                    Arrow coming = new Arrow(level, middle.x + 4, middle.y + 1, middle.z, new ItemStack(Items.ARROW),
                            null);
                    coming.setNoGravity(true);
                    coming.setDeltaMovement(-1.5, 0, 0);
                    level.addFreshEntity(coming);
                })
                .thenIdle(20)
                .thenExecute(() -> check(helper, emitter.charge() == 0, "nothing goes in while it recovers: "
                        + emitter.charge()))
                // The ten seconds of the settings, and a little.
                .thenIdle(200)
                .thenExecute(() -> check(helper, emitter.charge() > 0, "it fills again afterwards"))
                .thenExecute(() -> {
                    // Taken away without breaking, the item made of it carries them.
                    ItemStack taken = new ItemStack(block("energy_shield"));
                    taken.applyComponents(((ShieldBlockEntity) level.getBlockEntity(at)).collectComponents());
                    ShieldBlockEntity again = new ShieldBlockEntity(at, level.getBlockState(at));
                    again.applyComponentsFromItemStack(taken);
                    check(helper, again.cards().countItem(item("elite_recharge_card")) == 1, "and with the item");
                    level.destroyBlock(at, true);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4));
                    int count = dropped.stream().mapToInt(item -> ShieldBlockEntity.isCard(item.getItem())
                            ? item.getItem().getCount() : 0).sum();
                    check(helper, count == 1, "the cards drop, once: " + count);
                    check(helper, dropped.stream().anyMatch(item -> item.getItem().is(block("energy_shield").asItem()))
                            && dropped.stream().allMatch(item -> !item.getItem().has(DataComponents.CONTAINER)
                            || item.getItem().get(DataComponents.CONTAINER).equals(ItemContainerContents.EMPTY)),
                            "and are not in the emitter too");
                    dropped.forEach(ItemEntity::discard);
                })
                .thenSucceed();
    }

    private static void bullets(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 280, 1));
        entities(level, at);
        Vec3 from = Vec3.atCenterOf(at);
        Pig iron = pig(level, from.x + 4, at.getY(), from.z);
        Pig netherite = pig(level, from.x + 4, at.getY(), from.z + 3);
        float healthy = iron.getHealth();
        helper.runAfterDelay(10, () -> {
            for (var pair : List.of(Map.entry("iron_bullet", 0), Map.entry("netherite_bullet", 3))) {
                ItemStack round = new ItemStack(BuiltInRegistries.ITEM.getValue(Content.id(pair.getKey())));
                level.addFreshEntity(Shots.make(level, null, round, new Vec3(from.x, at.getY() + 0.4,
                        from.z + pair.getValue()), new Vec3(1, 0, 0)));
            }
            helper.runAfterDelay(6, () -> {
                check(helper, iron.getHealth() == healthy - 8, "iron: " + iron.getHealth());
                check(helper, !netherite.isAlive(), "netherite kills a pig: " + netherite.getHealth());
                iron.discard();
                helper.succeed();
            });
        });
    }

    private static ControllerBlockEntity controller(ServerLevel level, BlockPos at, Direction way, int distance,
                                                    BlockPos... blocks) {
        level.setBlockAndUpdate(at, block("motion_controller").defaultBlockState());
        ControllerBlockEntity controller = (ControllerBlockEntity) level.getBlockEntity(at);
        for (BlockPos pos : blocks) {
            controller.group().blocks().add(controller.local(pos));
        }
        controller.moves(way, distance);
        return controller;
    }

    private static boolean is(ServerLevel level, BlockPos pos, Block block) {
        return level.getBlockState(pos).is(block);
    }

    private static void moves(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 3, 1));
        BlockPos low = at.offset(2, 0, 0);
        BlockPos high = low.above();
        level.setBlockAndUpdate(low, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(high, Blocks.OAK_PLANKS.defaultBlockState());
        ControllerBlockEntity controller = controller(level, at, Direction.UP, 1, low, high);

        check(helper, now(level, controller) == null && controller.open(), "opens");
        check(helper, level.getBlockState(low).isAir() && is(level, high, Blocks.STONE)
                && is(level, high.above(), Blocks.OAK_PLANKS), "into its own place too");
        check(helper, now(level, controller) == null && !controller.open(), "closes");
        check(helper, is(level, low, Blocks.STONE) && is(level, high, Blocks.OAK_PLANKS)
                && level.getBlockState(high.above()).isAir(), "as before");

        level.setBlockAndUpdate(high.above(), Blocks.DIRT.defaultBlockState());
        check(helper, "blocked".equals(now(level, controller)) && is(level, low, Blocks.STONE)
                && is(level, high.above(), Blocks.DIRT), "nothing moves into a block");
        level.setBlockAndUpdate(high.above(), Blocks.AIR.defaultBlockState());
        Pig pig = pig(level, high.getX() + 0.5, high.getY() + 1, high.getZ() + 0.5);
        check(helper, "occupied".equals(now(level, controller)), "nor into a pig");
        pig.discard();

        // A torch on a block of the group would fall off; a button that is picked goes along, unpressed.
        BlockPos torch = low.offset(1, 0, 0);
        level.setBlockAndUpdate(torch, Blocks.WALL_TORCH.defaultBlockState()
                .setValue(WallTorchBlock.FACING, Direction.EAST));
        check(helper, "hangs".equals(now(level, controller)) && !controller.open()
                && is(level, torch, Blocks.WALL_TORCH) && is(level, low, Blocks.STONE)
                && is(level, high, Blocks.OAK_PLANKS), "a torch holds it back");
        BlockState button = Blocks.STONE_BUTTON.defaultBlockState()
                .setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.EAST);
        level.setBlockAndUpdate(torch, button.setValue(ButtonBlock.POWERED, true));
        check(helper, "hangs".equals(now(level, controller)), "so does a button that is not picked");
        controller.group().blocks().add(controller.local(torch));
        check(helper, now(level, controller) == null && is(level, torch.above(), Blocks.STONE_BUTTON)
                && !level.getBlockState(torch.above()).getValue(ButtonBlock.POWERED), "a picked one comes");
        // A button picked without what it hangs on cannot go.
        check(helper, now(level, controller) == null, "back");
        controller.group().blocks().remove(controller.local(low));
        check(helper, "hangs".equals(now(level, controller)) && is(level, torch, Blocks.STONE_BUTTON),
                "not without its hold");
        controller.group().blocks().remove(controller.local(torch));
        controller.group().blocks().add(controller.local(low));
        level.setBlockAndUpdate(torch, Blocks.AIR.defaultBlockState());

        // What was broken while open stays gone; what replaced it goes back instead.
        check(helper, now(level, controller) == null, "open");
        level.setBlockAndUpdate(high, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(high.above(), Blocks.GLASS.defaultBlockState());
        check(helper, now(level, controller) == null && level.getBlockState(low).isAir()
                && is(level, high, Blocks.GLASS) && level.getBlockState(high.above()).isAir(), "the real state");

        // Where it goes and whether it is open are saved.
        controller.moves(Direction.WEST, 4);
        controller.open(true);
        var read = (ControllerBlockEntity) BlockEntity.loadStatic(at, level.getBlockState(at),
                controller.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        check(helper, read.open() && read.distance() == 4 && read.way() == Direction.WEST, "saved");
        controller.open(false);

        // Turned a quarter, a way to the east is a way to the south.
        controller.moves(Direction.EAST, 3);
        level.setBlockAndUpdate(at, level.getBlockState(at).rotate(Rotation.CLOCKWISE_90));
        controller = (ControllerBlockEntity) level.getBlockEntity(at);
        check(helper, controller.way() == Direction.SOUTH && controller.distance() == 3, "turned with it");

        // A signal that comes on moves it once; keeping it or losing it does nothing.
        BlockPos door = at.offset(0, 0, 3);
        level.setBlockAndUpdate(door, Blocks.STONE.defaultBlockState());
        controller.group().blocks().clear();
        controller.group().blocks().add(controller.local(door));
        controller.moves(Direction.UP, 2);
        BlockPos signal = at.offset(-1, 0, 0);
        level.setBlockAndUpdate(signal, Blocks.REDSTONE_BLOCK.defaultBlockState());
        helper.runAfterDelay(20, () -> {
            check(helper, is(level, door.above(2), Blocks.STONE), "the signal opened it");
            level.setBlockAndUpdate(signal, Blocks.AIR.defaultBlockState());
            helper.runAfterDelay(20, () -> {
                check(helper, is(level, door.above(2), Blocks.STONE), "it stays open");
                level.setBlockAndUpdate(signal, Blocks.REDSTONE_BLOCK.defaultBlockState());
                helper.runAfterDelay(20, () -> {
                    check(helper, is(level, door, Blocks.STONE), "the next signal closed it");
                    helper.succeed();
                });
            });
        });
    }

    private static void repaired(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Two places in neighbouring chunks, as only those can be written apart.
        BlockPos base = helper.absolutePos(new BlockPos(0, 6, 0));
        BlockPos at = new BlockPos((base.getX() & ~15) + 15, base.getY(), base.getZ());
        BlockPos one = at.above();
        BlockPos two = at.above(2);
        level.setChunkForced((at.getX() >> 4) + 1, at.getZ() >> 4, true);
        level.setBlockAndUpdate(one, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(two, Blocks.OAK_PLANKS.defaultBlockState());
        ControllerBlockEntity controller = controller(level, at, Direction.EAST, 1, one, two);
        check(helper, now(level, controller) == null, "opens");
        var kept = Journal.read(level.getServer()).stream()
                .filter(movement -> movement.controller().pos().equals(at)).toList();
        check(helper, kept.size() == 1 && kept.getFirst().open() && kept.getFirst().changes().size() == 4, "journaled");

        // As if only the chunk the blocks came from had been written: they would be lost.
        level.setBlockAndUpdate(one.east(), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(two.east(), Blocks.AIR.defaultBlockState());
        controller.open(false);
        Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(at));
        check(helper, level.getBlockState(one).isAir() && level.getBlockState(two).isAir()
                && is(level, one.east(), Blocks.STONE) && is(level, two.east(), Blocks.OAK_PLANKS), "finished, not lost");
        check(helper, controller.open(), "and known as open");

        // As if only the chunk they went to had been written: they would be doubled.
        level.setBlockAndUpdate(one, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(two, Blocks.OAK_PLANKS.defaultBlockState());
        Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(at));
        check(helper, level.getBlockState(one).isAir() && level.getBlockState(two).isAir()
                && is(level, one.east(), Blocks.STONE) && is(level, two.east(), Blocks.OAK_PLANKS),
                "finished, not doubled");

        // As if none had been written.
        level.setBlockAndUpdate(one.east(), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(two.east(), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(one, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(two, Blocks.OAK_PLANKS.defaultBlockState());
        Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(at));
        check(helper, is(level, one, Blocks.STONE) && level.getBlockState(one.east()).isAir() && !controller.open(),
                "taken back");

        // A row moved along itself, over the chunk border: one place is left by a block and filled by another.
        BlockPos row = at.offset(-1, 3, 0);
        level.setBlockAndUpdate(row, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(row.east(), Blocks.STONE.defaultBlockState());
        controller.group().blocks().clear();
        controller.group().blocks().add(controller.local(row));
        controller.group().blocks().add(controller.local(row.east()));
        check(helper, now(level, controller) == null, "a row along itself");
        Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(at));
        check(helper, level.getBlockState(row).isAir() && is(level, row.east(), Blocks.STONE)
                && is(level, row.east(2), Blocks.STONE) && controller.open(), "left whole");
        // The chunk in the east written, the other not.
        level.setBlockAndUpdate(row, Blocks.STONE.defaultBlockState());
        Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(at));
        check(helper, level.getBlockState(row).isAir() && is(level, row.east(), Blocks.STONE)
                && is(level, row.east(2), Blocks.STONE), "neither doubled nor lost");
        helper.succeed();
    }

    private static void old(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(0, 12, 0));
        BlockPos at = new BlockPos((base.getX() & ~15) + 15, base.getY(), base.getZ() + 4);
        BlockPos from = at.above();
        BlockPos to = from.east();
        level.setChunkForced(to.getX() >> 4, to.getZ() >> 4, true);
        controller(level, at, Direction.EAST, 1, from);
        // A movement that a save has long covered.
        var stone = Blocks.STONE.defaultBlockState();
        var away = Blocks.AIR.defaultBlockState();
        var changes = List.of(new Change(from, stone, away), new Change(to, away, stone));
        long then = level.getGameTime() - 1000;
        check(helper, Journal.write(level.getServer(), new Journal.Movement(
                GlobalPos.of(level.dimension(), at), then, true, changes, Optional.empty())), "written");
        // Since then a player mined the open door and kept it.
        level.setBlockAndUpdate(from, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(to, Blocks.AIR.defaultBlockState());
        Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(at));
        check(helper, level.getBlockState(to).isAir(), "not given back");
        // Or built another stone where it used to stand.
        level.setBlockAndUpdate(from, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(to, Blocks.STONE.defaultBlockState());
        Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(at));
        check(helper, is(level, from, Blocks.STONE), "not taken away");
        helper.succeed();
    }

    private static void hundred(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 16, 1));
        List<BlockPos> door = List.of(at.offset(2, 0, 0), at.offset(3, 0, 0), at.offset(2, 1, 0),
                at.offset(3, 1, 0));
        level.setBlockAndUpdate(door.get(0), Blocks.OAK_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.EAST));
        level.setBlockAndUpdate(door.get(1), Blocks.OAK_SLAB.defaultBlockState());
        level.setBlockAndUpdate(door.get(2), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(door.get(3), Blocks.GLASS.defaultBlockState());
        ControllerBlockEntity controller = controller(level, at, Direction.EAST, 1,
                door.toArray(BlockPos[]::new));
        List<BlockPos> around = BlockPos.betweenClosedStream(at.offset(1, -1, -1), at.offset(5, 2, 1))
                .map(BlockPos::immutable).toList();
        List<BlockState> start = around.stream().map(level::getBlockState).toList();
        for (int i = 0; i < 200; i++) {
            check(helper, now(level, controller) == null, "movement " + i);
        }
        check(helper, !controller.open() && around.stream().map(level::getBlockState).toList().equals(start),
                "as at the start");
        helper.succeed();
    }

    private static void lamp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 20, 1));
        BlockPos lamp = at.offset(3, 0, 0);
        level.setBlockAndUpdate(lamp.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(lamp, Blocks.REDSTONE_LAMP.defaultBlockState()
                .setValue(RedstoneLampBlock.LIT, true));
        ControllerBlockEntity controller = controller(level, at, Direction.EAST, 3, lamp);
        check(helper, now(level, controller) == null, "carried");
        helper.runAfterDelay(10, () -> {
            check(helper, is(level, lamp.east(3), Blocks.REDSTONE_LAMP)
                    && !level.getBlockState(lamp.east(3)).getValue(RedstoneLampBlock.LIT), "and dark there");
            helper.succeed();
        });
    }

    /** A movement with no wait: sets off and arrives. */
    private static String now(ServerLevel level, ControllerBlockEntity controller) {
        String no = Motion.move(level, controller);
        Motion.finish(level, controller);
        return no;
    }

    private static void onTheWay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 24, 1));
        BlockPos from = at.offset(2, 0, 0);
        BlockPos to = from.above(4);
        Block held = block("moving_part");
        level.setBlockAndUpdate(from, Blocks.STONE.defaultBlockState());
        ControllerBlockEntity controller = controller(level, at, Direction.UP, 4, from);
        check(helper, Motion.move(level, controller) == null && controller.moving().duration() == 20, "sets off");
        check(helper, is(level, from, held) && is(level, to, held) && !controller.open(), "both ends are held");

        // Saved half way, it goes on where it was.
        var read = (ControllerBlockEntity) BlockEntity.loadStatic(at, level.getBlockState(at),
                controller.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        check(helper, controller.moving().equals(read.moving()), "saved on the way");

        // A crash now: the journal finishes it.
        Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(at));
        check(helper, level.getBlockState(from).isAir() && is(level, to, Blocks.STONE) && controller.open()
                && controller.moving() == null, "finished after a crash");
        check(helper, Motion.move(level, controller) == null, "back again");
        helper.runAfterDelay(8, () -> {
            check(helper, is(level, from, held) && controller.moving() != null, "not there yet");
            check(helper, Motion.move(level, controller) == null && controller.moving().open(), "turned back");
            // Eight ticks done, eight ticks back.
            helper.runAfterDelay(12, () -> {
                check(helper, is(level, to, Blocks.STONE) && level.getBlockState(from).isAir() && controller.open()
                        && controller.moving() == null, "back where it came from");
                // Broken on the way, the controller lets the group arrive.
                Motion.move(level, controller);
                level.destroyBlock(at, false);
                check(helper, is(level, from, Blocks.STONE) && level.getBlockState(to).isAir(), "arrived at once");
                helper.succeed();
            });
        });
    }

    private static void traps(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 28, 1));
        BlockPos wall = at.offset(2, 0, 0);
        BlockPos button = wall.offset(1, 0, 0);
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(button, Blocks.STONE_BUTTON.defaultBlockState()
                .setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.EAST));
        ControllerBlockEntity controller = controller(level, at, Direction.UP, 3, wall, button);
        Pig pig = pig(level, button.getX() + 0.5, button.getY(), button.getZ() + 0.5);
        check(helper, Motion.move(level, controller) == null, "nobody is in the way of a button");
        check(helper, !level.getBlockState(button).getValue(MovingBlock.SOLID)
                && level.getBlockState(wall).getValue(MovingBlock.SOLID), "and its place holds nothing");
        Motion.finish(level, controller);
        pig.discard();

        BlockPos slab = at.offset(0, 0, 3);
        level.setBlockAndUpdate(slab, Blocks.STONE_SLAB.defaultBlockState());
        controller = controller(level, at.offset(0, 0, 2), Direction.UP, 3, slab);
        Pig standing = pig(level, slab.getX() + 0.5, slab.getY() + 0.5, slab.getZ() + 0.5);
        check(helper, "occupied".equals(Motion.move(level, controller)), "a pig on a slab is in the way");
        standing.discard();
        helper.succeed();
    }

    private static void copied(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 32, 1));
        BlockPos from = at.offset(2, 0, 0);
        level.setBlockAndUpdate(from, Blocks.STONE.defaultBlockState());
        ControllerBlockEntity controller = controller(level, at, Direction.UP, 2, from);
        check(helper, Motion.move(level, controller) == null, "on its way");
        var data = controller.saveWithFullMetadata(level.registryAccess());
        BlockPos other = at.offset(0, 0, 3);
        level.setBlockAndUpdate(other, block("motion_controller").defaultBlockState());
        level.setBlockEntity(BlockEntity.loadStatic(other, level.getBlockState(other), data, level.registryAccess()));
        ControllerBlockEntity copy = (ControllerBlockEntity) level.getBlockEntity(other);
        check(helper, copy.moving() != null, "copied with the movement");
        Motion.finish(level, copy);
        check(helper, copy.moving() == null && is(level, from, block("moving_part"))
                && is(level, from.above(2), block("moving_part")), "which it leaves alone");
        level.destroyBlock(other, false);
        check(helper, level.getEntitiesOfClass(ItemEntity.class, new AABB(from).inflate(3)).isEmpty(), "no items");
        Motion.finish(level, controller);
        check(helper, is(level, from.above(2), Blocks.STONE) && level.getBlockState(from).isAir(), "the real one does");
        helper.succeed();
    }

    private static void latest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 36, 1));
        BlockPos middle = at.offset(2, 0, 0);
        BlockPos east = middle.east();
        BlockPos high = middle.above(2);
        level.setBlockAndUpdate(east, Blocks.STONE.defaultBlockState());
        ControllerBlockEntity controller = controller(level, at, Direction.WEST, 1, east);
        check(helper, now(level, controller) == null, "into the middle");
        // Set up anew: the block now goes from the middle upwards.
        controller.open(false);
        controller.group().blocks().clear();
        controller.group().blocks().add(controller.local(middle));
        controller.moves(Direction.UP, 2);
        check(helper, Motion.move(level, controller) == null, "and off again");
        for (boolean arrived : new boolean[] {false, true}) {
            Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(at));
            check(helper, level.getBlockState(middle).isAir() && is(level, high, Blocks.STONE)
                    && level.getBlockState(east).isAir() && controller.open() && controller.moving() == null,
                    "one block, where it went last, " + arrived);
        }
        helper.succeed();
    }

    /** A door two wide and three tall that goes so way into marked blocks next to it. */
    private record Door(BlockPos at, List<BlockPos> blocks, List<BlockState> states, List<BlockPos> floors,
                        ControllerBlockEntity controller) {
        static Door build(GameTestHelper helper, int y, Direction way) {
            ServerLevel level = helper.getLevel();
            BlockPos at = helper.absolutePos(new BlockPos(1, y, 1));
            Direction across = way.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
            BlockPos corner = at.offset(3, 3, 3);
            List<BlockPos> blocks = new ArrayList<>();
            List<BlockState> states = new ArrayList<>();
            List<BlockPos> floors = new ArrayList<>();
            for (int wide = 0; wide < 2; wide++) {
                for (int tall = 0; tall < 3; tall++) {
                    BlockPos pos = corner.relative(across, wide).relative(way.getOpposite(), tall);
                    BlockState state = tall == 1 ? Blocks.OAK_STAIRS.defaultBlockState()
                            .setValue(StairBlock.FACING, Direction.EAST) : Blocks.OAK_PLANKS.defaultBlockState();
                    level.setBlockAndUpdate(pos, state);
                    blocks.add(pos);
                    states.add(state);
                }
                BlockPos floor = corner.relative(across, wide).relative(way);
                level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
                floors.add(floor);
            }
            ControllerBlockEntity controller = AstraFabricaGameTests.controller(level, at, way, 1,
                    blocks.toArray(BlockPos[]::new));
            floors.forEach(floor -> controller.group().marks().put(controller.local(floor),
                    level.getBlockState(floor)));
            controller.hides(true);
            return new Door(at, blocks, states, floors, controller);
        }

        boolean closed(ServerLevel level) {
            for (int i = 0; i < blocks.size(); i++) {
                if (level.getBlockState(blocks.get(i)) != states.get(i)) {
                    return false;
                }
            }
            return floors.stream().allMatch(floor -> level.getBlockState(floor).is(Blocks.STONE));
        }

        boolean open(ServerLevel level) {
            return blocks.stream().allMatch(pos -> level.getBlockState(pos).isAir())
                    && floors.stream().allMatch(floor -> level.getBlockState(floor).is(block("folded")));
        }
    }

    private static int items(ServerLevel level, BlockPos near, Block of) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(near).inflate(8), item -> item.getItem()
                .is(of.asItem())).stream().mapToInt(item -> item.getItem().getCount()).sum();
    }

    private static void hides(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int y = 42;
        for (Direction way : new Direction[] {Direction.DOWN, Direction.EAST, Direction.UP}) {
            Door door = Door.build(helper, y, way);
            y += 8;
            for (int i = 0; i < (way == Direction.DOWN ? 100 : 2); i++) {
                String no = now(level, door.controller());
                check(helper, no == null && door.open(level) && door.controller().stored() != null,
                        way + " opens " + i + " " + no);
                no = now(level, door.controller());
                check(helper, no == null && door.closed(level) && door.controller().stored() == null,
                        way + " closes " + i + " " + no);
            }
            now(level, door.controller());
            var read = (ControllerBlockEntity) BlockEntity.loadStatic(door.at(), level.getBlockState(door.at()),
                    door.controller().saveWithFullMetadata(level.registryAccess()), level.registryAccess());
            check(helper, read.hides() && door.controller().stored().equals(read.stored()), way + " saved open");
        }
        helper.succeed();
    }

    private static void hiddenCrash(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Door door = Door.build(helper, 68, Direction.DOWN);
        BlockPos at = door.at();
        var before = door.controller().saveWithFullMetadata(level.registryAccess());
        now(level, door.controller());
        // The blocks were written, the controller was not: the door would be lost.
        level.setBlockEntity(BlockEntity.loadStatic(at, level.getBlockState(at), before, level.registryAccess()));
        ControllerBlockEntity old = (ControllerBlockEntity) level.getBlockEntity(at);
        check(helper, !old.open(), "the controller knows nothing");
        Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(at));
        check(helper, old.open() && old.stored() != null && door.open(level), "until the journal tells it");
        // The controller was written, the blocks were not: the door would be doubled.
        for (int i = 0; i < door.blocks().size(); i++) {
            level.setBlockAndUpdate(door.blocks().get(i), door.states().get(i));
        }
        door.floors().forEach(floor -> level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState()));
        Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(at));
        check(helper, !old.open() && old.stored() == null && door.closed(level), "it forgets what it held");
        helper.succeed();
    }

    private static void hidingCrash(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Door door = Door.build(helper, 132, Direction.DOWN);
        check(helper, Motion.move(level, door.controller()) == null, "opening");
        Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(door.at()));
        check(helper, door.open(level) && door.controller().open() && door.controller().moving() == null,
                "arrived, floors and all");
        check(helper, now(level, door.controller()) == null && door.closed(level), "and closes");
        helper.succeed();
    }

    private static void brokenCrash(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (boolean controllerToo : new boolean[] {true, false}) {
            Door door = Door.build(helper, controllerToo ? 140 : 148, Direction.DOWN);
            BlockPos at = door.at();
            now(level, door.controller());
            var saved = door.controller().saveWithFullMetadata(level.registryAccess());
            BlockState controller = level.getBlockState(at);
            level.destroyBlock(at, false);
            // Nothing of the breaking was written: blocks as while open, and the controller too or not.
            door.blocks().forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
            door.floors().forEach(pos -> level.setBlockAndUpdate(pos, block("folded").defaultBlockState()));
            if (controllerToo) {
                level.setBlockAndUpdate(at, controller);
                level.setBlockEntity(BlockEntity.loadStatic(at, controller, saved, level.registryAccess()));
            }
            Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(at));
            if (controllerToo) {
                var kept = (ControllerBlockEntity) level.getBlockEntity(at);
                check(helper, kept.open() && kept.stored() != null && door.open(level), "still open and known");
                check(helper, now(level, kept) == null && door.closed(level), "and closes");
            } else {
                check(helper, door.closed(level), "with no controller left the door is put back");
            }
        }
        helper.succeed();
    }

    private static void broken(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Door door = Door.build(helper, 76, Direction.DOWN);
        now(level, door.controller());
        level.destroyBlock(door.at(), false);
        check(helper, door.closed(level), "everything comes back");
        check(helper, items(level, door.blocks().getFirst(), Blocks.OAK_PLANKS) == 0, "and nothing drops");

        door = Door.build(helper, 92, Direction.DOWN);
        now(level, door.controller());
        level.setBlockAndUpdate(door.blocks().getFirst(), Blocks.GLASS.defaultBlockState());
        level.destroyBlock(door.at(), false);
        check(helper, is(level, door.blocks().getFirst(), Blocks.GLASS), "what was built stays");
        check(helper, items(level, door.blocks().getFirst(), Blocks.OAK_PLANKS) == 1, "the block it replaced drops");
        check(helper, is(level, door.blocks().get(2), Blocks.OAK_PLANKS)
                && is(level, door.floors().getFirst(), Blocks.STONE), "the rest comes back");
        helper.succeed();
    }

    private static void waitsForFloor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Door door = Door.build(helper, 108, Direction.DOWN);
        ControllerBlockEntity controller = door.controller();
        now(level, controller);
        level.setBlockAndUpdate(door.blocks().get(1), Blocks.GLASS.defaultBlockState());
        check(helper, "blocked".equals(Motion.move(level, controller)), "something built in the doorway");
        level.setBlockAndUpdate(door.blocks().get(1), Blocks.AIR.defaultBlockState());
        check(helper, now(level, controller) == null && door.closed(level), "closes once it is gone");

        check(helper, Motion.move(level, controller) == null, "opening");
        BlockPos floor = door.floors().getFirst();
        level.setBlockAndUpdate(floor, Blocks.AIR.defaultBlockState());
        Motion.finish(level, controller);
        check(helper, controller.moving() != null && !controller.moving().open(), "turns back without its floor");
        // Another signal on the way back sends it forth; it must still know its blocks.
        check(helper, Motion.move(level, controller) == null && controller.moving().open(), "forth again");
        Motion.finish(level, controller);
        check(helper, controller.moving() != null && !controller.moving().open(), "and back again");
        Motion.finish(level, controller);
        check(helper, !controller.open() && controller.stored() == null && level.getBlockState(floor).isAir()
                && door.blocks().stream().allMatch(pos -> !level.getBlockState(pos).isAir()), "whole, floor as left");
        check(helper, "no_floor".equals(Motion.move(level, controller)) || "bad_floor".equals(
                Motion.move(level, controller)), "and does not open again");
        helper.succeed();
    }

    private static void openCopy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Door door = Door.build(helper, 116, Direction.DOWN);
        now(level, door.controller());
        BlockPos other = door.at().offset(0, 0, 8);
        level.setBlockAndUpdate(other, block("motion_controller").defaultBlockState());
        level.setBlockEntity(BlockEntity.loadStatic(other, level.getBlockState(other),
                door.controller().saveWithFullMetadata(level.registryAccess()), level.registryAccess()));
        ControllerBlockEntity copy = (ControllerBlockEntity) level.getBlockEntity(other);
        Motion.move(level, copy);
        check(helper, copy.stored() == null && !copy.open() && copy.moving() == null && door.open(level),
                "the copy holds nothing and changes nothing");
        level.destroyBlock(other, false);
        check(helper, items(level, door.blocks().getFirst(), Blocks.OAK_PLANKS) == 0, "no items");
        check(helper, now(level, door.controller()) == null && door.closed(level), "the real one still closes");
        helper.succeed();
    }

    private static void replaces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 124, 1));
        BlockPos from = at.offset(2, 0, 0);
        BlockPos to = from.above();
        BlockState slab = Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        level.setBlockAndUpdate(from, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(to, slab);
        ControllerBlockEntity controller = controller(level, at, Direction.UP, 1, from);
        check(helper, "blocked".equals(Motion.move(level, controller)), "not what was not marked");
        controller.group().marks().put(controller.local(to), Blocks.DIRT.defaultBlockState());
        check(helper, "blocked".equals(Motion.move(level, controller)), "nor what has changed since");
        controller.group().marks().put(controller.local(to), slab);
        check(helper, now(level, controller) == null && is(level, to, Blocks.OAK_PLANKS)
                && level.getBlockState(from).isAir() && controller.stored() != null, "takes its place");
        check(helper, now(level, controller) == null && level.getBlockState(to) == slab
                && is(level, from, Blocks.OAK_PLANKS) && controller.stored() == null, "and gives it back");
        now(level, controller);
        level.destroyBlock(at, false);
        check(helper, level.getBlockState(to) == slab && is(level, from, Blocks.OAK_PLANKS),
                "also without its controller");
        helper.succeed();
    }

    private static void fits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Moving.Drawn> drawn = new ArrayList<>();
        BlockState state = Blocks.OAK_STAIRS.defaultBlockState();
        for (int i = 0; i < 4096; i++) {
            BlockPos from = new BlockPos(i & 15, i >> 8, i >> 4 & 15);
            drawn.add(new Moving.Drawn(from, from.above(32), state, Optional.of(from.below()), 0, 20, Direction.UP));
        }
        View view = View.of(new Moving(GlobalPos.of(level.dimension(), BlockPos.ZERO), 0, 20, true, drawn,
                List.of(), List.of(), Optional.empty()), null, List.of());
        int size = View.CODEC.encodeStart(NbtOps.INSTANCE, view).getOrThrow().sizeInBytes();
        check(helper, size < 200_000, "4096 blocks in " + size);
        helper.succeed();
    }

    /** A second group of a controller, which is left editing the first. */
    private static void second(ControllerBlockEntity controller, Direction way, int distance, BlockPos... blocks) {
        controller.edit(1);
        for (BlockPos pos : blocks) {
            controller.group().blocks().add(controller.local(pos));
        }
        controller.moves(way, distance);
        controller.edit(0);
    }

    private static void doubleDoor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 156, 1));
        BlockPos left = at.offset(3, 0, 0);
        BlockPos right = left.east();
        level.setBlockAndUpdate(left, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(right, Blocks.STONE.defaultBlockState());
        ControllerBlockEntity controller = controller(level, at, Direction.WEST, 1, left);
        second(controller, Direction.EAST, 1, right);
        for (int i = 0; i < 100; i++) {
            check(helper, now(level, controller) == null && is(level, left.west(), Blocks.OAK_PLANKS)
                    && is(level, right.east(), Blocks.STONE) && level.getBlockState(left).isAir()
                    && level.getBlockState(right).isAir(), "both open " + i);
            check(helper, now(level, controller) == null && is(level, left, Blocks.OAK_PLANKS)
                    && is(level, right, Blocks.STONE) && level.getBlockState(left.west()).isAir()
                    && level.getBlockState(right.east()).isAir(), "both closed " + i);
        }
        helper.succeed();
    }

    /** A cover that goes aside, and then gear that comes down to where it was. */
    private static ControllerBlockEntity gear(ServerLevel level, BlockPos at, BlockPos cover) {
        level.setBlockAndUpdate(cover, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(cover.above(), Blocks.STONE.defaultBlockState());
        ControllerBlockEntity controller = controller(level, at, Direction.EAST, 1, cover);
        second(controller, Direction.DOWN, 1, cover.above());
        controller.edit(1);
        controller.timing(5, 5);
        controller.edit(0);
        return controller;
    }

    private static void inTurn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 164, 1));
        BlockPos cover = at.offset(3, 0, 0);
        ControllerBlockEntity controller = gear(level, at, cover);
        check(helper, Motion.move(level, controller) == null && controller.moving().duration() == 10
                && delays(controller).equals(List.of(0, 5)), "cover first");
        Motion.finish(level, controller);
        check(helper, is(level, cover.east(), Blocks.OAK_PLANKS) && is(level, cover, Blocks.STONE)
                && level.getBlockState(cover.above()).isAir(), "gear where the cover was");
        check(helper, Motion.move(level, controller) == null && delays(controller).equals(List.of(5, 0)),
                "gear first on the way back");
        Motion.finish(level, controller);
        check(helper, is(level, cover, Blocks.OAK_PLANKS) && is(level, cover.above(), Blocks.STONE)
                && level.getBlockState(cover.east()).isAir(), "as before");
        Motion.move(level, controller);
        // Only the cover has set off; it comes back and the gear never leaves.
        helper.runAfterDelay(3, () -> {
            check(helper, Motion.move(level, controller) == null && !controller.moving().open()
                    && delays(controller).equals(List.of(5, 0)), "turned back");
            helper.runAfterDelay(8, () -> {
                check(helper, controller.moving() == null && !controller.open()
                        && is(level, cover, Blocks.OAK_PLANKS) && is(level, cover.above(), Blocks.STONE)
                        && level.getBlockState(cover.east()).isAir(), "closed in three ticks, not ten");
                helper.succeed();
            });
        });
    }

    private static List<Integer> delays(ControllerBlockEntity controller) {
        return controller.moving().drawn().stream().map(Moving.Drawn::delay).toList();
    }

    private static void allOrNone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 172, 1));
        BlockPos one = at.offset(3, 0, 0);
        BlockPos two = one.offset(0, 0, 2);
        level.setBlockAndUpdate(one, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(two, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(two.above(), Blocks.GLASS.defaultBlockState());
        ControllerBlockEntity controller = controller(level, at, Direction.UP, 1, one);
        second(controller, Direction.UP, 1, two);
        check(helper, "blocked".equals(Motion.move(level, controller)) && is(level, one, Blocks.OAK_PLANKS)
                && is(level, two, Blocks.STONE) && level.getBlockState(one.above()).isAir(), "nothing moved");
        // Two groups may not end in one place.
        controller.edit(1);
        controller.group().blocks().clear();
        controller.group().blocks().add(controller.local(one.above(2)));
        controller.moves(Direction.DOWN, 1);
        level.setBlockAndUpdate(one.above(2), Blocks.STONE.defaultBlockState());
        check(helper, "collide".equals(Motion.move(level, controller)), "not into one place");
        // Not even when one of them is gone: closing would look for both there.
        level.setBlockAndUpdate(one.above(2), Blocks.AIR.defaultBlockState());
        check(helper, "collide".equals(Motion.move(level, controller)), "nor for a block that is gone");
        // A block that is gone, over something that stays: closing would drag that into its place.
        controller.group().blocks().clear();
        controller.group().blocks().add(controller.local(one.above(4)));
        level.setBlockAndUpdate(one.above(3), Blocks.STONE.defaultBlockState());
        check(helper, "blocked".equals(Motion.move(level, controller)), "not over what stays");
        level.setBlockAndUpdate(one.above(3), Blocks.AIR.defaultBlockState());
        // A group that is gone is left out.
        check(helper, now(level, controller) == null && is(level, one.above(), Blocks.OAK_PLANKS), "the other goes");
        check(helper, now(level, controller) == null && is(level, one, Blocks.OAK_PLANKS)
                && level.getBlockState(one.above()).isAir() && level.getBlockState(one.above(4)).isAir(),
                "and comes back, once");
        helper.succeed();
    }

    private static void groupsCut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Door door = Door.build(helper, 180, Direction.DOWN);
        ControllerBlockEntity controller = door.controller();
        BlockPos extra = door.blocks().getFirst().offset(0, 0, 3);
        level.setBlockAndUpdate(extra, Blocks.GLASS.defaultBlockState());
        second(controller, Direction.UP, 2, extra);
        controller.edit(1);
        controller.timing(20, 5);
        controller.edit(0);
        check(helper, Motion.move(level, controller) == null, "both set off");
        Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(door.at()));
        check(helper, door.open(level) && is(level, extra.above(2), Blocks.GLASS)
                && level.getBlockState(extra).isAir() && controller.open(), "both arrived after a crash");
        check(helper, now(level, controller) == null && door.closed(level) && is(level, extra, Blocks.GLASS),
                "both close");
        check(helper, Motion.move(level, controller) == null, "off again");
        level.destroyBlock(door.at(), false);
        check(helper, door.closed(level) && is(level, extra.above(2), Blocks.GLASS)
                && level.getBlockState(extra).isAir(), "the hidden one returns, the shifted one arrives");
        helper.succeed();
    }

    private static void oneGroupSave(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 188, 1));
        ControllerBlockEntity controller = controller(level, at, Direction.DOWN, 1, at.offset(2, 0, 0));
        CompoundTag saved = controller.saveWithFullMetadata(level.registryAccess());
        // As a controller of one group was saved: the way, the distance and the kind beside the groups.
        CompoundTag group = saved.getListOrEmpty("groups").getCompoundOrEmpty(0);
        for (String key : new String[] {"way", "distance", "hides", "delay", "speed", "marks"}) {
            group.remove(key);
        }
        saved.putString("way", Direction.EAST.getSerializedName());
        saved.putInt("distance", 3);
        saved.putBoolean("hides", true);
        saved.remove("editing");
        var read = (ControllerBlockEntity) BlockEntity.loadStatic(at, level.getBlockState(at), saved,
                level.registryAccess());
        check(helper, read.groups().size() == 1 && read.group().blocks().equals(controller.group().blocks())
                && read.group().distance() == 3 && read.group().hides() && read.group().speed() == 5, "loads");

        // And an open door as that controller held it.
        Door door = Door.build(helper, 204, Direction.DOWN);
        now(level, door.controller());
        CompoundTag open = door.controller().saveWithFullMetadata(level.registryAccess());
        CompoundTag stored = open.getCompoundOrEmpty("stored");
        CompoundTag part = stored.getListOrEmpty("parts").getCompoundOrEmpty(0);
        for (String key : new String[] {"way", "distance", "held"}) {
            stored.put(key, part.get(key));
        }
        stored.remove("parts");
        level.setBlockEntity(BlockEntity.loadStatic(door.at(), level.getBlockState(door.at()), open,
                level.registryAccess()));
        var old = (ControllerBlockEntity) level.getBlockEntity(door.at());
        check(helper, old.stored() != null && now(level, old) == null && door.closed(level), "an open save closes");
        helper.succeed();
    }

    private static void nextGroup(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 196, 1));
        ControllerBlockEntity controller = controller(level, at, Direction.UP, 1);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        controller.own(player.getUUID());
        Selection.choose(level, player, at);
        player.setShiftKeyDown(true);
        Selection.choose(level, player, at);
        check(helper, controller.groups().size() == 1, "no new group after an empty one");
        controller.group().blocks().add(controller.local(at.east(2)));
        Selection.choose(level, player, at);
        check(helper, controller.groups().size() == 2 && controller.editing() == 1, "a second group");
        Selection.choose(level, player, at);
        check(helper, controller.editing() == 0 && Selection.chosen(player), "back to the first, still chosen");
        player.setShiftKeyDown(false);
        Selection.choose(level, player, at);
        check(helper, !Selection.chosen(player), "let go");
        helper.succeed();
    }

    /** Rows of different blocks, the first one at the end the telescope slides to. */
    private static final Block[] ROWS = {Blocks.STONE, Blocks.OAK_PLANKS, Blocks.GLASS, Blocks.DIRT, Blocks.COBBLESTONE};

    private record Gate(BlockPos at, List<BlockPos> blocks, ControllerBlockEntity controller) {
        /** Two columns of so many rows, sliding east. */
        static Gate build(GameTestHelper helper, int y, int rows) {
            ServerLevel level = helper.getLevel();
            BlockPos at = helper.absolutePos(new BlockPos(1, y, 1));
            BlockPos first = at.offset(8, 0, 0);
            List<BlockPos> blocks = new ArrayList<>();
            for (int row = 0; row < rows; row++) {
                for (int column = 0; column < 2; column++) {
                    BlockPos pos = first.offset(-row, column, 0);
                    level.setBlockAndUpdate(pos, ROWS[row].defaultBlockState());
                    blocks.add(pos);
                }
            }
            ControllerBlockEntity controller = AstraFabricaGameTests.controller(level, at, Direction.EAST, 1,
                    blocks.toArray(BlockPos[]::new));
            controller.kind(ControllerBlockEntity.Kind.TELESCOPE);
            return new Gate(at, blocks, controller);
        }

        BlockPos row(int row, int column) {
            return at.offset(8 - row, column, 0);
        }

        boolean closed(ServerLevel level) {
            return blocks.stream().allMatch(pos -> level.getBlockState(pos).is(ROWS[at.getX() + 8 - pos.getX()]));
        }

        /** The first rows stay, so many of them; all behind them are empty. */
        boolean open(ServerLevel level, int thickness, int rows) {
            return blocks.stream().allMatch(pos -> {
                int row = at.getX() + 8 - pos.getX();
                return row < thickness ? level.getBlockState(pos).is(ROWS[row]) : level.getBlockState(pos).isAir();
            });
        }
    }

    private static void telescope(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Gate gate = Gate.build(helper, 212, 4);
        for (int i = 0; i < 100; i++) {
            String no = now(level, gate.controller());
            check(helper, no == null && gate.open(level, 1, 4), "four rows into one " + i + " " + no);
            no = now(level, gate.controller());
            check(helper, no == null && gate.closed(level) && gate.controller().stored() == null,
                    "and back in order " + i + " " + no);
        }
        check(helper, Motion.move(level, gate.controller()) == null && gate.controller().moving().duration() == 15,
                "as long as the farthest row goes");
        // All rows set off together, and each stands once it has arrived.
        var view = com.universium.astrafabrica.motion.View.of(gate.controller().moving(), null, List.of());
        for (double time : new double[] {view.start() + 5, view.start() + 10}) {
            double farthest = 0;
            double[] gone = new double[view.from().length];
            int[] whole = new int[view.from().length];
            for (int i = 0; i < gone.length; i++) {
                whole[i] = BlockPos.of(view.from()[i]).distManhattan(BlockPos.of(view.to()[i]));
                gone[i] = view.along(i, time) * whole[i];
                farthest = Math.max(farthest, gone[i]);
            }
            for (int i = 0; i < gone.length; i++) {
                check(helper, Math.abs(gone[i] - Math.min(whole[i], farthest)) < 1.0E-6,
                        "moves as one " + whole[i] + " " + gone[i] + " of " + farthest);
            }
        }
        helper.runAfterDelay(7, () -> {
            check(helper, Motion.move(level, gate.controller()) == null, "turns back");
            helper.runAfterDelay(9, () -> {
                check(helper, !gate.controller().open() && gate.closed(level), "whole again");
                helper.succeed();
            });
        });
    }

    private static void slats(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Gate gate = Gate.build(helper, 220, 5);
        gate.controller().thickness(2);
        check(helper, now(level, gate.controller()) == null && gate.open(level, 2, 5), "slats of two rows");
        check(helper, now(level, gate.controller()) == null && gate.closed(level), "and back");

        // A column with a hole where the front row would be: the next row comes to stand there.
        Gate holed = Gate.build(helper, 228, 3);
        level.setBlockAndUpdate(holed.row(0, 0), Blocks.AIR.defaultBlockState());
        check(helper, now(level, holed.controller()) == null && is(level, holed.row(0, 0), Blocks.OAK_PLANKS)
                && is(level, holed.row(0, 1), Blocks.STONE) && level.getBlockState(holed.row(1, 0)).isAir(),
                "the gap is filled");
        check(helper, now(level, holed.controller()) == null && level.getBlockState(holed.row(0, 0)).isAir()
                && is(level, holed.row(1, 0), Blocks.OAK_PLANKS) && is(level, holed.row(2, 0), Blocks.GLASS),
                "and left as it was");
        helper.succeed();
    }

    private static void telescopeButton(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Gate gate = Gate.build(helper, 252, 3);
        BlockPos button = gate.row(0, 0).north();
        level.setBlockAndUpdate(button, Blocks.STONE_BUTTON.defaultBlockState()
                .setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.NORTH));
        gate.controller().group().blocks().add(gate.controller().local(button));
        check(helper, now(level, gate.controller()) == null, "opens with its button");
        level.setBlockAndUpdate(button, level.getBlockState(button).setValue(ButtonBlock.POWERED, true));
        check(helper, now(level, gate.controller()) == null
                && !level.getBlockState(button).getValue(ButtonBlock.POWERED), "a pressed button is let go");
        // What stands between the rows and the end stops it, though nothing would end there.
        level.setBlockAndUpdate(gate.row(1, 0).north(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(gate.row(2, 0).north(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(button, Blocks.AIR.defaultBlockState());
        gate.controller().group().blocks().remove(gate.controller().local(button));
        gate.controller().group().blocks().add(gate.controller().local(gate.row(2, 0).north()));
        check(helper, "blocked".equals(Motion.move(level, gate.controller())), "not through other blocks");
        helper.succeed();
    }

    private static void telescopeFloor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Gate gate = Gate.build(helper, 236, 4);
        for (int column = 0; column < 2; column++) {
            BlockPos floor = gate.row(-1, column);
            level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            gate.controller().group().marks().put(gate.controller().local(floor), Blocks.STONE.defaultBlockState());
        }
        check(helper, now(level, gate.controller()) == null && gate.open(level, 0, 4)
                && is(level, gate.row(-1, 0), block("folded")), "all of it goes in");
        check(helper, now(level, gate.controller()) == null && gate.closed(level)
                && is(level, gate.row(-1, 0), Blocks.STONE), "and comes out");
        helper.succeed();
    }

    private static void telescopeCut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Gate gate = Gate.build(helper, 244, 3);
        BlockPos at = gate.at();
        check(helper, Motion.move(level, gate.controller()) == null, "on its way");
        var read = (ControllerBlockEntity) BlockEntity.loadStatic(at, level.getBlockState(at),
                gate.controller().saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        check(helper, gate.controller().moving().equals(read.moving()), "saved on the way");
        Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(at));
        check(helper, gate.open(level, 1, 3) && gate.controller().open(), "arrived after a crash");
        read = (ControllerBlockEntity) BlockEntity.loadStatic(at, level.getBlockState(at),
                gate.controller().saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        check(helper, gate.controller().stored().equals(read.stored()), "saved open");
        // The front row broken while open: only that block is gone afterwards.
        level.setBlockAndUpdate(gate.row(0, 0), Blocks.AIR.defaultBlockState());
        check(helper, now(level, gate.controller()) == null && level.getBlockState(gate.row(0, 0)).isAir()
                && is(level, gate.row(0, 1), Blocks.STONE) && is(level, gate.row(2, 0), Blocks.GLASS), "one less");
        level.setBlockAndUpdate(gate.row(0, 0), Blocks.STONE.defaultBlockState());
        now(level, gate.controller());
        level.destroyBlock(at, false);
        check(helper, gate.closed(level), "all back without the controller");
        helper.succeed();
    }

    /**
     * A wing three wide from a hinge block, going east, with a stair and a log in it, and a frame around: a wall beside
     * the hinge and one past the free end. It opens to the south.
     */
    private record Wing(BlockPos at, BlockPos hinge, List<BlockState> states, ControllerBlockEntity controller) {
        static Wing build(GameTestHelper helper, int y) {
            ServerLevel level = helper.getLevel();
            BlockPos at = helper.absolutePos(new BlockPos(1, y, 1));
            BlockPos hinge = at.offset(4, 0, 4);
            List<BlockState> states = List.of(Blocks.OAK_PLANKS.defaultBlockState(),
                    Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH),
                    Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            for (int i = 0; i < 3; i++) {
                level.setBlockAndUpdate(hinge.east(i), states.get(i));
            }
            level.setBlockAndUpdate(hinge.west(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(hinge.east(3), Blocks.STONE.defaultBlockState());
            ControllerBlockEntity controller = AstraFabricaGameTests.controller(level, at, Direction.DOWN, 1,
                    hinge, hinge.east(), hinge.east(2));
            controller.kind(ControllerBlockEntity.Kind.ROTATE);
            controller.group().marks().put(controller.local(hinge), states.getFirst());
            return new Wing(at, hinge, states, controller);
        }

        boolean closed(ServerLevel level) {
            return level.getBlockState(hinge) == states.get(0) && level.getBlockState(hinge.east()) == states.get(1)
                    && level.getBlockState(hinge.east(2)) == states.get(2);
        }

        /** Swung to the south, a quarter turn: the stair and the log point the new way. */
        boolean open(ServerLevel level) {
            return level.getBlockState(hinge).is(Blocks.OAK_PLANKS)
                    && level.getBlockState(hinge.south()).getValue(StairBlock.FACING) == Direction.EAST
                    && level.getBlockState(hinge.south(2)).getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Z
                    && level.getBlockState(hinge.east()).isAir() && level.getBlockState(hinge.east(2)).isAir();
        }
    }

    private static void wing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wing wing = Wing.build(helper, 40);
        for (int i = 0; i < 100; i++) {
            String no = now(level, wing.controller());
            check(helper, no == null && wing.open(level), "swings out " + i + " " + no);
            no = now(level, wing.controller());
            check(helper, no == null && wing.closed(level), "and in " + i + " " + no);
        }
        // Turned with its controller, the same wing swings the other way of the world.
        check(helper, Motion.move(level, wing.controller()) == null
                && wing.controller().moving().duration() == 20, "a quarter in a second");
        helper.runAfterDelay(8, () -> {
            check(helper, Motion.move(level, wing.controller()) == null, "turns back");
            helper.runAfterDelay(10, () -> {
                check(helper, !wing.controller().open() && wing.closed(level), "whole again");
                helper.succeed();
            });
        });
    }

    private static void settings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wing wing = Wing.build(helper, 112);
        ControllerBlockEntity controller = wing.controller();
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer stranger = helper.makeMockServerPlayerInLevel();
        controller.own(owner.getUUID());
        owner.snapTo(wing.at().getX() + 0.5, wing.at().getY() + 1, wing.at().getZ() + 0.5);
        stranger.snapTo(wing.at().getX() + 0.5, wing.at().getY() + 1, wing.at().getZ() + 0.5);
        ControllerMenu menu = new ControllerMenu(1, owner.getInventory(), controller);
        check(helper, !new ControllerMenu(2, stranger.getInventory(), controller)
                .clickMenuButton(stranger, ControllerMenu.MORE_DELAY), "not for a stranger");
        check(helper, menu.clickMenuButton(owner, ControllerMenu.MORE_DELAY)
                && menu.clickMenuButton(owner, ControllerMenu.LESS_SPEED)
                && menu.clickMenuButton(owner, ControllerMenu.MORE_THICKNESS)
                && menu.clickMenuButton(owner, ControllerMenu.SIGNAL), "changes");
        var read = (ControllerBlockEntity) BlockEntity.loadStatic(wing.at(), level.getBlockState(wing.at()),
                controller.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        check(helper, read.group().delay() == 5 && read.group().speed() == 4 && read.group().thickness() == 2
                && read.held(), "saved");
        for (int i = 0; i < 100; i++) {
            menu.clickMenuButton(owner, ControllerMenu.MORE_DELAY);
            menu.clickMenuButton(owner, ControllerMenu.LESS_SPEED);
            menu.clickMenuButton(owner, ControllerMenu.MORE_THICKNESS);
            menu.clickMenuButton(owner, ControllerMenu.MORE_DISTANCE);
        }
        check(helper, controller.group().delay() == 200 && controller.group().speed() == 1
                && controller.group().thickness() == 16 && controller.distance() == 2, "within limits");
        // The hinge is a block of the group: a kind that goes about none drops the mark.
        check(helper, menu.clickMenuButton(owner, ControllerMenu.NEXT_KIND)
                && controller.group().kind() == ControllerBlockEntity.Kind.SPIN
                && controller.group().marks().size() == 1
                && menu.clickMenuButton(owner, ControllerMenu.NEXT_KIND)
                && controller.group().kind() == ControllerBlockEntity.Kind.AIM
                && controller.group().marks().size() == 1
                && menu.clickMenuButton(owner, ControllerMenu.NEXT_KIND)
                && controller.group().marks().isEmpty(), "the mark goes with the hinge");
        check(helper, menu.clickMenuButton(owner, ControllerMenu.ADD_GROUP) && controller.editing() == 1
                && menu.clickMenuButton(owner, ControllerMenu.DELETE_GROUP) && controller.groups().size() == 1
                && menu.clickMenuButton(owner, ControllerMenu.DELETE_GROUP) && controller.groups().size() == 1,
                "groups come and go, but not the last");
        owner.snapTo(wing.at().getX() + 20.5, wing.at().getY() + 1, wing.at().getZ() + 0.5);
        check(helper, !menu.clickMenuButton(owner, ControllerMenu.MORE_DELAY), "not from afar");
        owner.snapTo(wing.at().getX() + 0.5, wing.at().getY() + 1, wing.at().getZ() + 0.5);
        controller.open(true);
        check(helper, !menu.clickMenuButton(owner, ControllerMenu.MORE_DELAY), "not while open");
        controller.open(false);
        // Back from holding without a signal, and to it again, moves nothing.
        controller.kind(ControllerBlockEntity.Kind.SHIFT);
        controller.moves(Direction.UP, 1);
        check(helper, controller.held() && menu.clickMenuButton(owner, ControllerMenu.SIGNAL) && !controller.held(),
                "switching again");
        helper.runAfterDelay(5, () -> {
            check(helper, !controller.open() && controller.moving() == null, "still closed");
            helper.succeed();
        });
    }

    private static void held(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wing wing = Wing.build(helper, 120);
        ControllerBlockEntity controller = wing.controller();
        controller.timing(0, 1);
        controller.held(true);
        BlockPos signal = wing.at().above();
        // A short pulse in the middle of nothing: without a held signal it stays closed.
        level.setBlockAndUpdate(signal, Blocks.REDSTONE_BLOCK.defaultBlockState());
        helper.runAfterDelay(15, () -> {
            check(helper, controller.open() && wing.open(level), "open while on");
            level.setBlockAndUpdate(signal, Blocks.AIR.defaultBlockState());
        });
        helper.runAfterDelay(30, () -> {
            check(helper, !controller.open() && wing.closed(level), "closed when off");
            level.setBlockAndUpdate(signal, Blocks.REDSTONE_BLOCK.defaultBlockState());
        });
        // Off again on the way: it turns back.
        helper.runAfterDelay(33, () -> level.setBlockAndUpdate(signal, Blocks.AIR.defaultBlockState()));
        helper.runAfterDelay(50, () -> {
            check(helper, !controller.open() && controller.moving() == null && wing.closed(level), "turned back");
            helper.succeed();
        });
    }

    private static void api(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wing wing = Wing.build(helper, 136);
        ControllerBlockEntity controller = wing.controller();
        BlockPos at = wing.at();
        // Rules and listeners stay for good, so they only look at this controller.
        boolean[] no = new boolean[2];
        List<Boolean> arrivals = new ArrayList<>();
        Movers.rule((in, owner, places) -> no[0] && places.contains(at) ? "first" : null);
        Movers.rule((in, owner, places) -> no[1] && places.contains(wing.hinge().south()) ? "second" : null);
        Movers.onArrival((in, pos, open) -> {
            if (pos.equals(at)) {
                arrivals.add(open);
            }
        });
        check(helper, Movers.state(level, at) == Movers.State.CLOSED && Movers.sealed(level, at)
                && Movers.progress(level, at) == 1 && Movers.close(level, at) == null && controller.moving() == null,
                "closed and whole");
        check(helper, Movers.NO_CONTROLLER.equals(Movers.open(level, at.above(3)))
                && Movers.state(level, at.above(3)) == null, "nothing there");
        no[0] = true;
        check(helper, "first".equals(Movers.open(level, at)) && wing.closed(level), "one rule");
        no[0] = false;
        no[1] = true;
        check(helper, "second".equals(Movers.open(level, at)) && wing.closed(level), "or another, by a place");
        no[1] = false;
        check(helper, Movers.open(level, at) == null && Movers.open(level, at) == null
                && Movers.state(level, at) == Movers.State.OPENING && !Movers.sealed(level, at), "opening once");
        helper.runAfterDelay(8, () -> {
            float part = Movers.progress(level, at);
            check(helper, part > 0 && part < 1 && Movers.close(level, at) == null
                    && Movers.state(level, at) == Movers.State.CLOSING, "turned back");
        });
        helper.runAfterDelay(20, () -> {
            check(helper, Movers.state(level, at) == Movers.State.CLOSED && arrivals.equals(List.of(false))
                    && Movers.sealed(level, at), "arrived once: " + arrivals);
            level.setBlockAndUpdate(wing.hinge().east(), Blocks.AIR.defaultBlockState());
            check(helper, !Movers.sealed(level, at), "not with a block gone");
            helper.succeed();
        });
    }

    /** Places a claim mod would protect; the tests of each loader refuse the events about them. */
    public static final Set<BlockPos> PROTECTED = ConcurrentHashMap.newKeySet();
    /** Every place the events of the loader asked about. */
    public static final Queue<BlockPos> ASKED = new ConcurrentLinkedQueue<>();

    private static int asked(BlockPos pos) {
        return (int) ASKED.stream().filter(pos::equals).count();
    }

    private static void claims(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wing wing = Wing.build(helper, 152);
        ControllerBlockEntity controller = wing.controller();
        // Somebody who is not there.
        controller.own(UUID.randomUUID());
        BlockPos source = wing.hinge().east(2);
        BlockPos target = wing.hinge().south(2);
        ControllerMenu menu = new ControllerMenu(1, helper.makeMockServerPlayerInLevel().getInventory(), controller);
        ASKED.clear();
        menu.broadcastChanges();
        check(helper, asked(source) == 0 && asked(target) == 0, "a preview asks nobody");
        for (BlockPos claimed : List.of(source, target)) {
            PROTECTED.add(claimed);
            check(helper, "claimed".equals(Motion.move(level, controller)) && wing.closed(level)
                    && level.getBlockState(target).isAir() && controller.moving() == null, "not into or out of a claim");
            PROTECTED.remove(claimed);
        }
        ASKED.clear();
        check(helper, Motion.move(level, controller) == null, "free to go");
        // Where one block leaves and nothing comes, and where one arrives: once each.
        check(helper, asked(source) == 1 && asked(target) == 1, "asked once: " + asked(source) + " " + asked(target));
        // Claimed on the way: the blocks arrive all the same.
        PROTECTED.add(target);
        Motion.finish(level, controller);
        check(helper, wing.open(level), "arrives");
        check(helper, "claimed".equals(Motion.move(level, controller)) && wing.open(level), "nor back out of it");
        PROTECTED.remove(target);
        check(helper, now(level, controller) == null && wing.closed(level), "closes when free");
        helper.succeed();
    }

    /** A stand-in with the owner's id must not take over what is the owner's. */
    private static void claimsKeepAdvancements(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wing wing = Wing.build(helper, 160);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        wing.controller().own(owner);
        PlayerList players = level.getServer().getPlayerList();
        ServerPlayer online = players.getPlayer(owner.getUUID());
        players.getPlayerAdvancements(online);
        check(helper, now(level, wing.controller()) == null, "moves");
        try {
            var all = PlayerList.class.getDeclaredField("advancements");
            all.setAccessible(true);
            var whose = PlayerAdvancements.class.getDeclaredField("player");
            whose.setAccessible(true);
            check(helper, whose.get(((Map<?, ?>) all.get(players)).get(owner.getUUID())) == online,
                    "still the owner's");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        helper.succeed();
    }

    private static void retry(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wing wing = Wing.build(helper, 144);
        ControllerBlockEntity controller = wing.controller();
        controller.timing(0, 1);
        boolean[] no = new boolean[1];
        BlockPos at = wing.at();
        Movers.rule((in, owner, places) -> no[0] && places.contains(at) ? "occupied" : null);
        check(helper, now(level, controller) == null && controller.open(), "open");
        // A signal that is refused as by someone in the way waits to be tried again.
        no[0] = true;
        level.setBlockAndUpdate(at.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        helper.runAfterDelay(3, () -> {
            no[0] = false;
            check(helper, Movers.open(level, at) == null, "told to stay open");
        });
        helper.runAfterDelay(35, () -> {
            check(helper, controller.open() && controller.moving() == null, "and it stays");
            helper.succeed();
        });
    }

    private static void preview(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wing wing = Wing.build(helper, 128);
        ControllerBlockEntity controller = wing.controller();
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        controller.own(owner.getUUID());
        ControllerMenu menu = new ControllerMenu(1, owner.getInventory(), controller);
        menu.broadcastChanges();
        check(helper, menu.get(ControllerMenu.REASON) == 0 && wing.closed(level) && !controller.open()
                && controller.moving() == null, "it can move, and did not");
        BlockPos post = wing.hinge().offset(1, 0, 1);
        level.setBlockAndUpdate(post, Blocks.STONE.defaultBlockState());
        menu = new ControllerMenu(2, owner.getInventory(), controller);
        menu.broadcastChanges();
        check(helper, "blocked".equals(ControllerMenu.REASONS.get(menu.get(ControllerMenu.REASON) - 1))
                && "blocked".equals(Motion.move(level, controller)) && wing.closed(level), "says what move says");
        controller.group().marks().clear();
        menu = new ControllerMenu(3, owner.getInventory(), controller);
        menu.broadcastChanges();
        check(helper, "no_hinge".equals(ControllerMenu.REASONS.get(menu.get(ControllerMenu.REASON) - 1)),
                "needs a hinge");
        menu.removed(owner);
        helper.succeed();
    }

    private static void spinning(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wing wing = Wing.build(helper, 96);
        ControllerBlockEntity controller = wing.controller();
        controller.kind(ControllerBlockEntity.Kind.SPIN);
        controller.timing(0, 1);
        BlockPos signal = wing.at().above();
        level.setBlockAndUpdate(signal, Blocks.REDSTONE_BLOCK.defaultBlockState());
        helper.runAfterDelay(5, () -> {
            check(helper, controller.spinning() && controller.busy() && !controller.open()
                    && controller.moving() == null && wing.closed(level), "goes round and stays put");
            var read = (ControllerBlockEntity) BlockEntity.loadStatic(wing.at(), level.getBlockState(wing.at()),
                    controller.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
            check(helper, read.spinSince() == controller.spinSince() && read.spinStop() == -1, "saved spinning");
            level.setBlockAndUpdate(signal, Blocks.AIR.defaultBlockState());
        });
        helper.runAfterDelay(8, () -> {
            check(helper, controller.spinning() && controller.spinStop() >= 0, "stopping");
            // A signal before it slows down keeps it going.
            level.setBlockAndUpdate(signal, Blocks.REDSTONE_BLOCK.defaultBlockState());
        });
        helper.runAfterDelay(12, () -> {
            check(helper, controller.spinStop() == -1, "runs on");
            level.setBlockAndUpdate(signal, Blocks.AIR.defaultBlockState());
        });
        // A turn of 16 ticks, up to speed for 20, slowing down for 20: stands by then.
        helper.runAfterDelay(90, () -> {
            check(helper, !controller.spinning() && !controller.busy() && wing.closed(level), "stands as it was");
            helper.succeed();
        });
    }

    private static void spinningBeside(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wing wing = Wing.build(helper, 104);
        ControllerBlockEntity controller = wing.controller();
        BlockPos fan = wing.at().offset(1, 0, 1);
        level.setBlockAndUpdate(fan, Blocks.IRON_BLOCK.defaultBlockState());
        controller.edit(1);
        controller.group().blocks().add(controller.local(fan));
        controller.kind(ControllerBlockEntity.Kind.SPIN);
        BlockPos signal = wing.at().above();
        level.setBlockAndUpdate(signal, Blocks.REDSTONE_BLOCK.defaultBlockState());
        helper.runAfterDelay(2, () -> check(helper, !controller.spinning() && controller.moving() != null,
                "without a hinge only the door moves"));
        helper.runAfterDelay(30, () -> {
            check(helper, wing.open(level), "the door is open");
            controller.group().marks().put(controller.local(fan), Blocks.IRON_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(signal, Blocks.AIR.defaultBlockState());
        });
        helper.runAfterDelay(32, () -> level.setBlockAndUpdate(signal, Blocks.REDSTONE_BLOCK.defaultBlockState()));
        helper.runAfterDelay(60, () -> {
            check(helper, controller.spinning() && !controller.open() && wing.closed(level)
                    && is(level, fan, Blocks.IRON_BLOCK), "the door shuts while the other spins");
            level.destroyBlock(wing.at(), false);
            check(helper, is(level, fan, Blocks.IRON_BLOCK), "and it stays when the controller goes");
            helper.succeed();
        });
    }

    private static void turnedWing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wing wing = Wing.build(helper, 80);
        // The same wing from a controller placed the other way round: its local axis is not the world's.
        ControllerBlockEntity controller = wing.controller();
        level.setBlockAndUpdate(wing.at(), level.getBlockState(wing.at()).rotate(Rotation.CLOCKWISE_90));
        controller = (ControllerBlockEntity) level.getBlockEntity(wing.at());
        controller.group().blocks().clear();
        controller.group().marks().clear();
        for (int i = 0; i < 3; i++) {
            controller.group().blocks().add(controller.local(wing.hinge().east(i)));
        }
        controller.group().marks().put(controller.local(wing.hinge()), wing.states().getFirst());
        controller.moves(Direction.DOWN, 1);
        controller.kind(ControllerBlockEntity.Kind.ROTATE);
        check(helper, now(level, controller) == null && wing.open(level), "swings out");
        check(helper, now(level, controller) == null && wing.closed(level), "and back");
        helper.succeed();
    }

    /** Nothing left to carry: it closes all the same, and what it replaced comes back. */
    private static void minedAway(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wing wing = Wing.build(helper, 88);
        check(helper, now(level, wing.controller()) == null && wing.open(level), "opens");
        for (BlockPos pos : List.of(wing.hinge(), wing.hinge().south(), wing.hinge().south(2))) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        check(helper, now(level, wing.controller()) == null && !wing.controller().open()
                && !wing.controller().busy(), "closed with nothing");
        helper.succeed();
    }

    private static void wings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 48, 1));
        BlockPos left = at.offset(3, 0, 6);
        BlockPos right = left.east(3);
        for (BlockPos pos : List.of(left, left.east(), right, right.west())) {
            level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
        }
        ControllerBlockEntity controller = controller(level, at, Direction.DOWN, 1, left, left.east());
        controller.kind(ControllerBlockEntity.Kind.ROTATE);
        controller.group().marks().put(controller.local(left), Blocks.OAK_PLANKS.defaultBlockState());
        second(controller, Direction.UP, 1, right, right.west());
        controller.edit(1);
        controller.kind(ControllerBlockEntity.Kind.ROTATE);
        controller.group().marks().put(controller.local(right), Blocks.OAK_PLANKS.defaultBlockState());
        controller.edit(0);
        check(helper, now(level, controller) == null && is(level, left.south(), Blocks.OAK_PLANKS)
                && is(level, right.south(), Blocks.OAK_PLANKS) && level.getBlockState(left.east()).isAir()
                && level.getBlockState(right.west()).isAir(), "both halves out to one side");
        check(helper, now(level, controller) == null && is(level, left.east(), Blocks.OAK_PLANKS)
                && is(level, right.west(), Blocks.OAK_PLANKS) && level.getBlockState(left.south()).isAir(), "and back");
        // Half a turn: the blocks come to the other side of the hinge.
        controller.group().blocks().remove(controller.local(left));
        controller.moves(Direction.DOWN, 2);
        controller.edit(1);
        controller.group().blocks().clear();
        controller.edit(0);
        String no = now(level, controller);
        check(helper, no == null && is(level, left.west(), Blocks.OAK_PLANKS)
                && level.getBlockState(left.east()).isAir(), "half a turn " + no
                + controller.blocking().stream().map(pos -> pos.subtract(left)).toList());
        check(helper, now(level, controller) == null && is(level, left.east(), Blocks.OAK_PLANKS), "back again");
        helper.succeed();
    }

    private static void turnBlocked(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wing wing = Wing.build(helper, 56);
        // Only in the arc: no block ends there.
        BlockPos post = wing.hinge().offset(1, 0, 1);
        level.setBlockAndUpdate(post, Blocks.STONE.defaultBlockState());
        check(helper, "blocked".equals(Motion.move(level, wing.controller())) && wing.closed(level)
                && wing.controller().blocking().equals(List.of(post)), "the post is in the way");
        level.setBlockAndUpdate(post, Blocks.AIR.defaultBlockState());
        check(helper, now(level, wing.controller()) == null && wing.open(level), "opens without it");
        level.setBlockAndUpdate(post, Blocks.STONE.defaultBlockState());
        check(helper, "blocked".equals(Motion.move(level, wing.controller())) && wing.open(level),
                "nor does it close past it");
        level.setBlockAndUpdate(post, Blocks.AIR.defaultBlockState());
        now(level, wing.controller());
        // A block that is gone, with something where it would end up: closing would bring that in.
        level.setBlockAndUpdate(wing.hinge().east(2), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(wing.hinge().south(2), Blocks.STONE.defaultBlockState());
        check(helper, "blocked".equals(Motion.move(level, wing.controller())), "not over what stays");
        wing.controller().group().marks().clear();
        check(helper, "no_hinge".equals(Motion.move(level, wing.controller())), "needs a hinge");
        helper.succeed();
    }

    private static void turnCut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wing wing = Wing.build(helper, 64);
        BlockPos at = wing.at();
        check(helper, Motion.move(level, wing.controller()) == null, "on its way");
        var read = (ControllerBlockEntity) BlockEntity.loadStatic(at, level.getBlockState(at),
                wing.controller().saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        check(helper, wing.controller().moving().equals(read.moving()), "saved on the way");
        Journal.recover(level.getServer(), movement -> movement.controller().pos().equals(at));
        check(helper, wing.open(level) && wing.controller().open(), "arrived after a crash");
        check(helper, now(level, wing.controller()) == null && wing.closed(level), "closes");
        Motion.move(level, wing.controller());
        level.destroyBlock(at, false);
        check(helper, wing.open(level), "arrives when its controller goes");
        helper.succeed();
    }

    /** A step of a stair, a log and a slab, raised about a hinge at its foot. */
    private static void ramp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 72, 1));
        BlockPos hinge = at.offset(4, 0, 4);
        BlockState stair = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        BlockState log = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        level.setBlockAndUpdate(hinge, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(hinge.east(), stair);
        level.setBlockAndUpdate(hinge.east(2), log);
        // The axis points south: from the east a turn goes up.
        ControllerBlockEntity controller = controller(level, at, Direction.SOUTH, 1, hinge.east(), hinge.east(2));
        controller.kind(ControllerBlockEntity.Kind.ROTATE);
        controller.group().marks().put(controller.local(hinge), Blocks.STONE.defaultBlockState());
        String no = now(level, controller);
        check(helper, no == null, "raised " + no + controller.blocking().stream().map(pos -> pos.subtract(hinge)).toList());
        BlockState up = level.getBlockState(hinge.above());
        check(helper, up.is(Blocks.OAK_STAIRS) && up != stair && level.getBlockState(hinge.above(2))
                .getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y, "turned on edge");
        check(helper, now(level, controller) == null && level.getBlockState(hinge.east()) == stair
                && level.getBlockState(hinge.east(2)) == log, "and laid down as it was");
        BlockState slab = Blocks.STONE_SLAB.defaultBlockState();
        level.setBlockAndUpdate(hinge.east(2), slab);
        check(helper, "shape".equals(Motion.move(level, controller))
                && controller.blocking().equals(List.of(hinge.east(2))), "a slab cannot stand on edge");
        controller.moves(Direction.SOUTH, 2);
        check(helper, now(level, controller) == null && level.getBlockState(hinge.west(2))
                .getValue(SlabBlock.TYPE) == SlabType.TOP, "upside down it can lie");
        helper.succeed();
    }

    private static void use(ServerPlayer player, BlockPos pos) {
        Drill.onBlock(player, InteractionHand.MAIN_HAND, pos);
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
