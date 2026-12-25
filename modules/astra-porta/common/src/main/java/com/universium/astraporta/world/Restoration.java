package com.universium.astraporta.world;

import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.gate.Blueprint;
import com.universium.astraporta.gate.Claims;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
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

    public enum Outcome {
        DONE,
        /** Somebody's claim is in the way; nothing was changed. */
        REFUSED,
        IMPOSSIBLE
    }

    /** The chunks of the whole blueprint must be loaded. */
    public static Outcome restore(ServerLevel level, GateRecord record, Blueprint plan,
                                  @Nullable ServerPlayer player) {
        for (Blueprint.Part part : plan.parts()) {
            if (!level.isLoaded(plan.at(part)) || level.isOutsideBuildHeight(plan.at(part))) {
                return Outcome.IMPOSSIBLE;
            }
        }
        BlockPos core = plan.home().pos();
        // Every change has to be allowed before the first one, or the gate would lose its Core for nothing.
        for (Blueprint.Part part : plan.parts()) {
            if (differs(level.getBlockState(plan.at(part)), part.block())
                    && !Claims.allows(level, plan.at(part), player)) {
                return Outcome.REFUSED;
            }
        }
        // From here on every older Core is worthless, also one that is still standing somewhere.
        record.renew();
        // The Core of another gate is taken out the usual way, so that its owner gets it back.
        if (level.getBlockEntity(core) instanceof CoreEntity other && !other.belongsTo(record)) {
            level.setBlock(core, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (Blueprint.Part part : plan.parts()) {
            BlockPos pos = plan.at(part);
            // A block that is right already stays, with its camouflage.
            if (differs(level.getBlockState(pos), part.block())) {
                level.setBlock(pos, part.block().defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        if (!(level.getBlockEntity(core) instanceof CoreEntity entity)) {
            return Outcome.IMPOSSIBLE;
        }
        record.place(plan.home().dimension(), core);
        entity.take(record);
        return Outcome.DONE;
    }

    private static boolean differs(BlockState state, Block wanted) {
        return wanted == Blocks.AIR ? !state.isAir() : !state.is(wanted);
    }
}
