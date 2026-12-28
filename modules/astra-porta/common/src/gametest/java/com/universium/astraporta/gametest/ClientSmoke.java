package com.universium.astraporta.gametest;

import java.util.function.Predicate;
import com.universium.astraporta.client.GateRenderer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.HolderSet;
import net.minecraft.client.gui.components.EditBox;
import com.universium.astraporta.ui.GateControl;
import com.universium.astraporta.ui.GateActionPayload;
import com.universium.astraporta.gate.Gates;
import com.universium.astraporta.gate.Upgrade;
import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Content;
import com.universium.astrafabrica.camo.Camouflage;
import com.universium.astraporta.block.CamoEntity;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.block.GateBlock;
import com.universium.astraporta.connection.Connections;
import com.universium.astraporta.core.connection.Link;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRegistry;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Plays the client once, without anyone looking: a new world, two gates, the screens, a connection, leaving and coming
 * back. It only writes to the log. Runs with the system property {@code astraporta.smoke}.
 */
public final class ClientSmoke {
    private int consoleStep;
    private static final String[] GATE = {".NNN.", "N...N", "N...N", "N...F", ".FCF."};
    private final String world = "smoke-" + UUID.randomUUID().toString().substring(0, 8);
    private int step;
    private int wait = 100;
    private int patience = 2400;
    private BlockPos core = BlockPos.ZERO;
    private BlockPos far = BlockPos.ZERO;
    private String typed = "";
    private String before = "";
    private long energyBefore;
    private int viewStep;

    private final Predicate<String> loaded;

    public ClientSmoke(Predicate<String> loaded) {
        this.loaded = loaded;
    }

