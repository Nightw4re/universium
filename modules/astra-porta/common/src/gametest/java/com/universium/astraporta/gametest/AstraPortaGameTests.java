package com.universium.astraporta.gametest;

import net.minecraft.world.item.Item;
import net.minecraft.world.inventory.ContainerInput;
import com.universium.astraporta.ui.CoreMenu;
import java.util.stream.Stream;
import net.minecraft.gametest.framework.GameTestInstance;
import java.util.function.Function;
import java.util.function.BiConsumer;
import com.universium.astraporta.api.PortalControl;
import com.universium.astrafabrica.api.Camouflages;
import com.universium.astrafabrica.camo.Camouflage;
import com.universium.astraporta.ui.GateCommand;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.PermissionSet;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.universium.astraporta.block.CamoEntity;
import com.universium.astraporta.gate.Appearance;
import net.minecraft.tags.TagKey;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.EnumSet;
import com.universium.astraporta.ui.GateControl;
import com.universium.astraporta.ui.GateActionPayload;
import com.universium.astraporta.core.security.Access;
import com.universium.astraporta.block.ConsoleEntity;
import com.universium.astraporta.item.ItemData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Direction;
import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.ui.GateSkins;
import com.universium.astraporta.ui.TabletHighlight;
import com.universium.astraporta.Content;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.block.GateBlock;
import com.universium.astraporta.connection.Connections;
import com.universium.astraporta.core.connection.Link;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRef;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.gate.GateRegistryReload;
import com.universium.astraporta.gate.Gates;
import com.universium.astraporta.gate.Upgrade;
import com.universium.astraporta.world.ReservedGates;
import java.util.ArrayList;
import java.util.concurrent.locks.LockSupport;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import com.universium.astraporta.Option;
import net.minecraft.core.UUIDUtil;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import com.universium.astraporta.core.geometry.ScanResult;
import com.universium.astraporta.gate.Blueprint;
import com.universium.astraporta.item.CoreStatus;
import com.universium.astraporta.ui.CoreQueryPayload;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Gates built and used in a running server. */
public final class AstraPortaGameTests {
    private static TestLoader loader;
    private static final Map<String, Consumer<GameTestHelper>> BODIES = new LinkedHashMap<>();


    private static final Map<String, Integer> TESTS = new LinkedHashMap<>();
    /** The opening is 3 wide and 3 high; the Core is in the middle of the bottom row. */
    private static final String[] RECTANGLE = {".NNN.", "N...N", "N...N", "N...F", ".FCF."};

    /** Counts the chunks of all connections, so no other test may run beside it. */
    private static final String ALONE = "chunk_tickets_are_released";

    /** Needs the reserved gates of the mod, which another test replaces for a while. */
    private static final String SHIPPED = "shipped_reserved_gates_are_complete";

    /** Also hold connections, and would push the other batches past what a server allows at once. */
    /** The tests of assignment 0.2, apart, so that the older batches stay within the connections of a server. */
    private static final Set<String> ASSIGNMENT = Set.of("a_broken_core_is_repaired",
            "a_gate_battery_feeds_the_gate_it_touches", "a_protected_destination_asks_the_player",
            "switches_keep_writings_and_gates_out", "each_traveller_has_a_way_back", "a_flat_gate_has_a_way_back_too",
            "battery_cables_put_in_and_draw", "two_crafted_cores_get_their_own_addresses",
            "a_protected_destination_refuses_tablet_and_machine");

    private static final Set<String> OF_THE_WORLD = Set.of("a_generated_gate_is_made_again_and_the_old_core_revoked",
            "a_missing_frame_of_a_generated_gate_is_made_again", "a_generated_core_moved_into_a_frame_is_used_there",
            "a_generated_core_moved_out_of_a_frame_is_revoked", "restoring_gives_back_a_core_that_was_in_the_way",
            "a_generated_core_stays_in_its_dimension", "every_dimension_has_a_generated_gate",
            "every_ruin_is_a_generated_gate", "a_core_moved_by_a_mod_keeps_its_address",
            "a_copied_core_is_worth_nothing", "a_copy_does_not_take_over_when_the_original_is_mined",
            "a_core_pasted_before_the_old_one_is_removed_has_moved", "an_unloaded_gate_stays_and_a_core_seen_meanwhile_waits",
            "dialing_corrects_the_registry_to_the_world",
            "a_core_moved_while_its_place_is_unloaded_is_verified_on_use",
            "a_gate_the_registry_believes_carried_is_found_by_dialing", "a_gate_taken_apart_is_only_unavailable",
            "nothing_but_the_void_destroys_a_core_item", "explosions_leave_a_gate_standing",
            "frame_and_nodes_need_silk_touch", "settings_protect_gates_of_the_world",
            "a_claim_stops_a_restore_and_keeps_the_old_core", "a_gate_rebuilt_larger_and_broken_is_made_again",
            "something_in_the_opening_does_not_cost_the_blueprint",
            "a_default_gate_can_be_dialed_broken_and_dialed_again",
            "a_registry_older_than_the_world_takes_the_gate_back",
            "a_world_older_than_the_registry_is_set_right_by_dialing");

    /** Run by themselves, so that their connections and gates get in nobody's way. */
    private static final Set<String> CROWD = Set.of("several_connections_at_once", "rebuilding_again_and_again");

    private static void list() {
        test("several_connections_at_once", 900, AstraPortaGameTests::several);
        test("rebuilding_again_and_again", 100, AstraPortaGameTests::rebuilding);
        test("a_broken_core_is_repaired", 100, AssignmentGameTests::repair);
        test("a_gate_battery_feeds_the_gate_it_touches", 100, AssignmentGameTests::battery);
        test("a_protected_destination_asks_the_player", 100, AssignmentGameTests::protectedDialing);
        test("switches_keep_writings_and_gates_out", 100, helper -> AssignmentGameTests.switches(helper, loader));
        test("each_traveller_has_a_way_back", 100, AssignmentGameTests::wayBack);
        test("a_flat_gate_has_a_way_back_too", 100, AssignmentGameTests::wayBackFlat);
        test("battery_cables_put_in_and_draw", 100, helper -> AssignmentGameTests.cables(helper, loader));
        test("two_crafted_cores_get_their_own_addresses", 100, AssignmentGameTests::twoCores);
        test("a_protected_destination_refuses_tablet_and_machine", 200,
                helper -> AssignmentGameTests.protectedPaths(helper, loader));
        test("identity_survives_mining", 100, AstraPortaGameTests::identity);
        test("a_gate_taken_apart_is_only_unavailable", 900, AstraPortaGameTests::takenApart);
        test("a_generated_gate_is_made_again_and_the_old_core_revoked", 900, AstraPortaGameTests::restoredMined);
        test("a_missing_frame_of_a_generated_gate_is_made_again", 900, AstraPortaGameTests::restoredFrame);
        test("a_generated_core_moved_into_a_frame_is_used_there", 900, AstraPortaGameTests::movedGenerated);
        test("a_generated_core_moved_out_of_a_frame_is_revoked", 900, AstraPortaGameTests::movedAway);
        test("restoring_gives_back_a_core_that_was_in_the_way", 900, AstraPortaGameTests::inTheWay);
        test("a_generated_core_stays_in_its_dimension", 100, AstraPortaGameTests::ownDimension);
        test("every_dimension_has_a_generated_gate", 100, AstraPortaGameTests::defaults);
        test("every_ruin_is_a_generated_gate", 200, AstraPortaGameTests::everyRuin);
        test("explosions_leave_a_gate_standing", 100, AstraPortaGameTests::explosions);
        test("a_registry_older_than_the_world_takes_the_gate_back", 100, AstraPortaGameTests::olderRegistry);
        test("a_world_older_than_the_registry_is_set_right_by_dialing", 900, AstraPortaGameTests::olderWorld);
        test("frame_and_nodes_need_silk_touch", 100, AstraPortaGameTests::silkTouch);
        test("settings_protect_gates_of_the_world", 100, AstraPortaGameTests::locked);
        test("a_claim_stops_a_restore_and_keeps_the_old_core", 900, AstraPortaGameTests::claimed);
        test("a_gate_rebuilt_larger_and_broken_is_made_again", 900, AstraPortaGameTests::larger);
        test("something_in_the_opening_does_not_cost_the_blueprint", 100, AstraPortaGameTests::overgrown);
        test("a_default_gate_can_be_dialed_broken_and_dialed_again", 900, AstraPortaGameTests::defaultRestored);
        test("nothing_but_the_void_destroys_a_core_item", 200, AstraPortaGameTests::coreItem);
        test("a_core_moved_by_a_mod_keeps_its_address", 100, AstraPortaGameTests::movedByMod);
        test("a_copied_core_is_worth_nothing", 100, AstraPortaGameTests::copiedByMod);
        test("a_copy_does_not_take_over_when_the_original_is_mined", 100, AstraPortaGameTests::copyOutlives);
        test("a_core_pasted_before_the_old_one_is_removed_has_moved", 100, AstraPortaGameTests::pastedFirst);
        test("an_unloaded_gate_stays_and_a_core_seen_meanwhile_waits", 900, AstraPortaGameTests::unloaded);
        test("dialing_corrects_the_registry_to_the_world", 900, AstraPortaGameTests::corrected);
        test("a_core_moved_while_its_place_is_unloaded_is_verified_on_use", 900, AstraPortaGameTests::movedUnseen);
        test("a_gate_the_registry_believes_carried_is_found_by_dialing", 900, AstraPortaGameTests::foundAgain);
        test("a_whole_gate_borrows_looks_at_once", 100, AstraPortaGameTests::skins);
        test("addresses_of_every_dimension_by_command", 100, AstraPortaGameTests::addressList);
        test("a_zero_point_module_charges_an_unloaded_gate", 100, AstraPortaGameTests::zeroPoint);
        test("a_tablet_points_at_the_nearest_gate", 100, AstraPortaGameTests::tabletPoints);
        test("energy_port", 100, AstraPortaGameTests::energyPort);
        test("asking_first_costs_nothing", 100, AstraPortaGameTests::askingFirst);
        test("connection_and_passage", 900, AstraPortaGameTests::passage);
        test("passage_to_the_nether", 900, AstraPortaGameTests::nether);
        test("player_unlocks_closing", 900, AstraPortaGameTests::player);
        test("shield_repels_until_unlocked", 900, AstraPortaGameTests::shield);
        test("obstacles_close_the_connection", 900, AstraPortaGameTests::obstacle);
        test("idle_connection_closes", 2400, AstraPortaGameTests::idle);
        test("reserved_gate_is_built_when_dialed", 900, AstraPortaGameTests::reserved);
        test("mining_a_connected_core_leaves_no_copy", 900, AstraPortaGameTests::mineConnected);
        test("interface_does_not_close_itself", 900, AstraPortaGameTests::redstone);
        test("early_query_leaves_no_second_gate", 100, AstraPortaGameTests::earlyQuery);
        test("clients_learn_no_address", 100, AstraPortaGameTests::privacy);
        test("registry_survives_reload", 100, AstraPortaGameTests::reload);
        test("charged_shield_module_can_leave", 100, AstraPortaGameTests::shieldModule);
        test("player_crosses_dimensions", 900, AstraPortaGameTests::playerToNether);
        test("vehicle_keeps_its_passenger", 900, AstraPortaGameTests::vehicle);
        test("fast_arrow_passes", 900, AstraPortaGameTests::arrow);
        test("a_new_entity_has_no_path", 900, AstraPortaGameTests::newEntity);
        test("horizontal_gates_work", 900, AstraPortaGameTests::horizontal);
        test(ALONE, 900, AstraPortaGameTests::tickets);
        test("cable_keeps_working_from_before_the_gate", 100, AstraPortaGameTests::earlyPort);
        test("upkeep_runs_out", 900, AstraPortaGameTests::upkeep);
        test("broken_frame_closes", 900, AstraPortaGameTests::broken);
        test("full_destination_takes_no_more", 900, AstraPortaGameTests::full);
        test("shield_runs_out", 900, AstraPortaGameTests::shieldEmpty);
        test("shield_holds_a_player", 900, AstraPortaGameTests::shieldPlayer);
        test("dialing_lights_the_nodes", 900, AstraPortaGameTests::dialingNodes);
        test("writings_are_found", 100, AstraPortaGameTests::loot);
        test("brushing_finds_fragments", 100, AstraPortaGameTests::brushing);
        test("everything_can_be_made_or_mined", 100, AstraPortaGameTests::recipes);
        test(SHIPPED, 400, AstraPortaGameTests::shipped);
        test("ruined_gate_structure_is_complete", 100, AstraPortaGameTests::ruins);
        test("ruins_generate_with_a_working_gate", 400, AstraPortaGameTests::generated);
        test("strangers_and_bad_requests_change_nothing", 200, AstraPortaGameTests::requests);
        test("keys_tablet_and_console", 900, AstraPortaGameTests::devices);
        test("leftover_light_tags_and_figures", 200, AstraPortaGameTests::leftovers);
        test("appearance_lights_and_dresses_a_connected_gate", 600, AstraPortaGameTests::appearance);
        test("modules_add_reach_records_and_automation", 600, AstraPortaGameTests::modules);
        test("modules_move_through_the_inventory_of_the_core", 200, AstraPortaGameTests::inventory);
        test("nether_and_end_ruins_hold_working_gates", 200, AstraPortaGameTests::otherRuins);
        test("a_supergate_of_100_by_100", 900, AstraPortaGameTests::supergate);
        test("a_core_moves_between_dimensions", 100, AstraPortaGameTests::moved);
        test("energy_cannot_be_cheated", 900, AstraPortaGameTests::exploits);
        test("dialing_takes_time_per_character", 900, AstraPortaGameTests::slow);
        test("both_sides_in_and_free_exit", 900, AstraPortaGameTests::sides);
        test("many_items_arrive_once_each", 900, AstraPortaGameTests::many);
        test("a_mob_keeps_its_size", 900, AstraPortaGameTests::size);
        test("shield_costs_and_repels_all_kinds", 900, AstraPortaGameTests::repel);
        test("a_broken_definition_fails_cleanly", 900, AstraPortaGameTests::badDefinition);
        test("a_changed_transfer_rate_and_a_load_limit", 900, AstraPortaGameTests::configured);
        test("a_thousand_idle_gates_cost_nothing", 100, AstraPortaGameTests::crowd);
        // Only with AE2 in the run: -PwithAe2.
        test("a_view_never_changes_what_passes", 900, AstraPortaGameTests::view);
        test("round_gate_leads_into_a_square_one", 900, AstraPortaGameTests::shapes);
        test("a_player_leaving_loses_and_doubles_nothing", 900, AstraPortaGameTests::leaving);
        if (loader.loaded("ae2")) {
            test("tablet_linked_to_ae2", 400, AstraPortaGameTests::ae2);
        }
    }

    private static void test(String name, int ticks, Consumer<GameTestHelper> body) {
        TESTS.put(name, ticks);
        BODIES.put(name, body);
    }

    /** Called once by the loader before anything runs; returns the test functions to register under their names. */
    public static Map<String, Consumer<GameTestHelper>> prepare(TestLoader with) {
        loader = with;
        list();
        return BODIES;
    }

