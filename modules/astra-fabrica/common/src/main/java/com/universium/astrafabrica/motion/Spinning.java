package com.universium.astrafabrica.motion;

import com.universium.astrafabrica.shield.ShieldBlock;
import com.universium.astrafabrica.Content;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * On a client: keeps the blocks that are drawn spinning out of its level, and puts them back. Looked at every tick, as
 * what the server sends puts the real blocks back over the stand-ins.
 */
public final class Spinning {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    /** A controller not drawn for this many ticks shows nothing, so its blocks are left as they are. */
    private static final int UNSEEN = 10;

    private static final Map<BlockGetter, Map<BlockPos, BlockState>> HIDDEN =
            Collections.synchronizedMap(new WeakHashMap<>());

    private Spinning() {
    }

    /** The block a stand-in stands for. */
    static @Nullable BlockState hidden(BlockGetter level, BlockPos pos) {
        Map<BlockPos, BlockState> here = HIDDEN.get(level);
        return here == null ? null : here.get(pos);
    }

    /** The block of a place as it is, or would be without the stand-in; what a renderer draws. */
    public static BlockState real(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(Content.spinning.get())) {
            return state;
        }
        BlockState real = hidden(level, pos);
        return real == null ? state : real;
    }

    /**
     * Whether a block may be taken out of a client's level and drawn elsewhere: one with a block entity would lose it,
     * and what is only liquid is not drawn as a block.
     */
    public static boolean spinnable(BlockState state) {
        // An emitter of a turret is drawn turned like the rest; what it keeps stays on the server.
        return !state.isAir() && (!state.hasBlockEntity() || state.getBlock() instanceof ShieldBlock)
                && state.getFluidState().isEmpty();
    }

    static void tick(Level level, ControllerBlockEntity controller) {
        View view = controller.view();
        boolean seen = level.getGameTime() - controller.seen() <= UNSEEN;
        Set<BlockPos> wanted = new HashSet<>();
        if (view != null && seen) {
            for (View.Spinner spinner : view.spins()) {
                for (long at : spinner.blocks()) {
                    wanted.add(BlockPos.of(at));
                }
            }
        }
        for (BlockPos pos : Set.copyOf(controller.hidden())) {
            if (!wanted.contains(pos)) {
                show(level, controller, pos);
            }
        }
        for (BlockPos pos : wanted) {
            hide(level, controller, pos);
        }
    }

    private static void hide(Level level, ControllerBlockEntity controller, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(Content.spinning.get())) {
            return;
        }
        if (!spinnable(state)) {
            forget(level, pos);
            controller.hidden().remove(pos);
            return;
        }
        HIDDEN.computeIfAbsent(level, key -> new HashMap<>()).put(pos, state);
        controller.hidden().add(pos);
        level.setBlock(pos, Content.spinning.get().defaultBlockState(), FLAGS);
    }

    private static void show(Level level, ControllerBlockEntity controller, BlockPos pos) {
        BlockState real = hidden(level, pos);
        if (real != null && level.getBlockState(pos).is(Content.spinning.get())) {
            level.setBlock(pos, real, FLAGS);
        }
        forget(level, pos);
        controller.hidden().remove(pos);
    }

    static void showAll(Level level, ControllerBlockEntity controller) {
        for (BlockPos pos : Set.copyOf(controller.hidden())) {
            show(level, controller, pos);
        }
    }

    private static void forget(Level level, BlockPos pos) {
        Map<BlockPos, BlockState> here = HIDDEN.get(level);
        if (here != null) {
            here.remove(pos);
        }
    }
}
