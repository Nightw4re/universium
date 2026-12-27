package com.universium.astrafabrica.drill;

import com.universium.astrafabrica.shield.Shaping;
import com.universium.astrafabrica.shield.ShieldBlock;
import com.universium.astrafabrica.motion.ControllerBlock;
import com.universium.astrafabrica.motion.Selection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * The tool that picks blocks. Two uses take the box between them; sneaking at the second takes the box out again.
 * Sneaking and using the air forgets the first corner. What picking a box means is up to the mod that asks for it.
 */
public class Drill extends Item {
    /** The most places a box may span, so that one mistake does not stall the server. */
    public static final long MOST = 500_000;

    /** What another mod does with the boxes: Astra Navis joins blocks into a ship. */
    public interface Joining {
        /** Whether a use on this block is left to the block, as on a helm that puts its ship together. */
        boolean leaves(Player player, BlockPos pos, boolean cornerSet);

        /** Takes the box between two corners, or takes it out. Tells the player how it went. */
        void box(ServerLevel level, ServerPlayer player, BlockPos from, BlockPos to, boolean out);
    }

    /** Null while no mod that joins blocks is installed. */
    public static @Nullable Joining joining;

    private record Corner(Level level, BlockPos at) {
    }

    /** The first corner of each player who has set one. */
    private static final Map<UUID, Corner> CORNERS = new ConcurrentHashMap<>();

    public Drill(Properties properties) {
        super(properties);
    }

    /**
     * Called by the loader before a block reacts to being used, so that chests and doors can be corners too. Null
     * when the drill has nothing to do with it.
     */
    public static @Nullable InteractionResult onBlock(Player player, InteractionHand hand, BlockPos pos) {
        if (!(player.getItemInHand(hand).getItem() instanceof Drill)) {
            return null;
        }
        Level level = player.level();
        if (!(player instanceof ServerPlayer one && level instanceof ServerLevel server)) {
            // Which controller is chosen only the server knows; it answers.
            return joining != null && joining.leaves(player, pos, false) ? null : InteractionResult.SUCCESS;
        }
        if (level.getBlockState(pos).getBlock() instanceof ShieldBlock) {
            // Within a turret being picked, an emitter is one more block of it; sneaking always shapes it.
            if (Selection.chosen(one) && !player.isShiftKeyDown()) {
                Selection.block(server, one, pos);
            } else {
                Shaping.choose(server, one, pos);
            }
        } else if (Shaping.chosen(one)) {
            Shaping.take(server, one, pos);
        } else if (level.getBlockState(pos).getBlock() instanceof ControllerBlock) {
            Shaping.forget(one);
            Selection.choose(server, one, pos);
        } else if (Selection.chosen(one)) {
            if (Selection.boxes(one)) {
                corner(server, one, pos);
            } else {
                Selection.block(server, one, pos);
            }
        } else if (joining == null || joining.leaves(player, pos, CORNERS.containsKey(player.getUUID()))) {
            return null;
        } else {
            corner(server, one, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** Forgets the first corner a player has set. */
    public static void forget(Player player) {
        CORNERS.remove(player.getUUID());
    }

    /** The first corner a player has set in this level, or null. */
    public static @Nullable BlockPos corner(Player player) {
        Corner first = CORNERS.get(player.getUUID());
        return first != null && first.level() == player.level() ? first.at() : null;
    }

    /** In the air a corner is set a few blocks ahead, as corners around a build often are empty. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer one && level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        boolean chosen = Selection.chosen(one);
        if (!chosen && joining == null) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            if (chosen) {
                Selection.toggleBoxes(one);
            } else if (CORNERS.remove(player.getUUID()) != null) {
                one.sendOverlayMessage(Component.translatable("astrafabrica.drill.cancelled"));
            }
        } else if (!chosen || Selection.boxes(one)) {
            corner(server, one, BlockPos.containing(player.getEyePosition().add(player.getLookAngle().scale(4))));
        }
        return InteractionResult.SUCCESS;
    }

    private static void corner(ServerLevel level, ServerPlayer player, BlockPos pos) {
        Corner first = CORNERS.remove(player.getUUID());
        if (first == null || first.level() != level) {
            CORNERS.put(player.getUUID(), new Corner(level, pos.immutable()));
            player.sendOverlayMessage(Component.translatable("astrafabrica.drill.corner"));
            return;
        }
        BlockPos from = first.at();
        long volume = (long) (Math.abs(pos.getX() - from.getX()) + 1) * (Math.abs(pos.getY() - from.getY()) + 1)
                * (Math.abs(pos.getZ() - from.getZ()) + 1);
        if (volume > MOST) {
            player.sendOverlayMessage(Component.translatable("astrafabrica.drill.too_big", MOST));
            return;
        }
        if (Selection.chosen(player)) {
            Selection.box(level, player, from, pos, player.isShiftKeyDown());
        } else if (joining != null) {
            joining.box(level, player, from, pos, player.isShiftKeyDown());
        }
    }
}
