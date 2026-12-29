package com.universium.astraporta.world;

import com.mojang.serialization.MapCodec;
import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/** Leaves the gate out of a ruin when the server does not want the world to make whole gates. */
public final class FinishedGates implements StructureProcessor {
    public static final FinishedGates INSTANCE = new FinishedGates();
    public static final MapCodec<FinishedGates> CODEC = MapCodec.unit(INSTANCE);

    private FinishedGates() {
    }

    @Override
    public StructureBlockInfo processBlock(LevelReader level, BlockPos origin, BlockPos pivot, BlockPos relative,
                                           StructureBlockInfo block, StructurePlaceSettings settings) {
        return AstraPorta.settings().generatedGates() || !gatePart(block.state().getBlock()) ? block
                : new StructureBlockInfo(block.pos(), Blocks.AIR.defaultBlockState(), null);
    }

    private static boolean gatePart(Block block) {
        return block == Content.frame.get() || block == Content.node.get() || block == Content.core.get()
                || block == Content.gateInterface.get() || block == Content.console.get();
    }

    @Override
    public MapCodec<FinishedGates> codec() {
        return CODEC;
    }
}
