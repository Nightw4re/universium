package com.universium.astrafabrica.fabric;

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
import net.minecraft.world.item.ItemStack;
import com.universium.astrafabrica.turret.Shots;
import com.universium.astrafabrica.screen.DeviceMenu;
import com.universium.astrafabrica.client.DeviceScreen;
import com.universium.astrafabrica.client.ShieldScreen;
import com.universium.astrafabrica.screen.ShieldMenu;
import net.minecraft.world.inventory.ContainerInput;
import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.client.ControllerRenderer;
import com.universium.astrafabrica.client.ControllerScreen;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import com.universium.astrafabrica.motion.ControllerMenu;
import com.universium.astrafabrica.motion.Motion;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.sdl.SDLVideo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The short client test of Fabric, run when {@code astrafabrica.smoke} is set: a new world, one movement drawn and the
 * settings opened, in a hidden window. The long one is on NeoForge. Writes SMOKE PASSED or FAILED.
 */
public final class FabricClientSmoke implements ClientModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("astrafabrica");

    private final String world = "smoke-" + UUID.randomUUID().toString().substring(0, 8);
    private int step;
    private int wait = 100;
    private int patience = 2400;
    private int drawn;
    private boolean hidden;
    private BlockPos at = BlockPos.ZERO;

    @Override
    public void onInitializeClient() {
        if (Boolean.getBoolean("astrafabrica.smoke")) {
            ClientTickEvents.END_CLIENT_TICK.register(this::tick);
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
        } else if (wait > 0) {
            wait--;
        } else {
            try {
                run(minecraft);
            } catch (Throwable e) {
                LOG.error("Smoke step " + step, e);
                finish(minecraft, "FAILED: " + e);
            }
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
                    level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.getValue(Content.id("motion_controller")).defaultBlockState());
                    // Disguised from the start: all that the controller draws has to show still.
                    Camouflage.set(level, at, Blocks.BOOKSHELF.defaultBlockState());
                    level.getServer().getPlayerList().getPlayers().getFirst()
                            .setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Content.drill.get()));
                    ControllerBlockEntity controller = (ControllerBlockEntity) level.getBlockEntity(at);
                    BlockPos stone = at.offset(1, 0, 0);
                    level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
                    controller.group().blocks().add(controller.local(stone));
                    controller.moves(Direction.UP, 4);
                });
                minecraft.player.setYRot(0);
                next(60);
            }
            case 2 -> {
                check(Disguises.built > 0, "the chunk is built with the borrowed look");
                check(Reveal.drawn > 0, "the drill shows the disguised block as itself");
                drawn = ControllerRenderer.drawn;
                onServer(minecraft, level -> {
                    String no = Motion.move(level, (ControllerBlockEntity) level.getBlockEntity(at));
                    check(no == null, "sets off: " + no);
                });
                next(60);
            }
            case 3 -> {
                check(ControllerRenderer.drawn > drawn, "the movement is drawn");
                check(minecraft.level.getBlockState(at.offset(1, 4, 0)).is(Blocks.STONE), "arrived on the client");
                drawn = ControllerRenderer.previewed;
                onServer(minecraft, level -> {
                    String no = Motion.move(level, (ControllerBlockEntity) level.getBlockEntity(at));
                    check(no == null, "comes back: " + no);
                });
                next(60);
            }
            case 4 -> {
                onServer(minecraft, level -> {
                    var player = level.getServer().getPlayerList().getPlayers().getFirst();
                    ControllerBlockEntity controller = (ControllerBlockEntity) level.getBlockEntity(at);
                    player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new ControllerMenu(id, inventory,
                            controller), Component.literal("smoke")));
                });
                next(20);
            }
            case 5 -> {
                check(minecraft.gui.screen() instanceof ControllerScreen, "the settings are open");
                check(((ControllerScreen) minecraft.gui.screen()).framed(), "the settings lie on their sheet");
                check(ControllerRenderer.previewed > drawn, "the preview is drawn");
                minecraft.gui.screen().onClose();
                next(10);
            }
            case 6 -> {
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
            case 7 -> {
                check(minecraft.gui.screen() instanceof ShieldScreen, "the window of the shield is open");
                check(((ShieldScreen) minecraft.gui.screen()).framed(), "the shield lies on its sheet");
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
            case 8 -> {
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
            case 9 -> {
                check(minecraft.gui.screen() instanceof DeviceScreen screen && screen.framed(),
                        "the generator lies on its sheet");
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
            case 10 -> {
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
            case 11 -> {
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
            case 12 -> {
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
            case 13 -> {
                var window = ((MachineScreen) minecraft.gui.screen()).getMenu();
                minecraft.gameMode.handleInventoryButtonClick(window.containerId, 1);
                next(20);
            }
            case 14 -> {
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
            case 15 -> {
                check(minecraft.gui.screen() instanceof ArchiveScreen screen && screen.framed(),
                        "the archive lies on its sheet");
                minecraft.gui.screen().onClose();
                finish(minecraft, "PASSED");
            }
            default -> {
            }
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