    /** The test instances; {@code environment} makes the batch of the given name, batches run one after another. */
    public static void instances(Function<String, Holder<TestEnvironmentDefinition<?>>> environment,
                                 BiConsumer<Identifier, GameTestInstance> register) {
        // A server allows 16 connections at once.
        List<Holder<TestEnvironmentDefinition<?>>> batches = new ArrayList<>();
        for (String batch : List.of("first", "second", "third", "alone", "supergate", "configured", "crowd", "world", "assignment")) {
            batches.add(environment.apply(batch));
        }
        int[] count = {0};
        TESTS.forEach((name, ticks) -> {
            boolean world = OF_THE_WORLD.contains(name);
            Identifier id = Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, name);
            register.accept(id, new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, id),
                    new TestData<>(batches.get(name.equals("a_supergate_of_100_by_100") ? 4
                            : name.equals("a_changed_transfer_rate_and_a_load_limit") ? 5
                            : CROWD.contains(name) ? 6
                            : world ? 7
                            : ASSIGNMENT.contains(name) ? 8
                            : name.equals(ALONE) || name.equals(SHIPPED) ? 3 : Math.min(2, count[0]++ / 16)), Level.OVERWORLD, Identifier.withDefaultNamespace("empty"), ticks, 0,
                            true, Rotation.NONE, false, 1, 1, false, 24)));
        });
    }

    // Building.

    /** A rectangular gate in the XY plane with the given lower left corner; returns its Core position. */
    private static BlockPos build(ServerLevel level, BlockPos corner) {
        for (int row = 0; row < RECTANGLE.length; row++) {
            for (int column = 0; column < RECTANGLE[row].length(); column++) {
                BlockPos pos = corner.offset(column, RECTANGLE.length - 1 - row, 0);
                // Clear a little around the plane, for the sake of the nether.
                for (int z = -3; z <= 3; z++) {
                    level.setBlock(pos.offset(0, 0, z), Blocks.AIR.defaultBlockState(), 3);
                }
                Block block = switch (RECTANGLE[row].charAt(column)) {
                    case 'C' -> Content.core.get();
                    case 'N' -> Content.node.get();
                    case 'F' -> Content.frame.get();
                    default -> Blocks.AIR;
                };
                if (row != 0 || column != 0) {
                    level.setBlock(pos, block.defaultBlockState(), 3);
                }
            }
        }
        return corner.offset(2, 0, 0);
    }

    /**
     * The record of a test gate. Its surroundings are kept loaded: the test server runs ticks as fast as it can, so
     * a connection would give up before the terrain of a far place is generated.
     */
    private static GateRecord gate(ServerLevel level, BlockPos core) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setChunkForced((core.getX() >> 4) + x, (core.getZ() >> 4) + z, true);
            }
        }
        return ((CoreEntity) level.getBlockEntity(core)).record();
    }

    static GateRecord gate(GameTestHelper helper, int x) {
        ServerLevel level = helper.getLevel();
        return gate(level, build(level, helper.absolutePos(new BlockPos(x, 2, 2))));
    }

    private static Connections connections(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        return GateRegistry.get(level.getServer()).connections(level.getServer());
    }

    private static Link.State state(GameTestHelper helper, GateRecord gate) {
        var session = connections(helper).session(gate.id);
        return session == null ? Link.State.IDLE : session.state();
    }

    private static void check(GameTestHelper helper, boolean condition, String what) {
        helper.assertTrue(condition, what);
    }

    /** An item flying towards the opening of the gate at this Core, along +z. */
    private static ItemEntity throwItem(ServerLevel level, BlockPos core) {
        ItemEntity item = new ItemEntity(level, core.getX() + 0.5, core.getY() + 1.5, core.getZ() - 1.5,
                new ItemStack(Items.DIAMOND));
        item.setDeltaMovement(new Vec3(0, 0, 0.4));
        item.setNoGravity(true);
        item.setNeverPickUp();
        level.addFreshEntity(item);
        return item;
    }

    private static int items(ServerLevel level, BlockPos core, double radius) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(core).inflate(radius),
                e -> e.getItem().is(Items.DIAMOND)).size();
    }

    /** Dials and runs the rest once the connection is open. */
    private static void connect(GameTestHelper helper, GateRecord from, GateRecord to, Runnable open) {
        from.energy.add(40_000_000);
        check(helper, connections(helper).dial(from, to.address, null) == Connections.Result.OK, "dialing");
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, state(helper, from) == Link.State.OUTGOING,
                        "not open: " + state(helper, from)))
                .thenExecute(open);
    }

    // Moving Cores the way other mods do.

    private static final int SILENTLY = Block.UPDATE_ALL | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;

    /** The block entity of a Core as a mod that moves or copies blocks would carry it. */
    private static CompoundTag data(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
    }

    private static CoreEntity paste(ServerLevel level, BlockPos pos, CompoundTag data) {
        level.setBlock(pos, Content.core.get().defaultBlockState(), SILENTLY);
        level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), data.copy(),
                level.registryAccess()));
        return (CoreEntity) level.getBlockEntity(pos);
    }

    private static void movedByMod(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = gate(helper, 0);
        BlockPos from = record.pos();
        BlockPos to = from.offset(0, 9, 0);
        CompoundTag data = data(level, from);
        level.removeBlockEntity(from);
        level.setBlock(from, Blocks.AIR.defaultBlockState(), SILENTLY);
        CoreEntity moved = paste(level, to, data);
        check(helper, moved.record() == record && record.pos().equals(to), "the same gate at the new place");
        check(helper, GateRegistry.get(level.getServer()).byAddress(record.address) == record, "with its address");
        helper.succeed();
    }

    private static void copiedByMod(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = gate(helper, 0);
        BlockPos original = record.pos();
        int gates = GateRegistry.get(level.getServer()).all().size();
        BlockPos at = original.offset(0, 9, 0);
        CoreEntity copy = paste(level, at, data(level, original));
        check(helper, copy.record() == null && copy.resolve() == CoreEntity.Standing.COPY, "a copy is no gate");
        check(helper, record.pos().equals(original) && GateRegistry.get(level.getServer()).all().size() == gates,
                "the original stays, and nothing new appears");
        level.destroyBlock(at, true);
        check(helper, record.state() == GateRecord.State.PLACED, "mining the copy leaves the gate alone");
        helper.succeed();
    }

    private static void copyOutlives(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = gate(helper, 0);
        BlockPos original = record.pos();
        CoreEntity copy = paste(level, original.offset(0, 9, 0), data(level, original));
        check(helper, copy.resolve() == CoreEntity.Standing.COPY, "a copy");
        level.destroyBlock(original, true);
        ItemStack stack = coreDrop(level, original).getItem().copy();
        check(helper, copy.record() == null && copy.resolve() == CoreEntity.Standing.COPY
                && record.state() == GateRecord.State.CARRIED, "it stays a copy");
        BlockPos again = build(level, original.offset(-2, 16, 0));
        level.removeBlock(again, false);
        level.setBlock(again, Content.core.get().defaultBlockState(), 3);
        Content.core.get().setPlacedBy(level, again, level.getBlockState(again), null, stack);
        check(helper, gate(level, again) == record && record.pos().equals(again), "the original is the gate");
        level.destroyBlock(copy.getBlockPos(), true);
        ItemStack worthless = coreDrop(level, copy.getBlockPos()).getItem();
        check(helper, !worthless.get(Content.gateRef.get()).core().equals(record.core()), "so is its item");
        helper.succeed();
    }

    private static void pastedFirst(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = gate(helper, 0);
        BlockPos from = record.pos();
        CoreEntity moved = paste(level, from.offset(0, 9, 0), data(level, from));
        check(helper, moved.resolve() == CoreEntity.Standing.COPY, "a copy while the old one stands");
        level.removeBlockEntity(from);
        level.setBlock(from, Blocks.AIR.defaultBlockState(), SILENTLY);
        check(helper, moved.record() == record && record.pos().equals(moved.getBlockPos()), "then it has moved");
        helper.succeed();
    }

    private static void unloaded(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        BlockPos corner = from.pos().offset(-8_000, 20, 8_000);
        level.getChunk(corner);
        BlockPos core = build(level, corner);
        GateRecord far = ((CoreEntity) level.getBlockEntity(core)).record();
        CompoundTag[] data = {data(level, core)};
        CoreEntity[] copy = new CoreEntity[1];
        helper.startSequence()
                .thenWaitUntil(() -> paced(helper, !level.isLoaded(core), "still loaded"))
                .thenExecute(() -> {
                    check(helper, far.state() == GateRecord.State.PLACED, "unloading is no removal");
                    copy[0] = paste(level, from.pos().offset(0, 9, 0), data[0]);
                    check(helper, copy[0].resolve() == CoreEntity.Standing.UNVERIFIED
                            && copy[0].record() == null, "unverified while its place is not loaded");
                    check(helper, far.pos().equals(core) && far.pending() != null, "and nothing moved yet");
                    from.energy.add(40_000_000);
                    check(helper, connections(helper).dial(from, far.address, null) == Connections.Result.OK, "dial");
                })
                .thenWaitUntil(() -> paced(helper, state(helper, from) == Link.State.OUTGOING, "not open"))
                .thenExecute(() -> {
                    check(helper, far.pos().equals(core) && far.pending() == null, "the original won");
                    check(helper, copy[0].resolve() == CoreEntity.Standing.COPY, "so the other one is a copy");
                    connections(helper).close(from);
                })
                .thenSucceed();
    }

    private static void corrected(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord gone = gate(helper, 14);
        // As after a restore from a backup, or a mod that removes blocks without saying.
        level.removeBlockEntity(gone.pos());
        level.setBlock(gone.pos(), Blocks.AIR.defaultBlockState(), SILENTLY);
        check(helper, gone.state() == GateRecord.State.PLACED, "the registry does not know yet");
        from.energy.add(40_000_000);
        check(helper, connections(helper).dial(from, gone.address, null) == Connections.Result.OK, "dialing");
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, state(helper, from) == Link.State.IDLE, "still dialing"))
                .thenExecute(() -> check(helper, gone.state() == GateRecord.State.CARRIED, "now it does"))
                .thenSucceed();
    }

    /**
     * A check that also lets real time pass. The test server ticks as fast as it can, far faster than a chunk is read
     * from the disk, and dialing gives up after a number of ticks.
     */
    private static void paced(GameTestHelper helper, boolean condition, String what) {
        if (!condition) {
            LockSupport.parkNanos(5_000_000);
        }
        check(helper, condition, what);
    }

    private static GateRecord farGate(GameTestHelper helper, GateRecord from, int dx) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = from.pos().offset(dx, 20, 8_000);
        level.getChunk(corner);
        return ((CoreEntity) level.getBlockEntity(build(level, corner))).record();
    }

    private static void movedUnseen(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord record = farGate(helper, from, -16_000);
        BlockPos old = record.pos();
        CompoundTag data = data(level, old);
        level.removeBlockEntity(old);
        level.setBlock(old, Blocks.AIR.defaultBlockState(), SILENTLY);
        CoreEntity[] moved = new CoreEntity[1];
        helper.startSequence()
                .thenWaitUntil(() -> paced(helper, !level.isLoaded(old), "still loaded"))
                .thenExecute(() -> {
                    BlockPos to = build(level, from.pos().offset(-2, 20, 0));
                    moved[0] = paste(level, to, data);
                    check(helper, moved[0].record() == null
                            && moved[0].resolve() == CoreEntity.Standing.UNVERIFIED, "not known yet");
                    moved[0].verify();
                })
                .thenWaitUntil(() -> paced(helper, moved[0].record() == record, "not verified"))
                .thenExecute(() -> {
                    check(helper, record.pos().equals(moved[0].getBlockPos()), "moved");
                    record.energy.add(40_000_000);
                    check(helper, connections(helper).dial(record, from.address, null) == Connections.Result.OK,
                            "it dials");
                })
                .thenWaitUntil(() -> paced(helper, state(helper, record) == Link.State.OUTGOING, "not open"))
                .thenExecute(() -> {
                    connections(helper).close(record);
                    from.energy.add(40_000_000);
                    check(helper, connections(helper).dial(from, record.address, null) == Connections.Result.OK,
                            "and is dialed");
                })
                .thenWaitUntil(() -> paced(helper, state(helper, from) == Link.State.OUTGOING, "not open"))
                .thenExecute(() -> connections(helper).close(from))
                .thenSucceed();
    }

    private static void foundAgain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord record = farGate(helper, from, -24_000);
        BlockPos core = record.pos();
        helper.startSequence()
                .thenWaitUntil(() -> paced(helper, !level.isLoaded(core), "still loaded"))
                .thenExecute(() -> {
                    // As after restoring the registry, but not this part of the world, from a backup.
                    record.state(GateRecord.State.CARRIED);
                    from.energy.add(40_000_000);
                    check(helper, connections(helper).dial(from, record.address, null) == Connections.Result.OK,
                            "dialing");
                })
                .thenWaitUntil(() -> paced(helper, state(helper, from) == Link.State.OUTGOING, "not open"))
                .thenExecute(() -> {
                    check(helper, record.state() == GateRecord.State.PLACED, "it stands");
                    connections(helper).close(from);
                })
                .thenSucceed();
    }

    // Gates of the world.

    /** A gate as the world would have made it, with its blueprint kept. */
    private static GateRecord generatedGate(GameTestHelper helper, int x) {
        GateRecord record = gate(helper, x);
        record.kind(GateRecord.Kind.GENERATED);
        check(helper, Blueprint.capture(helper.getLevel(), record) == ScanResult.Status.OK
                && record.blueprint() != null, "blueprint kept");
        return record;
    }

    private static void thenDials(GameTestHelper helper, GateRecord from, GateRecord to, Runnable open) {
        from.energy.add(40_000_000);
        check(helper, connections(helper).dial(from, to.address, null) == Connections.Result.OK, "dialing");
        helper.startSequence()
                .thenWaitUntil(() -> paced(helper, state(helper, from) == Link.State.OUTGOING,
                        "not open: " + state(helper, from)))
                .thenExecute(() -> {
                    open.run();
                    connections(helper).close(from);
                })
                .thenSucceed();
    }

    /** Uses the Core item on top of a block, as a player would. */
    private static InteractionResult place(ServerLevel level, ServerPlayer player, ItemStack stack, BlockPos floor) {
        level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(floor.above(), Blocks.AIR.defaultBlockState(), 3);
        return ((BlockItem) stack.getItem()).place(new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND,
                stack, new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false)));
    }

    private static List<ItemEntity> coreDrops(ServerLevel level, BlockPos near) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(near).inflate(6),
                e -> e.getItem().has(Content.gateRef.get()));
    }

    private static void restoredMined(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRegistry registry = GateRegistry.get(level.getServer());
        GateRecord from = gate(helper, 0);
        GateRecord record = generatedGate(helper, 14);
        record.insert(Upgrade.EFFICIENCY);
        record.energy.add(1_000);
        BlockPos core = record.pos();
        level.destroyBlock(core, true);
        ItemEntity drop = coreDrop(level, core);
        ItemStack stack = drop.getItem().copy();
        drop.discard();
        GateRef ref = stack.get(Content.gateRef.get());
        check(helper, CoreStatus.status(registry, new CoreQueryPayload(ref.id(), ref.core())).valid(),
                "valid while nothing has happened");
        thenDials(helper, from, record, () -> {
            check(helper, record.pos().equals(core) && Gates.scan(level, core).ok(), "made again where it stood");
            check(helper, registry.byAddress(record.address) == record && !record.core().equals(ref.core()),
                    "same address, new Core");
            check(helper, record.upgrades.equals(List.of(Upgrade.EFFICIENCY))
                    && record.energy.amount() < 40_000_000, "nothing is given twice");
            check(helper, !CoreStatus.status(registry, new CoreQueryPayload(ref.id(), ref.core())).valid(),
                    "the tooltip learns it");
            BlockPos floor = core.offset(0, 8, 0);
            // As after a stay in any storage that keeps items as data.
            var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            ItemStack old = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, stack).getOrThrow())
                    .getOrThrow();
            place(level, standAt(helper, floor), old, floor);
            check(helper, old.isEmpty() && level.getBlockState(floor.above()).isAir(), "the old Core disappears");
            check(helper, record.pos().equals(core), "and changes nothing");
        });
    }

    private static void restoredFrame(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord record = generatedGate(helper, 14);
        BlockPos frame = record.pos().offset(1, 0, 0);
        BlockPos beside = record.pos().offset(0, 0, 1);
        level.setBlock(frame, Blocks.DIRT.defaultBlockState(), 3);
        level.setBlock(beside, Blocks.GOLD_BLOCK.defaultBlockState(), 3);
        thenDials(helper, from, record, () -> {
            check(helper, level.getBlockState(frame).is(Content.frame.get()), "the frame is back");
            check(helper, level.getBlockState(beside).is(Blocks.GOLD_BLOCK), "and only the gate was touched");
            check(helper, coreDrops(level, record.pos()).isEmpty(), "no Core falls out");
        });
    }

    private static void movedGenerated(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord record = generatedGate(helper, 14);
        BlockPos home = record.pos();
        CompoundTag data = data(level, home);
        UUID valid = record.core();
        level.removeBlockEntity(home);
        level.setBlock(home, Blocks.AIR.defaultBlockState(), SILENTLY);
        BlockPos to = build(level, home.offset(-2, 10, 0));
        paste(level, to, data);
        thenDials(helper, from, record, () -> {
            check(helper, record.pos().equals(to) && record.core().equals(valid), "it works at the new place");
            check(helper, level.getBlockState(home).isAir(), "nothing is made again");
        });
    }

    private static void movedAway(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord record = generatedGate(helper, 14);
        BlockPos home = record.pos();
        CompoundTag data = data(level, home);
        level.removeBlockEntity(home);
        level.setBlock(home, Blocks.AIR.defaultBlockState(), SILENTLY);
        CoreEntity moved = paste(level, home.offset(0, 10, 0), data);
        thenDials(helper, from, record, () -> {
            check(helper, record.pos().equals(home) && Gates.scan(level, home).ok(), "made again at home");
            check(helper, moved.resolve() == CoreEntity.Standing.REVOKED, "the moved Core is worth nothing");
        });
    }

    private static void inTheWay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord record = generatedGate(helper, 14);
        BlockPos frame = record.pos().offset(1, 0, 0);
        GateRecord other = gate(level, build(level, record.pos().offset(-2, 10, 0)));
        BlockPos was = other.pos();
        CompoundTag data = data(level, was);
        level.removeBlockEntity(was);
        level.setBlock(was, Blocks.AIR.defaultBlockState(), SILENTLY);
        check(helper, paste(level, frame, data).record() == other, "another gate's Core in the frame");
        thenDials(helper, from, record, () -> {
            check(helper, level.getBlockState(frame).is(Content.frame.get()), "the frame is back");
            check(helper, other.state() == GateRecord.State.CARRIED && coreDrops(level, frame).stream()
                    .anyMatch(e -> e.getItem().get(Content.gateRef.get()).id().equals(other.id)),
                    "the other Core is an item again");
        });
    }

    private static void ownDimension(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = generatedGate(helper, 0);
        BlockPos core = record.pos();
        level.destroyBlock(core, true);
        ItemEntity drop = coreDrop(level, core);
        ItemStack stack = drop.getItem().copy();
        check(helper, !drop.isPermanentlyInvulnerable(), "a Core of the world is an ordinary item");
        drop.discard();
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        BlockPos floor = new BlockPos(core.getX(), 100, core.getZ());
        nether.getChunk(floor);
        InteractionResult result = place(nether, standAt(helper, core), stack, floor);
        check(helper, result == InteractionResult.FAIL && stack.getCount() == 1
                && nether.getBlockState(floor.above()).isAir(), "refused elsewhere");
        place(level, standAt(helper, core), stack, core.offset(0, 8, 0));
        check(helper, record.pos().equals(core.offset(0, 9, 0)), "placed at home");
        helper.succeed();
    }

    private static void defaults(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        GateRegistry registry = GateRegistry.get(server);
        ReservedGates.register(server, registry);
        for (ServerLevel level : server.getAllLevels()) {
            String dimension = level.dimension().identifier().toString();
            check(helper, registry.all().stream().anyMatch(g -> !g.definition.isEmpty()
                    && g.dimension().equals(dimension) && g.kind() == GateRecord.Kind.GENERATED), dimension);
        }
        helper.succeed();
    }

    private static void everyRuin(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> corners = new ArrayList<>();
        for (String ruin : new String[]{"ruined_gate", "nether_gate", "end_gate"}) {
            BlockPos corner = helper.absolutePos(BlockPos.ZERO).offset(-3000 - 64 * corners.size(), 40, 3000);
            for (int x = 0; x <= 1; x++) {
                for (int z = 0; z <= 1; z++) {
                    level.setChunkForced((corner.getX() >> 4) + x, (corner.getZ() >> 4) + z, true);
                    level.getChunk((corner.getX() >> 4) + x, (corner.getZ() >> 4) + z);
                }
            }
            level.getServer().getCommands().performPrefixedCommand(
                    level.getServer().createCommandSourceStack().withSuppressedOutput(),
                    "place template astraporta:" + ruin + " " + corner.getX() + " " + corner.getY() + " "
                            + corner.getZ());
            corners.add(corner);
        }
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    for (BlockPos corner : corners) {
                        CoreEntity core = BlockPos.betweenClosedStream(corner, corner.offset(12, 8, 8))
                                .map(level::getBlockEntity).filter(e -> e instanceof CoreEntity)
                                .map(e -> (CoreEntity) e).findFirst().orElse(null);
                        check(helper, core != null, "a ruin with a Core at " + corner);
                        GateRecord record = core.record();
                        check(helper, record.kind() == GateRecord.Kind.GENERATED && record.blueprint() != null,
                                "generated, with a blueprint: " + Gates.scan(level, core.getBlockPos()).status());
                    }
                })
                .thenSucceed();
    }

    // Protection and settings.

    private static List<BlockPos> blocksOf(ServerLevel level, BlockPos core) {
        return BlockPos.betweenClosedStream(core.offset(-2, 0, 0), core.offset(2, 4, 0)).map(BlockPos::immutable)
                .filter(pos -> level.getBlockState(pos).getBlock() instanceof GateBlock).toList();
    }

    private static void explosions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos core = gate(helper, 0).pos();
        List<BlockPos> blocks = blocksOf(level, core);
        level.explode(null, core.getX() + 0.5, core.getY() + 2.5, core.getZ() + 0.5, 10.0F,
                Level.ExplosionInteraction.TNT);
        check(helper, blocks.size() > 8 && blocksOf(level, core).equals(blocks), "TNT takes nothing");
        for (BlockPos pos : blocks) {
            BlockState state = level.getBlockState(pos);
            check(helper, state.is(BlockTags.WITHER_IMMUNE) && state.is(BlockTags.DRAGON_IMMUNE)
                    && state.getDestroySpeed(level, pos) == 50 && state.getBlock().getExplosionResistance() == 1200,
                    "protected: " + state);
            check(helper, !WitherBoss.canDestroy(state), "the Wither leaves it: " + state);
        }
        helper.succeed();
    }

    private static void olderRegistry(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRegistry registry = GateRegistry.get(level.getServer());
        GateRecord record = gate(helper, 0);
        CoreEntity core = (CoreEntity) level.getBlockEntity(record.pos());
        registry.delete(record);
        GateRecord again = core.record();
        check(helper, again != null && again.address.equals(record.address) && again.core().equals(record.core())
                && registry.byAddress(record.address) == again, "the same gate with the same address");
        helper.succeed();
    }

    private static void olderWorld(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord record = generatedGate(helper, 14);
        CoreEntity core = (CoreEntity) level.getBlockEntity(record.pos());
        // The registry remembers a restore that this part of the world, brought back from a backup, does not.
        record.renew();
        check(helper, core.record() == null && core.resolve() == CoreEntity.Standing.REVOKED, "an old Core");
        thenDials(helper, from, record, () -> check(helper,
                ((CoreEntity) level.getBlockEntity(record.pos())).record() == record, "set right"));
    }

    private static void silkTouch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos core = gate(helper, 0).pos();
        ItemStack plain = new ItemStack(Items.NETHERITE_PICKAXE);
        ItemStack silk = plain.copy();
        silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH), 1);
        for (BlockPos pos : blocksOf(level, core)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Content.core.get())) {
                continue;
            }
            check(helper, Block.getDrops(state, level, pos, level.getBlockEntity(pos), null, plain).isEmpty(),
                    "nothing without Silk Touch: " + state);
            check(helper, Block.getDrops(state, level, pos, level.getBlockEntity(pos), null, silk).size() == 1,
                    "itself with Silk Touch: " + state);
        }
        helper.succeed();
    }

    private static void locked(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = generatedGate(helper, 0);
        GateRecord own = gate(helper, 14);
        BlockPos core = record.pos();
        BlockPos frame = core.offset(1, 0, 0);
        ServerPlayer player = standAt(helper, core);
        Function<BlockPos, Float> progress = pos ->
                level.getBlockState(pos).getDestroyProgress(player, level, pos);
        check(helper, progress.apply(frame) > 0 && progress.apply(core) > 0, "breakable as shipped");
        Runnable back = loader.option(Option.BREAKABLE, 0);
        check(helper, progress.apply(frame) == 0 && progress.apply(core) == 0, "not breakable");
        check(helper, progress.apply(own.pos().offset(1, 0, 0)) > 0, "a player's gate is nobody's business");
        back.run();
        back = loader.option(Option.EDITABLE, 0);
        check(helper, progress.apply(frame) == 0 && progress.apply(core) > 0, "the Core may still be taken");
        BlockState state = level.getBlockState(frame);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
        Camouflage.onBlock(player, InteractionHand.MAIN_HAND, frame);
        check(helper, Camouflages.look(level, frame) == null
                && ((CamoEntity) level.getBlockEntity(frame)).own(false) == null, "and its look stays");
        back.run();
        level.destroyBlock(core, true);
        ItemEntity drop = coreDrop(level, core);
        ItemStack stack = drop.getItem().copy();
        drop.discard();
        back = loader.option(Option.MOVABLE, 0);
        BlockPos floor = core.offset(0, 8, 0);
        check(helper, place(level, player, stack, floor) == InteractionResult.FAIL
                && level.getBlockState(floor.above()).isAir(), "not placed elsewhere");
        CompoundTag moved = level.getBlockEntity(own.pos()).saveWithFullMetadata(level.registryAccess());
        moved.store("gate", UUIDUtil.CODEC, stack.get(Content.gateRef.get()).id());
        moved.store("core", UUIDUtil.CODEC, stack.get(Content.gateRef.get()).core());
        CoreEntity carried = paste(level, floor.above(3), moved);
        check(helper, carried.resolve() == CoreEntity.Standing.FIXED, "nor moved there by a mod");
        back.run();
        helper.succeed();
    }

    private static void claimed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord record = generatedGate(helper, 14);
        BlockPos frame = record.pos().offset(1, 0, 0);
        UUID valid = record.core();
        level.setBlock(frame, Blocks.AIR.defaultBlockState(), 3);
        Runnable free = loader.claim(frame);
        from.energy.add(40_000_000);
        check(helper, connections(helper).dial(from, record.address, null) == Connections.Result.OK, "dialing");
        helper.startSequence()
                .thenWaitUntil(() -> paced(helper, state(helper, from) == Link.State.IDLE, "still dialing"))
                .thenExecute(() -> {
                    free.run();
                    check(helper, level.getBlockState(frame).isAir() && record.core().equals(valid)
                            && level.getBlockState(record.pos()).is(Content.core.get()), "nothing changed");
                })
                .thenSucceed();
    }

    private static void larger(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord record = generatedGate(helper, 14);
        BlockPos core = record.pos();
        blocksOf(level, core).stream().filter(pos -> !pos.equals(core))
                .forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3));
        // A ring two blocks wider than the old one, around the same Core.
        String[] wide = {".FNNNF.", "N.....N", "N.....N", "N.....N", "F.....F", "FFFCFFF"};
        for (int row = 0; row < wide.length; row++) {
            for (int column = 0; column < wide[row].length(); column++) {
                Block block = switch (wide[row].charAt(column)) {
                    case 'N' -> Content.node.get();
                    case 'F' -> Content.frame.get();
                    default -> null;
                };
                if (block != null) {
                    level.setBlock(core.offset(column - 3, wide.length - 1 - row, 0), block.defaultBlockState(), 3);
                }
            }
        }
        BlockPos broken = core.offset(-3, 2, 0);
        level.setBlock(broken, Blocks.AIR.defaultBlockState(), 3);
        check(helper, !Gates.scan(level, core).ok(), "broken");
        thenDials(helper, from, record, () ->
                check(helper, Gates.scan(level, core).ok() && record.pos().equals(core), "made again"));
    }

    private static void overgrown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = gate(helper, 0);
        level.setBlock(record.pos().offset(0, 2, 0), Blocks.DIRT.defaultBlockState(), 3);
        record.kind(GateRecord.Kind.GENERATED);
        Blueprint.capture(level, record);
        check(helper, record.blueprint() != null, "blueprint kept");
        helper.succeed();
    }

    private static void defaultRestored(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        GateRegistry registry = GateRegistry.get(server);
        ReservedGates.register(server, registry);
        ServerLevel end = server.getLevel(Level.END);
        GateRecord from = gate(helper, 0);
        GateRecord record = registry.all().stream()
                .filter(g -> g.definition.equals("astraporta:default/minecraft:the_end")).findFirst().orElseThrow();
        from.energy.add(40_000_000);
        check(helper, record.pos().getX() >= 3_000, "far from the entrance");
        check(helper, connections(helper).dial(from, record.address, null) == Connections.Result.OK, "dialing");
        helper.startSequence()
                .thenWaitUntil(() -> paced(helper, state(helper, from) == Link.State.OUTGOING,
                        "not open: " + state(helper, from)))
                .thenExecute(() -> {
                    connections(helper).close(from);
                    end.setBlock(record.pos().offset(1, 0, 0), Blocks.AIR.defaultBlockState(), 3);
                    from.energy.add(40_000_000);
                    check(helper, connections(helper).dial(from, record.address, null) == Connections.Result.OK,
                            "dialing again");
                })
                .thenWaitUntil(() -> paced(helper, state(helper, from) == Link.State.OUTGOING,
                        "not open again: " + state(helper, from)))
                .thenExecute(() -> {
                    check(helper, end.getBlockState(record.pos().offset(1, 0, 0)).is(Content.frame.get()), "restored");
                    connections(helper).close(from);
                })
                .thenSucceed();
    }

    // Gates of players.

    private static ItemEntity coreDrop(ServerLevel level, BlockPos near) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(near).inflate(3),
                e -> e.getItem().has(Content.gateRef.get())).getFirst();
    }

    private static void takenApart(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord record = gate(helper, 14);
        BlockPos core = record.pos();
        BlockPos frame = core.offset(1, 0, 0);
        level.setBlock(frame, Blocks.AIR.defaultBlockState(), 3);
        from.energy.add(40_000_000);
        check(helper, connections(helper).dial(from, record.address, null) == Connections.Result.OK, "dialing");
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, state(helper, from) == Link.State.IDLE, "still dialing"))
                .thenExecute(() -> {
                    check(helper, level.getBlockState(frame).isAir() && record.state() == GateRecord.State.PLACED,
                            "an incomplete gate is refused, and nothing is made again");
                    level.destroyBlock(core, true);
                    ItemEntity drop = coreDrop(level, core);
                    ItemStack stack = drop.getItem().copy();
                    drop.discard();
                    check(helper, record.state() == GateRecord.State.CARRIED && stack.getMaxStackSize() == 1,
                            "a mined Core is one item");
                    BlockPos corner = core.offset(-2, 10, 0);
                    BlockPos again = build(level, corner);
                    level.removeBlock(again, false);
                    level.setBlock(again, Content.core.get().defaultBlockState(), 3);
                    Content.core.get().setPlacedBy(level, again, level.getBlockState(again), null, stack);
                    GateRecord placed = gate(level, again);
                    check(helper, placed == record && Gates.scan(level, again).ok(), "the same gate elsewhere");
                    check(helper, connections(helper).dial(from, record.address, null) == Connections.Result.OK,
                            "dialing again");
                })
                .thenWaitUntil(() -> check(helper, state(helper, from) == Link.State.OUTGOING, "not open"))
                .thenExecute(() -> connections(helper).close(from))
                .thenSucceed();
    }

    private static void coreItem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = gate(helper, 0);
        BlockPos core = record.pos();
        level.destroyBlock(core, true);
        ItemEntity drop = coreDrop(level, core);
        check(helper, drop.getAge() == -32768, "it never despawns");
        drop.hurtServer(level, level.damageSources().inFire(), 100);
        drop.hurtServer(level, level.damageSources().lava(), 100);
        drop.hurtServer(level, level.damageSources().cactus(), 100);
        drop.hurtServer(level, level.damageSources().explosion(null, null), 1000);
        check(helper, !drop.isRemoved(), "nothing destroys it");
        drop.setPos(drop.getX(), level.getMinY() - 100, drop.getZ());
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, drop.isRemoved(), "the void takes it"))
                .thenSucceed();
    }

    // Tests.

    private static void identity(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = gate(helper, 0);
        BlockPos core = record.pos();
        check(helper, Gates.scan(level, core).ok(), "the construction is a gate");
        record.energy.add(1234);
        record.insert(Upgrade.CAPACITOR_BASIC);
        String address = record.address;

        level.destroyBlock(core, true);
        check(helper, record.state() == GateRecord.State.CARRIED, "mined Core is carried");
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(core).inflate(3),
                e -> e.getItem().has(Content.gateRef.get()));
        check(helper, drops.size() == 1, "one Core item, got " + drops.size());
        ItemStack stack = drops.getFirst().getItem().copy();
        GateRef ref = stack.get(Content.gateRef.get());
        drops.getFirst().discard();

        BlockPos moved = core.offset(0, 8, 0);
        level.setBlock(moved, Content.core.get().defaultBlockState(), 3);
        Content.core.get().setPlacedBy(level, moved, level.getBlockState(moved), null, stack);
        GateRecord again = gate(level, moved);
        check(helper, again.address.equals(address) && again.energy.amount() == 1234
                && again.upgrades.contains(Upgrade.CAPACITOR_BASIC), "identity, energy and upgrades are kept");

        // The same item a second time, as a copy made in creative mode would be.
        BlockPos copy = core.offset(2, 8, 0);
        level.setBlock(copy, Content.core.get().defaultBlockState(), 3);
        Content.core.get().setPlacedBy(level, copy, level.getBlockState(copy), null, stack);
        CoreEntity second = (CoreEntity) level.getBlockEntity(copy);
        check(helper, second.record() == null && again.pos().equals(moved) && ref.id().equals(again.id),
                "a copy gets nothing");
        helper.succeed();
    }

    private static void energyPort(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = gate(helper, 0);
        TestLoader.Energy port = loader.energy(level, record.pos());
        check(helper, port.insert(500_000, false) == 500_000, "takes energy");
        check(helper, record.energy.amount() == 0, "an aborted insert leaves nothing");
        check(helper, port.insert(Integer.MAX_VALUE, true) == 1_000_000, "input limit per tick");
        check(helper, port.insert(1, true) == 0, "limit counts once per tick");
        check(helper, port.extract(1000) == 0, "nothing can be taken out");
        check(helper, record.energy.amount() == 1_000_000, "committed energy stays");
        helper.succeed();
    }

    private static void addressList(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        GateRecord own = gate(helper, 0);
        List<String> lines = GateCommand.addresses(server).stream().map(Component::getString).toList();
        for (ServerLevel each : server.getAllLevels()) {
            String dimension = each.dimension().identifier().toString();
            check(helper, lines.stream().anyMatch(line -> {
                String[] words = line.split("  ");
                GateRecord listed = GateRegistry.get(server).byAddress(words[1]);
                return words[0].equals(dimension) && listed != null && listed.dimension().equals(dimension);
            }), "an address for " + dimension + " in " + lines);
        }
        check(helper, lines.stream().noneMatch(line -> line.contains(own.address)), "a player's gate is not listed");
        // The command as it is registered, asked by sources without any rights of an operator.
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        GateCommand.register(dispatcher);
        var nobody = server.createCommandSourceStack().withPermission(PermissionSet.NO_PERMISSIONS).withSuppressedOutput();
        check(helper, run(dispatcher, nobody) == 0, "nothing without rights");
        // The mock player of the game is in creative.
        ServerPlayer player = standAt(helper, own.pos());
        check(helper, player.isCreative(), "in creative");
        var creative = player.createCommandSourceStack().withPermission(PermissionSet.NO_PERMISSIONS);
        check(helper, run(dispatcher, creative) == lines.size(), "all of them in creative");
        check(helper, !dispatcher.getRoot().getChild("astraporta").getChild("stats").getRequirement().test(creative),
                "the figures stay the operator's");
        helper.succeed();
    }

    private static int run(CommandDispatcher<CommandSourceStack> dispatcher, CommandSourceStack source) {
        try {
            return dispatcher.execute("astraporta addresses", source);
        } catch (CommandSyntaxException e) {
            return -1;
        }
    }

    private static void skins(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = gate(helper, 0);
        var shape = Gates.scan(level, record.pos()).shape();
        CamoEntity node = (CamoEntity) level.getBlockEntity(Gates.block(shape.nodes().getFirst()));
        CamoEntity core = (CamoEntity) level.getBlockEntity(record.pos());
        GateSkins.apply(level, record, "frame minecraft:stone");
        GateSkins.apply(level, record, "node_lit minecraft:glowstone");
        check(helper, core.own(false) != null && core.own(false).is(Blocks.STONE), "the ring");
        check(helper, node.own(false) == null, "nodes keep their look");
        check(helper, node.own(true) != null && node.own(true).is(Blocks.GLOWSTONE), "lit nodes");
        GateSkins.apply(level, record, "frame minecraft:torch");
        GateSkins.apply(level, record, "frame astraporta:portal_frame");
        check(helper, core.own(false).is(Blocks.STONE), "only full blocks of other kinds");
        GateSkins.apply(level, record, "frame");
        check(helper, core.own(false) == null, "cleared");
        // The way the screen of a Core asks for it.
        ServerPlayer player = standAt(helper, record.pos());
        record.access.owner(player.getUUID());
        request(player, GateControl.Source.CORE, record.pos(), record, "skin", "frame minecraft:stone");
        check(helper, core.own(false) != null && core.own(false).is(Blocks.STONE), "set from the screen");
        request(player, GateControl.Source.CORE, record.pos(), record, "skin", "frame");
        check(helper, core.own(false) == null, "cleared from the screen");
        // A block in the hand, which Astra Fabrica hands over: with glowstone dust for the active gate.
        BlockPos at = record.pos().offset(1, 0, 0);
        CamoEntity frame = (CamoEntity) level.getBlockEntity(at);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOOKSHELF));
        Camouflage.onBlock(player, InteractionHand.MAIN_HAND, at);
        check(helper, Camouflages.look(level, at) == Blocks.BOOKSHELF.defaultBlockState()
                && frame.own(false) == Blocks.BOOKSHELF.defaultBlockState(), "taken and shown");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.GLOWSTONE_DUST));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS));
        Camouflage.onBlock(player, InteractionHand.MAIN_HAND, at);
        check(helper, frame.own(true) == Blocks.GLASS.defaultBlockState()
                && Camouflages.look(level, at) == Blocks.BOOKSHELF.defaultBlockState(), "kept for later");
        // A block that was moved or saved before has its look, and Astra Fabrica does not know it.
        Camouflages.set(level, at, null);
        frame.clearRemoved();
        helper.runAfterDelay(2, () -> {
            check(helper, Camouflages.look(level, at) == Blocks.BOOKSHELF.defaultBlockState(), "shown again");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.setShiftKeyDown(true);
            Camouflage.onBlock(player, InteractionHand.MAIN_HAND, at);
            check(helper, Camouflages.look(level, at) == null && frame.own(false) == null && frame.own(true) == null,
                    "both taken off");
            player.setShiftKeyDown(false);
            helper.succeed();
        });
    }

    private static void tabletPoints(GameTestHelper helper) {
        GateRecord first = gate(helper, 0);
        GateRecord second = gate(helper, 14);
        ServerPlayer player = standAt(helper, first.pos());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.getValue(
                Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "portal_tablet"))));
        check(helper, GateControl.tabletTarget(player) == first, "the gate at hand");
        TabletHighlight.show(player);
        player.teleportTo(second.pos().getX() + 0.5, second.pos().getY() + 1, second.pos().getZ() - 2.5);
        check(helper, GateControl.tabletTarget(player) == second, "the other one, once nearer");
        TabletHighlight.show(player);
        helper.succeed();
    }

    /** Cables ask how much would fit before they put it in, tick after tick. */
    private static void askingFirst(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = gate(helper, 0);
        check(helper, record.insert(Upgrade.CAPACITOR_SINGULAR), "room for several ticks");
        TestLoader.Energy port = loader.energy(level, record.pos());
        long full = record.input();
        check(helper, port.insert(Integer.MAX_VALUE, true) == full, "the first tick");
        Runnable askThenPut = () -> {
            check(helper, port.insert(Integer.MAX_VALUE, false) == full, "asked");
            long put = port.insert(Integer.MAX_VALUE, true);
            check(helper, put == full, "put in after asking: " + put);
            check(helper, port.insert(Integer.MAX_VALUE, true) == 0, "once per tick");
        };
        helper.startSequence()
                .thenIdle(1)
                .thenExecute(askThenPut)
                .thenIdle(1)
                .thenExecute(askThenPut)
                .thenExecute(() -> check(helper, record.energy.amount() + record.shield.amount() == 3 * full,
                        "three ticks of energy: " + record.energy.amount() + "+" + record.shield.amount() + " of " + full
                        + " capacity " + record.energy.capacity()))
                .thenSucceed();
    }

    private static void several(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<GateRecord> from = new ArrayList<>();
        List<GateRecord> to = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            from.add(gate(level, build(level, helper.absolutePos(new BlockPos(0, 2 + 7 * i, 2)))));
            to.add(gate(level, build(level, helper.absolutePos(new BlockPos(14, 2 + 7 * i, 2)))));
            from.get(i).energy.add(40_000_000);
            check(helper, connections(helper).dial(from.get(i), to.get(i).address, null) == Connections.Result.OK,
                    "dialing " + i);
        }
        helper.startSequence()
                .thenWaitUntil(() -> from.forEach(gate -> check(helper, state(helper, gate) == Link.State.OUTGOING,
                        "all open together: " + state(helper, gate))))
                .thenExecute(() -> from.forEach(gate -> throwItem(level, gate.pos())))
                .thenWaitUntil(() -> to.forEach(gate -> check(helper, items(level, gate.pos(), 3) == 1,
                        "one item at each destination")))
                .thenExecute(() -> from.forEach(gate -> connections(helper).close(gate)))
                .thenWaitUntil(() -> from.forEach(gate -> check(helper, state(helper, gate) == Link.State.IDLE,
                        "closed")))
                .thenSucceed();
    }

    private static void rebuilding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = gate(helper, 0);
        String address = record.address;
        record.energy.add(1234);
        BlockPos part = record.pos().offset(-1, 0, 0);
        var block = level.getBlockState(part);
        int gates = GateRegistry.get(level.getServer()).all().size();
        for (int i = 0; i < 200; i++) {
            level.destroyBlock(part, false);
            check(helper, !Gates.scan(level, record.pos()).ok(), "open frame " + i);
            level.setBlock(part, block, 3);
            check(helper, Gates.scan(level, record.pos()).ok(), "whole frame " + i);
        }
        check(helper, GateRegistry.get(level.getServer()).all().size() == gates
                && record.address.equals(address) && record.energy.amount() == 1234, "still the same one gate");
        helper.succeed();
    }

    private static void passage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        connect(helper, from, to, () -> {
            long cost = 40_000_000 - from.energy.amount();
            check(helper, cost > 2_000_000 && cost < 3_000_000, "activation cost " + cost);
            check(helper, to.energy.amount() >= cost / 2 - 100_000 && to.energy.amount() <= cost / 2 + 100_000,
                    "half arrives: " + to.energy.amount());
            check(helper, to.shield.amount() == 0, "the shield is not charged");
            check(helper, level.getBlockState(from.pos()).getValue(GateBlock.ACTIVE), "active look");
            check(helper, connections(helper).dial(to, from.address, null) != Connections.Result.OK,
                    "a connected gate cannot dial");
            // A connection goes one way: what enters the destination gate stays on its side.
            ItemEntity back = throwItem(level, to.pos());
            ItemEntity item = throwItem(level, from.pos());
            helper.startSequence()
                    .thenIdle(12)
                    .thenExecute(() -> {
                        check(helper, !back.isRemoved() && back.getZ() > to.pos().getZ() + 0.5,
                                "nothing travels backwards");
                        back.discard();
                    })
                    .thenWaitUntil(() -> check(helper, items(level, to.pos(), 8) == 1 && items(level, from.pos(), 4) == 0,
                            "the item arrives"))
                    .thenExecute(() -> {
                        check(helper, item.getZ() > to.pos().getZ(), "it comes out on the exit side");
                        check(helper, connections(helper).close(to) == Connections.Result.NOT_YET,
                                "items do not unlock closing");
                        check(helper, connections(helper).close(from) == Connections.Result.OK, "origin closes");
                        check(helper, !level.getBlockState(from.pos()).getValue(GateBlock.ACTIVE)
                                && !level.getBlockState(to.pos()).getValue(GateBlock.ACTIVE), "looks are restored");
                    })
                    .thenSucceed();
        });
    }

    private static void nether(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        check(helper, nether != null, "the server has a nether");
        GateRecord from = gate(helper, 0);
        BlockPos corner = new BlockPos(from.pos().getX(), 80, from.pos().getZ());
        nether.getChunk(corner);
        nether.getChunk(corner.offset(5, 0, 0));
        GateRecord to = gate(nether, build(nether, corner));
        connect(helper, from, to, () -> {
            throwItem(level, from.pos());
            helper.startSequence()
                    .thenWaitUntil(() -> check(helper, items(nether, to.pos(), 4) == 1
                            && items(level, from.pos(), 4) == 0, "the item arrives in the nether"))
                    .thenExecute(() -> connections(helper).close(from))
                    .thenSucceed();
        });
    }

    private static void player(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        connect(helper, from, to, () -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            BlockPos core = from.pos();
            player.teleportTo(core.getX() + 0.5, core.getY() + 1, core.getZ() - 1);
            helper.startSequence()
                    .thenIdle(3)
                    .thenExecute(() -> player.teleportTo(core.getX() + 0.5, core.getY() + 1, core.getZ() + 1.5))
                    .thenWaitUntil(() -> check(helper, player.blockPosition().distSqr(to.pos()) < 16,
                            "the player arrives, at " + player.blockPosition() + " not " + to.pos()))
                    .thenExecute(() -> {
                        check(helper, Math.abs(player.getY() - (to.pos().getY() + 1)) < 0.1, "stays on the ground");
                        check(helper, connections(helper).close(to) == Connections.Result.OK,
                                "the destination may close now");
                        check(helper, from.id.equals(GateRegistry.get(level.getServer()).returnOf(player.getUUID())),
                                "the way back is the gate that was left");
                        level.getServer().getPlayerList().remove(player);
                    })
                    .thenSucceed();
        });
    }

    private static void shield(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        check(helper, to.insert(Upgrade.SHIELD_MODULE), "module fits");
        to.shield.add(5_000_000);
        String key = to.keys.create("friend", level.getRandom().nextBoolean() ? new java.util.Random(1)
                : new java.util.Random(2));
        connect(helper, from, to, () -> {
            long before = to.shield.amount();
            ItemEntity item = throwItem(level, from.pos());
            helper.startSequence()
                    .thenIdle(10)
                    .thenExecute(() -> {
                        check(helper, item.getZ() < from.pos().getZ() + 0.5 && !item.isRemoved(),
                                "repelled on the origin side, at " + item.getZ());
                        check(helper, items(level, to.pos(), 4) == 0, "nothing arrived");
                        check(helper, before - to.shield.amount() >= 50_000, "the impact is paid");
                        check(helper, !connections(helper).unlock(from, "wrong"), "a wrong key");
                        check(helper, connections(helper).unlock(from, key), "the right key");
                        item.discard();
                        throwItem(level, from.pos());
                    })
                    .thenWaitUntil(() -> check(helper, items(level, to.pos(), 4) == 1, "passes once unlocked"))
                    .thenExecute(() -> connections(helper).close(from))
                    .thenSucceed();
        });
    }

    private static void obstacle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        BlockPos inside = to.pos().above(2);
        level.setBlock(inside, Blocks.STONE.defaultBlockState(), 3);
        from.energy.add(40_000_000);
        check(helper, connections(helper).dial(from, to.address, null) == Connections.Result.OK, "dialing");
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, state(helper, from) == Link.State.IDLE, "gives up"))
                .thenExecute(() -> {
                    check(helper, from.energy.amount() == 40_000_000, "a failed dialing is free");
                    level.setBlock(inside, Blocks.AIR.defaultBlockState(), 3);
                    connect(helper, from, to, () -> {
                        level.setBlock(inside, Blocks.STONE.defaultBlockState(), 3);
                        helper.startSequence()
                                .thenWaitUntil(() -> check(helper, state(helper, from) == Link.State.IDLE,
                                        "an obstacle closes"))
                                .thenExecute(() -> check(helper, level.getBlockState(inside).is(Blocks.STONE),
                                        "the obstacle is not destroyed"))
                                .thenSucceed();
                    });
                });
    }

    private static void idle(GameTestHelper helper) {
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        // Enough for the whole idle time.
        from.insert(Upgrade.CAPACITOR_ADVANCED);
        from.energy.add(500_000_000);
        connect(helper, from, to, () -> {
            long opened = helper.getTick();
            helper.startSequence()
                    .thenWaitUntil(() -> check(helper, state(helper, from) == Link.State.IDLE, "closes by itself"))
                    .thenExecute(() -> check(helper, helper.getTick() - opened >= 1190
                            && helper.getTick() - opened <= 1210, "after a minute: " + (helper.getTick() - opened)))
                    .thenSucceed();
        });
    }

    private static void mineConnected(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        BlockPos core = from.pos();
        connect(helper, from, to, () -> {
            level.destroyBlock(core, true);
            check(helper, level.getBlockState(core).isAir(), "the Core is gone, not " + level.getBlockState(core));
            check(helper, level.getEntitiesOfClass(ItemEntity.class, new AABB(core).inflate(3),
                    e -> e.getItem().has(Content.gateRef.get())).size() == 1, "one Core item");
            check(helper, from.state() == GateRecord.State.CARRIED, "carried");
            check(helper, state(helper, to) == Link.State.IDLE, "the connection is closed");
            check(helper, !level.getBlockState(to.pos()).getValue(GateBlock.ACTIVE), "the other gate is dark");
            helper.succeed();
        });
    }

    private static void redstone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        // The frame block beside the Core becomes an interface, with dust next to it.
        BlockPos port = from.pos().offset(1, 0, 0);
        level.setBlock(port, Content.gateInterface.get().defaultBlockState(), 3);
        BlockPos dust = port.offset(0, 0, -1);
        level.setBlock(dust.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(dust, Blocks.REDSTONE_WIRE.defaultBlockState(), 3);
        connect(helper, from, to, () -> helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    check(helper, state(helper, from) == Link.State.OUTGOING, "stays open with dust beside it");
                    level.setBlock(port.offset(0, 0, 1), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                })
                .thenWaitUntil(() -> check(helper, state(helper, from) == Link.State.IDLE, "a signal closes"))
                .thenSucceed());
    }

    private static void earlyQuery(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlock(pos, Content.core.get().defaultBlockState(), 3);
        // A cable beside it asks for energy before the placement is finished.
        loader.energy(level, pos);
        Content.core.get().setPlacedBy(level, pos, level.getBlockState(pos), null,
                new ItemStack(Content.core.get()));
        GateRecord record = gate(level, pos);
        long here = GateRegistry.get(level.getServer()).all().stream()
                .filter(g -> g.state() == GateRecord.State.PLACED && g.pos().equals(pos)).count();
        check(helper, here == 1, "gates at one Core: " + here);
        check(helper, record.pos().equals(pos), "and it is that one");
        helper.succeed();
    }

    private static void privacy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = gate(helper, 0);
        CoreEntity core = (CoreEntity) level.getBlockEntity(record.pos());
        var sent = core.getUpdateTag(level.registryAccess());
        check(helper, !sent.contains("address") && !sent.contains("gate") && !sent.contains("core"),
                "sent to clients: " + sent);
        helper.succeed();
    }

    private static void reload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = gate(helper, 0);
        record.insert(Upgrade.SHIELD_MODULE);
        record.energy.add(4321);
        record.shield.add(99);
        String key = record.keys.create("friend", new java.util.Random(3));
        record.shieldShare = 60;
        record.kind(GateRecord.Kind.GENERATED);
        Blueprint.capture(level, record);
        record.renew();
        record.pending(new GateRecord.Place("minecraft:the_nether", record.pos().above(9)));
        GateRegistry loaded = GateRegistryReload.reload(GateRegistry.get(level.getServer()));
        GateRecord again = loaded.byId(record.id);
        check(helper, again != null && loaded.byAddress(record.address) == again, "found by both");
        check(helper, again.state() == GateRecord.State.PLACED && again.pos().equals(record.pos())
                && again.dimension().equals(record.dimension()) && again.core().equals(record.core()) && again.kind() == record.kind(), "place");
        check(helper, again.energy.amount() == 4321 && again.shield.amount() == 99 && again.shieldShare == 60
                && again.upgrades.equals(record.upgrades), "energy and upgrades");
        check(helper, again.keys.matches(key), "keys");
        check(helper, record.blueprint() != null && record.blueprint().equals(again.blueprint())
                && record.pending().equals(again.pending()), "blueprint and a waiting Core");
        record.pending(null);
        helper.succeed();
    }

    private static void zeroPoint(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRegistry registry = GateRegistry.get(level.getServer());
        GateRecord record = gate(helper, 0);
        check(helper, record.count(Upgrade.ZERO_POINT) == 0, "a player's gate has none");
        check(helper, record.insert(Upgrade.ZERO_POINT) && !record.insert(Upgrade.ZERO_POINT), "one a gate");
        record.recharge(1_000);
        record.recharge(1_005);
        check(helper, record.energy.amount() == 0, "not yet a unit");
        long twoDays = 1_000 + 2 * 86_400_000L;
        record.recharge(twoDays);
        check(helper, record.energy.amount() == 17_280_000, "for the time passed: " + record.energy.amount());
        record.recharge(10 * twoDays);
        check(helper, record.energy.amount() == record.energy.capacity(), "no more than fits");
        record.energy.set(0);
        record.state(GateRecord.State.CARRIED);
        record.recharge(11 * twoDays);
        record.state(GateRecord.State.PLACED);
        record.recharge(12 * twoDays);
        check(helper, record.energy.amount() == 0, "nothing gathered while carried: " + record.energy.amount());

        // A gate of the world from before the module: it gets one when read, and only that once.
        record.remove(Upgrade.ZERO_POINT);
        record.kind(GateRecord.Kind.GENERATED);
        GateRecord old = GateRegistryReload.withoutZeroPoint(registry).byId(record.id);
        check(helper, old.count(Upgrade.ZERO_POINT) == 1, "an old gate gets one: " + old.upgrades);
        check(helper, GateRegistryReload.reload(registry).byId(record.id).count(Upgrade.ZERO_POINT) == 0,
                "a module taken out stays out");

        record.insert(Upgrade.ZERO_POINT);
        // As if the server last saw it an hour ago.
        record.recharge(System.currentTimeMillis() - 3_600_000);
        BlockPos far = record.pos().offset(30_000, 0, 30_000);
        record.place(record.dimension(), far);
        check(helper, !level.isLoaded(far), "nothing is loaded there");
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, record.energy.amount() >= 360_000, "charged by the server"))
                .thenExecute(() -> check(helper, !level.isLoaded(far), "and still not loaded"))
                .thenSucceed();
    }

    private static void shieldModule(GameTestHelper helper) {
        GateRecord record = gate(helper, 0);
        record.insert(Upgrade.SHIELD_MODULE);
        record.shield.add(1000);
        check(helper, record.remove(Upgrade.SHIELD_MODULE), "the module leaves");
        check(helper, record.shield.amount() == 1000, "the energy stays");
        helper.succeed();
    }

    private static GateRecord netherGate(GameTestHelper helper, GateRecord from) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos corner = new BlockPos(from.pos().getX(), 80, from.pos().getZ());
        nether.getChunk(corner);
        nether.getChunk(corner.offset(5, 0, 0));
        return gate(nether, build(nether, corner));
    }

    private static void playerToNether(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = netherGate(helper, from);
        connect(helper, from, to, () -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            BlockPos core = from.pos();
            player.teleportTo(core.getX() + 0.5, core.getY() + 1, core.getZ() - 1);
            helper.startSequence()
                    .thenIdle(3)
                    .thenExecute(() -> player.teleportTo(core.getX() + 0.5, core.getY() + 1, core.getZ() + 1.5))
                    .thenWaitUntil(() -> check(helper, player.level().dimension() == Level.NETHER
                            && player.blockPosition().distSqr(to.pos()) < 16, "the player arrives in the nether"))
                    .thenExecute(() -> {
                        connections(helper).close(to);
                        level.getServer().getPlayerList().remove(player);
                    })
                    .thenSucceed();
        });
    }

    private static <E extends Entity> E add(ServerLevel level, EntityType<E> type, double x, double y, double z) {
        E entity = type.create(level, EntitySpawnReason.COMMAND);
        entity.setPos(x, y, z);
        entity.setNoGravity(true);
        level.addFreshEntity(entity);
        return entity;
    }

    private static void vehicle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        connect(helper, from, to, () -> {
            BlockPos core = from.pos();
            var cart = add(level, EntityTypes.MINECART, core.getX() + 0.5, core.getY() + 1.1, core.getZ() - 1);
            var pig = add(level, EntityTypes.PIG, cart.getX(), cart.getY(), cart.getZ());
            check(helper, pig.startRiding(cart, true, false), "the pig sits");
            helper.startSequence()
                    .thenIdle(3)
                    .thenExecute(() -> cart.setPos(core.getX() + 0.5, core.getY() + 1.1, core.getZ() + 1.5))
                    .thenWaitUntil(() -> {
                        var arrived = level.getEntities(EntityTypes.PIG, new AABB(to.pos()).inflate(5), e -> true);
                        check(helper, arrived.size() == 1 && arrived.getFirst().getVehicle() != null
                                && arrived.getFirst().getVehicle().getType() == EntityTypes.MINECART,
                                "the pig arrives, still riding");
                    })
                    .thenExecute(() -> {
                        check(helper, connections(helper).close(to) == Connections.Result.NOT_YET,
                                "creatures do not unlock closing");
                        connections(helper).close(from);
                    })
                    .thenSucceed();
        });
    }

    private static void arrow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        connect(helper, from, to, () -> {
            BlockPos core = from.pos();
            var arrow = add(level, EntityTypes.ARROW, core.getX() + 0.5, core.getY() + 2.3, core.getZ() - 2.5);
            arrow.setDeltaMovement(new Vec3(0, 0, 3));
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        var arrived = level.getEntities(EntityTypes.ARROW, new AABB(to.pos()).inflate(12), e -> true);
                        check(helper, arrived.size() == 1 && arrived.getFirst().getZ() > to.pos().getZ() + 0.5,
                                "the arrow arrives: " + arrived);
                    })
                    .thenExecute(() -> {
                        check(helper, connections(helper).close(to) == Connections.Result.NOT_YET,
                                "projectiles do not unlock closing");
                        connections(helper).close(from);
                    })
                    .thenSucceed();
        });
    }

    private static void newEntity(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        connect(helper, from, to, () -> {
            BlockPos core = from.pos();
            // Just behind the gate, standing still, with the old position it has before its first tick.
            var item = throwItem(level, core);
            item.setPos(core.getX() + 0.5, core.getY() + 1.5, core.getZ() + 2.5);
            item.setDeltaMovement(Vec3.ZERO);
            item.xOld = 0;
            item.yOld = 0;
            item.zOld = 0;
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        check(helper, !item.isRemoved() && item.blockPosition().distSqr(core) < 25,
                                "it stays where it is, not at " + item.blockPosition());
                        connections(helper).close(from);
                    })
                    .thenSucceed();
        });
    }

    /** The same shape lying flat; returns the Core position. */
    static BlockPos buildFlat(ServerLevel level, BlockPos corner) {
        for (int row = 0; row < RECTANGLE.length; row++) {
            for (int column = 0; column < RECTANGLE[row].length(); column++) {
                BlockPos pos = corner.offset(column, 0, RECTANGLE.length - 1 - row);
                for (int y = -3; y <= 3; y++) {
                    level.setBlock(pos.offset(0, y, 0), Blocks.AIR.defaultBlockState(), 3);
                }
                Block block = switch (RECTANGLE[row].charAt(column)) {
                    case 'C' -> Content.core.get();
                    case 'N' -> Content.node.get();
                    case 'F' -> Content.frame.get();
                    default -> Blocks.AIR;
                };
                if (row != 0 || column != 0) {
                    level.setBlock(pos, block.defaultBlockState(), 3);
                }
            }
        }
        return corner.offset(2, 0, 0);
    }

    private static void horizontal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(level, buildFlat(level, helper.absolutePos(new BlockPos(0, 6, 0))));
        GateRecord to = gate(level, buildFlat(level, helper.absolutePos(new BlockPos(14, 6, 0))));
        check(helper, Gates.scan(level, from.pos()).ok(), "a flat construction is a gate");
        connect(helper, from, to, () -> {
            BlockPos core = from.pos();
            var item = throwItem(level, core);
            item.setPos(core.getX() + 0.5, core.getY() + 2, core.getZ() + 2.5);
            item.setDeltaMovement(new Vec3(0, -0.4, 0));
            helper.startSequence()
                    .thenWaitUntil(() -> check(helper, items(level, to.pos(), 6) == 1
                            && items(level, core, 6) == 0, "the item falls through"))
                    .thenExecute(() -> connections(helper).close(from))
                    .thenSucceed();
        });
    }

    private static void tickets(GameTestHelper helper) {
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        check(helper, connections(helper).loadedChunks() == 0, "nothing held before");
        connect(helper, from, to, () -> {
            check(helper, connections(helper).loadedChunks() >= 25, "both ends held");
            connections(helper).close(from);
            check(helper, connections(helper).loadedChunks() == 0, "released, not "
                    + connections(helper).loadedChunks());
            helper.succeed();
        });
    }

    private static long insert(TestLoader.Energy port, int amount) {
        return port.insert(amount, true);
    }

    private static void earlyPort(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlock(pos, Content.core.get().defaultBlockState(), 3);
        TestLoader.Energy core = loader.energy(level, pos);
        check(helper, insert(core, 1000) == 0, "nothing to take it yet");
        Content.core.get().setPlacedBy(level, pos, level.getBlockState(pos), null,
                new ItemStack(Content.core.get()));
        check(helper, insert(core, 1000) == 1000 && gate(level, pos).energy.amount() == 1000,
                "the held port reaches the real gate");

        // An interface asked before its frame is finished.
        BlockPos corner = helper.absolutePos(new BlockPos(12, 2, 2));
        BlockPos other = build(level, corner);
        BlockPos at = other.offset(1, 0, 0);
        BlockPos missing = other.offset(-1, 0, 0);
        level.setBlock(at, Content.gateInterface.get().defaultBlockState(), 3);
        level.setBlock(missing, Blocks.AIR.defaultBlockState(), 3);
        TestLoader.Energy port = loader.energy(level, at);
        check(helper, port != null && insert(port, 500) == 0, "no gate yet, but a port");
        level.setBlock(missing, Content.frame.get().defaultBlockState(), 3);
        helper.startSequence()
                .thenIdle(25)
                .thenExecute(() -> check(helper, insert(port, 500) == 500 && gate(level, other).energy.amount() == 500,
                        "the same port works once the gate stands"))
                .thenSucceed();
    }

    private static void upkeep(GameTestHelper helper) {
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        connect(helper, from, to, () -> {
            long left = connections(helper).session(from.id).upkeepPerSecond() * 2;
            check(helper, left > 0, "a connection costs something to hold");
            from.energy.set(left);
            helper.startSequence()
                    .thenWaitUntil(() -> check(helper, state(helper, from) == Link.State.IDLE, "runs out and closes"))
                    .thenExecute(() -> check(helper, from.energy.amount() < left / 2, "it was spent"))
                    .thenSucceed();
        });
    }

    private static void broken(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        connect(helper, from, to, () -> {
            level.destroyBlock(to.pos().offset(-1, 0, 0), false);
            helper.startSequence()
                    .thenWaitUntil(() -> check(helper, state(helper, from) == Link.State.IDLE, "damage closes"))
                    .thenExecute(() -> check(helper, !level.getBlockState(from.pos()).getValue(GateBlock.ACTIVE),
                            "the other side goes dark"))
                    .thenSucceed();
        });
    }

    private static void full(GameTestHelper helper) {
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        to.energy.add(Long.MAX_VALUE);
        long capacity = to.energy.amount();
        connect(helper, from, to, () -> {
            check(helper, to.energy.amount() == capacity && capacity == to.energy.capacity(), "no more than fits");
            connections(helper).close(from);
            helper.succeed();
        });
    }

    private static void shieldEmpty(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        to.insert(Upgrade.SHIELD_MODULE);
        to.shield.add(1000);
        connect(helper, from, to, () -> {
            throwItem(level, from.pos());
            helper.startSequence()
                    .thenWaitUntil(() -> check(helper, to.shield.amount() == 0, "the impact empties it"))
                    .thenExecute(() -> {
                        check(helper, items(level, to.pos(), 4) == 0, "that one was still repelled");
                        throwItem(level, from.pos());
                    })
                    .thenWaitUntil(() -> check(helper, items(level, to.pos(), 8) >= 1, "the next passes"))
                    .thenExecute(() -> connections(helper).close(from))
                    .thenSucceed();
        });
    }

    private static void shieldPlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        to.insert(Upgrade.SHIELD_MODULE);
        to.shield.add(5_000_000);
        connect(helper, from, to, () -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            BlockPos core = from.pos();
            player.teleportTo(core.getX() + 0.5, core.getY() + 1, core.getZ() - 1);
            helper.startSequence()
                    .thenIdle(3)
                    .thenExecute(() -> player.teleportTo(core.getX() + 0.5, core.getY() + 1, core.getZ() + 1.5))
                    .thenIdle(3)
                    .thenExecute(() -> {
                        check(helper, player.getZ() < core.getZ() + 0.5, "held back, at " + player.position());
                        check(helper, player.getDeltaMovement().z < 0, "and pushed away");
                        connections(helper).close(from);
                        level.getServer().getPlayerList().remove(player);
                    })
                    .thenSucceed();
        });
    }

    private static long litNodes(ServerLevel level, BlockPos core) {
        return BlockPos.betweenClosedStream(core.offset(-2, 0, 0), core.offset(2, 4, 0))
                .filter(p -> level.getBlockState(p).is(Content.node.get())
                        && level.getBlockState(p).getValue(GateBlock.ACTIVE))
                .count();
    }

    private static void dialingNodes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        from.energy.add(40_000_000);
        check(helper, connections(helper).dial(from, to.address, null) == Connections.Result.OK, "dialing");
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, litNodes(level, from.pos()) == 3, "three characters, three Nodes"))
                .thenExecute(() -> {
                    check(helper, litNodes(level, to.pos()) == 0, "the destination knows nothing yet");
                    // Giving up while dialing puts them out.
                    connections(helper).close(from);
                    check(helper, litNodes(level, from.pos()) == 0, "dark again");
                })
                .thenSucceed();
    }

    private static boolean isOurs(ItemStack stack, String path) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem())
                .equals(Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, path));
    }

    private static void loot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Map<String, String> finds = Map.of("chests/simple_dungeon", "address_scroll",
                "chests/ancient_city", "data_crystal", "gameplay/fishing/treasure", "address_scroll");
        finds.forEach((table, item) -> {
            var params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)));
            if (table.startsWith("gameplay")) {
                params.withParameter(LootContextParams.TOOL, new ItemStack(Items.FISHING_ROD));
            }
            var built = params.create(table.startsWith("gameplay") ? LootContextParamSets.FISHING
                    : LootContextParamSets.CHEST);
            var loot = level.getServer().reloadableRegistries().getLootTable(
                    ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace(table)));
            boolean found = false;
            for (int i = 0; i < 300 && !found; i++) {
                found = loot.getRandomItems(built).stream().anyMatch(s -> isOurs(s, item));
            }
            check(helper, found, item + " in " + table);
        });
        helper.succeed();
    }

    private static void brushing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        var table = ResourceKey.create(Registries.LOOT_TABLE,
                Identifier.withDefaultNamespace("archaeology/trail_ruins_rare"));
        int fragments = 0;
        int others = 0;
        for (int seed = 1; seed <= 100; seed++) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, Blocks.SUSPICIOUS_GRAVEL.defaultBlockState(), 3);
            BrushableBlockEntity sand = (BrushableBlockEntity) level.getBlockEntity(pos);
            sand.setLootTable(table, seed);
            sand.brush(level.getGameTime(), level, player, Direction.UP, new ItemStack(Items.BRUSH));
            if (isOurs(sand.getItem(), "address_fragment")) {
                fragments++;
            } else if (!sand.getItem().isEmpty()) {
                others++;
            }
        }
        level.getServer().getPlayerList().remove(player);
        check(helper, fragments > 0 && others > fragments, "fragments " + fragments + ", other finds " + others);
        helper.succeed();
    }

    private static void recipes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Found, or made by the gate itself.
        List<String> notCrafted = List.of("access_card", "address_scroll", "expedition_journal", "data_crystal",
                "address_fragment", "zero_point_module");
        // Offered only beside a mod that draws the view; its own test checks that.
        if (!loader.loaded("ipreforged") && !loader.loaded("immersive_portals")) {
            notCrafted = Stream.concat(notCrafted.stream(), Stream.of("vision_module")).toList();
        }
        Set<String> obtainable = Obtainable.items(level.getServer());
        for (var id : BuiltInRegistries.ITEM.keySet()) {
            if (id.getNamespace().equals(AstraPorta.MOD_ID) && !notCrafted.contains(id.getPath())) {
                check(helper, obtainable.contains(id.toString()),
                        "a way to " + id + " and to every part of it, from what the world gives");
            }
        }
        // Frame and nodes need Silk Touch; a test of their own checks that.
        for (Block block : List.of(Content.gateInterface.get(), Content.console.get())) {
            List<ItemStack> drops = block.defaultBlockState().getDrops(new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                    .withParameter(LootContextParams.TOOL, new ItemStack(Items.IRON_PICKAXE)));
            check(helper, drops.size() == 1 && drops.getFirst().is(block.asItem()), "drops itself: " + block);
        }
        helper.succeed();
    }

    private static void shipped(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel();
        GateRegistry registry = GateRegistry.get(overworld.getServer());
        ReservedGates.register(overworld.getServer(), registry);
        List<ReservedGates.Definition> definitions = ReservedGates.definitions();
        check(helper, definitions.size() == 2, "two ship with the mod, got " + definitions.size());
        for (ReservedGates.Definition definition : definitions) {
            GateRecord record = registry.all().stream().filter(g -> g.definition.equals(definition.id()))
                    .findFirst().orElseThrow();
            ServerLevel level = overworld.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,
                    Identifier.parse(definition.dimension())));
            if (record.state() == GateRecord.State.RESERVED) {
                BlockPos core = definition.core();
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) {
                        level.getChunk((core.getX() >> 4) + x, (core.getZ() >> 4) + z);
                    }
                }
                check(helper, ReservedGates.place(level, record), "builds: " + definition.id());
            }
            var scan = Gates.scan(level, record.pos());
            check(helper, scan.ok(), definition.id() + " is a gate: " + scan.status());
        }
        // Reading a found scroll names one of them.
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack scroll = new ItemStack(BuiltInRegistries.ITEM.getValue(
                Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "address_scroll")));
        player.setItemInHand(InteractionHand.MAIN_HAND, scroll);
        scroll.getItem().use(overworld, player, InteractionHand.MAIN_HAND);
        String address = ItemData.read(player.getItemInHand(InteractionHand.MAIN_HAND)).getStringOr("address", "");
        // A writing with a puzzle keeps the answer to itself.
        check(helper, address.isEmpty()
                ? !ItemData.read(player.getItemInHand(InteractionHand.MAIN_HAND)).getStringOr("definition", "").isEmpty()
                : registry.byAddress(address) != null && !registry.byAddress(address).definition.isEmpty(),
                "a real address: " + address);
        overworld.getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static void ruins(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Identifier id = Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "ruined_gate");
        check(helper, level.registryAccess().lookupOrThrow(Registries.STRUCTURE).containsKey(id), "a structure");
        check(helper, level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
                .containsKey(Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "ruined_gates")), "placed");
        var template = level.getStructureTemplateManager().get(id).orElseThrow();
        BlockPos at = helper.absolutePos(new BlockPos(0, 2, 0));
        template.placeInWorld(level, at, at, new StructurePlaceSettings(), level.getRandom(), 2);
        BlockPos core = at.offset(4, 0, 3);
        check(helper, level.getBlockState(core).is(Content.core.get()), "a Core");
        check(helper, Gates.scan(level, core).ok(), "a complete gate: " + Gates.scan(level, core).status());
        // Whoever arrives can dial home from here.
        check(helper, level.getBlockState(at.offset(7, 1, 2)).is(Content.console.get()), "a console by the gate");
        var chest = (RandomizableContainerBlockEntity) level.getBlockEntity(at.offset(1, 1, 1));
        check(helper, chest.getLootTable() != null, "a chest with finds");
        chest.unpackLootTable(null);
        check(helper, !chest.isEmpty(), "the table gives something");
        // Found as it stands, it becomes a gate anyone may use.
        check(helper, gate(level, core).access.may(java.util.UUID.randomUUID(),
                com.universium.astraporta.core.security.Access.Permission.DIAL), "open to the finder");
        helper.succeed();
    }

    private static void generated(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Far from every other test, on ground that only the generator touches.
        BlockPos at = helper.absolutePos(BlockPos.ZERO).offset(3000, 0, 3000);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                level.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
            }
        }
        int ground = level.getHeight(Heightmap.Types.WORLD_SURFACE, at.getX() + 40, at.getZ() + 40) - 1;
        level.getServer().getCommands().performPrefixedCommand(
                level.getServer().createCommandSourceStack().withSuppressedOutput(),
                "place structure astraporta:ruined_gate " + at.getX() + " " + ground + " " + at.getZ());
        List<BlockPos> cores = new ArrayList<>();
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                level.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z).getBlockEntities().values().stream()
                        .filter(e -> e instanceof CoreEntity)
                        .forEach(e -> cores.add(e.getBlockPos()));
            }
        }
        check(helper, cores.size() == 1, "one ruin with one Core, got " + cores.size());
        BlockPos core = cores.getFirst();
        check(helper, Gates.scan(level, core).ok(), "a complete gate: " + Gates.scan(level, core).status());
        check(helper, core.getY() == ground, "its floor is the ground: core " + core.getY() + ", ground " + ground);
        helper.succeed();
    }

    static void request(ServerPlayer player, GateControl.Source source, BlockPos pos, GateRecord gate,
                                String action, String argument) {
        GateControl.act(player, new GateActionPayload(source.ordinal(), pos, gate.address, action, argument));
    }

    private static ServerPlayer standAt(GameTestHelper helper, BlockPos pos) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.teleportTo(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() - 2.5);
        return player;
    }

    /** Everything a request could change. */
    private static String state(GameTestHelper helper, GateRecord gate, boolean connection) {
        return gate.shieldOn + " " + gate.shieldShare + " " + gate.access.open() + " " + gate.exitSide + " "
                + gate.entrySide + " " + gate.color + " " + gate.keys.keys().keySet() + " "
                + gate.access.members() + " " + gate.upgrades + (connection ? " " + state(helper, gate) : "");
    }

    private static final String[][] ACTIONS = {{"close", ""}, {"shield", ""}, {"shield_share", ""}, {"open", ""},
            {"exit_side", ""}, {"entry_side", ""}, {"color", "112233"}, {"create_key", "mine"},
            {"revoke_key", "friend"}, {"allow", "test-mock-player"}, {"deny", "test-mock-player"},
            {"eject", "capacitor_basic"}};

    private static void requests(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord own = gate(helper, 0);
        GateRecord other = gate(helper, 14);
        BlockPos core = own.pos();
        ServerPlayer owner = standAt(helper, core);
        ServerPlayer stranger = standAt(helper, core);
        own.access.owner(owner.getUUID());
        own.insert(Upgrade.CAPACITOR_BASIC);
        own.keys.create("friend", new java.util.Random(5));
        own.energy.add(50_000_000);
        String before = state(helper, own, true);

        // Whatever the player may do, a device does only its own part.
        for (String action : List.of("dial", "close", "unlock", "shield", "save", "forget")) {
            check(helper, !GateControl.allows(GateControl.Source.CORE, action), "a Core does not " + action);
        }
        for (String[] action : ACTIONS) {
            check(helper, GateControl.allows(GateControl.Source.CONSOLE, action[0]) == action[0].equals("close"),
                    "a console and " + action[0]);
        }
        for (GateControl.Source source : GateControl.Source.values()) {
            check(helper, GateControl.allows(source, "refresh"), source + " screens stay up to date");
        }
        check(helper, !GateControl.allows(GateControl.Source.TABLET, "open")
                && !GateControl.allows(GateControl.Source.TABLET, "eject"), "a tablet does not configure");

        // The memory module keeps the last destinations, newest first and each once.
        own.remember("AAAAAAA", 3);
        check(helper, own.recent.isEmpty(), "nothing is kept without the module");
        own.insert(Upgrade.MEMORY);
        for (String address : List.of("AAAAAAA", "BBBBBBB", "CCCCCCC", "AAAAAAA", "DDDDDDD")) {
            own.remember(address, 3);
        }
        check(helper, own.recent.equals(List.of("DDDDDDD", "AAAAAAA", "CCCCCCC")), "recent: " + own.recent);
        own.remove(Upgrade.MEMORY);
        check(helper, own.recent.isEmpty(), "they go with the module");

        for (String[] action : ACTIONS) {
            request(stranger, GateControl.Source.CORE, core, own, action[0], action[1]);
        }
        request(stranger, GateControl.Source.CORE, core, own, "dial", other.address);
        check(helper, state(helper, own, true).equals(before), "a stranger changed " + state(helper, own, true));

        // A member who may only look and nothing else.
        ServerPlayer guest = standAt(helper, core);
        own.access.grant(guest.getUUID(), EnumSet.of(Access.Permission.OPERATE));
        before = state(helper, own, true);
        for (String[] action : ACTIONS) {
            request(guest, GateControl.Source.CORE, core, own, action[0], action[1]);
        }
        check(helper, state(helper, own, true).equals(before), "a guest changed " + state(helper, own, true));

        // The owner, but not really there.
        ServerPlayer second = standAt(helper, core);
        own.access.owner(second.getUUID());
        before = state(helper, own, true);
        request(second, GateControl.Source.CORE, core.above(), own, "open", "");
        request(second, GateControl.Source.CONSOLE, core, own, "open", "");
        request(second, GateControl.Source.TABLET, core, own, "open", "");
        GateControl.act(second, new GateActionPayload(7, core, own.address, "open", ""));
        GateControl.act(second, new GateActionPayload(-1, core, own.address, "open", ""));
        request(second, GateControl.Source.CORE, core, own, "color", "not a colour");
        request(second, GateControl.Source.CORE, core, own, "nonsense", "");
        second.teleportTo(core.getX() + 0.5, core.getY() + 1, core.getZ() - 40);
        request(second, GateControl.Source.CORE, core, own, "open", "");
        check(helper, state(helper, own, true).equals(before), "from afar: " + state(helper, own, true));

        // Twenty requests in a second are answered, the rest are not: an even number of toggles remains.
        ServerPlayer eager = standAt(helper, core);
        own.access.owner(eager.getUUID());
        boolean open = own.access.open();
        for (int i = 0; i < 25; i++) {
            request(eager, GateControl.Source.CORE, core, own, "open", "");
        }
        check(helper, own.access.open() == open, "the rate limit holds");
        for (ServerPlayer player : List.of(owner, stranger, guest, second, eager)) {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static void devices(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        BlockPos core = from.pos();
        ServerPlayer keeper = standAt(helper, to.pos());
        to.access.owner(keeper.getUUID());
        to.insert(Upgrade.SHIELD_MODULE);
        to.shield.add(5_000_000);
        request(keeper, GateControl.Source.CORE, to.pos(), to, "create_key", "friend");
        ItemStack card = keeper.getInventory().getNonEquipmentItems().stream()
                .filter(s -> s.is(Content.accessCard.get())).findFirst().orElse(ItemStack.EMPTY);
        check(helper, !card.isEmpty(), "a card with the key");

        ServerPlayer player = standAt(helper, core);
        ItemStack tablet = new ItemStack(BuiltInRegistries.ITEM.getValue(
                Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "portal_tablet")));
        player.setItemInHand(InteractionHand.MAIN_HAND, tablet);
        player.setItemInHand(InteractionHand.OFF_HAND, card.copy());
        player.getItemInHand(InteractionHand.OFF_HAND).getItem().use(level, player, InteractionHand.OFF_HAND);
        check(helper, ItemData.read(tablet).getCompoundOrEmpty("keys").contains(to.address), "the tablet learns it");

        request(player, GateControl.Source.TABLET, core, from, "save", to.address + "Outpost");
        check(helper, ItemData.read(tablet).getCompoundOrEmpty("book").getStringOr(to.address, "")
                .equals("Outpost"), "saved in the address book");
        request(player, GateControl.Source.TABLET, core, from, "forget", to.address);
        check(helper, !ItemData.read(tablet).getCompoundOrEmpty("book").contains(to.address), "forgotten");

        BlockPos panel = core.offset(0, 0, -4);
        level.setBlock(panel, Content.console.get().defaultBlockState(), 3);
        ConsoleEntity console = (ConsoleEntity) level.getBlockEntity(panel);
        GateControl.openConsole(player, console, false);
        check(helper, console.gate() != null, "paired with a gate in range");
        java.util.UUID first = console.gate();
        GateControl.openConsole(player, console, true);
        check(helper, first.equals(console.gate()) && first.equals(from.id), "an owned gate is not offered");
        to.access.open(true);
        GateControl.openConsole(player, console, true);
        check(helper, first.equals(console.gate()), "who does not configure the gate cannot pair it away");
        from.access.owner(player.getUUID());
        GateControl.openConsole(player, console, true);
        check(helper, !first.equals(console.gate()), "sneaking pairs the next one");

        from.energy.add(40_000_000);
        request(player, GateControl.Source.TABLET, core, from, "dial", to.address);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, state(helper, from) == Link.State.OUTGOING, "dialed by tablet"))
                .thenExecute(() -> {
                    check(helper, connections(helper).shieldRaised(connections(helper).session(from.id)), "shielded");
                    request(player, GateControl.Source.TABLET, core, from, "unlock", "");
                    check(helper, !connections(helper).shieldRaised(connections(helper).session(from.id)),
                            "the stored key is sent");
                    request(player, GateControl.Source.TABLET, core, from, "close", "");
                    check(helper, state(helper, from) == Link.State.IDLE, "closed by tablet");
                    level.getServer().getPlayerList().remove(player);
                    level.getServer().getPlayerList().remove(keeper);
                })
                .thenExecute(() -> check(helper, GateControl.traffic().matches("views sent: [1-9]\\d*, average \\d{2,4} bytes"),
                        GateControl.traffic()))
                .thenSucceed();
    }

    private static void leftovers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord gate = gate(helper, 0);
        CoreEntity core = (CoreEntity) level.getBlockEntity(gate.pos());
        // What a crash leaves behind: lit blocks and no connection.
        level.setBlock(gate.pos(), level.getBlockState(gate.pos()).setValue(GateBlock.ACTIVE, true), 3);
        connections(helper).settle(gate, core);
        check(helper, !level.getBlockState(gate.pos()).getValue(GateBlock.ACTIVE), "dark again");
        check(helper, connections(helper).stats().startsWith("gates "), connections(helper).stats());
        TagKey<EntityType<?>> noTravel = TagKey.create(Registries.ENTITY_TYPE,
                Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "no_travel"));
        check(helper, BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("snow_golem"))
                .builtInRegistryHolder().is(noTravel), "a pack's list is read");
        helper.succeed();
    }

    private static void appearance(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        ServerPlayer owner = standAt(helper, from.pos());
        from.access.owner(owner.getUUID());
        for (String setting : new String[]{"opacity", "speed", "ripples", "emissive", "glow", "light", "particles",
                "tint ff0000"}) {
            request(owner, GateControl.Source.CORE, from.pos(), from, "look", setting);
        }
        Appearance look = from.appearance;
        check(helper, look.opacity() == 85 && look.speed() == 2 && look.ripples() == 2 && !look.emissive()
                && look.glow() && look.light() == 15 && look.particles() && look.tint() == 0xff0000, "set: " + look);
        level.getServer().getPlayerList().remove(owner);
        BlockPos node = from.pos().offset(0, 4, 0).immutable();
        BlockPos frame = from.pos().offset(1, 0, 0).immutable();
        CamoEntity camo = (CamoEntity) level.getBlockEntity(frame);
        camo.look(false, Blocks.STONE.defaultBlockState());
        camo.look(true, Blocks.GLOWSTONE.defaultBlockState());
        check(helper, Camouflages.look(level, frame) == Blocks.STONE.defaultBlockState(), "the unlit look");
        connect(helper, from, to, () -> {
            check(helper, Camouflages.look(level, frame) == Blocks.GLOWSTONE.defaultBlockState(), "the lit look");
            var lit = level.getBlockState(from.pos());
            check(helper, lit.getValue(GateBlock.LIGHT) == 15 && lit.getLightEmission() == 15, "real light");
            check(helper, ((CamoEntity) level.getBlockEntity(from.pos())).appearance().equals(look), "dressed");
            CoreEntity core = (CoreEntity) level.getBlockEntity(from.pos());
            check(helper, core.surface().look().equals(look), "the surface knows its look");
            connections(helper).close(from);
            check(helper, level.getBlockState(from.pos()).getValue(GateBlock.LIGHT) == 0, "dark again");
            check(helper, ((CamoEntity) level.getBlockEntity(from.pos())).appearance() == null, "undressed");
            check(helper, Camouflages.look(level, frame) == Blocks.STONE.defaultBlockState(), "unlit again");
            helper.succeed();
        });
    }

    /** A vertical ring around an opening of the given size; returns the Core at the bottom. */
    private static BlockPos buildRing(ServerLevel level, BlockPos corner, int size) {
        BlockPos core = corner.offset(size / 2, 0, 0);
        List<BlockPos> ring = new ArrayList<>();
        for (int i = 1; i <= size; i++) {
            ring.add(corner.offset(i, 0, 0));
            ring.add(corner.offset(i, size + 1, 0));
            ring.add(corner.offset(0, i, 0));
            ring.add(corner.offset(size + 1, i, 0));
        }
        for (int x = 1; x <= size; x++) {
            for (int y = 1; y <= size; y++) {
                level.setBlock(corner.offset(x, y, 0), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        int nodes = 0;
        for (int i = 0; i < ring.size(); i++) {
            BlockPos pos = ring.get(i);
            Block block = pos.equals(core) ? Content.core.get()
                    : nodes < 8 && i % (ring.size() / 8) == 1 ? Content.node.get() : Content.frame.get();
            nodes += block == Content.node.get() ? 1 : 0;
            level.setBlock(pos, block.defaultBlockState(), 3);
        }
        return core;
    }

    private static void supergate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Runnable restore = loader.supergates();
        BlockPos base = helper.absolutePos(BlockPos.ZERO).offset(0, 0, 600);
        // The test server runs its ticks unthrottled, so the ground is generated before anything waits for it.
        for (int x = -2; x <= 9; x++) {
            for (int z = -4; z <= 7; z++) {
                level.setChunkForced((base.getX() >> 4) + x, (base.getZ() >> 4) + z, true);
                level.getChunk((base.getX() >> 4) + x, (base.getZ() >> 4) + z);
            }
        }
        BlockPos first = buildRing(level, base, 100);
        BlockPos second = buildRing(level, base.offset(0, 0, 40), 100);
        long start = System.nanoTime();
        var scan = Gates.scan(level, first);
        long scanMicros = (System.nanoTime() - start) / 1000;
        check(helper, scan.ok(), "a supergate: " + scan.status());
        check(helper, scan.shape().open().cardinality() == 10_000, "its opening " + scan.shape().open().cardinality());
        GateRecord from = gate(level, first);
        GateRecord to = gate(level, second);
        from.energy.resize(Long.MAX_VALUE);
        from.energy.add(100_000_000_000L);
        check(helper, connections(helper).dial(from, to.address, null) == Connections.Result.OK, "dialing");
        // Half way up and a quarter from the left.
        ItemEntity[] item = {null};
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, state(helper, from) == Link.State.OUTGOING,
                        "not open: " + state(helper, from)))
                .thenExecute(() -> {
                    AstraPorta.LOGGER.info("Supergate: scan {} us, {} loaded chunks, {} longs of surface", scanMicros,
                            connections(helper).loadedChunks(),
                            ((CoreEntity) level.getBlockEntity(first)).surface().open().length);
                    item[0] = new ItemEntity(level, first.getX() - 25 + 0.5, first.getY() + 50.5, first.getZ() - 1.5,
                            new ItemStack(Items.DIAMOND));
                    item[0].setDeltaMovement(new Vec3(0, 0, 0.4));
                    item[0].setNoGravity(true);
                    item[0].setNeverPickUp();
                    level.addFreshEntity(item[0]);
                })
                .thenWaitUntil(() -> check(helper, level.getEntitiesOfClass(ItemEntity.class,
                        new AABB(second.offset(-25, 50, 0)).inflate(4), e -> e.getItem().is(Items.DIAMOND)).size() == 1,
                        "it arrives at the same relative place"))
                .thenExecute(() -> {
                    connections(helper).close(from);
                    restore.run();
                    for (int x = -2; x <= 9; x++) {
                        for (int z = -4; z <= 7; z++) {
                            level.setChunkForced((base.getX() >> 4) + x, (base.getZ() >> 4) + z, false);
                        }
                    }
                })
                .thenSucceed();
    }

    private static void otherRuins(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var expected = java.util.Map.of("nether_gate", List.of(Upgrade.ZERO_POINT, Upgrade.CAPACITOR_BASIC, Upgrade.EFFICIENCY),
                "end_gate", List.of(Upgrade.ZERO_POINT, Upgrade.CAPACITOR_ADVANCED, Upgrade.SHIELD_MODULE));
        int x = 0;
        for (var ruin : expected.entrySet()) {
            Identifier id = Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, ruin.getKey());
            check(helper, level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                    .containsKey(ResourceKey.create(Registries.STRUCTURE, id)), "the structure " + ruin.getKey());
            var template = level.getStructureTemplateManager().get(id).orElseThrow();
            BlockPos at = helper.absolutePos(new BlockPos(x, 2, 0));
            template.placeInWorld(level, at, at, new StructurePlaceSettings(), level.getRandom(), 2);
            var size = template.getSize();
            BlockPos core = BlockPos.betweenClosedStream(at, at.offset(size.getX() - 1, size.getY() - 1, 6))
                    .filter(p -> level.getBlockState(p).is(Content.core.get())).findFirst().orElseThrow()
                    .immutable();
            check(helper, Gates.scan(level, core).ok(), ruin.getKey() + " is a gate: " + Gates.scan(level, core).status());
            check(helper, gate(level, core).upgrades.equals(ruin.getValue()), "upgrades " + gate(level, core).upgrades);
            x += 14;
        }
        helper.succeed();
    }

    private static void modules(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord gate = gate(helper, 0);
        GateRecord other = gate(helper, 14);
        BlockPos core = gate.pos();
        // The frame block beside the Core.
        BlockPos side = core.offset(1, 0, 0);
        level.setBlock(side, Content.gateInterface.get().defaultBlockState(), 3);
        PortalControl port = loader.control(level, side);
        check(helper, port != null && port.status().getStringOr("address", "").equals(gate.address), "reads");
        gate.energy.add(40_000_000);
        check(helper, !port.dial(other.address), "no control without the automation module");

        ServerPlayer owner = standAt(helper, core);
        ServerPlayer stranger = standAt(helper, core);
        gate.access.owner(owner.getUUID());
        for (ServerPlayer player : List.of(owner, stranger)) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.getValue(
                    Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "portal_tablet"))));
            player.teleportTo(core.getX() + 1000, core.getY(), core.getZ());
        }
        boolean raised = gate.shieldOn;
        request(owner, GateControl.Source.TABLET, core, gate, "shield", "");
        check(helper, gate.shieldOn == raised, "out of range without the module");
        gate.insert(Upgrade.WIRELESS);
        gate.insert(Upgrade.SECURITY);
        request(owner, GateControl.Source.TABLET, core, gate, "shield", "");
        check(helper, gate.shieldOn != raised, "the module carries the owner's request");
        request(stranger, GateControl.Source.TABLET, core, gate, "shield", "");
        check(helper, gate.shieldOn != raised, "but not a stranger's, even of the same gate");

        stranger.teleportTo(core.getX() + 0.5, core.getY() + 1, core.getZ() - 2.5);
        // Open to everyone, the gate is theirs to use but not to configure.
        gate.access.open(true);
        request(stranger, GateControl.Source.CORE, core, gate, "color", "000000");
        check(helper, gate.log.size() == 1 && gate.log.getFirst().startsWith("refused configure"), "noted: " + gate.log);

        gate.insert(Upgrade.AUTOMATION);
        check(helper, port.dial(other.address), "dials for a machine");
        check(helper, port.status().getStringOr("state", "").equals("DIALING"), "" + port.status());
        check(helper, port.close(), "and hangs up");
        level.getServer().getPlayerList().remove(owner);
        level.getServer().getPlayerList().remove(stranger);
        helper.succeed();
    }

    private static void inventory(GameTestHelper helper) {
        GateRecord gate = gate(helper, 0);
        ServerPlayer owner = standAt(helper, gate.pos());
        ServerPlayer stranger = standAt(helper, gate.pos());
        gate.access.owner(owner.getUUID());
        CoreMenu menu = new CoreMenu(1, owner.getInventory(), gate);
        check(helper, menu.stillValid(owner), "the owner at the Core");
        Item vision = Content.upgrades.get(Upgrade.MEMORY).get();
        Item capacitor = Content.upgrades.get(Upgrade.CAPACITOR_BASIC).get();
        // The first slot of the hot bar comes after the modules and the rest of the inventory.
        int hotbar = CoreMenu.MODULES + 27;

        // A stack of two: one goes in, a second of the same is refused and stays with the player.
        owner.getInventory().setItem(0, new ItemStack(vision, 2));
        menu.clicked(hotbar, 0, ContainerInput.QUICK_MOVE, owner);
        menu.clicked(hotbar, 0, ContainerInput.QUICK_MOVE, owner);
        check(helper, gate.count(Upgrade.MEMORY) == 1 && owner.getInventory().getItem(0).getCount() == 1,
                "one in: " + gate.upgrades);
        menu.setCarried(new ItemStack(vision, 2));
        menu.clicked(1, 0, ContainerInput.PICKUP, owner);
        check(helper, gate.count(Upgrade.MEMORY) == 1 && menu.getCarried().getCount() == 2, "not a second one");
        menu.setCarried(ItemStack.EMPTY);

        // Taken out by hand.
        menu.clicked(0, 0, ContainerInput.PICKUP, owner);
        check(helper, gate.upgrades.isEmpty() && menu.getCarried().is(vision), "out: " + gate.upgrades);
        menu.clicked(1, 0, ContainerInput.PICKUP, owner);
        check(helper, gate.count(Upgrade.MEMORY) == 1 && menu.getCarried().isEmpty(), "and in again");

        // What the stored energy needs stays.
        gate.insert(Upgrade.CAPACITOR_BASIC);
        menu.broadcastChanges();
        gate.energy.add(gate.energy.capacity());
        int slot = menu.module(0) == Upgrade.CAPACITOR_BASIC ? 0 : 1;
        check(helper, menu.module(slot) == Upgrade.CAPACITOR_BASIC, "the menu follows the gate");
        menu.clicked(slot, 0, ContainerInput.PICKUP, owner);
        menu.clicked(slot, 0, ContainerInput.QUICK_MOVE, owner);
        check(helper, gate.count(Upgrade.CAPACITOR_BASIC) == 1 && menu.getCarried().isEmpty()
                && !owner.getInventory().contains(new ItemStack(capacitor)), "the capacitor stays");

        gate.access.open(true);
        CoreMenu other = new CoreMenu(2, stranger.getInventory(), gate);
        other.clicked(1 - slot, 0, ContainerInput.PICKUP, stranger);
        check(helper, gate.count(Upgrade.MEMORY) == 1 && other.getCarried().isEmpty(), "a user takes nothing out");

        helper.getLevel().setBlock(gate.pos(), Blocks.AIR.defaultBlockState(), 3);
        check(helper, !menu.stillValid(owner), "closed once the Core is gone");
        helper.getLevel().getServer().getPlayerList().remove(owner);
        helper.getLevel().getServer().getPlayerList().remove(stranger);
        helper.succeed();
    }

    private static void moved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        GateRecord record = gate(helper, 0);
        String address = record.address;
        record.energy.add(777);
        level.destroyBlock(record.pos(), true);
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(record.pos()).inflate(3),
                e -> e.getItem().has(Content.gateRef.get()));
        ItemStack stack = drops.getFirst().getItem().copy();
        drops.getFirst().discard();
        BlockPos there = new BlockPos(helper.absolutePos(BlockPos.ZERO).getX(), 70, 4000);
        nether.getChunk(there);
        nether.setBlock(there, Content.core.get().defaultBlockState(), 3);
        Content.core.get().setPlacedBy(nether, there, nether.getBlockState(there), null, stack);
        GateRecord again = gate(nether, there);
        check(helper, again.address.equals(address) && again.energy.amount() == 777
                && again.dimension().equals("minecraft:the_nether"), "the same gate in " + again.dimension());
        nether.removeBlock(there, false);
        helper.succeed();
    }

    private static void exploits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        check(helper, from.energy.add(-1000) == 0 && !from.energy.take(-1000) && from.energy.amount() == 0,
                "no negative amounts");
        check(helper, from.insert(Upgrade.CAPACITOR_SINGULAR), "a huge store");
        for (int i = 1; i < 4; i++) {
            from.insert(Upgrade.CAPACITOR_SINGULAR);
        }
        from.energy.add(3_500_000_000_000L);
        check(helper, from.energy.amount() == 3_500_000_000_000L, "beyond int: " + from.energy.amount());
        TestLoader.Energy port = loader.energy(level, from.pos());
        long read = port.amount();
        check(helper, read <= loader.mostRead() && read >= Math.min(3_500_000_000_000L, loader.mostRead() - 1),
                "and read as far as the loader can: " + read);
        check(helper, !from.remove(Upgrade.CAPACITOR_SINGULAR) && from.energy.amount() == 3_500_000_000_000L,
                "a capacitor the energy needs stays");
        check(helper, from.energy.amount() <= from.energy.capacity(), "it still fits");
        long before = from.energy.amount();
        connections(helper).dial(from, to.address, null);
        check(helper, connections(helper).dial(from, to.address, null) != Connections.Result.OK, "no second dial");
        connections(helper).close(from);
        check(helper, from.energy.amount() == before, "nothing is charged for dialing given up");
        helper.succeed();
    }

    private static void slow(GameTestHelper helper) {
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        long start = helper.getLevel().getServer().getTickCount();
        long least = 7L * AstraPorta.settings().ticksPerCharacter();
        connect(helper, from, to, () -> {
            long took = helper.getLevel().getServer().getTickCount() - start;
            check(helper, took >= least, "seven characters took " + took + " ticks");
            connections(helper).close(from);
            helper.succeed();
        });
    }

    private static void sides(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        connect(helper, from, to, () -> {
            throwItem(level, from.pos());
            ItemEntity back = throwItem(level, from.pos());
            back.setPos(from.pos().getX() + 0.5, from.pos().getY() + 2.5, from.pos().getZ() + 2.5);
            back.setOldPosAndRot();
            back.setDeltaMovement(new Vec3(0, 0, -0.4));
            ItemEntity exit = throwItem(level, to.pos());
            helper.startSequence()
                    .thenIdle(20)
                    .thenExecute(() -> {
                        check(helper, items(level, to.pos(), 8) == 3, "both sides arrive: " + items(level, to.pos(), 8));
                        check(helper, !exit.isRemoved() && exit.getZ() > to.pos().getZ() + 1,
                                "the exit surface lets it fly on: " + exit.position());
                        connections(helper).close(from);
                    })
                    .thenSucceed();
        });
    }

    private static void many(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        connect(helper, from, to, () -> {
            List<java.util.UUID> thrown = new ArrayList<>();
            for (int i = 0; i < 24; i++) {
                ItemEntity item = throwItem(level, from.pos());
                item.setPos(from.pos().getX() - 0.4 + 0.1 * (i % 9), from.pos().getY() + 1.2 + 0.25 * (i / 9),
                        from.pos().getZ() - 1.5);
                item.setOldPosAndRot();
                item.getItem().setCount(i + 1);
            }
            helper.startSequence()
                    .thenIdle(20)
                    .thenExecute(() -> {
                        List<ItemEntity> all = level.getEntitiesOfClass(ItemEntity.class,
                                new AABB(to.pos()).inflate(12), e -> e.getItem().is(Items.DIAMOND));
                        int diamonds = all.stream().mapToInt(e -> e.getItem().getCount()).sum();
                        // Items that meet may merge; the number of diamonds says whether any was lost or doubled.
                        check(helper, diamonds == 300, "300 diamonds went in, " + diamonds + " came out");
                        check(helper, level.getEntitiesOfClass(ItemEntity.class, new AABB(from.pos()).inflate(5),
                                e -> e.getItem().is(Items.DIAMOND)).isEmpty(), "none stayed behind");
                        connections(helper).close(from);
                    })
                    .thenSucceed();
        });
    }

    private static void size(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        connect(helper, from, to, () -> {
            var pig = (net.minecraft.world.entity.Mob) BuiltInRegistries.ENTITY_TYPE
                    .getValue(Identifier.withDefaultNamespace("pig"))
                    .create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            pig.setNoAi(true);
            pig.setNoGravity(true);
            pig.setPos(from.pos().getX() + 0.5, from.pos().getY() + 1.1, from.pos().getZ() - 1);
            level.addFreshEntity(pig);
            var box = pig.getBoundingBox();
            float health = pig.getHealth();
            helper.startSequence()
                    .thenIdle(2)
                    .thenExecute(() -> pig.setPos(from.pos().getX() + 0.5, from.pos().getY() + 1.1,
                            from.pos().getZ() + 0.6))
                    .thenIdle(5)
                    .thenExecute(() -> {
                        check(helper, Math.abs(pig.getX() - to.pos().getX() - 0.5) < 2, "arrived: " + pig.position());
                        check(helper, pig.getBoundingBox().getXsize() == box.getXsize()
                                && pig.getBoundingBox().getYsize() == box.getYsize()
                                && pig.getHealth() == health, "unchanged");
                        pig.discard();
                        connections(helper).close(from);
                    })
                    .thenSucceed();
        });
    }

    private static void repel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        to.insert(Upgrade.SHIELD_MODULE);
        to.shield.add(5_000_000);
        connect(helper, from, to, () -> {
            long before = to.shield.amount();
            var arrow = (net.minecraft.world.entity.projectile.Projectile) BuiltInRegistries.ENTITY_TYPE
                    .getValue(Identifier.withDefaultNamespace("arrow"))
                    .create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            arrow.setPos(from.pos().getX() - 0.5, from.pos().getY() + 2.5, from.pos().getZ() - 1.5);
            arrow.setDeltaMovement(new Vec3(0, 0, 1));
            arrow.setNoGravity(true);
            level.addFreshEntity(arrow);
            ItemEntity item = throwItem(level, from.pos());
            helper.startSequence()
                    .thenIdle(40)
                    .thenExecute(() -> {
                        check(helper, items(level, to.pos(), 8) == 0 && item.getZ() < from.pos().getZ() + 0.5,
                                "the item stayed");
                        check(helper, level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class,
                                new AABB(to.pos()).inflate(8)).isEmpty(), "the arrow stayed");
                        long paid = before - to.shield.amount();
                        check(helper, paid > AstraPorta.settings().shieldImpact(), "upkeep and impacts: " + paid);
                        arrow.discard();
                        item.discard();
                        connections(helper).close(from);
                    })
                    .thenSucceed();
        });
    }

    private static void badDefinition(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        BlockPos origin = helper.absolutePos(new BlockPos(0, 2, 300));
        List<ReservedGates.Definition> shipped = ReservedGates.definitions();
        // A gate of a data pack with a frame block where a node should be.
        List<String> rows = java.util.stream.Stream.of(RECTANGLE).map(r -> r.replaceFirst("^\\.", " ")
                .replaceFirst("N", "F")).toList();
        ReservedGates.define(List.of(new ReservedGates.Definition("astraporta:broken", "minecraft:overworld", origin,
                "xy", rows, List.of(), 0, "BROKEN1", "", "", 1, 0, "", "", "", "")));
        GateRegistry registry = GateRegistry.get(level.getServer());
        ReservedGates.register(level.getServer(), registry);
        ReservedGates.define(shipped);
        from.energy.add(40_000_000);
        check(helper, connections(helper).dial(from, "BROKEN1", null) == Connections.Result.OK, "dialing");
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, state(helper, from) == Link.State.IDLE, "given up"))
                .thenExecute(() -> {
                    check(helper, from.energy.amount() == 40_000_000, "at no cost");
                    registry.delete(registry.byAddress("BROKEN1"));
                })
                .thenSucceed();
    }

    private static void configured(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        // In another chunk than the first wherever the test lands, so that loading it costs chunks of its own.
        GateRecord to = gate(helper, 32);
        Runnable rate = loader.transfer(10);
        connect(helper, from, to, () -> {
            long cost = 40_000_000 - from.energy.amount();
            check(helper, to.energy.amount() > cost / 20 && to.energy.amount() < cost / 8,
                    "a tenth arrives: " + to.energy.amount() + " of " + cost);
            connections(helper).close(from);
            rate.run();
            // Too few chunks allowed to load the destination.
            Runnable limit = loader.chunks(50);
            Connections.Result result = connections(helper).dial(from, to.address, null);
            helper.startSequence()
                    .thenWaitUntil(() -> check(helper, state(helper, from) == Link.State.IDLE,
                            "over the limit: " + result + " " + state(helper, from)))
                    .thenExecute(() -> {
                        check(helper, connections(helper).loadedChunks() == 0, "nothing stays loaded");
                        limit.run();
                    })
                    .thenSucceed();
        });
    }

    private static void crowd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRegistry registry = GateRegistry.get(level.getServer());
        List<GateRecord> made = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            made.add(registry.create());
        }
        long start = System.nanoTime();
        for (GateRecord gate : made) {
            check(helper, registry.byAddress(gate.address) == gate, "found by address");
        }
        for (int i = 0; i < 100; i++) {
            connections(helper).tick();
        }
        long micros = (System.nanoTime() - start) / 1000;
        AstraPorta.LOGGER.info("Crowd: 1000 lookups and 100 ticks in {} us", micros);
        check(helper, micros < 500_000, "quick enough: " + micros + " us");
        int saved = GateRegistryReload.savedBytes(registry);
        AstraPorta.LOGGER.info("Crowd: {} bytes saved for {} gates", saved, registry.all().size());
        check(helper, saved < 2_000 * registry.all().size(), "saved size per gate: " + saved);
        made.forEach(registry::delete);
        helper.succeed();
    }

    private static void shapes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        String[] round = {"..NFN..", ".F...F.", "N.....N", "F.....F", "N.....N", ".F...F.", "..NCN.."};
        BlockPos corner = helper.absolutePos(new BlockPos(0, 2, 2));
        for (int row = 0; row < round.length; row++) {
            for (int column = 0; column < round[row].length(); column++) {
                Block block = switch (round[row].charAt(column)) {
                    case 'C' -> Content.core.get();
                    case 'N' -> Content.node.get();
                    case 'F' -> Content.frame.get();
                    default -> Blocks.AIR;
                };
                level.setBlock(corner.offset(column, round.length - 1 - row, 0), block.defaultBlockState(), 3);
            }
        }
        GateRecord from = gate(level, corner.offset(3, 0, 0));
        GateRecord to = gate(helper, 14);
        connect(helper, from, to, () -> {
            throwItem(level, from.pos());
            helper.startSequence()
                    .thenWaitUntil(() -> check(helper, items(level, to.pos(), 10) == 1
                            && items(level, from.pos(), 4) == 0, "from the round gate out of the square one"))
                    .thenExecute(() -> connections(helper).close(from))
                    .thenSucceed();
        });
    }

    private static void leaving(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        GateRecord to = gate(helper, 14);
        connect(helper, from, to, () -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            BlockPos core = from.pos();
            player.teleportTo(core.getX() + 0.5, core.getY() + 1, core.getZ() - 1);
            helper.startSequence()
                    .thenIdle(3)
                    // Leaves with the crossing not yet seen by the server: stays on this side.
                    .thenExecute(() -> {
                        player.teleportTo(core.getX() + 0.5, core.getY() + 1, core.getZ() + 1.5);
                        level.getServer().getPlayerList().remove(player);
                    })
                    .thenIdle(5)
                    .thenExecute(() -> {
                        check(helper, !level.players().contains(player), "gone, not carried over");
                        check(helper, state(helper, from) == Link.State.OUTGOING, "the connection does not mind");
                        check(helper, connections(helper).close(to) == Connections.Result.NOT_YET,
                                "a player who left did not come through");
                        throwItem(level, core);
                    })
                    .thenWaitUntil(() -> check(helper, items(level, to.pos(), 8) == 1, "others still pass"))
                    .thenExecute(() -> connections(helper).close(from))
                    .thenSucceed();
        });
    }

    private static void view(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        GateRecord from = gate(helper, 0);
        BlockPos corner = new BlockPos(from.pos().getX(), 80, from.pos().getZ());
        nether.getChunk(corner);
        nether.getChunk(corner.offset(5, 0, 0));
        GateRecord to = gate(nether, build(nether, corner));
        boolean drawn = loader.loaded("ipreforged") || loader.loaded("immersive_portals");
        check(helper, !from.seesInto(to), "without a module nothing is seen");
        from.insert(Upgrade.VISION);
        check(helper, from.seesInto(to), "a destination without a module is seen");
        to.viewable = false;
        check(helper, from.seesInto(to), "and cannot refuse");
        to.insert(Upgrade.VISION);
        check(helper, !from.seesInto(to), "one with a module can");
        to.viewable = true;
        from.lookThrough = false;
        check(helper, !from.seesInto(to), "the looking gate can turn it off");
        from.lookThrough = true;
        boolean offered = level.getServer().getRecipeManager().getRecipes().stream()
                .anyMatch(recipe -> recipe.id().identifier().getPath().equals("vision_module"));
        check(helper, offered == drawn, "the module can be made only with a mod that draws the view: " + offered);
        connect(helper, from, to, () -> {
            check(helper, portals(level, from.pos()) == (drawn ? 2 : 0), "views: " + portals(level, from.pos()));
            var core = (CoreEntity) level.getBlockEntity(from.pos());
            check(helper, core.surface().clear() == drawn, "the water gives way only to a view");
            throwItem(level, from.pos());
            helper.startSequence()
                    .thenWaitUntil(() -> check(helper, items(nether, to.pos(), 4) == 1
                            && items(level, from.pos(), 4) == 0, "it passes once, by the gate's own rules"))
                    .thenIdle(20)
                    .thenExecute(() -> {
                        check(helper, items(nether, to.pos(), 16) == 1 && items(level, from.pos(), 4) == 0, "and stays once");
                        connections(helper).close(from);
                        check(helper, portals(level, from.pos()) == 0, "nothing is left of the view");
                    })
                    .thenSucceed();
        });
    }

    private static int portals(ServerLevel level, BlockPos core) {
        return level.getEntities((Entity) null, new AABB(core).inflate(6), e -> BuiltInRegistries.ENTITY_TYPE
                .getKey(e.getType()).getNamespace().matches(ClientSmoke.VIEWS)).size();
    }

    private static void ae2(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord gate = gate(helper, 0);
        BlockPos core = gate.pos();
        int range = gate.wirelessRange(AstraPorta.settings().tabletRange());
        // The access point is just within the tablet range of the gate, the player ten blocks beyond it.
        BlockPos point = core.offset(range - 2, 0, 0);
        BlockPos far = point.offset(10, 0, 0);
        level.setChunkForced(point.getX() >> 4, point.getZ() >> 4, true);
        Block power = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("ae2", "creative_energy_cell"));
        Block access = BuiltInRegistries.BLOCK.getValue(
                Identifier.fromNamespaceAndPath("ae2", "wireless_access_point"));
        level.setBlock(point, access.defaultBlockState(), 3);
        // It takes power through its back only, whichever way it faces.
        for (Direction side : Direction.values()) {
            level.setBlock(point.relative(side), power.defaultBlockState(), 3);
        }
        ServerPlayer player = standAt(helper, far);
        ItemStack tablet = new ItemStack(BuiltInRegistries.ITEM.getValue(
                Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "portal_tablet")));
        player.setItemInHand(InteractionHand.MAIN_HAND, tablet);
        loader.linkAe2(tablet, GlobalPos.of(level.dimension(), point));
        gate.access.owner(player.getUUID());
        boolean open = gate.access.open();
        helper.startSequence()
                .thenIdle(100)
                .thenExecute(() -> {
                    request(player, GateControl.Source.TABLET, core, gate, "open", "");
                    check(helper, gate.access.open() != open, "controlled through the access point: "
                            + loader.describeAe2(level, point) + " range " + range);
                    for (Direction side : Direction.values()) {
                        level.setBlock(point.relative(side), Blocks.AIR.defaultBlockState(), 3);
                    }
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    request(player, GateControl.Source.TABLET, core, gate, "open", "");
                    check(helper, gate.access.open() != open, "not without power");
                    level.setChunkForced(point.getX() >> 4, point.getZ() >> 4, false);
                    level.getServer().getPlayerList().remove(player);
                })
                .thenSucceed();
    }

    private static void reserved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        // Far enough that nothing has loaded it.
        BlockPos origin = from.pos().offset(20_000, 40, 20_000);
        List<ReservedGates.Definition> shipped = ReservedGates.definitions();
        ReservedGates.define(List.of(new ReservedGates.Definition("astraporta:test", "minecraft:overworld", origin,
                "xy", List.of(RECTANGLE).stream().map(r -> r.replaceFirst("^\\.", " ")).toList(), List.of(), 7,
                "OUTPOST", "", "", 1, 2, "", "", "", "")));
        GateRegistry registry = GateRegistry.get(level.getServer());
        ReservedGates.register(level.getServer(), registry);
        GateRecord to = registry.byAddress("OUTPOST");
        check(helper, to != null && to.state() == GateRecord.State.RESERVED, "registered before it exists");
        check(helper, !level.isLoaded(to.pos()), "nothing loaded yet");
        connect(helper, from, to, () -> {
            check(helper, to.state() == GateRecord.State.PLACED, "built");
            check(helper, level.getBlockState(to.pos()).is(Content.core.get()), "with its Core");
            check(helper, gate(level, to.pos()) == to, "taking over the reserved identity");
            check(helper, to.count(Upgrade.ZERO_POINT) == 1, "with a Zero Point Module: " + to.upgrades);
            check(helper, level.getBlockState(to.pos().offset(0, 1, 2)).isAir()
                    && level.getBlockState(to.pos().offset(0, 0, 2)).is(Blocks.STONE_BRICKS)
                    && level.getBlockState(to.pos().offset(0, 1, 3)).is(Blocks.STONE_BRICKS), "in a chamber");
            connections(helper).close(from);
            // Taking it apart must not bring it back.
            level.setBlock(to.pos(), Blocks.AIR.defaultBlockState(), 3);
            ReservedGates.tick(level.getServer(), registry);
            check(helper, level.getBlockState(to.pos()).isAir() && to.state() == GateRecord.State.CARRIED,
                    "not generated again");
            ReservedGates.define(shipped);
            helper.succeed();
        });
    }
}
