package com.universium.astranavis.drill;

import com.universium.astranavis.Content;
import com.universium.astranavis.block.HelmBlock;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The tool that joins blocks into one build. Two uses mark every block in the box between them; sneaking at the second
 * takes the box out again. Sneaking and using the air forgets the first corner.
 */
public class AssemblyDrill extends Item {
    /** The most places a box may span, so that one mistake does not stall the server. */
    public static final long MOST = 500_000;
    private static final int SEEN = 24;
    /** The most dots of one showing; with more open faces than that, each showing picks others. */
    public static final int DOTS = 600;

    private record Corner(Level level, BlockPos at) {
    }

    /** The first corner of each player who has set one. */
    private static final Map<UUID, Corner> CORNERS = new ConcurrentHashMap<>();

    public AssemblyDrill(Properties properties) {
        super(properties);
    }

    /**
     * Called by the loader before a block reacts to being used, so that chests and doors can be corners too. Null
     * when the drill has nothing to do with it: another item, or a helm with no corner pending, which assembles.
     */
    public static @Nullable InteractionResult onBlock(Player player, InteractionHand hand, BlockPos pos) {
        if (!(player.getItemInHand(hand).getItem() instanceof AssemblyDrill)) {
            return null;
        }
        Level level = player.level();
        if (level.getBlockState(pos).getBlock() instanceof HelmBlock && !player.isShiftKeyDown()
                && (level.isClientSide() || !CORNERS.containsKey(player.getUUID()))) {
            return null;
        }
        if (player instanceof ServerPlayer one && level instanceof ServerLevel server) {
            corner(server, one, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** In the air a corner is set a few blocks ahead, as corners around a ship often are empty. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer one && level instanceof ServerLevel server) {
            if (player.isShiftKeyDown()) {
                if (CORNERS.remove(player.getUUID()) != null) {
                    one.sendOverlayMessage(Component.translatable("astranavis.drill.cancelled"));
                }
            } else {
                corner(server, one, BlockPos.containing(player.getEyePosition().add(player.getLookAngle().scale(4))));
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void corner(ServerLevel level, ServerPlayer player, BlockPos pos) {
        Corner first = CORNERS.remove(player.getUUID());
        if (first == null || first.level() != level) {
            CORNERS.put(player.getUUID(), new Corner(level, pos.immutable()));
            player.sendOverlayMessage(Component.translatable("astranavis.drill.corner"));
            return;
        }
        BlockPos from = first.at();
        long volume = (long) (Math.abs(pos.getX() - from.getX()) + 1) * (Math.abs(pos.getY() - from.getY()) + 1)
                * (Math.abs(pos.getZ() - from.getZ()) + 1);
        if (volume > MOST) {
            player.sendOverlayMessage(Component.translatable("astranavis.drill.too_big", MOST));
            return;
        }
        boolean out = player.isShiftKeyDown();
        int changed = box(level, from, pos, out);
        player.sendOverlayMessage(changed < 0 ? Component.translatable("astranavis.drill.unloaded")
                : Component.translatable(out ? "astranavis.drill.removed" : "astranavis.drill.added", changed));
    }

    /** Marks or unmarks the blocks of a box. Returns how many changed, or -1 when part of it is not loaded. */
    public static int box(ServerLevel level, BlockPos from, BlockPos to, boolean out) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            if (!level.isLoaded(pos)) {
                return -1;
            }
        }
        Marks marks = Marks.of(level);
        int before = marks.size();
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            if (out) {
                marks.remove(pos);
            } else if (joins(level.getBlockState(pos))) {
                marks.add(pos);
            }
        }
        return Math.abs(marks.size() - before);
    }

    /** Whether a block can be a part of a ship at all. */
    public static boolean joins(BlockState state) {
        return !state.isAir() && !state.is(Blocks.BEDROCK);
    }

    /**
     * A player placed a block against another one. Built onto what is joined, it is joined too; anywhere else it is
     * not, whatever was marked at its place before.
     */
    public static void placed(Level level, BlockPos pos, BlockPos against) {
        if (level instanceof ServerLevel server) {
            Marks marks = Marks.of(server);
            if (marks.has(against)) {
                marks.add(pos);
            } else {
                marks.remove(pos);
            }
        }
    }

    /** Called after every server tick: shows the joined blocks to those who hold a drill. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.getMainHandItem().getItem() instanceof AssemblyDrill
                    || player.getOffhandItem().getItem() instanceof AssemblyDrill) {
                show(player.level(), player);
            }
        }
    }

    /**
     * Where to put dots near a place: on open faces of the joined build, a random lot of them, so that every face
     * comes up within a few showings. Marks whose block is gone are dropped on the way.
     */
    public static List<Vec3> dots(ServerLevel level, BlockPos here) {
        Marks marks = Marks.of(level);
        LongArrayList gone = new LongArrayList();
        List<Vec3> faces = new ArrayList<>();
        for (var places = marks.places().iterator(); places.hasNext(); ) {
            BlockPos pos = BlockPos.of(places.nextLong());
            if (!pos.closerThan(here, SEEN) || !level.isLoaded(pos)) {
                continue;
            }
            if (level.getBlockState(pos).isAir()) {
                gone.add(pos.asLong());
                continue;
            }
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (!marks.has(next) && !level.getBlockState(next).isSolidRender()) {
                    faces.add(new Vec3(pos.getX() + 0.5 + side.getStepX() * 0.55,
                            pos.getY() + 0.5 + side.getStepY() * 0.55, pos.getZ() + 0.5 + side.getStepZ() * 0.55));
                }
            }
        }
        gone.forEach(place -> marks.remove(BlockPos.of(place)));
        int shown = Math.min(DOTS, faces.size());
        for (int i = 0; i < shown; i++) {
            Collections.swap(faces, i, i + level.getRandom().nextInt(faces.size() - i));
        }
        return faces.subList(0, shown);
    }

    private static void show(ServerLevel level, ServerPlayer player) {
        DustParticleOptions joined = new DustParticleOptions(0xFFC428, 1.0F);
        for (Vec3 at : dots(level, player.blockPosition())) {
            level.sendParticles(player, joined, false, false, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        Corner first = CORNERS.get(player.getUUID());
        if (first != null && first.level() == level) {
            level.sendParticles(player, new DustParticleOptions(0x40E0FF, 2.0F), false, false,
                    first.at().getX() + 0.5, first.at().getY() + 0.5, first.at().getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0);
        }
    }
}
