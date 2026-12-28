package com.universium.astrafabrica.archive;

import com.universium.astrafabrica.core.Reach;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The loaded archives and repeaters of each dimension. They tell where they are as they load, so that a machine that
 * asks for a card looks through a short list and not through the blocks around it.
 */
public final class ArchiveNetwork {
    /** How far an archive and each repeater carry. */
    public static final int RANGE = 32;

    private static final Map<ServerLevel, Set<BlockPos>> NODES = new WeakHashMap<>();

    private ArchiveNetwork() {
    }

    static void add(ServerLevel level, BlockPos pos) {
        NODES.computeIfAbsent(level, key -> new HashSet<>()).add(pos.immutable());
    }

    static void remove(ServerLevel level, BlockPos pos) {
        Set<BlockPos> nodes = NODES.get(level);
        if (nodes != null) {
            nodes.remove(pos);
        }
    }

    /** The technologies of all cards in the archives that serve a user at a place. */
    public static Set<Identifier> known(ServerLevel level, BlockPos pos, @Nullable Owner user) {
        Set<Identifier> known = new LinkedHashSet<>();
        Set<BlockPos> loaded = NODES.get(level);
        if (loaded == null || loaded.isEmpty()) {
            return known;
        }
        List<BlockEntity> nodes = new ArrayList<>();
        for (BlockPos at : loaded) {
            BlockEntity node = level.isLoaded(at) ? level.getBlockEntity(at) : null;
            if (node instanceof ArchiveBlockEntity || node instanceof RepeaterBlockEntity) {
                nodes.add(node);
            }
        }
        int[][] places = nodes.stream().map(node -> new int[]{node.getBlockPos().getX(), node.getBlockPos().getY(),
                node.getBlockPos().getZ()}).toArray(int[][]::new);
        boolean[] relay = new boolean[nodes.size()];
        for (int i = 0; i < relay.length; i++) {
            relay[i] = nodes.get(i) instanceof RepeaterBlockEntity;
        }
        boolean[] reached = Reach.reached(new int[]{pos.getX(), pos.getY(), pos.getZ()}, places, relay, RANGE);
        for (int i = 0; i < reached.length; i++) {
            if (reached[i] && nodes.get(i) instanceof ArchiveBlockEntity archive && archive.serves(user)) {
                known.addAll(archive.technologies());
            }
        }
        return known;
    }
}
