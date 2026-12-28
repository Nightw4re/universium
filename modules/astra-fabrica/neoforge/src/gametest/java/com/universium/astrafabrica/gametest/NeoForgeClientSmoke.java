package com.universium.astrafabrica.gametest;

import com.universium.astrafabrica.archive.ArchiveBlockEntity;
import com.universium.astrafabrica.archive.ArchiveMenu;
import com.universium.astrafabrica.client.ArchiveScreen;
import com.universium.astrafabrica.tech.Technology;
import net.minecraft.world.level.material.Fluids;
import com.universium.astrafabrica.machine.MachineBlockEntity;
import com.universium.astrafabrica.client.MachineScreen;
import com.universium.astrafabrica.client.Disguises;
import com.universium.astrafabrica.client.Reveal;
import com.universium.astrafabrica.camo.Camouflage;
import com.universium.astrafabrica.turret.Shots;
import com.universium.astrafabrica.screen.DeviceMenu;
import com.universium.astrafabrica.client.DeviceScreen;
import com.universium.astrafabrica.client.ShieldScreen;
import com.universium.astrafabrica.screen.ShieldMenu;
import net.minecraft.world.inventory.ContainerInput;
import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import com.universium.astrafabrica.motion.Selection;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import com.universium.astrafabrica.motion.ControllerMenu;
import com.universium.astrafabrica.client.ControllerScreen;
import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.client.ControllerRenderer;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import com.universium.astrafabrica.motion.Motion;
import com.universium.astrafabrica.motion.Turret;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.sdl.SDLVideo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Plays the client once, without anyone looking, when the system property {@code astrafabrica.smoke} is set: a new
 * world and a group that moves, to see that the client draws it without an error. Writes SMOKE PASSED or FAILED.
 */
