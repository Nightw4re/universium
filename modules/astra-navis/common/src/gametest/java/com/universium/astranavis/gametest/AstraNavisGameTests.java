package com.universium.astranavis.gametest;

import java.util.stream.Stream;
import net.minecraft.world.entity.Mob;
import java.util.HashMap;
import java.util.Deque;
import java.util.ArrayDeque;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.universium.astrafabrica.shield.ShieldBlockEntity;
import net.minecraft.world.item.component.ItemContainerContents;
import com.universium.astranavis.item.ShipShieldCard;
import com.universium.astranavis.ship.SpeedLimits;
import com.universium.astranavis.menu.UpgradeMenu;
import com.universium.astranavis.item.UpgradeCard;
import com.universium.astranavis.ship.Upgrades;
import com.universium.astranavis.ship.ModuleData;
import com.universium.astranavis.core.ModuleKind;
import com.universium.astranavis.block.UpgradeBlock;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.decoration.ArmorStand;
import com.universium.astrafabrica.motion.ControllerBlock;
import com.universium.astrafabrica.api.Camouflages;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.CommonListenerCookie;
import java.util.UUID;
import com.universium.astranavis.ShipApi;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.core.component.DataComponents;
import com.universium.astrafabrica.block.AmmoStoreBlockEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import com.universium.astranavis.Content;
import net.minecraft.world.item.enchantment.Enchantments;
import com.universium.astrafabrica.api.PlayerProperties;
import com.universium.astranavis.block.PowerBankBlock;
import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.block.AirBlock;
import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import com.universium.astrafabrica.shield.ShieldBlock;
import com.universium.astranavis.block.ModuleBlock;
import com.universium.astranavis.core.ShipWorld;
import com.universium.astranavis.drill.AssemblyDrill;
import com.universium.astranavis.drill.Marks;
import net.minecraft.nbt.NbtOps;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.ShipKeys;
import com.universium.astranavis.ship.ShipGuns;
import com.universium.astranavis.ship.ShipStatus;
import com.universium.astrafabrica.api.Outlines;
import com.universium.astranavis.ship.Shipyard;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.AttachFace;
import com.universium.astrafabrica.screen.ShieldMenu;
import com.universium.astrafabrica.screen.DeviceMenu;
import com.universium.astrafabrica.turret.Shots;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import com.universium.astrafabrica.turret.Bullet;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.Container;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.tags.TagKey;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

/** Ships in a running server. */
public final class AstraNavisGameTests {
    private static final ResourceKey<Level> STAND_IN = ResourceKey.create(Registries.DIMENSION,
            Identifier.fromNamespaceAndPath("astramundis", "space"));

    private static final Map<String, Consumer<GameTestHelper>> BODIES = new LinkedHashMap<>();

    static {
        BODIES.put("a_ship_keeps_what_is_in_it", AstraNavisGameTests::keeps);
        BODIES.put("a_pilot_flies_and_sets_down", AstraNavisGameTests::flies);
        BODIES.put("what_cannot_be_a_ship_is_left_alone", AstraNavisGameTests::refused);
        BODIES.put("a_ship_keeps_its_air", AstraNavisGameTests::shipAir);
        BODIES.put("a_ship_fills_only_a_closed_room_with_air", AstraNavisGameTests::shipRoom);
        BODIES.put("a_tall_ship_is_refused_whole", AstraNavisGameTests::tall);
        BODIES.put("a_big_ship_flies", AstraNavisGameTests::big);
        BODIES.put("a_ship_travels_to_space_and_back", AstraNavisGameTests::travels);
        BODIES.put("shields_take_shots_until_they_are_spent", AstraNavisGameTests::combat);
        BODIES.put("a_ship_lands_and_rests", AstraNavisGameTests::lands);
        BODIES.put("the_first_ship_of_the_guide_flies", AstraNavisGameTests::guideShip);
        BODIES.put("a_tipped_ship_without_power_can_be_set_down", AstraNavisGameTests::tipped);
        BODIES.put("a_long_leaning_ship_can_be_set_down", AstraNavisGameTests::leaning);
        BODIES.put("a_long_fall_breaks_what_struck_first", AstraNavisGameTests::crashes);
        BODIES.put("others_stay_aboard_and_the_hull_stops_shots", AstraNavisGameTests::hull);
        BODIES.put("a_bullet_cannon_shoots_what_its_store_holds", AstraNavisGameTests::bullets);
        BODIES.put("a_cannon_of_a_turret_is_not_the_pilots", AstraNavisGameTests::turret);
        BODIES.put("a_turret_aboard_is_steered_and_keeps_its_look", AstraNavisGameTests::manned);
        BODIES.put("a_shield_against_mobs_stops_a_ship", AstraNavisGameTests::walled);
        BODIES.put("electronics_blow_up_when_shot", AstraNavisGameTests::volatiles);
        BODIES.put("charged_shields_keep_electronics_whole", AstraNavisGameTests::shieldedElectronics);
        BODIES.put("a_burning_shot_at_the_helm_leaves_the_wreck", AstraNavisGameTests::burntHelm);
        BODIES.put("a_chest_aboard_opens_until_it_is_knocked_off", AstraNavisGameTests::opened);
        BODIES.put("doors_levers_and_machines_aboard_work", AstraNavisGameTests::usedAboard);
        BODIES.put("cards_change_what_a_module_does", AstraNavisGameTests::upgraded);
        BODIES.put("a_shield_aboard_keeps_creatures_out", AstraNavisGameTests::keepsOut);
        BODIES.put("a_dynamo_aboard_powers_the_ship", AstraNavisGameTests::dynamo);
        BODIES.put("networks_and_gates_stay_on_the_ground", AstraNavisGameTests::networks);
        BODIES.put("everything_of_a_ship_can_be_made_in_survival", AstraNavisGameTests::makeable);
        BODIES.put("a_power_bank_keeps_what_the_ship_had", AstraNavisGameTests::banked);
        BODIES.put("a_budding_block_grows_its_crystal", AstraNavisGameTests::grows);
        BODIES.put("a_server_and_a_city_say_who_flies_what", AstraNavisGameTests::allowed);
        BODIES.put("only_an_engine_takes_the_strongest_cards", AstraNavisGameTests::strongCards);
        BODIES.put("cards_of_a_shield_count_aboard", AstraNavisGameTests::shieldCardsAboard);
        BODIES.put("a_shield_shot_off_keeps_its_card", AstraNavisGameTests::shieldShotOff);
        BODIES.put("a_strong_engine_is_fast_in_space", AstraNavisGameTests::fast);
        BODIES.put("speed_limits_go_by_dimension_group_and_tier", AstraNavisGameTests::limited);
        BODIES.put("the_autopilot_holds_and_lands", AstraNavisGameTests::autopilot);
        BODIES.put("a_pilot_stops_the_ship", AstraNavisGameTests::stops);
        BODIES.put("braking_stops_a_turning_ship_in_space", AstraNavisGameTests::stopsInSpace);
        BODIES.put("an_energy_interface_feeds_a_flying_ship", AstraNavisGameTests::fed);
        BODIES.put("a_ship_waits_for_its_moving_parts", AstraNavisGameTests::waits);
        BODIES.put("only_joined_blocks_are_assembled", AstraNavisGameTests::onlyJoined);
        BODIES.put("whoever_left_a_flying_ship_comes_back_to_it", AstraNavisGameTests::comesBack);
        BODIES.put("the_autopilot_passes_a_rise", AstraNavisGameTests::passesARise);
        BODIES.put("a_called_ship_comes", AstraNavisGameTests::comesWhenCalled);
        BODIES.put("a_plane_takes_off_by_its_speed", AstraNavisGameTests::takesOff);
        BODIES.put("a_crippled_ship_comes_down_and_can_be_repaired", AstraNavisGameTests::crippled);
        BODIES.put("a_destroyed_ship_leaves_its_blocks", AstraNavisGameTests::wrecked);
        BODIES.put("what_is_knocked_off_in_space_stays_there", AstraNavisGameTests::adrift);
    }

    /** Offers energy to the block at a place as a cable of the loader does, and takes it back unless it is to stay. */
    public interface Cable {
        long push(ServerLevel level, BlockPos at, long amount, boolean keep);
    }

    /** Set by the test entry point of the loader. */
    public static Cable cable;

    private AstraNavisGameTests() {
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
        return BuiltInRegistries.BLOCK.getValue(name.endsWith("cannon")
                ? com.universium.astrafabrica.Content.id(name) : Join.id(name));
    }

    /** Strength V and VI were blocks of their own: an engine takes them, the other modules do not. */
    private static void strongCards(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos engine = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos gyroscope = helper.absolutePos(new BlockPos(3, 2, 1));
        level.setBlockAndUpdate(engine, module("engine", Direction.UP));
        level.setBlockAndUpdate(gyroscope, module("gyroscope", Direction.UP));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        for (BlockPos at : new BlockPos[] {engine, gyroscope}) {
            player.setItemInHand(InteractionHand.MAIN_HAND, UpgradeCard.stack(UpgradeCard.Kind.STRENGTH, 6));
            level.getBlockState(at).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        }
        check(helper, level.getBlockState(engine).getValue(UpgradeBlock.STRENGTH) == 6, "the engine takes VI");
        check(helper, level.getBlockState(gyroscope).getValue(UpgradeBlock.STRENGTH) == 0
                && !player.getMainHandItem().isEmpty(), "the gyroscope does not, and the card stays in the hand");
        ItemStack five = UpgradeCard.stack(UpgradeCard.Kind.STRENGTH, 5);
        UpgradeMenu.open(player, level, gyroscope, level.getBlockState(gyroscope).getBlock());
        check(helper, !((UpgradeMenu) player.containerMenu).getSlot(0).mayPlace(five), "nor through its window");
        UpgradeMenu.open(player, level, engine, level.getBlockState(engine).getBlock());
        check(helper, ((UpgradeMenu) player.containerMenu).getSlot(0).mayPlace(five), "the window of an engine does");
        Map<Identifier, ModuleKind> modules = ModuleData.cached(level.getServer());
        BlockState plain = module("engine", Direction.UP);
        check(helper, Upgrades.kind(modules, plain.setValue(UpgradeBlock.STRENGTH, 5)) instanceof ModuleKind.Engine v
                && v.thrust() == 250_000 && v.hover() == 250_000, "V is what the gravity engine was");
        check(helper, Upgrades.kind(modules, plain.setValue(UpgradeBlock.STRENGTH, 6)) instanceof ModuleKind.Engine vi
                && vi.thrust() == 400_000 && vi.hover() == 1_500_000, "VI lifts what the city engine did");
        player.closeContainer();
        player.discard();
        helper.succeed();
    }

