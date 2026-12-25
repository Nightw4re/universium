package com.universium.astraporta.gate;

import com.universium.astraporta.Content;
import com.universium.astraporta.core.geometry.GateShape;
import com.universium.astraporta.core.geometry.Pos;
import com.universium.astraporta.core.geometry.ScanResult;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * What a gate of the world looked like where the world made it: the blocks of the gate itself and its opening,
 * relative to the Core. Nothing around it belongs to it.
 */
public record Blueprint(GateRecord.Place home, List<Part> parts) {
    /** C Core, N Node, F frame, I interface, dot opening. */
    public record Part(BlockPos offset, char kind) {
        public Block block() {
            return switch (kind) {
                case 'C' -> Content.core.get();
                case 'N' -> Content.node.get();
                case 'F' -> Content.frame.get();
                case 'I' -> Content.gateInterface.get();
                default -> Blocks.AIR;
            };
        }
    }

    public BlockPos at(Part part) {
        return home.pos().offset(part.offset());
    }

    /** How many chunks around the Core the gate reaches. */
    public int reach() {
        int reach = 1;
        for (Part part : parts) {
            BlockPos pos = at(part);
            reach = Math.max(reach, Math.abs((pos.getX() >> 4) - (home.pos().getX() >> 4)));
            reach = Math.max(reach, Math.abs((pos.getZ() >> 4) - (home.pos().getZ() >> 4)));
        }
        return reach;
    }

    /**
     * Keeps the look of a gate of the world that has none yet, once it can be read whole. UNAVAILABLE means that
     * chunks around it are still missing.
     */
    public static ScanResult.Status capture(ServerLevel level, GateRecord record) {
        if (record.kind() != GateRecord.Kind.GENERATED || record.blueprint() != null
                || record.state() != GateRecord.State.PLACED) {
            return ScanResult.Status.OK;
        }
        ScanResult scan = Gates.scan(level, record.pos());
        // Something that grew into the opening does not change what the gate is.
        if (!scan.ok() && scan.status() != ScanResult.Status.OBSTRUCTED) {
            return scan.status();
        }
        GateShape shape = scan.shape();
        Set<Pos> blocks = new LinkedHashSet<>(shape.blocks());
        blocks.addAll(shape.nodes());
        blocks.addAll(shape.interfaces());
        blocks.add(shape.core());
        List<Part> parts = new ArrayList<>();
        for (Pos pos : blocks) {
            BlockPos at = Gates.block(pos);
            char kind = switch (Gates.cell(level, at)) {
                case CORE -> 'C';
                case NODE -> 'N';
                case INTERFACE -> 'I';
                default -> 'F';
            };
            parts.add(new Part(at.subtract(record.pos()), kind));
        }
        shape.opening().forEach(pos -> parts.add(new Part(Gates.block(pos).subtract(record.pos()), '.')));
        record.blueprint(new Blueprint(new GateRecord.Place(record.dimension(), record.pos()), parts));
        return ScanResult.Status.OK;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("dimension", home.dimension());
        tag.putLong("pos", home.pos().asLong());
        tag.putLongArray("offsets", parts.stream().mapToLong(p -> p.offset().asLong()).toArray());
        StringBuilder kinds = new StringBuilder();
        parts.forEach(p -> kinds.append(p.kind()));
        tag.putString("kinds", kinds.toString());
        return tag;
    }

    static Blueprint load(CompoundTag tag) {
        long[] offsets = tag.getLongArray("offsets").orElse(new long[0]);
        String kinds = tag.getStringOr("kinds", "");
        List<Part> parts = new ArrayList<>();
        for (int i = 0; i < Math.min(offsets.length, kinds.length()); i++) {
            parts.add(new Part(BlockPos.of(offsets[i]), kinds.charAt(i)));
        }
        return new Blueprint(new GateRecord.Place(tag.getStringOr("dimension", "minecraft:overworld"),
                BlockPos.of(tag.getLongOr("pos", 0))), parts);
    }
}