    /** To be run at the end of every client tick. */
    public void tick(Minecraft minecraft) {
        if (step < 0) {
            return;
        }
        if (--patience < 0) {
            finish(minecraft, "FAILED: stuck at step " + step);
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        try {
            run(minecraft);
        } catch (Throwable e) {
            AstraPorta.LOGGER.error("Smoke step " + step, e);
            finish(minecraft, "FAILED: " + e);
        }
    }

    private void next(int pause) {
        AstraPorta.LOGGER.info("Smoke: step {} done", step);
        step++;
        wait = pause;
        patience = 2400;
    }

    private void finish(Minecraft minecraft, String result) {
        step = -1;
        AstraPorta.LOGGER.info("SMOKE {}", result);
        minecraft.stop();
    }

    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new IllegalStateException(what);
        }
    }

    private static boolean playing(Minecraft minecraft) {
        return minecraft.player != null && minecraft.level != null && minecraft.getSingleplayerServer() != null;
    }

    private static void onServer(Minecraft minecraft, Runnable action) {
        MinecraftServer server = minecraft.getSingleplayerServer();
        server.submit(action).join();
    }

    private static ServerPlayer player(Minecraft minecraft) {
        return minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID());
    }

    private static String screen(Minecraft minecraft) {
        var screen = minecraft.gui.screen();
        return screen == null ? "none" : screen.getClass().getSimpleName();
    }

    private void run(Minecraft minecraft) {
        switch (step) {
            case 0 -> {
                minecraft.options.pauseOnLostFocus = false;
                // Nobody listens to the test.
                minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
                LevelSettings settings = new LevelSettings(world, GameType.CREATIVE,
                        LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
                minecraft.createWorldOpenFlows().createFreshLevel(world, settings, new WorldOptions(1, false, false),
                        WorldPresets::createTestWorldDimensions, minecraft.gui.screen());
                next(100);
            }
            case 1 -> {
                if (!playing(minecraft) || minecraft.gui.screen() != null) {
                    return;
                }
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    ServerLevel level = player.level();
                    BlockPos base = player.blockPosition().offset(0, 0, 8);
                    core = build(level, base);
                    far = build(level, base.offset(20, 0, 0));
                    // One frame block that looks like something else.
                    ((CamoEntity) level.getBlockEntity(core.offset(1, 0, 0))).look(false,
                            Blocks.OAK_PLANKS.defaultBlockState());
                    // The Core too: its block entity has to go on drawing the surface.
                    ((CamoEntity) level.getBlockEntity(core)).look(false, Blocks.STONE.defaultBlockState());
                    player.teleportTo(core.getX() + 0.5, core.getY() + 1, core.getZ() - 2.5);
                });
                next(60);
            }
            case 2 -> {
                minecraft.player.setYRot(0);
                minecraft.player.setXRot(15);
                minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(core), Direction.NORTH, core, false));
                next(60);
            }
            case 3 -> {
                check(screen(minecraft).equals("CoreScreen"), "the Core opens its screen, got " + screen(minecraft));
                minecraft.gui.setScreen(null);
                onServer(minecraft, () -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND,
                        new ItemStack(BuiltInRegistries.ITEM.getValue(
                                Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "portal_tablet")))));
                next(20);
            }
            case 4 -> {
                minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
                next(60);
            }
            case 5 -> {
                check(screen(minecraft).equals("TabletScreen"), "the tablet opens its screen, got " + screen(minecraft));
                minecraft.gui.setScreen(null);
                // Astra Fabrica draws it: its client must have been told of the block.
                BlockPos disguised = core.offset(1, 0, 0);
                check(Camouflage.drawn(disguised, minecraft.level.getBlockState(disguised)).is(Blocks.OAK_PLANKS),
                        "the borrowed look is drawn");
                check(Camouflage.drawn(core, minecraft.level.getBlockState(core)).is(Blocks.STONE),
                        "the Core borrows a look as well");
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    GateRecord from = record(player.level(), core);
                    from.access.owner(player.getUUID());
                    from.energy.add(40_000_000);
                    from.changed();
                    player.setItemInHand(InteractionHand.MAIN_HAND,
                            new ItemStack(Content.upgrades.get(Upgrade.CAPACITOR_BASIC).get()));
                });
                next(20);
            }
            case 6 -> {
                useCore(minecraft);
                next(40);
            }
            case 7 -> {
                minecraft.gui.setScreen(null);
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    GateRecord from = record(player.level(), core);
                    check(from.count(Upgrade.CAPACITOR_BASIC) == 1, "the capacitor went in by use");
                    GateControl.act(player, new GateActionPayload(GateControl.Source.CORE.ordinal(), core,
                            from.address, "create_key", "smoke"));
                    check(from.keys.keys().containsKey("smoke"), "a key was made");
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                });
                next(20);
            }
            case 8 -> {
                useCore(minecraft);
                next(40);
            }
            case 9 -> {
                // Dialing is done at a console next to the gate.
                BlockPos panel = core.offset(1, 0, -3);
                if (consoleStep == 0) {
                    check(screen(minecraft).equals("CoreScreen"), "the Core screen is open, got " + screen(minecraft));
                    minecraft.gui.setScreen(null);
                    onServer(minecraft, () -> player(minecraft).level().setBlock(panel,
                            Content.console.get().defaultBlockState(), 3));
                    consoleStep = 1;
                    wait = 20;
                    return;
                }
                if (consoleStep == 1) {
                    minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(panel), Direction.NORTH, panel, false));
                    consoleStep = 2;
                    wait = 40;
                    return;
                }
                check(screen(minecraft).equals("ConsoleScreen"), "the console opens, got " + screen(minecraft));
                String[] address = {""};
                onServer(minecraft, () -> address[0] = record(player(minecraft).level(), far).address);
                typed = address[0];
                addressBox(minecraft).setValue(typed);
                // Long enough for the screen to refresh twice.
                next(50);
            }
            case 10 -> {
                check(addressBox(minecraft).getValue().equals(typed), "a refresh keeps what was typed");
                Component dial = Component.translatable("astraporta.screen.dial");
                SmokeInput.press(minecraft.gui.screen().children().stream()
                        .filter(c -> c instanceof Button b && b.getMessage().equals(dial))
                        .map(c -> (Button) c).findFirst().orElseThrow());
                next(40);
            }
            case 11 -> {
                if (outgoing(minecraft)) {
                    minecraft.gui.setScreen(null);
                    next(40);
                }
            }
            case 12 -> {
                // Walk and hop into the opening, which starts one block up.
                minecraft.player.setYRot(0);
                minecraft.player.setXRot(0);
                if (Math.abs(minecraft.player.getX() - (far.getX() + 0.5)) < 4) {
                    minecraft.options.keyUp.setDown(false);
                    minecraft.options.keyJump.setDown(false);
                    next(40);
                } else {
                    minecraft.options.keyUp.setDown(true);
                    minecraft.options.keyJump.setDown(true);
                }
            }
            case 13 -> {
                onServer(minecraft, () -> check(Math.abs(player(minecraft).getX() - (far.getX() + 0.5)) < 6,
                        "the server has the player at the far gate"));
                check(Math.abs(minecraft.player.getX() - (far.getX() + 0.5)) < 6, "the client agrees");
                check(GateRenderer.waterDrawn > 0, "the water surface was drawn");
                onServer(minecraft, () -> before = saved(player(minecraft).level()));
                energyBefore = energy(minecraft);
                minecraft.disconnectFromWorld(Component.literal("smoke"));
                next(60);
            }
            case 14 -> {
                if (minecraft.level != null || minecraft.getSingleplayerServer() != null) {
                    return;
                }
                minecraft.createWorldOpenFlows().openWorld(world, () -> finish(minecraft, "FAILED: not reopened"));
                next(100);
            }
            case 15 -> {
                if (skippedBackup(minecraft) || !playing(minecraft) || minecraft.gui.screen() != null) {
                    return;
                }
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    check(!player.level().getBlockState(core).getValue(GateBlock.ACTIVE)
                            && !player.level().getBlockState(far).getValue(GateBlock.ACTIVE), "the gates are dark");
                    MinecraftServer server = minecraft.getSingleplayerServer();
                    check(GateRegistry.get(server).connections(server)
                            .session(record(player.level(), core).id) == null, "no connection");
                    String after = saved(player.level());
                    check(after.equals(before), "saved data: " + before + " became " + after);
                    player.teleportTo(core.getX() + 0.5, core.getY() + 1, core.getZ() - 2.5);
                });
                long energy = energy(minecraft);
                check(energy <= energyBefore && energy > energyBefore / 2,
                        "energy " + energyBefore + " became " + energy);
                next(40);
            }
            case 16 -> {
                useCore(minecraft);
                next(40);
            }
            case 17 -> {
                if (viewStep == 0) {
                    check(screen(minecraft).equals("CoreScreen"),
                            "it answers after the restart, got " + screen(minecraft));
                    minecraft.gui.setScreen(null);
                }
                // The view through a gate needs a second dimension and the library that draws it.
                if ((loaded.test("ipreforged") || loaded.test("immersive_portals")) && !viewed(minecraft)) {
                    return;
                }
                minecraft.disconnectFromWorld(Component.literal("smoke"));
                next(60);
            }
            case 18 -> {
                if (minecraft.level != null || minecraft.getSingleplayerServer() != null) {
                    return;
                }
                LevelSettings settings = new LevelSettings(world + "-ruin", GameType.CREATIVE,
                        LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
                minecraft.createWorldOpenFlows().createFreshLevel(world + "-ruin", settings,
                        new WorldOptions(1, true, false), WorldPresets::createNormalWorldDimensions,
                        minecraft.gui.screen());
                next(100);
            }
            default -> {
                if (!playing(minecraft) || minecraft.gui.screen() != null) {
                    return;
                }
                onServer(minecraft, () -> {
                    MinecraftServer server = minecraft.getSingleplayerServer();
                    BlockPos from = player(minecraft).blockPosition();
                    naturalRuin(server.getLevel(Level.OVERWORLD), from, "ruined_gate");
                    naturalRuin(server.getLevel(Level.NETHER), from, "nether_gate");
                    // The outer islands begin far from the middle.
                    naturalRuin(server.getLevel(Level.END), new BlockPos(2000, 64, 2000), "end_gate");
                });
                finish(minecraft, "PASSED");
            }
        }
    }

    /** The namespaces of the entities that either view library makes. */
    static final String VIEWS = "ipreforged|immersive_portals";

    /** Opens a gate into the Nether, lets the client draw its view for a while and closes it again. */
    private boolean viewed(Minecraft minecraft) {
        wait = 20;
        switch (viewStep) {
            case 0 -> onServer(minecraft, () -> {
                ServerPlayer player = player(minecraft);
                ServerLevel level = player.level();
                ServerLevel nether = level.getServer().getLevel(Level.NETHER);
                BlockPos corner = new BlockPos(core.getX(), 80, core.getZ());
                nether.getChunk(corner);
                nether.getChunk(corner.offset(5, 0, 0));
                GateRecord to = record(nether, build(nether, corner));
                GateRecord from = record(level, core);
                from.insert(com.universium.astraporta.gate.Upgrade.VISION);
                from.energy.add(40_000_000);
                player.teleportTo(core.getX() + 0.5, core.getY() + 1, core.getZ() - 2.5);
                check(GateRegistry.get(level.getServer()).connections(level.getServer())
                        .dial(from, to.address, null) == Connections.Result.OK, "dialing the Nether");
            });
            case 1 -> {
                minecraft.player.setYRot(0);
                minecraft.player.setXRot(0);
                if (!outgoing(minecraft)) {
                    return false;
                }
                // Long enough for the portals to arrive and be drawn.
                wait = 100;
            }
            case 2 -> {
                check(views(minecraft) == 2, "the client has the two faces of the view, got " + views(minecraft));
                onServer(minecraft, () -> {
                    MinecraftServer server = minecraft.getSingleplayerServer();
                    GateRegistry.get(server).connections(server).close(record(player(minecraft).level(), core));
                });
            }
            default -> {
                check(views(minecraft) == 0, "the view goes with the connection, got " + views(minecraft));
                AstraPorta.LOGGER.info("Smoke: the view through a gate was drawn");
                return true;
            }
        }
        viewStep++;
        return false;
    }

    private static int views(Minecraft minecraft) {
        int count = 0;
        for (var entity : minecraft.level.entitiesForRendering()) {
            if (BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().matches(VIEWS)) {
                count++;
            }
        }
        return count;
    }

    /** A ruin the world generated by its own rules, found the way an explorer map would. */
    private static void naturalRuin(ServerLevel level, BlockPos from, String name) {
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(
                Registries.STRUCTURE, Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, name)));
        var found = level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, HolderSet.direct(structure), from, 100, false);
        check(found != null, "a ruin generates somewhere near the spawn");
        BlockPos at = found.getFirst();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                var chunk = level.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
                // Positions, because a generated chunk creates its block entities only when they are asked for.
                for (BlockPos pos : List.copyOf(chunk.getBlockEntitiesPos())) {
                    if (level.getBlockEntity(pos) instanceof CoreEntity) {
                        var scan = Gates.scan(level, pos);
                        check(scan.ok(), "the natural ruin holds a gate: " + scan.status());
                        AstraPorta.LOGGER.info("Smoke: natural ruin with a gate at {}", pos);
                        return;
                    }
                }
            }
        }
        check(false, "no Core in the ruin at " + at);
    }

    private static GateRecord record(ServerLevel level, BlockPos pos) {
        return ((CoreEntity) level.getBlockEntity(pos)).record();
    }

    private String saved(ServerLevel level) {
        GateRecord from = record(level, core);
        return from.address + " " + record(level, far).address + " " + from.access.owner() + " "
                + from.keys.keys().keySet() + " " + from.upgrades;
    }

    private long energy(Minecraft minecraft) {
        long[] energy = {0};
        onServer(minecraft, () -> energy[0] = record(player(minecraft).level(), core).energy.amount());
        return energy[0];
    }

    private boolean outgoing(Minecraft minecraft) {
        boolean[] open = {false};
        onServer(minecraft, () -> {
            MinecraftServer server = minecraft.getSingleplayerServer();
            var session = GateRegistry.get(server).connections(server)
                    .session(record(player(minecraft).level(), core).id);
            check(session != null, "the connection was lost while dialing");
            open[0] = session.state() == Link.State.OUTGOING;
        });
        return open[0];
    }

    private void useCore(Minecraft minecraft) {
        minecraft.player.setYRot(0);
        minecraft.player.setXRot(15);
        minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(core), Direction.NORTH, core, false));
    }

    private static EditBox addressBox(Minecraft minecraft) {
        check(minecraft.gui.screen() != null, "the screen stays open");
        return minecraft.gui.screen().children().stream().filter(c -> c instanceof EditBox)
                .map(c -> (EditBox) c).findFirst().orElseThrow();
    }

    /** Vanilla asks about a backup before it opens a world with an unusual preset. */
    private boolean skippedBackup(Minecraft minecraft) {
        if (!screen(minecraft).equals("BackupConfirmScreen")) {
            return false;
        }
        Component skip = Component.translatable("selectWorld.backupJoinSkipButton");
        minecraft.gui.screen().children().stream()
                .filter(c -> c instanceof Button b && b.getMessage().equals(skip))
                .findFirst()
                .ifPresent(c -> SmokeInput.press((Button) c));
        wait = 20;
        return true;
    }

    private static BlockPos build(ServerLevel level, BlockPos corner) {
        for (int row = 0; row < GATE.length; row++) {
            for (int column = 0; column < GATE[row].length(); column++) {
                Block block = switch (GATE[row].charAt(column)) {
                    case 'C' -> Content.core.get();
                    case 'N' -> Content.node.get();
                    case 'F' -> Content.frame.get();
                    default -> Blocks.AIR;
                };
                level.setBlock(corner.offset(column, GATE.length - 1 - row, 0), block.defaultBlockState(), 3);
            }
        }
        return corner.offset(2, 0, 0);
    }
}
