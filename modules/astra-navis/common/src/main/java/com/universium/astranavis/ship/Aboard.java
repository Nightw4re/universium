package com.universium.astranavis.ship;

import com.universium.astranavis.block.HelmBlock;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The blocks of a flying ship that can be used, and a window of one that is open. */
public final class Aboard {
    private Aboard() {
    }

    /** Whether the class of a block answers to being used, found once for each class. */
    private static final ClassValue<Boolean> ANSWERS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> one = type; one != Block.class && one != null; one = one.getSuperclass()) {
                for (Method method : one.getDeclaredMethods()) {
                    if (method.getName().equals("useWithoutItem") || method.getName().equals("useItemOn")) {
                        return true;
                    }
                }
            }
            return false;
        }
    };

    /**
     * Whether a block of a flying ship can be used: any that answers to it where it stands in the world, but for those
     * that would act on the shipyard itself. A bed or an anchor would take whoever uses it there, a sign would open an
     * editor the client cannot fill, and lit TNT would go off among the ships. The helm is used another way.
     */
    public static boolean used(BlockState state) {
        Block block = state.getBlock();
        return ANSWERS.get(block.getClass()) && !(block instanceof BedBlock || block instanceof RespawnAnchorBlock
                || block instanceof SignBlock || block instanceof TntBlock || block instanceof HelmBlock);
    }

    /**
     * The window and the blocks it shows, with the block entity each had. Once one of them is knocked off or set down
     * the window has to close, or what was in it could be taken twice.
     */
    record Open(AbstractContainerMenu menu, int ship, List<BlockPos> cells, List<BlockEntity> kept) {
    }
}
