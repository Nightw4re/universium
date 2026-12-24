package com.universium.astranavis.gametest;

import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.Content;
import com.universium.astranavis.client.ShipRenderer;
import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.Shipyard;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Plays the client once, without anyone looking: a new world, a ship, a flight, leaving and coming back. It writes
 * to the log and takes screenshots. Runs with the system property {@code astranavis.smoke}.
 */
public final class ClientSmoke {
    private static final Logger LOG = LoggerFactory.getLogger(AstraNavis.MOD_ID);
    private final String world = "smoke-" + UUID.randomUUID().toString().substring(0, 8);
    private int step;
    private int wait = 100;
    private int patience = 2400;
    private BlockPos helm = BlockPos.ZERO;
    private int ship;
    private double startZ;
    private double[] left = {0, 0, 0};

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
            LOG.error("Smoke step " + step, e);
            finish(minecraft, "FAILED: " + e);
        }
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

    private static boolean playing(Minecraft minecraft) {
        return minecraft.player != null && minecraft.level != null && minecraft.getSingleplayerServer() != null;
    }

    private static void onServer(Minecraft minecraft, Runnable action) {
        minecraft.getSingleplayerServer().submit(action).join();
    }

    private static ServerPlayer player(Minecraft minecraft) {
        return minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID());
    }

    private static ShipEntity seen(Minecraft minecraft) {
        for (var entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof ShipEntity found) {
                return found;
            }
        }
        return null;
    }

    private static void picture(Minecraft minecraft, String name) {
        Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1,
                message -> LOG.info("Screenshot: {}", message.getString()));
    }

    private static void look(Minecraft minecraft, float yaw, float pitch) {
        minecraft.player.setYRot(yaw);
        minecraft.player.setXRot(pitch);
    }

    private void build(ServerLevel level) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -3; z <= 3; z++) {
                level.setBlockAndUpdate(helm.offset(x, -1, z), Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
        place(level, helm, "helm", Direction.SOUTH);
        place(level, helm.offset(1, 0, 0), "reactor", Direction.UP);
        place(level, helm.offset(-1, 0, 0), "lift", Direction.UP);
        place(level, helm.offset(0, 0, -3), "engine", Direction.SOUTH);
        place(level, helm.offset(2, 0, -3), "shield_generator", Direction.UP);
        place(level, helm.offset(-2, 0, -3), "cannon", Direction.SOUTH);
        place(level, helm.offset(2, 0, 3), "travel_drive", Direction.UP);
        place(level, helm.offset(-2, 0, 3), "oxygen_generator", Direction.UP);
        place(level, helm.offset(0, 0, 3), "containment_shield", Direction.UP);
        level.setBlockAndUpdate(helm.offset(2, 0, 0), Blocks.GLASS.defaultBlockState());
        level.setBlockAndUpdate(helm.offset(-2, 0, 0), Blocks.CHEST.defaultBlockState());
    }

    private static void place(ServerLevel level, BlockPos pos, String name, Direction facing) {
        level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.getValue(Content.id(name)).defaultBlockState()
                .setValue(BlockStateProperties.FACING, facing));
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
                    helm = player.blockPosition().offset(0, 8, 10);
                    build(player.level());
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                    player.teleportTo(helm.getX() + 6.5, helm.getY() + 3, helm.getZ() - 7.5);
                });
                minecraft.player.getAbilities().flying = true;
                next(40);
            }
            case 2 -> {
                look(minecraft, 40, 18);
                next(40);
            }
            case 3 -> {
                picture(minecraft, "1-blocks");
                onServer(minecraft, () -> {
                    MinecraftServer server = minecraft.getSingleplayerServer();
                    Shipyard.Result made = Shipyard.of(server).assemble(player(minecraft).level(), helm);
                    check(made.done(), made.message().getString());
                    ship = made.ship();
                });
                next(60);
            }
            case 4 -> {
                ShipEntity entity = seen(minecraft);
                check(entity != null, "the client sees the ship");
                check(entity.parts().size() > 30, "it was told the blocks: " + entity.parts().size());
                check(ShipRenderer.drawn > 0, "they were drawn");
                picture(minecraft, "2-ship");
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    player.getAbilities().flying = false;
                    player.onUpdateAbilities();
                    check(player.startRiding(Shipyard.of(minecraft.getSingleplayerServer()).entity(ship)), "seated");
                });
                minecraft.player.getAbilities().flying = false;
                next(40);
            }
            case 5 -> {
                check(minecraft.player.getVehicle() instanceof ShipEntity, "the client sits");
                look(minecraft, 0, 25);
                startZ = minecraft.player.getZ();
                picture(minecraft, "3-seated");
                minecraft.options.keyUp.setDown(true);
                minecraft.options.keyLeft.setDown(true);
                next(50);
            }
            case 6 -> {
                look(minecraft, minecraft.player.getVehicle() == null ? 0 : -30, 25);
                picture(minecraft, "4-flying");
                minecraft.options.keyUp.setDown(false);
                minecraft.options.keyLeft.setDown(false);
                check(minecraft.player.getZ() - startZ > 4, "flew on the client: " + (minecraft.player.getZ() - startZ));
                next(160);
            }
            case 7 -> {
                ShipEntity entity = seen(minecraft);
                left = new double[]{entity.getX(), entity.getY(), entity.getZ()};
                minecraft.disconnectFromWorld(Component.literal("smoke"));
                next(40);
            }
            case 8 -> {
                minecraft.createWorldOpenFlows().openWorld(world, () -> finish(minecraft, "FAILED: not reopened"));
                next(100);
            }
            case 9 -> {
                var screen = minecraft.gui.screen();
                if (screen != null && patience % 100 == 0) {
                    LOG.info("Smoke: waiting at {} \"{}\"", screen.getClass().getSimpleName(), screen.getTitle().getString());
                    // A world with a dimension of a mod is called experimental, and opening it asks once.
                    for (var child : screen.children()) {
                        if (child instanceof Button button) {
                            LOG.info("Smoke: button {}", button.getMessage().getString());
                            if (button.getMessage().getString().toLowerCase(java.util.Locale.ROOT).contains("know what i")
                                    || button.getMessage().getString().equals("Proceed")) {
                                button.onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
                                return;
                            }
                        }
                    }
                }
                if (!playing(minecraft) || screen != null || seen(minecraft) == null) {
                    return;
                }
                next(60);
            }
            case 10 -> {
                ShipEntity entity = seen(minecraft);
                check(entity != null && entity.parts().size() > 30, "the ship is there with its blocks after a restart");
                check(entity.position().distanceToSqr(left[0], left[1], left[2]) < 4,
                        "where it was left: " + entity.position());
                check(minecraft.player.getVehicle() == null, "the pilot stands up after a restart");
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                    player.teleportTo(left[0] + 7, left[1] + 3, left[2] - 8);
                });
                minecraft.player.getAbilities().flying = true;
                next(60);
            }
            case 11 -> {
                look(minecraft, 40, 18);
                next(20);
            }
            case 12 -> {
                picture(minecraft, "5-reopened");
                onServer(minecraft, () -> {
                    MinecraftServer server = minecraft.getSingleplayerServer();
                    Shipyard yard = Shipyard.of(server);
                    check(yard.ships().size() == 1, "one ship is saved: " + yard.ships());
                    Shipyard.Result down = yard.disassemble(yard.ships().get(0));
                    check(down.done(), down.message().getString());
                });
                next(40);
            }
            case 13 -> {
                check(seen(minecraft) == null, "the ship is gone");
                picture(minecraft, "6-set-down");
                next(40);
            }
            default -> finish(minecraft, "PASSED");
        }
    }
}
