package com.universium.astranavis;

import com.universium.astranavis.block.HelmBlock;
import com.universium.astranavis.ship.Shipyard;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * What other mods may ask about ships. It uses only types of the game, so that it can be called by name without
 * building against this mod. Astra Mundis does.
 */
public final class ShipApi {
    /** Past this a set of blocks is taken to be ground, not a ship. */
    private static final int MOST = 20_000;

    private static final List<BiPredicate<ServerPlayer, BlockPos>> RULES = new CopyOnWriteArrayList<>();

    private ShipApi() {
    }

    /**
     * For mods that keep land or blocks to some players: a ship is not put together from a block the rule refuses the
     * player who asks. The block is in the dimension the player is in.
     */
    public static void protect(BiPredicate<ServerPlayer, BlockPos> rule) {
        RULES.add(rule);
    }

    /** Whether the game and every rule let the player take the block into a ship. */
    public static boolean mayTake(ServerPlayer player, BlockPos pos) {
        return player.level().mayInteract(player, pos) && RULES.stream().allMatch(rule -> rule.test(player, pos));
    }

    /** Whether the player sits or stands on a flying ship. */
    public static boolean isAboard(ServerPlayer player) {
        return Shipyard.of(player.level().getServer()).aboard(player) != null;
    }

    /** Whether the player's place is the one that counts for the ship they are on. */
    public static boolean steers(ServerPlayer player) {
        Shipyard yard = Shipyard.of(player.level().getServer());
        Integer ship = yard.aboard(player);
        return ship != null && yard.captain(ship) == player;
    }

    /** Moves the ship of the player with everyone aboard, so that the player ends at the given place. */
    public static boolean move(ServerPlayer player, ServerLevel to, Vec3 at) {
        Shipyard yard = Shipyard.of(player.level().getServer());
        Integer ship = yard.aboard(player);
        return ship != null && yard.move(ship, player, to, at);
    }

    public static void limitSpeed(ServerLevel any, ResourceKey<Level> dimension, double blocksPerSecond) {
        Shipyard.of(any.getServer()).limitSpeed(dimension, blocksPerSecond);
    }

    /**
     * Whether the block is one of a ship: kept while the ship flies, or standing in the world joined to a helm. A block
     * next to such a ship counts too, so that it can be built on.
     */
    public static boolean isShipBlock(ServerLevel level, BlockPos pos) {
        if (level.dimension() == Content.SHIPYARD) {
            return true;
        }
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        add(level, pos, seen, next);
        for (Direction side : Direction.values()) {
            add(level, pos.relative(side), seen, next);
        }
        while (!next.isEmpty() && seen.size() <= MOST) {
            BlockPos here = next.poll();
            if (level.getBlockState(here).getBlock() instanceof HelmBlock) {
                return true;
            }
            for (Direction side : Direction.values()) {
                add(level, here.relative(side), seen, next);
            }
        }
        return false;
    }

    private static void add(ServerLevel level, BlockPos pos, Set<BlockPos> seen, ArrayDeque<BlockPos> next) {
        if (level.isLoaded(pos) && !seen.contains(pos)) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !state.is(Content.NOT_SHIP)) {
                BlockPos kept = pos.immutable();
                seen.add(kept);
                next.add(kept);
            }
        }
    }
}
