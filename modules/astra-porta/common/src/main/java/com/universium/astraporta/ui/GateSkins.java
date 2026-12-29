package com.universium.astraporta.ui;

import com.universium.astrafabrica.camo.Camouflage;
import com.universium.astraporta.block.CamoEntity;
import com.universium.astraporta.core.geometry.GateShape;
import com.universium.astraporta.core.geometry.Pos;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.Gates;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

/**
 * The borrowed looks of a whole gate at once: of its ring, of its nodes (the locks), and of the nodes while they are
 * lit. The same looks as a block in the hand gives to one block.
 */
public final class GateSkins {
    public static final List<String> PARTS = List.of("frame", "node", "node_lit");

    private GateSkins() {
    }

    /**
     * {@code argument} is a part and a block id, or a part alone to give the own look back.
     *
     * @return false when the block is not one a gate can borrow the look of
     */
    public static boolean apply(ServerLevel level, GateRecord gate, String argument) {
        String[] words = argument.split(" ");
        GateShape shape = shape(level, gate);
        if (shape == null || words.length > 2 || !PARTS.contains(words[0])) {
            return true;
        }
        Block block = null;
        if (words.length == 2) {
            Identifier id = Identifier.tryParse(words[1]);
            block = id == null ? null : BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
            if (block == null || !Camouflage.lends(block.defaultBlockState())) {
                return false;
            }
        }
        boolean lit = words[0].equals("node_lit");
        for (Pos pos : part(shape, words[0])) {
            if (level.getBlockEntity(Gates.block(pos)) instanceof CamoEntity camo) {
                camo.look(lit, block == null ? null : block.defaultBlockState());
            }
        }
        return true;
    }

    /** Puts into the view what each part borrows, going by its first block. */
    static void describe(ServerLevel level, GateRecord gate, CompoundTag view) {
        GateShape shape = shape(level, gate);
        if (shape == null) {
            return;
        }
        for (String name : PARTS) {
            List<Pos> blocks = part(shape, name);
            if (!blocks.isEmpty() && level.getBlockEntity(Gates.block(blocks.getFirst())) instanceof CamoEntity camo) {
                var look = camo.own(name.equals("node_lit"));
                if (look != null) {
                    view.putString("skin_" + name, BuiltInRegistries.BLOCK.getKey(look.getBlock()).toString());
                }
            }
        }
    }

    private static List<Pos> part(GateShape shape, String name) {
        return name.equals("frame") ? shape.blocks().stream().filter(pos -> !shape.nodes().contains(pos)).toList()
                : shape.nodes();
    }

    private static @org.jspecify.annotations.Nullable GateShape shape(ServerLevel level, GateRecord gate) {
        boolean here = gate.state() == GateRecord.State.PLACED
                && gate.dimension().equals(level.dimension().identifier().toString()) && level.isLoaded(gate.pos());
        return here ? Gates.scan(level, gate.pos()).shape() : null;
    }
}
