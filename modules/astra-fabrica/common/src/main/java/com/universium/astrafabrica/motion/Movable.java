package com.universium.astrafabrica.motion;

import net.minecraft.server.level.ServerLevel;
import com.universium.astrafabrica.camo.Camouflage;
import com.universium.astrafabrica.shield.ShieldBlock;
import com.universium.astrafabrica.block.AmmoStoreBlock;
import com.universium.astrafabrica.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Which blocks may be part of a group or be hidden into: what moving them could lose, double or break may not. */
public final class Movable {
    /** What a pack or a server forbids besides the rules here. */
    public static final TagKey<Block> IMMOVABLE = TagKey.create(Registries.BLOCK, Content.id("immovable"));

    private Movable() {
    }

    /**
     * Whether a turret may take a block along although it keeps data: a turret leaves its blocks where they are, so
     * that nothing they keep is moved. A group that does move them refuses them.
     */
    static boolean carried(BlockState state) {
        return state.getBlock() instanceof ShieldBlock || state.getBlock() instanceof AmmoStoreBlock;
    }

    /** Why a block may not be moved, as the end of a language key, or null when it may. */
    public static @Nullable String refusal(BlockState state, BlockGetter level, BlockPos pos) {
        Block block = state.getBlock();
        if (state.isAir()) {
            return "air";
        }
        if (block instanceof ControllerBlock) {
            return "controller";
        }
        // A look belongs to its place: moving the block would leave it behind.
        if (level instanceof ServerLevel server && Camouflage.look(server, pos) != null) {
            return "disguised";
        }
        if (state.hasBlockEntity()) {
            return "data";
        }
        if (state.getDestroySpeed(level, pos) < 0) {
            return "unbreakable";
        }
        if (!state.getFluidState().isEmpty()) {
            return "fluid";
        }
        if (block instanceof Fallable) {
            return "falls";
        }
        if (block instanceof DoorBlock || block instanceof BedBlock || block instanceof DoublePlantBlock) {
            return "half";
        }
        // The head of an extended piston would stay behind.
        if (block instanceof PistonBaseBlock && state.getValue(PistonBaseBlock.EXTENDED)) {
            return "forbidden";
        }
        if (block instanceof FoldedBlock) {
            return "forbidden";
        }
        if (state.is(IMMOVABLE)) {
            return "forbidden";
        }
        // What nothing can stand on or against hangs on a neighbour. Buttons and levers move for the redstone.
        // An open fence gate has nothing to stand on either, but holds itself.
        if (!(block instanceof ButtonBlock || block instanceof LeverBlock || block instanceof FenceGateBlock)
                && state.getCollisionShape(level, pos).isEmpty()) {
            return "attached";
        }
        return null;
    }
}
