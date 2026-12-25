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
        return BuiltInRegistries.BLOCK.getValue(Content.id(name)).defaultBlockState()
                .setValue(BlockStateProperties.FACING, name.equals("helm") || name.endsWith("engine")
                        ? Direction.SOUTH : Direction.UP);
    }

    /** Puts a helm on the highest block near the middle and swaps blocks around it for modules. */
    private void fit(Map<BlockPos, BlockState> blocks) {
        BlockPos middle = blocks.keySet().stream().min(java.util.Comparator
                .<BlockPos>comparingDouble(at -> Math.hypot(at.getX() - wide / 2.0, at.getZ() - length / 2.0))
                .thenComparingInt(at -> -at.getY())).orElseThrow();
        BlockPos at = middle.above();
        blocks.put(at, module("helm"));
        helm = at;
        int count = blocks.size();
        List<String> wanted = new ArrayList<>();
        int lifts = (int) Math.ceil(count * 9.81 / 30_000 * 1.2);
        int engines = Math.max(2, count / 40_000);
        int gyroscopes = 4;
        int reactors = (lifts * 200 + engines * 1000 + gyroscopes * 1000) / 4000 + 2;
        for (int i = 0; i < reactors; i++) {
            wanted.add("heavy_reactor");
        }
        for (int i = 0; i < gyroscopes; i++) {
            wanted.add("heavy_gyroscope");
        }
        for (int i = 0; i < engines; i++) {
            wanted.add("heavy_engine");
        }
        for (int i = 0; i < lifts; i++) {
            wanted.add("heavy_lift");
        }
        LOG.info("BIG: {} blocks, {} reactors, {} lifts, {} engines", count, reactors, lifts, engines);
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
    }

    private void run(Minecraft minecraft) {
        switch (step) {
            case 0 -> {
                minecraft.options.pauseOnLostFocus = false;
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
                next(200);
            }
            case 4 -> {
                check(ShipRenderer.drawn > 0, "it was drawn");
                LOG.info("BIG: {} fps over the ship at rest", minecraft.getFps());
                picture(minecraft, "big-2-ship");
                ShipEntity entity = seen(minecraft);
                start = new double[]{entity.getX(), entity.getY(), entity.getZ()};
                onServer(minecraft, () -> Shipyard.of(minecraft.getSingleplayerServer())
                        .steer(ship, new ShipWorld.Input(1, 0, 0, 0, false, false)));
                next(300);
            }
            case 5 -> {
                ShipEntity entity = seen(minecraft);
                LOG.info("BIG: {} fps in flight, server tick {} ms, moved x {} y {} z {}", minecraft.getFps(),
                        minecraft.getSingleplayerServer().getAverageTickTimeNanos() / 1_000_000,
                        entity.getX() - start[0], entity.getY() - start[1], entity.getZ() - start[2]);
                picture(minecraft, "big-3-flying");
                check(entity.getZ() - start[2] > 3, "it flew");
                check(Math.abs(entity.getY() - start[1]) < 3, "it held its height");
                onServer(minecraft, () -> Shipyard.of(minecraft.getSingleplayerServer())
                        .steer(ship, ShipWorld.Input.NONE));
                next(400);
            }
            case 6 -> {
                onServer(minecraft, () -> {
                    long began = System.nanoTime();
                    Shipyard.Result down = Shipyard.of(minecraft.getSingleplayerServer()).disassemble(ship);
                    LOG.info("BIG: set down {} in {} ms: {}", down.done(), since(began), down.message().getString());
                });
                next(60);
            }
            default -> finish(minecraft, "PASSED");
        }
    }
}
