package com.universium.astranavis.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.Content;
import com.universium.astranavis.client.ShipRenderer;
import com.universium.astranavis.core.ShipWorld;
import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.Shipyard;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Builds the schematic named by {@code astranavis.schematic} in the air, gives it a helm and the modules a ship of its
 * size needs, flies it and sets it down, and logs how long each took. The file is only read.
 */
final class BigShipSmoke {
    private static final Logger LOG = LoggerFactory.getLogger(AstraNavis.MOD_ID);
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS
            | Block.UPDATE_SKIP_ON_PLACE;
    private final Path file;
    private final String world = "big-" + UUID.randomUUID().toString().substring(0, 8);
    private int step;
    private int wait = 100;
    private int patience = 2400;
    private BlockPos helm = BlockPos.ZERO;
    private BlockPos corner = BlockPos.ZERO;
    private int wide;
    private int high;
    private int length;
    private int placed;
    private int ship;
    private double[] start = {0, 0, 0};
    private double[] left = {0, 0, 0};
    private long opened;
    private final List<BlockPos> forced = new ArrayList<>();

    BigShipSmoke(Path file) {
        this.file = file;
    }

    void tick(Minecraft minecraft) {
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

    private static long since(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }

    /** The blocks of a Sponge schematic, by where they are from its corner. */
    private Map<BlockPos, BlockState> read() {
        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            CompoundTag schematic = root.getCompound("Schematic").orElse(root);
            wide = schematic.getShortOr("Width", (short) 0) & 0xffff;
            high = schematic.getShortOr("Height", (short) 0) & 0xffff;
            length = schematic.getShortOr("Length", (short) 0) & 0xffff;
            CompoundTag blocks = schematic.getCompound("Blocks").orElse(schematic);
            CompoundTag palette = blocks.getCompound("Palette").orElseThrow();
            Map<Integer, BlockState> states = new HashMap<>();
            for (String name : palette.keySet()) {
                states.put(palette.getIntOr(name, 0),
                        BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, name, false).blockState());
            }
            byte[] data = blocks.getByteArray("Data").or(() -> blocks.getByteArray("BlockData")).orElseThrow();
            Map<BlockPos, BlockState> found = new HashMap<>();
            int value = 0;
            int shift = 0;
            int index = 0;
            for (byte b : data) {
                value |= (b & 0x7f) << shift;
                if ((b & 0x80) != 0) {
                    shift += 7;
                    continue;
                }
                BlockState state = states.get(value);
                if (!state.isAir()) {
                    found.put(new BlockPos(index % wide, index / (wide * length), index / wide % length), state);
                }
                value = 0;
                shift = 0;
                index++;
            }
            return found;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static BlockState module(String name) {
        return BuiltInRegistries.BLOCK.getValue(Join.id(name)).defaultBlockState()
                .setValue(BlockStateProperties.FACING, name.equals("helm") || name.endsWith("engine")
                        ? Direction.SOUTH : Direction.UP);
    }

    /** Puts a helm on the highest block near the bow and swaps blocks around it for modules. */
    private void fit(Map<BlockPos, BlockState> blocks) {
        BlockPos middle = blocks.keySet().stream().min(java.util.Comparator
                .<BlockPos>comparingDouble(at -> Math.hypot(at.getX() - wide / 2.0, at.getZ() - (length - 8.0)))
                .thenComparingInt(at -> -at.getY())).orElseThrow();
        BlockPos at = middle.above();
        blocks.put(at, module("helm"));
        helm = at;
        int count = blocks.size();
        List<String> wanted = new ArrayList<>();
        int upright = (int) Math.ceil(count * 9.81 / 30_000 * 1.2);
        int engines = Math.max(2, count / 40_000);
        int gyroscopes = 4;
        int reactors = (upright * 400 + engines * 1000 + gyroscopes * 1000) / 4000 + 2;
        for (int i = 0; i < reactors; i++) {
            wanted.add("creative_energy_source");
        }
        for (int i = 0; i < gyroscopes; i++) {
            wanted.add("heavy_gyroscope");
        }
        LOG.info("BIG: {} blocks, {} reactors, {} upright engines, {} others", count, reactors, upright, engines);
        Set<BlockPos> met = new HashSet<>(List.of(at, middle));
        ArrayDeque<BlockPos> open = new ArrayDeque<>(List.of(middle));
        int next = 0;
        while (next < wanted.size()) {
            BlockPos from = open.remove();
            blocks.put(from, module(wanted.get(next++)));
            // Over faces and edges, as the ship itself hangs together.
            for (BlockPos near : BlockPos.betweenClosed(from.offset(-1, -1, -1), from.offset(1, 1, 1))) {
                if (near.distManhattan(from) <= 2 && blocks.containsKey(near) && met.add(near.immutable())) {
                    open.add(near.immutable());
                }
            }
        }
        // Engines are spread over the whole hull, so that there are some on every side of its centre of mass.
        java.util.Map<Long, BlockPos> lowest = new java.util.TreeMap<>();
        blocks.forEach((pos, state) -> {
            if (!state.getBlock().getDescriptionId().contains("astranavis")) {
                lowest.merge(((long) pos.getX() << 32) + pos.getZ(), pos, (a, b) -> a.getY() <= b.getY() ? a : b);
            }
        });
        List<BlockPos> columns = new ArrayList<>(lowest.values());
        int spread = upright * 2 + engines;
        for (int i = 0; i < spread; i++) {
            blocks.put(columns.get((int) ((long) i * columns.size() / spread)), module("heavy_engine")
                    .setValue(BlockStateProperties.FACING, i % (spread / engines) == 0 ? Direction.SOUTH : Direction.UP));
        }
    }

    private static double[] at(ShipEntity entity) {
        check(entity != null, "the ship is still seen");
        return new double[]{entity.getX(), entity.getY(), entity.getZ()};
    }

    private void report(Minecraft minecraft, String when) {
        double[] now = at(seen(minecraft));
        LOG.info("BIG: {}: {} fps, server tick {} ms, moved x {} y {} z {}", when, minecraft.getFps(),
                minecraft.getSingleplayerServer().getAverageTickTimeNanos() / 1_000_000, Math.round(now[0] - start[0]),
                Math.round(now[1] - start[1]), Math.round(now[2] - start[2]));
    }

    private static void use(Minecraft minecraft, ShipEntity entity) {
        minecraft.gameMode.interact(minecraft.player, entity, new EntityHitResult(entity), InteractionHand.MAIN_HAND);
    }

    private void run(Minecraft minecraft) {
        switch (step) {
            case 0 -> {
                minecraft.options.pauseOnLostFocus = false;
                // So that the frame rate says what a frame costs.
                minecraft.options.enableVsync().set(false);
                minecraft.options.framerateLimit().set(260);
                // Nobody touches the test, and the game would slow itself to 30 frames for that.
                minecraft.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
                minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
                LevelSettings settings = new LevelSettings(world, GameType.CREATIVE,
                        LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
                minecraft.createWorldOpenFlows().createFreshLevel(world, settings, new WorldOptions(1, false, false),
                        WorldPresets::createTestWorldDimensions, minecraft.gui.screen());
                next(100);
            }
            case 1 -> {
                if (minecraft.player == null || minecraft.getSingleplayerServer() == null
                        || minecraft.gui.screen() != null) {
                    return;
                }
                Map<BlockPos, BlockState> blocks = read();
                fit(blocks);
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    ServerLevel level = player.level();
                    corner = new BlockPos(64, Math.min(170, level.getMaxY() - high - 2), 64);
                    for (int x = (corner.getX() - 32) >> 4; x <= (corner.getX() + wide + 32) >> 4; x++) {
                        for (int z = (corner.getZ() - 32) >> 4; z <= (corner.getZ() + length + 64) >> 4; z++) {
                            level.setChunkForced(x, z, true);
                            level.getChunk(x, z);
                            forced.add(new BlockPos(x << 4, 0, z << 4));
                        }
                    }
                    long began = System.nanoTime();
                    blocks.forEach((at, state) -> level.setBlock(corner.offset(at), state, QUIETLY));
                    LOG.info("BIG: pasted in {} ms", since(began));
                    placed = blocks.size();
                    helm = corner.offset(helm);
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                    player.teleportTo(corner.getX() + wide / 2.0, Math.min(helm.getY() + 30, 318),
                            corner.getZ() - 40);
                });
                minecraft.player.getAbilities().flying = true;
                minecraft.player.setYRot(0);
                minecraft.player.setXRot(25);
                next(200);
            }
            case 2 -> {
                LOG.info("BIG: {} fps over the blocks as blocks", minecraft.getFps());
                picture(minecraft, "big-1-blocks");
                onServer(minecraft, () -> {
                    long began = System.nanoTime();
                    Shipyard yard = Shipyard.of(minecraft.getSingleplayerServer());
                    Join.all(player(minecraft).level(), helm);
                    Shipyard.Result made = yard.assemble(player(minecraft).level(), helm);
                    check(made.done(), "assembled: " + made.message().getString());
                    ship = made.ship();
                    LOG.info("BIG: assembled {} of {} blocks in {} ms", yard.entity(ship).parts().size(), placed,
                            since(began));
                });
                next(100);
            }
            case 3 -> {
                ShipEntity entity = seen(minecraft);
                if (entity == null || entity.parts().isEmpty()) {
                    return;
                }
                LOG.info("BIG: the client has {} blocks", entity.parts().size());
                // From here the chunks are held by the players alone, as in a game.
                onServer(minecraft, () -> {
                    ServerPlayer player = player(minecraft);
                    forced.forEach(at -> player.level().setChunkForced(at.getX() >> 4,
                            at.getZ() >> 4, false));
                });
                next(200);
            }
            case 4 -> {
                check(ShipRenderer.drawn > 0, "it was drawn");
                LOG.info("BIG: {} fps over the ship at rest", minecraft.getFps());
                LOG.info("BIG: rests at y {}, helm was at y {}", seen(minecraft).getY(), helm.getY());
                picture(minecraft, "big-2-ship");
                onServer(minecraft, () -> player(minecraft).teleportTo(helm.getX() + 0.5, helm.getY() + 0.5,
                        helm.getZ() - 1.5));
                next(40);
            }
            case 5 -> {
                use(minecraft, seen(minecraft));
                next(40);
            }
            case 6 -> {
                check(minecraft.player.getVehicle() instanceof ShipEntity, "the pilot sits");
                start = at(seen(minecraft));
                minecraft.player.setXRot(20);
                minecraft.options.keyUp.setDown(true);
                next(1000);
            }
            case 7 -> {
                report(minecraft, "straight ahead");
                picture(minecraft, "big-3-flying");
                minecraft.options.keyLeft.setDown(true);
                minecraft.options.keyJump.setDown(true);
                next(200);
            }
            case 8 -> {
                minecraft.options.keyLeft.setDown(false);
                minecraft.options.keyJump.setDown(false);
                report(minecraft, "turning and climbing");
                next(1000);
            }
            case 9 -> {
                report(minecraft, "after the turn");
                picture(minecraft, "big-4-turned");
                minecraft.options.keyUp.setDown(false);
                double[] now = at(seen(minecraft));
                check(Math.hypot(now[0] - start[0], now[2] - start[2]) > 100, "it flew far from where it was built");
                check(now[1] - start[1] > 3, "it climbed");
                check(minecraft.player.getVehicle() instanceof ShipEntity, "the pilot is still at the helm");
                // Down again: a tall ship that climbed may stick out past the top of the world.
                minecraft.options.keySprint.setDown(true);
                next(250);
            }
            case 10 -> {
                minecraft.options.keySprint.setDown(false);
                report(minecraft, "after sinking");
                next(400);
            }
            case 11 -> {
                left = at(seen(minecraft));
                minecraft.disconnectFromWorld(net.minecraft.network.chat.Component.literal("smoke"));
                next(100);
            }
            case 12 -> {
                opened = System.nanoTime();
                minecraft.createWorldOpenFlows().openWorld(world, () -> finish(minecraft, "FAILED: not reopened"));
                next(100);
            }
            case 13 -> {
                var screen = minecraft.gui.screen();
                if (screen != null && patience % 100 == 0) {
                    for (var child : screen.children()) {
                        if (child instanceof Button button && button.getMessage().getString()
                                .toLowerCase(java.util.Locale.ROOT).contains("know what i")) {
                            button.onPress(new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
                            return;
                        }
                    }
                }
                ShipEntity entity = minecraft.player == null || screen != null ? null : seen(minecraft);
                if (entity == null || entity.parts().isEmpty()) {
                    return;
                }
                LOG.info("BIG: the ship is back after {} ms with {} blocks", since(opened), entity.parts().size());
                double[] now = at(entity);
                check(Math.hypot(now[0] - left[0], now[2] - left[2]) < 4, "where it was left");
                next(200);
            }
            case 14 -> {
                LOG.info("BIG: {} fps after the restart", minecraft.getFps());
                onServer(minecraft, () -> {
                    long began = System.nanoTime();
                    Shipyard.Result down = Shipyard.of(minecraft.getSingleplayerServer()).disassemble(ship);
                    LOG.info("BIG: set down {} in {} ms: {}", down.done(), since(began), down.message().getString());
                    check(down.done(), "set down");
                });
                next(60);
            }
            default -> finish(minecraft, "PASSED");
        }
    }
}
