package com.universium.astrafabrica.motion;

import java.util.HashSet;
import com.universium.astrafabrica.Content;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astrafabrica.core.Torn;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The last movements of each controller, in a file of the world written in the tick that moves the blocks, so before
 * the game can save any of them. It goes when the server stops cleanly; found at a start, it says what a crash may have
 * cut in two.
 */
public final class Journal {
    private static final Logger LOG = LoggerFactory.getLogger("astrafabrica");
    /** By this much later the game has saved the blocks of a movement itself, so it needs no looking after. */
    private static final long KEPT = 12_000;
    /**
     * A save writes every changed chunk and the game time together, the chunks a moment later. A movement this much
     * older than the loaded time is on disk as a whole, and what differs from it since was done by players.
     */
    private static final long SAVED_AFTER = 100;

    /** One block that went from one place to another. */
    public record Step(BlockPos from, BlockPos to, BlockState state) {
        static final Codec<Step> CODEC = RecordCodecBuilder.create(step -> step.group(
                BlockPos.CODEC.fieldOf("from").forGetter(Step::from),
                BlockPos.CODEC.fieldOf("to").forGetter(Step::to),
                BlockState.CODEC.fieldOf("state").forGetter(Step::state)).apply(step, Step::new));
    }

    /** A movement: of which controller, whether it leaves the group open, and its blocks. */
    public record Movement(GlobalPos controller, long time, boolean open, List<Step> steps) {
        static final Codec<Movement> CODEC = RecordCodecBuilder.create(movement -> movement.group(
                GlobalPos.CODEC.fieldOf("controller").forGetter(Movement::controller),
                Codec.LONG.fieldOf("time").forGetter(Movement::time),
                Codec.BOOL.fieldOf("open").forGetter(Movement::open),
                Step.CODEC.listOf().fieldOf("steps").forGetter(Movement::steps)).apply(movement, Movement::new));
    }

    private Journal() {
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("astrafabrica_movements.dat");
    }

    public static List<Movement> read(MinecraftServer server) {
        Path file = file(server);
        if (Files.notExists(file)) {
            return List.of();
        }
        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            return Movement.CODEC.listOf()
                    .parse(server.registryAccess().createSerializationContext(NbtOps.INSTANCE), root.get("movements"))
                    .getOrThrow();
        } catch (IOException | RuntimeException e) {
            LOG.error("Cannot read {}; movements cut off by a crash are not repaired", file, e);
            return List.of();
        }
    }

    /**
     * Keeps a movement. One of the same controller over the same places replaces the record; a record over other places
     * stays, as the chunks it speaks of may not be saved yet. Returns false when the file could not be written.
     */
    public static boolean write(MinecraftServer server, Movement movement) {
        List<Movement> all = new ArrayList<>(read(server));
        all.removeIf(old -> old.time() < movement.time() - KEPT
                || old.controller().equals(movement.controller()) && places(old).equals(places(movement)));
        all.add(movement);
        Path file = file(server);
        Path next = file.resolveSibling(file.getFileName() + ".new");
        try {
            CompoundTag root = new CompoundTag();
            root.put("movements", Movement.CODEC.listOf()
                    .encodeStart(server.registryAccess().createSerializationContext(NbtOps.INSTANCE), all).getOrThrow());
            NbtIo.writeCompressed(root, next);
            Files.move(next, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return true;
        } catch (IOException | RuntimeException e) {
            LOG.error("Cannot write {}", file, e);
            return false;
        }
    }

    private static Set<BlockPos> places(Movement movement) {
        Set<BlockPos> places = new LinkedHashSet<>();
        movement.steps().forEach(step -> {
            places.add(step.from());
            places.add(step.to());
        });
        return places;
    }

    /** Called when the server has saved its world and stopped. */
    static void forget(MinecraftServer server) {
        try {
            Files.deleteIfExists(file(server));
        } catch (IOException e) {
            LOG.error("Cannot delete {}", file(server), e);
        }
    }

    /** Finishes or takes back what the journal holds, loading the chunks it needs. */
    public static void recover(MinecraftServer server) {
        recover(server, movement -> true);
    }

    /** As {@link #recover(MinecraftServer)}, for some movements; a test repairs only its own. */
    public static void recover(MinecraftServer server, Predicate<Movement> which) {
        // Newest first: what a later movement says of a place counts, and only the latest one of a controller.
        Set<GlobalPos> judged = new HashSet<>();
        Set<GlobalPos> controllers = new HashSet<>();
        for (Movement movement : read(server).stream().filter(which).toList().reversed()) {
            ServerLevel level = server.getLevel(movement.controller().dimension());
            if (level != null && movement.time() >= level.getGameTime() - SAVED_AFTER) {
                recover(level, movement, judged, controllers.add(movement.controller()));
            }
        }
    }

    /** A block moved along its own group leaves and fills places, so places are looked at, not single steps. */
    private static void recover(ServerLevel level, Movement movement, Set<GlobalPos> judged, boolean latest) {
        Map<BlockPos, BlockState> before = new HashMap<>();
        Map<BlockPos, BlockState> after = new HashMap<>();
        Set<BlockPos> places = new LinkedHashSet<>();
        for (Step step : movement.steps()) {
            before.put(step.from(), step.state());
            after.put(step.to(), step.state());
            places.add(step.from());
            places.add(step.to());
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        List<BlockPos> changed = new ArrayList<>();
        List<Torn.Place> found = new ArrayList<>();
        for (BlockPos pos : places) {
            if (!judged.add(GlobalPos.of(level.dimension(), pos))) {
                continue;
            }
            Block was = before.getOrDefault(pos, air).getBlock();
            Block is = after.getOrDefault(pos, air).getBlock();
            BlockState state = level.getBlockState(pos);
            boolean held = state.is(Content.movingPart.get());
            // A place that holds the same kind of block before and after tells nothing and needs nothing.
            if (was == is && !held) {
                continue;
            }
            changed.add(pos);
            found.add(new Torn.Place(ChunkPos.containing(pos).pack(), held ? Torn.Found.UNFINISHED
                    : state.is(is) ? Torn.Found.AFTER
                    : state.is(was) ? Torn.Found.BEFORE : Torn.Found.OTHER));
        }
        Torn.Plan plan = Torn.plan(found);
        for (int index : plan.change()) {
            BlockPos pos = changed.get(index);
            level.setBlock(pos, after.getOrDefault(pos, air), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE
                    | Block.UPDATE_SUPPRESS_DROPS);
            LOG.warn("Finished a movement cut off by a crash at {}: {}", pos, level.getBlockState(pos));
        }
        plan.change().forEach(index -> Motion.tell(level, changed.get(index)));
        if (latest && level.getBlockEntity(movement.controller().pos()) instanceof ControllerBlockEntity controller) {
            // With nothing to judge by, the controller is left as it was read.
            if (!found.isEmpty()) {
                controller.open(plan.moved() == movement.open());
                controller.moving(null);
            }
        }
    }
}
