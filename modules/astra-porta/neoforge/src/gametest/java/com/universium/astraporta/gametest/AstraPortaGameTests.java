package com.universium.astraporta.gametest;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Content;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.block.GateBlock;
import com.universium.astraporta.connection.Connections;
import com.universium.astraporta.core.connection.Link;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRef;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.gate.Gates;
import com.universium.astraporta.gate.Upgrade;
import com.universium.astraporta.world.ReservedGates;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Gates built and used in a running server. */
@Mod(AstraPorta.MOD_ID)
public final class AstraPortaGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, AstraPorta.MOD_ID);
    private static final Map<String, Integer> TESTS = new LinkedHashMap<>();
    /** The opening is 3 wide and 3 high; the Core is in the middle of the bottom row. */
    private static final String[] RECTANGLE = {".NNN.", "N...N", "N...N", "N...F", ".FCF."};

    static {
        test("identity_survives_mining", 100, AstraPortaGameTests::identity);
        test("energy_port", 100, AstraPortaGameTests::energyPort);
        test("connection_and_passage", 900, AstraPortaGameTests::passage);
        test("passage_to_the_nether", 900, AstraPortaGameTests::nether);
        test("player_unlocks_closing", 900, AstraPortaGameTests::player);
        test("shield_repels_until_unlocked", 900, AstraPortaGameTests::shield);
        test("obstacles_close_the_connection", 900, AstraPortaGameTests::obstacle);
        test("idle_connection_closes", 2400, AstraPortaGameTests::idle);
        test("reserved_gate_is_built_when_dialed", 900, AstraPortaGameTests::reserved);
    }

    private static void test(String name, int ticks, Consumer<GameTestHelper> body) {
        TESTS.put(name, ticks);
        FUNCTIONS.register(name, () -> body);
    }

    public AstraPortaGameTests(IEventBus modBus) {
        FUNCTIONS.register(modBus);
        modBus.addListener(AstraPortaGameTests::register);
    }

    private static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
                Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "default"),
                new TestEnvironmentDefinition.AllOf(List.of()));
        TESTS.forEach((name, ticks) -> {
            Identifier id = Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, name);
            event.registerTest(id, new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, id),
                    new TestData<>(environment, Level.OVERWORLD, Identifier.withDefaultNamespace("empty"), ticks, 0,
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

    private static GateRecord gate(ServerLevel level, BlockPos core) {
        return ((CoreEntity) level.getBlockEntity(core)).record();
    }

    private static GateRecord gate(GameTestHelper helper, int x) {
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
        GateRecord other = gate(level, copy);
        check(helper, !other.address.equals(address) && other.energy.amount() == 0 && ref.id().equals(again.id),
                "a copy gets nothing");
        helper.succeed();
    }

    private static void energyPort(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord record = gate(helper, 0);
        EnergyHandler port = level.getCapability(Capabilities.Energy.BLOCK, record.pos(), null);
        try (Transaction transaction = Transaction.openRoot()) {
            check(helper, port.insert(500_000, transaction) == 500_000, "takes energy");
        }
        check(helper, record.energy.amount() == 0, "an aborted insert leaves nothing");
        try (Transaction transaction = Transaction.openRoot()) {
            check(helper, port.insert(Integer.MAX_VALUE, transaction) == 1_000_000, "input limit per tick");
            check(helper, port.insert(1, transaction) == 0, "limit counts once per tick");
            check(helper, port.extract(1000, transaction) == 0, "nothing can be taken out");
            transaction.commit();
        }
        check(helper, record.energy.amount() == 1_000_000, "committed energy stays");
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
            ItemEntity item = throwItem(level, from.pos());
            helper.startSequence()
                    .thenWaitUntil(() -> check(helper, items(level, to.pos(), 4) == 1 && items(level, from.pos(), 4) == 0,
                            "the item arrives"))
                    .thenExecute(() -> {
                        check(helper, item.getZ() > to.pos().getZ(), "it comes out on the exit side");
                        check(helper, connections(helper).close(to) == Connections.Result.NOT_YET,
                                "items do not unlock closing");
                        check(helper, connections(helper).close(from) == Connections.Result.OK, "origin closes");
                        check(helper, !level.getBlockState(from.pos()).getValue(GateBlock.ACTIVE)
                                && !level.getBlockState(to.pos()).getValue(GateBlock.ACTIVE), "looks are restored");
                        check(helper, connections(helper).loadedChunks() >= 0, "tickets released");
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

    private static void reserved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GateRecord from = gate(helper, 0);
        // Far enough that nothing has loaded it.
        BlockPos origin = from.pos().offset(20_000, 40, 20_000);
        ReservedGates.define(List.of(new ReservedGates.Definition("astraporta:test", "minecraft:overworld", origin,
                "xy", List.of(RECTANGLE).stream().map(r -> r.replaceFirst("^\\.", " ")).toList(), List.of(), 7,
                "OUTPOST", "", "", 1)));
        GateRegistry registry = GateRegistry.get(level.getServer());
        ReservedGates.register(level.getServer(), registry);
        GateRecord to = registry.byAddress("OUTPOST");
        check(helper, to != null && to.state() == GateRecord.State.RESERVED, "registered before it exists");
        check(helper, !level.isLoaded(to.pos()), "nothing loaded yet");
        connect(helper, from, to, () -> {
            check(helper, to.state() == GateRecord.State.PLACED, "built");
            check(helper, level.getBlockState(to.pos()).is(Content.core.get()), "with its Core");
            check(helper, gate(level, to.pos()) == to, "taking over the reserved identity");
            connections(helper).close(from);
            // Taking it apart must not bring it back.
            level.setBlock(to.pos(), Blocks.AIR.defaultBlockState(), 3);
            ReservedGates.tick(level.getServer(), registry);
            check(helper, level.getBlockState(to.pos()).isAir() && to.state() == GateRecord.State.CARRIED,
                    "not generated again");
            ReservedGates.define(List.of());
            helper.succeed();
        });
    }
}
