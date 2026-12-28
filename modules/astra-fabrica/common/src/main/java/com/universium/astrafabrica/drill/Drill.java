package com.universium.astrafabrica.drill;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import java.util.List;
import com.universium.astrafabrica.block.CreativeSourceBlock;
import com.universium.astrafabrica.block.ThermalDynamoBlock;
import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import com.universium.astrafabrica.block.EnergyInterfaceBlock;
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
 *
 * <p>Whoever holds a drill sees the own looks of disguised blocks through their disguises. With no corner set and no
 * controller chosen, sneaking and using the air turns that off and on again.
 */
public class Drill extends Item {
    /** The most places a box may span, so that one mistake does not stall the server. */
    public static final long MOST = 500_000;
    /** The FE a drill holds, and what one use that picks something takes of it. */
    public static final int CAPACITY = 10_000;
    public static final int COST = 100;
    private static final String ENERGY = "energy";
    private static final String HIDDEN = "hide_originals";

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
        ItemStack drill = player.getItemInHand(hand);
        Block target = level.getBlockState(pos).getBlock();
        // Used on a source with nothing under way it takes energy; full, it picks the block like any other.
        if (!player.isShiftKeyDown() && stored(drill) < CAPACITY && !Selection.chosen(one) && !Shaping.chosen(one)
                && !CORNERS.containsKey(player.getUUID())
                && (target instanceof EnergyInterfaceBlock || target instanceof CreativeSourceBlock
                || target instanceof ThermalDynamoBlock)) {
            charge(server, one, pos, drill);
            return InteractionResult.SUCCESS;
        }
        boolean shield = target instanceof ShieldBlock;
        if (!shield && !Shaping.chosen(one) && !(target instanceof ControllerBlock) && !Selection.chosen(one)
                && (joining == null || joining.leaves(player, pos, CORNERS.containsKey(player.getUUID())))) {
            return null;
        }
        if (!spend(one, drill)) {
            return InteractionResult.SUCCESS;
        }
        if (shield) {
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
        } else {
            corner(server, one, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** Whether who holds this drill sees what disguised blocks really look like. */
    public static boolean reveals(ItemStack drill) {
        return !drill.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr(HIDDEN, false);
    }

    public static int stored(ItemStack drill) {
        return drill.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getIntOr(ENERGY, 0);
    }

    public static void store(ItemStack drill, int energy) {
        CustomData.update(DataComponents.CUSTOM_DATA, drill, tag -> tag.putInt(ENERGY, energy));
        drill.set(DataComponents.LORE, lore(energy));
    }

    /** The line under its name. */
    public static ItemLore lore(int energy) {
        return new ItemLore(List.of(Component.translatable("item.astrafabrica.assembly_drill.energy", energy,
                CAPACITY)));
    }

    /** False, and the player told, when there is not enough for one use. In creative it costs nothing. */
    private static boolean spend(ServerPlayer player, ItemStack drill) {
        if (player.hasInfiniteMaterials()) {
            return true;
        }
        int energy = stored(drill);
        if (energy < COST) {
            player.sendOverlayMessage(Component.translatable("astrafabrica.drill.empty", COST));
            return false;
        }
        store(drill, energy - COST);
        return true;
    }

    private static void charge(ServerLevel level, ServerPlayer player, BlockPos pos, ItemStack drill) {
        int missing = CAPACITY - stored(drill);
        int taken = 0;
        if (level.getBlockEntity(pos) instanceof EnergyInterfaceBlockEntity port) {
            taken = (int) Math.min(missing, port.stored());
            port.store(port.stored() - taken);
        } else if (level.getBlockState(pos).getBlock() instanceof CreativeSourceBlock) {
            taken = missing;
        }
        store(drill, stored(drill) + taken);
        player.sendOverlayMessage(Component.translatable("astrafabrica.drill.charged", stored(drill), CAPACITY));
    }

    @Override
    public boolean isBarVisible(ItemStack drill) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack drill) {
        return Math.round(13.0F * Math.min(stored(drill), CAPACITY) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack drill) {
        return 0x58C4FF;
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
        if (player.isShiftKeyDown()) {
            if (chosen) {
                Selection.toggleBoxes(one);
            } else if (CORNERS.remove(player.getUUID()) != null) {
                one.sendOverlayMessage(Component.translatable("astrafabrica.drill.cancelled"));
            } else {
                ItemStack drill = player.getItemInHand(hand);
                boolean show = !reveals(drill);
                CustomData.update(DataComponents.CUSTOM_DATA, drill, tag -> tag.putBoolean(HIDDEN, !show));
                one.sendOverlayMessage(Component.translatable(
                        show ? "astrafabrica.drill.originals_shown" : "astrafabrica.drill.originals_hidden"));
            }
            return InteractionResult.SUCCESS;
        }
        if (!chosen && joining == null) {
            return InteractionResult.PASS;
        }
        if ((!chosen || Selection.boxes(one)) && spend(one, player.getItemInHand(hand))) {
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
