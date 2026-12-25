package com.universium.astraporta.world;

import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.gate.Blueprint;
import com.universium.astraporta.gate.GateRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Makes a broken gate of the world again where the world first made it, with a new Core that revokes every older one.
 * Only the blocks of the gate and its opening are written, over whatever is in the way; the energy and the upgrades
 * stay as the registry has them.
 */
public final class Restoration {
    private Restoration() {
    }

    /** The chunks of the whole blueprint must be loaded. False when it cannot be built. */
    public static boolean restore(ServerLevel level, GateRecord record, Blueprint plan) {
        for (Blueprint.Part part : plan.parts()) {
            if (!level.isLoaded(plan.at(part)) || level.isOutsideBuildHeight(plan.at(part))) {
                return false;
            }
        }
        BlockPos core = plan.home().pos();
        // From here on every older Core is worthless, also one that is still standing somewhere.
        record.renew();
        // The Core of another gate is taken out the usual way, so that its owner gets it back.
        if (level.getBlockEntity(core) instanceof CoreEntity other && !other.belongsTo(record)) {
            level.setBlock(core, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (Blueprint.Part part : plan.parts()) {
            BlockPos pos = plan.at(part);
            BlockState state = level.getBlockState(pos);
            Block wanted = part.block();
            // A block that is right already stays, with its camouflage.
            if (wanted == Blocks.AIR ? !state.isAir() : !state.is(wanted)) {
                level.setBlock(pos, wanted.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        if (!(level.getBlockEntity(core) instanceof CoreEntity entity)) {
            return false;
        }
        record.place(plan.home().dimension(), core);
        entity.take(record);
        return true;
    }
}
