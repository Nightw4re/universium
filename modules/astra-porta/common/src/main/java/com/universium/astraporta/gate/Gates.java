package com.universium.astraporta.gate;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Content;
import com.universium.astraporta.core.geometry.Cell;
import com.universium.astraporta.core.geometry.GateScanner;
import com.universium.astraporta.core.geometry.Pos;
import com.universium.astraporta.core.geometry.ScanResult;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Reads gates out of a level. It never loads a chunk. */
public final class Gates {
    private Gates() {
    }

    public static ScanResult scan(ServerLevel level, BlockPos core) {
        return GateScanner.scan(pos -> cell(level, block(pos)), pos(core), AstraPorta.settings().limits());
    }

    public static Cell cell(ServerLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos)) {
            return Cell.FOREIGN;
        }
        if (!level.isLoaded(pos)) {
            return Cell.UNLOADED;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return Cell.EMPTY;
        }
        Block block = state.getBlock();
        return block == Content.core.get() ? Cell.CORE
                : block == Content.node.get() ? Cell.NODE
                : block == Content.frame.get() ? Cell.FRAME
                : block == Content.gateInterface.get() ? Cell.INTERFACE : Cell.FOREIGN;
    }

    public static Pos pos(BlockPos pos) {
        return new Pos(pos.getX(), pos.getY(), pos.getZ());
    }

    public static BlockPos block(Pos pos) {
        return new BlockPos(pos.x(), pos.y(), pos.z());
    }
}
