package com.universium.astrafabrica.shield;

import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.motion.Movable;
import com.universium.astrafabrica.motion.Selection;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The drill on an emitter chooses it; on a block after that, every block of that kind that touches it, by a face, an
 * edge or a corner, becomes the shape of the shield and is gone from the world. The drill on an emitter that has a
 * shape gives the blocks back.
 */
public final class Shaping {
    private static final Map<UUID, GlobalPos> CHOSEN = new ConcurrentHashMap<>();

    private Shaping() {
    }

    public static boolean chosen(ServerPlayer player) {
        return CHOSEN.containsKey(player.getUUID());
    }

    public static void forget(ServerPlayer player) {
        CHOSEN.remove(player.getUUID());
    }

    public static void stopped() {
        CHOSEN.clear();
    }

    /** A use of the drill on an emitter. */
    public static void choose(ServerLevel level, ServerPlayer player, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof ShieldBlockEntity emitter)) {
            return;
        }
        GlobalPos at = GlobalPos.of(level.dimension(), pos.immutable());
        if (!emitter.shape().isEmpty()) {
            release(level, emitter);
            CHOSEN.remove(player.getUUID());
            say(player, "released");
        } else if (at.equals(CHOSEN.get(player.getUUID()))) {
            CHOSEN.remove(player.getUUID());
            say(player, "unchosen");
        } else {
            CHOSEN.put(player.getUUID(), at);
            say(player, "chosen");
        }
    }

    /** A use of the drill on a block while an emitter is chosen. */
    public static void take(ServerLevel level, ServerPlayer player, BlockPos from) {
        GlobalPos at = CHOSEN.remove(player.getUUID());
        if (at == null || at.dimension() != level.dimension()
                || !(level.getBlockEntity(at.pos()) instanceof ShieldBlockEntity emitter)) {
            say(player, "gone");
            return;
        }
        Block kind = level.getBlockState(from).getBlock();
        if (refused(level, at.pos(), from, kind)) {
            say(player, "refused");
            return;
        }
        int most = Selection.largest.applyAsInt(level.getServer());
        Set<BlockPos> found = new HashSet<>(List.of(from.immutable()));
        ArrayDeque<BlockPos> next = new ArrayDeque<>(found);
        while (!next.isEmpty()) {
            BlockPos here = next.remove();
            for (BlockPos near : BlockPos.betweenClosed(here.offset(-1, -1, -1), here.offset(1, 1, 1))) {
                if (!found.contains(near) && !refused(level, at.pos(), near, kind)) {
                    if (found.size() >= most) {
                        say(player, "full", most);
                        return;
                    }
                    BlockPos kept = near.immutable();
                    found.add(kept);
                    next.add(kept);
                }
            }
        }
        List<ShieldBlockEntity.Cell> shape = new ArrayList<>();
        found.forEach(pos -> shape.add(new ShieldBlockEntity.Cell(pos.subtract(at.pos()), level.getBlockState(pos))));
        emitter.shape(shape);
        // Nothing is told of its neighbours going, or what hangs on them would fall off block by block.
        found.forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        say(player, "shaped", shape.size());
    }

    private static boolean refused(ServerLevel level, BlockPos emitter, BlockPos pos, Block kind) {
        BlockState state = level.isLoaded(pos) ? level.getBlockState(pos) : Blocks.AIR.defaultBlockState();
        return state.getBlock() != kind || !pos.closerThan(emitter, Selection.REACH)
                || Movable.refusal(state, level, pos) != null;
    }

    /** Puts the blocks of the shape back; what has no room drops. */
    static void release(ServerLevel level, ShieldBlockEntity emitter) {
        for (ShieldBlockEntity.Cell cell : emitter.shape()) {
            BlockPos pos = emitter.getBlockPos().offset(cell.at());
            if (level.getBlockState(pos).canBeReplaced()) {
                level.setBlock(pos, cell.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            } else {
                Block.popResource(level, emitter.getBlockPos(), new net.minecraft.world.item.ItemStack(
                        cell.state().getBlock()));
            }
        }
        emitter.shape(List.of());
    }

    private static void say(ServerPlayer player, String what, Object... with) {
        player.sendOverlayMessage(Component.translatable("astrafabrica.shield." + what, with));
    }
}
