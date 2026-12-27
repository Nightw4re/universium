package com.universium.astranavis.ship;

import com.universium.astrafabrica.block.AmmoStoreBlock;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The blocks of a flying ship that can be opened, and a window of one that is open. */
public final class Aboard {
    private Aboard() {
    }

    /**
     * Whether a use of this block of a flying ship opens a window. Only blocks whose use changes nothing that is seen:
     * the ship is drawn from what its blocks were.
     */
    public static boolean opens(BlockState state) {
        Block block = state.getBlock();
        return block instanceof AmmoStoreBlock || block instanceof ChestBlock || block instanceof BarrelBlock
                || block instanceof ShulkerBoxBlock || block instanceof EnderChestBlock
                || block instanceof AbstractFurnaceBlock || block instanceof CraftingTableBlock
                || block instanceof DispenserBlock || block instanceof HopperBlock
                || block instanceof BrewingStandBlock || block instanceof CrafterBlock;
    }

    /**
     * The window and the blocks it shows, with the block entity each had. Once one of them is knocked off or set down
     * the window has to close, or what was in it could be taken twice.
     */
    record Open(AbstractContainerMenu menu, int ship, List<BlockPos> cells, List<BlockEntity> kept) {
    }
}