@Mod(value = AstraFabrica.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeClientSmoke {
    private static final Logger LOG = LoggerFactory.getLogger(AstraFabrica.MOD_ID);
    private static final List<net.minecraft.world.level.block.Block> GROUP =
            List.of(Blocks.STONE, Blocks.GLASS, Blocks.OAK_STAIRS, Blocks.GRASS_BLOCK);

    private final String world = "smoke-" + UUID.randomUUID().toString().substring(0, 8);
    private int step;
    private int wait = 100;
    private int patience = 2400;
    private int drawn;
    private boolean hidden;
    private BlockPos at = BlockPos.ZERO;

    public NeoForgeClientSmoke() {
        if (Boolean.getBoolean("astrafabrica.smoke")) {
            NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> tick(Minecraft.getInstance()));
        }
    }

    private void tick(Minecraft minecraft) {
        if (step < 0) {
            return;
        }
        if (!hidden) {
            hidden = SDLVideo.SDL_HideWindow(minecraft.getWindow().handle());
        }
        unfocus(minecraft);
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
            LOG.error("Smoke step " + step, e);
            finish(minecraft, "FAILED: " + e);
        }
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
                if (minecraft.player == null || minecraft.level == null || minecraft.getSingleplayerServer() == null) {
                    return;
                }
                at = minecraft.player.blockPosition().offset(0, 0, 4);
                onServer(minecraft, level -> {
                    level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK
                            .getValue(Identifier.fromNamespaceAndPath(AstraFabrica.MOD_ID, "motion_controller"))
                            .defaultBlockState());
                    // Disguised from the start: all that the controller draws has to show still.
                    Camouflage.set(level, at, Blocks.BOOKSHELF.defaultBlockState());
                    level.getServer().getPlayerList().getPlayers().getFirst()
                            .setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Content.drill.get()));
                    ControllerBlockEntity controller = (ControllerBlockEntity) level.getBlockEntity(at);
                    for (int i = 0; i < GROUP.size(); i++) {
                        BlockPos pos = at.offset(i - 4, 0, 0);
                        level.setBlockAndUpdate(pos, GROUP.get(i).defaultBlockState());
                        controller.group().blocks().add(controller.local(pos));
                    }
                    controller.moves(Direction.UP, 8);
                    // A second group that follows the first.
                    controller.edit(1);
                    BlockPos late = at.offset(2, 0, 0);
                    level.setBlockAndUpdate(late, Blocks.GLASS.defaultBlockState());
                    controller.group().blocks().add(controller.local(late));
                    controller.moves(Direction.UP, 2);
                    controller.timing(10, 5);
                    // And a third that slides into itself.
                    controller.edit(2);
                    for (int i = 4; i <= 6; i++) {
                        BlockPos pos = at.offset(i, 0, 0);
                        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                        controller.group().blocks().add(controller.local(pos));
                    }
                    controller.moves(Direction.EAST, 1);
                    controller.kind(ControllerBlockEntity.Kind.TELESCOPE);
                    // And a wing that swings about its hinge.
                    controller.edit(3);
                    for (int i = 0; i <= 2; i++) {
                        BlockPos pos = at.offset(i, 0, 2);
                        level.setBlockAndUpdate(pos, Blocks.OAK_STAIRS.defaultBlockState());
                        controller.group().blocks().add(controller.local(pos));
                    }
                    controller.moves(Direction.DOWN, 1);
                    controller.kind(ControllerBlockEntity.Kind.ROTATE);
                    controller.group().marks().put(controller.local(at.offset(0, 0, 2)),
                            Blocks.OAK_STAIRS.defaultBlockState());
                    controller.edit(0);
                });
                // Looking south, at the group.
                minecraft.player.setYRot(0);
                minecraft.player.setXRot(-10);
                next(60);
            }
            case 2 -> {
                check(Disguises.built > 0, "the chunk is built with the borrowed look");
                check(Reveal.drawn > 0, "the drill shows the disguised block as itself");
                drawn = ControllerRenderer.drawn;
                check(drawn == 0, "nothing is drawn of a group at rest");
                onServer(minecraft, level -> {
                    String no = Motion.move(level, (ControllerBlockEntity) level.getBlockEntity(at));
                    check(no == null, "sets off: " + no);
                });
                next(20);
            }
            case 3 -> {
                check(ControllerRenderer.drawn > drawn, "the blocks on the way are drawn");
                LOG.info("Smoke: {} blocks drawn", ControllerRenderer.drawn - drawn);
                next(60);
            }
            case 4 -> {
                check(minecraft.level.getBlockState(at.offset(-4, 8, 0)).is(Blocks.STONE)
                        && minecraft.level.getBlockState(at.offset(2, 2, 0)).is(Blocks.GLASS)
                        && minecraft.level.getBlockState(at.offset(4, 0, 0)).isAir()
                        && minecraft.level.getBlockState(at.offset(6, 0, 0)).is(Blocks.STONE)
                        && minecraft.level.getBlockState(at.offset(0, 0, 4)).is(Blocks.OAK_STAIRS)
                        && minecraft.level.getBlockState(at.offset(2, 0, 2)).isAir(), "arrived on the client");
                drawn = ControllerRenderer.drawn;
                next(10);
            }
            case 5 -> {
                check(ControllerRenderer.drawn == drawn, "nothing is drawn after arriving");
                // A group that hides into blocks below it.
                onServer(minecraft, level -> {
                    ControllerBlockEntity controller = (ControllerBlockEntity) level.getBlockEntity(at);
                    controller.open(false);
                    controller.groups().get(1).blocks().clear();
                    controller.groups().get(2).blocks().clear();
                    controller.groups().get(3).blocks().clear();
                    controller.group().blocks().clear();
                    for (int i = 0; i < GROUP.size(); i++) {
                        BlockPos pos = at.offset(i + 1, 1, 0);
                        level.setBlockAndUpdate(pos, GROUP.get(i).defaultBlockState());
                        level.setBlockAndUpdate(pos.below(), Blocks.OAK_PLANKS.defaultBlockState());
                        controller.group().blocks().add(controller.local(pos));
                        controller.group().marks().put(controller.local(pos.below()), Blocks.OAK_PLANKS
                                .defaultBlockState());
                    }
                    controller.hides(true);
                    controller.moves(Direction.DOWN, 1);
                    String no = Motion.move(level, controller);
                    check(no == null, "hides: " + no);
                });
                drawn = ControllerRenderer.drawn;
                next(40);
            }
            case 6 -> {
                check(ControllerRenderer.drawn > drawn, "the hiding group is drawn");
                drawn = ControllerRenderer.floored;
                next(10);
            }
            case 7 -> {
                check(ControllerRenderer.floored > drawn, "the floors of the hidden group are drawn");
                onServer(minecraft, level -> {
                    String no = Motion.move(level, (ControllerBlockEntity) level.getBlockEntity(at));
                    check(no == null, "comes back: " + no);
                });
                next(40);
            }
            case 8 -> {
                check(minecraft.level.getBlockState(at.offset(1, 1, 0)).is(Blocks.STONE)
                        && minecraft.level.getBlockState(at.offset(1, 0, 0)).is(Blocks.OAK_PLANKS),
                        "back on the client");
                check(ControllerRenderer.unlit == 0, "what comes out of the ground is lit: " + ControllerRenderer.unlit);
                drawn = ControllerRenderer.floored + ControllerRenderer.drawn;
                next(10);
            }
            case 9 -> {
                check(ControllerRenderer.floored + ControllerRenderer.drawn == drawn, "nothing is left drawn");
                // A rotor: its blocks stay on the server and are stand-ins here.
                onServer(minecraft, level -> {
                    ControllerBlockEntity controller = (ControllerBlockEntity) level.getBlockEntity(at);
                    controller.group().blocks().clear();
                    controller.group().marks().clear();
                    for (int i = -1; i <= 1; i++) {
                        BlockPos pos = at.offset(i, 3, 0);
                        level.setBlockAndUpdate(pos, (i == 0 ? Blocks.IRON_BLOCK : Blocks.STONE_SLAB)
                                .defaultBlockState());
                        controller.group().blocks().add(controller.local(pos));
                    }
                    controller.moves(Direction.UP, 1);
                    controller.kind(ControllerBlockEntity.Kind.SPIN);
                    controller.group().marks().put(controller.local(at.offset(0, 3, 0)),
                            Blocks.IRON_BLOCK.defaultBlockState());
                    level.setBlockAndUpdate(at.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                });
                drawn = ControllerRenderer.spun;
                next(30);
            }
            case 10 -> {
                check(ControllerRenderer.spun > drawn, "the spinning blocks are drawn");
                check(minecraft.level.getBlockState(at.offset(1, 3, 0)).is(Content.spinning.get()),
                        "hidden on the client");
                check(!minecraft.level.getBlockState(at.offset(1, 3, 0))
                        .getCollisionShape(minecraft.level, at.offset(1, 3, 0)).isEmpty(), "still solid");
                check(minecraft.level.getBlockState(at.offset(1, 3, 0))
                        .getCollisionShape(minecraft.level, at.offset(1, 3, 0)).bounds().maxY == 0.5,
                        "with the shape of its slab");
                // Changed while it spins.
                onServer(minecraft, level -> {
                    check(level.getBlockState(at.offset(1, 3, 0)).is(Blocks.STONE_SLAB), "real on the server");
                    level.setBlockAndUpdate(at.offset(1, 3, 0), Blocks.GOLD_BLOCK.defaultBlockState());
                    level.setBlockAndUpdate(at.offset(-1, 3, 0), Blocks.OAK_SIGN.defaultBlockState());
                });
                next(20);
            }
            case 11 -> {
                check(minecraft.level.getBlockState(at.offset(1, 3, 0)).is(Content.spinning.get())
                        && minecraft.level.getBlockState(at.offset(-1, 3, 0)).is(Blocks.OAK_SIGN)
                        && minecraft.level.getBlockEntity(at.offset(-1, 3, 0)) != null, "follows the changes");
                onServer(minecraft, level -> level.setBlockAndUpdate(at.above(), Blocks.AIR.defaultBlockState()));
                next(160);
            }
            case 12 -> {
                check(minecraft.level.getBlockState(at.offset(1, 3, 0)).is(Blocks.GOLD_BLOCK)
                        && minecraft.level.getBlockState(at.offset(0, 3, 0)).is(Blocks.IRON_BLOCK), "restored");
                drawn = ControllerRenderer.spun;
                next(10);
            }
            case 13 -> {
                check(ControllerRenderer.spun == drawn, "no longer drawn spinning");
                drawn = ControllerRenderer.previewed;
                // The settings, as opened with an empty hand.
                onServer(minecraft, level -> {
                    var player = level.getServer().getPlayerList().getPlayers().getFirst();
                    ControllerBlockEntity controller = (ControllerBlockEntity) level.getBlockEntity(at);
                    controller.kind(ControllerBlockEntity.Kind.SHIFT);
                    controller.moves(Direction.UP, 2);
                    player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new ControllerMenu(id, inventory,
                            controller), Component.literal("smoke")));
                });
                next(20);
            }
            case 14 -> {
                check(minecraft.gui.screen() instanceof ControllerScreen, "the settings are open");
                check(((ControllerScreen) minecraft.gui.screen()).framed(), "the settings lie on their sheet");
                check(ControllerRenderer.previewed > drawn, "the preview is drawn");
                drawn = ((ControllerScreen) minecraft.gui.screen()).getMenu().get(ControllerMenu.DELAY);
                ((ControllerScreen) minecraft.gui.screen()).press(ControllerMenu.MORE_DELAY);
                next(10);
            }
            case 15 -> {
                check(((ControllerScreen) minecraft.gui.screen()).getMenu().get(ControllerMenu.DELAY) == drawn + 5,
                        "a button changes the delay");
                minecraft.gui.screen().onClose();
                next(10);
            }
            case 16 -> {
                drawn = ControllerRenderer.previewed;
                next(10);
            }
            case 17 -> {
                check(minecraft.gui.screen() == null && ControllerRenderer.previewed == drawn, "the preview is gone");
                // A turret in the player's hands: its blocks are stand-ins here and are drawn turned.
                onServer(minecraft, level -> {
                    var player = level.getServer().getPlayerList().getPlayers().getFirst();
                    ControllerBlockEntity controller = (ControllerBlockEntity) level.getBlockEntity(at);
                    player.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() - 1.5);
                    controller.group().blocks().clear();
                    controller.group().marks().clear();
                    for (int i = 1; i <= 2; i++) {
                        BlockPos pos = at.offset(0, i, 0);
                        level.setBlockAndUpdate(pos, Blocks.IRON_BLOCK.defaultBlockState());
                        controller.group().blocks().add(controller.local(pos));
                    }
                    controller.kind(ControllerBlockEntity.Kind.AIM);
                    controller.group().marks().put(controller.local(at.offset(0, 1, 0)),
                            Blocks.IRON_BLOCK.defaultBlockState());
                    String no = Turret.take(level, player, controller);
                    check(no == null, "taken: " + no);
                });
                drawn = ControllerRenderer.spun;
                next(30);
            }
            case 18 -> {
                check(ControllerRenderer.spun > drawn, "the turret is drawn");
                check(minecraft.player.getVehicle() != null, "seated");
                check(minecraft.level.getBlockState(at.offset(0, 2, 0)).is(Content.spinning.get()),
                        "and its blocks are out of the way");
                drawn = ControllerRenderer.outlined;
                onServer(minecraft, level -> {
                    var player = level.getServer().getPlayerList().getPlayers().getFirst();
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Content.drill.get()));
                    Selection.choose(level, player, at);
                });
                next(30);
            }
            case 19 -> {
                check(ControllerRenderer.outlined > drawn, "the outline is drawn");
                next(10);
            }
            case 20 -> {
                onServer(minecraft, level -> {
                    var player = level.getServer().getPlayerList().getPlayers().getFirst();
                    var port = player.blockPosition().east(2);
                    level.setBlockAndUpdate(port, BuiltInRegistries.BLOCK.getValue(Content.id("energy_interface"))
                            .defaultBlockState());
                    ((EnergyInterfaceBlockEntity) level.getBlockEntity(port)).insert(1_000_000);
                    var emitter = BuiltInRegistries.BLOCK.getValue(Content.id("energy_shield"));
                    level.setBlockAndUpdate(port.above(), emitter.defaultBlockState());
                    var shot = Shots.make(level, null,
                            new ItemStack(BuiltInRegistries.ITEM.getValue(Content.id("diamond_bullet"))),
                            player.getEyePosition().add(player.getLookAngle().scale(3)), player.getLookAngle());
                    shot.setDeltaMovement(player.getLookAngle().scale(0.02));
                    shot.setNoGravity(true);
                    level.addFreshEntity(shot);
                    ShieldMenu.open(player, player.level(), port.above(), emitter);
                    player.getInventory().setItem(9, new ItemStack(BuiltInRegistries.ITEM.getValue(
                            Content.id("advanced_capacity_card"))));
                });
                next(20);
            }
            case 21 -> {
                check(minecraft.gui.screen() instanceof ShieldScreen, "the window of the shield is open");
                check(((ShieldScreen) minecraft.gui.screen()).framed(), "the shield lies on its sheet");
                texts(minecraft, "en_us");
                texts(minecraft, "cs_cz");
                var window = ((ShieldScreen) minecraft.gui.screen()).getMenu();
                // More than one data slot holds: it came across whole.
                check(window.wide(ShieldMenu.CAPACITY) == 100_000 && window.wide(ShieldMenu.STORED) > 50_000,
                        "the energy " + window.wide(ShieldMenu.STORED) + " of " + window.wide(ShieldMenu.CAPACITY));
                ((ShieldScreen) minecraft.gui.screen()).press(ShieldMenu.MORE_RADIUS);
                // A shift click on the card, the first of the player's things.
                minecraft.gameMode.handleContainerInput(window.containerId, 3, 0, ContainerInput.QUICK_MOVE,
                        minecraft.player);
                next(10);
            }
            case 22 -> {
                var shown = ((ShieldScreen) minecraft.gui.screen()).getMenu();
                check(shown.get(ShieldMenu.RADIUS) == 6, "wider");
                check(shown.wide(ShieldMenu.ROOM) == 6000, "the card is in: " + shown.wide(ShieldMenu.ROOM));
                check(((ShieldScreen) minecraft.gui.screen()).framed(), "and everything still fits");
                minecraft.gui.screen().onClose();
                onServer(minecraft, level -> {
                    var player = level.getServer().getPlayerList().getPlayers().getFirst();
                    var generator = BuiltInRegistries.BLOCK.getValue(Content.id("oxygen_generator"));
                    var pos = player.blockPosition().east(2).above(2);
                    level.setBlockAndUpdate(pos, generator.defaultBlockState());
                    DeviceMenu.open(player, player.level(), pos, generator);
                });
                next(20);
            }
            case 23 -> {
                check(minecraft.gui.screen() instanceof DeviceScreen screen && screen.framed(),
                        "the generator lies on its sheet");
                // Not closed from here: a close on its way would shut the window opened next.
                onServer(minecraft, level -> {
                    var player = level.getServer().getPlayerList().getPlayers().getFirst();
                    var pos = player.blockPosition().west(2).above(2);
                    level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.getValue(Content.id("fluid_processor"))
                            .defaultBlockState());
                    var processor = (MachineBlockEntity) level.getBlockEntity(pos);
                    processor.tanks().fill(Fluids.WATER, 3000, false);
                    player.openMenu(processor.menus());
                });
                next(20);
            }
            case 24 -> {
                check(minecraft.gui.screen() instanceof MachineScreen screen && screen.framed(),
                        "the processor lies on its sheet");
                var window = ((MachineScreen) minecraft.gui.screen()).getMenu();
                check(window.tank(0).fluid() == Fluids.WATER && window.tank(0).amount() == 3000,
                        "the tank came across: " + window.tank(0));
                // Not closed from here: a close on its way would shut the window opened next.
                onServer(minecraft, level -> {
                    var player = level.getServer().getPlayerList().getPlayers().getFirst();
                    var pos = player.blockPosition().north(2).above(2);
                    level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.getValue(Content.id("molecular_fabricator"))
                            .defaultBlockState());
                    var fabricator = (MachineBlockEntity) level.getBlockEntity(pos);
                    fabricator.setItem(0, new ItemStack(BuiltInRegistries.ITEM.getValue(Content.id("power_cell"))));
                    fabricator.setItem(1, new ItemStack(BuiltInRegistries.ITEM.getValue(Content.id("ferrite_ingot"))));
                    fabricator.setItem(2, new ItemStack(BuiltInRegistries.ITEM.getValue(Content.id("copper_coil"))));
                    player.openMenu(fabricator.menus());
                });
                next(20);
            }
            case 25 -> {
                check(minecraft.gui.screen() instanceof MachineScreen screen && screen.framed(),
                        "the fabricator lies on its sheet");
                var window = ((MachineScreen) minecraft.gui.screen()).getMenu();
                check(window.missingCard() == Technology.A, "it says which card it waits for: " + window.status());
                onServer(minecraft, level -> {
                    var player = level.getServer().getPlayerList().getPlayers().getFirst();
                    var pos = player.blockPosition().north(2).above(2);
                    level.removeBlockEntity(pos);
                    level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.getValue(Content.id("data_scanner"))
                            .defaultBlockState());
                    player.openMenu(((MachineBlockEntity) level.getBlockEntity(pos)).menus());
                });
                next(20);
            }
            case 26 -> {
                check(minecraft.gui.screen() instanceof MachineScreen screen && screen.framed(),
                        "the scanner lies on its sheet");
                onServer(minecraft, level -> {
                    var player = level.getServer().getPlayerList().getPlayers().getFirst();
                    var pos = player.blockPosition().north(2).above(2);
                    level.removeBlockEntity(pos);
                    level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.getValue(Content.id("research_laboratory"))
                            .defaultBlockState());
                    player.openMenu(((MachineBlockEntity) level.getBlockEntity(pos)).menus());
                });
                next(20);
            }
            case 27 -> {
                var window = ((MachineScreen) minecraft.gui.screen()).getMenu();
                minecraft.gameMode.handleInventoryButtonClick(window.containerId, 1);
                next(20);
            }
            case 28 -> {
                check(minecraft.gui.screen() instanceof MachineScreen screen && screen.framed(),
                        "the laboratory lies on its sheet");
                var window = ((MachineScreen) minecraft.gui.screen()).getMenu();
                check(window.chance() > 0 && !window.shown(0).isEmpty() && !window.shown(1).isEmpty(),
                        "it tells what an attempt takes: " + window.shown(0) + " " + window.chance());
                onServer(minecraft, level -> {
                    var player = level.getServer().getPlayerList().getPlayers().getFirst();
                    var pos = player.blockPosition().north(2).above(2);
                    level.removeBlockEntity(pos);
                    level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.getValue(Content.id("blueprint_archive"))
                            .defaultBlockState());
                    player.openMenu(new SimpleMenuProvider((id, inventory, user) -> new ArchiveMenu(id, inventory,
                            (ArchiveBlockEntity) level.getBlockEntity(pos)), Component.literal("Archive")));
                });
                next(20);
            }
            case 29 -> {
                check(minecraft.gui.screen() instanceof ArchiveScreen screen && screen.framed(),
                        "the archive lies on its sheet");
                minecraft.gui.screen().onClose();
                finish(minecraft, "PASSED");
            }
            default -> {
            }
        }
    }

    /** A window shows one of its texts at a time: every one, in both languages, is measured against its room. */
    private static void texts(Minecraft minecraft, String language) {
        try (var in = NeoForgeClientSmoke.class.getResourceAsStream("/assets/astrafabrica/lang/" + language + ".json")) {
            var texts = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in,
                    java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            String bar = "\u25a0".repeat(10);
            texts.entrySet().forEach(entry -> {
                String key = entry.getKey();
                // The room of each row of the windows, with the largest numbers that come up.
                int room = key.startsWith("astrafabrica.screen.shield.stops")
                        || key.startsWith("astrafabrica.screen.shield.signal")
                        || key.startsWith("astrafabrica.screen.shield.keeps")
                        || key.startsWith("astrafabrica.screen.shield.shown") ? 114
                        : key.equals("astrafabrica.screen.shield.row") ? 52
                        : key.equals("astrafabrica.screen.shield.cards") ? 80
                        : key.equals("astrafabrica.screen.shield.charge")
                        || key.equals("astrafabrica.screen.shield.flow")
                        || key.startsWith("astrafabrica.screen.energy")
                        || key.startsWith("astrafabrica.screen.state.") ? 240
                        : key.equals("astrafabrica.screen.held") || key.equals("astrafabrica.screen.toggled") ? 170 : 0;
                if (room == 0) {
                    return;
                }
                Object[] with = key.equals("astrafabrica.screen.energy") ? new Object[] {bar, 100000, 100000}
                        : key.equals("astrafabrica.screen.shield.row") ? new Object[] {4} : new Object[] {18000, 18000};
                String text = String.format(entry.getValue().getAsString(), with);
                check(minecraft.font.width(text) <= room, "too long: " + text + " " + minecraft.font.width(text)
                        + " > " + room);
            });
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void unfocus(Minecraft minecraft) {
        try {
            var focused = minecraft.getWindow().getClass().getDeclaredField("focused");
            focused.setAccessible(true);
            focused.setBoolean(minecraft.getWindow(), false);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void onServer(Minecraft minecraft, java.util.function.Consumer<ServerLevel> action) {
        var server = minecraft.getSingleplayerServer();
        server.submit(() -> action.accept(server.getLevel(minecraft.level.dimension()))).join();
    }

    private void next(int pause) {
        LOG.info("Smoke: step {} done", step);
        step++;
        wait = pause;
        patience = 2400;
    }

    private void finish(Minecraft minecraft, String result) {
        step = -1;
        LOG.info("SMOKE {}", result);
        minecraft.stop();
    }

    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new IllegalStateException(what);
        }
    }
}
