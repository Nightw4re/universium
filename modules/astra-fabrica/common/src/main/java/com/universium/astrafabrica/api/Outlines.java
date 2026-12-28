package com.universium.astrafabrica.api;

import com.universium.astrafabrica.core.Edges;
import com.universium.astrafabrica.outline.ShownOutline;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** The edges other mods have drawn around blocks for one player, like those around what the drill has picked. */
public final class Outlines {
    /** Around blocks that are picked or joined. */
    public static final int PICKED = 0;
    /** Around the first corner of a box. */
    public static final int CORNER = 1;
    /** So many bars at the most. */
    private static final int MOST = 3000;

    private static BiConsumer<ServerPlayer, ShownOutline> network = (player, message) -> {
    };

    private Outlines() {
    }

    /** For the loaders: how a message reaches a player. */
    public static void network(BiConsumer<ServerPlayer, ShownOutline> sends) {
        network = sends;
    }

    /**
     * Outlines the shape of the places, and the corner if there is one. A client draws it for a little over half a
     * second, so tell it again every ten ticks for as long as it is to show.
     */
    public static void show(ServerPlayer player, Collection<BlockPos> places, @Nullable BlockPos corner) {
        List<ShownOutline.Bar> bars = new ArrayList<>();
        if (corner != null) {
            bars.addAll(bars(List.of(corner), CORNER));
        }
        bars.addAll(bars(places, PICKED));
        network.accept(player, new ShownOutline(List.copyOf(bars.subList(0, Math.min(MOST, bars.size())))));
    }

    /** The edges around the shape of some places: only where its surface turns. */
    public static List<ShownOutline.Bar> bars(Collection<BlockPos> places, int around) {
        List<Edges.Cell> cells = places.stream()
                .map(pos -> new Edges.Cell(pos.getX(), pos.getY(), pos.getZ())).toList();
        return Edges.of(cells).stream().map(edge -> new ShownOutline.Bar(
                new BlockPos(edge.x(), edge.y(), edge.z()), edge.axis(), edge.length(), around)).toList();
    }
}
