package com.universium.astrafabrica.block;

import net.minecraft.server.level.ServerLevel;
import com.universium.astrafabrica.api.Windows;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Where power comes in, for air holders and for ships: generators and cables of other mods feed it. It makes none itself. */
public class EnergyInterfaceBlock extends FacingBlock implements EntityBlock {
    public EnergyInterfaceBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnergyInterfaceBlockEntity(pos, state);
    }

    /** An empty hand reads what is kept. A full one is left to place or use what it holds. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof EnergyInterfaceBlockEntity port) {
            Windows.Reading aboard = Windows.reading((ServerLevel) level, pos);
            server.sendOverlayMessage(Component.translatable("astrafabrica.energy.stored",
                    aboard == null ? port.stored() : aboard.stored(),
                    aboard == null ? EnergyInterfaceBlockEntity.CAPACITY : aboard.capacity()));
        }
        return InteractionResult.SUCCESS;
    }
}
