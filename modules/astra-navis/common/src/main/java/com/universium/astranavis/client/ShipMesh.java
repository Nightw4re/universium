package com.universium.astranavis.client;

import com.universium.astranavis.ship.ShipBlocks;
import com.universium.astranavis.ship.Turret;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The faces of a ship that can ever be seen, found once: in cubes of 16 blocks, and in each by the side they look to,
 * so that a frame only goes through those that may face the camera. A ship of many thousand blocks cannot be drawn
 * block by block.
 */
final class ShipMesh {
    /** A face of a block model, at the block it belongs to. */
    record Face(int x, int y, int z, BakedQuad quad, int color) {
    }

    /** One cube of 16. Faces that look no particular way are last. */
    static final class Section {
        final int x;
        final int y;
        final int z;
        @SuppressWarnings("unchecked")
        final List<Face>[] solid = new List[7];
        @SuppressWarnings("unchecked")
        final List<Face>[] clear = new List[7];

        private Section(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
            for (int i = 0; i < 7; i++) {
                solid[i] = new ArrayList<>();
                clear[i] = new ArrayList<>();
            }
        }
    }

    private static final Direction[] SIDES = Direction.values();

    final List<ShipBlocks.Part> of;
    /** The turrets somebody is at when this was made: their blocks are not in it, as they turn. */
    final String turrets;
    final List<Section> sections;
    /** Blocks that no face of a block model draws, such as chests. */
    final List<ShipBlocks.Part> others = new ArrayList<>();
    /** How far from the helm the furthest block is. */
    final double reach;

    /** A turret somebody is at, with its blocks, found once. */
    record Manned(Turret turret, List<ShipBlocks.Part> parts) {
    }

    final List<Manned> manned;

    ShipMesh(List<ShipBlocks.Part> parts, String turrets, List<Turret> held) {
        this.of = parts;
        this.turrets = turrets;
        Set<BlockPos> turning = new HashSet<>();
        this.manned = held.stream().map(turret -> {
            Set<BlockPos> cells = new HashSet<>(turret.cells());
            turning.addAll(cells);
            return new Manned(turret, parts.stream().filter(part -> cells.contains(part.at())).toList());
        }).toList();
        // By what each block looks like, which also says what hides what.
        Map<BlockPos, BlockState> blocks = new HashMap<>(parts.size() * 2);
        parts.stream().filter(part -> !turning.contains(part.at()))
                .forEach(part -> blocks.put(part.at(), part.look()));
        BlockStateModelSet models = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        BlockColors colors = Minecraft.getInstance().getBlockColors();
        Map<BlockState, List<BlockStateModelPart>> known = new HashMap<>();
        Map<BlockPos, Section> cubes = new HashMap<>();
        double furthest = 1;
        for (ShipBlocks.Part part : parts) {
            BlockPos at = part.at();
            if (turning.contains(at)) {
                continue;
            }
            BlockState state = part.look();
            furthest = Math.max(furthest, at.distSqr(BlockPos.ZERO));
            List<BlockStateModelPart> model = known.computeIfAbsent(state, block -> {
                List<BlockStateModelPart> made = new ArrayList<>();
                models.get(block).collectParts(RandomSource.create(42), made);
                return made;
            });
            Section cube = null;
            boolean any = false;
            for (int side = 0; side < 7; side++) {
                Direction direction = side < 6 ? SIDES[side] : null;
                BlockState beside = direction == null ? null : blocks.get(at.relative(direction));
                for (BlockStateModelPart piece : model) {
                    for (BakedQuad quad : piece.getQuads(direction)) {
                        any = true;
                        if (beside != null && (beside.isSolidRender() || beside == state && !state.canOcclude())) {
                            continue;
                        }
                        if (cube == null) {
                            cube = cubes.computeIfAbsent(new BlockPos(at.getX() >> 4, at.getY() >> 4, at.getZ() >> 4),
                                    key -> new Section(key.getX() << 4, key.getY() << 4, key.getZ() << 4));
                        }
                        int color = -1;
                        int tint = quad.materialInfo().tintIndex();
                        BlockTintSource source = tint < 0 ? null : colors.getTintSource(state, tint);
                        if (source != null) {
                            color = 0xFF000000 | source.color(state);
                        }
                        List<Face>[] into = quad.materialInfo().layer() == ChunkSectionLayer.TRANSLUCENT
                                ? cube.clear : cube.solid;
                        into[side].add(new Face(at.getX(), at.getY(), at.getZ(), quad, color));
                    }
                }
            }
            if (!any) {
                others.add(part);
            }
        }
        this.sections = List.copyOf(cubes.values());
        this.reach = Math.sqrt(furthest) + 2;
    }
}
