package com.universium.astranavis.drill;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.registries.Registries;
import com.universium.astrafabrica.api.Outlines;
import com.universium.astrafabrica.drill.Drill;
import com.universium.astrafabrica.motion.Selection;
import com.universium.astranavis.block.HelmBlock;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** What Astra Navis does with the drill of Astra Fabrica: it joins the blocks of a box into one build. */
public final class AssemblyDrill implements Drill.Joining {
    private static final int SEEN = 48;
    /** So many blocks are outlined at once at the most. */
    private static final int MOST_SHOWN = 8000;

    /** A helm with no corner pending, which assembles, is left to itself. */
    @Override
    public boolean leaves(Player player, BlockPos pos, boolean cornerSet) {
        return player.level().getBlockState(pos).getBlock() instanceof HelmBlock && !player.isShiftKeyDown()
                && !cornerSet;
    }

    @Override
    public void box(ServerLevel level, ServerPlayer player, BlockPos from, BlockPos to, boolean out) {
        int changed = box(level, from, to, out);
        player.sendOverlayMessage(changed < 0 ? Component.translatable("astranavis.drill.unloaded")
                : Component.translatable(out ? "astranavis.drill.removed" : "astranavis.drill.added", changed));
    }

    /** As {@link Drill#onBlock}, under the name the drill had when it was of this mod. */
    public static @Nullable InteractionResult onBlock(Player player, InteractionHand hand, BlockPos pos) {
        return Drill.onBlock(player, hand, pos);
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
            } else if (joins(level, pos)) {
                marks.add(pos);
            }
        }
        return Math.abs(marks.size() - before);
    }

    /** Shared with Astra Fabrica: blocks of other mods that ask not to be moved. */
    private static final TagKey<Block> IMMOVABLE = TagKey.create(Registries.BLOCK,
            com.universium.astrafabrica.Content.id("immovable"));

    /**
     * Whether a block can be a part of a ship at all. What cannot be broken stays, or a ship would carry players past
     * the barriers of a world, such as the roof of the Nether.
     */
    public static boolean joins(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        // Parts of a machine on its way are unbreakable too: they are taken, so that the assembly refuses as a whole.
        if (state.is(com.universium.astrafabrica.Content.movingPart.get())
                || state.is(com.universium.astrafabrica.Content.folded.get())) {
            return true;
        }
        return !state.isAir() && state.getDestroySpeed(level, pos) >= 0 && !state.is(BlockTags.WITHER_IMMUNE)
                && !state.is(IMMOVABLE);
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

    /** Called after every server tick: outlines the joined blocks for those who hold a drill. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!Selection.chosen(player) && (player.getMainHandItem().getItem() instanceof Drill
                    || player.getOffhandItem().getItem() instanceof Drill)) {
                Outlines.show(player, shown(player.level(), player.blockPosition()), Drill.corner(player));
            }
        }
    }

    /** The joined blocks near a place, as far as there is room. Marks whose block is gone are dropped on the way. */
    public static List<BlockPos> shown(ServerLevel level, BlockPos here) {
        Marks marks = Marks.of(level);
        LongArrayList gone = new LongArrayList();
        List<BlockPos> near = new ArrayList<>();
        for (var places = marks.places().iterator(); places.hasNext() && near.size() < MOST_SHOWN; ) {
            BlockPos pos = BlockPos.of(places.nextLong());
            if (!pos.closerThan(here, SEEN) || !level.isLoaded(pos)) {
                continue;
            }
            if (level.getBlockState(pos).isAir()) {
                gone.add(pos.asLong());
            } else {
                near.add(pos);
            }
        }
        gone.forEach(place -> marks.remove(BlockPos.of(place)));
        return near;
    }
}
