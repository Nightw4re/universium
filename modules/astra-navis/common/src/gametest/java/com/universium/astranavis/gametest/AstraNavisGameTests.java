package com.universium.astranavis.gametest;

import com.universium.astranavis.Content;
import com.universium.astranavis.block.ModuleBlock;
import com.universium.astranavis.core.ShipWorld;
import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.Shipyard;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
    private static final Map<String, Consumer<GameTestHelper>> BODIES = new LinkedHashMap<>();

    static {
        BODIES.put("a_ship_keeps_what_is_in_it", AstraNavisGameTests::keeps);
        BODIES.put("a_pilot_flies_and_sets_down", AstraNavisGameTests::flies);
        BODIES.put("what_cannot_be_a_ship_is_left_alone", AstraNavisGameTests::refused);
    }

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
                    new TestData<>(environment, Level.OVERWORLD, Identifier.withDefaultNamespace("empty"), 600, 0,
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
        level.setBlockAndUpdate(helm.offset(new BlockPos(1, 0, 0).rotate(turn)), module("reactor", Direction.UP));
        level.setBlockAndUpdate(helm.offset(new BlockPos(-1, 0, 0).rotate(turn)), module("lift", Direction.UP));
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
        Shipyard.Result made = yard.assemble(level, helm);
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
        Shipyard.Result made = yard.assemble(level, helm);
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
                    check(helper, level.getBlockState(now.below()).is(Blocks.OAK_PLANKS), "on its deck");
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
        check(helper, !yard.assemble(level, helm).done(), "two helms");
        check(helper, level.getBlockState(helm).is(block("helm")), "the blocks stay");
        level.setBlockAndUpdate(helm.offset(0, 0, -1), Blocks.AIR.defaultBlockState());
        Shipyard.Result made = yard.assemble(level, helm);
        check(helper, made.done(), "assembled: " + made.message().getString());
        level.setBlockAndUpdate(helm, Blocks.OBSIDIAN.defaultBlockState());
        check(helper, !yard.disassemble(made.ship()).done(), "no room where the helm was");
        level.setBlockAndUpdate(helm, Blocks.AIR.defaultBlockState());
        helper.succeed();
    }
}
