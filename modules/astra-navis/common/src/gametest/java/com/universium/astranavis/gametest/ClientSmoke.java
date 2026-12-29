package com.universium.astranavis.gametest;

import com.universium.astranavis.ShipApi;
import net.minecraft.world.level.Level;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import com.universium.astranavis.client.Effects;
import com.universium.astranavis.client.GunsScreen;
import com.universium.astranavis.client.HelmHud;
import com.universium.astranavis.client.SettingsScreen;
import com.universium.astranavis.client.Keys;
import com.universium.astranavis.client.ShipView;
import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.Content;
import com.universium.astranavis.client.Deck;
import com.universium.astranavis.client.ShipRenderer;
import com.universium.astranavis.core.ShipWorld;
import com.universium.astranavis.ship.Shipyard;
import com.universium.astranavis.ship.ShipEntity;
import java.util.UUID;
import org.lwjgl.sdl.SDLVideo;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonInfo;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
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
    private static final ResourceKey<Level> STAND_IN = ResourceKey.create(Registries.DIMENSION,
            Identifier.fromNamespaceAndPath("astramundis", "space"));

    private static final Logger LOG = LoggerFactory.getLogger(AstraNavis.MOD_ID);
    private final String world = "smoke-" + UUID.randomUUID().toString().substring(0, 8);
    /** With the property {@code astranavis.schematic} that ship is flown instead. */
    private final BigShipSmoke big = System.getProperty("astranavis.schematic") == null ? null
            : new BigShipSmoke(java.nio.file.Path.of(System.getProperty("astranavis.schematic")));
    private int step;
    private int wait = 100;
    private int patience = 2400;
    private BlockPos helm = BlockPos.ZERO;
    private int ship;
    private double startZ;
    private double height;
    private Vec3 local = Vec3.ZERO;
    private double[] left = {0, 0, 0};

    private boolean hidden;

    /** To be run at the end of every client tick. */
    public void tick(Minecraft minecraft) {
        if (big != null) {
            big.tick(minecraft);
            return;
        }
        if (step < 0) {
            return;
        }
        if (!hidden) {
            // The picture is taken from the game's own drawing, so nobody has to see the window.
            hidden = SDLVideo.SDL_HideWindow(minecraft.getWindow().handle());
        }
        // A window that never had the focus is not told that it has none, and the game would take the mouse.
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

    static void unfocus(Minecraft minecraft) {
        try {
            var focused = minecraft.getWindow().getClass().getDeclaredField("focused");
            focused.setAccessible(true);
            focused.setBoolean(minecraft.getWindow(), false);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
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

    private int id(Minecraft minecraft) {
        return Shipyard.of(minecraft.getSingleplayerServer()).ships().get(0);
    }

    private static void picture(Minecraft minecraft, String name) {
        Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1,
                message -> LOG.info("Screenshot: {}", message.getString()));
    }

    /** Uses the ship the way a click on it does. */
    private static void use(Minecraft minecraft, ShipEntity ship) {
        minecraft.gameMode.interact(minecraft.player, ship, new EntityHitResult(ship), InteractionHand.MAIN_HAND);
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
        place(level, helm.offset(1, 0, 0), "creative_energy_source", Direction.UP);
        place(level, helm.offset(0, -1, 0), "engine", Direction.UP);
        place(level, helm.offset(-1, 0, -3), "engine", Direction.SOUTH);
        place(level, helm.offset(1, 0, -3), "engine", Direction.SOUTH);
        place(level, helm.offset(0, 0, -3), "engine", Direction.SOUTH);
        level.setBlockAndUpdate(helm.offset(2, 0, -3), BuiltInRegistries.BLOCK
                .getValue(com.universium.astrafabrica.Content.id("energy_shield")).defaultBlockState());
        place(level, helm.offset(-2, 0, -3), "cannon", Direction.SOUTH);
        place(level, helm.offset(2, 0, 3), "travel_drive", Direction.UP);
        place(level, helm.offset(-2, 0, 3), "oxygen_generator", Direction.UP);
        place(level, helm.offset(0, 0, 3), "containment_shield", Direction.UP);
        level.setBlockAndUpdate(helm.offset(2, 0, 0), Blocks.GLASS.defaultBlockState());
        level.setBlockAndUpdate(helm.offset(-2, 0, 0), Blocks.CHEST.defaultBlockState());
    }

    private static void place(ServerLevel level, BlockPos pos, String name, Direction facing) {
        level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.getValue(name.endsWith("cannon")
                ? com.universium.astrafabrica.Content.id(name) : Join.id(name)).defaultBlockState()
                .setValue(BlockStateProperties.FACING, facing));
    }

    /** Whether the server was told of a key of the mod. */
    private volatile boolean heard;

    private Vec3 before;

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
                // Within reach of the helm, as a player building it would be.
                onServer(minecraft, () -> {
                    player(minecraft).teleportTo(helm.getX() + 0.5, helm.getY() + 1, helm.getZ() - 1.5);
                    Join.all(player(minecraft).level(), helm);
                });
                next(30);
            }
            case 4 -> {
                minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(helm), Direction.NORTH, helm, false));
                next(60);
            }
            case 5 -> {
                ShipEntity entity = seen(minecraft);
                check(entity != null, "using the helm made a ship the client sees");
                check(!minecraft.isWindowActive(), "the test window never takes the mouse");
                check(entity.parts().size() > 30, "it was told the blocks: " + entity.parts().size());
                check(ShipRenderer.drawn > 0, "they were drawn");
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    player.getAbilities().flying = false;
                    player.onUpdateAbilities();
                });
                minecraft.player.getAbilities().flying = false;
                picture(minecraft, "2-ship");
                use(minecraft, entity);
                next(40);
            }
            case 6 -> {
                check(minecraft.player.getVehicle() instanceof ShipEntity, "using the ship seats the player");
                look(minecraft, 0, 25);
                startZ = minecraft.player.getZ();
                picture(minecraft, "3-seated");
                minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                minecraft.options.keyUp.setDown(true);
                minecraft.options.keyLeft.setDown(true);
                Keys.fire.setDown(true);
                next(50);
            }
            case 7 -> {
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    heard = Shipyard.of(player.level().getServer()).keys(player.getUUID()).fire();
                });
                Keys.fire.setDown(false);
                look(minecraft, -30, 25);
                picture(minecraft, "4-flying");
                check(heard, "the fire key reached the server");
                ShipEntity viewed = seen(minecraft);
                double away = minecraft.gameRenderer.mainCamera().position()
                        .distanceTo(ShipView.target(viewed, 1));
                check(Math.abs(away - ShipView.distance(viewed)) < 2,
                        "third person looks at the ship from " + ShipView.distance(viewed) + ", not " + away);
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                minecraft.options.keyUp.setDown(false);
                minecraft.options.keyLeft.setDown(false);
                check(minecraft.player.getZ() - startZ > 4, "flew on the client: " + (minecraft.player.getZ() - startZ));
                height = minecraft.player.getY();
                minecraft.options.keyJump.setDown(true);
                next(40);
            }
            case 8 -> {
                minecraft.options.keyJump.setDown(false);
                check(minecraft.player.getY() - height > 1, "jump climbs: " + (minecraft.player.getY() - height));
                height = minecraft.player.getY();
                minecraft.options.keySprint.setDown(true);
                next(60);
            }
            case 9 -> {
                minecraft.options.keySprint.setDown(false);
                check(Effects.shown > 0, "the engines were seen to blow");
                minecraft.gui.setScreen(new SettingsScreen());
                check(minecraft.gui.screen().children().size() == 5, "the settings open");
                minecraft.gui.setScreen(new GunsScreen((ShipEntity) minecraft.player.getVehicle(), told -> {
                }));
                check(!minecraft.gui.screen().children().isEmpty(), "the weapon groups open");
                minecraft.gui.setScreen(null);
                check(HelmHud.shown() != null && HelmHud.shown().energy() > 0, "the helm display is told of the ship");
                check(height - minecraft.player.getY() > 1, "sprint descends: " + (height - minecraft.player.getY()));
                next(160);
            }
            case 10 -> {
                // What Astra Mundis asks of this mod when a ship flies high enough.
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    ShipApi.move(player, minecraft.getSingleplayerServer().getLevel(STAND_IN),
                            new Vec3(player.getX(), 200, player.getZ()));
                });
                next(130);
            }
            case 11 -> next(100);
            case 12 -> {
                check(minecraft.level.dimension() == STAND_IN, "in space: " + minecraft.level.dimension());
                check(minecraft.player.getVehicle() instanceof ShipEntity, "still at the helm");
                check(seen(minecraft).parts().size() > 30, "the client has the ship there");
                look(minecraft, 0, 25);
                picture(minecraft, "8-space");
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    ShipApi.move(player, minecraft.getSingleplayerServer().getLevel(Level.OVERWORLD),
                            new Vec3(player.getX(), 200, player.getZ()));
                });
                next(100);
            }
            case 13 -> {
                if (minecraft.level.dimension() == STAND_IN
                        || !(minecraft.player.getVehicle() instanceof ShipEntity) || seen(minecraft) == null) {
                    return;
                }
                next(100);
            }
            case 14 -> {
                // Off the helm and onto the deck, in survival, where falling hurts and nobody flies.
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    player.stopRiding();
                    player.setGameMode(GameType.SURVIVAL);
                    ShipEntity entity = Shipyard.of(minecraft.getSingleplayerServer()).entity(id(minecraft));
                    Vec3 spot = entity.toWorld(new Vec3(1.5, 0.05, -1.5), entity.position(), entity.turning());
                    player.teleportTo(spot.x, spot.y, spot.z);
                });
                next(40);
            }
            case 15 -> {
                local = Deck.on(minecraft.player);
                check(minecraft.player.onGround() && Math.abs(local.y) < 0.2, "stands on the deck: " + local);
                left = new double[]{minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ()};
                onServer(minecraft, () -> Shipyard.of(minecraft.getSingleplayerServer())
                        .steer(id(minecraft), new ShipWorld.Input(1, 0, 0.6, 0.5, false, false)));
                next(60);
            }
            case 16 -> {
                Vec3 now = Deck.on(minecraft.player);
                double moved = minecraft.player.position().distanceTo(new Vec3(left[0], left[1], left[2]));
                check(moved > 4, "the ship took them along: " + moved);
                check(now.distanceTo(local) < 0.4, "and they stayed where they stood: " + local + " then " + now);
                look(minecraft, minecraft.player.getYRot(), 30);
                picture(minecraft, "5-on-deck");
                minecraft.options.keyJump.setDown(true);
                next(4);
            }
            case 17 -> {
                Vec3 now = Deck.on(minecraft.player);
                // A press can go unheard for a few ticks, so the key is held until they are off the deck.
                if (now.y <= 0.4) {
                    check(patience > 2300, "jumps: " + now);
                    minecraft.options.keyJump.setDown(true);
                    return;
                }
                minecraft.options.keyJump.setDown(false);
                next(30);
            }
            case 18 -> {
                Vec3 now = Deck.on(minecraft.player);
                check(minecraft.player.onGround() && Math.abs(now.y) < 0.2, "lands on the moving deck: " + now);
                check(now.distanceTo(local) < 0.8, "about where they jumped from: " + local + " then " + now);
                local = now;
                minecraft.options.keyUp.setDown(true);
                next(8);
            }
            case 19 -> {
                minecraft.options.keyUp.setDown(false);
                Vec3 now = Deck.on(minecraft.player);
                check(now.distanceTo(local) > 0.3, "walks: " + local + " then " + now);
                next(10);
            }
            case 20 -> {
                onServer(minecraft, () -> Shipyard.of(minecraft.getSingleplayerServer())
                        .steer(id(minecraft), ShipWorld.Input.NONE));
                // Let it coast to rest, so that both sides agree where it is.
                next(200);
            }
            case 21 -> {
                // Against the reactor beside the helm, which stops a walker.
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    ShipEntity entity = Shipyard.of(minecraft.getSingleplayerServer()).entity(id(minecraft));
                    Vec3 spot = entity.toWorld(new Vec3(1.5, 0.05, -1.5), entity.position(), entity.turning());
                    player.teleportTo(spot.x, spot.y, spot.z);
                });
                next(30);
            }
            case 22 -> {
                ShipEntity entity = seen(minecraft);
                Vec3 ahead = entity.toWorld(new Vec3(1.5, 0, 9), entity.position(), entity.turning());
                look(minecraft, (float) Math.toDegrees(Math.atan2(-(ahead.x - minecraft.player.getX()),
                        ahead.z - minecraft.player.getZ())), 20);
                minecraft.options.keyUp.setDown(true);
                next(20);
            }
            case 23 -> {
                minecraft.options.keyUp.setDown(false);
                Vec3 now = seen(minecraft).toShip(minecraft.player.position());
                // The reactor fills the cell from z 0 to 1; the player is 0.6 wide.
                check(now.z < -0.25 && now.z > -0.6, "the reactor stops them: " + now);
                check(minecraft.player.getHealth() == minecraft.player.getMaxHealth(), "no harm done");
                onServer(minecraft, () -> player(minecraft).setGameMode(GameType.CREATIVE));
                next(20);
            }
            case 24 -> {
                ShipEntity entity = seen(minecraft);
                left = new double[]{entity.getX(), entity.getY(), entity.getZ()};
                minecraft.disconnectFromWorld(Component.literal("smoke"));
                next(40);
            }
            case 25 -> {
                minecraft.createWorldOpenFlows().openWorld(world, () -> finish(minecraft, "FAILED: not reopened"));
                next(100);
            }
            case 26 -> {
                var screen = minecraft.gui.screen();
                if (screen != null && patience % 100 == 0) {
                    // A world with a dimension of a mod is called experimental, and opening it asks once.
                    for (var child : screen.children()) {
                        if (child instanceof Button button && button.getMessage().getString()
                                .toLowerCase(java.util.Locale.ROOT).contains("know what i")) {
                            button.onPress(new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
                            return;
                        }
                    }
                }
                if (!playing(minecraft) || screen != null || seen(minecraft) == null) {
                    return;
                }
                next(60);
            }
            case 27 -> {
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
            case 28 -> {
                look(minecraft, 40, 18);
                next(20);
            }
            case 29 -> {
                picture(minecraft, "6-reopened");
                onServer(minecraft, () -> player(minecraft).teleportTo(left[0], left[1] + 1, left[2] - 2));
                next(30);
            }
            case 30 -> {
                minecraft.options.keyShift.setDown(true);
                next(10);
            }
            case 31 -> {
                use(minecraft, seen(minecraft));
                next(10);
            }
            case 32 -> {
                minecraft.options.keyShift.setDown(false);
                next(40);
            }
            case 33 -> {
                check(seen(minecraft) == null, "sneaking and using the ship set it down");
                picture(minecraft, "7-set-down");
                next(40);
            }
            case 34 -> {
                // A second ship whose bow is north, with the player on its deck as it is assembled.
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    BlockPos deck = player.blockPosition().offset(0, 20, 40);
                    for (int x = -2; x <= 2; x++) {
                        for (int z = -4; z <= 4; z++) {
                            player.level().setBlockAndUpdate(deck.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState());
                        }
                    }
                    helm = deck.above();
                    place(player.level(), helm, "helm", Direction.NORTH);
                    place(player.level(), helm.east(), "creative_energy_source", Direction.UP);
                    place(player.level(), helm.below(), "engine", Direction.UP);
                    place(player.level(), helm.south(3), "heavy_engine", Direction.NORTH);
                    player.getAbilities().flying = false;
                    player.onUpdateAbilities();
                    player.teleportTo(helm.getX() + 0.5, helm.getY(), helm.getZ() + 2.5);
                });
                minecraft.player.getAbilities().flying = false;
                next(40);
            }
            case 35 -> {
                before = minecraft.player.position();
                onServer(minecraft, () -> {
                    Join.all(player(minecraft).level(), helm);
                    Shipyard.of(minecraft.getSingleplayerServer()).assemble(player(minecraft).level(), helm);
                });
                next(40);
            }
            case 36 -> {
                check(seen(minecraft) != null, "the second ship is there");
                check(minecraft.player.position().distanceTo(before) < 0.3,
                        "assembling leaves the player in place: " + before + " then " + minecraft.player.position());
                // Flying down onto the deck of the ship, which stops them.
                minecraft.player.getAbilities().flying = true;
                minecraft.player.setPos(minecraft.player.getX(), minecraft.player.getY() + 4,
                        minecraft.player.getZ());
                minecraft.options.keyShift.setDown(true);
                next(30);
            }
            case 37 -> {
                minecraft.options.keyShift.setDown(false);
                Vec3 now = seen(minecraft).toShip(minecraft.player.position());
                // The helm stands on the deck, which is one block below its floor.
                check(now.y > -0.1, "the deck stops who flies down onto it: " + now);
                minecraft.player.getAbilities().flying = false;
                next(20);
            }
            case 38 -> {
                if (patience % 20 == 0) {
                    ShipEntity entity = seen(minecraft);
                    Vec3 spot = entity.toWorld(new Vec3(0.5, 0.05, 1.8), entity.position(), entity.turning());
                    onServer(minecraft, () -> player(minecraft).teleportTo(spot.x, spot.y, spot.z));
                }
                use(minecraft, seen(minecraft));
                next(30);
            }
            case 39 -> {
                check(minecraft.player.getVehicle() instanceof ShipEntity, "at the helm of the second ship");
                minecraft.options.keyUp.setDown(true);
                next(80);
            }
            case 40 -> {
                before = seen(minecraft).position();
                minecraft.options.keyShift.setDown(true);
                next(5);
            }
            case 41 -> {
                minecraft.options.keyShift.setDown(false);
                minecraft.options.keyUp.setDown(false);
                next(30);
            }
            case 42 -> {
                ShipEntity entity = seen(minecraft);
                check(entity.position().distanceTo(before) > 10, "it was going fast: "
                        + entity.position().distanceTo(before));
                check(minecraft.player.getVehicle() == null, "stood up");
                check(entity.over(entity.toShip(minecraft.player.position())),
                        "standing up at speed leaves them aboard: " + entity.toShip(minecraft.player.position()));
                next(1);
            }
            default -> finish(minecraft, "PASSED");
        }
    }
}
