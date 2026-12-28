package com.universium.astranavis.ship;

import com.universium.astrafabrica.api.Camouflages;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Takes blocks from one place to another with what is in them, without drops or neighbours reacting. */
final class BlockMover {
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS
            | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS | Block.UPDATE_SKIP_ON_PLACE;

    record Move(BlockPos from, BlockPos to, BlockState state) {
    }

    private BlockMover() {
    }

    /**
     * Everything is copied before anything is removed, so that a failure part way loses nothing. False, with the source
     * untouched, when a block could not be put where it should go.
     */
    static boolean move(ServerLevel source, ServerLevel target, List<Move> moves) {
        CompoundTag[] contents = new CompoundTag[moves.size()];
        // Looks are kept by place, so they are read while the blocks are still there and go along.
        BlockState[] looks = moves.stream().map(move -> Camouflages.look(source, move.from()))
                .toArray(BlockState[]::new);
        for (int i = 0; i < moves.size(); i++) {
            @Nullable BlockEntity entity = source.getBlockEntity(moves.get(i).from());
            if (entity != null) {
                contents[i] = entity.saveWithFullMetadata(source.registryAccess());
            }
        }
        for (int i = 0; i < moves.size(); i++) {
            Move move = moves.get(i);
            target.setBlock(move.to(), move.state(), QUIETLY);
            if (contents[i] != null) {
                BlockEntity entity = BlockEntity.loadStatic(move.to(), move.state(), contents[i],
                        target.registryAccess());
                if (entity == null) {
                    throw new IllegalStateException("Could not move the contents of " + move.state());
                }
                target.setBlockEntity(entity);
                entity.setChanged();
            }
        }
        if (moves.stream().anyMatch(move -> target.getBlockState(move.to()) != move.state())) {
            for (Move move : moves) {
                target.removeBlockEntity(move.to());
                target.setBlock(move.to(), Blocks.AIR.defaultBlockState(), QUIETLY);
            }
            return false;
        }
        for (int i = 0; i < moves.size(); i++) {
            if (looks[i] != null) {
                Camouflages.set(target, moves.get(i).to(), looks[i]);
                Camouflages.set(source, moves.get(i).from(), null);
            }
        }
        for (Move move : moves) {
            source.removeBlockEntity(move.from());
            source.setBlock(move.from(), Blocks.AIR.defaultBlockState(), QUIETLY);
        }
        return true;
    }
}