    /** A shield aboard is as strong as its cards make it, also when they are moved in flight. */
    private static void shieldCardsAboard(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 140, 0)), Direction.SOUTH);
        BlockPos shield = new BlockPos(-1, 0, 0);
        level.setBlockAndUpdate(helm.offset(shield), BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("energy_shield")).defaultBlockState());
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        float[] room = new float[1];
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        // As a player does it: the window of the shield, and the first place in it, which is for capacity.
        Consumer<ItemStack> put = stack -> {
            player.containerMenu.getSlot(0).setByPlayer(stack);
            player.containerMenu.broadcastChanges();
        };
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    room[0] = yard.status(made.ship()).shieldCapacity();
                    check(helper, room[0] == 100, "a shield without cards: " + room[0]);
                    ShipEntity ship = yard.entity(made.ship());
                    player.snapTo(ship.getX(), ship.getY() + 1, ship.getZ());
                    check(helper, yard.open(player, ship.getId(), shield)
                            && player.containerMenu instanceof ShieldMenu, "the window of the shield opens");
                    put.accept(card("netherite_capacity_card", "astrafabrica"));
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    room[0] = yard.status(made.ship()).shieldCapacity();
                    check(helper, room[0] > 100, "a card of Fabrica counts: " + room[0]);
                    put.accept(card("ship_shield_card", "astranavis"));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    ShipStatus now = yard.status(made.ship());
                    check(helper, now.shieldCapacity() == 100_000 && now.shield() > 100, "the card of a large ship: "
                            + now.shield() + "/" + now.shieldCapacity());
                    put.accept(ItemStack.EMPTY);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    ShipStatus now = yard.status(made.ship());
                    check(helper, now.shieldCapacity() == 100 && now.shield() <= 100, "and no more than that without: "
                            + now.shield() + "/" + now.shieldCapacity());
                    put.accept(card("ship_shield_card", "astranavis"));
                    player.closeContainer();
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    check(helper, yard.disassemble(made.ship()).done(), "set down");
                    check(helper, level.getBlockEntity(helm.offset(shield)) instanceof ShieldBlockEntity down
                            && down.cards().getItem(0).getItem() instanceof ShipShieldCard,
                            "a shield set down keeps its card");
                    player.discard();
                })
                .thenSucceed();
    }

    /** A shield shot off a ship lies there with its card in it. */
    private static void shieldShotOff(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 150, 0)), Direction.SOUTH);
        BlockPos shield = new BlockPos(-1, 0, 0);
        level.setBlockAndUpdate(helm.offset(shield), BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("energy_shield")).defaultBlockState());
        ((ShieldBlockEntity) level.getBlockEntity(helm.offset(shield))).cards()
                .setItem(0, card("ship_shield_card", "astranavis"));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    check(helper, yard.status(made.ship()).shieldCapacity() == 100_000, "it came aboard with the card");
                    BlockPos at = yard.entity(made.ship()).blockPosition();
                    yard.hit(made.ship(), shield);
                    check(helper, level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(12)).stream()
                            .anyMatch(item -> item.getItem().getOrDefault(DataComponents.CONTAINER,
                                    ItemContainerContents.EMPTY).nonEmptyItemCopyStream()
                                    .anyMatch(one -> one.getItem() instanceof ShipShieldCard)),
                            "a shield shot off keeps its card");
                })
                .thenSucceed();
    }

    private static ItemStack card(String name, String mod) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(mod, name)));
    }

    private static BlockState module(String name, Direction facing) {
        return block(name).defaultBlockState().setValue(ModuleBlock.FACING, facing);
    }

    /** A deck of 3 by 5 planks high in the air with the helm on it, its front to the {@code front}. */
    private static BlockPos build(ServerLevel level, BlockPos corner, Direction front) {
        Rotation turn = switch (front) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        BlockPos helm = corner.above();
        for (int x = -1; x <= 1; x++) {
            for (int z = -2; z <= 2; z++) {
                level.setBlockAndUpdate(corner.offset(new BlockPos(x, 0, z).rotate(turn)),
                        Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
        level.setBlockAndUpdate(helm, module("helm", front));
        level.setBlockAndUpdate(helm.offset(new BlockPos(1, 0, 0).rotate(turn)), module("creative_energy_source", Direction.UP));
        // Under the helm, in the middle: it holds the ship up.
        level.setBlockAndUpdate(corner, module("engine", Direction.UP));
        level.setBlockAndUpdate(helm.offset(new BlockPos(0, 0, 2).rotate(turn)), module("engine", front));
        return helm;
    }

    private static int drops(ServerLevel level, BlockPos around) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(12)).size();
    }

    private static void keeps(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 20, 0)), Direction.EAST);
        BlockPos chest = helm.offset(-1, 0, 0);
        BlockPos door = helm.offset(-2, 0, -1);
        BlockPos sign = helm.offset(-2, 0, 1);
        BlockPos torch = helm.offset(-3, 0, 1);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) level.getBlockEntity(chest)).setItem(4, new ItemStack(Items.DIAMOND, 7));
        level.setBlockAndUpdate(door.below(), Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlock(door, Blocks.OAK_DOOR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(door.above(), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
        level.setBlockAndUpdate(sign, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity words = (SignBlockEntity) level.getBlockEntity(sign);
        words.updateText(text -> text.asMutable().setLine(0, Component.literal("Navis")).asImmutable(), SignTextSlot.FRONT);
        level.setBlockAndUpdate(sign.offset(-1, 0, 0), Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlock(torch.offset(0, 0, 1), Blocks.WALL_TORCH.defaultBlockState()
                .setValue(WallTorchBlock.FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
        level.setBlockAndUpdate(torch, Blocks.OAK_PLANKS.defaultBlockState());
        Map<BlockPos, BlockState> before = new LinkedHashMap<>();
        BlockPos.betweenClosed(helm.offset(-5, -2, -5), helm.offset(5, 2, 5))
                .forEach(pos -> before.put(pos.immutable(), level.getBlockState(pos)));

        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        check(helper, before.keySet().stream().allMatch(pos -> level.getBlockState(pos).isAir()),
                "nothing is left behind");
        check(helper, drops(level, helm) == 0, "nothing dropped");
        Shipyard.Result down = yard.disassemble(made.ship());
        check(helper, down.done(), "set down: " + down.message().getString());
        before.forEach((pos, state) -> check(helper, level.getBlockState(pos) == state,
                "at " + pos + " is " + level.getBlockState(pos) + ", was " + state));
        check(helper, ((ChestBlockEntity) level.getBlockEntity(chest)).getItem(4).getCount() == 7, "the diamonds");
        check(helper, ((SignBlockEntity) level.getBlockEntity(sign)).getText(SignTextSlot.FRONT).getMessages(false).get(0).getString()
                .equals("Navis"), "the sign");
        check(helper, drops(level, helm) == 0, "nothing dropped");
        helper.succeed();
    }

    @SuppressWarnings("removal") // there is no other way to a real server player
    private static void flies(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 30, 0)), Direction.SOUTH);
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity ship = yard.entity(made.ship());
        ServerPlayer pilot = helper.makeMockServerPlayerInLevel();
        pilot.setGameMode(GameType.CREATIVE);
        pilot.teleportTo(helm.getX() + 0.5, helm.getY(), helm.getZ() - 0.5);
        check(helper, pilot.startRiding(ship), "the pilot sits");
        double[] start = {ship.getX(), ship.getY(), ship.getZ()};
        // A connected player's chunks follow them; the mock one has no connection that would see to it.
        helper.onEachTick(() -> {
            if (!pilot.isRemoved()) {
                level.getChunkSource().move(pilot);
            }
        });
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    check(helper, Math.abs(ship.getY() - start[1]) < 0.5, "it holds its height: " + ship.position());
                    pilot.setLastClientInput(new Input(true, false, false, false, false, false, false));
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    check(helper, ship.getZ() - start[2] > 5, "it flew ahead: " + ship.position());
                    check(helper, Math.abs(ship.getX() - start[0]) < 1, "straight: " + ship.position());
                    check(helper, pilot.getVehicle() == ship && pilot.distanceTo(ship) < 2, "the pilot came along: vehicle " + pilot.getVehicle() + ", ship " + ship + " removed " + ship.isRemoved()
                            + ", pilot at " + pilot.position() + ", start " + java.util.Arrays.toString(start) + ", helm " + helm);
                    pilot.setLastClientInput(Input.EMPTY);
                })
                .thenIdle(160)
                .thenExecute(() -> {
                    pilot.stopRiding();
                    ShipWorld.State state = yard.state(made.ship());
                    Shipyard.Result down = yard.disassemble(made.ship());
                    check(helper, down.done(), "set down: " + down.message().getString() + " at " + state.pose());
                    BlockPos now = BlockPos.containing(ship.getX(), ship.getY() + 0.5, ship.getZ());
                    check(helper, level.getBlockState(now).is(block("helm")), "the helm is at " + now);
                    check(helper, level.getBlockState(now.below()).is(block("engine")), "on its deck");
                    check(helper, yard.ships().stream().noneMatch(id -> id == made.ship()), "the ship is gone");
                    pilot.discard();
                })
                .thenSucceed();
    }

    private static void refused(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 40, 0)), Direction.SOUTH);
        Shipyard yard = Shipyard.of(level.getServer());
        level.setBlockAndUpdate(helm.offset(0, 0, -1), module("helm", Direction.SOUTH));
        check(helper, !assemble(yard, level, helm).done(), "two helms");
        check(helper, level.getBlockState(helm).is(block("helm")), "the blocks stay");
        level.setBlockAndUpdate(helm.offset(0, 0, -1), Blocks.AIR.defaultBlockState());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        level.setBlockAndUpdate(helm, Blocks.OBSIDIAN.defaultBlockState());
        check(helper, !yard.disassemble(made.ship()).done(), "no room where the helm was");
        level.setBlockAndUpdate(helm, Blocks.AIR.defaultBlockState());
        helper.succeed();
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

    private static Pig pig(ServerLevel level, double x, double y, double z) {
        Pig pig = new Pig(EntityTypes.PIG, level);
        pig.setPos(x, y, z);
        pig.setNoAi(true);
        pig.setNoGravity(true);
        level.addFreshEntity(pig);
        return pig;
    }

    private static void shipAir(GameTestHelper helper) {
        ServerLevel level = vacuum(helper.getLevel(), 20);
        BlockPos helm = build(level, new BlockPos(328, 80, 8), Direction.SOUTH);
        level.setBlockAndUpdate(helm.offset(1, 0, -1), module("containment_shield", Direction.UP));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        Vec3 at = Vec3.atCenterOf(helm.above());
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, yard.air(level, at, true), "the shield of the flying ship holds air");
                    check(helper, !yard.air(level, at.add(40, 0, 0), true), "not far away");
                    check(helper, !yard.air(level, at, false), "it is no sealed room");
                    Shipyard.Result down = yard.disassemble(made.ship());
                    check(helper, down.done(), "set down: " + down.message().getString());
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    Pig beside = pig(level, helm.getX() + 0.5, helm.getY() + 1, helm.getZ() + 0.5);
                    Breathing.of(level.getServer()).breathe(beside);
                    check(helper, !yard.air(level, at, true), "the ship is gone");
                    beside.discard();
                })
                .thenSucceed();
    }

    /** A ship with a room of one block on its deck, beside the helm, with a generator for one of its walls. */
    private static BlockPos roomShip(ServerLevel level, BlockPos corner, boolean roof) {
        BlockPos helm = build(level, corner, Direction.SOUTH);
        BlockPos cell = helm.offset(0, 0, -1);
        level.setBlockAndUpdate(cell.west(), Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(cell.east(), Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(cell.north(), module("oxygen_generator", Direction.UP));
        if (roof) {
            level.setBlockAndUpdate(cell.above(), Blocks.OAK_PLANKS.defaultBlockState());
        }
        return cell;
    }

    private static void shipRoom(GameTestHelper helper) {
        ServerLevel level = vacuum(helper.getLevel(), 90);
        BlockPos closed = roomShip(level, new BlockPos(1432, 80, 8), true);
        BlockPos holed = roomShip(level, new BlockPos(1448, 80, 8), false);
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result first = assemble(yard, level, closed.offset(0, 0, 1));
        Shipyard.Result second = assemble(yard, level, holed.offset(0, 0, 1));
        check(helper, first.done() && second.done(),
                "assembled: " + first.message().getString() + " " + second.message().getString());
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, yard.air(level, Vec3.atCenterOf(closed), false), "a closed room holds air");
                    check(helper, !yard.air(level, Vec3.atCenterOf(holed), false), "a room without a roof does not");
                    check(helper, yard.disassemble(first.ship()).done(), "the first is set down");
                    check(helper, yard.disassemble(second.ship()).done(), "and the second");
                })
                .thenSucceed();
    }

    private static void tall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, -45, 0)), Direction.SOUTH);
        for (int y = 1; y <= 262; y++) {
            level.setBlock(helm.above(y), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        Shipyard.Result made = assemble(Shipyard.of(level.getServer()), level, helm);
        check(helper, !made.done(), "too tall for a plot");
        check(helper, level.getBlockState(helm.above(262)).is(Blocks.OAK_PLANKS), "the top is still there");
        check(helper, level.getBlockState(helm).is(block("helm")), "and the helm");
        for (int y = 1; y <= 262; y++) {
            level.setBlock(helm.above(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    /** How many of an item lie about a place. */
    private static int lying(ServerLevel level, BlockPos around, Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(6)).stream()
                .map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static void fill(ServerLevel level, BlockPos pos, Block block, ItemStack what) {
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        ((Container) level.getBlockEntity(pos)).setItem(0, what);
    }

    /** What shots knock off a ship lies there, and a ship shot through the helm stays as a wreck: nothing is lost. */
    private static void wrecked(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 60, 0)), Direction.SOUTH);
        BlockPos chest = new BlockPos(0, 0, -1);
        BlockPos barrel = new BlockPos(1, 0, 1);
        BlockPos plank = new BlockPos(-1, -1, 2);
        BlockPos engine = new BlockPos(0, 0, 2);
        fill(level, helm.offset(chest), Blocks.CHEST, new ItemStack(Items.DIAMOND, 5));
        fill(level, helm.offset(barrel), Blocks.BARREL, new ItemStack(Items.EMERALD, 3));
        level.setBlockAndUpdate(helm.offset(1, 0, -1), module("containment_shield", Direction.UP));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ServerPlayer pilot = helper.makeMockServerPlayerInLevel();
        pilot.setGameMode(GameType.CREATIVE);
        pilot.teleportTo(helm.getX() + 0.5, helm.getY(), helm.getZ() - 0.5);
        check(helper, pilot.startRiding(yard.entity(made.ship())), "the pilot sits");

        yard.hit(made.ship(), chest);
        check(helper, lying(level, helm, Items.DIAMOND) == 5, "what was in the chest lies there: "
                + lying(level, helm, Items.DIAMOND));
        check(helper, lying(level, helm, Items.CHEST) == 1, "and the chest itself");
        yard.hit(made.ship(), chest);
        check(helper, lying(level, helm, Items.DIAMOND) == 5, "only once");
        yard.hit(made.ship(), engine);
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    check(helper, yard.air(level, Vec3.atCenterOf(helm.above()), true),
                            "the shield still has air after other modules are gone");
                    level.setBlockAndUpdate(helm.offset(plank), Blocks.STONE.defaultBlockState());
                    yard.hit(made.ship(), BlockPos.ZERO);
                    check(helper, !yard.ships().contains(made.ship()), "the ship is no more");
                    check(helper, level.getBlockEntity(helm.offset(barrel)) instanceof Container kept
                            && kept.getItem(0).is(Items.EMERALD) && kept.getItem(0).getCount() == 3,
                            "the barrel stands full: " + level.getBlockState(helm.offset(barrel)));
                    check(helper, level.getBlockState(helm.offset(0, -1, 1)).is(Blocks.OAK_PLANKS), "so does the deck");
                    check(helper, level.getBlockState(helm.offset(plank)).is(Blocks.STONE)
                            && lying(level, helm, Items.OAK_PLANKS) == 1, "what had no room dropped");
                    check(helper, lying(level, helm, BuiltInRegistries.ITEM.getValue(Content.id("helm"))) == 1,
                            "the helm dropped");
                    check(helper, pilot.getVehicle() == null && pilot.position().distanceTo(Vec3.atCenterOf(helm)) < 3,
                            "the pilot is on the wreck: " + pilot.position());
                    level.getServer().getPlayerList().remove(pilot);
                })
                .thenSucceed();
    }

    /** In space there is nothing to fall onto, so what is knocked off stays where it is. */
    private static void adrift(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(STAND_IN);
        BlockPos corner = new BlockPos(1200, 120, 1200);
        for (int x = (corner.getX() - 16) >> 4; x <= (corner.getX() + 16) >> 4; x++) {
            for (int z = (corner.getZ() - 16) >> 4; z <= (corner.getZ() + 16) >> 4; z++) {
                space.setChunkForced(x, z, true);
                space.getChunk(x, z);
            }
        }
        BlockPos helm = build(space, corner, Direction.SOUTH);
        BlockPos chest = new BlockPos(0, 0, -1);
        fill(space, helm.offset(chest), Blocks.CHEST, new ItemStack(Items.DIAMOND, 5));
        Shipyard yard = Shipyard.of(space.getServer());
        Shipyard.Result made = assemble(yard, space, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        yard.hit(made.ship(), chest);
        helper.startSequence()
                .thenIdle(100)
                .thenExecute(() -> check(helper, lying(space, helm, Items.DIAMOND) == 5,
                        "still there: " + lying(space, helm, Items.DIAMOND)))
                .thenSucceed();
    }

    /** A ship that lost the engine under one side comes down, and can still be set down to be repaired. */
    private static void crippled(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(0, 60, 0));
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                level.setBlockAndUpdate(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState());
            }
        }
        BlockPos helm = build(level, floor.above(4), Direction.SOUTH);
        level.setBlockAndUpdate(helm.below(), Blocks.OAK_PLANKS.defaultBlockState());
        for (int x : new int[] {-1, 1}) {
            level.setBlockAndUpdate(helm.offset(x, -1, 0), module("engine", Direction.UP));
        }
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity ship = yard.entity(made.ship());
        double start = ship.getY();
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    check(helper, Math.abs(ship.getY() - start) < 0.5, "two engines hold it: " + ship.position());
                    yard.hit(made.ship(), new BlockPos(1, -1, 0));
                })
                .thenIdle(200)
                .thenExecute(() -> {
                    check(helper, ship.getY() < start - 2, "it came down: " + ship.position());
                    Shipyard.Result down = yard.disassemble(made.ship());
                    check(helper, down.done(), "set down: " + down.message().getString() + " at "
                            + yard.state(made.ship()));
                })
                .thenSucceed();
    }

    /** A small plane of real blocks with one engine astern gets off a runway by its speed alone. */
    /** Block for block the ship of the guide page "Your first ship"; change them together. */
    private static void guideShip(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(0, 30, 0));
        for (int x = 0; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (x != 1 || z != 2) {
                    level.setBlockAndUpdate(corner.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState());
                }
            }
        }
        BlockPos helm = corner.offset(1, 1, 2);
        level.setBlockAndUpdate(corner.offset(1, 0, 2), module("engine", Direction.UP));
        level.setBlockAndUpdate(helm, module("helm", Direction.SOUTH));
        level.setBlockAndUpdate(corner.offset(2, 1, 2), module("creative_energy_source", Direction.UP));
        level.setBlockAndUpdate(corner.offset(0, 1, 0), module("engine", Direction.SOUTH));
        level.setBlockAndUpdate(corner.offset(2, 1, 0), module("engine", Direction.SOUTH));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity ship = yard.entity(made.ship());
        double[] from = {ship.getY(), 0};
        Vec3[] at = {Vec3.ZERO};
        // Turning before driving: driven for long, the ship leaves the loaded chunks and rests there.
        helper.startSequence()
                .thenIdle(60)
                .thenExecute(() -> {
                    check(helper, Math.abs(ship.getY() - from[0]) < 1, "hangs: moved " + (ship.getY() - from[0]));
                    from[1] = ship.rotation().y();
                    yard.steer(made.ship(), new ShipWorld.Input(0, 0, 0, 1, false, false));
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    check(helper, Math.abs(ship.rotation().y() - from[1]) > 0.1, "turns: " + ship.rotation());
                    at[0] = ship.position();
                    yard.steer(made.ship(), new ShipWorld.Input(1, 0, 0, 0, false, false));
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    check(helper, ship.position().distanceTo(at[0]) > 3, "drives: " + ship.position().distanceTo(at[0]));
                    yard.steer(made.ship(), ShipWorld.Input.NONE);
                })
                .thenSucceed();
    }

    private static void tipped(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(0, 8, 0));
        for (int x = -4; x <= 6; x++) {
            for (int z = -4; z <= 8; z++) {
                level.setBlockAndUpdate(corner.offset(x, -4, z), Blocks.STONE.defaultBlockState());
            }
        }
        // A deck on a leg under its corner, and no reactor to level it: it falls over and stays so.
        for (int x = 0; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                level.setBlockAndUpdate(corner.offset(x, 2, z), Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
        for (int y = -1; y <= 1; y++) {
            level.setBlockAndUpdate(corner.offset(0, y, 0), Blocks.OAK_PLANKS.defaultBlockState());
        }
        BlockPos helm = corner.offset(1, 3, 2);
        level.setBlockAndUpdate(helm, module("helm", Direction.SOUTH));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity ship = yard.entity(made.ship());
        double[] upright = {1};
        // Nobody asks: a ship lying like this is set down by itself.
        helper.startSequence()
                .thenWaitUntil(() -> {
                    if (yard.state(made.ship()) != null) {
                        upright[0] = new Quaterniond(ship.rotation()).transform(new Vector3d(0, 1, 0)).y;
                        check(helper, false, "still a ship, upright " + upright[0]);
                    }
                })
                .thenExecute(() -> {
                    check(helper, upright[0] < 0.9, "leaned too little to show anything: " + upright[0]);
                    long helms = BlockPos.betweenClosedStream(corner.offset(-12, -3, -12), corner.offset(14, 12, 16))
                            .filter(at -> level.getBlockState(at).is(Content.helm.get())).count();
                    check(helper, helms == 1, "helms in the world: " + helms);
                })
                .thenSucceed();
    }

    private static void leaning(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(0, 8, 0));
        for (int x = -4; x <= 6; x++) {
            for (int z = -4; z <= 15; z++) {
                level.setBlockAndUpdate(corner.offset(x, -3, z), Blocks.STONE.defaultBlockState());
            }
        }
        // A long deck on a block under one end: it leans only a little, its far end on the ground.
        for (int x = 0; x <= 2; x++) {
            for (int z = 0; z <= 11; z++) {
                level.setBlockAndUpdate(corner.offset(x, 1, z), Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
        level.setBlockAndUpdate(corner, Blocks.OAK_PLANKS.defaultBlockState());
        BlockPos helm = corner.offset(1, 2, 2);
        level.setBlockAndUpdate(helm, module("helm", Direction.SOUTH));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity ship = yard.entity(made.ship());
        helper.startSequence()
                .thenIdle(100)
                .thenExecute(() -> {
                    double upright = new Quaterniond(ship.rotation()).transform(new Vector3d(0, 1, 0)).y;
                    check(helper, upright < 0.999 && upright > 0.9, "not leaning a little: " + upright);
                    Shipyard.Result down = yard.disassemble(made.ship());
                    check(helper, down.done(), "set down: " + down.message().getString());
                })
                .thenSucceed();
    }

    private static void crashes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(0, 40, 0));
        for (int x = -3; x <= 5; x++) {
            for (int z = -3; z <= 7; z++) {
                level.setBlockAndUpdate(corner.offset(x, -24, z), Blocks.STONE.defaultBlockState());
            }
        }
        for (int x = 0; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                level.setBlockAndUpdate(corner.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
        BlockPos helm = corner.offset(1, 1, 2);
        level.setBlockAndUpdate(helm, module("helm", Direction.SOUTH));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity ship = yard.entity(made.ship());
        int whole = ship.parts().size();
        helper.startSequence()
                .thenIdle(80)
                .thenExecute(() -> {
                    check(helper, ship.getY() < helm.getY() - 15, "it fell: " + ship.getY());
                    check(helper, ship.parts().size() < whole, "blocks broke off: " + ship.parts().size() + " of " + whole);
                    check(helper, !ship.isRemoved() && yard.state(made.ship()) != null, "the helm held");
                })
                .thenSucceed();
    }

    private static void hull(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(0, 30, 0));
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 6; z++) {
                level.setBlockAndUpdate(corner.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
        // A wall along each side.
        for (int z = 0; z <= 6; z++) {
            for (int y = 1; y <= 3; y++) {
                level.setBlockAndUpdate(corner.offset(0, y, z), Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(corner.offset(4, y, z), Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
        BlockPos helm = corner.offset(2, 1, 3);
        level.setBlockAndUpdate(helm, module("helm", Direction.SOUTH));
        level.setBlockAndUpdate(corner.offset(1, 1, 3), module("creative_energy_source", Direction.UP));
        level.setBlockAndUpdate(corner.offset(2, 0, 3), module("engine", Direction.UP));
        level.setBlockAndUpdate(corner.offset(2, 1, 0), module("engine", Direction.SOUTH));
        Entity pig = EntityTypes.PIG.spawn(level, corner.offset(1, 1, 5), EntitySpawnReason.COMMAND);
        Cushion seat = EntityTypes.CUSHION.create(level, EntitySpawnReason.COMMAND);
        seat.setColor(DyeColor.LIGHT_BLUE);
        // Out of reach of the blast below, which would break it as it does on the ground.
        seat.setPos(Vec3.atBottomCenterOf(corner.offset(1, 1, 6)));
        level.addFreshEntity(seat);
        AABB everywhere = new AABB(corner).inflate(64);
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        List<String> report = yard.assemblyReport(made.ship()).stream()
                .map(said -> ((TranslatableContents) said.getContents()).getKey()).toList();
        // One upright engine of 1500 holds these; its one driving engine is astern in the middle.
        check(helper, report.equals(List.of("astranavis.report.mass")), "a sound ship is only weighed: " + report);
        ShipEntity ship = yard.entity(made.ship());
        int[] whole = {ship.parts().size()};
        ShipStatus told = yard.status(made.ship());
        check(helper, told.lost() == 0 && told.weight() > 0 && told.lift() >= told.weight(), "what a pilot would read: " + told);
        Vec3[] local = new Vec3[1];
        Arrow[] arrow = new Arrow[1];
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> yard.steer(made.ship(), new ShipWorld.Input(1, 0, 0, 0, false, false)))
                .thenIdle(45)
                .thenExecute(() -> check(helper, ship.thrust().forward() == 1 && ship.thrust().lifting(),
                        "watchers know the engines work: " + ship.thrust()))
                .thenIdle(45)
                .thenExecute(() -> {
                    yard.steer(made.ship(), ShipWorld.Input.NONE);
                    check(helper, ship.getZ() - helm.getZ() > 4, "it flew: " + (ship.getZ() - helm.getZ()));
                    List<Cushion> aboard = level.getEntitiesOfClass(Cushion.class, everywhere);
                    check(helper, aboard.size() == 1 && aboard.get(0).getVehicle() == ship
                            && aboard.get(0).getColor() == DyeColor.LIGHT_BLUE, "the cushion came: " + aboard);
                    local[0] = ship.toShip(pig.position());
                    check(helper, pig.isAlive() && ship.over(local[0]) && local[0].y > -0.2, "the pig came: " + local[0]);
                    // At the wall from outside.
                    Vec3 from = ship.toWorld(new Vec3(3.9, 1.5, -1.5), ship.position(), ship.turning());
                    Vec3 at = ship.toWorld(new Vec3(0.5, 1.5, -1.5), ship.position(), ship.turning());
                    arrow[0] = new Arrow(EntityTypes.ARROW, level);
                    arrow[0].setPos(from);
                    Vec3 way = at.subtract(from).normalize().scale(1.5);
                    arrow[0].setDeltaMovement(way);
                    level.addFreshEntity(arrow[0]);
                })
                .thenIdle(6)
                .thenExecute(() -> {
                    check(helper, arrow[0].isRemoved(), "the hull stopped the arrow at " + ship.toShip(arrow[0].position()));
                    check(helper, ship.parts().size() == whole[0], "without harm");
                    Vec3 beside = ship.toWorld(new Vec3(3.4, 1.5, -1.5), ship.position(), ship.turning());
                    level.explode(null, beside.x, beside.y, beside.z, 2.0F, Level.ExplosionInteraction.TNT);
                    check(helper, ship.parts().size() < whole[0], "a blast breaks the hull: " + ship.parts().size());
                })
                .thenExecute(() -> {
                    GlobalPos found = yard.whereabouts(made.ship());
                    check(helper, found != null && found.pos().distSqr(ship.blockPosition()) == 0, "found: " + found);
                    check(helper, yard.whereabouts(made.ship() + 1000) == null, "no other ship");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    Shipyard.Result down = yard.disassemble(made.ship());
                    check(helper, down.done(), "set down: " + down.message().getString());
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    List<Cushion> left = level.getEntitiesOfClass(Cushion.class, everywhere);
                    check(helper, left.size() == 1 && !left.get(0).isPassenger() && left.get(0).survives(),
                            "the cushion lies again: " + left);
                })
                .thenSucceed();
    }

    private static void volatiles(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = helper.absolutePos(new BlockPos(4, 6, 4));
        level.setBlockAndUpdate(helm, module("helm", Direction.SOUTH));
        for (int i = 1; i <= 6; i++) {
            level.setBlockAndUpdate(helm.offset(0, 0, -i), Blocks.OAK_PLANKS.defaultBlockState());
        }
        level.setBlockAndUpdate(helm.offset(0, 0, -7), module("engine", Direction.SOUTH));
        fill(level, helm.offset(0, 1, -7), Blocks.CHEST, new ItemStack(Items.DIAMOND, 5));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> shoot(level, yard.entity(made.ship()), "iron_bullet", -6.5, 3.5))
                .thenIdle(10)
                .thenExecute(() -> {
                    var blocks = yard.entity(made.ship()).blocks();
                    check(helper, !blocks.containsKey(new BlockPos(0, 0, -5)), "two blocks from the engine is gone");
                    check(helper, blocks.containsKey(new BlockPos(0, 0, -3)), "four blocks from it stays");
                    // Farther than lying() looks: the engine is seven blocks from the helm.
                    int diamonds = level.getEntitiesOfClass(ItemEntity.class, new AABB(helm).inflate(16)).stream()
                            .map(ItemEntity::getItem).filter(stack -> stack.is(Items.DIAMOND))
                            .mapToInt(ItemStack::getCount).sum();
                    check(helper, diamonds == 5, "what was in the chest is not burnt: " + diamonds);
                })
                .thenSucceed();
    }

    private static void shieldedElectronics(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = helper.absolutePos(new BlockPos(4, 6, 4));
        level.setBlockAndUpdate(helm, module("helm", Direction.SOUTH));
        level.setBlockAndUpdate(helm.offset(0, 0, -1), module("creative_energy_source", Direction.UP));
        level.setBlockAndUpdate(helm.offset(0, 1, -1), block("energy_shield").defaultBlockState());
        level.setBlockAndUpdate(helm.offset(0, 0, -2), module("engine", Direction.SOUTH));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        int[] whole = new int[1];
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    whole[0] = yard.entity(made.ship()).parts().size();
                    shoot(level, yard.entity(made.ship()), "iron_bullet", -1.5, 3.5);
                })
                .thenIdle(10)
                .thenExecute(() -> check(helper, yard.entity(made.ship()).parts().size() == whole[0],
                        "charged shields take the shot"))
                .thenSucceed();
    }

    /** A burning shot at the helm ends the ship from within the tick of the yard. */
    private static void burntHelm(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = helper.absolutePos(new BlockPos(4, 6, 4));
        level.setBlockAndUpdate(helm, module("helm", Direction.SOUTH));
        level.setBlockAndUpdate(helm.offset(0, 0, -1), Blocks.OAK_PLANKS.defaultBlockState());
        fill(level, helm.offset(0, 0, -2), Blocks.CHEST, new ItemStack(Items.DIAMOND, 5));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> shoot(level, yard.entity(made.ship()), "minecraft:fire_charge", 0.5, 1.3))
                .thenIdle(20)
                .thenExecute(() -> {
                    check(helper, !yard.ships().contains(made.ship()), "the ship is no more");
                    check(helper, BlockPos.betweenClosedStream(helm.offset(-3, -8, -5), helm.offset(3, 2, 3))
                            .anyMatch(at -> level.getBlockEntity(at) instanceof Container kept
                                    && kept.getItem(0).is(Items.DIAMOND) && kept.getItem(0).getCount() == 5),
                            "the chest of the wreck is full");
                })
                .thenSucceed();
    }

    /** Ammunition flying at the ship from its side, at a place along it. */
    private static void shoot(ServerLevel level, ShipEntity ship, String ammunition, double z, double x) {
        Vec3 from = ship.toWorld(new Vec3(x, 0.5, z), ship.position(), ship.turning());
        Vec3 at = ship.toWorld(new Vec3(0.5, 0.5, z), ship.position(), ship.turning());
        Identifier id = Identifier.parse(ammunition.contains(":") ? ammunition : "astrafabrica:" + ammunition);
        level.addFreshEntity(Shots.make(level, null, new ItemStack(BuiltInRegistries.ITEM.getValue(id)), from,
                at.subtract(from).normalize()));
    }

    private static void bullets(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 50, 0)), Direction.SOUTH);
        level.setBlockAndUpdate(helm.above(), module("arrow_cannon", Direction.SOUTH));
        BlockPos at = helm.above().west();
        level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.getValue(com.universium.astrafabrica.Content.id("ammunition_store")).defaultBlockState());
        Item round = BuiltInRegistries.ITEM.getValue(com.universium.astrafabrica.Content.id("iron_bullet"));
        ((AmmoStoreBlockEntity) level.getBlockEntity(at)).setItem(4, new ItemStack(round, 2));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        AABB ahead = new AABB(helm).inflate(48);
        helper.startSequence()
                .thenIdle(20)
                // The cannon is in the first group; with the second active it stays silent.
                .thenExecute(() -> {
                    yard.arm(made.ship(), new ShipGuns(BlockPos.ZERO, ShipGuns.NEXT));
                    yard.steer(made.ship(), new ShipWorld.Input(0, 0, 0, 0, true, false));
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    check(helper, level.getEntitiesOfClass(Bullet.class, ahead).isEmpty(), "not of this group");
                    ShipEntity ship = yard.entity(made.ship());
                    yard.arm(made.ship(), new ShipGuns(ship.guns().get(0).at(), 3));
                    check(helper, ship.guns().size() == 1 && ship.guns().get(0).mask() == 3, "" + ship.guns());
                    check(helper, yard.status(made.ship()).group() == 1
                            && yard.status(made.ship()).bullets() == 2, "" + yard.status(made.ship()));
                })
                // A bullet is fast and soon gone: looked for every tick.
                .thenWaitUntil(() -> check(helper, !level.getEntitiesOfClass(Bullet.class, ahead).isEmpty(),
                        "a bullet is under way"))
                // Time for more shots than there are bullets.
                .thenIdle(80)
                .thenExecute(() -> {
                    yard.steer(made.ship(), ShipWorld.Input.NONE);
                    check(helper, level.getEntitiesOfClass(Bullet.class, ahead).size() <= 2, "no more than it held");
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    Shipyard.Result down = yard.disassemble(made.ship());
                    check(helper, down.done(), "set down: " + down.message().getString());
                    int left = 0;
                    for (BlockPos pos : BlockPos.betweenClosed(helm.offset(-8, -8, -8), helm.offset(8, 8, 8))) {
                        if (level.getBlockEntity(pos) instanceof AmmoStoreBlockEntity store) {
                            left += store.countItem(round) + 1000;
                        }
                    }
                    check(helper, left == 1000, "one store, emptied: " + left);
                })
                .thenSucceed();
    }

    /** Two cannons, one of them picked into a turret with its hinge: the pilot has the other alone. */
    private static void turret(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Not to the south, so that the turret group has to turn with its controller.
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 50, 0)), Direction.EAST);
        BlockPos free = helm.above();
        BlockPos held = helm.offset(-1, 0, 0);
        BlockPos at = held.above();
        level.setBlockAndUpdate(free, module("cannon", Direction.EAST));
        level.setBlockAndUpdate(held, module("arrow_cannon", Direction.EAST));
        level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.getValue(com.universium.astrafabrica.Content.id("motion_controller"))
                .defaultBlockState());
        ControllerBlockEntity controller = (ControllerBlockEntity) level.getBlockEntity(at);
        controller.group().blocks().add(controller.local(held));
        controller.kind(ControllerBlockEntity.Kind.AIM);
        controller.group().marks().put(controller.local(held), level.getBlockState(held));
        controller.setChanged();
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> {
                    ShipEntity ship = yard.entity(made.ship());
                    check(helper, ship.guns().size() == 1, "one cannon for the pilot: " + ship.guns());
                    check(helper, ship.blocks().get(ship.guns().get(0).at()).getBlock()
                            != com.universium.astrafabrica.Content.arrowCannon.get(), "the free one: " + ship.guns());
                    Shipyard.Result down = yard.disassemble(made.ship());
                    check(helper, down.done(), "set down: " + down.message().getString());
                })
                .thenSucceed();
    }

    /** A turret of two cannons on a ship headed east: its gunner looks north and fires; the engine is disguised. */
    private static void manned(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 90, 0)), Direction.EAST);
        BlockPos at = helm.offset(-1, 0, 0);
        BlockPos low = at.above();
        BlockPos high = low.above();
        level.setBlockAndUpdate(low, module("arrow_cannon", Direction.EAST));
        level.setBlockAndUpdate(high, module("cannon", Direction.EAST));
        level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.getValue(com.universium.astrafabrica.Content.id("motion_controller"))
                .defaultBlockState());
        ControllerBlockEntity controller = (ControllerBlockEntity) level.getBlockEntity(at);
        controller.group().blocks().add(controller.local(low));
        controller.group().blocks().add(controller.local(high));
        controller.kind(ControllerBlockEntity.Kind.AIM);
        controller.group().marks().put(controller.local(low), level.getBlockState(low));
        controller.setChanged();
        BlockPos stores = at.north();
        level.setBlockAndUpdate(stores, BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("ammunition_store")).defaultBlockState());
        AmmoStoreBlockEntity store = (AmmoStoreBlockEntity) level.getBlockEntity(stores);
        store.setItem(0, new ItemStack(BuiltInRegistries.ITEM
                .getValue(com.universium.astrafabrica.Content.id("iron_bullet")), 1));
        store.setItem(1, new ItemStack(Items.FIRE_CHARGE, 1));
        check(helper, Camouflages.set(level, helm.below(), Blocks.IRON_BLOCK.defaultBlockState()),
                "an engine takes a look");
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        AABB around = new AABB(helm).inflate(60);
        BlockPos[] seat = new BlockPos[1];
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    ShipEntity ship = yard.entity(made.ship());
                    check(helper, ship.parts().stream().anyMatch(part -> part.look().is(Blocks.IRON_BLOCK)
                            && !part.state().is(Blocks.IRON_BLOCK)), "the look flies along");
                    seat[0] = ship.blocks().entrySet().stream()
                            .filter(block -> block.getValue().getBlock() instanceof ControllerBlock)
                            .findFirst().orElseThrow().getKey();
                    player.snapTo(ship.getX(), ship.getY() + 2, ship.getZ());
                    check(helper, yard.open(player, ship.getId(), seat[0]), "the turret is taken");
                    check(helper, player.level() == level && player.getVehicle() instanceof ArmorStand
                            && player.getRootVehicle() == ship && ship.pilot() == null, "sits aboard, not at the helm");
                    check(helper, ship.turrets().size() == 1 && ship.turrets().getFirst().cells().size() == 2,
                            "drawn as one: " + ship.turrets());
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    player.setYRot(180);
                    player.setYHeadRot(180);
                    player.setXRot(0);
                    player.setLastClientInput(new Input(false, false, false, false, true, false, false));
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    var bullets = level.getEntitiesOfClass(Bullet.class, around);
                    check(helper, bullets.size() == 1 && bullets.getFirst().getDeltaMovement().z < -2,
                            "a bullet to where the gunner looks: " + bullets);
                    check(helper, !level.getEntitiesOfClass(LargeFireball.class, around).isEmpty(),
                            "and a fire charge");
                    player.setLastClientInput(Input.EMPTY);
                    level.getEntitiesOfClass(LargeFireball.class, around).forEach(Entity::discard);
                    player.stopRiding();
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    ShipEntity ship = yard.entity(made.ship());
                    check(helper, ship.turrets().isEmpty() && level.getEntitiesOfClass(ArmorStand.class, around)
                            .isEmpty(), "let go of");
                    player.snapTo(ship.getX(), ship.getY() + 2, ship.getZ());
                    check(helper, yard.open(player, ship.getId(), seat[0]), "taken again");
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    Shipyard.Result down = yard.disassemble(made.ship());
                    check(helper, down.done(), "set down: " + down.message().getString());
                    check(helper, !player.isPassenger() && level.getEntitiesOfClass(ArmorStand.class, around)
                            .isEmpty(), "the seat goes with the ship");
                    check(helper, level.noCollision(player), "not set into a block: " + player.position());
                    check(helper, BlockPos.betweenClosedStream(helm.offset(-6, -6, -6), helm.offset(6, 6, 6))
                            .anyMatch(pos -> Camouflages.look(level, pos) != null
                                    && Camouflages.look(level, pos).is(Blocks.IRON_BLOCK)), "the look lands too");
                    player.discard();
                })
                .thenSucceed();
    }

    private static void opened(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 60, 0)), Direction.SOUTH);
        fill(level, helm.above(), Blocks.CHEST, new ItemStack(Items.DIAMOND, 3));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos chest = new BlockPos(0, 1, 0);
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    ShipEntity ship = yard.entity(made.ship());
                    player.snapTo(ship.getX(), ship.getY() + 2, ship.getZ());
                    check(helper, !yard.open(player, ship.getId(), new BlockPos(1, -1, 0)), "planks open nothing");
                    check(helper, yard.open(player, ship.getId(), chest), "the chest opens");
                    check(helper, player.containerMenu.getSlot(0).getItem().getCount() == 3, "with what is in it");
                })
                // The game looks every tick whether the window is still good.
                .thenIdle(10)
                .thenExecute(() -> {
                    check(helper, player.containerMenu != player.inventoryMenu, "and stays open");
                    yard.hit(made.ship(), chest);
                    check(helper, !Shipyard.stillValid(player.containerMenu, player, () -> true),
                            "no good once the chest is gone");
                    player.discard();
                    yard.hit(made.ship(), BlockPos.ZERO);
                })
                .thenSucceed();
    }

    private static void usedAboard(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 90, 0)), Direction.SOUTH);
        BlockPos door = new BlockPos(1, 0, 0);
        BlockPos lever = new BlockPos(-1, 0, 0);
        BlockPos oxygen = new BlockPos(0, 0, -1);
        BlockPos shield = new BlockPos(0, 0, -2);
        level.setBlock(helm.offset(door), Blocks.OAK_DOOR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(helm.offset(door.above()), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
        level.setBlockAndUpdate(helm.offset(lever), Blocks.LEVER.defaultBlockState()
                .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR));
        level.setBlockAndUpdate(helm.offset(oxygen), BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("oxygen_generator")).defaultBlockState());
        level.setBlockAndUpdate(helm.offset(shield), BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("energy_shield")).defaultBlockState());
        BlockPos barrel = new BlockPos(1, 0, -1);
        BlockPos port = new BlockPos(-1, 0, -1);
        level.setBlockAndUpdate(helm.offset(barrel), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(helm.offset(port), BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("energy_interface")).defaultBlockState());
        ((EnergyInterfaceBlockEntity) level.getBlockEntity(helm.offset(port))).store(50_000);
        BlockPos control = new BlockPos(-1, 0, 1);
        BlockPos pull = new BlockPos(-1, 0, 2);
        BlockPos part = new BlockPos(1, 0, 1);
        level.setBlockAndUpdate(helm.offset(part), Blocks.BOOKSHELF.defaultBlockState());
        level.setBlockAndUpdate(helm.offset(control), BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("motion_controller")).defaultBlockState());
        // A controller needs power beside it to move anything.
        level.setBlockAndUpdate(helm.offset(control.east()), BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("creative_energy_source")).defaultBlockState());
        ControllerBlockEntity controller = (ControllerBlockEntity) level.getBlockEntity(helm.offset(control));
        controller.group().blocks().add(controller.local(helm.offset(part)));
        controller.moves(Direction.UP, 1);
        level.setBlockAndUpdate(helm.offset(pull), Blocks.LEVER.defaultBlockState()
                .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    ShipEntity ship = yard.entity(made.ship());
                    player.snapTo(ship.getX(), ship.getY() + 1, ship.getZ());
                    check(helper, yard.open(player, ship.getId(), barrel), "the barrel opens");
                })
                .thenIdle(12)
                .thenExecute(() -> {
                    ShipEntity ship = yard.entity(made.ship());
                    check(helper, ship.blocks().get(barrel).getValue(BlockStateProperties.OPEN), "and stays open");
                    player.closeContainer();
                })
                .thenIdle(12)
                .thenExecute(() -> {
                    ShipEntity ship = yard.entity(made.ship());
                    check(helper, !ship.blocks().get(barrel).getValue(BlockStateProperties.OPEN), "until closed");
                    player.snapTo(ship.getX(), ship.getY() + 1, ship.getZ());
                    check(helper, yard.open(player, ship.getId(), door), "the door answers");
                    check(helper, ship.blocks().get(door).getValue(BlockStateProperties.OPEN)
                            && ship.blocks().get(door.above()).getValue(BlockStateProperties.OPEN), "both halves open");
                    check(helper, yard.open(player, ship.getId(), lever), "the lever answers");
                    check(helper, ship.blocks().get(lever).getValue(BlockStateProperties.POWERED), "and is down");
                    check(helper, yard.open(player, ship.getId(), pull), "the controller is signalled");
                    check(helper, yard.open(player, ship.getId(), oxygen)
                            && player.containerMenu instanceof DeviceMenu, "the oxygen generator opens");
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    ShipEntity ship = yard.entity(made.ship());
                    check(helper, player.containerMenu instanceof DeviceMenu
                            && player.containerMenu.stillValid(player), "its window stays");
                    DeviceMenu air = (DeviceMenu) player.containerMenu;
                    check(helper, air.wide(DeviceMenu.STORED) > 0 && air.wide(DeviceMenu.USE) > 0,
                            "it shows the energy of the ship: " + air.wide(DeviceMenu.STORED) + " "
                                    + air.wide(DeviceMenu.USE));
                    check(helper, air.get(DeviceMenu.STATE) != ShieldBlock.State.NO_POWER.ordinal(), "powered");
                    check(helper, ship.blocks().containsKey(part)
                            && ship.blocks().get(part).is(Blocks.BOOKSHELF), "and moves nothing off the ship");
                    player.closeContainer();
                    player.snapTo(ship.getX(), ship.getY() + 1, ship.getZ());
                    check(helper, yard.open(player, ship.getId(), shield)
                            && player.containerMenu instanceof ShieldMenu, "the shield opens");
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    check(helper, player.containerMenu instanceof ShieldMenu
                            && player.containerMenu.stillValid(player), "and stays");
                    ShieldMenu wall = (ShieldMenu) player.containerMenu;
                    check(helper, wall.wide(ShieldMenu.CHARGE) > 0 && wall.wide(ShieldMenu.ROOM) > 0
                            && wall.wide(ShieldMenu.STORED) > 0, "with the charge of the ship's shields: "
                            + wall.wide(ShieldMenu.CHARGE) + "/" + wall.wide(ShieldMenu.ROOM));
                    check(helper, wall.get(ShieldMenu.STATE) == ShieldBlock.State.WORKING.ordinal(), "working");
                    player.discard();
                    yard.hit(made.ship(), BlockPos.ZERO);
                })
                .thenSucceed();
    }

    private static void upgraded(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 120, 0)), Direction.SOUTH);
        BlockPos engine = new BlockPos(1, 0, 0);
        BlockPos old = new BlockPos(-1, 0, 0);
        level.setBlockAndUpdate(helm.offset(engine), module("engine", Direction.UP));
        // As an earlier version left it: placed now it would turn into the plain one at once.
        level.setBlock(helm.offset(old), module("heavy_engine", Direction.UP),
                Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ON_PLACE);
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        float[] before = new float[1];
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    ShipEntity ship = yard.entity(made.ship());
                    BlockState converted = ship.blocks().get(old);
                    check(helper, converted.is(module("engine", Direction.UP).getBlock())
                            && converted.getValue(UpgradeBlock.STRENGTH) == 3, "the heavy one is a plain one with a card: "
                            + converted);
                    before[0] = yard.status(made.ship()).upright();
                    player.snapTo(ship.getX(), ship.getY() + 1, ship.getZ());
                    player.setItemInHand(InteractionHand.MAIN_HAND,
                            UpgradeCard.stack(UpgradeCard.Kind.STRENGTH, 4));
                    check(helper, yard.open(player, ship.getId(), engine), "the card goes in");
                    check(helper, player.getMainHandItem().isEmpty(), "and is used up");
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    ShipEntity ship = yard.entity(made.ship());
                    float after = yard.status(made.ship()).upright();
                    check(helper, after > before[0] + 10_000, "the engine lifts more: " + before[0] + " " + after);
                    check(helper, yard.open(player, ship.getId(), engine)
                            && player.containerMenu instanceof UpgradeMenu, "an empty hand opens it");
                    UpgradeMenu menu = (UpgradeMenu) player.containerMenu;
                    check(helper, menu.getSlot(0).getItem().getItem() instanceof UpgradeCard card && card.tier() == 4,
                            "the card shows");
                    player.containerMenu.quickMoveStack(player, 0);
                    player.containerMenu.broadcastChanges();
                    check(helper, player.getInventory().countItem(
                            UpgradeCard.stack(UpgradeCard.Kind.STRENGTH, 4).getItem()) == 1, "and comes back");
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    ShipEntity ship = yard.entity(made.ship());
                    check(helper, ship.blocks().get(engine).getValue(UpgradeBlock.STRENGTH) == 0, "gone from the block");
                    yard.hit(made.ship(), old);
                    check(helper, !level.getEntitiesOfClass(ItemEntity.class, ship.getBoundingBox().inflate(8),
                            item -> item.getItem().getItem() instanceof UpgradeCard).isEmpty(),
                            "a module shot off drops its card");
                    player.discard();
                    // A ship that flew before the cards: its heavy block waits in the shipyard.
                    BlockPos plot = new BlockPos(made.ship() * 1024, 256, 0);
                    level.getServer().getLevel(com.universium.astranavis.Content.SHIPYARD).setBlock(plot.offset(engine),
                            module("heavy_engine", Direction.UP), Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ON_PLACE);
                    ship.discard();
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    BlockState now = yard.entity(made.ship()).blocks().get(engine);
                    float after = yard.status(made.ship()).upright();
                    check(helper, now.getValue(UpgradeBlock.STRENGTH) == 3 && after > 25_000,
                            "it wakes as a plain one with a card: " + now + " " + after);
                    yard.hit(made.ship(), BlockPos.ZERO);
                })
                .thenSucceed();
    }

    /** The best card takes a ship in space far past what any goes on a planet, and it still does not pass a wall. */
    private static void fast(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(STAND_IN);
        BlockPos corner = new BlockPos(5200, 120, 5200);
        int wall = corner.getZ() + 420;
        for (int x = (corner.getX() - 48) >> 4; x <= (corner.getX() + 48) >> 4; x++) {
            for (int z = (corner.getZ() - 48) >> 4; z <= (wall + 64) >> 4; z++) {
                space.setChunkForced(x, z, true);
                space.getChunk(x, z);
            }
        }
        for (int x = -40; x <= 40; x++) {
            for (int y = -20; y <= 20; y++) {
                space.setBlock(new BlockPos(corner.getX() + x, corner.getY() + y, wall),
                        Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        BlockPos helm = build(space, corner, Direction.SOUTH);
        space.setBlockAndUpdate(helm.offset(0, 0, -2), module("engine", Direction.SOUTH)
                .setValue(UpgradeBlock.STRENGTH, 4));
        space.setBlockAndUpdate(helm.offset(1, 0, -2), BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("creative_energy_source")).defaultBlockState());
        Shipyard yard = Shipyard.of(space.getServer());
        Shipyard.Result made = assemble(yard, space, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        double[] top = new double[1];
        helper.startSequence()
                .thenExecute(() -> yard.steer(made.ship(), new ShipWorld.Input(1, 0, 0, 0, false, false)))
                .thenExecuteFor(240, () -> {
                    if (yard.status(made.ship()) != null) {
                        top[0] = Math.max(top[0], yard.status(made.ship()).speed());
                    }
                })
                .thenExecute(() -> {
                    check(helper, top[0] > 80 && top[0] <= 151, "faster than on a planet: " + top[0]);
                    ShipEntity ship = yard.entity(made.ship());
                    check(helper, ship == null || ship.getZ() < wall + 1, "not through the wall: "
                            + (ship == null ? 0 : ship.getZ()) + " " + wall);
                    if (ship != null) {
                        yard.hit(made.ship(), BlockPos.ZERO);
                    }
                })
                .thenSucceed();
    }

    private static void limited(GameTestHelper helper) {
        SpeedLimits standard = SpeedLimits.standard();
        check(helper, standard.limit("minecraft:overworld", false, 4) == 50, "a planet");
        check(helper, standard.limit("astramundis:space", true, 0) == 50
                && standard.limit("astramundis:space", true, 4) == 150, "space goes by the tier");
        SpeedLimits set = SpeedLimits.parse("""
                {"groups": {"planets": ["minecraft:overworld", "astramundis:mars"]},
                 "top_speed": {"default": 40, "planets": 80, "astramundis:mars": [20, 30], "weightless": 200}}""");
        check(helper, set.limit("minecraft:overworld", false, 2) == 80, "by the group");
        check(helper, set.limit("astramundis:mars", false, 4) == 30, "a dimension before its group");
        check(helper, set.limit("minecraft:the_end", false, 0) == 40, "else the default");
        check(helper, set.limit("astramundis:space", true, 1) == 200, "and weightless ones");
        check(helper, standard.profile().maxMass() == 0 && set.profile().travelReserve() == 0, "no limits unasked");
        SpeedLimits.Profile profile = SpeedLimits.parse("""
                {"top_speed": {}, "ship": {"max_mass": 500, "travel_reserve": 6000000}}""").profile();
        check(helper, profile.maxMass() == 500 && profile.maxEngines() == 0 && profile.travelReserve() == 6_000_000,
                "the profile of a server: " + profile);
        BlockPos at = new BlockPos(1, 2, 1);
        for (Block barrier : new Block[] {Blocks.BEDROCK, Blocks.REINFORCED_DEEPSLATE, Blocks.END_PORTAL_FRAME}) {
            helper.setBlock(at, barrier);
            check(helper, !AssemblyDrill.joins(helper.getLevel(), helper.absolutePos(at)), "stays: " + barrier);
        }
        helper.setBlock(at, Blocks.OBSIDIAN);
        check(helper, AssemblyDrill.joins(helper.getLevel(), helper.absolutePos(at)), "obsidian is only hard");
        helper.succeed();
    }

    /**
     * Everything of this mod can be got in survival: starting from the things of the game and what grows or lies in the
     * world, recipe after recipe, with the machine, the card and the fluids each of them asks for. A recipe that needs
     * its own product along the way never becomes possible, so this finds cycles too.
     */
    private static void makeable(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        List<JsonObject> recipes = new ArrayList<>();
        server.getResourceManager().listResources("recipe", path -> path.getPath().endsWith(".json"))
                .forEach((file, resource) -> {
                    if (!file.getNamespace().startsWith("astra")) {
                        return;
                    }
                    try (var reader = resource.openAsReader()) {
                        recipes.add(JsonParser.parseReader(reader).getAsJsonObject());
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                });
        Set<String> all = reachable(server, recipes, Set.of());
        for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
            // The heavy ones are only what old worlds still hold; the ores and crystals are placed by a pack.
            if (id.getNamespace().equals("astranavis") && !id.getPath().startsWith("heavy_")
                    && !PLACED_BY_PACK.contains(id.getPath())) {
                check(helper, all.contains(id.toString()), "a way to " + id);
            }
        }
        // The first ship asks for nothing from the asteroids or the far planets, and no orbital processor.
        Set<String> early = reachable(server, recipes, Set.of("astranavis:gravitite", "astranavis:phase_salt",
                "astranavis:raw_unobtanium", "astranavis:origin_seed", "astranavis:meteoric_nickel",
                "astranavis:void_geode", "astrafabrica:orbital_cpu"));
        for (String needed : new String[] {"astranavis:helm", "astranavis:engine", "astrafabrica:thermal_dynamo",
                "astrafabrica:energy_interface", "astrafabrica:assembly_drill", "astranavis:ship_power_bank",
                "astranavis:travel_drive", "astrafabrica:oxygen_generator"}) {
            check(helper, early.contains(needed), "early enough: " + needed);
        }
        helper.succeed();
    }

    private static final Set<String> PLACED_BY_PACK = Set.of("budding_gravitite", "budding_unobtanium", "caelium_ore", "gravitite_crystal", "phase_salt",
            "unobtanium_crystal", "origin_seed_pod", "meteoric_nickel_ore", "void_geode");

    /** The items, fluids and technologies that can be got without ever having one of {@code without}. */
    private static Set<String> reachable(MinecraftServer server, List<JsonObject> recipes, Set<String> without) {
        Set<String> got = new HashSet<>();
        // What Astra Fabrica puts into the world itself.
        for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
            String path = id.getPath();
            String bare = path.replaceFirst("^raw_", "").replaceFirst("_nodule$", "");
            if (id.getNamespace().equals("astrafabrica") && Stream.of("source_" + path, "source_" + bare, "ore_" + bare)
                    .anyMatch(feature -> server.getResourceManager().getResource(Identifier.fromNamespaceAndPath(
                            "astrafabrica", "worldgen/placed_feature/" + feature + ".json")).isPresent())) {
                got.add(id.toString());
            }
        }
        boolean more = true;
        while (more) {
            more = false;
            for (JsonObject recipe : recipes) {
                if (asked(recipe).allMatch(name -> name.startsWith(FLUID_TAG) ? anyFluid(name, got)
                        : name.startsWith("minecraft:") || name.startsWith("#") || got.contains(name))) {
                    for (String made : given(recipe)) {
                        more |= !without.contains(made) && got.add(made);
                    }
                }
            }
        }
        return got;
    }

    private static final String FLUID_TAG = "fluid#";

    /** Whether one of the fluids of a tag can be had; a tag that holds nothing never can. */
    private static boolean anyFluid(String name, Set<String> got) {
        TagKey<Fluid> tag = TagKey.create(Registries.FLUID, Identifier.parse(name.substring(FLUID_TAG.length())));
        for (var holder : BuiltInRegistries.FLUID.getTagOrEmpty(tag)) {
            Identifier id = BuiltInRegistries.FLUID.getKey(holder.value());
            if (id.getNamespace().equals("minecraft") || got.contains(id.toString())) {
                return true;
            }
        }
        return false;
    }

    private static Stream<String> asked(JsonObject recipe) {
        List<String> asked = new ArrayList<>();
        String type = recipe.get("type").getAsString().replaceFirst("^[a-z0-9_]+:", "");
        if (recipe.has("key")) {
            recipe.getAsJsonObject("key").entrySet().forEach(e -> asked.add(one(e.getValue())));
        }
        if (recipe.has("ingredients")) {
            recipe.getAsJsonArray("ingredients").forEach(e -> asked.add(one(e)));
        }
        // The machines of Astra Fabrica.
        for (String list : new String[] {"items", "samples"}) {
            if (recipe.has(list)) {
                recipe.getAsJsonArray(list)
                        .forEach(e -> asked.add(e.getAsJsonObject().get("item").getAsString()));
            }
        }
        if (recipe.has("fluids")) {
            recipe.getAsJsonArray("fluids").forEach(e -> {
                String fluid = e.getAsJsonObject().get("fluid").getAsString();
                asked.add(fluid.startsWith("#") ? FLUID_TAG + fluid.substring(1) : fluid);
            });
        }
        if (recipe.has("card")) {
            asked.add("technology " + recipe.get("card").getAsString());
        }
        String machine = switch (type) {
            case "processing" -> "fluid_processor";
            case "pressing" -> "alloy_press";
            case "fabricating" -> "molecular_fabricator";
            case "scanning" -> "data_scanner";
            case "research" -> "research_laboratory";
            default -> null;
        };
        if (machine != null) {
            asked.add("astrafabrica:" + machine);
        }
        if (type.equals("research")) {
            asked.add("astrafabrica:lab_sample");
            asked.add("astrafabrica:blank_data_card");
        }
        return asked.stream();
    }

    /** An ingredient that is a single name, or the first of those it may be. */
    private static String one(JsonElement ingredient) {
        return (ingredient.isJsonArray() ? ingredient.getAsJsonArray().get(0) : ingredient).getAsString();
    }

    private static List<String> given(JsonObject recipe) {
        List<JsonElement> results = new ArrayList<>();
        if (recipe.has("result")) {
            results.add(recipe.get("result"));
        }
        if (recipe.has("results")) {
            recipe.getAsJsonArray("results").forEach(results::add);
        }
        List<String> given = new ArrayList<>();
        for (JsonElement result : results) {
            if (!result.isJsonObject()) {
                given.add(result.getAsString());
                continue;
            }
            JsonObject made = result.getAsJsonObject();
            if (made.has("id")) {
                given.add(made.get("id").getAsString());
            }
            if (made.has("components")
                    && made.getAsJsonObject("components").has("astrafabrica:technology")) {
                given.add("technology "
                        + made.getAsJsonObject("components").get("astrafabrica:technology").getAsString());
            }
        }
        if (recipe.has("fluid_result")) {
            given.add(recipe.getAsJsonObject("fluid_result").get("fluid").getAsString());
        }
        if (recipe.has("cards")) {
            recipe.getAsJsonArray("cards").forEach(
                    e -> given.add("technology " + e.getAsJsonObject().get("technology").getAsString()));
        }
        // A bucket holds what it was filled with.
        given.stream().filter(name -> name.startsWith("astranavis:") && BuiltInRegistries.FLUID
                        .containsKey(Identifier.parse(name))).toList()
                .forEach(fluid -> given.add(fluid + "_bucket"));
        return given;
    }

    /** A block of a network or a gate keeps the ship on the ground, and is named. */
    private static void networks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 40, 0)), Direction.SOUTH);
        level.setBlockAndUpdate(helm.above(), Blocks.SPONGE.defaultBlockState());
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result no = assemble(yard, level, helm);
        check(helper, !no.done() && !level.getBlockState(helm).isAir()
                // Not every loader gives a server the words of a mod: the key and what it names are what holds.
                && no.message().getContents() instanceof TranslatableContents said
                && said.getKey().equals("astranavis.ship.not_portable")
                && said.getArgs()[0] instanceof Component named
                && named.getString().equals(Blocks.SPONGE.getName().getString()),
                "left on the ground: " + no.message());
        helper.succeed();
    }

    /** What a survival ship flies on: coal in a dynamo, and neither a source nor an interface. */
    private static void dynamo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 40, 0)), Direction.SOUTH);
        level.setBlockAndUpdate(helm.offset(1, 0, 0), BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("thermal_dynamo")).defaultBlockState());
        ((com.universium.astrafabrica.block.ThermalDynamoBlockEntity) level.getBlockEntity(helm.offset(1, 0, 0)))
                .feed(new ItemStack(Items.COAL, 16));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        double[] first = new double[1];
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> first[0] = yard.status(made.ship()).energy())
                .thenIdle(100)
                .thenExecute(() -> {
                    double now = yard.status(made.ship()).energy();
                    check(helper, now > first[0] + 200, "it goes on charging in flight: " + first[0] + " " + now);
                    yard.hit(made.ship(), BlockPos.ZERO);
                })
                .thenSucceed();
    }

    /** What a flying ship has left is in its bank when it is set down, and in the ship again when it goes up. */
    private static void banked(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 170, 0)), Direction.SOUTH);
        // Nothing else gives it energy.
        level.setBlockAndUpdate(helm.offset(1, 0, 0), Blocks.OAK_PLANKS.defaultBlockState());
        BlockState bank = BuiltInRegistries.BLOCK.getValue(Content.id("ship_power_bank")).defaultBlockState();
        level.setBlockAndUpdate(helm.offset(-1, 0, 0), bank.setValue(PowerBankBlock.CHARGE, 10));
        Shipyard yard = Shipyard.of(level.getServer());
        // A mod that keeps the deck to itself stops whoever asks.
        ServerPlayer asker = helper.makeMockServerPlayerInLevel();
        BlockPos kept = helm.below().immutable();
        ShipApi.protect((player, pos) -> player != asker || !pos.equals(kept));
        Shipyard.Result refused = yard.assemble(level, helm, asker);
        check(helper, !refused.done() && ShipApi.mayTake(asker, helm) && !ShipApi.mayTake(asker, kept),
                "protected: " + refused.message().getString());
        asker.discard();
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        double step = 500_000 / 10.0;
        double held = yard.status(made.ship()).energy();
        check(helper, held > 9 * step && held <= 10 * step, "the bank filled the ship: " + held);
        helper.startSequence()
                .thenIdle(60)
                .thenExecute(() -> {
                    double flown = yard.status(made.ship()).energy();
                    check(helper, flown < held, "flying takes it: " + held + " " + flown);
                    Shipyard.Result down = yard.disassemble(made.ship());
                    check(helper, down.done(), "set down: " + down.message().getString());
                    BlockState left = level.getBlockState(helm.offset(-1, 0, 0));
                    check(helper, left.getBlock() instanceof PowerBankBlock
                                    && left.getValue(PowerBankBlock.CHARGE) == (int) (flown / step),
                            "the bank has what was left, " + flown + ": " + left);
                })
                .thenSucceed();
    }

    /** Random ticks grow a crystal from bud to bud, and the geodes of the End are there to be placed. */
    private static void grows(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(2, 3, 2);
        for (String name : new String[] {"gravitite", "unobtanium"}) {
            helper.setBlock(at, BuiltInRegistries.BLOCK.getValue(Content.id("budding_" + name)));
            BlockPos pos = helper.absolutePos(at);
            for (int tick = 0; tick < 2000; tick++) {
                level.getBlockState(pos).randomTick(level, pos, level.getRandom());
            }
            for (Direction side : Direction.values()) {
                BlockState there = level.getBlockState(pos.relative(side));
                check(helper, there.is(BuiltInRegistries.BLOCK.getValue(Content.id(name + "_crystal"))),
                        side + " has grown: " + there);
                level.setBlockAndUpdate(pos.relative(side), Blocks.AIR.defaultBlockState());
            }
            check(helper, level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE)
                    .containsKey(Content.id("geode_" + name))
                    && level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE)
                    .containsKey(Content.id("geode_" + name + "_deep")), "geodes of " + name);
            // Only Silk Touch takes the budding block.
            ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
            check(helper, Block.getDrops(level.getBlockState(pos), level, pos, null, null, pick).isEmpty(),
                    "a plain pickaxe breaks it");
            pick.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                    .getOrThrow(Enchantments.SILK_TOUCH), 1);
            List<ItemStack> taken = Block.getDrops(level.getBlockState(pos), level, pos, null, null, pick);
            check(helper, taken.size() == 1 && taken.get(0).is(level.getBlockState(pos).getBlock().asItem()),
                    "Silk Touch takes it: " + taken);
        }
        helper.succeed();
    }

    /** The limits of a server, the helm of a city and a beacon. */
    private static void allowed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 210, 0)), Direction.SOUTH);
        Shipyard yard = Shipyard.of(level.getServer());
        Join.all(level, helm);
        yard.allow(new SpeedLimits.Profile(5, 0, 0));
        Shipyard.Result heavy = yard.assemble(level, helm);
        yard.allow(new SpeedLimits.Profile(0, 1, 0));
        Shipyard.Result many = yard.assemble(level, helm);
        yard.allow(null);
        check(helper, !heavy.done() && !many.done(), "over the limits: " + heavy.message().getString() + " "
                + many.message().getString());

        BlockState city = Content.helm.get().defaultBlockState()
                .setValue(ModuleBlock.FACING, Direction.SOUTH);
        level.setBlockAndUpdate(helm, city);
        ServerPlayer one = helper.makeMockServerPlayerInLevel();
        one.teleportTo(helm.getX() + 0.5, helm.getY() + 1, helm.getZ() + 0.5);
        Set<UUID> heirs = new HashSet<>();
        Identifier gene = Content.id("heir");
        PlayerProperties.Provider provider = new PlayerProperties.Provider() {
            @Override
            public boolean knows(Identifier property) {
                return property.equals(gene);
            }

            @Override
            public boolean has(ServerPlayer player, Identifier property) {
                return heirs.contains(player.getUUID());
            }
        };
        PlayerProperties.provide(provider);
        PlayerProperties.take(Map.of(Content.id("test"),
                JsonParser.parseString("{\"use_product\": {\"astranavis:helm\": \"astranavis:heir\"}}")
                        .getAsJsonObject()));
        try {
            city.useWithoutItem(level, one, new BlockHitResult(Vec3.atCenterOf(helm), Direction.UP, helm, false));
            check(helper, level.getBlockState(helm).is(Content.helm.get()), "a stranger assembles nothing");
            heirs.add(one.getUUID());
            Join.all(level, helm);
            city.useWithoutItem(level, one, new BlockHitResult(Vec3.atCenterOf(helm), Direction.UP, helm, false));
            check(helper, level.getBlockState(helm).isAir(), "an heir does: " + level.getBlockState(helm));
            heirs.clear();
            check(helper, !yard.move(yard.aboard(one) == null ? 1 : yard.aboard(one), one,
                    level.getServer().getLevel(Level.NETHER), one.position()), "a stranger takes it nowhere");
        } finally {
            PlayerProperties.take(Map.of());
            PlayerProperties.withdraw(provider);
        }

        // Only its owner calls a ship to a beacon.
        BlockPos mark = helm.offset(20, 0, 0);
        level.setBlockAndUpdate(mark, BuiltInRegistries.BLOCK.getValue(Content.id("jump_beacon")).defaultBlockState());
        yard.mark(level, mark, one.getUUID());
        ServerPlayer other = helper.makeMockServerPlayerInLevel();
        check(helper, yard.call(1, other, level, mark).getString()
                .equals(Component.translatable("astranavis.beacon.not_yours").getString()), "not for others");
        one.discard();
        other.discard();
        helper.succeed();
    }

    /** A creature that walks into a shield set against creatures is thrown back; one set against shots lets it by. */
    private static void keepsOut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 130, 0)), Direction.SOUTH);
        BlockState shield = BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("energy_shield")).defaultBlockState();
        level.setBlockAndUpdate(helm.offset(-1, 0, 0),
                shield.setValue(ShieldBlock.KEEPS, ShieldBlock.Keeps.MOBS));
        // The creature stands beside the ship, maybe over the edge of a chunk that nobody has loaded.
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setChunkForced((helm.getX() >> 4) + x, (helm.getZ() >> 4) + z, true);
            }
        }
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        Mob[] one = new Mob[1];
        Vec3[] outside = new Vec3[1];
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    ShipEntity ship = yard.entity(made.ship());
                    check(helper, ship.shield() > 0, "charged: " + ship.shield());
                    Vec3 middle = ship.toWorld(ship.middle(), ship.position(), ship.turning());
                    outside[0] = middle.add(ship.radius() + 2.5, 0, 0);
                    one[0] = (Mob) BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("cow"))
                            .create(level, EntitySpawnReason.COMMAND);
                    one[0].setNoAi(true);
                    one[0].snapTo(outside[0].x, outside[0].y, outside[0].z);
                    level.addFreshEntity(one[0]);
                })
                .thenIdle(3)
                .thenExecute(() -> one[0].setPos(outside[0].add(-4, 0, 0)))
                .thenIdle(2)
                .thenExecute(() -> {
                    check(helper, one[0].position().distanceTo(outside[0]) < 1, "thrown back: "
                            + one[0].position().distanceTo(outside[0]) + ", removed: " + one[0].getRemovalReason());
                    one[0].discard();
                    yard.hit(made.ship(), BlockPos.ZERO);
                })
                .thenSucceed();
    }

    private static void walled(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 120, 0)), Direction.SOUTH);
        // Under the way of the ship, its ball reaching into the deck.
        BlockPos emitter = helm.offset(0, -3, 12);
        // Nobody rides the ship: it stays awake only where the world ticks.
        for (int z = -16; z <= 48; z += 16) {
            BlockPos at = helm.offset(0, 0, z);
            level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
        }
        level.setBlockAndUpdate(emitter.below(), module("creative_energy_source", Direction.UP));
        level.setBlockAndUpdate(emitter, BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("energy_shield")).defaultBlockState()
                .setValue(ShieldBlock.RADIUS, 3).setValue(ShieldBlock.KEEPS, ShieldBlock.Keeps.MOBS));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        int blocks = yard.entity(made.ship()).blocks().size();
        double start = yard.entity(made.ship()).getZ();
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> yard.steer(made.ship(), new ShipWorld.Input(1, 0, 0, 0, false, false)))
                .thenIdle(120)
                .thenExecute(() -> {
                    double gone = yard.entity(made.ship()).getZ() - start;
                    check(helper, gone > 2 && gone < 8, "held at the shield: " + gone);
                    check(helper, yard.entity(made.ship()).blocks().size() == blocks, "stopping breaks nothing");
                    level.setBlockAndUpdate(emitter, level.getBlockState(emitter)
                            .setValue(ShieldBlock.KEEPS, ShieldBlock.Keeps.SHOTS));
                })
                .thenWaitUntil(() -> check(helper, yard.entity(made.ship()).getZ() - start > 14,
                        "one against shots only lets it by"))
                .thenExecute(() -> {
                    yard.steer(made.ship(), ShipWorld.Input.NONE);
                    level.removeBlock(emitter, false);
                    level.removeBlock(emitter.below(), false);
                    // It coasts on: rather than wait for it to slow down, it is done away with.
                    yard.hit(made.ship(), BlockPos.ZERO);
                })
                .thenSucceed();
    }

    private static Shipyard.Result assemble(Shipyard yard, ServerLevel level, BlockPos helm) {
        Join.all(level, helm);
        return yard.assemble(level, helm);
    }

    /** As a click of the player comes in, through what the loader hooks into it. */
    private static void click(ServerPlayer player, BlockPos at) {
        player.teleportTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }

    private static void use(ServerPlayer player, ItemStack held, BlockPos against, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        held.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(against), face, against, false)));
    }

    @SuppressWarnings("removal") // there is no other way to a real server player
    private static void waits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 40, 0)), Direction.SOUTH);
        Join.all(level, helm);
        level.setBlock(helm.below(), com.universium.astrafabrica.Content.movingPart.get().defaultBlockState(),
                Block.UPDATE_CLIENTS);
        Shipyard.Result no = Shipyard.of(level.getServer()).assemble(level, helm);
        check(helper, !no.done() && !level.getBlockState(helm).isAir(), "not while a part is on its way: "
                + no.message().getString());
        level.setBlock(helm.below(), com.universium.astrafabrica.Content.folded.get().defaultBlockState(),
                Block.UPDATE_CLIENTS);
        check(helper, !Shipyard.of(level.getServer()).assemble(level, helm).done(), "nor while one is folded in");
        check(helper, "aboard".equals(com.universium.astrafabrica.api.Movers.refusal(
                level.getServer().getLevel(com.universium.astranavis.Content.SHIPYARD), null, java.util.List.of()))
                && com.universium.astrafabrica.api.Movers.refusal(level, null, java.util.List.of()) == null,
                "and nothing moves aboard");
        helper.succeed();
    }

    private static void onlyJoined(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 30, 0)), Direction.SOUTH);
        // A door half in the box, and a tree that touches the ship from outside it.
        BlockPos door = helm.offset(-1, 0, -1);
        level.setBlock(door, Blocks.OAK_DOOR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(door.above(), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
        BlockPos log = helm.offset(2, 0, 0);
        level.setBlockAndUpdate(log, Blocks.OAK_LOG.defaultBlockState());
        level.setBlockAndUpdate(log.above(), Blocks.OAK_LEAVES.defaultBlockState());
        Shipyard yard = Shipyard.of(level.getServer());
        check(helper, !yard.assemble(level, helm).done(), "nothing is joined yet");
        check(helper, level.getBlockState(log).is(Blocks.OAK_LOG) && !level.getBlockState(helm).isAir(),
                "and nothing moved");

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.CREATIVE);
        ItemStack drill = new ItemStack(com.universium.astrafabrica.Content.drill.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, drill);
        click(player, helm.offset(-1, -1, -2));
        click(player, helm.offset(1, 0, 2));
        // A corner plank of the deck taken out again.
        BlockPos corner = helm.offset(-1, -1, -2);
        player.setShiftKeyDown(true);
        click(player, corner);
        click(player, corner);
        player.setShiftKeyDown(false);
        // Built onto the ship joins it; built onto the tree does not.
        BlockPos added = helm.offset(0, -1, 3);
        use(player, new ItemStack(Items.STONE), helm.offset(0, -1, 2), Direction.SOUTH);
        BlockPos beside = log.offset(1, 0, 0);
        use(player, new ItemStack(Items.STONE), log, Direction.EAST);
        check(helper, level.getBlockState(added).is(Blocks.STONE) && Marks.of(level).has(added), "built on, joined");
        check(helper, level.getBlockState(beside).is(Blocks.STONE) && !Marks.of(level).has(beside), "the tree's is not");

        Shipyard.Result made = yard.assemble(level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        check(helper, level.getBlockState(log).is(Blocks.OAK_LOG) && level.getBlockState(log.above())
                .is(Blocks.OAK_LEAVES) && level.getBlockState(beside).is(Blocks.STONE), "the tree stays");
        check(helper, level.getBlockState(corner).is(Blocks.OAK_PLANKS), "what was taken out stays");
        check(helper, level.getBlockState(added).isAir(), "what was built on went along");
        check(helper, level.getBlockState(door).isAir() && level.getBlockState(door.above()).isAir(), "a whole door");
        check(helper, yard.disassemble(made.ship()).done(), "set down");
        // As it was set down it is put together again, still without the tree it lies against.
        Shipyard.Result again = yard.assemble(level, helm);
        check(helper, again.done(), "assembled again: " + again.message().getString());
        check(helper, again.message().getString().equals(made.message().getString()),
                "the same blocks: " + again.message().getString());
        check(helper, level.getBlockState(log).is(Blocks.OAK_LOG), "the tree still stays");

        // What is joined is outlined: a slab has the twelve edges of its box, not those of every block.
        BlockPos floor = helm.above(8);
        for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-10, 0, -10), floor.offset(9, 0, 9))) {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        AssemblyDrill.box(level, floor.offset(-10, 0, -10), floor.offset(9, 0, 9), false);
        Marks saved = Marks.CODEC.parse(NbtOps.INSTANCE, Marks.CODEC.encodeStart(NbtOps.INSTANCE, Marks.of(level))
                .getOrThrow()).getOrThrow();
        check(helper, saved.has(floor) && saved.size() == Marks.of(level).size() && saved.size() >= 400,
                "what is joined is saved and read back: " + saved.size());
        List<BlockPos> slab = AssemblyDrill.shown(level, floor).stream()
                .filter(pos -> pos.getY() == floor.getY()).toList();
        check(helper, slab.size() == 400, "the slab is shown: " + slab.size());
        check(helper, Outlines.bars(slab, Outlines.PICKED).size() == 12,
                "its edges: " + Outlines.bars(slab, Outlines.PICKED).size());

        // With a motion controller chosen the drill picks for it and joins nothing; let go, it joins again.
        BlockPos controller = floor.above(4);
        level.setBlockAndUpdate(controller, BuiltInRegistries.BLOCK.getValue(
                com.universium.astrafabrica.Content.id("motion_controller")).defaultBlockState());
        BlockPos one = controller.offset(1, 0, 0);
        BlockPos two = controller.offset(2, 0, 0);
        level.setBlockAndUpdate(one, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(two, Blocks.STONE.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, drill);
        int joined = Marks.of(level).size();
        click(player, controller);
        click(player, one);
        click(player, two);
        var picked = (com.universium.astrafabrica.motion.ControllerBlockEntity) level.getBlockEntity(controller);
        check(helper, picked.group().blocks().size() == 2 && Marks.of(level).size() == joined,
                "picked for the controller, not joined: " + picked.group().blocks().size());
        click(player, controller);
        click(player, one);
        click(player, two);
        check(helper, Marks.of(level).has(one) && Marks.of(level).has(two) && picked.group().blocks().size() == 2,
                "joined again");
        helper.succeed();
    }

    private static long stored(ServerLevel level, BlockPos at) {
        return ((EnergyInterfaceBlockEntity) level.getBlockEntity(at)).stored();
    }

    private static void fed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel shipyard = level.getServer().getLevel(Content.SHIPYARD);
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 30, 0)), Direction.SOUTH);
        BlockPos port = helm.offset(1, 0, 0);
        level.setBlockAndUpdate(port, module("energy_interface", Direction.UP));
        // A hopper into a chest: it moves an item every 8 ticks for as long as the plot ticks.
        BlockPos chest = helm.offset(-1, 0, 0);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(chest.above(), Blocks.HOPPER.defaultBlockState());
        ((Container) level.getBlockEntity(chest.above())).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        // Standing by itself, an interface gives air holders what they draw.
        BlockPos beside = helm.offset(8, 0, 0);
        level.setBlockAndUpdate(beside, module("energy_interface", Direction.UP));
        level.setBlockAndUpdate(beside.above(), module("containment_shield", Direction.UP));
        check(helper, cable.push(level, beside, 50_000, true) == 50_000, "fed on the ground");

        check(helper, cable.push(level, port, 60_000, false) == 60_000, "offered");
        check(helper, stored(level, port) == 0, "what was not kept is gone: " + stored(level, port));
        check(helper, cable.push(level, port, 1_000_000, true) == EnergyInterfaceBlockEntity.CAPACITY, "filled");
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity ship = yard.entity(made.ship());
        // Where the interface and the chest wait in the shipyard: the plot of the ship, the helm at its origin.
        BlockPos plot = new BlockPos(made.ship() * 1024, 256, 0);
        BlockPos aboard = plot.offset(1, 0, 0);
        double height = ship.getY();
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    check(helper, stored(shipyard, aboard) == 0, "passed on to the ship");
                    check(helper, yard.status(made.ship()).energy() > 9_000, "stored: " + yard.status(made.ship()).energy());
                    check(helper, Math.abs(ship.getY() - height) < 1, "flies on it: " + (ship.getY() - height));
                    check(helper, stored(level, beside) < 50_000, "the shield drew on it");
                })
                // Well past the 300 ticks after which a dimension without players stops by itself.
                .thenIdle(460)
                .thenExecute(() -> {
                    int moved = ((Container) shipyard.getBlockEntity(plot.offset(-1, 0, 0))).getItem(0).getCount();
                    check(helper, moved > 50, "the plot kept ticking: " + moved);
                    check(helper, cable.push(shipyard, aboard, 700, true) == 700, "a cable aboard feeds it");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, stored(shipyard, aboard) < 700, "and the ship takes it: " + stored(shipyard, aboard));
                    check(helper, yard.disassemble(made.ship()).done(), "set down");
                    check(helper, stored(level, port) > 90_000, "what was stored comes down: " + stored(level, port));
                })
                .thenSucceed();
    }

    private static void stops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(2, 16, 2)), Direction.SOUTH);
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity ship = yard.entity(made.ship());
        Vec3[] at = new Vec3[1];
        helper.startSequence()
                .thenExecute(() -> yard.steer(made.ship(), new ShipWorld.Input(1, 0, 0, 0, false, false)))
                .thenIdle(30)
                .thenExecute(() -> {
                    yard.steer(made.ship(), ShipWorld.Input.NONE);
                    at[0] = ship.position();
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    check(helper, ship.position().distanceTo(at[0]) > 0.3, "it flies: " + ship.position().distanceTo(at[0]));
                    check(helper, yard.stop(made.ship()).equals("stop"), "braking");
                })
                .thenIdle(80)
                .thenExecute(() -> at[0] = ship.position())
                .thenIdle(10)
                .thenExecute(() -> check(helper, ship.position().distanceTo(at[0]) < 0.2,
                        "it stands: " + ship.position().distanceTo(at[0])))
                .thenSucceed();
    }

    /** Nothing drags there and no stabiliser is aboard: only the braking stops it. */
    private static void stopsInSpace(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(STAND_IN);
        BlockPos corner = new BlockPos(2400, 120, 2400);
        for (int x = (corner.getX() - 96) >> 4; x <= (corner.getX() + 96) >> 4; x++) {
            for (int z = (corner.getZ() - 96) >> 4; z <= (corner.getZ() + 96) >> 4; z++) {
                space.setChunkForced(x, z, true);
                space.getChunk(x, z);
            }
        }
        BlockPos helm = build(space, corner, Direction.SOUTH);
        Shipyard yard = Shipyard.of(space.getServer());
        Shipyard.Result made = assemble(yard, space, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity ship = yard.entity(made.ship());
        Vec3[] at = new Vec3[2];
        helper.startSequence()
                .thenExecute(() -> yard.steer(made.ship(), new ShipWorld.Input(1, 0, 0, 1, false, false)))
                .thenIdle(20)
                .thenExecute(() -> yard.steer(made.ship(), ShipWorld.Input.NONE))
                .thenIdle(10)
                .thenExecute(() -> at[0] = ship.position())
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, ship.position().distanceTo(at[0]) > 0.3, "it drifts on: "
                            + ship.position().distanceTo(at[0]));
                    check(helper, yard.stop(made.ship()).equals("stop"), "braking");
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    at[0] = ship.position();
                    at[1] = ship.toWorld(new Vec3(0, 0, 5), ship.position(), ship.turning()).subtract(ship.position());
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    Vec3 ahead = ship.toWorld(new Vec3(0, 0, 5), ship.position(), ship.turning()).subtract(ship.position());
                    check(helper, ship.position().distanceTo(at[0]) < 0.1, "it stands: "
                            + ship.position().distanceTo(at[0]));
                    check(helper, ahead.distanceTo(at[1]) < 0.1, "it does not turn: " + ahead.distanceTo(at[1]));
                })
                .thenSucceed();
    }

    private static void autopilot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos ground = helper.absolutePos(new BlockPos(2, 1, 2));
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                level.setBlockAndUpdate(ground.offset(x, 0, z), Blocks.STONE.defaultBlockState());
            }
        }
        BlockPos helm = build(level, ground.above(14), Direction.SOUTH);
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity ship = yard.entity(made.ship());
        ServerPlayer pilot = helper.makeMockServerPlayerInLevel();
        pilot.setGameMode(GameType.CREATIVE);
        pilot.teleportTo(helm.getX() + 0.5, helm.getY(), helm.getZ() - 0.5);
        check(helper, pilot.startRiding(ship), "the pilot sits");
        double[] height = new double[1];
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    height[0] = ship.getY();
                    check(helper, yard.cycle(made.ship()).equals("hold"), "holding");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    check(helper, Math.abs(ship.getY() - height[0]) < 1.5, "held the height: " + (ship.getY() - height[0]));
                    check(helper, yard.cycle(made.ship()).equals("land"), "landing");
                })
                .thenWaitUntil(() -> check(helper, yard.status(made.ship()).auto() == 0, "still landing at "
                        + (ship.getY() - ground.getY())))
                // The deck of the ship built here is under its helm.
                .thenExecute(() -> check(helper, ship.getY() - ground.getY() < 5, "down: " + (ship.getY() - ground.getY())))
                .thenSucceed();
    }

    private static void passesARise(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(2, 110, 2)), Direction.SOUTH);
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity ship = yard.entity(made.ship());
        for (int z = 0; z <= 160; z += 16) {
            BlockPos at = helm.offset(0, 0, z);
            level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
        }
        ServerPlayer pilot = helper.makeMockServerPlayerInLevel();
        pilot.setGameMode(GameType.CREATIVE);
        pilot.teleportTo(helm.getX() + 0.5, helm.getY(), helm.getZ() - 0.5);
        check(helper, pilot.startRiding(ship), "the pilot sits");
        double[] rise = new double[2];
        List<BlockPos> wall = new ArrayList<>();
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> pilot.setLastClientInput(new Input(true, false, false, false, false, false, false)))
                .thenIdle(20)
                .thenExecute(() -> {
                    pilot.setLastClientInput(Input.EMPTY);
                    check(helper, yard.cycle(made.ship()).equals("hold"), "holding");
                    rise[0] = ship.getY();
                    rise[1] = ship.getZ() + 40;
                    for (int x = -4; x <= 4; x++) {
                        for (int y = -6; y <= 1; y++) {
                            for (int z = 0; z < 12; z++) {
                                BlockPos at = BlockPos.containing(ship.getX() + x, ship.getY() + y, rise[1] + z);
                                level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
                                wall.add(at);
                            }
                        }
                    }
                })
                .thenWaitUntil(() -> check(helper, ship.getZ() > rise[1] + 20, "not past the rise, at "
                        + (ship.getZ() - rise[1]) + " " + (ship.getY() - rise[0])))
                .thenExecute(() -> {
                    check(helper, yard.status(made.ship()).lost() == 0, "lost " + yard.status(made.ship()).lost());
                    check(helper, yard.status(made.ship()).auto() == 1, "still holding");
                    pilot.setLastClientInput(new Input(false, true, false, false, false, false, false));
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    check(helper, yard.status(made.ship()).auto() == 0, "a key takes over");
                    pilot.setLastClientInput(Input.EMPTY);
                    wall.forEach(at -> level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState()));
                })
                .thenSucceed();
    }

    /** A ship called from far off is kept loaded on the way, with nobody aboard. */
    private static void comesWhenCalled(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(2, 150, 2)), Direction.SOUTH);
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        BlockPos there = helm.offset(0, -20, 180);
        for (int x = -10; x <= 10; x++) {
            for (int z = -16; z <= 10; z++) {
                level.setBlockAndUpdate(there.offset(x, -1, z), Blocks.STONE.defaultBlockState());
            }
        }
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        owner.setGameMode(GameType.CREATIVE);
        owner.teleportTo(there.getX() + 0.5, there.getY(), there.getZ() + 0.5);
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    check(helper, yard.recall(made.ship(), owner).equals("not_yours"), "a stranger cannot call it");
                    yard.claim(made.ship(), owner.getUUID());
                    check(helper, yard.recall(made.ship(), owner).equals("coming"), "it comes");
                })
                .thenWaitUntil(() -> check(helper, yard.status(made.ship()).auto() == 0, "still coming, at "
                        + yard.entity(made.ship()).position().subtract(Vec3.atCenterOf(there))))
                .thenExecute(() -> {
                    Vec3 from = yard.entity(made.ship()).position().subtract(Vec3.atCenterOf(there));
                    check(helper, Math.hypot(from.x, from.z) < 14 && from.y < 8, "beside who called: " + from);
                })
                .thenSucceed();
    }

    private static void takesOff(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos start = new BlockPos(2400, 100, 2400);
        for (int x = (start.getX() - 16) >> 4; x <= (start.getX() + 16) >> 4; x++) {
            for (int z = (start.getZ() - 16) >> 4; z <= (start.getZ() + 400) >> 4; z++) {
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
            }
        }
        for (int x = -6; x <= 6; x++) {
            for (int z = -8; z <= 380; z++) {
                level.setBlockAndUpdate(start.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < 3; y++) {
                    level.setBlockAndUpdate(start.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        // A body of five, wings across the middle and a tail. A block above the runway, or the two would be one build.
        for (int z = -2; z <= 2; z++) {
            level.setBlockAndUpdate(start.offset(0, 1, z), Blocks.OAK_PLANKS.defaultBlockState());
        }
        for (int x = -3; x <= 3; x++) {
            level.setBlockAndUpdate(start.offset(x, 1, 0), Blocks.OAK_PLANKS.defaultBlockState());
        }
        BlockPos helm = start.above(2);
        level.setBlockAndUpdate(helm, module("helm", Direction.SOUTH));
        level.setBlockAndUpdate(helm.offset(0, 0, 1), module("creative_energy_source", Direction.UP));
        level.setBlockAndUpdate(helm.offset(0, 0, -2), module("engine", Direction.SOUTH));
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity plane = yard.entity(made.ship());
        double[] from = {plane.getY(), plane.getZ()};
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> yard.steer(made.ship(), new ShipWorld.Input(1, 0, 1, 0, false, false)))
                .thenIdle(200)
                .thenExecute(() -> check(helper, plane.getY() > from[0] + 3,
                        "it took off: rose " + (plane.getY() - from[0]) + ", ran " + (plane.getZ() - from[1])))
                .thenSucceed();
    }

    private static void travels(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel space = level.getServer().getLevel(STAND_IN);
        check(helper, space != null, "the server has the stand-in for space");
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 40, 0)), Direction.SOUTH);
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ServerPlayer pilot = helper.makeMockServerPlayerInLevel();
        pilot.setGameMode(GameType.CREATIVE);
        pilot.teleportTo(helm.getX() + 0.5, helm.getY(), helm.getZ() - 0.5);
        check(helper, pilot.startRiding(yard.entity(made.ship())), "the pilot sits");
        helper.onEachTick(() -> {
            if (!pilot.isRemoved()) {
                pilot.level().getChunkSource().move(pilot);
            }
        });
        Vec3 there = new Vec3(helm.getX() + 100.5, 200, helm.getZ() + 0.5);
        // Somebody who only stands on the deck comes along.
        ServerPlayer passenger = helper.makeMockServerPlayerInLevel();
        passenger.setGameMode(GameType.CREATIVE);
        passenger.teleportTo(helm.getX() - 0.5, helm.getY(), helm.getZ() + 1.5);
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    check(helper, ShipApi.isAboard(pilot) && ShipApi.steers(pilot), "aboard and steering");
                    check(helper, ShipApi.isAboard(passenger) && !ShipApi.steers(passenger), "the other one stands");
                    yard.allow(new SpeedLimits.Profile(0, 0, Long.MAX_VALUE));
                    check(helper, !ShipApi.move(pilot, space, there), "too little energy to leave");
                    yard.allow(null);
                })
                .thenIdle(105)
                .thenExecute(() -> {
                    check(helper, ShipApi.move(pilot, space, there), "moved");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    ShipEntity ship = yard.entity(made.ship());
                    check(helper, ship != null && ship.level() == space, "the ship is in space: " + ship);
                    check(helper, pilot.level() == space, "and the pilot with it: " + pilot.level().dimension());
                    check(helper, pilot.getVehicle() == ship, "at the helm: " + pilot.getVehicle());
                    check(helper, Math.abs(pilot.getX() - there.x) < 2 && Math.abs(pilot.getY() - there.y) < 3,
                            "where asked: " + pilot.position());
                    ShipWorld.State state = yard.state(made.ship());
                    check(helper, Math.abs(state.pose().vy()) < 0.2, "it does not fall: " + state.pose());
                    check(helper, passenger.level() == space && ShipApi.isAboard(passenger),
                            "the passenger is left behind: " + passenger.level().dimension() + passenger.position());
                    // Something stands where it would arrive: it comes out higher.
                    for (int x = -2; x <= 2; x++) {
                        for (int z = -3; z <= 3; z++) {
                            level.setBlockAndUpdate(helm.offset(x, 2, z), Blocks.STONE.defaultBlockState());
                        }
                    }
                    check(helper, ShipApi.move(pilot, level, Vec3.atCenterOf(helm).add(0, 2, 0)), "moved back");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    ShipEntity back = yard.entity(made.ship());
                    check(helper, back != null && back.level() == level, "the ship is back: " + back);
                    check(helper, pilot.getVehicle() == back, "with the pilot at the helm");
                    check(helper, pilot.getY() > helm.getY() + 6, "above what was there: " + pilot.position());
                    check(helper, passenger.level() == level && ShipApi.isAboard(passenger), "and the passenger");
                    passenger.discard();
                    pilot.stopRiding();
                    pilot.discard();
                })
                .thenSucceed();
    }

    /** A ship with a cannon fires at a shielded ship ahead of it, then at a wall. */
    private static void combat(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 80, 0)), Direction.SOUTH);
        // On the middle line, so that its recoil does not turn the ship off its aim.
        level.setBlockAndUpdate(helm.above(), module("cannon", Direction.SOUTH));
        BlockPos other = build(level, helm.below().offset(0, 0, 20), Direction.SOUTH);
        level.setBlockAndUpdate(other.offset(0, 0, -2), BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("energy_shield")).defaultBlockState());
        // Something for the shot to meet, in line with the cannon.
        level.setBlockAndUpdate(other.offset(0, 1, -2), Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(helm.above().west(), BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("ammunition_store")).defaultBlockState());
        AmmoStoreBlockEntity store = (AmmoStoreBlockEntity) level.getBlockEntity(helm.above().west());
        ItemStack rockets = new ItemStack(Items.FIREWORK_ROCKET, 64);
        rockets.set(DataComponents.FIREWORKS, new Fireworks(1, List.of()));
        store.setItem(0, rockets);
        store.setItem(1, new ItemStack(Items.FIREWORK_ROCKET, 64));
        // Shots are entities of the game: they fly only where the world ticks them, as it does around players.
        for (int x = -16; x <= 16; x += 16) {
            for (int z = -16; z <= 48; z += 16) {
                BlockPos at = helm.offset(x, 0, z);
                level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
            }
        }
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result first = assemble(yard, level, helm);
        check(helper, first.done(), "assembled: " + first.message().getString());
        Shipyard.Result second = assemble(yard, level, other);
        check(helper, second.done(), "assembled: " + second.message().getString());
        int blocks = yard.entity(second.ship()).parts().size();
        ShipWorld.Input fire = new ShipWorld.Input(0, 0, 0, 0, true, false);
        helper.startSequence()
                // The shield charges first.
                .thenIdle(420)
                .thenExecute(() -> yard.steer(first.ship(), fire))
                // A fireball takes its time over twenty blocks.
                .thenIdle(60)
                .thenExecute(() -> {
                    check(helper, yard.state(second.ship()).shield() < 100, "the shield was hit: "
                            + yard.state(second.ship()).shield());
                    check(helper, yard.entity(second.ship()).parts().size() == blocks, "and held");
                })
                .thenIdle(370)
                .thenExecute(() -> {
                    yard.steer(first.ship(), ShipWorld.Input.NONE);
                    check(helper, yard.entity(second.ship()).parts().size() < blocks, "a spent shield lets through: "
                            + yard.state(second.ship()).shield());
                    check(helper, yard.entity(first.ship()).parts().size() > 15, "the shooter is whole");
                })
                .thenIdle(5)
                .thenSucceed();
    }

    /** A hull of thousands of blocks, of blackstone and planks, with the heavy modules such a ship takes. */
    private static void big(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = new BlockPos(600, 120, 600);
        for (int x = (corner.getX() - 48) >> 4; x <= (corner.getX() + 80) >> 4; x++) {
            for (int z = (corner.getZ() - 48) >> 4; z <= (corner.getZ() + 144) >> 4; z++) {
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
            }
        }
        int wide = 31;
        int high = 15;
        int length = 61;
        for (int x = 0; x < wide; x++) {
            for (int y = 0; y < high; y++) {
                for (int z = 0; z < length; z++) {
                    if (x == 0 || y == 0 || z == 0 || x == wide - 1 || y == high - 1 || z == length - 1) {
                        level.setBlock(corner.offset(x, y, z), y == 0 ? Blocks.BLACKSTONE.defaultBlockState()
                                : Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        BlockPos helm = corner.offset(15, 1, 30);
        level.setBlockAndUpdate(helm, module("helm", Direction.SOUTH));
        level.setBlockAndUpdate(helm.offset(2, 0, 0), module("creative_energy_source", Direction.UP));
        level.setBlockAndUpdate(helm.offset(-5, 0, 0), module("heavy_gyroscope", Direction.UP));
        for (int x : new int[] {-3, -1, 1, 3}) {
            level.setBlockAndUpdate(helm.offset(x, 0, 0), module("heavy_engine", Direction.UP));
        }
        level.setBlockAndUpdate(helm.offset(0, 0, -20), module("heavy_engine", Direction.SOUTH));
        Shipyard yard = Shipyard.of(level.getServer());
        long before = System.nanoTime();
        Shipyard.Result made = assemble(yard, level, helm);
        long assembled = System.nanoTime() - before;
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity ship = yard.entity(made.ship());
        int blocks = ship.parts().size();
        check(helper, blocks > 6000, "the whole hull: " + blocks);
        check(helper, level.getBlockState(corner).isAir(), "the blackstone came along");
        double[] start = {ship.getX(), ship.getY(), ship.getZ()};
        long[] ticked = new long[2];
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    check(helper, Math.abs(ship.getY() - start[1]) < 0.5, "it holds its height: " + ship.position());
                    yard.steer(made.ship(), new ShipWorld.Input(1, 0, 0, 0, false, false));
                    ticked[0] = System.nanoTime();
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    ticked[1] = System.nanoTime();
                    check(helper, ship.getZ() - start[2] > 3, "it flew ahead: " + ship.position());
                    yard.steer(made.ship(), ShipWorld.Input.NONE);
                })
                .thenIdle(200)
                .thenExecute(() -> {
                    Shipyard.Result down = yard.disassemble(made.ship());
                    check(helper, down.done(), "set down: " + down.message().getString() + " at "
                            + yard.state(made.ship()));
                    System.out.println("BIG SHIP " + blocks + " blocks, assembled in " + assembled / 1_000_000
                            + " ms, 100 ticks in " + (ticked[1] - ticked[0]) / 1_000_000 + " ms");
                })
                .thenSucceed();
    }

    /** A player with this profile, as if they had just joined the server. */
    private static ServerPlayer join(ServerLevel level, GameProfile profile) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }

    private static void comesBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos helm = build(level, helper.absolutePos(new BlockPos(0, 40, 0)), Direction.SOUTH);
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity ship = yard.entity(made.ship());
        GameProfile walker = new GameProfile(UUID.randomUUID(), "walker");
        GameProfile sitter = new GameProfile(UUID.randomUUID(), "sitter");
        ServerPlayer[] players = new ServerPlayer[2];
        players[0] = join(level, walker);
        players[1] = join(level, sitter);
        players[0].teleportTo(helm.getX() + 0.5, helm.getY(), helm.getZ() - 1.5);
        players[1].teleportTo(helm.getX() + 0.5, helm.getY(), helm.getZ() - 0.5);
        check(helper, players[1].startRiding(ship), "the second one sits");
        Vec3[] left = new Vec3[2];
        // How near the walker has come to their old place, seen from the ship: where the server puts them.
        double[] near = {Double.MAX_VALUE};
        // No client moves them, so their chunks have to be told where they are.
        helper.onEachTick(() -> {
            ShipEntity flying = yard.entity(made.ship());
            if (flying != null && left[0] != null && !players[0].isRemoved()) {
                near[0] = Math.min(near[0], flying.toShip(players[0].position()).distanceTo(left[0]));
            }
            for (ServerPlayer player : players) {
                if (!player.isRemoved()) {
                    player.level().getChunkSource().move(player);
                }
            }
        });
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    left[0] = ship.toShip(players[0].position());
                    left[1] = ship.position();
                    level.getServer().getPlayerList().remove(players[0]);
                    level.getServer().getPlayerList().remove(players[1]);
                    yard.steer(made.ship(), new ShipWorld.Input(1, 0, 0, 0, false, false));
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    yard.steer(made.ship(), ShipWorld.Input.NONE);
                    check(helper, yard.entity(made.ship()).position().distanceTo(left[1]) > 2,
                            "it flew on: " + yard.entity(made.ship()).position().subtract(left[1]));
                })
                // Nobody carries a player here as their client would, so the ship has to have stopped.
                .thenIdle(200)
                .thenExecute(() -> {
                    near[0] = Double.MAX_VALUE;
                    players[0] = join(level, walker);
                    players[1] = join(level, sitter);
                })
                // The server seats them three seconds after the ship is there.
                .thenIdle(100)
                .thenExecute(() -> {
                    ShipEntity now = yard.entity(made.ship());
                    check(helper, now != null, "the ship woke for them; they are at " + players[0].position()
                            + ", it is " + yard.state(made.ship()));
                    check(helper, near[0] < 0.6, "on the deck where they were: " + near[0] + " off");
                    check(helper, players[1].getVehicle() == now, "back at the helm: " + players[1].getVehicle());
                    level.getServer().getPlayerList().remove(players[0]);
                    yard.hit(made.ship(), BlockPos.ZERO);
                    players[0] = join(level, walker);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    check(helper, players[0].position().distanceTo(Vec3.atCenterOf(helm)) > 20,
                            "the ship is gone, so they are where they would respawn: " + players[0].position());
                    level.getServer().getPlayerList().remove(players[0]);
                    level.getServer().getPlayerList().remove(players[1]);
                })
                .thenSucceed();
    }

    @SuppressWarnings("removal")
    private static void lands(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // A floor to land on, a few blocks under the ship.
        BlockPos floor = helper.absolutePos(new BlockPos(0, 60, 0));
        for (int x = -5; x <= 5; x++) {
            for (int z = -6; z <= 6; z++) {
                level.setBlock(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        BlockPos helm = build(level, floor.above(6), Direction.SOUTH);
        Shipyard yard = Shipyard.of(level.getServer());
        Shipyard.Result made = assemble(yard, level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        ShipEntity ship = yard.entity(made.ship());
        ServerPlayer pilot = helper.makeMockServerPlayerInLevel();
        pilot.teleportTo(helm.getX() + 0.5, helm.getY(), helm.getZ() - 0.5);
        check(helper, pilot.startRiding(ship), "the pilot sits");
        helper.onEachTick(() -> {
            if (!pilot.isRemoved()) {
                level.getChunkSource().move(pilot);
            }
        });
        // The deck is one below the helm, so the helm comes to rest two above the floor.
        double rest = floor.getY() + 2;
        double[] height = new double[2];
        helper.startSequence()
                .thenExecute(() -> pilot.setLastClientInput(
                        new Input(false, false, false, false, false, false, true)))
                .thenIdle(100)
                .thenExecute(() -> {
                    check(helper, Math.abs(ship.getY() - rest) < 0.15, "it came down to the floor: " + ship.getY());
                    height[0] = height[1] = ship.getY();
                    helper.onEachTick(() -> {
                        height[0] = Math.min(height[0], ship.getY());
                        height[1] = Math.max(height[1], ship.getY());
                    });
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    check(helper, height[1] - height[0] < 0.05, "it rests still: " + height[0] + " to " + height[1]);
                    pilot.setLastClientInput(Input.EMPTY);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    pilot.stopRiding();
                    Shipyard.Result down = yard.disassemble(made.ship());
                    check(helper, down.done(), "set down: " + down.message().getString() + " " + ship.getY());
                    pilot.discard();
                })
                .thenSucceed();
    }
}
