package com.universium.astrafabrica.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.Fluids;

import java.util.List;

/**
 * A budding block somewhere in the rock, with a little already grown around it. There is no geode: the buds take the
 * place of the rock beside the block, so they show as soon as one of them is dug to.
 */
public record BuddingCrystalFeature(Block budding, List<Block> stages) implements Feature {
    public static final MapCodec<BuddingCrystalFeature> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.BLOCK.byNameCodec().fieldOf("budding").forGetter(BuddingCrystalFeature::budding),
            BuiltInRegistries.BLOCK.byNameCodec().listOf(1, 8).fieldOf("stages")
                    .forGetter(BuddingCrystalFeature::stages)
    ).apply(instance, BuddingCrystalFeature::new));

    @Override
    public MapCodec<BuddingCrystalFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if (!rock(level.getBlockState(origin))) {
            return false;
        }
        level.setBlock(origin, budding.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean any = false;
        for (Direction side : Util.shuffledCopy(Direction.values(), random)) {
            BlockPos at = origin.relative(side);
            BlockState there = level.getBlockState(at);
            boolean water = there.is(Blocks.WATER) && there.getFluidState().is(Fluids.WATER);
            // The first free side always has something, so that there is something to see; one in three stays bare.
            if (!(rock(there) || there.isAir() || water) || any && random.nextInt(3) == 0) {
                continue;
            }
            level.setBlock(at, stages.get(random.nextInt(stages.size())).defaultBlockState()
                    .setValue(AmethystClusterBlock.FACING, side)
                    .setValue(AmethystClusterBlock.WATERLOGGED, water), Block.UPDATE_CLIENTS);
            any = true;
        }
        return true;
    }

    private static boolean rock(BlockState state) {
        return state.is(BlockTags.STONE_ORE_REPLACEABLES) || state.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES);
    }
}
